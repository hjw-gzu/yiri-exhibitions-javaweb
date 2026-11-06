package cn.yiricezhan.service;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.mapper.CatalogMapper;
import cn.yiricezhan.security.CurrentUser;
import cn.yiricezhan.vo.Views;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.*;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@Service
public class FileService {
    private final CatalogMapper mapper;
    private final Path storageRoot;

    public FileService(CatalogMapper mapper, @Value("${app.storage-root}") String storageRoot) {
        this.mapper = mapper;
        this.storageRoot = Path.of(storageRoot).toAbsolutePath().normalize();
    }

    public record Download(Resource resource, String mediaType, String fileName) {}

    public Views.File metadata(long id) {
        var row = privateRow(id);
        return new Views.File(
                CatalogService.s(row, "id"),
                CatalogService.s(row, "originalName"),
                CatalogService.s(row, "contentType"),
                CatalogService.n(row, "sizeBytes"),
                CatalogService.s(row, "purpose"),
                "UNBOUND".equals(CatalogService.s(row, "purpose")) ? "UNBOUND" : "BOUND");
    }

    public Download publicContent(long id) {
        var row = mapper.publicFile(Map.of("id", id));
        if (row == null) throw BusinessException.missing();
        return download(row);
    }

    public Download privateContent(long id) {
        return download(privateRow(id));
    }

    private Map<String, Object> privateRow(long id) {
        var a = CurrentUser.require();
        var row = mapper.privateFile(Map.of("id", id, "userId", a.id(), "role", a.role().name()));
        if (row == null) throw BusinessException.missing();
        return row;
    }

    private Download download(Map<String, Object> row) {
        try {
            String key = CatalogService.s(row, "storageKey");
            String mime = CatalogService.s(row, "contentType");
            if (!Set.of("image/jpeg", "image/png", "image/webp").contains(mime))
                throw BusinessException.missing();
            Path relative = Path.of(key);
            if (relative.isAbsolute()) throw BusinessException.missing();
            Path root = storageRoot.toRealPath();
            Path target = root.resolve(relative).normalize();
            if (!target.startsWith(root)) throw BusinessException.missing();
            Path real = target.toRealPath();
            if (!real.startsWith(root) || !Files.isRegularFile(real))
                throw BusinessException.missing();
            return new Download(
                    new FileSystemResource(real),
                    mime,
                    "image." + (mime.equals("image/jpeg") ? "jpg" : mime.substring(6)));
        } catch (IOException | InvalidPathException e) {
            throw BusinessException.missing();
        }
    }
}
