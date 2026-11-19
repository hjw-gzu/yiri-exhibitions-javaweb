package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;

import cn.yiricezhan.mapper.WorkflowMapper;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** 用隔离库中的一笔待签收和一笔已归还借展核对交接双方、登记人与实际签收时间。 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "ASSISTANT_INTEGRATION_TEST", matches = "true")
class HandoverDossierIntegrationTest {
    @Autowired WorkflowMapper workflow;

    @Test
    void aPendingReturnKeepsItsRecordWithoutNamingASigner() {
        var pending = workflow.handovers(19).stream()
                .filter(record -> record.kind().equals("RETURN")).findFirst().orElseThrow();
        assertEquals("周望", pending.fromName());
        assertEquals("周望", pending.recordedByName());
        assertNotEquals(pending.fromName(), pending.toName());
        assertNotNull(pending.happenedAt());
        assertNull(pending.confirmedBy());
        assertNull(pending.confirmedByName());
        assertNull(pending.confirmedAt());
    }

    @Test
    void aSignedReturnSeparatesTheOwnerFromTheRecorder() {
        var records = workflow.handovers(21);
        assertEquals(2, records.size());
        var incoming = records.getFirst();
        var outgoing = records.getLast();
        assertEquals("RECEIVE", incoming.kind());
        assertEquals("林照", incoming.fromName());
        assertEquals("周望", incoming.toName());
        assertEquals("RETURN", outgoing.kind());
        assertEquals("周望", outgoing.fromName());
        assertEquals("林照", outgoing.toName());
        assertEquals("周望", outgoing.recordedByName());
        assertEquals("林照", outgoing.confirmedByName());
        assertEquals(1L, outgoing.confirmedBy());
        assertTrue(outgoing.confirmedAt().isAfter(outgoing.happenedAt()));
    }
}
