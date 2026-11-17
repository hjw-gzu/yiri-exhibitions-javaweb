package cn.yiricezhan.controller;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.dto.Requests;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.UserService;
import cn.yiricezhan.vo.Views;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Validated
@SecurityRequirement(name = "bearerAuth")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    @GetMapping("/users")
    @Roles(Role.ADMIN)
    @Operation(summary = "管理员分页查询用户")
    public Result<Views.Page<Views.User>> list(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) @Size(max = 80) String keyword,
            @RequestParam(required = false) Role role,
            @RequestParam(required = false) Boolean enabled) {
        return Result.ok(users.list(page, pageSize, keyword, role, enabled));
    }

    @PatchMapping("/users/{id}")
    @Roles(Role.ADMIN)
    @Operation(summary = "调整角色或启用状态，检查未结责任和最后管理员")
    public Result<Views.User> update(
            @PathVariable @Positive long id, @Valid @RequestBody Requests.UserUpdate request) {
        return Result.ok(users.update(id, request));
    }

    @GetMapping("/staff-candidates")
    @Roles({Role.CURATOR, Role.ADMIN})
    @Operation(summary = "可分配工作人员候选")
    public Result<Views.Page<Views.StaffCandidate>> staff(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int pageSize,
            @RequestParam(required = false) @Size(max = 80) String keyword) {
        return Result.ok(users.staff(page, pageSize, keyword));
    }

    @GetMapping("/users/{id}/permission-audits")
    @Roles(Role.ADMIN)
    @Operation(summary = "分页读取账号权限调整记录")
    public Result<Views.Page<cn.yiricezhan.vo.UserAuditView>> audits(
            @PathVariable @Positive long id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int pageSize) {
        return Result.ok(users.audits(id, page, pageSize));
    }
}
