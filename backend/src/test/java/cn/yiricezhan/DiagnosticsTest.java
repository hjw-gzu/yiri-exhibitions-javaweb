package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import cn.yiricezhan.common.*;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.*;

class DiagnosticsTest {
    @Test
    void diagnosticsRetainCausalFramesWithoutSecretMessages() {
        var cause = new SQLException("password=private-value Token=secret SELECT sensitive", "23000", 1062);
        var failure = new IllegalStateException("private-value", cause);
        String safe = SafeDiagnostics.describe(failure);
        assertTrue(safe.contains("java.sql.SQLException"));
        assertTrue(safe.contains("SQLState=23000 vendorCode=1062"));
        assertTrue(safe.contains("DiagnosticsTest"));
        assertFalse(safe.contains("private-value"));
        assertFalse(safe.contains("Token="));
        assertFalse(safe.contains("SELECT sensitive"));
    }

    @Test
    void traceIsServerGeneratedAndRemovedAfterFailure() {
        var request = new MockHttpServletRequest();
        request.addHeader("X-Correlation-Id", "untrusted-value");
        var response = new MockHttpServletResponse();
        assertThrows(IllegalStateException.class, () -> new RequestTraceFilter().doFilter(request, response, (req, res) -> {
            assertEquals(response.getHeader("X-Correlation-Id"), MDC.get("traceId"));
            assertNotEquals("untrusted-value", MDC.get("traceId"));
            throw new IllegalStateException("test");
        }));
        assertNull(MDC.get("traceId"));
        assertDoesNotThrow(() -> java.util.UUID.fromString(response.getHeader("X-Correlation-Id")));
    }
}
