package sihyeong.johbab.matching;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.appointment.domain.entity.Appointment;
import sihyeong.johbab.appointment.domain.entity.AppointmentMember;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.matching.application.OfferAcceptanceService;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.*;

@SpringBootTest(properties={
 "spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=jdbc:h2:mem:offer_accept;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa","spring.datasource.password=",
 "spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop",
 "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@Transactional
class OfferAcceptanceTest {
 @Autowired RecruitmentMemberRepository members;
 @Autowired RecruitmentAreaRepository areas;
 @Autowired MealOfferRepository offers;
 @Autowired AppointmentRepository appointments;
 @Autowired AppointmentMemberRepository participants;
 @Autowired RecruitmentAccessPolicy access;
 @Autowired MemberBlockRepository blocks;
 @Autowired IdempotencyExecutor idempotency;
 @Autowired RecruitmentMemberAreaRepository memberAreas;

 record Fixture(Member sender,Member recipient,Member outsider,MealOffer offer) {}
 Fixture fixture() {
  var sender=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());
  var recipient=members.saveAndFlush(Member.builder().createdById("test").nickname("recipient").build());
  var outsider=members.saveAndFlush(Member.builder().createdById("test").nickname("outsider").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-"+sender.getId()).name("area").build());
  var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2);
  var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(sender).recipient(recipient).area(area)
    .mealStart(start).mealEnd(start.plusHours(1)).food("food").meetingPlace("place").status(MealOffer.Status.PENDING).build());
  return new Fixture(sender,recipient,outsider,offer);
 }
 OfferAcceptanceService service(){return new OfferAcceptanceService(mock(RecruitmentSafetyGate.class),members,offers,appointments,participants,access,idempotency);}
 @Test void acceptanceCreatesSingleAppointmentAndIsIdempotent() {
  var f=fixture();var service=service();
  var first=service.accept(f.recipient().getId(),"key",f.offer().getId());
  var again=service.accept(f.recipient().getId(),"key",f.offer().getId());
  assertEquals(first,again);assertEquals("ACCEPTED",first.status());
  assertEquals(2,participants.memberIds(Long.parseLong(first.appointmentId())).size());
  assertEquals(MealOffer.Status.ACCEPTED,offers.findById(f.offer().getId()).orElseThrow().getStatus());
  assertEquals(f.offer().getId(),appointments.findById(Long.parseLong(first.appointmentId())).orElseThrow().getOffer().getId());
 }
 @Test void rejectsOtherUsersAndBlockedSender() {
  var f=fixture();var service=service();
  assertEquals(404,assertThrows(BizException.class,()->service.accept(f.outsider().getId(),"other",f.offer().getId())).getErrorCode().getStatus().value());
  blocks.saveAndFlush(new MemberBlock(f.sender(),f.recipient(),true));
  assertEquals(404,assertThrows(BizException.class,()->service.accept(f.recipient().getId(),"blocked",f.offer().getId())).getErrorCode().getStatus().value());
  assertEquals(MealOffer.Status.PENDING,f.offer().getStatus());
 }
 @Test void rejectsOverlappingAppointment() {
  var f=fixture();var other=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(f.sender()).recipient(f.outsider()).area(f.offer().getArea())
   .mealStart(f.offer().getMealStart()).mealEnd(f.offer().getMealEnd()).food("food").meetingPlace("place").status(MealOffer.Status.ACCEPTED).build());
  var appointment=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(other).mealStart(other.getMealStart()).mealEnd(other.getMealEnd()).food("food").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(appointment).member(f.sender()).joinedAt(LocalDateTime.now(ZoneOffset.UTC)).build());
  assertEquals(409,assertThrows(BizException.class,()->service().accept(f.recipient().getId(),"overlap",f.offer().getId())).getErrorCode().getStatus().value());
  assertEquals(MealOffer.Status.PENDING,f.offer().getStatus());
 }
 sihyeong.johbab.matching.application.OfferLifecycleService lifecycle(){
  return new sihyeong.johbab.matching.application.OfferLifecycleService(mock(RecruitmentSafetyGate.class),members,areas,offers,access,idempotency);
 }
 @Test void createRejectsDuplicateAndCancelIsIdempotent() {
  var sender=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());
  var recipient=members.saveAndFlush(Member.builder().createdById("test").nickname("recipient").discoveryEnabled(true).build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("lifecycle-"+sender.getId()).name("area").build());
  memberAreas.saveAndFlush(sihyeong.johbab.member.domain.entity.MemberArea.builder().createdById("test").member(sender).area(area).primaryArea(false).build());
  var time=java.time.OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
  var terms=new sihyeong.johbab.recruitment.api.RecruitmentController.MealTerms(time,time.plusHours(1),"food");
  var service=lifecycle();var result=service.create(sender.getId(),"create",recipient.getId(),area.getId(),terms,"place");
  assertEquals(result,service.create(sender.getId(),"create",recipient.getId(),area.getId(),terms,"place"));
  assertEquals(409,assertThrows(BizException.class,()->service.create(sender.getId(),"other",recipient.getId(),area.getId(),terms,"place")).getErrorCode().getStatus().value());
  assertEquals(404,assertThrows(BizException.class,()->service.cancel(recipient.getId(),"forbidden",Long.parseLong(result.offerId()))).getErrorCode().getStatus().value());
  var cancelled=service.cancel(sender.getId(),"cancel",Long.parseLong(result.offerId()));
  assertEquals("CANCELLED",cancelled.status());assertEquals(cancelled,service.cancel(sender.getId(),"cancel",Long.parseLong(result.offerId())));
 }
 @Test void onlyDueOffersExpire() {
  var f=fixture();var start=LocalDateTime.now(ZoneOffset.UTC).minusHours(2);
  var due=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(f.sender()).recipient(f.outsider()).area(f.offer().getArea())
    .mealStart(start).mealEnd(start.plusHours(1)).food("food").meetingPlace("place").status(MealOffer.Status.PENDING).build());
  assertTrue(lifecycle().expireOne(due.getId(),LocalDateTime.now(ZoneOffset.UTC)));
  assertFalse(lifecycle().expireOne(due.getId(),LocalDateTime.now(ZoneOffset.UTC)));
  assertFalse(lifecycle().expireOne(f.offer().getId(),LocalDateTime.now(ZoneOffset.UTC)));
  assertEquals(MealOffer.Status.EXPIRED,offers.findById(due.getId()).orElseThrow().getStatus());
 }
 @Test void onlyRecipientCanRejectAndRetryIsIdempotent() {
  var f=fixture();
  assertEquals(404,assertThrows(BizException.class,()->lifecycle().reject(f.sender().getId(),"not-recipient",f.offer().getId())).getErrorCode().getStatus().value());
  var rejected=lifecycle().reject(f.recipient().getId(),"reject",f.offer().getId());
  assertEquals("REJECTED",rejected.status());
  assertEquals(rejected,lifecycle().reject(f.recipient().getId(),"reject",f.offer().getId()));
 }
 @Test void rejectedDirectionWaitsButReverseCanCreate() {
  var a=members.saveAndFlush(Member.builder().createdById("test").nickname("a").discoveryEnabled(true).build());
  var b=members.saveAndFlush(Member.builder().createdById("test").nickname("b").discoveryEnabled(true).build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("cooldown-"+a.getId()).name("area").build());
  memberAreas.saveAndFlush(sihyeong.johbab.member.domain.entity.MemberArea.builder().createdById("test").member(a).area(area).primaryArea(false).build());
  memberAreas.saveAndFlush(sihyeong.johbab.member.domain.entity.MemberArea.builder().createdById("test").member(b).area(area).primaryArea(false).build());
  var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2);
  offers.saveAndFlush(MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("food").meetingPlace("place").status(MealOffer.Status.REJECTED).processedAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1)).build());
  var when=java.time.OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);
  var terms=new sihyeong.johbab.recruitment.api.RecruitmentController.MealTerms(when,when.plusHours(1),"food");
  assertEquals(409,assertThrows(BizException.class,()->lifecycle().create(a.getId(),"wait",b.getId(),area.getId(),terms,"place")).getErrorCode().getStatus().value());
  assertEquals("PENDING",lifecycle().create(b.getId(),"reverse",a.getId(),area.getId(),terms,"place").status());
 }
 @Test void expiredOfferCannotBeAccepted() {
  var f=fixture();var start=LocalDateTime.now(ZoneOffset.UTC).minusHours(2);
  var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(f.sender()).recipient(f.outsider()).area(f.offer().getArea())
    .mealStart(start).mealEnd(start.plusHours(1)).food("food").meetingPlace("place").status(MealOffer.Status.PENDING).build());
  assertTrue(lifecycle().expireOne(offer.getId(),LocalDateTime.now(ZoneOffset.UTC)));
  assertEquals(409,assertThrows(BizException.class,()->service().accept(f.outsider().getId(),"late",offer.getId())).getErrorCode().getStatus().value());
 }

 sihyeong.johbab.matching.application.OfferReadService reader(){
  return new sihyeong.johbab.matching.application.OfferReadService(mock(RecruitmentSafetyGate.class),members,offers,access);
 }
 @Test void offerReadIsParticipantOnlyAndKeepsPlaceOutOfLists() {
  var f=fixture();var service=reader();
  var sent=service.list(f.sender().getId(),"sent",20,null);
  assertEquals(1,sent.items().size());assertEquals("recipient",sent.items().getFirst().counterparty().nickname());
  assertEquals("place",service.detail(f.recipient().getId(),f.offer().getId()).meetingPlace());
  assertEquals(404,assertThrows(BizException.class,()->service.detail(f.outsider().getId(),f.offer().getId())).getErrorCode().getStatus().value());
 }
 @Test void blockEndedOffersDoNotRevealCounterpartyOrConditions() {
  var f=fixture();f.offer().recordUpdatedBy("member:"+f.sender().getId());f.offer().endForBlock(f.sender().getId(),LocalDateTime.now(ZoneOffset.UTC));offers.saveAndFlush(f.offer());
  var mine=reader().detail(f.sender().getId(),f.offer().getId());
  var other=reader().detail(f.recipient().getId(),f.offer().getId());
  assertEquals("ENDED_BLOCK_BY_SELF",mine.status());assertEquals("ENDED",other.status());
  assertNull(other.sender());assertNull(other.recipient());assertNull(other.mealTerms());assertNull(other.meetingPlace());assertNull(other.areaId());
  assertNull(reader().list(f.recipient().getId(),"received",20,null).items().getFirst().counterparty());
 }
 @Test void activeBlockedOfferIsHidden() {
  var f=fixture();blocks.saveAndFlush(new MemberBlock(f.sender(),f.recipient(),true));
  assertEquals(404,assertThrows(BizException.class,()->reader().detail(f.recipient().getId(),f.offer().getId())).getErrorCode().getStatus().value());
  var item=reader().list(f.recipient().getId(),"received",20,null).items().getFirst();
  assertEquals("UNAVAILABLE",item.status());assertNull(item.counterparty());assertNull(item.mealTerms());
 }
 @Test void offerCursorIsBoundToAccountAndDirection() {
  var f=fixture();var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
  offers.saveAndFlush(MealOffer.builder().createdById("test").sender(f.sender()).recipient(f.outsider()).area(f.offer().getArea()).mealStart(start).mealEnd(start.plusHours(1)).food("food").meetingPlace("place").status(MealOffer.Status.PENDING).build());
  var page=reader().list(f.sender().getId(),"sent",1,null);
  assertNotNull(page.nextCursor());assertEquals(1,reader().list(f.sender().getId(),"sent",1,page.nextCursor()).items().size());
  assertEquals(400,assertThrows(BizException.class,()->reader().list(f.recipient().getId(),"received",1,page.nextCursor())).getErrorCode().getStatus().value());
 }

 @Test void defaultSafetyGateBlocksAcceptance() {
  var service=new OfferAcceptanceService(new sihyeong.johbab.recruitment.application.UnavailableSafetyGate(),members,offers,appointments,participants,access,idempotency);
  assertEquals(503,assertThrows(BizException.class,()->service.accept(1,"key",1)).getErrorCode().getStatus().value());
 }
}
