package sihyeong.johbab.recruitment;

import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.notification.*;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;

@SpringBootTest(properties={
 "spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=jdbc:h2:mem:change_terms;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.datasource.password=",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop",
 "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class ChangeTermsServiceTest {
 @MockitoBean RecruitmentSafetyGate gate;
 @Autowired ChangeTermsService service;
 @Autowired RecruitmentMemberRepository members;
 @Autowired RecruitmentAreaRepository areas;
 @Autowired RecruitmentRepository recruitments;
 @Autowired RevisionRepository revisions;
 @Autowired ChangeProposalRepository proposals;
 @Autowired ChangeResponseRepository responses;
 @Autowired AppointmentRepository appointments;
 @Autowired AppointmentMemberRepository participants;
 @Autowired UserNotificationService notifications;
 @Autowired sihyeong.johbab.safety.MemberRestrictionRepository restrictions;
 @Autowired org.springframework.transaction.PlatformTransactionManager manager;
 record Fixture(Member author,Member participant,Recruitment recruitment,RecruitmentRevision revision,Appointment appointment,AppointmentMember membership) {}
 Fixture fixture() {
  var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
  var participant=members.saveAndFlush(Member.builder().createdById("test").nickname("participant").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("change-"+author.getId()).name("area").build());
  var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(3).status(Recruitment.Status.OPEN).build());
  var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2);
  var revision=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("old").build());
  var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(start).mealEnd(start.plusHours(1)).food("old").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(author).joinedAt(start.minusDays(3)).build());
  var pm=participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(participant).joinedAt(start.minusDays(3)).build());
  return new Fixture(author,participant,r,revision,ap,pm);
 }
 @Test void consentAppliesConditionsAndRecordsNotifications() {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
  var proposal=service.propose(f.author().getId(),"propose",f.recruitment().getId(),f.revision().getId(),start,start.plusHours(1),"new",null);
  assertEquals("PENDING",proposal.state());assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
  var details=service.detail(f.participant().getId(),f.recruitment().getId(),Long.parseLong(proposal.changeId()));
  assertEquals("old",details.baseTerms().food());assertEquals("new",details.proposedTerms().food());
  var outsider=members.saveAndFlush(Member.builder().createdById("test").nickname("outsider").build());
  assertEquals(404,assertThrows(BizException.class,()->service.detail(outsider.getId(),f.recruitment().getId(),Long.parseLong(proposal.changeId()))).getErrorCode().getStatus().value());
  assertEquals("CHANGE_PROPOSED",notifications.list(f.participant().getId(),Long.MAX_VALUE,20).items().getFirst().kind());
  var result=service.respond(f.participant().getId(),"agree",f.recruitment().getId(),Long.parseLong(proposal.changeId()),"AGREE");
  assertEquals("APPLIED",result.state());assertEquals("new",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
  assertEquals(2,revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(f.recruitment().getId()).orElseThrow().getRevisionNo());
  assertTrue(notifications.list(f.author().getId(),Long.MAX_VALUE,20).items().stream().anyMatch(n->n.kind().equals("CHANGE_RESULT")));
  assertEquals(result,service.respond(f.participant().getId(),"agree",f.recruitment().getId(),Long.parseLong(proposal.changeId()),"AGREE"));
 }
 @Test void rejectionEndsParticipationAndDoesNotChangeTerms() {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
  var proposal=service.propose(f.author().getId(),"proposal",f.recruitment().getId(),f.revision().getId(),start,start.plusHours(1),"new",null);
  var result=service.respond(f.participant().getId(),"reject",f.recruitment().getId(),Long.parseLong(proposal.changeId()),"REJECT");
  assertEquals("ENDED",result.state());assertNotNull(participants.findById(f.membership().getId()).orElseThrow().getLeftAt());assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
  assertTrue(notifications.list(f.participant().getId(),Long.MAX_VALUE,20).items().stream().anyMatch(n->n.kind().equals("CHANGE_RESULT")));
 }
 @Test void dueResponseExpiresAndCancelsParticipant() {
  var f=fixture();var now=LocalDateTime.now(ZoneOffset.UTC);
  var proposal=proposals.saveAndFlush(ChangeProposal.builder().createdById("test").recruitment(f.recruitment()).baseRevision(f.revision()).mealStart(now.plusDays(3)).mealEnd(now.plusDays(3).plusHours(1)).food("new").responseDeadline(now.minusSeconds(1)).status(ChangeProposal.Status.PENDING).build());
  responses.saveAndFlush(ChangeResponse.builder().createdById("test").proposal(proposal).appointmentMember(f.membership()).status(ChangeResponse.Status.PENDING).build());
  service.processDue(proposal.getId());
  assertEquals(ChangeProposal.Status.ENDED,proposals.findById(proposal.getId()).orElseThrow().getStatus());assertNotNull(participants.findById(f.membership().getId()).orElseThrow().getLeftAt());assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
 }
 @Test void conflictPreservesOldTermsUntilRecheckAfterResolution() {
  var f=fixture();var proposed=OffsetDateTime.now(ZoneOffset.UTC).plusDays(4);
  var otherAuthor=members.saveAndFlush(Member.builder().createdById("test").nickname("other").build());
  var otherRecruitment=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(otherAuthor).area(f.recruitment().getArea()).title("other").participantCapacity(2).status(Recruitment.Status.OPEN).build());
  var overlap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(otherRecruitment).mealStart(proposed.toLocalDateTime()).mealEnd(proposed.plusHours(1).toLocalDateTime()).food("other").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(overlap).member(f.participant()).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusHours(1)).build());
  var p=service.propose(f.author().getId(),"proposal-conflict",f.recruitment().getId(),f.revision().getId(),proposed,proposed.plusHours(1),"new",null);
  var result=service.respond(f.participant().getId(),"agree-conflict",f.recruitment().getId(),Long.parseLong(p.changeId()),"AGREE");
  assertEquals("PENDING",result.state());assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
  new org.springframework.transaction.support.TransactionTemplate(manager).executeWithoutResult(t->{var ap=appointments.findById(overlap.getId()).orElseThrow();ap.recordUpdatedBy("test");ap.cancelForRestriction(LocalDateTime.now(ZoneOffset.UTC));});
  var resolved=service.recheck(f.author().getId(),"recheck",f.recruitment().getId(),Long.parseLong(p.changeId()));
  assertEquals("APPLIED",resolved.state());assertEquals("new",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
 }
 @Test void reminderIsStoredOnceForPendingParticipantsAndAuthor() {
  var f=fixture();var now=LocalDateTime.now(ZoneOffset.UTC);
  var proposal=proposals.saveAndFlush(ChangeProposal.builder().createdById("test").recruitment(f.recruitment()).baseRevision(f.revision()).mealStart(now.plusDays(3)).mealEnd(now.plusDays(3).plusHours(1)).food("new").responseDeadline(now.plusMinutes(5)).status(ChangeProposal.Status.PENDING).build());
  responses.saveAndFlush(ChangeResponse.builder().createdById("test").proposal(proposal).appointmentMember(f.membership()).status(ChangeResponse.Status.PENDING).build());
  service.processDue(proposal.getId());service.processDue(proposal.getId());
  assertEquals(1,notifications.list(f.author().getId(),Long.MAX_VALUE,20).items().stream().filter(x->x.kind().equals("CHANGE_REMINDER")).count());
  assertEquals(1,notifications.list(f.participant().getId(),Long.MAX_VALUE,20).items().stream().filter(x->x.kind().equals("CHANGE_REMINDER")).count());
 }
 @Test void deadlineCancelsUnansweredAndAppliesForRemainingAgreedMembers() {
  var f=fixture();var second=members.saveAndFlush(Member.builder().createdById("test").nickname("second").build());
  var secondParticipation=participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(f.appointment()).member(second).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1)).build());
  var now=LocalDateTime.now(ZoneOffset.UTC);
  var c=proposals.saveAndFlush(ChangeProposal.builder().createdById("test").recruitment(f.recruitment()).baseRevision(f.revision()).mealStart(now.plusDays(3)).mealEnd(now.plusDays(3).plusHours(1)).food("changed").responseDeadline(now.minusSeconds(1)).status(ChangeProposal.Status.PENDING).build());
  responses.saveAndFlush(ChangeResponse.builder().createdById("test").proposal(c).appointmentMember(f.membership()).status(ChangeResponse.Status.AGREED).processedAt(now.minusMinutes(1)).build());
  responses.saveAndFlush(ChangeResponse.builder().createdById("test").proposal(c).appointmentMember(secondParticipation).status(ChangeResponse.Status.PENDING).build());
  service.processDue(c.getId());
  assertEquals(ChangeProposal.Status.APPLIED,proposals.findById(c.getId()).orElseThrow().getStatus());
  assertNotNull(participants.findById(secondParticipation.getId()).orElseThrow().getLeftAt());
  assertNull(participants.findById(f.membership().getId()).orElseThrow().getLeftAt());
  assertEquals("changed",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
 }
 @Test void deadlineWithUnresolvedConflictEndsProposalWithoutChangingAppointment() {
  var f=fixture();var now=LocalDateTime.now(ZoneOffset.UTC);var start=now.plusDays(5);
  var otherAuthor=members.saveAndFlush(Member.builder().createdById("test").nickname("other").build());
  var otherRecruitment=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(otherAuthor).area(f.recruitment().getArea()).title("other").participantCapacity(2).status(Recruitment.Status.OPEN).build());
  var other=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(otherRecruitment).mealStart(start).mealEnd(start.plusHours(1)).food("other").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(other).member(f.participant()).joinedAt(now.minusHours(1)).build());
  var c=proposals.saveAndFlush(ChangeProposal.builder().createdById("test").recruitment(f.recruitment()).baseRevision(f.revision()).mealStart(start).mealEnd(start.plusHours(1)).food("changed").responseDeadline(now.minusSeconds(1)).status(ChangeProposal.Status.PENDING).build());
  responses.saveAndFlush(ChangeResponse.builder().createdById("test").proposal(c).appointmentMember(f.membership()).status(ChangeResponse.Status.AGREED).processedAt(now.minusMinutes(1)).build());
  service.processDue(c.getId());
  assertEquals(ChangeProposal.Status.ENDED,proposals.findById(c.getId()).orElseThrow().getStatus());
  assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
  assertNull(participants.findById(f.membership().getId()).orElseThrow().getLeftAt());
 }
 @Test void activeRestrictionPreventsChangeFinalization() {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
  var p=service.propose(f.author().getId(),"proposal-restrict",f.recruitment().getId(),f.revision().getId(),start,start.plusHours(1),"new",null);
  restrictions.saveAndFlush(new sihyeong.johbab.safety.MemberRestriction(f.author(),true));
  assertEquals(409,assertThrows(BizException.class,()->service.respond(f.participant().getId(),"agree-restrict",f.recruitment().getId(),Long.parseLong(p.changeId()),"AGREE")).getErrorCode().getStatus().value());
  assertEquals(ChangeProposal.Status.PENDING,proposals.findById(Long.parseLong(p.changeId())).orElseThrow().getStatus());
  assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
 }
 @Test void unexpectedNewParticipantPreventsFinalization() {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
  var p=service.propose(f.author().getId(),"proposal-membership",f.recruitment().getId(),f.revision().getId(),start,start.plusHours(1),"new",null);
  var newMember=members.saveAndFlush(Member.builder().createdById("test").nickname("new").build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(f.appointment()).member(newMember).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1)).build());
  assertEquals(409,assertThrows(BizException.class,()->service.respond(f.participant().getId(),"agree-membership",f.recruitment().getId(),Long.parseLong(p.changeId()),"AGREE")).getErrorCode().getStatus().value());
  assertEquals(ChangeProposal.Status.PENDING,proposals.findById(Long.parseLong(p.changeId())).orElseThrow().getStatus());
  assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
 }
 @Test void withdrawalKeepsOldTermsAndDoesNotRestoreRejectedParticipant() {
  var f=fixture();var second=members.saveAndFlush(Member.builder().createdById("test").nickname("second").build());
  var secondParticipation=participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(f.appointment()).member(second).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1)).build());
  var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3);
  var p=service.propose(f.author().getId(),"withdraw-propose",f.recruitment().getId(),f.revision().getId(),start,start.plusHours(1),"new",null);
  var denied=service.respond(f.participant().getId(),"withdraw-reject",f.recruitment().getId(),Long.parseLong(p.changeId()),"REJECT");
  assertEquals("PENDING",denied.state());
  var result=service.withdraw(f.author().getId(),"withdraw",f.recruitment().getId(),Long.parseLong(p.changeId()));
  assertEquals("WITHDRAWN",result.state());
  assertEquals(result,service.withdraw(f.author().getId(),"withdraw",f.recruitment().getId(),Long.parseLong(p.changeId())));
  assertNotNull(participants.findById(f.membership().getId()).orElseThrow().getLeftAt());
  assertNull(participants.findById(secondParticipation.getId()).orElseThrow().getLeftAt());
  assertEquals("old",appointments.findById(f.appointment().getId()).orElseThrow().getFood());
  assertTrue(notifications.list(second.getId(),Long.MAX_VALUE,20).items().stream().anyMatch(x->x.kind().equals("CHANGE_WITHDRAWN")));
 }
 @Test void earlierStartAndLateExceptionUseSpecifiedDeadline() {
  var now=LocalDateTime.of(2030,1,1,10,0);
  assertEquals(now.plusHours(1),ChangeDeadlinePolicy.deadline(now.plusHours(1),now.plusHours(2),now.plusHours(3),null,now));
  assertEquals(now.plusMinutes(20),ChangeDeadlinePolicy.deadline(now.minusHours(1),now.plusHours(2),now.plusHours(3),now.plusMinutes(20),now));
  assertThrows(BizException.class,()->ChangeDeadlinePolicy.deadline(now.minusHours(1),now.plusHours(2),now.plusHours(3),null,now));
 }
}
