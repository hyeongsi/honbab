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
    public MyAppointmentController(MyAppointmentService service){this.service=service;}
    @GetMapping public ApiResponse<MyAppointmentService.Page> list(Principal principal,@RequestParam(defaultValue="30") int limit,@RequestParam(required=false) String cursor){return ApiResponse.success(service.list(RecruitmentController.actor(principal),limit,cursor));}
}
