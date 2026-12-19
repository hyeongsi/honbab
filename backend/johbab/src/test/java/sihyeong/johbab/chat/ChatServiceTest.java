package sihyeong.johbab.chat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.safety.*;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.chat.domain.entity.ChatMessage;
import sihyeong.johbab.chat.infrastructure.ChatMessageRepository;
import sihyeong.johbab.common.exception.BizException;
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:chat_api;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@Transactional
class ChatServiceTest {
 @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas; @Autowired RecruitmentRepository recruitments;
 @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants; @Autowired MemberRestrictionRepository restrictions;
 @Autowired MemberBlockRepository blocks; @Autowired ChatMessageRepository messages; @Autowired IdempotencyExecutor idempotency; @Autowired EntityManager em; @Autowired sihyeong.johbab.idempotency.IdempotencyRepository records;
 record F(Member author,Member user,Member other,Appointment appointment,AppointmentMember participant,LocalDateTime now) {}
 ChatService service(){return new ChatService(mock(RecruitmentSafetyGate.class),members,appointments,participants,restrictions,blocks,messages,idempotency,mock(org.springframework.context.ApplicationEventPublisher.class));}
 F fixture(int capacity){
   var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);var a=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
   var b=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());var c=members.saveAndFlush(Member.builder().createdById("test").nickname("외부인").build());
   var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("chat-"+a.getId()).name("동네").build());
   var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(a).area(area).title("모임").participantCapacity(capacity).status(Recruitment.Status.OPEN).build());
   var start=now.plusDays(1);var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(start).mealEnd(start.plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
   participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now.minusHours(2)).build());
   var pm=participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now.minusHours(1)).build());
   return new F(a,b,c,ap,pm,now);
 }
 void message(F f,String body,LocalDateTime created){
   var m=messages.saveAndFlush(ChatMessage.builder().createdById("test").appointment(f.appointment()).sender(f.author()).message(body).build());
   em.createNativeQuery("update TB_CHT_MESSAGE set CREATED_AT_DTM=:at where MESSAGE_ID=:id").setParameter("at",created).setParameter("id",m.getId()).executeUpdate();em.clear();
 }
 @Test void memberCanSendIdempotentlyAndOnlyMemberCanRead(){
   var f=fixture(3);var svc=service();var sent=svc.send(f.user().getId(),f.appointment().getId(),"same","안녕하세요");
   assertEquals(sent,svc.send(f.user().getId(),f.appointment().getId(),"same","안녕하세요"));
   assertEquals("IDEMPOTENCY_KEY_REUSED",assertThrows(BizException.class,()->svc.send(f.user().getId(),f.appointment().getId(),"same","다른 메시지")).getErrorCode().getCode());
   assertEquals(1,svc.list(f.user().getId(),f.appointment().getId(),null,30).items().size());
   assertEquals(404,assertThrows(BizException.class,()->svc.list(f.other().getId(),f.appointment().getId(),null,30)).getErrorCode().getStatus().value());
 }
 @Test void oneToOneBlockShowsOnlyMessagesBeforeBlockAndStopsBothSends(){
   var f=fixture(2);message(f,"이전",f.now().minusMinutes(10));var a=members.findById(f.author().getId()).orElseThrow();var b=members.findById(f.user().getId()).orElseThrow();
   blocks.saveAndFlush(new MemberBlock(a,b,true));message(f,"이후",f.now().plusMinutes(1));var svc=service();
   assertEquals(java.util.List.of("이전"),svc.list(b.getId(),f.appointment().getId(),null,30).items().stream().map(ChatService.Message::body).toList());
   assertThrows(BizException.class,()->svc.send(a.getId(),f.appointment().getId(),"block","메시지"));
   assertThrows(BizException.class,()->svc.send(b.getId(),f.appointment().getId(),"block","메시지"));
 }
 @Test void groupRestrictionCutoffPersistsAfterParticipationCancellation(){
   var f=fixture(3);message(f,"제한 이전",f.now().minusMinutes(10));message(f,"제한 이후",f.now().plusMinutes(1));
   var u=members.findById(f.user().getId()).orElseThrow();var restriction=restrictions.saveAndFlush(MemberRestriction.create(u,f.author().getId(),f.now(),7));var svc=service();
   assertEquals(java.util.List.of("제한 이전"),svc.list(u.getId(),f.appointment().getId(),null,30).items().stream().map(ChatService.Message::body).toList());
   assertThrows(BizException.class,()->svc.send(u.getId(),f.appointment().getId(),"restricted","메시지"));
   var pm=participants.findById(f.participant().getId()).orElseThrow();pm.recordUpdatedBy("test");pm.cancelParticipationForRestriction(f.now().plusMinutes(2),f.now());participants.flush();restriction.cancellationComplete();restrictions.flush();em.clear();
   assertEquals(java.util.List.of("제한 이전"),svc.list(u.getId(),f.appointment().getId(),null,30).items().stream().map(ChatService.Message::body).toList());
 }
 @Test void groupBlocksDoNotBlockMessagesAndAuthorRestrictionStopsSending(){
   var f=fixture(3);blocks.saveAndFlush(new MemberBlock(f.author(),f.user(),true));var svc=service();assertNotNull(svc.send(f.user().getId(),f.appointment().getId(),"group","안녕"));
   restrictions.saveAndFlush(MemberRestriction.create(f.author(),f.user().getId(),f.now(),7));
   assertThrows(BizException.class,()->svc.send(f.user().getId(),f.appointment().getId(),"restricted-author","안녕"));
 }
 @Test void syncRecoversInOrderWithoutDuplicatesAndEnforcesAccess(){
   var f=fixture(3);var svc=service();var first=svc.send(f.author().getId(),f.appointment().getId(),"sync-a","첫째");
   svc.send(f.author().getId(),f.appointment().getId(),"sync-b","둘째");svc.send(f.author().getId(),f.appointment().getId(),"sync-c","셋째");
   var one=svc.sync(f.user().getId(),f.appointment().getId(),Long.parseLong(first.messageId()),1);
   assertEquals(java.util.List.of("둘째"),one.items().stream().map(ChatService.Message::body).toList());assertTrue(one.hasMore());
   var two=svc.sync(f.user().getId(),f.appointment().getId(),Long.parseLong(one.lastMessageId()),1);
   assertEquals(java.util.List.of("셋째"),two.items().stream().map(ChatService.Message::body).toList());assertFalse(two.hasMore());
   var done=svc.sync(f.user().getId(),f.appointment().getId(),Long.parseLong(two.lastMessageId()),1);assertTrue(done.items().isEmpty());assertEquals(two.lastMessageId(),done.lastMessageId());
   assertThrows(BizException.class,()->svc.sync(f.other().getId(),f.appointment().getId(),0,30));
 }
 @Test void resultRequiresMatchingActorBodyAndReadableMessage(){
   var f=fixture(3);var svc=service();assertEquals("UNKNOWN",svc.result(f.user().getId(),f.appointment().getId(),"result-key","본문").status());
   var sent=svc.send(f.user().getId(),f.appointment().getId(),"result-key","본문");var result=svc.result(f.user().getId(),f.appointment().getId(),"result-key","본문");
   assertEquals("CONFIRMED",result.status());assertEquals(sent.messageId(),result.messageId());
   assertEquals("UNKNOWN",svc.result(f.author().getId(),f.appointment().getId(),"result-key","본문").status());
   assertEquals("IDEMPOTENCY_KEY_REUSED",assertThrows(BizException.class,()->svc.result(f.user().getId(),f.appointment().getId(),"result-key","다른 본문")).getErrorCode().getCode());
   assertEquals(404,assertThrows(BizException.class,()->svc.result(f.other().getId(),f.appointment().getId(),"result-key","본문")).getErrorCode().getStatus().value());
 }
 @Test void redactedResultCannotReplayAndLegacyTimestampIsNeverGuessed(){
   var f=fixture(3);var svc=service();svc.send(f.user().getId(),f.appointment().getId(),"redact-key","내용");records.flush();
   var record=records.findAll().stream().filter(r->r.getMemberId().equals(f.user().getId())).findFirst().orElseThrow();
   var disabled=new sihyeong.johbab.idempotency.IdempotencyRedactionService(records,members,false);
   assertThrows(IllegalStateException.class,()->disabled.redact(record.getId(),f.user().getId(),LocalDateTime.now(ZoneOffset.UTC)));
   var redactor=new sihyeong.johbab.idempotency.IdempotencyRedactionService(records,members,true);
   assertFalse(redactor.redact(record.getId(),f.author().getId(),LocalDateTime.now(ZoneOffset.UTC)));
   assertFalse(redactor.redact(record.getId(),f.user().getId(),LocalDateTime.now(ZoneOffset.UTC).minusDays(1)));
   assertTrue(redactor.redact(record.getId(),f.user().getId(),LocalDateTime.now(ZoneOffset.UTC)));
   assertEquals("UNKNOWN",svc.result(f.user().getId(),f.appointment().getId(),"redact-key","내용").status());
   assertEquals("IDEMPOTENCY_RESULT_REDACTED",assertThrows(BizException.class,()->svc.send(f.user().getId(),f.appointment().getId(),"redact-key","내용")).getErrorCode().getCode());
   assertEquals("IDEMPOTENCY_KEY_REUSED",assertThrows(BizException.class,()->svc.send(f.user().getId(),f.appointment().getId(),"redact-key","다른 내용")).getErrorCode().getCode());
   assertEquals(1,svc.list(f.user().getId(),f.appointment().getId(),null,30).items().size());
   svc.send(f.user().getId(),f.appointment().getId(),"legacy-key","이전");records.flush();
   var legacy=records.findAll().stream().filter(r->r.getMemberId().equals(f.user().getId()) && r.getResultValue()!=null).findFirst().orElseThrow();
   em.createNativeQuery("update TB_API_IDEMPOTENCY set created_at = null where id=:id").setParameter("id",legacy.getId()).executeUpdate();em.clear();
   assertFalse(redactor.redact(legacy.getId(),f.user().getId(),LocalDateTime.now(ZoneOffset.UTC)));
   assertEquals("CONFIRMED",svc.result(f.user().getId(),f.appointment().getId(),"legacy-key","이전").status());
 }
}
