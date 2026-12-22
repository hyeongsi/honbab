package sihyeong.johbab.appointment;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import sihyeong.johbab.appointment.api.OfferAppointmentChangeController;
import sihyeong.johbab.appointment.application.OfferAppointmentChangeService;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.common.exception.GlobalExceptionHandler;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.notification.UserNotificationService;
import sihyeong.johbab.recruitment.application.UnavailableSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

class OfferAppointmentChangeApiTest {
 @Test void defaultSafetyGateRemainsClosed() throws Exception {
  var service=new OfferAppointmentChangeService(new UnavailableSafetyGate(),mock(RecruitmentMemberRepository.class),mock(AppointmentRepository.class),mock(AppointmentMemberRepository.class),mock(OfferAppointmentChangeRepository.class),mock(RecruitmentAccessPolicy.class),mock(IdempotencyExecutor.class),mock(UserNotificationService.class));
  var mvc=MockMvcBuilders.standaloneSetup(new OfferAppointmentChangeController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
  mvc.perform(post("/api/v1/appointments/1/offer-changes/2/response").principal(()->"3").header("Idempotency-Key","key").contentType(MediaType.APPLICATION_JSON).content("{\"decision\":\"AGREE\"}")).andExpect(status().isServiceUnavailable());
  mvc.perform(get("/api/v1/appointments/1/offer-changes/2").principal(()->"3")).andExpect(status().isServiceUnavailable());
 }
 @Test void transactionConnectionFailureReturnsServiceUnavailable() throws Exception {
  var service=mock(OfferAppointmentChangeService.class);
  when(service.detail(3,1,2)).thenThrow(new org.springframework.transaction.CannotCreateTransactionException("test connection failure"));
  var mvc=MockMvcBuilders.standaloneSetup(new OfferAppointmentChangeController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
  mvc.perform(get("/api/v1/appointments/1/offer-changes/2").principal(()->"3")).andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.success").value(false));
 }
}
