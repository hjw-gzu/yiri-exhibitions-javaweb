package cn.yiricezhan.validation;

import io.jsonwebtoken.Jwts;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;

class CryptoCompatibilityTest {
    @Test void passwordHashRoundTrip() {
        var encoder = new BCryptPasswordEncoder();
        var raw = java.util.UUID.randomUUID().toString();
        var encoded = encoder.encode(raw);
        assertTrue(encoder.matches(raw, encoded));
        assertFalse(encoder.matches(raw + "wrong", encoded));
    }
    @Test void jwtSignAndVerifyAndRejectAnotherKey() {
        SecretKey key = Jwts.SIG.HS256.key().build();
        String token = Jwts.builder().subject("validation-user").signWith(key).compact();
        assertEquals("validation-user", Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload().getSubject());
        SecretKey other = Jwts.SIG.HS256.key().build();
        assertThrows(io.jsonwebtoken.security.SignatureException.class,
            () -> Jwts.parser().verifyWith(other).build().parseSignedClaims(token));
    }
}
