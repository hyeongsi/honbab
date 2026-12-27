package sihyeong.johbab.recruitment.api;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.application.RecruitmentApprovalService;
@RestController
@RequestMapping("/api/v1/recruitments")
public class RecruitmentApprovalController {
    private final RecruitmentApprovalService service;
    public RecruitmentApprovalController(RecruitmentApprovalService service){this.service=service;}
    @PostMapping("/{id}/applications/{applicationId}/approval")
    public ApiResponse<RecruitmentApprovalService.Approval> approve(Principal principal,@PathVariable long id,@PathVariable long applicationId,@RequestHeader("Idempotency-Key") String key) {
        return ApiResponse.success(service.approve(RecruitmentController.actor(principal),RecruitmentController.requireKey(key),id,applicationId));
    }
}
