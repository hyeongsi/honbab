package sihyeong.johbab.recruitment.api;
import java.security.Principal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.application.MyApplicationService;
@RestController
@RequestMapping("/api/v1/me/applications")
public class MyApplicationDetailController {
    public record ReconfirmationRequest(@NotNull @Positive Long revisionId) {}
    private final MyApplicationService service;
    public MyApplicationDetailController(MyApplicationService service){this.service=service;}
    @GetMapping
    public ApiResponse<MyApplicationService.Listing> list(Principal principal,@RequestParam(defaultValue="20") int limit,@RequestParam(required=false) String cursor) {
        return ApiResponse.success(service.list(RecruitmentController.actor(principal),limit,cursor));
    }
    @GetMapping("/{id}")
    public ApiResponse<Object> detail(Principal principal,@PathVariable long id) {return ApiResponse.success(service.detail(RecruitmentController.actor(principal),id));}
    @PostMapping("/{id}/reconfirmation")
    public ApiResponse<MyApplicationService.Confirmation> reconfirm(Principal principal,@PathVariable long id,@Valid @RequestBody ReconfirmationRequest request) {
        return ApiResponse.success(service.reconfirm(RecruitmentController.actor(principal),id,request.revisionId()));
    }
}
