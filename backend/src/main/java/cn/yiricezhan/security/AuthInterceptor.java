package cn.yiricezhan.security;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.service.AuthService;

import jakarta.servlet.http.*;

import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtService jwt;
    private final AuthService auth;

    public AuthInterceptor(JwtService jwt, AuthService auth) {
        this.jwt = jwt;
        this.auth = auth;
    }

    @Override
    public boolean preHandle(
            HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 容器线程会复用：请求入口和所有退出路径都清理当前用户。
        CurrentUser.clear();
        String path = request.getServletPath();
        String method = request.getMethod();
        if (method.equals("OPTIONS")) return true;
        if (method.equals("GET")
                && (path.equals("/api/health")
                        || path.equals("/api/public/exhibitions")
                        || path.matches("/api/public/exhibitions/[1-9][0-9]*")
                        || path.matches("/api/public/media/[1-9][0-9]*"))) return true;
        if (method.equals("POST")
                && (path.equals("/api/auth/login")
                        || path.equals("/api/auth/register")
                        || path.equals("/api/public/agent/ask"))) return true;
        try {
            String header = request.getHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ") || header.length() < 8)
                throw new BusinessException(401, "AUTH_REQUIRED", "请先登录");
            // Token 只证明身份，实时从数据库核对禁用状态和角色，不信任旧角色声明。
            Actor actor = auth.actor(jwt.subject(header.substring(7)));
            CurrentUser.set(actor);
            if (handler instanceof HandlerMethod h) {
                Roles roles =
                        AnnotatedElementUtils.findMergedAnnotation(h.getMethod(), Roles.class);
                if (roles == null)
                    roles =
                            AnnotatedElementUtils.findMergedAnnotation(
                                    h.getBeanType(), Roles.class);
                if (roles != null && Arrays.stream(roles.value()).noneMatch(r -> r == actor.role()))
                    throw new BusinessException(403, "FORBIDDEN", "当前角色不能执行此操作");
            }
            return true;
        } catch (RuntimeException e) {
            CurrentUser.clear();
            throw e;
        }
    }

    @Override
    public void afterCompletion(
            HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        CurrentUser.clear();
    }
}
