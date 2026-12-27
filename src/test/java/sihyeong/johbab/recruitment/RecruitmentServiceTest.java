package sihyeong.johbab.recruitment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.*;
import java.util.Optional;
import java.util.function.Supplier;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.recruitment.api.RecruitmentController;
import sihyeong.johbab.recruitment.api.RecruitmentController.*;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.member.domain.entity.Member;

class RecruitmentServiceTest {
    RecruitmentRepository recruitments = mock(RecruitmentRepository.class);
    RevisionRepository revisions = mock(RevisionRepository.class);
    ApplicationRepository applications = mock(ApplicationRepository.class);
    RecruitmentMemberRepository members = mock(RecruitmentMemberRepository.class);
    RecruitmentAreaRepository areas = mock(RecruitmentAreaRepository.class);
    RecruitmentMemberAreaRepository memberAreas = mock(RecruitmentMemberAreaRepository.class);
    sihyeong.johbab.safety.RecruitmentAccessPolicy access = mock(sihyeong.johbab.safety.RecruitmentAccessPolicy.class);
    IdempotencyExecutor idempotency = mock(IdempotencyExecutor.class);
    RecruitmentSafetyGate gate;
    RecruitmentService service;
    @BeforeEach void setup() {
        gate=mock(RecruitmentSafetyGate.class);
        when(recruitments.findAuthorId(anyLong())).thenReturn(Optional.of(1L));
        when(members.findLocked(anyLong())).thenReturn(Optional.of(mock(Member.class)));
        when(idempotency.execute(anyLong(),anyString(),anyString(),anyString(),any(),any(),any())).thenAnswer(invocation -> ((Supplier<?>) invocation.getArgument(4)).get());
        service=new RecruitmentService(gate,recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
    }
    @Test void defaultGateRejectsWritesBeforeAnyDatabaseAccess() {
        service=new RecruitmentService(new UnavailableSafetyGate(),recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        var terms=new MealTerms(OffsetDateTime.now().plusDays(1),OffsetDateTime.now().plusDays(1).plusHours(1),"한식");
        assertEquals(503,assertThrows(BizException.class,()->service.create(1,"key",new CreateRequest("점심",terms,1L,2,null,null))).getErrorCode().getStatus().value());
        assertEquals(503,assertThrows(BizException.class,()->service.apply(2,"key",1,new ApplyRequest(null,1L))).getErrorCode().getStatus().value());
        verifyNoInteractions(recruitments,revisions,applications,members,areas,memberAreas);
    }
    @Test void unauthenticatedControllerCannotCallService() {
        var mockService=mock(RecruitmentService.class);
        var controller=new RecruitmentController(mockService);
        assertThrows(BizException.class,()->controller.apply(null,1,"key",new ApplyRequest(null,1L)));
        verifyNoInteractions(mockService);
    }
    @Test void rejectsApplicationWhenRecruitmentIsClosed() {
        var recruitment=mock(Recruitment.class); var author=mock(Member.class); var applicant=mock(Member.class); var revision=mock(RecruitmentRevision.class);
        when(recruitments.findLocked(1)).thenReturn(Optional.of(recruitment));
        when(members.findById(2L)).thenReturn(Optional.of(applicant));
        when(revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(1)).thenReturn(Optional.of(revision));
        when(recruitment.getAuthor()).thenReturn(author); when(author.getId()).thenReturn(1L);
        when(recruitment.getStatus()).thenReturn(Recruitment.Status.CLOSED);
        assertEquals(409,assertThrows(BizException.class,()->service.apply(2,"key",1,new ApplyRequest(null,10L))).getErrorCode().getStatus().value());
        verify(applications,never()).save(any());
    }
    @Test void rejectsApplicationWhenConditionsChanged() {
        var recruitment=mock(Recruitment.class); var author=mock(Member.class); var applicant=mock(Member.class); var revision=mock(RecruitmentRevision.class);
        when(recruitments.findLocked(1)).thenReturn(Optional.of(recruitment));
        when(members.findById(2L)).thenReturn(Optional.of(applicant));
        when(revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(1)).thenReturn(Optional.of(revision));
        when(recruitment.getAuthor()).thenReturn(author); when(author.getId()).thenReturn(1L);
        when(recruitment.getStatus()).thenReturn(Recruitment.Status.OPEN); when(revision.getId()).thenReturn(11L);
        assertEquals(409,assertThrows(BizException.class,()->service.apply(2,"key",1,new ApplyRequest(null,10L))).getErrorCode().getStatus().value());
        verify(applications,never()).save(any());
    }
    @Test void createRejectsReversedTimeBeforeDatabaseAccess() {
        var start=OffsetDateTime.now().plusDays(1);
        var terms=new MealTerms(start,start.minusMinutes(1),"한식");
        assertThrows(BizException.class,()->service.create(1,"key",new CreateRequest("점심",terms,1L,2,null,null)));
        verifyNoInteractions(recruitments,revisions,applications,members,areas,memberAreas);
    }
    @Test void restrictedMemberCannotCreateRecruitment() {
        when(members.findById(1L)).thenReturn(Optional.of(mock(Member.class)));
        doThrow(new BizException(sihyeong.johbab.common.response.code.CommonErrorCode.FORBIDDEN)).when(access).requireActive(1L);
        var start=OffsetDateTime.now().plusDays(1);
        var terms=new MealTerms(start,start.plusHours(1),"한식");
        assertEquals(403,assertThrows(BizException.class,()->service.create(1,"key",new CreateRequest("점심",terms,3L,2,null,null))).getErrorCode().getStatus().value());
        verify(recruitments,never()).save(any());
    }
    @Test void createRequiresCurrentPrimaryVerificationAndRegisteredRecruitmentArea() {
        var member=mock(Member.class); var area=mock(sihyeong.johbab.area.domain.entity.Area.class);
        when(members.findById(1L)).thenReturn(Optional.of(member));
        when(areas.findById(3L)).thenReturn(Optional.of(area)); when(area.getId()).thenReturn(3L);
        var start=OffsetDateTime.now().plusDays(1);
        var request=new CreateRequest("점심",new MealTerms(start,start.plusHours(1),"한식"),3L,2,null,null);
        when(memberAreas.existsByMemberIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(eq(1L),any())).thenReturn(false);
        assertEquals(403,assertThrows(BizException.class,()->service.create(1,"expired",request)).getErrorCode().getStatus().value());
        when(memberAreas.existsByMemberIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(eq(1L),any())).thenReturn(true);
        when(memberAreas.existsByMemberIdAndAreaId(1L,3L)).thenReturn(false);
        assertEquals(403,assertThrows(BizException.class,()->service.create(1,"unregistered",request)).getErrorCode().getStatus().value());
        verify(recruitments,never()).save(any());
    }
    @Test void validCreateSavesRecruitmentAndFirstRevision() {
        var member=mock(Member.class); var area=mock(sihyeong.johbab.area.domain.entity.Area.class);
        var saved=mock(Recruitment.class); var savedRevision=mock(RecruitmentRevision.class);
        when(members.findById(1L)).thenReturn(Optional.of(member)); when(areas.findById(3L)).thenReturn(Optional.of(area)); when(area.getId()).thenReturn(3L);
        when(memberAreas.existsByMemberIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(eq(1L),any())).thenReturn(true);
        when(memberAreas.existsByMemberIdAndAreaId(1L,3L)).thenReturn(true);
        when(recruitments.save(any())).thenReturn(saved); when(saved.getId()).thenReturn(7L); when(saved.getStatus()).thenReturn(Recruitment.Status.OPEN);
        when(revisions.save(any())).thenReturn(savedRevision); when(savedRevision.getId()).thenReturn(8L);
        var start=OffsetDateTime.now().plusDays(1); var terms=new MealTerms(start,start.plusHours(1),"한식");
        var result=service.create(1,"key",new CreateRequest("점심",terms,3L,2,null,null));
        assertEquals("7",result.recruitmentId()); assertEquals("8",result.revisionId());
        verify(recruitments).save(any()); verify(revisions).save(any());
    }


    @Test void applicantCanCancelPendingApplication() {
        var member=Member.builder().id(2L).nickname("신청자").build();
        var recruitment=Recruitment.builder().id(5L).build();
        var application=RecruitmentApplication.builder().id(6L).applicant(member).recruitment(recruitment).status(RecruitmentApplication.Status.PENDING).build();
        when(applications.findById(6L)).thenReturn(Optional.of(application));
        when(recruitments.findLocked(5L)).thenReturn(Optional.of(recruitment));
        when(applications.findLocked(6L)).thenReturn(Optional.of(application));
        assertEquals("CANCELLED", service.cancel(2L,"key",6L).status());
    }
    @Test void otherMemberCannotCancelApplication() {
        var member=Member.builder().id(2L).nickname("신청자").build();
        var recruitment=Recruitment.builder().id(5L).build();
        var application=RecruitmentApplication.builder().id(6L).applicant(member).recruitment(recruitment).status(RecruitmentApplication.Status.PENDING).build();
        when(applications.findById(6L)).thenReturn(Optional.of(application));
        when(recruitments.findLocked(5L)).thenReturn(Optional.of(recruitment));
        when(applications.findLocked(6L)).thenReturn(Optional.of(application));
        assertEquals(404,assertThrows(BizException.class,()->service.cancel(3L,"key",6L)).getErrorCode().getStatus().value());
        assertEquals(RecruitmentApplication.Status.PENDING,application.getStatus());
    }
    @Test void authorCanRejectPendingApplication() {
        var author=Member.builder().id(1L).nickname("작성자").build();
        var recruitment=Recruitment.builder().id(5L).author(author).build();
        var application=RecruitmentApplication.builder().id(6L).recruitment(recruitment).status(RecruitmentApplication.Status.PENDING).build();
        when(recruitments.findLocked(5L)).thenReturn(Optional.of(recruitment));
        when(applications.findLocked(6L)).thenReturn(Optional.of(application));
        assertEquals("REJECTED",service.reject(1L,"key",5L,6L).status());
    }
    @Test void nonAuthorCannotRejectApplication() {
        var author=Member.builder().id(1L).nickname("작성자").build();
        var recruitment=Recruitment.builder().id(5L).author(author).build();
        when(recruitments.findLocked(5L)).thenReturn(Optional.of(recruitment));
        assertEquals(404,assertThrows(BizException.class,()->service.reject(2L,"key",5L,6L)).getErrorCode().getStatus().value());
        verifyNoInteractions(applications);
    }
    @Test void unavailableGateBlocksCancelAndReject() {
        service=new RecruitmentService(new UnavailableSafetyGate(),recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        assertEquals(503,assertThrows(BizException.class,()->service.cancel(1,"key",6)).getErrorCode().getStatus().value());
        assertEquals(503,assertThrows(BizException.class,()->service.reject(1,"key",5,6)).getErrorCode().getStatus().value());
        verifyNoInteractions(recruitments,applications);
    }

    @Test void cannotRejectApplicationFromAnotherRecruitment() {
        var author=Member.builder().id(1L).nickname("작성자").build();
        var recruitment=Recruitment.builder().id(5L).author(author).build();
        var other=Recruitment.builder().id(9L).build();
        var application=RecruitmentApplication.builder().id(6L).recruitment(other).status(RecruitmentApplication.Status.PENDING).build();
        when(recruitments.findLocked(5L)).thenReturn(Optional.of(recruitment));
        when(applications.findLocked(6L)).thenReturn(Optional.of(application));
        assertEquals(404,assertThrows(BizException.class,()->service.reject(1L,"key",5L,6L)).getErrorCode().getStatus().value());
        assertEquals(RecruitmentApplication.Status.PENDING,application.getStatus());
    }
    @Test void cannotCancelNonPendingApplication() {
        var member=Member.builder().id(2L).nickname("신청자").build();
        var recruitment=Recruitment.builder().id(5L).build();
        var application=RecruitmentApplication.builder().id(6L).applicant(member).recruitment(recruitment).status(RecruitmentApplication.Status.APPROVED).build();
        when(applications.findById(6L)).thenReturn(Optional.of(application));
        when(recruitments.findLocked(5L)).thenReturn(Optional.of(recruitment));
        when(applications.findLocked(6L)).thenReturn(Optional.of(application));
        assertEquals(409,assertThrows(BizException.class,()->service.cancel(2L,"key",6L)).getErrorCode().getStatus().value());
        assertEquals(RecruitmentApplication.Status.APPROVED,application.getStatus());
    }
}
