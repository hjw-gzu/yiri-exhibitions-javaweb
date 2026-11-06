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
}
