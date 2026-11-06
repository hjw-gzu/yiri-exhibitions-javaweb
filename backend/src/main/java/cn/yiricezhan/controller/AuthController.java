package cn.yiricezhan.controller;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.dto.Requests;
import cn.yiricezhan.service.AuthService;
import cn.yiricezhan.vo.Views;

import io.swagger.v3.oas.annotations.Operation;

import jakarta.validation.Valid;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/register")
    @Operation(summary = "注册作品提供者")
    public ResponseEntity<Result<Views.User>> register(
            @Valid @RequestBody Requests.Register request) {
        return ResponseEntity.status(201).body(Result.ok(auth.register(request)));
    }

    @PostMapping("/login")
    @Operation(summary = "登录签发JWT")
    public Result<Views.Login> login(@Valid @RequestBody Requests.Login request) {
        return Result.ok(auth.login(request));
    }

    @GetMapping("/me")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "当前有效用户")
    public Result<Views.User> me() {
        return Result.ok(auth.me());
    }
}
