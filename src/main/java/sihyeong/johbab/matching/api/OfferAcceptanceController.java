package sihyeong.johbab.matching.api;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.matching.application.OfferAcceptanceService;
import sihyeong.johbab.recruitment.api.RecruitmentController;

@RestController
@RequestMapping("/api/v1/offers")
public class OfferAcceptanceController {
    private final OfferAcceptanceService service;
    public OfferAcceptanceController(OfferAcceptanceService service) {this.service=service;}
    @PostMapping("/{id}/acceptance")
    public ApiResponse<OfferAcceptanceService.Result> accept(Principal principal,@PathVariable long id,
            @RequestHeader("Idempotency-Key") String key) {
        return ApiResponse.success(service.accept(RecruitmentController.actor(principal),key,id));
    }
}
