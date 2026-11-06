package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.Requests;
import cn.yiricezhan.entity.UserEntity;
import cn.yiricezhan.mapper.UserMapper;
import cn.yiricezhan.security.*;
import cn.yiricezhan.vo.Views;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;

import org.slf4j.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private final UserMapper users;
    private final BCryptPasswordEncoder encoder;
    private final JwtService jwt;
    private final String dummyHash;

    public AuthService(UserMapper users, BCryptPasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public Views.User register(Requests.Register request) {
        UserEntity u = new UserEntity();
        u.setUsername(request.username());
        u.setDisplayName(request.displayName().strip());
        u.setPasswordHash(encoder.encode(request.password()));
        u.setRole("PROVIDER");
        u.setEnabled(1);
        u.setVersion(0);
        try {
            users.insert(u);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(409, "DUPLICATE_SUBMISSION", "用户名已存在");
        }
        log.info("Account registered: userId={} role=PROVIDER", u.getId());
        return view(u);
    }

    public Views.Login login(Requests.Login request) {
        UserEntity u =
                users.selectOne(new QueryWrapper<UserEntity>().eq("username", request.username()));
        String hash = u == null ? dummyHash : u.getPasswordHash();
        boolean matches =
                request.password().getBytes(StandardCharsets.UTF_8).length <= 72
                        && encoder.matches(request.password(), hash);
        if (u == null || u.getEnabled() != 1 || !matches)
            throw new BusinessException(401, "INVALID_CREDENTIALS", "账号或密码错误");
        var token = jwt.issue(u.getId());
        log.info("Login succeeded: userId={}", u.getId());
        return new Views.Login(token.token(), "Bearer", token.expiresAt(), view(u));
    }

    public Actor actor(long id) {
        UserEntity u = users.selectById(id);
        if (u == null || u.getEnabled() != 1)
            throw new BusinessException(401, "TOKEN_INVALID", "登录凭证无效");
        return new Actor(id, Role.valueOf(u.getRole()));
    }

    public Views.User me() {
        UserEntity u = users.selectById(CurrentUser.require().id());
        if (u == null || u.getEnabled() != 1)
            throw new BusinessException(401, "TOKEN_INVALID", "登录凭证无效");
        return view(u);
    }

    public static Views.User view(UserEntity u) {
        return new Views.User(
                u.getId().toString(),
                u.getUsername(),
                u.getDisplayName(),
                u.getRole(),
                u.getEnabled() == 1,
                u.getVersion());
    }
}
