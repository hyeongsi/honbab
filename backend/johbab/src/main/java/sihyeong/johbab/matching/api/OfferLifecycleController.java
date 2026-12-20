package sihyeong.johbab.matching.api;

import java.security.Principal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.matching.application.OfferLifecycleService;
import sihyeong.johbab.recruitment.api.RecruitmentController;
import sihyeong.johbab.recruitment.api.RecruitmentController.MealTerms;

@RestController
@RequestMapping("/api/v1/offers")
public class OfferLifecycleController {
    public record CreateRequest(@NotNull @Positive Long recipientMemberId,@NotNull @Positive Long areaId,
        @NotNull @Valid MealTerms mealTerms,@NotBlank @Size(max=500) String meetingPlace) {}
    private final OfferLifecycleService service;
    public OfferLifecycleController(OfferLifecycleService service){this.service=service;}
    @PostMapping
    public org.springframework.http.ResponseEntity<ApiResponse<OfferLifecycleService.Result>> create(Principal principal,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody CreateRequest request){
        var result=service.create(RecruitmentController.actor(principal),key,request.recipientMemberId(),request.areaId(),request.mealTerms(),request.meetingPlace());
        return org.springframework.http.ResponseEntity.created(java.net.URI.create("/api/v1/offers/"+result.offerId())).body(ApiResponse.success(result));
    }
    @PostMapping("/{id}/rejection")
    public ApiResponse<OfferLifecycleService.Result> reject(Principal principal,@RequestHeader("Idempotency-Key") String key,@PathVariable long id){
        return ApiResponse.success(service.reject(RecruitmentController.actor(principal),key,id));
    }
    @PostMapping("/{id}/cancellation")
    public ApiResponse<OfferLifecycleService.Result> cancel(Principal principal,@RequestHeader("Idempotency-Key") String key,@PathVariable long id){
        return ApiResponse.success(service.cancel(RecruitmentController.actor(principal),key,id));
    }
}
