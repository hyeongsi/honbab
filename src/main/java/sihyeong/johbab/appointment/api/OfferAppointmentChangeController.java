package sihyeong.johbab.appointment.api;

import java.security.Principal;
import java.time.OffsetDateTime;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.appointment.application.OfferAppointmentChangeService;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;

@RestController
@RequestMapping("/api/v1/appointments/{appointmentId}/offer-changes")
public class OfferAppointmentChangeController {
    public record Proposal(OffsetDateTime startAt,OffsetDateTime endAt,String food,OffsetDateTime deadlineAt) {}
    public record Response(String decision) {}
    private final OfferAppointmentChangeService service;
    public OfferAppointmentChangeController(OfferAppointmentChangeService service){this.service=service;}
    @PostMapping public ApiResponse<OfferAppointmentChangeService.Result> propose(Principal principal,@PathVariable long appointmentId,@RequestHeader("Idempotency-Key") String key,@RequestBody Proposal body){return ApiResponse.success(service.propose(RecruitmentController.actor(principal),key,appointmentId,body.startAt(),body.endAt(),body.food(),body.deadlineAt()));}
    @GetMapping("/{changeId}") public ApiResponse<OfferAppointmentChangeService.Detail> detail(Principal principal,@PathVariable long appointmentId,@PathVariable long changeId){return ApiResponse.success(service.detail(RecruitmentController.actor(principal),appointmentId,changeId));}
    @PostMapping("/{changeId}/response") public ApiResponse<OfferAppointmentChangeService.Result> respond(Principal principal,@PathVariable long appointmentId,@PathVariable long changeId,@RequestHeader("Idempotency-Key") String key,@RequestBody Response body){return ApiResponse.success(service.respond(RecruitmentController.actor(principal),key,appointmentId,changeId,body.decision()));}
    @PostMapping("/{changeId}/withdrawal") public ApiResponse<OfferAppointmentChangeService.Result> withdraw(Principal principal,@PathVariable long appointmentId,@PathVariable long changeId,@RequestHeader("Idempotency-Key") String key){return ApiResponse.success(service.withdraw(RecruitmentController.actor(principal),key,appointmentId,changeId));}
    @PostMapping("/result") public ApiResponse<OfferAppointmentChangeService.LookupResult> proposalResult(Principal principal,@PathVariable long appointmentId,@RequestHeader("Idempotency-Key") String key,@RequestBody Proposal body){return ApiResponse.success(service.proposalResult(RecruitmentController.actor(principal),key,appointmentId,body.startAt(),body.endAt(),body.food(),body.deadlineAt()));}
    @PostMapping("/{changeId}/response/result") public ApiResponse<OfferAppointmentChangeService.LookupResult> responseResult(Principal principal,@PathVariable long appointmentId,@PathVariable long changeId,@RequestHeader("Idempotency-Key") String key,@RequestBody Response body){return ApiResponse.success(service.responseResult(RecruitmentController.actor(principal),key,appointmentId,changeId,body.decision()));}
    @PostMapping("/{changeId}/withdrawal/result") public ApiResponse<OfferAppointmentChangeService.LookupResult> withdrawalResult(Principal principal,@PathVariable long appointmentId,@PathVariable long changeId,@RequestHeader("Idempotency-Key") String key){return ApiResponse.success(service.withdrawalResult(RecruitmentController.actor(principal),key,appointmentId,changeId));}
}
