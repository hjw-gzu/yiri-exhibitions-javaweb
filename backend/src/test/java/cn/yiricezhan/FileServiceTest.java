package cn.yiricezhan;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.yiricezhan.common.BusinessException;
import cn.yiricezhan.mapper.CatalogMapper;
import cn.yiricezhan.security.*;
import cn.yiricezhan.service.FileService;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.Map;

class FileServiceTest {
    @TempDir Path dir;
    CatalogMapper mapper = mock(CatalogMapper.class);

    @AfterEach
    void clear() {
        CurrentUser.clear();
    }

    @Test
    void authorizedImageCanBeStreamed() throws Exception {
        Files.write(dir.resolve("ok.png"), new byte[] {1, 2, 3});
        when(mapper.publicFile(anyMap()))
                .thenReturn(Map.of("storageKey", "ok.png", "contentType", "image/png"));
        var download = new FileService(mapper, dir.toString()).publicContent(1);
        assertEquals(3, download.resource().contentLength());
        assertEquals("image/png", download.mediaType());
    }

    @Test
    void traversalIsDeniedEvenIfDatabaseContainsUnsafeKey() {
        when(mapper.publicFile(anyMap()))
                .thenReturn(Map.of("storageKey", "../outside.png", "contentType", "image/png"));
        var e =
                assertThrows(
                        BusinessException.class,
                        () -> new FileService(mapper, dir.toString()).publicContent(1));
        assertEquals(404, e.status());
    }

    @Test
    void privateRequestUsesCurrentActorAndHidesForeignExistence() {
        CurrentUser.set(new Actor(7, Role.STAFF));
        when(mapper.privateFile(anyMap())).thenReturn(null);
        var e =
                assertThrows(
                        BusinessException.class,
                        () -> new FileService(mapper, dir.toString()).metadata(999));
        assertEquals(404, e.status());
        verify(mapper).privateFile(Map.of("id", 999L, "userId", 7L, "role", "STAFF"));
    }

    @Test
    void executableMimeCannotBeServedInline() {
        when(mapper.publicFile(anyMap()))
                .thenReturn(Map.of("storageKey", "payload.html", "contentType", "text/html"));
        assertThrows(
                BusinessException.class,
                () -> new FileService(mapper, dir.toString()).publicContent(1));
    }
}
