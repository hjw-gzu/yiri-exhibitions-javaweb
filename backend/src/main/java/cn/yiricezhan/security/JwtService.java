package cn.yiricezhan.security;

import cn.yiricezhan.common.BusinessException;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Date;

import javax.crypto.SecretKey;

@Service
public class JwtService {
    private final SecretKey key;
    private final long ttl;
    private final Clock clock;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.ttl-seconds}") long ttl,
            Clock clock) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32)
            throw new IllegalArgumentException("JWT_SECRET must contain at least 32 UTF-8 bytes");
        if (ttl < 60 || ttl > 86400)
            throw new IllegalArgumentException("JWT TTL must be 60..86400 seconds");
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.ttl = ttl;
        this.clock = clock;
    }

    public record IssuedToken(String token, Instant expiresAt) {}

    public IssuedToken issue(long id) {
        Instant now = clock.instant(), expires = now.plusSeconds(ttl);
        String token =
                Jwts.builder()
                        .issuer("yiricezhan")
                        .subject(Long.toString(id))
                        .issuedAt(Date.from(now))
                        .expiration(Date.from(expires))
                        .signWith(key)
                        .compact();
        return new IssuedToken(token, expires);
    }

    public long subject(String token) {
        try {
            Claims claims =
                    Jwts.parser()
                            .verifyWith(key)
                            .requireIssuer("yiricezhan")
                            .clock(() -> Date.from(clock.instant()))
                            .build()
                            .parseSignedClaims(token)
                            .getPayload();
            // JJWT verifies an existing expiration; the application must also require it to exist.
            Date issued = claims.getIssuedAt(), expires = claims.getExpiration();
            if (issued == null
                    || expires == null
                    || issued.toInstant().isAfter(clock.instant())
                    || !expires.after(issued)
                    || Duration.between(issued.toInstant(), expires.toInstant()).getSeconds() > ttl)
                throw new IllegalArgumentException();
            String subject = claims.getSubject();
            if (subject == null || !subject.matches("[1-9][0-9]*"))
                throw new IllegalArgumentException();
            long id = Long.parseLong(subject);
            return id;
        } catch (ExpiredJwtException e) {
            throw new BusinessException(401, "TOKEN_EXPIRED", "登录已过期，请重新登录");
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(401, "TOKEN_INVALID", "登录凭证无效");
        }
    }
}
