package sihyeong.johbab.recruitment;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import sihyeong.johbab.common.exception.GlobalExceptionHandler;
import sihyeong.johbab.recruitment.api.RecruitmentController;
import sihyeong.johbab.recruitment.api.RecruitmentReadController;
import sihyeong.johbab.recruitment.api.RecruitmentApprovalController;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.infrastructure.*;

class RecruitmentApiTest {
    private MockMvc mvc;
    private RecruitmentRepository recruitments;
    private ApplicationRepository applications;
    @BeforeEach void setup() {
        recruitments=mock(RecruitmentRepository.class); applications=mock(ApplicationRepository.class);
        var service=new RecruitmentService(new UnavailableSafetyGate(), recruitments, mock(RevisionRepository.class), applications, mock(RecruitmentMemberRepository.class), mock(RecruitmentAreaRepository.class), mock(RecruitmentMemberAreaRepository.class), mock(sihyeong.johbab.idempotency.IdempotencyExecutor.class), mock(sihyeong.johbab.safety.RecruitmentAccessPolicy.class));
        var gate=new UnavailableSafetyGate();
        var access=mock(sihyeong.johbab.safety.RecruitmentAccessPolicy.class);
        var revisions=mock(RevisionRepository.class);
        var participants=mock(sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository.class);
        var members=mock(RecruitmentMemberRepository.class);
        var query=new RecruitmentQueryService(gate,access,recruitments,revisions,participants,members);
        var approval=new RecruitmentApprovalService(gate,mock(sihyeong.johbab.idempotency.IdempotencyExecutor.class),access,recruitments,applications,revisions,mock(ChangeProposalRepository.class),mock(sihyeong.johbab.appointment.infrastructure.AppointmentRepository.class),participants,members);
        var block=new sihyeong.johbab.safety.MemberBlockService(gate,access,members,mock(sihyeong.johbab.safety.MemberBlockRepository.class),applications,revisions,participants,mock(sihyeong.johbab.matching.infrastructure.MealOfferRepository.class));
        mvc=MockMvcBuilders.standaloneSetup(new RecruitmentController(service),new RecruitmentReadController(query),new RecruitmentApprovalController(approval),new sihyeong.johbab.safety.MemberBlockController(block)).setControllerAdvice(new GlobalExceptionHandler()).build();
    }
    @Test void unauthenticatedPostIsRejected() throws Exception {
        mvc.perform(post("/api/v1/recruitments/1/applications").header("Idempotency-Key","test-key").contentType(MediaType.APPLICATION_JSON).content("{\"revisionId\":1}"))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(recruitments,applications);
    }
    @Test void authenticatedPostFailsClosedUntilSafetyDependenciesExist() throws Exception {
        mvc.perform(post("/api/v1/recruitments/1/applications").principal(()->"2").header("Idempotency-Key","test-key").contentType(MediaType.APPLICATION_JSON).content("{\"revisionId\":1}"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        verifyNoInteractions(recruitments,applications);
    }
    @Test void blankIdempotencyKeyIsRejected() throws Exception {
        mvc.perform(post("/api/v1/recruitments/1/applications").principal(()->"2").header("Idempotency-Key"," ").contentType(MediaType.APPLICATION_JSON).content("{\"revisionId\":1}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(recruitments,applications);
    }
    @Test void recruitmentCreationIsAlsoBlockedUntilReady() throws Exception {
        String body="{\"title\":\"점심\",\"areaId\":1,\"capacity\":2,\"mealTerms\":{\"startAt\":\"2030-01-01T03:00:00Z\",\"endAt\":\"2030-01-01T04:00:00Z\",\"food\":\"한식\"}}";
        mvc.perform(post("/api/v1/recruitments").principal(()->"1").header("Idempotency-Key","test-key").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        verifyNoInteractions(recruitments,applications);
    }


    @Test void readAndApprovalEndpointsFailClosedUntilPolicyIsReady() throws Exception {
        mvc.perform(get("/api/v1/recruitments").principal(()->"1").param("areaId","1"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        mvc.perform(get("/api/v1/recruitments/1").principal(()->"1"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        mvc.perform(post("/api/v1/recruitments/1/applications/2/approval").principal(()->"1").header("Idempotency-Key","key"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        verifyNoInteractions(recruitments,applications);
    }

    @Test void blockEndpointsCannotBypassSafetyGate() throws Exception {
        mvc.perform(put("/api/v1/me/blocks/2").principal(()->"1"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        mvc.perform(delete("/api/v1/me/blocks/2").principal(()->"1"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("C006"));
        verifyNoInteractions(recruitments,applications);
    }

    @Test void endedSummaryDoesNotSerializePrivateFields() throws Exception {
        var service=mock(MyApplicationService.class);
        when(service.detail(2L,1L)).thenReturn(new MyApplicationService.EndedSummary("1","ENDED","2030-01-01T03:00Z","2030-01-01T04:00Z"));
        var client=MockMvcBuilders.standaloneSetup(new sihyeong.johbab.recruitment.api.MyApplicationDetailController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
        client.perform(get("/api/v1/me/applications/1").principal(()->"2"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ENDED"))
            .andExpect(jsonPath("$.data.food").doesNotExist()).andExpect(jsonPath("$.data.initialTerms").doesNotExist())
            .andExpect(jsonPath("$.data.currentTerms").doesNotExist()).andExpect(jsonPath("$.data.author").doesNotExist())
            .andExpect(jsonPath("$.data.meetingPlace").doesNotExist()).andExpect(jsonPath("$.data.reason").doesNotExist());
    }
    @Test void detailAndReconfirmationRemainBlockedByDefaultGate() throws Exception {
        var gate=new UnavailableSafetyGate();
        var service=new MyApplicationService(gate,mock(sihyeong.johbab.safety.RecruitmentAccessPolicy.class),applications,recruitments,mock(RevisionRepository.class),mock(RecruitmentMemberRepository.class),mock(sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository.class));
        var client=MockMvcBuilders.standaloneSetup(new sihyeong.johbab.recruitment.api.MyApplicationDetailController(service)).setControllerAdvice(new GlobalExceptionHandler()).build();
        client.perform(get("/api/v1/me/applications/1").principal(()->"2")).andExpect(status().isServiceUnavailable());
        client.perform(post("/api/v1/me/applications/1/reconfirmation").principal(()->"2").contentType(MediaType.APPLICATION_JSON).content("{\"revisionId\":1}"))
            .andExpect(status().isServiceUnavailable());
        verifyNoInteractions(applications,recruitments);
    }
}
