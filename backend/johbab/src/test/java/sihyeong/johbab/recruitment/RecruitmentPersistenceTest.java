package sihyeong.johbab.recruitment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.member.domain.entity.MemberArea;
import sihyeong.johbab.recruitment.api.RecruitmentController.*;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.infrastructure.*;

@SpringBootTest(properties = {
    "spring.config.import=optional:classpath:config/database-dev.properties",
    "spring.datasource.url=jdbc:h2:mem:recruitment_api;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Transactional
class RecruitmentPersistenceTest {
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired sihyeong.johbab.idempotency.IdempotencyExecutor idempotency;
    @Autowired sihyeong.johbab.safety.RecruitmentAccessPolicy access;
    @Autowired sihyeong.johbab.safety.MemberBlockRepository blocks;
    @Autowired sihyeong.johbab.matching.infrastructure.MealOfferRepository offers;
    @Autowired sihyeong.johbab.safety.MemberRestrictionRepository restrictions;
    @Autowired sihyeong.johbab.appointment.infrastructure.AppointmentRepository appointments;
    @Autowired sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository participants;
    @Autowired RecruitmentRepository recruitments;
    @Autowired ChangeProposalRepository changes;
    @Autowired RevisionRepository revisions;
    @Autowired ApplicationRepository applications;
    @Autowired RecruitmentMemberRepository members;
    @Autowired RecruitmentAreaRepository areas;
    @Autowired RecruitmentMemberAreaRepository memberAreas;

    @Test void createAndApplyPersistRelatedRecordsWhenTestGateAllows() {
        var author=members.saveAndFlush(Member.builder().createdById("test:author").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test:applicant").nickname("신청자").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test:area").externalAreaCode("1111000000").name("한솔동").build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test:author").member(author).area(area).primaryArea(true).areaVerifiedAt(LocalDateTime.now(ZoneOffset.UTC)).build());
        var service=new RecruitmentService(mock(RecruitmentSafetyGate.class),recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
        var created=service.create(author.getId(),"test-create",new CreateRequest("점심",new MealTerms(start,start.plusHours(1),"한식"),area.getId(),3,null,null));
        var applied=service.apply(applicant.getId(),"test-apply",Long.parseLong(created.recruitmentId()),new ApplyRequest("반가워요",Long.parseLong(created.revisionId())));
        var replay=service.apply(applicant.getId(),"test-apply",Long.parseLong(created.recruitmentId()),new ApplyRequest("반가워요",Long.parseLong(created.revisionId())));
        assertEquals(applied, replay);
        assertEquals(1, applications.count());
        var conflict=assertThrows(sihyeong.johbab.common.exception.BizException.class, () ->
            service.apply(applicant.getId(),"test-apply",Long.parseLong(created.recruitmentId()),new ApplyRequest("다른 요청",Long.parseLong(created.revisionId()))));
        assertEquals("IDEMPOTENCY_KEY_REUSED", conflict.getErrorCode().getCode());
        applications.flush();
        var stored=applications.findById(Long.parseLong(applied.applicationId())).orElseThrow();
        assertEquals("PENDING",applied.status()); assertEquals(author.getId(),stored.getRecruitment().getAuthor().getId());
        assertEquals(applicant.getId(),stored.getApplicant().getId()); assertEquals(Long.parseLong(created.revisionId()),stored.getConfirmedRevision().getId());
        assertEquals("반가워요",stored.getNote());
    }

    @Test void readHidesBlockedAuthorsButAllowsConfirmedGroupDetailWithoutLeakingPlaceToOthers() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var viewer=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());
        var stranger=members.saveAndFlush(Member.builder().createdById("test").nickname("다른 사람").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000001").name("한솔동").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(1);
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("점심").meetingPlace("비공개 장소").participantCapacity(3).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
        var appointment=appointments.saveAndFlush(sihyeong.johbab.appointment.domain.entity.Appointment.builder().createdById("test").recruitment(r).mealStart(start).mealEnd(start.plusHours(1)).food("한식").status(sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED).build());
        participants.saveAndFlush(sihyeong.johbab.appointment.domain.entity.AppointmentMember.builder().createdById("test").appointment(appointment).member(author).joinedAt(start.minusDays(1)).build());
        participants.saveAndFlush(sihyeong.johbab.appointment.domain.entity.AppointmentMember.builder().createdById("test").appointment(appointment).member(viewer).joinedAt(start.minusDays(1)).build());
        var service=new RecruitmentQueryService(mock(RecruitmentSafetyGate.class),access,recruitments,revisions,participants,members);
        assertNull(service.detail(stranger.getId(),r.getId()).meetingPlace());
        assertEquals("비공개 장소",service.detail(viewer.getId(),r.getId()).meetingPlace());
        assertEquals(2,service.list(viewer.getId(),area.getId(),20,null).items().getFirst().confirmedCount());
        var blocking=new sihyeong.johbab.safety.MemberBlockService(mock(RecruitmentSafetyGate.class),access,members,blocks,applications,revisions,participants,offers);
        assertEquals(400,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->blocking.block(author.getId(),viewer.getId(),false)).getErrorCode().getStatus().value());
        assertTrue(blocking.block(author.getId(),viewer.getId(),true).active());
        assertEquals(2,participants.countActive(r.getId()));
        assertTrue(service.list(viewer.getId(),area.getId(),20,null).items().isEmpty());
        assertEquals("비공개 장소",service.detail(viewer.getId(),r.getId()).meetingPlace());
        assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.detail(viewer.getId(),-1));
        blocks.saveAndFlush(new sihyeong.johbab.safety.MemberBlock(stranger,author,true));
        var denied=assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.detail(stranger.getId(),r.getId()));
        assertEquals(404,denied.getErrorCode().getStatus().value());
        restrictions.saveAndFlush(new sihyeong.johbab.safety.MemberRestriction(viewer,true));
        assertEquals(403,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.list(viewer.getId(),area.getId(),20,null)).getErrorCode().getStatus().value());
    }

    @Test void approvalRejectsBlockedMembersAndClosesRemainingApplicationsOnLastSeat() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var first=members.saveAndFlush(Member.builder().createdById("test").nickname("첫 신청자").build());
        var second=members.saveAndFlush(Member.builder().createdById("test").nickname("다른 신청자").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000002").name("한솔동").build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(author).area(area).primaryArea(true).areaVerifiedAt(LocalDateTime.now(ZoneOffset.UTC)).build());
        var gate=mock(RecruitmentSafetyGate.class);
        var service=new RecruitmentService(gate,recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        var approval=new RecruitmentApprovalService(gate,idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
        var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
        var created=service.create(author.getId(),"create",new CreateRequest("점심",new MealTerms(start,start.plusHours(1),"한식"),area.getId(),2,null,null));
        long recruitmentId=Long.parseLong(created.recruitmentId());long revisionId=Long.parseLong(created.revisionId());
        var a=service.apply(first.getId(),"first",recruitmentId,new ApplyRequest(null,revisionId));
        var b=service.apply(second.getId(),"second",recruitmentId,new ApplyRequest(null,revisionId));
        var block=blocks.saveAndFlush(new sihyeong.johbab.safety.MemberBlock(first,author,true));
        assertThrows(sihyeong.johbab.common.exception.BizException.class,()->approval.approve(author.getId(),"approve",recruitmentId,Long.parseLong(a.applicationId())));
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING,applications.findById(Long.parseLong(a.applicationId())).orElseThrow().getStatus());
        blocks.delete(block);blocks.flush();
        var result=approval.approve(author.getId(),"approve",recruitmentId,Long.parseLong(a.applicationId()));
        assertEquals("APPROVED",result.status());
        entityManager.flush(); entityManager.clear();
        assertEquals(result,approval.approve(author.getId(),"approve",recruitmentId,Long.parseLong(a.applicationId())));
        assertEquals(2,participants.countActive(recruitmentId));
        assertEquals(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.CLOSED,recruitments.findById(recruitmentId).orElseThrow().getStatus());
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.FULL,applications.findById(Long.parseLong(b.applicationId())).orElseThrow().getStatus());
    }

    @Test void overlapChecksConfirmedIntervalsAndExcludesSameGroup() {
        var member=members.saveAndFlush(Member.builder().createdById("test").nickname("회원").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000003").name("한솔동").build());
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(member).area(area).title("점심").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(1).withNano(0);
        var appointment=appointments.saveAndFlush(sihyeong.johbab.appointment.domain.entity.Appointment.builder().createdById("test").recruitment(r).mealStart(start).mealEnd(start.plusHours(1)).food("한식").status(sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED).build());
        participants.saveAndFlush(sihyeong.johbab.appointment.domain.entity.AppointmentMember.builder().createdById("test").appointment(appointment).member(member).joinedAt(start.minusDays(1)).build());
        assertTrue(participants.overlapsOther(member.getId(),r.getId()+100,start.plusMinutes(30),start.plusHours(2)));
        assertFalse(participants.overlapsOther(member.getId(),r.getId()+100,start.plusHours(1),start.plusHours(2)));
        assertFalse(participants.overlapsOther(member.getId(),r.getId(),start,start.plusHours(1)));
    }

    @Test void approvalRejectsStaleConditionsAndLeavesApplicationPending() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000004").name("한솔동").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(1);
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var old=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
        var a=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(old).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(2).mealStart(start.plusHours(1)).mealEnd(start.plusHours(2)).food("한식").build());
        var service=new RecruitmentApprovalService(mock(RecruitmentSafetyGate.class),idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
        var failure=assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.approve(author.getId(),"stale",r.getId(),a.getId()));
        assertEquals(409,failure.getErrorCode().getStatus().value());
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING,a.getStatus());
        assertTrue(appointments.findByRecruitmentId(r.getId()).isEmpty());
    }

    @Test void blockEndsPendingApplicationsAndOffersAndUnblockDoesNotRestoreThem() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000010").name("동네").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2).withNano(0);
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("비공개 제목").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var old=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
        revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(2).mealStart(start.plusHours(1)).mealEnd(start.plusHours(2)).food("양식").build());
        var a=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(old).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        var reverseRecruitment=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(applicant).area(area).title("역방향").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var reverseRevision=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(reverseRecruitment).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
        var reverseApplication=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(reverseRecruitment).applicant(author).confirmedRevision(reverseRevision).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        var o=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(applicant).recipient(author).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("한식").meetingPlace("장소").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING).build());
        var service=new sihyeong.johbab.safety.MemberBlockService(mock(RecruitmentSafetyGate.class),access,members,blocks,applications,revisions,participants,offers);
        assertTrue(service.block(author.getId(),applicant.getId(),false).active());
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.ENDED_BLOCK,a.getStatus());
        assertEquals(start.plusHours(1),a.getEndedMealStart());assertEquals(start.plusHours(2),a.getEndedMealEnd());
        assertEquals(author.getId(),a.getEndedByMemberId());assertNotNull(a.getEndedAt());
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.ENDED_BLOCK,reverseApplication.getStatus());
        assertEquals(sihyeong.johbab.matching.domain.entity.MealOffer.Status.ENDED_BLOCK,o.getStatus());
        entityManager.flush();entityManager.clear();
        blocks.saveAndFlush(new sihyeong.johbab.safety.MemberBlock(members.findById(applicant.getId()).orElseThrow(),members.findById(author.getId()).orElseThrow(),true));
        assertFalse(service.unblock(author.getId(),applicant.getId()).active());
        assertTrue(access.isBlocked(author.getId(),applicant.getId()));
        assertFalse(service.unblock(applicant.getId(),author.getId()).active());
        assertFalse(access.isBlocked(author.getId(),applicant.getId()));
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.ENDED_BLOCK,applications.findById(a.getId()).orElseThrow().getStatus());
        assertEquals(sihyeong.johbab.matching.domain.entity.MealOffer.Status.ENDED_BLOCK,offers.findById(o.getId()).orElseThrow().getStatus());
    }

    @Test void restrictionsEndPendingApplicationsAndReleaseOnlyOneRestriction() {
        var operator=members.saveAndFlush(Member.builder().createdById("test").nickname("운영자").build());
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000011").name("동네").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2).withNano(0);
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var v=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
        var a=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(v).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        var offer=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(applicant).recipient(author).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("한식").meetingPlace("장소").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING).build());
        var service=new sihyeong.johbab.safety.MemberRestrictionService(mock(RecruitmentSafetyGate.class),mock(sihyeong.johbab.safety.RestrictionOperatorAuthorization.class),members,restrictions,applications,revisions,offers);
        var first=service.issue(operator.getId(),applicant.getId(),1);assertTrue(first.effectsPending());
        entityManager.flush();entityManager.clear();
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.ENDED_RESTRICTION,applications.findById(a.getId()).orElseThrow().getStatus());
        assertEquals(sihyeong.johbab.matching.domain.entity.MealOffer.Status.ENDED_RESTRICTION,offers.findById(offer.getId()).orElseThrow().getStatus());
        var second=service.issue(operator.getId(),applicant.getId(),7);
        entityManager.flush();entityManager.clear();
        assertTrue(restrictions.isEffective(applicant.getId(),LocalDateTime.now(ZoneOffset.UTC).plusDays(2)));
        assertFalse(restrictions.isEffective(applicant.getId(),LocalDateTime.now(ZoneOffset.UTC).plusDays(8)));
        service.release(operator.getId(),Long.parseLong(first.restrictionId()));
        entityManager.flush();entityManager.clear();
        assertTrue(access.isRestricted(applicant.getId()));
        service.release(operator.getId(),Long.parseLong(second.restrictionId()));
        entityManager.flush();entityManager.clear();
        assertFalse(access.isRestricted(applicant.getId()));
        assertEquals(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.ENDED_RESTRICTION,applications.findById(a.getId()).orElseThrow().getStatus());
        assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.issue(operator.getId(),applicant.getId(),2));
        var guarded=new sihyeong.johbab.safety.MemberRestrictionService(mock(RecruitmentSafetyGate.class),new sihyeong.johbab.safety.UnavailableRestrictionOperatorAuthorization(),members,restrictions,applications,revisions,offers);
        assertEquals(503,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->guarded.issue(operator.getId(),applicant.getId(),1)).getErrorCode().getStatus().value());
    }
}
