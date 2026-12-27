package sihyeong.johbab.member.api;

import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.member.application.MyProfileService;
import sihyeong.johbab.recruitment.api.RecruitmentController;

@RestController
@RequestMapping("/api/v1/me/profile")
public class MyProfileController {
    private final MyProfileService service;

    public MyProfileController(MyProfileService service) { this.service = service; }

    @GetMapping
    public ApiResponse<MyProfileService.Profile> get(Principal principal) {
        return ApiResponse.success(service.get(RecruitmentController.actor(principal)));
    }

    @PatchMapping
    public ApiResponse<MyProfileService.Profile> update(Principal principal, @RequestBody Map<String, Object> request) {
        return ApiResponse.success(service.update(RecruitmentController.actor(principal), request));
    }
}
