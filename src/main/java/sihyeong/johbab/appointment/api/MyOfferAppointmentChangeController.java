package sihyeong.johbab.appointment.api;

import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.appointment.application.OfferAppointmentChangeService;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;

@RestController
@RequestMapping("/api/v1/me/offer-appointment-changes")
public class MyOfferAppointmentChangeController {
    private final OfferAppointmentChangeService service;
    public MyOfferAppointmentChangeController(OfferAppointmentChangeService service){this.service=service;}
    @GetMapping("/{changeId}") public ApiResponse<OfferAppointmentChangeService.Detail> detail(Principal principal,@PathVariable long changeId){return ApiResponse.success(service.detailForNotification(RecruitmentController.actor(principal),changeId));}
}
