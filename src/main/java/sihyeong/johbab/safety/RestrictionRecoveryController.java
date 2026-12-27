package sihyeong.johbab.safety;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;
@RestController
@RequestMapping("/api/v1/operator/restriction-recovery")
public class RestrictionRecoveryController {
    private final MemberRestrictionService service;
    private final RestrictionRecoveryAlertService alerts;
    public RestrictionRecoveryController(MemberRestrictionService service,RestrictionRecoveryAlertService alerts){this.service=service;this.alerts=alerts;}
    @GetMapping
    public ApiResponse<MemberRestrictionService.UnresolvedPage> list(Principal principal,@RequestParam(required=false) Long afterId,@RequestParam(defaultValue="50") int limit){
        return ApiResponse.success(service.unresolved(RecruitmentController.actor(principal),afterId,limit));
    }
    @GetMapping("/alerts")
    public ApiResponse<RestrictionRecoveryAlertService.Page> alerts(Principal principal,@RequestParam(required=false) Long afterId,@RequestParam(defaultValue="50") int limit){
        return ApiResponse.success(alerts.list(RecruitmentController.actor(principal),afterId,limit));
    }
    @PostMapping("/{id}/retry")
    public ApiResponse<Void> retry(Principal principal,@PathVariable long id){
        service.retry(RecruitmentController.actor(principal),id); return ApiResponse.success();
    }
}
