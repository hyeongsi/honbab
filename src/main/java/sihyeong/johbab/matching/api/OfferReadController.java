package sihyeong.johbab.matching.api;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.matching.application.OfferReadService;
import sihyeong.johbab.recruitment.api.RecruitmentController;

@RestController
@RequestMapping("/api/v1/offers")
public class OfferReadController {
    private final OfferReadService service;
    public OfferReadController(OfferReadService service){this.service=service;}
    @GetMapping
    public ApiResponse<OfferReadService.Page> list(Principal principal,@RequestParam String direction,
            @RequestParam(defaultValue="20") int limit,@RequestParam(required=false) String cursor){
        return ApiResponse.success(service.list(RecruitmentController.actor(principal),direction,limit,cursor));
    }
    @GetMapping("/{id}")
    public ApiResponse<OfferReadService.Detail> detail(Principal principal,@PathVariable long id){
        return ApiResponse.success(service.detail(RecruitmentController.actor(principal),id));
    }
}
