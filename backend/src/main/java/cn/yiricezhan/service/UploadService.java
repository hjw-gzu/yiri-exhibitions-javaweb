package cn.yiricezhan.service;

import static cn.yiricezhan.security.Role.*;
import static cn.yiricezhan.service.WorkflowRules.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.mapper.WorkflowMapper;
import cn.yiricezhan.vo.StudioViews.FileReceipt;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

import javax.imageio.*;
import javax.imageio.stream.MemoryCacheImageInputStream;

@Service
public class UploadService {
    private final WorkflowMapper db;
    private final Path root;

    public UploadService(WorkflowMapper db, @Value("${app.storage-root}") String root) {
        this.db = db;
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    @Transactional(rollbackFor = Exception.class)
    public FileReceipt store(MultipartFile file, String purpose) throws IOException {
        switch (purpose) {
            case "ARTWORK_PROMO", "LOAN_NOTE" -> roles(PROVIDER);
            case "EXHIBITION_COVER" -> roles(CURATOR);
            case "HANDOVER" -> roles(CURATOR, STAFF);
            case "INCIDENT" -> roles(PROVIDER, CURATOR, STAFF);
            default -> throw new BusinessException(400, "VALIDATION_ERROR", "文件用途无效");
        }
        valid(file.getSize() > 0 && file.getSize() <= 10L * 1024 * 1024, "文件应为 10 MiB 以内的图片");
        byte[] bytes = file.getBytes();
        String mime = inspect(bytes);
        String name = Objects.toString(file.getOriginalFilename(), "image").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        valid(
                !name.isBlank()
                        && name.length() <= 200
                        && name.chars().noneMatch(Character::isISOControl),
                "文件名无效");
        Path base = root.toRealPath();
        Path dir = Files.createDirectories(base.resolve("uploads")).toRealPath();
        guard(dir.startsWith(base), "存储目录无效");
        String filename = UUID.randomUUID() + "." + mime.substring(6);
        Path dest = dir.resolve(filename);
        Files.createFile(dest);
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK)
                            try {
                                Files.deleteIfExists(dest);
                            } catch (IOException ex) {
                                org.slf4j.LoggerFactory.getLogger(UploadService.class)
                                        .error("Temporary upload cleanup failed");
                            }
                    }
                });
        Files.write(dest, bytes, StandardOpenOption.WRITE);
        String hash;
        try {
            hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
        db.createFile(user(), name, "uploads/" + filename, mime, bytes.length, hash);
        return new FileReceipt(db.lastId(), name, mime, bytes.length);
    }

    private static String inspect(byte[] data) {
        try (var stream = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(stream);
            valid(readers.hasNext(), "无法识别图片内容");
            ImageReader reader = readers.next();
            try {
                reader.setInput(stream);
                String fmt = reader.getFormatName().toLowerCase(Locale.ROOT);
                valid(Set.of("jpeg", "png", "webp").contains(fmt), "请选择 PNG、JPEG 或 WebP 图片");
                valid(
                        (long) reader.getWidth(0) * reader.getHeight(0) <= 16000000L,
                        "图片最多 1600 万像素");
                reader.read(0);
                return "image/" + fmt;
            } finally {
                reader.dispose();
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new BusinessException(400, "VALIDATION_ERROR", "图片损坏或无法解码");
        }
    }
}
