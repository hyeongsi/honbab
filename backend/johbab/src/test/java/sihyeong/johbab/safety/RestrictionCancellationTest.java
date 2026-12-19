package sihyeong.johbab.safety;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:restriction_effects;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class RestrictionCancellationTest {
    @Autowired PlatformTransactionManager manager;
    @Autowired RecruitmentMemberRepository members;
    @Autowired RecruitmentAreaRepository areas;
    @Autowired RecruitmentRepository recruitments;
    @Autowired RevisionRepository revisions;
    @Autowired AppointmentRepository appointments;
    @Autowired AppointmentMemberRepository participants;
    @Autowired MemberRestrictionRepository restrictions;
    @Autowired RestrictionCancellationProcessor processor;
    @Autowired RestrictionCancellationLedger ledger;
    @Autowired RestrictionRecoveryAlertRepository alerts;
    record Fixture(long restriction,long authored,long authoredAppointment,long group,long groupAppointment,long oneToOneAppointment,long member) {}
    @Test void authorAndParticipantCancellationAndRetryAreIdempotent() {
        var tx=new TransactionTemplate(manager);var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        Fixture f=tx.execute(t->{
            var restricted=members.saveAndFlush(Member.builder().createdById("test").nickname("대상").build());
            var other=members.saveAndFlush(Member.builder().createdById("test").nickname("다른 회원").build());
            var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("cancel-test").name("동네").build());
            var a=makeRecruitment(restricted,area,"작성자 모임",3,now.plusDays(1));
            var b=makeRecruitment(other,area,"그룹 모임",3,now.plusDays(2));
            var c=makeRecruitment(other,area,"일대일 모임",2,now.plusDays(3));
            var apA=makeAppointment(a,now.plusDays(1));var apB=makeAppointment(b,now.plusDays(2));var apC=makeAppointment(c,now.plusDays(3));
            addParticipant(apA,restricted,now);addParticipant(apA,other,now);
            addParticipant(apB,other,now);addParticipant(apB,restricted,now);
            addParticipant(apC,other,now);addParticipant(apC,restricted,now);
            var restriction=restrictions.saveAndFlush(MemberRestriction.create(restricted,other.getId(),now,7));
            return new Fixture(restriction.getId(),a.getId(),apA.getId(),b.getId(),apB.getId(),apC.getId(),restricted.getId());
        });
        processor.process(f.restriction(),now.plusSeconds(1));
        processor.process(f.restriction(),now.plusSeconds(2));
        tx.executeWithoutResult(t->{
            assertEquals(Recruitment.Status.CANCELLED,recruitments.findById(f.authored()).orElseThrow().getStatus());
            assertEquals(Appointment.Status.CANCELLED,appointments.findById(f.authoredAppointment()).orElseThrow().getStatus());
            assertEquals(Appointment.Status.CONFIRMED,appointments.findById(f.groupAppointment()).orElseThrow().getStatus());
            assertEquals(Recruitment.Status.OPEN,recruitments.findById(f.group()).orElseThrow().getStatus());
            assertFalse(participants.isActive(f.group(),f.member()));
            assertEquals(Appointment.Status.CANCELLED,appointments.findById(f.oneToOneAppointment()).orElseThrow().getStatus());
            var restriction=restrictions.findById(f.restriction()).orElseThrow();
            assertEquals(MemberRestriction.CancellationStatus.COMPLETE,restriction.getCancellationStatus());
            assertTrue(restriction.isEffectsPending());
        });
    }
    private Recruitment makeRecruitment(Member author,Area area,String title,int capacity,LocalDateTime start){
        var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title(title).participantCapacity(capacity).status(Recruitment.Status.OPEN).build());
        revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());return r;
    }
    private Appointment makeAppointment(Recruitment r,LocalDateTime start){return appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(start).mealEnd(start.plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());}
    private void addParticipant(Appointment a,Member m,LocalDateTime now){participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(m).joinedAt(now.minusMinutes(1)).build());}
    @Test void failureScheduleAndAppealStopDoNotRestoreCompletedEffects() {
        var member=mock(Member.class);var now=LocalDateTime.now();var r=MemberRestriction.create(member,1,now,7);
        r.cancellationFailed(now);assertEquals(now.plusMinutes(1),r.getCancellationNextAt());
        r.cancellationFailed(now.plusMinutes(1));assertEquals(now.plusMinutes(6),r.getCancellationNextAt());
        r.cancellationFailed(now.plusMinutes(6));assertEquals(now.plusMinutes(16),r.getCancellationNextAt());
        r.cancellationFailed(now.plusMinutes(16));assertEquals(MemberRestriction.CancellationStatus.REVIEW,r.getCancellationStatus());assertNull(r.getCancellationNextAt());
        var pending=MemberRestriction.create(member,1,now,7);pending.release(1,now.plusMinutes(1));
        assertEquals(MemberRestriction.CancellationStatus.APPEAL_REVIEW,pending.getCancellationStatus());
        var done=MemberRestriction.create(member,1,now,7);done.cancellationComplete();done.release(1,now.plusMinutes(1));
        assertEquals(MemberRestriction.CancellationStatus.COMPLETE,done.getCancellationStatus());
    }
    @Test void failureIsRecordedSeparately() {
        var processor=mock(RestrictionCancellationProcessor.class);var ledger=mock(RestrictionCancellationLedger.class);var now=LocalDateTime.now();
        doThrow(new IllegalStateException()).when(processor).process(1,now);
        new RestrictionCancellationCoordinator(processor,ledger).attempt(1,now);
        verify(ledger).recordFailure(1,now);
    }
    @Test void ledgerFailureDoesNotEscapeAfterCommittedRestriction() {
        var worker=mock(RestrictionCancellationProcessor.class); var ledger=mock(RestrictionCancellationLedger.class); var now=LocalDateTime.now();
        doThrow(new IllegalStateException()).when(worker).process(2,now);
        doThrow(new IllegalStateException()).when(ledger).recordFailure(2,now);
        assertDoesNotThrow(()->new RestrictionCancellationCoordinator(worker,ledger).attempt(2,now));
    }
    @Test void appealStopsReviewAndReviewCanBeRetried() {
        var member=mock(Member.class);var now=LocalDateTime.now();var r=MemberRestriction.create(member,1,now,7);
        r.cancellationNeedsReview();r.retryCancellation(now.plusMinutes(1));
        assertEquals(MemberRestriction.CancellationStatus.PENDING,r.getCancellationStatus());
        assertEquals(0,r.getCancellationFailures());
        r.cancellationNeedsReview();r.release(1,now.plusMinutes(2));
        assertEquals(MemberRestriction.CancellationStatus.APPEAL_REVIEW,r.getCancellationStatus());
        assertThrows(IllegalStateException.class,()->r.retryCancellation(now.plusMinutes(3)));
    }
    @Test void failureAndFinalFailureAreRecordedWithRestrictionState() {
        var tx=new TransactionTemplate(manager);var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        long id=tx.execute(t->{
            var member=members.saveAndFlush(Member.builder().createdById("test").nickname("알림 대상").build());
            return restrictions.saveAndFlush(MemberRestriction.create(member,member.getId(),now,7)).getId();
        });
        ledger.recordFailure(id,now);
        ledger.recordFailure(id,now); // 동일 시각의 중복 실패는 다음 재시도 횟수를 소모하지 않는다.
        ledger.recordFailure(id,now.plusMinutes(1));
        ledger.recordFailure(id,now.plusMinutes(6));
        ledger.recordFailure(id,now.plusMinutes(16));
        tx.executeWithoutResult(t->{
            assertEquals(MemberRestriction.CancellationStatus.REVIEW,restrictions.findById(id).orElseThrow().getCancellationStatus());
            var rows=alerts.findByRestrictionIdOrderByIdAsc(id);
            assertEquals(2,rows.size());
            assertEquals(RestrictionRecoveryAlert.Kind.INITIAL_FAILURE,rows.get(0).getKind());
            assertEquals(RestrictionRecoveryAlert.Kind.FINAL_FAILURE,rows.get(1).getKind());
            assertEquals(RestrictionRecoveryAlert.DeliveryStatus.WAITING_CONFIGURATION,rows.get(0).getDeliveryStatus());
        });
        ledger.recordFailure(id,now.plusHours(1));
        tx.executeWithoutResult(t->assertEquals(2,alerts.findByRestrictionIdOrderByIdAsc(id).size()));
    }
    @Test void overlappingRestrictionsPreserveEarliestGroupReadCutoff() {
        var tx=new TransactionTemplate(manager);var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);
        long[] ids=tx.execute(t->{
            var member=members.saveAndFlush(Member.builder().createdById("test").nickname("제한 참여자").build());
            var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
            var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("chat-overlap-cutoff").name("동네").build());
            var recruitment=makeRecruitment(author,area,"그룹",3,now.plusDays(1));var appointment=makeAppointment(recruitment,now.plusDays(1));
            addParticipant(appointment,author,now);addParticipant(appointment,member,now);
            restrictions.saveAndFlush(MemberRestriction.create(member,author.getId(),now,7));
            var later=restrictions.saveAndFlush(MemberRestriction.create(member,author.getId(),now.plusMinutes(1),7));
            return new long[]{later.getId(),appointment.getId(),member.getId()};
        });
        processor.process(ids[0],now.plusMinutes(2));
        tx.executeWithoutResult(t->{var row=participants.history(ids[1]).stream().filter(m->m.getMember().getId().equals(ids[2])).findFirst().orElseThrow();assertEquals(now,row.getRestrictionReadBefore());});
    }
}
