package sihyeong.johbab.notification;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;

@RestController
@RequestMapping("/api/v1/me/notifications")
public class UserNotificationController {
    private final UserNotificationService service;
    public UserNotificationController(UserNotificationService service){this.service=service;}
    @GetMapping
    public ApiResponse<UserNotificationService.Page> list(Principal principal,
            @RequestParam(defaultValue="9223372036854775807") long before,@RequestParam(defaultValue="20") int limit){
        return ApiResponse.success(service.list(RecruitmentController.actor(principal),before,limit));
    }
    @PostMapping("/{id}/read")
    public ApiResponse<Void> read(Principal principal,@PathVariable long id){
        service.markRead(RecruitmentController.actor(principal),id);return ApiResponse.success();
    }
}
