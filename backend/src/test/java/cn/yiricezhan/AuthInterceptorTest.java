package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.AuthService;

import org.junit.jupiter.api.*;
import org.springframework.mock.web.*;
import org.springframework.web.method.HandlerMethod;

class AuthInterceptorTest {
    JwtService jwt = mock(JwtService.class);
    AuthService auth = mock(AuthService.class);
    AuthInterceptor interceptor = new AuthInterceptor(jwt, auth);

    static class Endpoints {
        @Roles(Role.ADMIN)
        public void administrator() {}

        public void authenticated() {}
    }

    MockHttpServletRequest request(String method, String path, boolean token) {
        var r = new MockHttpServletRequest(method, path);
        r.setServletPath(path);
        if (token) r.addHeader("Authorization", "Bearer test");
        return r;
    }

    @AfterEach
    void clear() {
        CurrentUser.clear();
    }

    @Test
    void publicGetIsOpenButPostIsNot() {
        assertTrue(
                interceptor.preHandle(
                        request("GET", "/api/public/exhibitions", false),
                        new MockHttpServletResponse(),
                        new Object()));
        assertThrows(
                BusinessException.class,
                () ->
                        interceptor.preHandle(
                                request("POST", "/api/public/exhibitions", false),
                                new MockHttpServletResponse(),
                                new Object()));
        verifyNoInteractions(auth);
    }

    @Test
    void roleFailureClearsThreadLocal() throws Exception {
        when(jwt.subject("test")).thenReturn(1L);
        when(auth.actor(1)).thenReturn(new Actor(1, Role.PROVIDER));
        var e =
                assertThrows(
                        BusinessException.class,
                        () ->
                                interceptor.preHandle(
                                        request("GET", "/api/users", true),
                                        new MockHttpServletResponse(),
                                        new HandlerMethod(new Endpoints(), "administrator")));
        assertEquals(403, e.status());
        assertThrows(BusinessException.class, CurrentUser::require);
    }

    @Test
    void completionClearsIdentityEvenAfterFailure() throws Exception {
        when(jwt.subject("test")).thenReturn(1L);
        when(auth.actor(1)).thenReturn(new Actor(1, Role.CURATOR));
        var r = request("GET", "/api/auth/me", true);
        var h = new HandlerMethod(new Endpoints(), "authenticated");
        interceptor.preHandle(r, new MockHttpServletResponse(), h);
        assertEquals(Role.CURATOR, CurrentUser.require().role());
        interceptor.afterCompletion(r, new MockHttpServletResponse(), h, new RuntimeException());
        assertThrows(BusinessException.class, CurrentUser::require);
    }

    @Test
    void disabledUserIsRecheckedAndRejected() {
        when(jwt.subject("test")).thenReturn(1L);
        when(auth.actor(1)).thenThrow(new BusinessException(401, "TOKEN_INVALID", "无效"));
        assertThrows(
                BusinessException.class,
                () ->
                        interceptor.preHandle(
                                request("GET", "/api/auth/me", true),
                                new MockHttpServletResponse(),
                                new Object()));
        verify(auth).actor(1);
        assertThrows(BusinessException.class, CurrentUser::require);
    }
}
