package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.dto.Requests;
import cn.yiricezhan.entity.UserEntity;
import cn.yiricezhan.mapper.UserMapper;
import cn.yiricezhan.security.*;
import cn.yiricezhan.vo.Views;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import org.slf4j.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private final UserMapper users;

    public UserService(UserMapper users) {
        this.users = users;
    }

    public Views.Page<Views.User> list(
            int page, int size, String keyword, Role role, Boolean enabled) {
        requireAdmin();
        var q =
                new QueryWrapper<UserEntity>()
                        .select("id", "username", "display_name", "role", "enabled", "version")
                        .and(keyword != null && !keyword.isBlank(), names ->
                                names.like("username", keyword).or().like("display_name", keyword))
                        .eq(role != null, "role", role == null ? null : role.name())
                        .eq(enabled != null, "enabled", Boolean.TRUE.equals(enabled) ? 1 : 0)
                        .orderByAsc("id");
        var result = users.selectPage(new Page<>(page, size), q);
        return new Views.Page<>(
                result.getRecords().stream().map(AuthService::view).toList(),
                result.getTotal(),
                page,
                size);
    }

    public Views.Page<Views.StaffCandidate> staff(int page, int size, String keyword) {
        Actor a = CurrentUser.require();
        if (a.role() != Role.CURATOR && a.role() != Role.ADMIN)
            throw new BusinessException(403, "FORBIDDEN", "当前角色不能查询工作人员");
        var q =
                new QueryWrapper<UserEntity>()
                        .select("id", "display_name")
                        .eq("enabled", 1)
                        .eq("role", "STAFF")
                        .like(keyword != null && !keyword.isBlank(), "display_name", keyword)
                        .orderByAsc("id");
        var result = users.selectPage(new Page<>(page, size), q);
        return new Views.Page<>(
                result.getRecords().stream()
                        .map(
                                u ->
                                        new Views.StaffCandidate(
                                                u.getId().toString(), u.getDisplayName()))
                        .toList(),
                result.getTotal(),
                page,
                size);
    }

    // 固定顺序锁住管理员，再校验操作者和目标，防止并发禁用最后一个管理员。
    @Transactional
    public Views.User update(long id, Requests.UserUpdate request) {
        requireAdmin();
        var admins = users.lockAdmins();
        var actor = users.lockById(CurrentUser.require().id());
        if (actor == null || actor.getEnabled() != 1 || !"ADMIN".equals(actor.getRole()))
            throw new BusinessException(403, "FORBIDDEN", "管理员权限已变更，请重新登录");
        var user = users.lockById(id);
        if (user == null) throw BusinessException.missing();
        if (!user.getVersion().equals(request.expectedVersion()))
            throw new BusinessException(409, "VERSION_CONFLICT", "数据已更新，请刷新后重试");
        String role = request.role() == null ? user.getRole() : request.role().name();
        int enabled = request.enabled() == null ? user.getEnabled() : (request.enabled() ? 1 : 0);
        boolean change = !role.equals(user.getRole()) || enabled != user.getEnabled();
        if (!change) throw BusinessException.guard("没有需要变更的字段");
        if (user.getRole().equals("ADMIN")
                && user.getEnabled() == 1
                && (!role.equals("ADMIN") || enabled == 0)
                && admins.size() <= 1) throw BusinessException.guard("必须保留至少一个可用管理员");
        if (users.responsibilityCount(id) > 0)
            throw BusinessException.guard("该账号仍有未结业务或保管责任，请先完成交接");
        if (users.guardedUpdate(id, role, enabled, user.getVersion()) != 1)
            throw new BusinessException(409, "VERSION_CONFLICT", "数据已更新，请刷新后重试");
        if (users.insertAudit(new cn.yiricezhan.entity.UserPermissionAudit(0, id,
                CurrentUser.require().id(), user.getRole(), user.getEnabled() == 1,
                role, enabled == 1, request.reason().trim(), null)) != 1)
            throw new IllegalStateException("Permission audit was not persisted");
        log.info(
                "User permissions updated: actorId={} targetId={} role={} enabled={}",
                CurrentUser.require().id(),
                id,
                role,
                enabled);
        return AuthService.view(users.selectById(id));
    }

    private void requireAdmin() {
        if (CurrentUser.require().role() != Role.ADMIN)
            throw new BusinessException(403, "FORBIDDEN", "需要管理员权限");
    }

    public Views.Page<cn.yiricezhan.vo.UserAuditView> audits(long id, int page, int size) {
        requireAdmin();
        if (users.selectById(id) == null) throw BusinessException.missing();
        return new Views.Page<>(users.audits(id, size, ((long) page - 1) * size),
                users.auditCount(id), page, size);
    }
}
