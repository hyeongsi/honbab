package sihyeong.johbab.safety;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;
@RestController
@RequestMapping("/api/v1/me/blocks")
public class MemberBlockController {
    public record BlockRequest(boolean groupImpactAcknowledged) {}
    private final MemberBlockService service;
    public MemberBlockController(MemberBlockService service) {this.service=service;}
    @PutMapping("/{memberId}")
    public ApiResponse<MemberBlockService.BlockResult> block(Principal principal,@PathVariable long memberId,@RequestBody(required=false) BlockRequest request) {
        return ApiResponse.success(service.block(RecruitmentController.actor(principal),memberId,request!=null && request.groupImpactAcknowledged()));
    }
    @DeleteMapping("/{memberId}")
    public ApiResponse<MemberBlockService.BlockResult> unblock(Principal principal,@PathVariable long memberId) {
        return ApiResponse.success(service.unblock(RecruitmentController.actor(principal),memberId));
    }
}
