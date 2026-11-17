package cn.yiricezhan.config;

import cn.yiricezhan.security.AuthInterceptor;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.servlet.config.annotation.*;

import java.time.Clock;
import java.util.Arrays;

@Configuration
public class AppConfig implements WebMvcConfigurer {
    private final AuthInterceptor interceptor;
    private final String origins;
    private final boolean docsEnabled;

    public AppConfig(
            AuthInterceptor interceptor,
            @Value("${app.cors.allowed-origins}") String origins,
            @Value("${springdoc.api-docs.enabled}") boolean docsEnabled) {
        this.interceptor = interceptor;
        this.origins = origins;
        this.docsEnabled = docsEnabled;
    }

    @Bean
    static Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    static BCryptPasswordEncoder encoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    static MybatisPlusInterceptor mybatisPlusInterceptor() {
        var i = new MybatisPlusInterceptor();
        i.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return i;
    }

    @Override
    public void addFormatters(org.springframework.format.FormatterRegistry registry) {
        registry.addConverter(
                String.class,
                java.util.UUID.class,
                raw -> {
                    java.util.UUID id = java.util.UUID.fromString(raw);
                    if (!id.toString().equalsIgnoreCase(raw))
                        throw new IllegalArgumentException("Invalid request UUID");
                    return id;
                });
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor).addPathPatterns("/api/**");
        // Knife4j 是静态页面，仅关闭文档 JSON 仍会暴露 UI，因此同时封闭静态入口。
        if (!docsEnabled)
            registry.addInterceptor(
                            new org.springframework.web.servlet.HandlerInterceptor() {
                                @Override
                                public boolean preHandle(
                                        jakarta.servlet.http.HttpServletRequest req,
                                        jakarta.servlet.http.HttpServletResponse res,
                                        Object handler) {
                                    throw cn.yiricezhan.common.BusinessException.missing();
                                }
                            })
                    .addPathPatterns(
                            "/doc.html",
                            "/webjars/**",
                            "/swagger-ui/**",
                            "/swagger-ui.html",
                            "/v3/api-docs/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!origins.isBlank()) {
            String[] allowed =
                    Arrays.stream(origins.split(","))
                            .map(String::trim)
                            .filter(s -> !s.isEmpty())
                            .toArray(String[]::new);
            if (Arrays.stream(allowed).anyMatch(s -> s.contains("*")))
                throw new IllegalArgumentException("CORS requires explicit allowed origins");
            registry.addMapping("/api/**")
                    .allowedOrigins(allowed)
                    .allowedMethods("GET", "POST", "PATCH", "PUT", "DELETE", "OPTIONS")
                    .allowedHeaders("Authorization", "Content-Type", "X-Request-Id")
                    .exposedHeaders("X-Correlation-Id")
                    .allowCredentials(false)
                    .maxAge(600);
        }
    }
}
