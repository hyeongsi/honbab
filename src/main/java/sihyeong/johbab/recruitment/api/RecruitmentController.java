package sihyeong.johbab.recruitment.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.security.Principal;
import java.time.OffsetDateTime;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentService;

@RestController
@RequestMapping("/api/v1/recruitments")
public class RecruitmentController {
    private final RecruitmentService service;
    public RecruitmentController(RecruitmentService service) { this.service = service; }
    public record MealTerms(@NotNull OffsetDateTime startAt, @NotNull OffsetDateTime endAt, @NotBlank @Size(max=200) String food) {}
    public record CreateRequest(@NotBlank @Size(max=200) String title, @NotNull @Valid MealTerms mealTerms, @NotNull @Positive Long areaId, @Min(2) @Max(4) int capacity, String description, @Size(max=500) String meetingPlace) {}
    public record ApplyRequest(@Size(max=1000) String note, @NotNull @Positive Long revisionId) {}
    public record Created(String recruitmentId, String status, String revisionId) {}
    public record ApplicationResult(String applicationId, String status) {}
    public record Applied(String applicationId, String status, String confirmedRevisionId) {}
    public static long actor(Principal principal) {
        if (principal == null) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        try { long id=Long.parseLong(principal.getName()); if(id <= 0) throw new NumberFormatException(); return id; }
        catch (NumberFormatException ex) { throw new BizException(CommonErrorCode.UNAUTHORIZED); }
    }
    static String requireKey(String key) {
        if (key == null || key.isBlank()) throw new BizException(CommonErrorCode.BAD_REQUEST);
        return key;
    }
    @PostMapping
    public ResponseEntity<ApiResponse<Created>> create(Principal principal, @RequestHeader("Idempotency-Key") @NotBlank String key, @Valid @RequestBody CreateRequest request) {
        Created result=service.create(actor(principal),requireKey(key),request);
        return ResponseEntity.created(URI.create("/api/v1/recruitments/"+result.recruitmentId())).body(ApiResponse.success(result));
    }
    @PostMapping("/{id}/applications")
    public ResponseEntity<ApiResponse<Applied>> apply(Principal principal, @PathVariable @Positive long id, @RequestHeader("Idempotency-Key") @NotBlank String key, @Valid @RequestBody ApplyRequest request) {
        Applied result=service.apply(actor(principal),requireKey(key),id,request);
        return ResponseEntity.created(URI.create("/api/v1/me/applications/"+result.applicationId())).body(ApiResponse.success(result));
    }
    @PostMapping("/{id}/applications/{applicationId}/rejection")
    public ResponseEntity<ApiResponse<ApplicationResult>> reject(Principal principal, @PathVariable long id, @PathVariable long applicationId, @RequestHeader("Idempotency-Key") String key) {
        return ResponseEntity.ok(ApiResponse.success(service.reject(actor(principal), requireKey(key), id, applicationId)));
    }
}