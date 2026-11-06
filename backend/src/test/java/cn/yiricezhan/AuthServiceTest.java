package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.Requests;
import cn.yiricezhan.entity.UserEntity;
import cn.yiricezhan.mapper.UserMapper;
import cn.yiricezhan.security.JwtService;
import cn.yiricezhan.service.AuthService;

import com.baomidou.mybatisplus.core.conditions.Wrapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AuthServiceTest {
    UserMapper mapper;
    BCryptPasswordEncoder encoder;
    AuthService auth;

    @BeforeEach
    void setup() {
        mapper = mock(UserMapper.class);
        encoder = new BCryptPasswordEncoder(10);
        auth = new AuthService(mapper, encoder, mock(JwtService.class));
    }

    UserEntity user() {
        UserEntity u = new UserEntity();
        u.setId(1L);
        u.setUsername("provider");
        u.setDisplayName("提供者");
        u.setPasswordHash(encoder.encode("Password2026!"));
        u.setEnabled(1);
        u.setRole("PROVIDER");
        u.setVersion(0);
        return u;
    }

    @Test
    void registrationAlwaysPersistsProviderAndBCrypt() {
        doAnswer(
                        inv -> {
                            UserEntity u = inv.getArgument(0);
                            u.setId(9L);
                            assertEquals("PROVIDER", u.getRole());
                            assertTrue(encoder.matches("Password2026!", u.getPasswordHash()));
                            assertNotEquals("Password2026!", u.getPasswordHash());
                            return 1;
                        })
                .when(mapper)
                .insert(any(UserEntity.class));
        var result = auth.register(new Requests.Register("provider", " 提供者 ", "Password2026!"));
        assertEquals("9", result.id());
        assertEquals("PROVIDER", result.role());
        assertEquals("提供者", result.displayName());
    }

    @Test
    void concurrentUniqueConstraintConflictIs409() {
        when(mapper.insert(any(UserEntity.class)))
                .thenThrow(new DuplicateKeyException("database constraint"));
        var e =
                assertThrows(
                        BusinessException.class,
                        () ->
                                auth.register(
                                        new Requests.Register("provider", "提供者", "Password2026!")));
        assertEquals(409, e.status());
    }

    @Test
    void disabledAndMissingAccountsReturnSameCredentialError() {
        var u = user();
        u.setEnabled(0);
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(u).thenReturn(null);
        var disabled =
                assertThrows(
                        BusinessException.class,
                        () -> auth.login(new Requests.Login("provider", "Password2026!")));
        var missing =
                assertThrows(
                        BusinessException.class,
                        () -> auth.login(new Requests.Login("missing", "Password2026!")));
        assertEquals(disabled.code(), missing.code());
        assertEquals(disabled.getMessage(), missing.getMessage());
        assertEquals(401, disabled.status());
    }

    @Test
    void oversizedUtf8PasswordFailsWithoutBCryptException() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(user());
        var e =
                assertThrows(
                        BusinessException.class,
                        () -> auth.login(new Requests.Login("provider", "汉".repeat(30))));
        assertEquals("INVALID_CREDENTIALS", e.code());
    }
}
