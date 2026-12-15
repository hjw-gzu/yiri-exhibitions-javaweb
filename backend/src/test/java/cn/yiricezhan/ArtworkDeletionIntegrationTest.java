package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.StudioService;
import cn.yiricezhan.vo.StudioViews.Art;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** 在独立 MySQL 库中检查归属、版本、关联保护和实际删除结果，逐例回滚。 */
@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "ASSISTANT_INTEGRATION_TEST", matches = "true")
class ArtworkDeletionIntegrationTest {
    @Autowired StudioService studio;
    @Autowired JdbcTemplate db;
    Art draft;

    @BeforeEach
    void prepare() {
        assertTrue(db.queryForObject("SELECT DATABASE()", String.class).startsWith("yiri_assistant_it_"));
        CurrentUser.set(new Actor(1, Role.PROVIDER));
        draft = studio.saveArt(null, new StudioRequests.Art(
                "河畔初稿", "林照", "ILLUSTRATION", "", "", "", null, null, true, null));
    }

    @AfterEach
    void clear() {
        CurrentUser.clear();
    }

    private void denied(Art art, int version, String code) {
        var ex = assertThrows(BusinessException.class, () -> studio.deleteArt(art.id(), version));
        assertEquals(code, ex.code());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM artwork WHERE id=?", Integer.class, art.id()));
    }

    @Test
    void deleteOnceAndHideMissingId() {
        studio.deleteArt(draft.id(), draft.version());
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM artwork WHERE id=?", Integer.class, draft.id()));
        assertEquals(404, assertThrows(BusinessException.class,
                () -> studio.deleteArt(draft.id(), draft.version())).status());
    }

    @Test
    void anotherProviderCannotReadExistence() {
        CurrentUser.set(new Actor(1001, Role.PROVIDER));
        denied(draft, draft.version(), "NOT_FOUND");
    }

    @Test
    void aCuratorCannotDelete() {
        CurrentUser.set(new Actor(2, Role.CURATOR));
        denied(draft, draft.version(), "FORBIDDEN");
    }

    @Test
    void staleEditorCannotDeleteNewerRevision() {
        db.update("UPDATE artwork SET version=version+1 WHERE id=?", draft.id());
        denied(draft, draft.version(), "VERSION_CONFLICT");
    }

    @Test
    void physicalExhibitsArePreserved() {
        long id = db.queryForObject("SELECT MIN(artwork_id) FROM exhibit WHERE owner_id=1", Long.class);
        var art = studio.art(id);
        denied(art, art.version(), "BUSINESS_GUARD_FAILED");
    }

    @Test
    void anImageAlonePreventsDeletion() {
        assertEquals(1, db.update("UPDATE attachment SET artwork_id=? WHERE purpose='ARTWORK_PROMO' LIMIT 1", draft.id()));
        denied(draft, draft.version(), "BUSINESS_GUARD_FAILED");
    }
}
