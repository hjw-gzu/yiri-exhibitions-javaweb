package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.AgentQuestion;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.*;
import cn.yiricezhan.vo.Views.*;

import com.fasterxml.jackson.databind.*;

import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;

import java.time.*;
import java.util.*;

class AgentServiceTest {
    private final ObjectMapper json = new ObjectMapper();
    private final CatalogService catalog = mock(CatalogService.class);
    private final AssistantModelClient client = mock(AssistantModelClient.class);
    private final AgentService agent =
            new AgentService(new AgentTools(catalog), client, json, Clock.systemUTC(), 2);
    private final Actor member = new Actor(7, Role.PROVIDER);

    private AgentQuestion ask(String s) {
        return new AgentQuestion(s, List.of(), null, null, null, false);
    }

    private JsonNode call(String method, String args) {
        var c = json.createObjectNode();
        var tool = c.putArray("tool_calls").addObject();
        tool.put("id", "call_x");
        tool.putObject("function").put("name", method).put("arguments", args);
        return c;
    }

    @BeforeEach
    void setUp() {
        when(client.configured()).thenReturn(true);
        when(client.model()).thenReturn("model");
    }

    @AfterEach
    void clear() {
        CurrentUser.clear();
    }

    @Test
    void toolResultGoesToNextTurn() {
        when(client.turn(anyList(), anyList(), anyInt()))
                .thenReturn(call("find_shows", "{\"keyword\":\"花鸟\"}"))
                .thenAnswer(
                        invocation -> {
                            List<Map<String, Object>> turns = invocation.getArgument(0);
                            assertEquals("call_x", turns.getLast().get("tool_call_id"));
                            assertTrue(turns.getLast().get("content").toString().contains("没有找到"));
                            return json.createObjectNode().put("content", "没有找到");
                        });
        var result = agent.ask(ask("花鸟"), null, "guest");
        assertEquals("agent", result.mode());
        verify(catalog).searchPublic("花鸟");
    }

    @Test
    void guestCannotRequestLoans() {
        when(client.turn(anyList(), anyList(), anyInt()))
                .thenReturn(call("my_loans", "{\"loanId\":1}"));
        assertEquals("login", agent.ask(ask("借展进度"), null, "guest").cards().getFirst().kind());
        verifyNoInteractions(catalog);
    }

    @Test
    void sensitiveResultStaysLocal() {
        CurrentUser.set(member);
        when(client.turn(anyList(), anyList(), anyInt())).thenReturn(call("my_overview", "{}"));
        when(catalog.operations(null, null, null)).thenReturn(new Operations(13, 8, 2, 0, 1));
        assertTrue(agent.ask(ask("我的统计"), member, null).answer().contains("13 笔"));
        verify(client, times(1)).turn(anyList(), anyList(), anyInt());
    }

    @Test
    void noWriteTool() {
        when(client.turn(anyList(), anyList(), anyInt())).thenReturn(call("approve", "{}"));
        var reply = agent.ask(ask("请审批"), null, "g");
        assertEquals("local", reply.mode());
        verifyNoInteractions(catalog);
    }

    @Test
    void neverReturnAnUngroundedAnswer() {
        when(client.turn(anyList(), anyList(), anyInt()))
                .thenReturn(json.createObjectNode().put("content", "已批准"));
        var r = agent.ask(ask("如何借展"), null, "g");
        assertEquals("local", r.mode());
        assertFalse(r.answer().contains("已批准"));
    }

    @Test
    void serviceLimitFallsBackToLocal() {
        when(client.turn(anyList(), anyList(), anyInt())).thenReturn(call("my_loans", "{}"));
        for (int i = 0; i < 2; i++) agent.ask(ask("我的借展"), null, "d");
        assertEquals("local", agent.ask(ask("我的借展"), null, "d").mode());
        verify(client, times(2)).turn(anyList(), anyList(), anyInt());
    }

    @Test
    void obviousCredentialsDoNotReachModel() {
        assertThrows(BusinessException.class, () -> agent.ask(ask("密码：测试保密信息"), null, "guest"));
        var fromContext =
                new AgentQuestion("继续", null, null, null, java.util.List.of("密码：测试保密信息"), false);
        assertThrows(BusinessException.class, () -> agent.ask(fromContext, null, "guest"));
        verifyNoInteractions(client);
    }

    @Test
    void onlyVisitorPostBypassesAuthentication() {
        var interceptor = new AuthInterceptor(mock(JwtService.class), mock(AuthService.class));
        var req = new MockHttpServletRequest();
        req.setMethod("POST");
        req.setServletPath("/api/public/agent/ask");
        assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
        req.setServletPath("/api/agent/ask");
        assertEquals(
                401,
                assertThrows(
                                BusinessException.class,
                                () ->
                                        interceptor.preHandle(
                                                req, new MockHttpServletResponse(), new Object()))
                        .status());
    }
}
