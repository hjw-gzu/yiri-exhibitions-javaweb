package cn.yiricezhan.controller;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.dto.AssistantRequests;
import cn.yiricezhan.entity.AssistantDraft;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.AssistantService;
import cn.yiricezhan.vo.AssistantViews.*;
import cn.yiricezhan.vo.Views.Page;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/api/assistant")
@Roles({Role.CURATOR})
@SecurityRequirement(name = "bearerAuth")
public class AssistantController {
    private final AssistantService service;

    public AssistantController(AssistantService service) {
        this.service = service;
    }

    @GetMapping("/status")
    @Operation(summary = "策展助理服务状态，不返回凭据")
    public Result<Availability> status() {
        return Result.ok(service.availability());
    }

    @GetMapping("/exhibitions/{id}/context")
    @Operation(summary = "读取本人展览可用于策展的作品资料")
    public Result<Context> context(@PathVariable @Positive long id) {
        return Result.ok(service.context(id));
    }

    @GetMapping("/drafts")
    @Operation(summary = "分页查询本人策展草稿历史")
    public Result<Page<AssistantDraft>> history(
            @RequestParam @Positive long exhibitionId,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(service.history(exhibitionId, page, pageSize));
    }

    @GetMapping("/drafts/{id}")
    @Operation(summary = "读取本人草稿与引用资料")
    public Result<AssistantDraft> detail(@PathVariable @Positive long id) {
        return Result.ok(service.detail(id));
    }

    @PostMapping("/drafts")
    @Operation(summary = "生成策展方案或展签草稿，同请求编号幂等")
    public Result<AssistantDraft> generate(@Valid @RequestBody AssistantRequests.Generate input) {
        return Result.ok(service.generate(input));
    }

    @PostMapping("/drafts/{id}/acceptance")
    @Operation(summary = "确认并原子采用草稿，检查权限与版本")
    public Result<AssistantDraft> accept(
            @PathVariable @Positive long id, @Valid @RequestBody AssistantRequests.Accept input) {
        return Result.ok(service.accept(id, input));
    }
}
