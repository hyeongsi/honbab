package sihyeong.johbab.recruitment.api;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
import sihyeong.johbab.recruitment.application.RecruitmentQueryService;
@RestController
@RequestMapping("/api/v1/recruitments")
public class RecruitmentReadController {
    private final RecruitmentQueryService queries;
    public RecruitmentReadController(RecruitmentQueryService queries) {this.queries=queries;}
    @GetMapping
    public ApiResponse<RecruitmentQueryService.Listing> list(Principal principal,@RequestParam long areaId,@RequestParam(defaultValue="20") int limit,@RequestParam(required=false) String cursor) {
        return ApiResponse.success(queries.list(RecruitmentController.actor(principal),areaId,limit,cursor));
    }
    @GetMapping("/{id}")
    public ApiResponse<RecruitmentQueryService.Detail> detail(Principal principal,@PathVariable long id) {
        return ApiResponse.success(queries.detail(RecruitmentController.actor(principal),id));
    }
}
