package sihyeong.johbab;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.common.file.service.LocalFileService;
import sihyeong.johbab.common.file.repository.StoredFileRepository;

@SpringBootTest(properties = {
        "spring.config.import=optional:classpath:config/database-dev.properties",
        "spring.datasource.url=jdbc:h2:mem:upload_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.file.local.enabled=true"
})
class LocalFileServiceTest {
    @TempDir static Path storage;
    @DynamicPropertySource static void config(DynamicPropertyRegistry registry) {
        registry.add("app.file.local.root", () -> storage.toString());
    }
    @Autowired LocalFileService service;
    @Autowired sihyeong.johbab.common.file.controller.FileController controller;
    @Autowired StoredFileRepository repository;
    @Autowired TransactionTemplate transaction;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private byte[] png() throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", bytes);
        return bytes.toByteArray();
    }

    @Test
    void savesVerifiedImageAndRestrictsItToOwner() throws Exception {
        var bytes = png();
        var result = service.upload(new MockMultipartFile("file", "profile.png", "text/plain", bytes), "member:1");
        assertEquals("image/png", result.contentType());
        assertArrayEquals(bytes, service.download(result.fileId(), "member:1").bytes());
        assertThrows(LocalFileService.FileNotFoundException.class, () -> service.download(result.fileId(), "member:2"));
        assertEquals("PROFILE", repository.findById(result.fileId()).orElseThrow().getPurpose());
    }

    @Test
    void httpRequiresPrincipalAndBlocksOtherOwners() throws Exception {
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(controller).build();
        var file = new MockMultipartFile("file", "profile.png", "image/png", png());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/files").file(file))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/v1/files").file(file)
                        .principal(() -> "1"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated());
        var result = service.upload(file, "member:1");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/files/{id}", result.fileId())
                        .principal(() -> "2"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNotFound());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/files/{id}", result.fileId())
                        .principal(() -> "1"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
    }

    @Test
    void acceptsDecodedJpeg() throws Exception {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "jpeg", bytes);
        var result = service.upload(new MockMultipartFile("file", "image.jpg", "image/jpeg", bytes.toByteArray()), "member:1");
        assertEquals("image/jpeg", result.contentType());
    }

    @Test
    void refusesUnexpectedStoredContentType() throws Exception {
        var file = new MockMultipartFile("file", "image.png", "image/png", png());
        var result = service.upload(file, "member:1");
        jdbcTemplate.update("UPDATE \"TB_CM_STORED_FILE\" SET \"CONTENT_TYPE_VAL\" = ? WHERE \"FILE_ID\" = ?",
                "text/html", result.fileId());
        assertThrows(LocalFileService.FileNotFoundException.class, () -> service.download(result.fileId(), "member:1"));
    }

    @Test
    void rejectsInvalidContentAndUnsafeName() throws Exception {
        assertThrows(LocalFileService.InvalidFileException.class, () -> service.upload(
                new MockMultipartFile("file", "fake.png", "image/png", new byte[]{1, 2, 3}), "member:1"));
        assertThrows(LocalFileService.InvalidFileException.class, () -> service.upload(
                new MockMultipartFile("file", "../image.png", "image/png", png()), "member:1"));
        assertThrows(LocalFileService.InvalidFileException.class, () -> service.upload(
                new MockMultipartFile("file", "empty.png", "image/png", new byte[0]), "member:1"));
        assertThrows(LocalFileService.InvalidFileException.class, () -> service.upload(
                new MockMultipartFile("file", "large.png", "image/png", new byte[5 * 1024 * 1024 + 1]), "member:1"));
    }

    @Test
    void removesFileWhenTransactionRollsBack() throws Exception {
        long before;
        try (var files = Files.list(storage)) { before = files.count(); }
        var image = new MockMultipartFile("file", "rollback.png", "image/png", png());
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            try { service.upload(image, "member:1"); }
            catch (java.io.IOException e) { throw new RuntimeException(e); }
            throw new IllegalStateException("rollback");
        }));
        try (var files = Files.list(storage)) { assertEquals(before, files.count()); }
    }
}
