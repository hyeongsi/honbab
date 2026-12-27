package sihyeong.johbab.recruitment.api;

import java.security.Principal;
import java.time.OffsetDateTime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.application.ChangeTermsService;

@RestController
@RequestMapping("/api/v1/recruitments/{recruitmentId}/term-changes")
public class ChangeTermsController {
    public record ProposalRequest(@NotNull @Positive Long baseRevisionId,@NotNull @Valid RecruitmentController.MealTerms proposedTerms,OffsetDateTime responseDeadlineAt){}
    public record ResponseRequest(@NotBlank @Pattern(regexp="AGREE|REJECT") String decision){}
    private final ChangeTermsService service;
    public ChangeTermsController(ChangeTermsService service){this.service=service;}
    @GetMapping("/{id}")
    public ApiResponse<ChangeTermsService.Detail> detail(Principal principal,@PathVariable long recruitmentId,@PathVariable long id) {
        return ApiResponse.success(service.detail(RecruitmentController.actor(principal),recruitmentId,id));
    }
    @PostMapping
    public ApiResponse<ChangeTermsService.Result> propose(Principal principal,@PathVariable long recruitmentId,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody ProposalRequest request){
        var t=request.proposedTerms();return ApiResponse.success(service.propose(RecruitmentController.actor(principal),key,recruitmentId,request.baseRevisionId(),t.startAt(),t.endAt(),t.food(),request.responseDeadlineAt()));
    }
    @PostMapping("/{id}/withdrawal")
    public ApiResponse<ChangeTermsService.Result> withdraw(Principal principal,@PathVariable long recruitmentId,@PathVariable long id,@RequestHeader("Idempotency-Key") String key) {
        return ApiResponse.success(service.withdraw(RecruitmentController.actor(principal),key,recruitmentId,id));
    }
    @PostMapping("/{id}/recheck")
    public ApiResponse<ChangeTermsService.Result> recheck(Principal principal,@PathVariable long recruitmentId,@PathVariable long id,@RequestHeader("Idempotency-Key") String key) {
        return ApiResponse.success(service.recheck(RecruitmentController.actor(principal),key,recruitmentId,id));
    }
    @PostMapping("/{id}/responses")
    public ApiResponse<ChangeTermsService.Result> respond(Principal principal,@PathVariable long recruitmentId,@PathVariable long id,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody ResponseRequest request){
        return ApiResponse.success(service.respond(RecruitmentController.actor(principal),key,recruitmentId,id,request.decision()));
    }
}
