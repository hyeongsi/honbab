package sihyeong.johbab.common.file.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import sihyeong.johbab.common.file.domain.entity.StoredFile;
import sihyeong.johbab.common.file.repository.StoredFileRepository;

@Slf4j
@Service
@ConditionalOnProperty(name = "app.file.local.enabled", havingValue = "true")
@RequiredArgsConstructor
public class LocalFileService {
    static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 16_000_000L;
    private final StoredFileRepository repository;
    @Value("${app.file.local.root:}")
    private String storageRoot;

    @Transactional(rollbackFor = IOException.class)
    public UploadResult upload(MultipartFile file, String actor) throws IOException {
        if (file == null) throw new InvalidFileException("파일이 필요합니다.");
        String original = file.getOriginalFilename();
        if (original == null || original.isBlank() || original.length() > 255
                || original.contains("/") || original.contains("\\") || original.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidFileException("파일 이름이 올바르지 않습니다.");
        }
        byte[] bytes;
        try (InputStream in = file.getInputStream()) { bytes = in.readNBytes(MAX_BYTES + 1); }
        if (bytes.length == 0 || bytes.length > MAX_BYTES) throw new InvalidFileException("파일 크기는 1바이트 이상 5MiB 이하여야 합니다.");
        ImageInfo image = inspect(bytes);
        Path root = root();
        Files.createDirectories(root);
        String key = UUID.randomUUID().toString();
        Path target = root.resolve(key);
        var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        try (output) {
            output.write(bytes);
        } catch (IOException ex) {
            try { Files.deleteIfExists(target); } catch (IOException cleanup) { ex.addSuppressed(cleanup); }
            throw ex;
        }
        try {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        try { Files.deleteIfExists(target); }
                        catch (IOException ex) { log.error("업로드 롤백 파일 정리 실패: {}", key, ex); }
                    } else if (status == STATUS_UNKNOWN) {
                        log.error("업로드 트랜잭션 결과 확인 필요: {}", key);
                    }
                }
            });
        } catch (RuntimeException ex) {
            Files.deleteIfExists(target);
            throw ex;
        }
        StoredFile saved = repository.saveAndFlush(StoredFile.builder().createdById(actor)
                .originalName(original).storageKey(key).storageType("LOCAL")
                .contentType(image.mime()).extension(image.extension()).fileSize((long) bytes.length)
                .purpose("PROFILE").status("ACTIVE").build());
        return new UploadResult(saved.getId(), image.mime(), bytes.length);
    }

    @Transactional(readOnly = true)
    public DownloadResult download(long id, String actor) throws IOException {
        StoredFile file = repository.findByIdAndCreatedByIdAndStatus(id, actor, "ACTIVE")
                .orElseThrow(FileNotFoundException::new);
        if (!"LOCAL".equals(file.getStorageType()) || !file.getStorageKey().matches("[0-9a-f-]{36}")
                || !("image/png".equals(file.getContentType()) || "image/jpeg".equals(file.getContentType()))) {
            throw new FileNotFoundException();
        }
        Path target = root().resolve(file.getStorageKey());
        if (!Files.isRegularFile(target, java.nio.file.LinkOption.NOFOLLOW_LINKS)) throw new FileNotFoundException();
        if (Files.size(target) > MAX_BYTES) throw new FileNotFoundException();
        return new DownloadResult(file.getContentType(), Files.readAllBytes(target));
    }

    private Path root() {
        if (storageRoot == null || storageRoot.isBlank()) throw new IllegalStateException("로컬 파일 저장 경로 설정이 필요합니다.");
        return Path.of(storageRoot).toAbsolutePath().normalize();
    }

    private ImageInfo inspect(byte[] bytes) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) throw new InvalidFileException("이미지를 읽을 수 없습니다.");
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new InvalidFileException("JPEG 또는 PNG 이미지만 허용됩니다.");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("png")) throw new InvalidFileException("JPEG 또는 PNG 이미지만 허용됩니다.");
                reader.setInput(input, true, true);
                int width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_PIXELS) throw new InvalidFileException("이미지 크기가 허용 범위를 벗어났습니다.");
                BufferedImage decoded = reader.read(0);
                if (decoded == null) throw new InvalidFileException("이미지를 읽을 수 없습니다.");
                return format.equals("png") ? new ImageInfo("image/png", "png") : new ImageInfo("image/jpeg", "jpg");
            } catch (IOException | IndexOutOfBoundsException ex) {
                throw new InvalidFileException("이미지를 읽을 수 없습니다.");
            } finally { reader.dispose(); }
        }
    }

    private record ImageInfo(String mime, String extension) {}
    public record UploadResult(Long fileId, String contentType, long size) {}
    public record DownloadResult(String contentType, byte[] bytes) {}
    public static class InvalidFileException extends RuntimeException {
        public InvalidFileException(String message) { super(message); }
    }
    public static class FileNotFoundException extends RuntimeException {}
}
