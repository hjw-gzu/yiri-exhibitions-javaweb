package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.Requests;
import cn.yiricezhan.entity.UserEntity;
import cn.yiricezhan.mapper.UserMapper;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.UserService;

import org.junit.jupiter.api.*;

import java.util.List;

class UserServiceTest {
    UserMapper mapper = mock(UserMapper.class);
    UserService service = new UserService(mapper);

    UserEntity user(long id, String role) {
        UserEntity u = new UserEntity();
        u.setId(id);
        u.setEnabled(1);
        u.setRole(role);
        u.setVersion(0);
        return u;
    }

    @BeforeEach
    void actor() {
        CurrentUser.set(new Actor(4, Role.ADMIN));
        when(mapper.lockById(4)).thenReturn(user(4, "ADMIN"));
    }

    @AfterEach
    void clear() {
        CurrentUser.clear();
    }

    @Test
    void lastAdminCannotBeDisabled() {
        when(mapper.lockAdmins()).thenReturn(List.of(user(4, "ADMIN")));
        var e =
                assertThrows(
                        BusinessException.class,
                        () -> service.update(4, new Requests.UserUpdate(0, null, false, "停用测试")));
        assertEquals(409, e.status());
        verify(mapper, never()).guardedUpdate(anyLong(), anyString(), anyInt(), anyInt());
    }

    @Test
    void unfinishedResponsibilityBlocksRoleChange() {
        when(mapper.lockAdmins()).thenReturn(List.of(user(4, "ADMIN")));
        when(mapper.lockById(2)).thenReturn(user(2, "CURATOR"));
        when(mapper.responsibilityCount(2)).thenReturn(1L);
        var e =
                assertThrows(
                        BusinessException.class,
                        () ->
                                service.update(
                                        2, new Requests.UserUpdate(0, Role.STAFF, null, "角色测试")));
        assertEquals(409, e.status());
        verify(mapper, never()).guardedUpdate(anyLong(), anyString(), anyInt(), anyInt());
    }

    @Test
    void staleVersionIsRejected() {
        when(mapper.lockAdmins()).thenReturn(List.of(user(4, "ADMIN")));
        when(mapper.lockById(2)).thenReturn(user(2, "CURATOR"));
        var e =
                assertThrows(
                        BusinessException.class,
                        () -> service.update(2, new Requests.UserUpdate(1, null, false, "版本测试")));
        assertEquals("VERSION_CONFLICT", e.code());
    }

    @Test
    void revokedAdministratorCannotWriteAfterWaitingForLock() {
        when(mapper.lockById(4)).thenReturn(user(4, "PROVIDER"));
        var e =
                assertThrows(
                        BusinessException.class,
                        () -> service.update(2, new Requests.UserUpdate(0, null, false, "测试")));
        assertEquals(403, e.status());
    }

    @Test
    void auditRecordsActorBeforeAfterAndReason() {
        when(mapper.lockAdmins()).thenReturn(List.of(user(4, "ADMIN")));
        when(mapper.lockById(8)).thenReturn(user(8, "PROVIDER"));
        when(mapper.guardedUpdate(8, "STAFF", 1, 0)).thenReturn(1);
        when(mapper.insertAudit(any())).thenReturn(1);
        when(mapper.selectById(8L)).thenReturn(user(8, "STAFF"));
        service.update(8, new Requests.UserUpdate(0, Role.STAFF, true, "  负责新展现场交接  "));
        var captured = org.mockito.ArgumentCaptor.forClass(cn.yiricezhan.entity.UserPermissionAudit.class);
        verify(mapper).insertAudit(captured.capture());
        var audit = captured.getValue();
        assertEquals(4, audit.actorId());
        assertEquals(8, audit.targetUserId());
        assertEquals("PROVIDER", audit.beforeRole());
        assertEquals("STAFF", audit.afterRole());
        assertTrue(audit.beforeEnabled());
        assertTrue(audit.afterEnabled());
        assertEquals("负责新展现场交接", audit.reason());
    }

    @Test
    void staleWriteCannotLeaveAudit() {
        when(mapper.lockAdmins()).thenReturn(List.of(user(4, "ADMIN")));
        when(mapper.lockById(8)).thenReturn(user(8, "PROVIDER"));
        when(mapper.guardedUpdate(8, "STAFF", 1, 0)).thenReturn(0);
        assertThrows(BusinessException.class, () -> service.update(8, new Requests.UserUpdate(0, Role.STAFF, true, "修改")));
        verify(mapper, never()).insertAudit(any());
    }

    @Test
    void auditWriteFailureIsNotTreatedAsSuccessfulUpdate() {
        when(mapper.lockAdmins()).thenReturn(List.of(user(4, "ADMIN")));
        when(mapper.lockById(8)).thenReturn(user(8, "PROVIDER"));
        when(mapper.guardedUpdate(8, "STAFF", 1, 0)).thenReturn(1);
        when(mapper.insertAudit(any())).thenReturn(0);
        assertThrows(IllegalStateException.class, () -> service.update(8, new Requests.UserUpdate(0, Role.STAFF, true, "修改")));
    }

    @Test
    void providerCannotReadPermissionAudit() {
        CurrentUser.set(new Actor(1, Role.PROVIDER));
        assertEquals(403, assertThrows(BusinessException.class, () -> service.audits(1, 1, 10)).status());
        verify(mapper, never()).audits(anyLong(), anyInt(), anyLong());
    }
}
