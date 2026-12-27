package sihyeong.johbab.recruitment;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.common.exception.GlobalExceptionHandler;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.notification.UserNotificationService;
import sihyeong.johbab.recruitment.api.ChangeTermsController;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

class ChangeTermsApiTest {
 @Test void authenticatedRequestsRemainUnavailableUntilSafetyGateReady() throws Exception {
  var service=new ChangeTermsService(new UnavailableSafetyGate(),mock(RecruitmentMemberRepository.class),mock(RecruitmentRepository.class),
    mock(RevisionRepository.class),mock(ChangeProposalRepository.class),mock(ChangeResponseRepository.class),mock(AppointmentRepository.class),
    mock(AppointmentMemberRepository.class),mock(RecruitmentAccessPolicy.class),mock(IdempotencyExecutor.class),mock(UserNotificationService.class));
  var mvc=MockMvcBuilders.standaloneSetup(new ChangeTermsController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
  mvc.perform(post("/api/v1/recruitments/1/term-changes/2/responses").principal(()->"3").header("Idempotency-Key","key").contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"AGREE\"}")).andExpect(status().isServiceUnavailable());
  mvc.perform(get("/api/v1/recruitments/1/term-changes/2").principal(()->"3")).andExpect(status().isServiceUnavailable());
 }
}
