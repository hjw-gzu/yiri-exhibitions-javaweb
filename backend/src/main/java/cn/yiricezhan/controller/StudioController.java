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

import java.time.LocalDate;
import java.util.*;

@RestController
@Validated
@RequestMapping("/api")
@SecurityRequirement(name = "bearerAuth")
public class StudioController {
    private final StudioService s;

    public StudioController(StudioService s) {
        this.s = s;
    }

    @GetMapping("/artworks")
    @Operation(summary = "作品清单")
    public Result<Page<Art>> arts(
            @RequestParam(required = false) @Size(max = 160) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(s.arts(null, keyword, enabled, page, pageSize));
    }

    @GetMapping("/artworks/{id}")
    @Operation(summary = "作品详情")
    public Result<Art> art(@PathVariable @Positive long id) {
        return Result.ok(s.art(id));
    }

    @PostMapping("/artworks")
    @Operation(summary = "登记作品")
    @Roles({PROVIDER})
    public Result<Art> createArt(@Valid @RequestBody StudioRequests.Art d) {
        return Result.ok(s.saveArt(null, d));
    }

    @PatchMapping("/artworks/{id}")
    @Operation(summary = "更新作品")
    @Roles({PROVIDER, ADMIN})
    public Result<Art> updateArt(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Art d) {
        return Result.ok(s.saveArt(id, d));
    }

    @DeleteMapping("/artworks/{id}")
    @Operation(summary = "删除本人的未关联作品", description = "必须提供当前版本。关联实物或附件时保留作品并返回 409。")
    @Roles({PROVIDER})
    public Result<Void> deleteArt(
            @PathVariable @Positive long id, @RequestParam @PositiveOrZero int expectedVersion) {
        s.deleteArt(id, expectedVersion);
        return Result.ok(null);
    }

    @GetMapping("/exhibits")
    @Operation(summary = "实物档案")
    public Result<Page<Piece>> pieces(
            @RequestParam(required = false) Long artworkId,
            @RequestParam(required = false) String conditionStatus,
            @RequestParam(required = false) LocalDate freeFrom,
            @RequestParam(required = false) LocalDate freeTo,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(
                s.pieces(null, artworkId, conditionStatus, freeFrom, freeTo, page, pageSize));
    }

    @GetMapping("/exhibits/{id}")
    @Operation(summary = "实物详情")
    public Result<Piece> piece(@PathVariable @Positive long id) {
        return Result.ok(s.piece(id));
    }

    @PostMapping("/exhibits")
    @Operation(summary = "登记实物")
    @Roles({PROVIDER})
    public Result<Piece> createPiece(@Valid @RequestBody StudioRequests.Piece d) {
        return Result.ok(s.savePiece(null, d));
    }

    @PatchMapping("/exhibits/{id}")
    @Operation(summary = "更新实物")
    @Roles({PROVIDER, ADMIN})
    public Result<Piece> updatePiece(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Piece d) {
        return Result.ok(s.savePiece(id, d));
    }

    @PostMapping("/exhibits/{id}/condition-records")
    @Operation(summary = "记录物况")
    @Roles({PROVIDER})
    public Result<Piece> condition(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Condition d) {
        return Result.ok(s.condition(id, d));
    }

    @GetMapping("/venues")
    @Operation(summary = "场地清单")
    @Roles({CURATOR, STAFF, ADMIN})
    public Result<Page<Venue>> venues(
            @RequestParam(required = false) @Size(max = 160) String keyword,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return Result.ok(s.venues(null, keyword, enabled, page, pageSize));
    }

    @GetMapping("/venues/{id}")
    @Operation(summary = "场地详情")
    @Roles({CURATOR, STAFF, ADMIN})
    public Result<Venue> venue(@PathVariable @Positive long id) {
        return Result.ok(s.venue(id));
    }

    @PostMapping("/venues")
    @Operation(summary = "新增场地")
    @Roles({ADMIN})
    public Result<Venue> createVenue(@Valid @RequestBody StudioRequests.Venue d) {
        return Result.ok(s.saveVenue(null, d));
    }

    @PatchMapping("/venues/{id}")
    @Operation(summary = "修改场地")
    @Roles({ADMIN})
    public Result<Venue> updateVenue(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Venue d) {
        return Result.ok(s.saveVenue(id, d));
    }

    @GetMapping("/venues/{id}/slots")
    @Operation(summary = "查看展位与档期")
    @Roles({CURATOR, STAFF, ADMIN})
    public Result<List<SlotAvailability>> slots(
            @PathVariable @Positive long id,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) Long exhibitionId) {
        return Result.ok(s.slots(id, fromDate, toDate, exhibitionId));
    }

    @PostMapping("/venues/{id}/slots")
    @Operation(summary = "新增展位")
    @Roles({ADMIN})
    public Result<Slot> createSlot(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Slot d) {
        return Result.ok(s.saveSlot(null, id, d));
    }

    @PatchMapping("/slots/{id}")
    @Operation(summary = "更新展位")
    @Roles({ADMIN})
    public Result<Slot> editSlot(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Slot d) {
        return Result.ok(s.updateSlot(id, d));
    }

    @PostMapping("/exhibitions")
    @Operation(summary = "创建展览")
    @Roles({CURATOR})
    public Result<Show> createShow(@Valid @RequestBody StudioRequests.Show d) {
        return Result.ok(s.saveShow(null, d));
    }

    @GetMapping("/exhibitions/{id}")
    @Operation(summary = "展览详情")
    public Result<ShowDetail> show(@PathVariable @Positive long id) {
        return Result.ok(s.showDetail(id));
    }

    @PatchMapping("/exhibitions/{id}")
    @Operation(summary = "更新展览")
    @Roles({CURATOR})
    public Result<Show> updateShow(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Show d) {
        return Result.ok(s.saveShow(id, d));
    }

    @PutMapping("/exhibitions/{id}/members")
    @Operation(summary = "安排现场成员")
    @Roles({CURATOR})
    public Result<Show> members(
            @PathVariable @Positive long id, @Valid @RequestBody StudioRequests.Members d) {
        return Result.ok(s.members(id, d));
    }
}
