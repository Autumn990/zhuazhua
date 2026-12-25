package com.zhuazhua;

import com.zhuazhua.common.BizException;
import com.zhuazhua.module.user.controller.UploadController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class UploadControllerTests {
    @TempDir Path tempDir;

    @Test
    void rejectsNonImageContentMasqueradingAsPng() {
        UploadController controller = controller();
        MockMultipartFile file = new MockMultipartFile("file", "payload.png", "image/png", "<script>bad</script>".getBytes());
        assertThrows(BizException.class, () -> controller.upload(file));
    }

    @Test
    void acceptsPngSignatureAndWritesFile() throws Exception {
        UploadController controller = controller();
        byte[] pngHeader = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        MockMultipartFile file = new MockMultipartFile("file", "image.png", "application/octet-stream", pngHeader);
        assertNotNull(controller.upload(file));
        try (var paths = java.nio.file.Files.walk(tempDir)) {
            assertTrue(paths.anyMatch(java.nio.file.Files::isRegularFile));
        }
    }

    @Test
    void rejectsFilesAboveConfiguredLimit() {
        UploadController controller = controller();
        byte[] tooLarge = new byte[5 * 1024 * 1024 + 1];
        MockMultipartFile file = new MockMultipartFile("file", "large.jpg", "image/jpeg", tooLarge);
        assertThrows(BizException.class, () -> controller.upload(file));
    }

    private UploadController controller() {
        UploadController controller = new UploadController();
        ReflectionTestUtils.setField(controller, "uploadDir", tempDir.toString());
        return controller;
    }
}
