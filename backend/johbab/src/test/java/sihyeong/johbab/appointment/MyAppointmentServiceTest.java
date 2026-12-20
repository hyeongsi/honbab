package sihyeong.johbab.appointment;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.appointment.application.MyAppointmentService;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.MemberBlock;
import sihyeong.johbab.safety.MemberBlockRepository;
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:appointment_listing;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class MyAppointmentServiceTest {
 @MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager; @Autowired jakarta.persistence.EntityManager em;
 @Autowired sihyeong.johbab.appointment.application.AppointmentConflictService conflicts; @Autowired MyAppointmentService service; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas;
 @Autowired RecruitmentRepository recruitments; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants; @Autowired MemberBlockRepository blocks; @Autowired sihyeong.johbab.matching.infrastructure.MealOfferRepository offers; @Autowired sihyeong.johbab.safety.MemberRestrictionRepository restrictions;
 record F(long author,long user,long stranger,long first,long second,long departed,long legacy) {}
 private F fixture(){
  var tx=new TransactionTemplate(manager);return tx.execute(t->{
   var a=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());var x=members.saveAndFlush(Member.builder().createdById("test").nickname("타인").build());
   var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("appointment-list-"+a.getId()).name("동네").build());var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);
   var r1=make(a,area,now,2);var r2=make(a,area,now.plusDays(1),3);var r3=make(a,area,now.plusDays(2),3);var r4=make(a,area,now.plusDays(3),3);
   add(r1,a,now);add(r1,b,now);add(r2,a,now);add(r2,b,now);add(r3,a,now);var left=add(r3,b,now);add(r4,a,now);var old=add(r4,b,now);
   left.recordUpdatedBy("test");left.cancelParticipationForRestriction(now.plusSeconds(2),now.plusSeconds(1));participants.flush();
   // Old rows lack the frozen end/food snapshot; the list must not expose future changes.
   em.createNativeQuery("update TB_APM_MEMBER set LEFT_AT_DTM=:time, RESTRICTION_READ_BEFORE_DTM=:time where APPOINTMENT_MEMBER_ID=:id").setParameter("time",now.plusSeconds(1)).setParameter("id",old.getId()).executeUpdate();
   em.createNativeQuery("update TB_APM_APPOINTMENT set FOOD_NM='변경된 음식' where APPOINTMENT_ID=:id").setParameter("id",r3.getId()).executeUpdate();
   return new F(a.getId(),b.getId(),x.getId(),r1.getId(),r2.getId(),r3.getId(),r4.getId());
  });
 }
 private Appointment make(Member author,Area area,LocalDateTime now,int capacity){var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("약속").participantCapacity(capacity).status(Recruitment.Status.OPEN).build());return appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(10)).mealEnd(now.plusDays(10).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());}
 private AppointmentMember add(Appointment a,Member m,LocalDateTime now){return participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(m).joinedAt(now.minusHours(1)).build());}
 @Test void actorIsolationPagingAndFrozenDepartureTerms(){
  var f=fixture();var first=service.list(f.user(),1,null);assertEquals(1,first.items().size());assertEquals(Long.toString(f.departed()),first.items().getFirst().appointmentId());
  assertEquals("CANCELLED",first.items().getFirst().status());assertEquals("한식",first.items().getFirst().mealTerms().food());assertNotNull(first.nextCursor());
  var second=service.list(f.user(),1,first.nextCursor());assertEquals(Long.toString(f.second()),second.items().getFirst().appointmentId());
  var third=service.list(f.user(),1,second.nextCursor());assertEquals(Long.toString(f.first()),third.items().getFirst().appointmentId());assertNull(third.nextCursor());
  assertTrue(service.list(f.stranger(),30,null).items().isEmpty());assertThrows(BizException.class,()->service.list(f.stranger(),1,first.nextCursor()));
  assertThrows(BizException.class,()->service.list(f.user(),2,first.nextCursor()));assertThrows(BizException.class,()->service.list(f.user(),0,null));
 }
 @Test void blockRulesMatchChatPolicyAndPrivacy(){
  var f=fixture();var tx=new TransactionTemplate(manager);tx.executeWithoutResult(t->{blocks.saveAndFlush(new MemberBlock(members.findById(f.author()).orElseThrow(),members.findById(f.user()).orElseThrow(),true));});
  var page=service.list(f.user(),30,null);var ids=page.items().stream().map(i->i.appointmentId()).toList();
  assertEquals(List.of(Long.toString(f.departed()),Long.toString(f.second()),Long.toString(f.first())),ids);
  assertTrue(page.items().stream().allMatch(i->i.sourceType().equals("RECRUITMENT")));
 }
 @Test void offerAppointmentAndPendingRestrictionExposeOnlyAllowedSummary(){
  var tx=new TransactionTemplate(manager);var ids=tx.execute(t->{
   var a=members.saveAndFlush(Member.builder().createdById("test").nickname("제안자").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("수신자").build());
   var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-list-"+a.getId()).name("동네").build());var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);var start=now.plusDays(1);
   var offer=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("국수").meetingPlace("비공개 장소").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.ACCEPTED).build());
   var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(offer).mealStart(start).mealEnd(start.plusHours(1)).food("국수").status(Appointment.Status.CONFIRMED).build());
   add(ap,a,now);add(ap,b,now);restrictions.saveAndFlush(sihyeong.johbab.safety.MemberRestriction.create(b,a.getId(),now,7));return new long[]{b.getId(),ap.getId()};
  });
  var page=service.list(ids[0],30,null);assertEquals(1,page.items().size());assertEquals(Long.toString(ids[1]),page.items().getFirst().appointmentId());assertEquals("OFFER",page.items().getFirst().sourceType());assertEquals("CONFIRMED",page.items().getFirst().status());assertEquals("국수",page.items().getFirst().mealTerms().food());
 }
 @Test void wholeCancellationIsVisibleOnlyWhenItsCutoffIsKnown(){
  var f=fixture();var tx=new TransactionTemplate(manager);
  tx.executeWithoutResult(t->{var a=appointments.findById(f.second()).orElseThrow();a.recordUpdatedBy("test");a.cancelForRestriction(LocalDateTime.now(ZoneOffset.UTC));appointments.flush();
   em.createNativeQuery("update TB_APM_APPOINTMENT set APPOINTMENT_STATUS_CD='CANCELLED', CANCELLED_AT_DTM=null where APPOINTMENT_ID=:id").setParameter("id",f.first()).executeUpdate();});
  var page=service.list(f.user(),30,null);var ids=page.items().stream().map(i->i.appointmentId()).toList();
  assertTrue(ids.contains(Long.toString(f.second())));assertFalse(ids.contains(Long.toString(f.first())));
  assertEquals("CANCELLED",page.items().stream().filter(i->i.appointmentId().equals(Long.toString(f.second()))).findFirst().orElseThrow().status());
 }

 @Test void conflictQueryIsPrivateAndUsesHalfOpenIntervals(){
  var f=fixture();var from=java.time.OffsetDateTime.now(ZoneOffset.UTC).plusDays(9);var to=from.plusDays(3);
  var page=conflicts.find(f.user(),from,to,null,1,null);
  assertEquals(1,page.items().size());assertNotNull(page.nextCursor());
  assertEquals(Long.toString(f.second()),page.items().getFirst().appointmentId());
  assertEquals(Long.toString(f.first()),conflicts.find(f.user(),from,to,null,1,page.nextCursor()).items().getFirst().appointmentId());
  assertTrue(conflicts.find(f.stranger(),from,to,null,30,null).items().isEmpty());
  assertThrows(BizException.class,()->conflicts.find(f.stranger(),from,to,null,1,page.nextCursor()));
  assertThrows(BizException.class,()->conflicts.find(f.user(),from,to.plusSeconds(1),null,1,page.nextCursor()));
  assertThrows(BizException.class,()->conflicts.find(f.user(),from,to,f.legacy(),30,null));
  assertThrows(BizException.class,()->conflicts.find(f.user(),to,from,null,30,null));
  var only=conflicts.find(f.user(),from,to,f.second(),30,null);assertEquals(1,only.items().size());
  var end=only.items().getFirst().endAt();assertTrue(conflicts.find(f.user(),end,end.plusMinutes(1),f.second(),30,null).items().isEmpty());
 }

}