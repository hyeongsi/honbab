package sihyeong.johbab.appointment;

import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.appointment.application.OfferAppointmentChangeService;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.notification.UserNotificationService;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;

@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:offer_change;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class OfferAppointmentChangeServiceTest {
 @MockitoBean RecruitmentSafetyGate gate;
 @Autowired OfferAppointmentChangeService service; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas;
 @Autowired MealOfferRepository offers; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants;
 @Autowired OfferAppointmentChangeRepository changes; @Autowired UserNotificationService notifications; @Autowired PlatformTransactionManager manager;
 @Autowired sihyeong.johbab.safety.MemberBlockRepository blocks;
 @Autowired jakarta.persistence.EntityManager em;
 record Fixture(long a,long b,long appointment,LocalDateTime original) {}
 Fixture fixture(){return new TransactionTemplate(manager).execute(tx->{
  var a=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());
  var b=members.saveAndFlush(Member.builder().createdById("test").nickname("recipient").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-change-"+a.getId()).name("area").build());
  var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);var start=now.plusDays(2);
  var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("old").meetingPlace("test").status(MealOffer.Status.ACCEPTED).build());
  var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(offer).mealStart(start).mealEnd(start.plusHours(1)).food("old").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now).build());return new Fixture(a.getId(),b.getId(),ap.getId(),start);
 });}
 @Test void eitherMemberCanProposeAndOnlyOtherCanAgree(){
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  var p=service.propose(f.b,"one",f.appointment,start,start.plusHours(1),"new",null);
  assertEquals(p,service.propose(f.b,"one",f.appointment,start,start.plusHours(1),"new",null));
  assertThrows(BizException.class,()->service.respond(f.b,"self",f.appointment,Long.parseLong(p.changeId()),"AGREE"));
  assertTrue(service.detail(f.b,f.appointment,Long.parseLong(p.changeId())).proposer());
  assertEquals(Long.toString(f.appointment),service.detailForNotification(f.a,Long.parseLong(p.changeId())).appointmentId());
  var done=service.respond(f.a,"agree",f.appointment,Long.parseLong(p.changeId()),"AGREE");
  assertEquals("APPLIED",done.state());assertEquals(done,service.respond(f.a,"agree",f.appointment,Long.parseLong(p.changeId()),"AGREE"));
  assertEquals("new",appointments.findById(f.appointment).orElseThrow().getFood());
  assertTrue(notifications.list(f.b,Long.MAX_VALUE,20).items().stream().anyMatch(n->n.kind().equals("OFFER_CHANGE_RESULT")));
 }
 @Test void rejectionAndExpirationPreserveBothMembersAndOriginalTerms(){
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  var p=service.propose(f.a,"p",f.appointment,start,start.plusHours(1),"new",null);
  assertEquals("REJECTED",service.respond(f.b,"r",f.appointment,Long.parseLong(p.changeId()),"REJECT").state());
  var p2=service.propose(f.b,"p2",f.appointment,start,start.plusHours(1),"new",null);
  new TransactionTemplate(manager).executeWithoutResult(t->em.createNativeQuery("update TB_APM_OFFER_CHANGE set DEADLINE_DTM=:deadline where CHANGE_ID=:id").setParameter("deadline",LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1)).setParameter("id",Long.parseLong(p2.changeId())).executeUpdate());
  assertThrows(BizException.class,()->service.respond(f.a,"late",f.appointment,Long.parseLong(p2.changeId()),"AGREE"));
  service.expire(Long.parseLong(p2.changeId()));service.expire(Long.parseLong(p2.changeId()));
  assertEquals("EXPIRED",service.detail(f.a,f.appointment,Long.parseLong(p2.changeId())).state());
  assertEquals("old",appointments.findById(f.appointment).orElseThrow().getFood());
  assertTrue(participants.history(f.appointment).stream().allMatch(m->m.getLeftAt()==null));
 }
 @Test void outsiderAndChangedBaseAreRejected(){
  var f=fixture();var outsider=members.saveAndFlush(Member.builder().createdById("test").nickname("outsider").build());var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  var p=service.propose(f.a,"p",f.appointment,start,start.plusHours(1),"new",null);
  assertThrows(BizException.class,()->service.detail(outsider.getId(),f.appointment,Long.parseLong(p.changeId())));
  assertThrows(BizException.class,()->service.detailForNotification(outsider.getId(),Long.parseLong(p.changeId())));
  assertThrows(BizException.class,()->service.propose(f.b,"duplicate",f.appointment,start,start.plusHours(1),"other",null));
  new TransactionTemplate(manager).executeWithoutResult(t->{var a=appointments.findById(f.appointment).orElseThrow();a.recordUpdatedBy("test");a.updateTerms(f.original.plusHours(2),f.original.plusHours(3),"changed");});
  assertThrows(BizException.class,()->service.respond(f.b,"agree",f.appointment,Long.parseLong(p.changeId()),"AGREE"));
 }
 @Test void conflictingAppointmentPreventsApprovalUntilResolved(){
  var f=fixture();var other=fixture();var start=other.original.atOffset(ZoneOffset.UTC);
  new TransactionTemplate(manager).executeWithoutResult(t->{var a=appointments.findById(other.appointment).orElseThrow();var m=members.findById(f.a).orElseThrow();participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(m).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusHours(1)).build());});
  var p=service.propose(f.a,"conflict",f.appointment,start,start.plusHours(1),"new",null);
  assertThrows(BizException.class,()->service.respond(f.b,"agree",f.appointment,Long.parseLong(p.changeId()),"AGREE"));
  assertEquals("old",appointments.findById(f.appointment).orElseThrow().getFood());
  new TransactionTemplate(manager).executeWithoutResult(t->{var a=appointments.findById(other.appointment).orElseThrow();a.recordUpdatedBy("test");a.cancelForRestriction(LocalDateTime.now(ZoneOffset.UTC));});
  assertEquals("APPLIED",service.respond(f.b,"agree",f.appointment,Long.parseLong(p.changeId()),"AGREE").state());
 }
 @Test void simultaneousProposalsLeaveOnlyOnePending() throws Exception {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var ready=new java.util.concurrent.CountDownLatch(1);
  try {
   var a=pool.submit(()->{ready.await();try{service.propose(f.a,"a",f.appointment,start,start.plusHours(1),"a",null);return true;}catch(BizException e){return false;}});
   var b=pool.submit(()->{ready.await();try{service.propose(f.b,"b",f.appointment,start,start.plusHours(1),"b",null);return true;}catch(BizException e){return false;}});
   ready.countDown();assertNotEquals(a.get(15,java.util.concurrent.TimeUnit.SECONDS),b.get(15,java.util.concurrent.TimeUnit.SECONDS));
  } finally {pool.shutdownNow();}
 }
 @Test void blockBeforeResponsePreventsApplyingChange(){
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  var p=service.propose(f.a,"blocked",f.appointment,start,start.plusHours(1),"new",null);
  new TransactionTemplate(manager).executeWithoutResult(t->blocks.saveAndFlush(new sihyeong.johbab.safety.MemberBlock(members.findById(f.a).orElseThrow(),members.findById(f.b).orElseThrow(),true)));
  assertThrows(BizException.class,()->service.respond(f.b,"blocked-agree",f.appointment,Long.parseLong(p.changeId()),"AGREE"));
  assertEquals("old",appointments.findById(f.appointment).orElseThrow().getFood());
 }
 @Test void expiredProposalIsSettledOnNextProposalAndWithdrawalKeepsAppointment(){
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  var first=service.propose(f.a,"first",f.appointment,start,start.plusHours(1),"new",null);
  new TransactionTemplate(manager).executeWithoutResult(t->em.createNativeQuery("update TB_APM_OFFER_CHANGE set DEADLINE_DTM=:deadline where CHANGE_ID=:id").setParameter("deadline",LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1)).setParameter("id",Long.parseLong(first.changeId())).executeUpdate());
  var second=service.propose(f.b,"second",f.appointment,start,start.plusHours(1),"newer",null);
  assertEquals("EXPIRED",service.detail(f.a,f.appointment,Long.parseLong(first.changeId())).state());
  assertThrows(BizException.class,()->service.withdraw(f.a,"wrong",f.appointment,Long.parseLong(second.changeId())));
  assertEquals("WITHDRAWN",service.withdraw(f.b,"withdraw",f.appointment,Long.parseLong(second.changeId())).state());
  assertEquals("old",appointments.findById(f.appointment).orElseThrow().getFood());
 }
 @Test void resultLookupRequiresSameActorOperationAndPayload(){
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  assertEquals("UNKNOWN",service.proposalResult(f.a,"p",f.appointment,start,start.plusHours(1),"new",null).status());
  var p=service.propose(f.a,"p",f.appointment,start,start.plusHours(1),"new",null);
  var result=service.proposalResult(f.a,"p",f.appointment,start,start.plusHours(1),"new",null);
  assertEquals("CONFIRMED",result.status());assertEquals(p.changeId(),result.changeId());assertEquals("PENDING",result.state());
  assertThrows(BizException.class,()->service.proposalResult(f.a,"p",f.appointment,start,start.plusHours(1),"other",null));
  assertEquals("UNKNOWN",service.proposalResult(f.b,"p",f.appointment,start,start.plusHours(1),"new",null).status());
  long id=Long.parseLong(p.changeId());assertEquals("UNKNOWN",service.responseResult(f.b,"r",f.appointment,id,"AGREE").status());
  service.respond(f.b,"r",f.appointment,id,"AGREE");assertEquals("APPLIED",service.responseResult(f.b,"r",f.appointment,id,"AGREE").state());
  assertThrows(BizException.class,()->service.responseResult(f.a,"r",f.appointment,id,"AGREE"));
  new TransactionTemplate(manager).executeWithoutResult(t->em.createNativeQuery("update TB_API_IDEMPOTENCY set result_value=null where member_id=:actor and operation='PROPOSE_OFFER_APPOINTMENT_CHANGE'").setParameter("actor",f.a).executeUpdate());
  assertEquals("UNKNOWN",service.proposalResult(f.a,"p",f.appointment,start,start.plusHours(1),"new",null).status());
 }
 @Test void withdrawalResultIsVisibleOnlyToProposer(){
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);var p=service.propose(f.a,"p",f.appointment,start,start.plusHours(1),"new",null);long id=Long.parseLong(p.changeId());
  assertEquals("UNKNOWN",service.withdrawalResult(f.a,"w",f.appointment,id).status());service.withdraw(f.a,"w",f.appointment,id);
  assertEquals("WITHDRAWN",service.withdrawalResult(f.a,"w",f.appointment,id).state());assertThrows(BizException.class,()->service.withdrawalResult(f.b,"w",f.appointment,id));
 }
}
