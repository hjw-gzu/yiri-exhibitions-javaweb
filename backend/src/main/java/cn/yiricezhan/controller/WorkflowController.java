package cn.yiricezhan.controller;

import static cn.yiricezhan.security.Role.*;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.dto.StudioRequests;
import cn.yiricezhan.security.Roles;
import cn.yiricezhan.service.*;
import cn.yiricezhan.vo.StudioViews.*;
import cn.yiricezhan.vo.Views.Page;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@RestController
@Validated
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
public class WorkflowController {
    private final ExhibitionService e;
    private final LoanService l;
    private final IncidentService i;
    private final UploadService u;

    public WorkflowController(
            ExhibitionService e, LoanService l, IncidentService i, UploadService u) {
        this.e = e;
        this.l = l;
        this.i = i;
        this.u = u;
    }

    @PostMapping("/exhibitions/{id}/transitions")
    @Operation(summary = "展览状态变更")
    @Roles({CURATOR})
    public Result<Show> transition(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Transition d) {
        return Result.ok(e.transition(id, key, d));
    }

    @GetMapping("/exhibitions/{id}/readiness")
    @Operation(summary = "开幕准备检查")
    @Roles({CURATOR, STAFF, ADMIN})
    public Result<Readiness> readiness(@PathVariable @Positive long id) {
        return Result.ok(e.readiness(id));
    }

    @GetMapping("/exhibitions/{id}/layout")
    @Operation(summary = "展位方案")
    @Roles({CURATOR, STAFF, ADMIN})
    public Result<Layout> layout(@PathVariable @Positive long id) {
        return Result.ok(e.layout(id));
    }

    @PutMapping("/exhibitions/{id}/layout")
    @Operation(summary = "保存整场方案")
    @Roles({CURATOR})
    public Result<Layout> save(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Layout d) {
        return Result.ok(e.save(id, d));
    }

    @PostMapping("/loans")
    @Operation(summary = "提交借展")
    @Roles({PROVIDER})
    public Result<Loan> submit(
            @RequestHeader("X-Request-Id") UUID key, @Valid @RequestBody StudioRequests.Submit d) {
        return Result.ok(l.submit(key, d));
    }

    @PostMapping("/loans/{id}/decisions")
    @Operation(summary = "借展审批")
    @Roles({CURATOR})
    public Result<Loan> decide(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Decision d) {
        return Result.ok(l.decide(id, key, d));
    }

    @PostMapping("/loans/{id}/cancellations")
    @Operation(summary = "取消借展")
    @Roles({CURATOR, PROVIDER})
    public Result<Loan> cancel(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Action d) {
        return Result.ok(l.cancel(id, key, d));
    }

    @PostMapping("/loans/{id}/receipts")
    @Operation(summary = "入场交接")
    @Roles({CURATOR, STAFF})
    public Result<Loan> receive(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Handover d) {
        return Result.ok(l.receive(id, key, d));
    }

    @PostMapping("/loans/{id}/installations")
    @Operation(summary = "确认实际安装")
    @Roles({CURATOR, STAFF})
    public Result<Loan> install(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Action d) {
        return Result.ok(l.install(id, key, d));
    }

    @PostMapping("/loans/{id}/removals")
    @Operation(summary = "记录撤下")
    @Roles({CURATOR, STAFF})
    public Result<Loan> remove(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Removal d) {
        return Result.ok(l.remove(id, key, d));
    }

    @PostMapping("/loans/{id}/withdrawals")
    @Operation(summary = "提前退展")
    @Roles({CURATOR})
    public Result<Loan> withdraw(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Withdraw d) {
        return Result.ok(l.withdraw(id, key, d));
    }

    @PostMapping("/loans/{id}/return-handovers")
    @Operation(summary = "登记归还交接")
    @Roles({CURATOR, STAFF})
    public Result<Map<String, String>> prepare(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Handover d) {
        return Result.ok(Map.of("handoverId", Long.toString(l.prepare(id, key, d))));
    }

    @PostMapping("/loans/{id}/return-confirmations")
    @Operation(summary = "物主确认归还")
    @Roles({PROVIDER})
    public Result<Loan> confirm(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Confirm d) {
        return Result.ok(l.confirm(id, key, d));
    }

    @PostMapping("/loans/{id}/custody-transfers")
    @Operation(summary = "移交保管")
    @Roles({CURATOR, STAFF})
    public Result<Loan> transfer(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Transfer d) {
        return Result.ok(l.transfer(id, key, d));
    }

    @GetMapping("/loans/{id}/timeline")
    @Operation(summary = "借展时间线")
    public Result<Page<Event>> timeline(
            @PathVariable @Positive long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(l.timeline(id, page, pageSize));
    }

    @GetMapping("/incidents")
    @Operation(summary = "异常清单")
    public Result<Page<Incident>> incidents(
            @RequestParam(required = false) Long exhibitionId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(i.list(exhibitionId, status, type, page, pageSize));
    }

    @PostMapping("/loans/{id}/incidents")
    @Operation(summary = "报告展品异常")
    @Roles({CURATOR, STAFF})
    public Result<IncidentDetail> report(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Report d) {
        return Result.ok(i.report(id, key, d));
    }

    @GetMapping("/incidents/{id}")
    @Operation(summary = "异常处理历史")
    public Result<IncidentDetail> incident(@PathVariable @Positive long id) {
        return Result.ok(i.detail(id));
    }

    @PostMapping("/incidents/{id}/records")
    @Operation(summary = "登记异常处理")
    @Roles({CURATOR, STAFF, PROVIDER})
    public Result<IncidentDetail> record(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Record d) {
        return Result.ok(i.act(id, key, d));
    }

    @PostMapping("/incidents/{id}/reviews")
    @Operation(summary = "物主复核异常")
    @Roles({PROVIDER})
    public Result<IncidentDetail> review(
            @PathVariable @Positive long id,
            @RequestHeader("X-Request-Id") UUID key,
            @Valid @RequestBody StudioRequests.Review d) {
        return Result.ok(i.review(id, key, d));
    }

    @PostMapping(value = "/files", consumes = "multipart/form-data")
    @Operation(summary = "上传受控图片")
    @Roles({CURATOR, STAFF, PROVIDER})
    public Result<FileReceipt> upload(
            @RequestPart MultipartFile file, @RequestParam String intendedPurpose)
            throws java.io.IOException {
        return Result.ok(u.store(file, intendedPurpose));
    }
}
