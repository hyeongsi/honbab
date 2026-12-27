package sihyeong.johbab.recruitment.api;
import java.security.Principal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.application.RecruitmentService;
@RestController
@RequestMapping("/api/v1/me/applications")
public class MyApplicationController {
    private final RecruitmentService service;
    public MyApplicationController(RecruitmentService service) { this.service = service; }
    @PostMapping("/{applicationId}/cancellation")
    public ResponseEntity<ApiResponse<RecruitmentController.ApplicationResult>> cancel(Principal principal, @PathVariable long applicationId, @RequestHeader("Idempotency-Key") String key) {
        return ResponseEntity.ok(ApiResponse.success(service.cancel(RecruitmentController.actor(principal), RecruitmentController.requireKey(key), applicationId)));
    }
}
