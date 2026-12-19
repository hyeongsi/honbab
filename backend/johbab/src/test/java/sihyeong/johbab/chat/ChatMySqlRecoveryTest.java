package sihyeong.johbab.chat;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.DriverManager;
import java.time.*;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;

@EnabledIfEnvironmentVariable(named="HONBAB_RECOVERY_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=${HONBAB_RECOVERY_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC","spring.datasource.hikari.connection-timeout=5000"})
class ChatMySqlRecoveryTest {
 @org.springframework.test.context.bean.override.mockito.MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager; @Autowired JdbcTemplate jdbc; @Autowired ChatService chat;
 @Autowired sihyeong.johbab.idempotency.IdempotencyRepository records;
 @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas; @Autowired RecruitmentRepository recruitments;
 @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants;
 record F(long user,long appointment) {}
 F fixture(){return new TransactionTemplate(manager).execute(t->{
   var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
   var user=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());
   var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode(UUID.randomUUID().toString().replace("-", "")).name("동네").build());
   var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("식사").participantCapacity(3).status(Recruitment.Status.OPEN).build());
   var now=LocalDateTime.now(ZoneOffset.UTC);var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
   participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(author).joinedAt(now.minusMinutes(1)).build());
   participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(user).joinedAt(now.minusMinutes(1)).build());return new F(user.getId(),ap.getId());
 });}
 @Test void interruptedTransactionRollsBackAndCommittedResultSurvivesMysqlRestart() throws Exception {
   assertEquals("codex-honbab-idempotency-recovery-1219",System.getenv("HONBAB_RECOVERY_MYSQL_CONTAINER"),"test only owns its disposable container");
   var f=fixture();var tx=new TransactionTemplate(manager);String key="rollback-key",body="복구 테스트";
   assertThrows(Exception.class,()->tx.executeWithoutResult(status->{
     chat.send(f.user(),f.appointment(),key,body);
     long connection=jdbc.queryForObject("SELECT CONNECTION_ID()",Long.class);
     try(var killer=DriverManager.getConnection(System.getenv("HONBAB_RECOVERY_MYSQL_URL"),"root","");var statement=killer.createStatement()){statement.execute("KILL CONNECTION "+connection);}catch(Exception e){throw new IllegalStateException(e);}
   }));
   assertEquals("UNKNOWN",chat.result(f.user(),f.appointment(),key,body).status());
   var sent=chat.send(f.user(),f.appointment(),key,body);
   var restart=new ProcessBuilder("docker","restart","codex-honbab-idempotency-recovery-1219").redirectErrorStream(true).start();
   assertTrue(restart.waitFor(45,TimeUnit.SECONDS),"restart timeout");assertEquals(0,restart.exitValue(),new String(restart.getInputStream().readAllBytes()));
   boolean ready=false;for(int i=0;i<60;i++){try(var c=DriverManager.getConnection(System.getenv("HONBAB_RECOVERY_MYSQL_URL"),"root","")){ready=c.isValid(1);if(ready)break;}catch(Exception ignored){} Thread.sleep(1000);}assertTrue(ready,"MySQL did not return");
   var result=chat.result(f.user(),f.appointment(),key,body);assertEquals("CONFIRMED",result.status());assertEquals(sent.messageId(),result.messageId());
   assertEquals(sent,chat.send(f.user(),f.appointment(),key,body));
   assertEquals(1,chat.sync(f.user(),f.appointment(),0,30).items().size());
   var record=records.findAll().stream().filter(r->r.getMemberId().equals(f.user())).findFirst().orElseThrow();
   var redactor=new sihyeong.johbab.idempotency.IdempotencyRedactionService(records,members,true);
   var pool=java.util.concurrent.Executors.newFixedThreadPool(2);var locked=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
   try {
     var redaction=pool.submit(()->tx.execute(t->{boolean done=redactor.redact(record.getId(),f.user(),LocalDateTime.now(ZoneOffset.UTC));locked.countDown();try{if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("timeout");}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}return done;}));
     assertTrue(locked.await(10,TimeUnit.SECONDS));
     var replay=pool.submit(()->{try{chat.send(f.user(),f.appointment(),key,body);return "REPLAYED";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     Thread.sleep(200);assertFalse(replay.isDone());release.countDown();assertEquals(Boolean.TRUE,redaction.get(10,TimeUnit.SECONDS));assertEquals("IDEMPOTENCY_RESULT_REDACTED",replay.get(10,TimeUnit.SECONDS));
   } finally {release.countDown();pool.shutdownNow();}
   assertEquals("UNKNOWN",chat.result(f.user(),f.appointment(),key,body).status());
   assertEquals(1,chat.sync(f.user(),f.appointment(),0,30).items().size());
 }
}
