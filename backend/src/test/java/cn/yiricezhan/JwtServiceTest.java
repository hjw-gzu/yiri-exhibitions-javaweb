package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.security.JwtService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;

class JwtServiceTest {
    static final String SECRET = "test-only-random-secret-32-bytes-long-000";
    final Instant now = Instant.parse("2026-11-05T00:00:00Z");
    final JwtService jwt = new JwtService(SECRET, 3600, Clock.fixed(now, ZoneOffset.UTC));

    String crafted(String subject, Instant issued, Instant expires, String issuer) {
        var builder = Jwts.builder().subject(subject).issuer(issuer);
        if (issued != null) builder.issuedAt(Date.from(issued));
        if (expires != null) builder.expiration(Date.from(expires));
        return builder.signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    void validRoundtrip() {
        assertEquals(17, jwt.subject(jwt.issue(17).token()));
    }

    @Test
    void expirationIsEnforced() {
        var e =
                assertThrows(
                        BusinessException.class,
                        () ->
                                jwt.subject(
                                        crafted(
                                                "17",
                                                now.minusSeconds(4000),
                                                now.minusSeconds(1),
                                                "yiricezhan")));
        assertEquals("TOKEN_EXPIRED", e.code());
    }

    @Test
    void validSignatureWithoutExpiryIsRejected() {
        assertThrows(
                BusinessException.class, () -> jwt.subject(crafted("17", now, null, "yiricezhan")));
    }

    @Test
    void missingIssuedAtIsRejected() {
        assertThrows(
                BusinessException.class,
                () -> jwt.subject(crafted("17", null, now.plusSeconds(300), "yiricezhan")));
    }

    @Test
    void futureIssuedAtIsRejected() {
        assertThrows(
                BusinessException.class,
                () ->
                        jwt.subject(
                                crafted(
                                        "17",
                                        now.plusSeconds(30),
                                        now.plusSeconds(300),
                                        "yiricezhan")));
    }

    @Test
    void excessiveLifetimeIsRejected() {
        assertThrows(
                BusinessException.class,
                () -> jwt.subject(crafted("17", now, now.plusSeconds(3601), "yiricezhan")));
    }

    @Test
    void wrongIssuerIsRejected() {
        assertThrows(
                BusinessException.class,
                () -> jwt.subject(crafted("17", now, now.plusSeconds(300), "another-app")));
    }

    @Test
    void signedInvalidSubjectIsRejected() {
        assertThrows(
                BusinessException.class,
                () -> jwt.subject(crafted("0", now, now.plusSeconds(300), "yiricezhan")));
    }

    @Test
    void differentSignatureIsRejected() {
        var other =
                new JwtService(
                        "different-test-only-secret-32-bytes-long",
                        3600,
                        Clock.fixed(now, ZoneOffset.UTC));
        assertThrows(BusinessException.class, () -> jwt.subject(other.issue(17).token()));
    }
}
