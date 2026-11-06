package cn.yiricezhan.controller;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.service.CatalogService;
import cn.yiricezhan.vo.Views;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import jakarta.validation.constraints.*;

import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api")
@Validated
public class CatalogController {
    private final CatalogService catalog;

    private final cn.yiricezhan.service.LoanService workflow;

    public CatalogController(CatalogService catalog, cn.yiricezhan.service.LoanService workflow) {
        this.catalog = catalog;
        this.workflow = workflow;
    }

    @GetMapping("/health")
    @Operation(summary = "健康与数据库连通探针")
    @ApiResponse(responseCode = "200", description = "数据库可用，状态 UP", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "503", description = "数据库不可用，状态 DOWN", useReturnTypeSchema = true)
    public ResponseEntity<Result<Views.Health>> health() {
        boolean healthy = catalog.healthy();
        return ResponseEntity.status(healthy ? 200 : 503)
                .body(
                        healthy
                                ? Result.ok(new Views.Health("UP"))
                                : Result.error(
                                        "SERVICE_UNAVAILABLE",
                                        "数据库暂不可用",
                                        new Views.Health("DOWN")));
    }

    @GetMapping("/public/exhibitions")
    @Operation(summary = "公开展览分页")
    public Result<Views.Page<Views.PublicExhibition>> publicList(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @Size(max = 160) String keyword,
            @RequestParam(required = false) LocalDate openingFrom,
            @RequestParam(required = false) LocalDate openingTo) {
        return Result.ok(catalog.publicList(page, pageSize, keyword, openingFrom, openingTo));
    }

    @GetMapping("/public/exhibitions/{id}")
    @Operation(summary = "公开展览详情与获授权作品")
    public Result<Views.PublicExhibition> detail(@PathVariable @Positive long id) {
        return Result.ok(catalog.publicDetail(id));
    }

    @GetMapping("/exhibitions")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "按当前角色过滤展览")
    public Result<Views.Page<Views.Exhibition>> exhibitions(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @Size(max = 160) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) LocalDate openingFrom,
            @RequestParam(required = false) LocalDate openingTo) {
        return Result.ok(
                catalog.exhibitions(page, pageSize, keyword, status, openingFrom, openingTo));
    }

    @GetMapping("/loans")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "归属过滤的多条件借展分页与JOIN")
    public Result<Views.Page<Views.Loan>> loans(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) @Size(max = 160) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @Positive Long exhibitionId,
            @RequestParam(required = false) LocalDate entryFrom,
            @RequestParam(required = false) LocalDate entryTo,
            @RequestParam(required = false) Boolean overdue) {
        return Result.ok(
                catalog.loans(
                        page,
                        pageSize,
                        keyword,
                        status,
                        exhibitionId,
                        entryFrom,
                        entryTo,
                        overdue));
    }

    @GetMapping("/loans/{id}")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "读取有权限的借展详情")
    public Result<cn.yiricezhan.vo.StudioViews.LoanDossier> loan(@PathVariable @Positive long id) {
        return Result.ok(workflow.dossier(catalog.loan(id)));
    }

    @GetMapping("/statistics/loan-states")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "当前可见借展状态分组")
    public Result<Views.StateStats> states(
            @RequestParam(required = false) @Positive Long exhibitionId,
            @RequestParam(required = false) LocalDate entryFrom,
            @RequestParam(required = false) LocalDate entryTo) {
        return Result.ok(catalog.states(exhibitionId, entryFrom, entryTo));
    }

    @GetMapping("/statistics/operations")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "交接归还超期异常汇总")
    public Result<Views.Operations> operations(
            @RequestParam(required = false) @Positive Long exhibitionId,
            @RequestParam(required = false) LocalDate entryFrom,
            @RequestParam(required = false) LocalDate entryTo) {
        return Result.ok(catalog.operations(exhibitionId, entryFrom, entryTo));
    }
}
