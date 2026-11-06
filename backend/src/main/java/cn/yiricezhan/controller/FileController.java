package cn.yiricezhan.controller;

import cn.yiricezhan.common.Result;
import cn.yiricezhan.service.FileService;
import cn.yiricezhan.vo.Views;

import io.swagger.v3.oas.annotations.Operation;

import jakarta.validation.constraints.Positive;

import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@Validated
public class FileController {
    private final FileService files;

    public FileController(FileService files) {
        this.files = files;
    }

    @GetMapping("/public/media/{id}")
    @Operation(summary = "每次校验公开条件的宣传图片")
    public ResponseEntity<Resource> publicImage(@PathVariable @Positive long id) {
        return content(files.publicContent(id));
    }

    @GetMapping("/files/{id}")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "受控附件元数据")
    public Result<Views.File> metadata(@PathVariable @Positive long id) {
        return Result.ok(files.metadata(id));
    }

    @GetMapping("/files/{id}/content")
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "有归属权限的私有图片")
    public ResponseEntity<Resource> privateImage(@PathVariable @Positive long id) {
        return content(files.privateContent(id));
    }

    private ResponseEntity<Resource> content(FileService.Download file) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(file.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(file.resource());
    }
}
