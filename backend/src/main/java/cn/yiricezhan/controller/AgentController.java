package cn.yiricezhan.controller;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.dto.AgentQuestion;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.AgentService;
import cn.yiricezhan.vo.AgentReply;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AgentController {
    private final AgentService service;

    public AgentController(AgentService service) {
        this.service = service;
    }

    @PostMapping("/public/agent/ask")
    @Operation(summary = "小一访客问答：检索公开展览、作品与操作指南")
    public Result<AgentReply> visit(
            @Valid @RequestBody AgentQuestion question,
            HttpServletRequest req,
            HttpServletResponse res) {
        res.setHeader("Cache-Control", "no-store");
        return Result.ok(service.ask(question, null, req.getRemoteAddr()));
    }

    @PostMapping("/agent/ask")
    @SecurityRequirement(name = "bearerAuth")
    @Roles({Role.PROVIDER, Role.CURATOR, Role.STAFF, Role.ADMIN})
    @Operation(summary = "小一业务问答：在本人可见范围查询借展、归还与异常统计")
    public Result<AgentReply> member(
            @Valid @RequestBody AgentQuestion question, HttpServletResponse res) {
        res.setHeader("Cache-Control", "no-store");
        return Result.ok(service.ask(question, CurrentUser.require(), null));
    }
}
