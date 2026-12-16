package sihyeong.johbab.common.file.controller;

import java.io.IOException;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import sihyeong.johbab.common.file.service.LocalFileService;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.common.response.code.CommonErrorCode;

@RestController
@RequestMapping("/api/v1/files")
@ConditionalOnProperty(name = "app.file.local.enabled", havingValue = "true")
@RequiredArgsConstructor
public class FileController {
    private final LocalFileService service;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<LocalFileService.UploadResult>> upload(
            @RequestPart("file") MultipartFile file, Principal principal) throws IOException {

        String actor = actor(principal);
        var result = service.upload(file, actor);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> download(@PathVariable long id, Principal principal) throws IOException {

        var result = service.download(id, actor(principal));
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(result.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
                .body(result.bytes());
    }

    private String actor(Principal principal) {
        if (principal == null || principal.getName() == null || !principal.getName().matches("[A-Za-z0-9_-]{1,90}")) throw new AuthenticationRequired();
        return "member:" + principal.getName();
    }

    @ExceptionHandler(AuthenticationRequired.class)
    ResponseEntity<ApiResponse<Void>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.fail(CommonErrorCode.UNAUTHORIZED));
    }
    @ExceptionHandler(LocalFileService.InvalidFileException.class)
    ResponseEntity<ApiResponse<Void>> invalid() {
        return ResponseEntity.badRequest().body(ApiResponse.fail(CommonErrorCode.BAD_REQUEST));
    }
    @ExceptionHandler(LocalFileService.FileNotFoundException.class)
    ResponseEntity<ApiResponse<Void>> notFound() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.fail(CommonErrorCode.NOT_FOUND));
    }
    private static class AuthenticationRequired extends RuntimeException {}
}
