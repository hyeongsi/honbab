package sihyeong.johbab.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;

@RestController
@RequestMapping("/api/v1/auth/registration")
public class RegistrationController {
    private final RegistrationService service;
    public RegistrationController(RegistrationService service) { this.service = service; }

    public record Request(@NotBlank @Size(max=50) String nickname) {}
    public record Result(String memberId) {}

    @PostMapping
    public ApiResponse<Result> register(JwtAuthenticationToken principal, @Valid @RequestBody Request request) {
        try {
            return ApiResponse.success(service.register(principal.getToken(), request.nickname()));
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            // A concurrent registration may have won; its transaction must finish before retry.
            throw new sihyeong.johbab.common.exception.BizException(sihyeong.johbab.common.response.code.CommonErrorCode.STATE_CHANGED);
        }
    }
}
