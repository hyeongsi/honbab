package sihyeong.johbab.chat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.safety.*;
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.chat.infrastructure.ChatMessageRepository;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.common.exception.BizException;
@EnabledIfEnvironmentVariable(named="HONBAB_TEST_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=${HONBAB_TEST_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class ChatMySqlConcurrencyTest {
 @org.springframework.test.context.bean.override.mockito.MockitoBean RecruitmentSafetyGate testGate;
 @Autowired sihyeong.johbab.appointment.application.MyAppointmentService appointmentList;
 @Autowired PlatformTransactionManager manager; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas;
 @Autowired RecruitmentRepository recruitments; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants;
 @Autowired MemberRestrictionRepository restrictions; @Autowired MemberBlockRepository blocks; @Autowired ChatMessageRepository messages;
 @Autowired IdempotencyExecutor idempotency; @Autowired RecruitmentAccessPolicy access; @Autowired ApplicationRepository applications;
 @Autowired RevisionRepository revisions; @Autowired MealOfferRepository offers;
 record F(long author,long user,long appointment) {}
 @Test void simultaneousBlockAndSendAreSerialized() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(t->{
     var a=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-chat-race").name("동네").build());
     var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(a).area(area).title("모임").participantCapacity(2).status(Recruitment.Status.OPEN).build());
     var now=LocalDateTime.now(ZoneOffset.UTC);var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now.minusMinutes(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now.minusMinutes(1)).build());
     return new F(a.getId(),b.getId(),ap.getId());
   });
   var gate=mock(RecruitmentSafetyGate.class);var chat=new ChatService(gate,members,appointments,participants,restrictions,blocks,messages,idempotency,mock(org.springframework.context.ApplicationEventPublisher.class));
   var blocking=new MemberBlockService(gate,access,members,blocks,applications,revisions,participants,offers);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
     var sent=pool.submit(()->{start.await();try{return tx.execute(t->chat.send(f.user(),f.appointment(),"race-key","경합 메시지").messageId());}catch(BizException e){return "DENIED";}});
     var blocked=pool.submit(()->{start.await();tx.executeWithoutResult(t->blocking.block(f.author(),f.user(),false));return true;});start.countDown();
     var result=sent.get(30,TimeUnit.SECONDS);assertTrue(blocked.get(30,TimeUnit.SECONDS));
     tx.executeWithoutResult(t->{
       assertTrue(blocks.existsEitherDirection(f.author(),f.user()));
       var rows=chat.list(f.user(),f.appointment(),null,30).items();
       if(result.equals("DENIED")) assertTrue(rows.isEmpty());else {assertEquals(1,rows.size());assertEquals(result,rows.getFirst().messageId());}
       assertThrows(BizException.class,()->chat.send(f.user(),f.appointment(),"after","차단 이후"));
     });
   } finally {pool.shutdownNow();}
 }
 @Test void simultaneousRestrictionAndSendAreSerialized() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(t->{
     var a=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-chat-restriction").name("동네").build());
     var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(a).area(area).title("모임").participantCapacity(2).status(Recruitment.Status.OPEN).build());
     var now=LocalDateTime.now(ZoneOffset.UTC);var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now.minusMinutes(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now.minusMinutes(1)).build());
     return new F(a.getId(),b.getId(),ap.getId());
   });
   var gate=mock(RecruitmentSafetyGate.class);var chat=new ChatService(gate,members,appointments,participants,restrictions,blocks,messages,idempotency,mock(org.springframework.context.ApplicationEventPublisher.class));
   var restrict=new MemberRestrictionService(gate,mock(RestrictionOperatorAuthorization.class),members,restrictions,applications,revisions,offers,mock(org.springframework.context.ApplicationEventPublisher.class));
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
     var sent=pool.submit(()->{start.await();try{return tx.execute(t->chat.send(f.user(),f.appointment(),"restrict-race","메시지").messageId());}catch(BizException e){return "DENIED";}});
     var restricted=pool.submit(()->{start.await();tx.executeWithoutResult(t->restrict.issue(f.author(),f.user(),7));return true;});start.countDown();
     var result=sent.get(30,TimeUnit.SECONDS);assertTrue(restricted.get(30,TimeUnit.SECONDS));
     tx.executeWithoutResult(t->{
       assertTrue(access.isRestricted(f.user()));var rows=chat.list(f.user(),f.appointment(),null,30).items();
       if(result.equals("DENIED")) assertTrue(rows.isEmpty()); else {assertEquals(1,rows.size());assertEquals(result,rows.getFirst().messageId());}
       assertThrows(BizException.class,()->chat.send(f.user(),f.appointment(),"restricted-after","제한 이후"));
       assertThrows(BizException.class,()->chat.send(f.author(),f.appointment(),"author-after","상대 제한 이후"));
     });
   } finally {pool.shutdownNow();}
 }
 @Test void myAppointmentListUsesRealMysqlAndDoesNotLeakOtherUsers(){
   var tx=new TransactionTemplate(manager);var f=tx.execute(t->{
     var a=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());var x=members.saveAndFlush(Member.builder().createdById("test").nickname("외부인").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-appointment-list").name("동네").build());var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(a).area(area).title("약속").participantCapacity(3).status(Recruitment.Status.OPEN).build());
     var now=LocalDateTime.now(ZoneOffset.UTC);var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now.minusMinutes(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now.minusMinutes(1)).build());return new long[]{b.getId(),x.getId(),ap.getId()};
   });
   var page=appointmentList.list(f[0],30,null);assertEquals(1,page.items().size());assertEquals(Long.toString(f[2]),page.items().getFirst().appointmentId());assertTrue(appointmentList.list(f[1],30,null).items().isEmpty());
 }
}
