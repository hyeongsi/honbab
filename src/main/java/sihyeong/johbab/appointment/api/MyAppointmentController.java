package sihyeong.johbab.appointment.api;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.appointment.application.MyAppointmentService;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;
@RestController
@RequestMapping("/api/v1/me/appointments")
public class MyAppointmentController {
    private final MyAppointmentService service;
    private final sihyeong.johbab.appointment.application.AppointmentConflictService conflicts;
    public MyAppointmentController(MyAppointmentService service,sihyeong.johbab.appointment.application.AppointmentConflictService conflicts){this.service=service;this.conflicts=conflicts;}
    @GetMapping("/conflicts") public ApiResponse<sihyeong.johbab.appointment.application.AppointmentConflictService.Page> conflicts(Principal principal,@RequestParam java.time.OffsetDateTime startAt,@RequestParam java.time.OffsetDateTime endAt,@RequestParam(required=false) Long excludeAppointmentId,@RequestParam(defaultValue="30") int limit,@RequestParam(required=false) String cursor){return ApiResponse.success(conflicts.find(RecruitmentController.actor(principal),startAt,endAt,excludeAppointmentId,limit,cursor));}
    @GetMapping public ApiResponse<MyAppointmentService.Page> list(Principal principal,@RequestParam(defaultValue="30") int limit,@RequestParam(required=false) String cursor){return ApiResponse.success(service.list(RecruitmentController.actor(principal),limit,cursor));}
}
