package sihyeong.johbab.chat.api;
import java.security.Principal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.api.RecruitmentController;
@RestController
@RequestMapping("/api/v1/appointments/{appointmentId}/messages")
public class ChatController {
    public record SendRequest(@NotBlank @Size(max=2000) String body) {}
    private final ChatService service;
    public ChatController(ChatService service){this.service=service;}
    @GetMapping
    public ApiResponse<ChatService.Page> list(Principal principal,@PathVariable long appointmentId,@RequestParam(required=false) Long beforeId,@RequestParam(defaultValue="30") int limit){
        return ApiResponse.success(service.list(RecruitmentController.actor(principal),appointmentId,beforeId,limit));
    }
    @GetMapping("/sync")
    public ApiResponse<ChatService.SyncPage> sync(Principal principal,@PathVariable long appointmentId,@RequestParam(defaultValue="0") long afterId,@RequestParam(defaultValue="30") int limit){
        return ApiResponse.success(service.sync(RecruitmentController.actor(principal),appointmentId,afterId,limit));
    }
    @PostMapping("/result")
    public ApiResponse<ChatService.SendResult> result(Principal principal,@PathVariable long appointmentId,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody SendRequest request){
        return ApiResponse.success(service.result(RecruitmentController.actor(principal),appointmentId,key,request.body()));
    }
    @PostMapping
    public ApiResponse<ChatService.Sent> send(Principal principal,@PathVariable long appointmentId,@RequestHeader("Idempotency-Key") String key,@Valid @RequestBody SendRequest request){
        return ApiResponse.success(service.send(RecruitmentController.actor(principal),appointmentId,key,request.body()));
    }
}
