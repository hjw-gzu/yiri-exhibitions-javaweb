package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.AssistantRequests;
import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.*;
import java.util.concurrent.*;

/** 真实 MySQL 事务与权限测试。仅模型远端返回由受控替身提供，不冒充 DeepSeek 实测。 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "ASSISTANT_INTEGRATION_TEST", matches = "true")
class AssistantIntegrationTest {
    @Autowired AssistantService service;
    @Autowired ExhibitionService exhibitions;
    @Autowired JdbcTemplate db;
    @MockitoBean AssistantModelClient model;
    long show, loan;
    static final String RESPONSE =
            "{\"title\":\"窗外的片刻\",\"body\":\"从风景作品出发，留意日常里光与水的变化。\",\"rationale\":\"依据已选作品的目录信息起草。\",\"sourceIds\":[\"60001\"]}";

    @BeforeEach
    void setup() {
        assertTrue(
                db.queryForObject("SELECT DATABASE()", String.class)
                        .startsWith("yiri_assistant_it_"),
                "必须使用隔离测试库");
        CurrentUser.set(new Actor(2, Role.CURATOR));
        when(model.configured()).thenReturn(true);
        when(model.model()).thenReturn("test-double-no-external-call");
        when(model.generate(anyString(), anyString())).thenReturn(RESPONSE);
        String code = "AIT-" + UUID.randomUUID();
        db.update(
                "INSERT INTO"
                    + " exhibition(curator_id,code,title,venue_id,entry_date,opening_date,closing_date,return_due_date,introduction,status)"
                    + " SELECT"
                    + " curator_id,?,'测试原展览',venue_id,entry_date,opening_date,closing_date,return_due_date,'测试原介绍','COLLECTING'"
                    + " FROM exhibition WHERE id=60001",
                code);
        show = db.queryForObject("SELECT id FROM exhibition WHERE code=?", Long.class, code);
        db.update(
                "INSERT INTO"
                    + " loan_order(order_no,exhibition_id,exhibit_id,provider_id,entry_date,return_due_date,status)"
                    + " SELECT ?,?,exhibit_id,provider_id,entry_date,return_due_date,'APPROVED'"
                    + " FROM loan_order WHERE id=60001",
                code,
                show);
        loan =
                db.queryForObject(
                        "SELECT id FROM loan_order WHERE exhibition_id=?", Long.class, show);
    }

    @AfterEach
    void cleanup() {
        Integer guard = db.queryForObject(
                "SELECT COUNT(*) FROM information_schema.TABLE_CONSTRAINTS"
                        + " WHERE CONSTRAINT_SCHEMA=DATABASE() AND TABLE_NAME='assistant_draft'"
                        + " AND CONSTRAINT_NAME='assistant_accept_rollback_test'",
                Integer.class);
        if (guard != null && guard > 0)
            db.execute("ALTER TABLE assistant_draft DROP CHECK assistant_accept_rollback_test");
        db.update("DELETE FROM assistant_draft WHERE exhibition_id=?", show);
        db.update("DELETE FROM resource_reservation WHERE loan_id=?", loan);
        db.update("DELETE FROM layout_assignment WHERE exhibition_id=?", show);
        db.update("DELETE FROM loan_order WHERE exhibition_id=?", show);
        db.update("DELETE FROM exhibition WHERE id=?", show);
        CurrentUser.clear();
    }

    AssistantRequests.Generate input() {
        return new AssistantRequests.Generate(
                UUID.randomUUID(), show, "PLAN", List.of(loan), "温柔、易读的邻里展览介绍");
    }

    AssistantRequests.Accept acceptance(int version) {
        return new AssistantRequests.Accept(version, 0, "人工确认的标题", "人工编辑后确认的介绍");
    }

    @Test
    void contextIsActualJoinAndScoped() {
        var c = service.context(show);
        assertEquals(1, c.sources().size());
        assertEquals(60001, c.sources().getFirst().artworkId());
        assertEquals(
                "clevelandart.org",
                java.net.URI.create(c.sources().getFirst().sourceUrl()).getHost());
        CurrentUser.set(new Actor(1, Role.PROVIDER));
        assertEquals(
                403, assertThrows(BusinessException.class, () -> service.context(show)).status());
        CurrentUser.set(new Actor(2, Role.CURATOR));
        db.update("UPDATE exhibition SET curator_id=6 WHERE id=?", show);
        assertEquals(
                404, assertThrows(BusinessException.class, () -> service.context(show)).status());
    }

    @Test
    void rejectsForeignAndRepeatedSourcesBeforeCallingModel() {
        assertThrows(
                BusinessException.class,
                () ->
                        service.generate(
                                new AssistantRequests.Generate(
                                        UUID.randomUUID(), show, "PLAN", List.of(60002L), "test")));
        assertThrows(
                BusinessException.class,
                () ->
                        service.generate(
                                new AssistantRequests.Generate(
                                        UUID.randomUUID(),
                                        show,
                                        "PLAN",
                                        List.of(loan, loan),
                                        "test")));
        verify(model, never()).generate(anyString(), anyString());
    }

    @Test
    void unconfiguredLeavesNoFakeHistory() {
        when(model.configured()).thenReturn(false);
        assertEquals(
                "AI_NOT_CONFIGURED",
                assertThrows(BusinessException.class, () -> service.generate(input())).code());
        assertEquals(0, service.history(show, 1, 5).total());
    }

    @Test
    void generatedEditedAcceptedAndDuplicateAcceptance() {
        var d = service.generate(input());
        assertEquals("GENERATED", d.status());
        var result = service.accept(d.id(), acceptance(0));
        assertEquals("ACCEPTED", result.status());
        assertTrue(result.contentJson().contains("窗外的片刻"));
        assertTrue(result.acceptedJson().contains("人工确认"));
        assertEquals(
                "人工编辑后确认的介绍",
                db.queryForObject(
                        "SELECT introduction FROM exhibition WHERE id=?", String.class, show));
        service.accept(d.id(), acceptance(0));
        assertEquals(
                1,
                db.queryForObject(
                        "SELECT version FROM exhibition WHERE id=?", Integer.class, show));
        assertThrows(
                BusinessException.class,
                () -> service.accept(d.id(), new AssistantRequests.Accept(0, 0, "其他", "不能重复覆盖")));
    }

    @Test
    void sameRequestIsIdempotentEvenConcurrently() throws Exception {
        var request = input();
        when(model.generate(anyString(), anyString()))
                .thenAnswer(
                        call -> {
                            Thread.sleep(350);
                            return RESPONSE;
                        });
        try (var executor = Executors.newFixedThreadPool(4)) {
            var tasks = new ArrayList<Callable<Long>>();
            for (int i = 0; i < 4; i++)
                tasks.add(
                        () -> {
                            CurrentUser.set(new Actor(2, Role.CURATOR));
                            try {
                                return service.generate(request).id();
                            } finally {
                                CurrentUser.clear();
                            }
                        });
            Set<Long> ids = new HashSet<>();
            for (var f : executor.invokeAll(tasks)) ids.add(f.get());
            assertEquals(1, ids.size());
        }
        verify(model, times(1)).generate(anyString(), anyString());
        assertEquals(1, service.history(show, 1, 5).total());
    }

    @Test
    void badJsonOrInventedReferenceIsRejectedAndRecorded() {
        when(model.generate(anyString(), anyString()))
                .thenReturn(RESPONSE.replace("60001", "999999"));
        assertEquals(
                "AI_INVALID_RESPONSE",
                assertThrows(BusinessException.class, () -> service.generate(input())).code());
        assertEquals("FAILED", service.history(show, 1, 5).records().getFirst().status());
        when(model.generate(anyString(), anyString())).thenReturn("not json");
        assertThrows(BusinessException.class, () -> service.generate(input()));
        assertEquals(
                "测试原介绍",
                db.queryForObject(
                        "SELECT introduction FROM exhibition WHERE id=?", String.class, show));
    }

    @Test
    void timeoutHasNoBusinessWrites() {
        when(model.generate(anyString(), anyString()))
                .thenThrow(new BusinessException(504, "AI_TIMEOUT", "test"));
        assertThrows(BusinessException.class, () -> service.generate(input()));
        assertEquals("AI_TIMEOUT", service.history(show, 1, 5).records().getFirst().errorCode());
        assertEquals(
                0,
                db.queryForObject(
                        "SELECT version FROM exhibition WHERE id=?", Integer.class, show));
    }

    @Test
    void staleVersionAndSourceChangesRejectAcceptance() {
        var d = service.generate(input());
        db.update("UPDATE exhibition SET version=version+1 WHERE id=?", show);
        assertEquals(
                "VERSION_CONFLICT",
                assertThrows(BusinessException.class, () -> service.accept(d.id(), acceptance(0)))
                        .code());
        db.update("UPDATE exhibition SET version=0 WHERE id=?", show);
        db.update("UPDATE loan_order SET status='RECEIVED',received_at=NOW() WHERE id=?", loan);
        assertThrows(BusinessException.class, () -> service.accept(d.id(), acceptance(0)));
        assertEquals("GENERATED", service.detail(d.id()).status());
    }

    @Test
    void otherCuratorCannotReadOrAcceptDraft() {
        var d = service.generate(input());
        CurrentUser.set(new Actor(6, Role.CURATOR));
        assertEquals(
                404, assertThrows(BusinessException.class, () -> service.detail(d.id())).status());
        assertEquals(
                404,
                assertThrows(BusinessException.class, () -> service.accept(d.id(), acceptance(0)))
                        .status());
    }

    @Test
    void acceptanceHistoryFailureRollsBackExhibition() {
        var d = service.generate(input());
        String key = db.queryForObject(
                "SELECT request_key FROM assistant_draft WHERE id=?", String.class, d.id());
        assertNotNull(key);
        assertTrue(key.matches("[0-9a-f-]{36}"));
        // A temporary CHECK causes a real SQL failure at the final history write.
        // Unlike a trigger on a binary-logged server, this needs no global SUPER privilege.
        db.execute(
                "ALTER TABLE assistant_draft ADD CONSTRAINT assistant_accept_rollback_test"
                        + " CHECK (request_key<>'" + key + "' OR status<>'ACCEPTED')");
        var failure = assertThrows(org.springframework.dao.DataAccessException.class,
                () -> service.accept(d.id(), acceptance(0)));
        var sqlFailure = assertInstanceOf(
                java.sql.SQLException.class, failure.getMostSpecificCause());
        assertEquals(3819, sqlFailure.getErrorCode(), "必须由本测试的 CHECK 约束产生 SQL 失败");
        assertEquals(
                "测试原介绍",
                db.queryForObject(
                        "SELECT introduction FROM exhibition WHERE id=?", String.class, show));
        assertEquals("GENERATED", service.detail(d.id()).status());
    }

    @Test
    void labelUsesExistingLayoutTransactionAndPreservesHistory() {
        exhibitions.save(
                show,
                new StudioRequests.Layout(
                        0, List.of(new StudioRequests.Assignment(loan, 60001L, "测试旧展签"))));
        var d =
                service.generate(
                        new AssistantRequests.Generate(
                                UUID.randomUUID(), show, "LABEL", List.of(loan), "简洁中文展签"));
        service.accept(d.id(), new AssistantRequests.Accept(0, 1, "睡莲（百子莲）", "测试编辑后的展签"));
        assertEquals("测试编辑后的展签", exhibitions.layout(show).items().getFirst().labelText());
        assertTrue(
                exhibitions.layout(show).history().stream()
                        .anyMatch(x -> x.labelText().equals("测试旧展签")));
        assertEquals(2, exhibitions.layout(show).layoutVersion());
    }

    @Test
    void labelNeedsAssignedUninstalledWork() {
        assertThrows(
                BusinessException.class,
                () ->
                        service.generate(
                                new AssistantRequests.Generate(
                                        UUID.randomUUID(), show, "LABEL", List.of(loan), "test")));
        verify(model, never()).generate(anyString(), anyString());
    }
}
