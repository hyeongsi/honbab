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
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(applicant).area(area).primaryArea(false).build());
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

    @Test void creationUsesVerifiedPrimaryAndAllowsRegisteredSecondaryArea() {
        var valid=members.saveAndFlush(Member.builder().createdById("test").nickname("valid").build());
        var expired=members.saveAndFlush(Member.builder().createdById("test").nickname("expired").build());
        var primary=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("region-primary-test").name("primary").build());
        var secondary=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("region-secondary-test").name("secondary").build());
        var now=LocalDateTime.now(ZoneOffset.UTC);
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(valid).area(primary).primaryArea(true).areaVerifiedAt(now.minusDays(89)).build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(valid).area(secondary).primaryArea(false).build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(expired).area(primary).primaryArea(true).areaVerifiedAt(now.minusDays(91)).build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(expired).area(secondary).primaryArea(false).build());
        var service=new RecruitmentService(mock(RecruitmentSafetyGate.class),recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
        var request=new CreateRequest("meal",new MealTerms(start,start.plusHours(1),"food"),secondary.getId(),2,null,null);
        assertDoesNotThrow(()->access.requireSelectedArea(valid.getId(),primary.getId()));
        assertDoesNotThrow(()->access.requireSelectedArea(expired.getId(),secondary.getId()));
        assertEquals(403,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->access.requireSelectedArea(expired.getId(),primary.getId())).getErrorCode().getStatus().value());
        assertEquals(503,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->access.requireSelectedArea(valid.getId(),999999L)).getErrorCode().getStatus().value());
        assertNotNull(service.create(valid.getId(),"valid-region",request).recruitmentId());
        assertEquals(403,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.create(expired.getId(),"expired-region",request)).getErrorCode().getStatus().value());
    }

    @Test void browseAndApplyRequireServerKnownAreaEvidence() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("applicant").build());
        var expired=members.saveAndFlush(Member.builder().createdById("test").nickname("expired").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("browse-policy").name("area").build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(applicant).area(area).primaryArea(false).build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(expired).area(area).primaryArea(true).areaVerifiedAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(91)).build());
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(3).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(1);
        var v=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("food").build());
        var gate=mock(RecruitmentSafetyGate.class);
        var query=new RecruitmentQueryService(gate,access,recruitments,revisions,participants,members);
        var writer=new RecruitmentService(gate,recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        assertEquals(1,query.list(applicant.getId(),area.getId(),20,null).items().size());
        assertEquals(403,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->query.list(expired.getId(),area.getId(),20,null)).getErrorCode().getStatus().value());
        assertEquals(503,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->query.list(author.getId(),area.getId(),20,null)).getErrorCode().getStatus().value());
        assertEquals(403,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->writer.apply(expired.getId(),"expired-apply",r.getId(),new ApplyRequest(null,v.getId()))).getErrorCode().getStatus().value());
        assertEquals("PENDING",writer.apply(applicant.getId(),"secondary-apply",r.getId(),new ApplyRequest(null,v.getId())).status());
    }

    @Test void readHidesBlockedAuthorsButAllowsConfirmedGroupDetailWithoutLeakingPlaceToOthers() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var viewer=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());
        var stranger=members.saveAndFlush(Member.builder().createdById("test").nickname("다른 사람").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000001").name("한솔동").build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(viewer).area(area).primaryArea(false).build());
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
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(first).area(area).primaryArea(false).build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(second).area(area).primaryArea(false).build());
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
        var service=new sihyeong.johbab.safety.MemberRestrictionService(mock(RecruitmentSafetyGate.class),mock(sihyeong.johbab.safety.RestrictionOperatorAuthorization.class),members,restrictions,applications,revisions,offers,mock(org.springframework.context.ApplicationEventPublisher.class));
        var first=service.issue(operator.getId(),applicant.getId(),1);assertTrue(first.effectsPending());
        new sihyeong.johbab.safety.RestrictionCancellationProcessor(restrictions,members,recruitments,revisions,appointments,participants,applications,offers).process(Long.parseLong(first.restrictionId()),LocalDateTime.now(ZoneOffset.UTC).plusSeconds(1));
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
        var guarded=new sihyeong.johbab.safety.MemberRestrictionService(mock(RecruitmentSafetyGate.class),new sihyeong.johbab.safety.UnavailableRestrictionOperatorAuthorization(),members,restrictions,applications,revisions,offers,mock(org.springframework.context.ApplicationEventPublisher.class));
        assertEquals(503,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->guarded.issue(operator.getId(),applicant.getId(),1)).getErrorCode().getStatus().value());
    }

    @Test void preservesOriginalTermsAcrossReconfirmationAndLaterChange() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var other=members.saveAndFlush(Member.builder().createdById("test").nickname("타인").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000031").name("동네").build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(applicant).area(area).primaryArea(false).build());
        memberAreas.saveAndFlush(MemberArea.builder().createdById("test").member(author).area(area).primaryArea(true).areaVerifiedAt(LocalDateTime.now(ZoneOffset.UTC)).build());
        var gate=mock(RecruitmentSafetyGate.class);
        var writer=new RecruitmentService(gate,recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
        var reader=new MyApplicationService(gate,access,applications,recruitments,revisions,members,participants);
        var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
        var created=writer.create(author.getId(),"terms-create",new CreateRequest("점심",new MealTerms(start,start.plusHours(1),"한식"),area.getId(),3,null,"비공개 장소"));
        long rid=Long.parseLong(created.recruitmentId());long v1id=Long.parseLong(created.revisionId());
        var applied=writer.apply(applicant.getId(),"terms-apply",rid,new ApplyRequest(null,v1id));
        long aid=Long.parseLong(applied.applicationId());
        var recruitment=recruitments.findById(rid).orElseThrow();
        var v2=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(recruitment).revisionNo(2).mealStart(start.plusHours(1).toLocalDateTime()).mealEnd(start.plusHours(2).toLocalDateTime()).food("양식").build());
        var before=(MyApplicationService.Detail)reader.detail(applicant.getId(),aid);
        assertEquals("한식",before.initialTerms().food());assertEquals("양식",before.currentTerms().food());assertTrue(before.needsReconfirmation());
        assertEquals(404,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->reader.detail(other.getId(),aid)).getErrorCode().getStatus().value());
        assertEquals(409,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->reader.reconfirm(applicant.getId(),aid,v1id)).getErrorCode().getStatus().value());
        assertFalse(reader.reconfirm(applicant.getId(),aid,v2.getId()).needsReconfirmation());
        entityManager.flush();entityManager.clear();
        var confirmed=applications.findById(aid).orElseThrow();assertEquals(v1id,confirmed.getInitialRevision().getId());assertEquals(v2.getId(),confirmed.getConfirmedRevision().getId());
        var r2=recruitments.findById(rid).orElseThrow();
        revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r2).revisionNo(3).mealStart(start.plusHours(2).toLocalDateTime()).mealEnd(start.plusHours(3).toLocalDateTime()).food("일식").build());
        var after=(MyApplicationService.Detail)reader.detail(applicant.getId(),aid);
        assertEquals("한식",after.initialTerms().food());assertEquals("일식",after.currentTerms().food());assertTrue(after.needsReconfirmation());
    }
    @Test void blockEndedApplicationShowsOnlyFrozenTimeAndNeverTerms() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var other=members.saveAndFlush(Member.builder().createdById("test").nickname("타인").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000032").name("동네").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2).withNano(0);
        var recruitment=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("비공개 제목").meetingPlace("비공개 장소").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var revision=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(recruitment).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("비공개 음식").build());
        var a=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(recruitment).applicant(applicant).initialRevision(revision).confirmedRevision(revision).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        a.recordUpdatedBy("member:"+author.getId());a.endForBlock(author.getId(),start.minusDays(1),revision);
        entityManager.flush();entityManager.clear();
        var savedRecruitment=recruitments.findById(recruitment.getId()).orElseThrow();
        revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(savedRecruitment).revisionNo(2).mealStart(start.plusHours(3)).mealEnd(start.plusHours(4)).food("변경된 음식").build());
        blocks.saveAndFlush(new sihyeong.johbab.safety.MemberBlock(members.findById(author.getId()).orElseThrow(),members.findById(applicant.getId()).orElseThrow(),true));
        var reader=new MyApplicationService(mock(RecruitmentSafetyGate.class),access,applications,recruitments,revisions,members,participants);
        var view=(MyApplicationService.EndedSummary)reader.detail(applicant.getId(),a.getId());
        assertEquals("ENDED",view.status());assertEquals(start.atOffset(ZoneOffset.UTC).toString(),view.scheduledStartAt());
        assertEquals(4,view.getClass().getRecordComponents().length);
        assertEquals(404,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->reader.detail(other.getId(),a.getId())).getErrorCode().getStatus().value());
    }

    @Test void legacyApplicationNeverInventsInitialTerms() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000033").name("동네").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2);
        var recruitment=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var revision=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(recruitment).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
        var a=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(recruitment).applicant(applicant).confirmedRevision(revision).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        var reader=new MyApplicationService(mock(RecruitmentSafetyGate.class),access,applications,recruitments,revisions,members,participants);
        var view=(MyApplicationService.Detail)reader.detail(applicant.getId(),a.getId());
        assertFalse(view.initialTermsKnown());assertNull(view.initialTerms());assertEquals("한식",view.currentTerms().food());
    }

    @Test void listPaginatesAndOnlyShowsBlockReasonToInitiator() {
        var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
        var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
        var other=members.saveAndFlush(Member.builder().createdById("test").nickname("다른 사람").build());
        var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("1111000065").name("동네").build());
        var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2).withNano(0);
        var r=recruitments.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.Recruitment.builder().createdById("test").author(author).area(area).title("비공개 제목").participantCapacity(2).status(sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN).build());
        var v=revisions.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("비공개 음식").build());
        var first=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).initialRevision(v).confirmedRevision(v).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        first.recordUpdatedBy("test");first.endForBlock(author.getId(),start.minusDays(1),v);applications.flush();entityManager.clear();
        var r2=recruitments.findById(r.getId()).orElseThrow();var v2=revisions.findById(v.getId()).orElseThrow();var applicant2=members.findById(applicant.getId()).orElseThrow();
        var second=applications.saveAndFlush(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.builder().createdById("test").recruitment(r2).applicant(applicant2).initialRevision(v2).confirmedRevision(v2).status(sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING).build());
        second.recordUpdatedBy("test");second.endForBlock(applicant.getId(),start.minusDays(1),v2);applications.flush();entityManager.clear();
        var service=new MyApplicationService(mock(RecruitmentSafetyGate.class),access,applications,recruitments,revisions,members,participants);
        var page1=service.list(applicant.getId(),1,null);assertEquals(1,page1.items().size());assertNotNull(page1.nextCursor());
        var mine=(MyApplicationService.EndedByMeSummary)page1.items().getFirst();assertEquals("BLOCKED_BY_ME",mine.reason());
        var page2=service.list(applicant.getId(),1,page1.nextCursor());assertEquals(1,page2.items().size());assertNull(page2.nextCursor());
        assertInstanceOf(MyApplicationService.EndedSummary.class,page2.items().getFirst());
        assertTrue(service.list(other.getId(),10,null).items().isEmpty());
        assertEquals(400,assertThrows(sihyeong.johbab.common.exception.BizException.class,()->service.list(other.getId(),1,page1.nextCursor())).getErrorCode().getStatus().value());
    }
}
