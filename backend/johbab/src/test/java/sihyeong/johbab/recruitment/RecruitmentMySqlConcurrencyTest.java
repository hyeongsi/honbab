package sihyeong.johbab.recruitment;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@EnabledIfEnvironmentVariable(named="HONBAB_TEST_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=${HONBAB_TEST_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=",
 "spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=create-drop",
 "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class RecruitmentMySqlConcurrencyTest {
 @Autowired PlatformTransactionManager manager;
 @Autowired RecruitmentRepository recruitments;
 @Autowired RevisionRepository revisions;
 @Autowired ApplicationRepository applications;
 @Autowired ChangeProposalRepository changes;
 @Autowired RecruitmentMemberRepository members;
 @Autowired RecruitmentAreaRepository areas;
 @Autowired AppointmentRepository appointments;
 @Autowired AppointmentMemberRepository participants;
 @Autowired IdempotencyExecutor idempotency;
 @Autowired RecruitmentAccessPolicy access;
 @Autowired sihyeong.johbab.safety.MemberBlockRepository blocks;
 @Autowired sihyeong.johbab.matching.infrastructure.MealOfferRepository offers;
 record Fixture(long author,long recruitment,long first,long second) {}
 @Test void onlyOneLastSeatIsApprovedAcrossTransactions() throws Exception {
   var tx=new TransactionTemplate(manager); tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   Fixture f=tx.execute(status -> {
      var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
      var one=members.saveAndFlush(Member.builder().createdById("test").nickname("첫 신청자").build());
      var two=members.saveAndFlush(Member.builder().createdById("test").nickname("두번째 신청자").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-test").name("테스트 동네").build());
      var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(1);
      var rev=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
      var a=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(one).confirmedRevision(rev).status(RecruitmentApplication.Status.PENDING).build());
      var b=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(two).confirmedRevision(rev).status(RecruitmentApplication.Status.PENDING).build());
      return new Fixture(author.getId(),r.getId(),a.getId(),b.getId());
   });
   var service=new RecruitmentApprovalService(mock(RecruitmentSafetyGate.class),idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
      Callable<String> first=()-> { start.await(); try {tx.executeWithoutResult(t->service.approve(f.author(),"first-key",f.recruitment(),f.first()));return "OK";} catch(sihyeong.johbab.common.exception.BizException ex) {return ex.getErrorCode().getCode();} };
      Callable<String> second=()-> { start.await(); try {tx.executeWithoutResult(t->service.approve(f.author(),"second-key",f.recruitment(),f.second()));return "OK";} catch(sihyeong.johbab.common.exception.BizException ex) {return ex.getErrorCode().getCode();} };
      var a=pool.submit(first);var b=pool.submit(second);start.countDown();
      assertEquals(java.util.List.of("OK","STATE_CHANGED"),java.util.stream.Stream.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS)).sorted().toList());
      tx.executeWithoutResult(t->{
         var states=List.of(applications.findById(f.first()).orElseThrow().getStatus(),applications.findById(f.second()).orElseThrow().getStatus());
         assertEquals(1,states.stream().filter(x->x==RecruitmentApplication.Status.APPROVED).count());
         assertEquals(1,states.stream().filter(x->x==RecruitmentApplication.Status.FULL).count());
         assertEquals(2,participants.countActive(f.recruitment()));
      });
   } finally {pool.shutdownNow();}
 }

 record ConflictFixture(long author1,long author2,long recruitment1,long recruitment2,long application1,long application2,long applicant) {}
 @Test void simultaneousDifferentGroupsCannotConfirmOverlappingApplicant() throws Exception {
   var tx=new TransactionTemplate(manager); tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
      var author1=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자1").build());
      var author2=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자2").build());
      var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-conflict").name("동네").build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(2);
      var r1=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author1).area(area).title("첫 모집").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var r2=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author2).area(area).title("둘째 모집").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var v1=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r1).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
      var v2=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r2).revisionNo(1).mealStart(start.plusMinutes(30)).mealEnd(start.plusHours(2)).food("양식").build());
      var a1=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r1).applicant(applicant).confirmedRevision(v1).status(RecruitmentApplication.Status.PENDING).build());
      var a2=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r2).applicant(applicant).confirmedRevision(v2).status(RecruitmentApplication.Status.PENDING).build());
      return new ConflictFixture(author1.getId(),author2.getId(),r1.getId(),r2.getId(),a1.getId(),a2.getId(),applicant.getId());
   });
   var service=new RecruitmentApprovalService(mock(RecruitmentSafetyGate.class),idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
      Callable<String> first=()->{start.await();try {tx.executeWithoutResult(t->service.approve(f.author1(),"group-one",f.recruitment1(),f.application1()));return "OK";}catch(sihyeong.johbab.common.exception.BizException ex){return ex.getErrorCode().getCode();}};
      Callable<String> second=()->{start.await();try {tx.executeWithoutResult(t->service.approve(f.author2(),"group-two",f.recruitment2(),f.application2()));return "OK";}catch(sihyeong.johbab.common.exception.BizException ex){return ex.getErrorCode().getCode();}};
      var one=pool.submit(first);var two=pool.submit(second);start.countDown();
      assertEquals(java.util.List.of("OK","STATE_CHANGED"),java.util.stream.Stream.of(one.get(30,TimeUnit.SECONDS),two.get(30,TimeUnit.SECONDS)).sorted().toList());
      tx.executeWithoutResult(t->{
         var states=List.of(applications.findById(f.application1()).orElseThrow().getStatus(),applications.findById(f.application2()).orElseThrow().getStatus());
         assertEquals(1,states.stream().filter(x->x==RecruitmentApplication.Status.APPROVED).count());
         assertEquals(1,states.stream().filter(x->x==RecruitmentApplication.Status.PENDING).count());
      });
   } finally {pool.shutdownNow();}
 }

 @Test void simultaneousSameKeyReturnsOriginalApprovalOnce() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
      var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
      var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-idempotent").name("동네").build());
      var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
      var v=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
      var a=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(v).status(RecruitmentApplication.Status.PENDING).build());
      return new Fixture(author.getId(),r.getId(),a.getId(),a.getId());
   });
   var service=new RecruitmentApprovalService(mock(RecruitmentSafetyGate.class),idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
      Callable<RecruitmentApprovalService.Approval> call=()->{start.await();return tx.execute(t->service.approve(f.author(),"same-key",f.recruitment(),f.first()));};
      var one=pool.submit(call);var two=pool.submit(call);start.countDown();
      assertEquals(one.get(30,TimeUnit.SECONDS),two.get(30,TimeUnit.SECONDS));
      tx.executeWithoutResult(t->assertEquals(2,participants.countActive(f.recruitment())));
   } finally {pool.shutdownNow();}
 }

 @Test void blockRacingApprovalPreservesFirstCommittedOutcome() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
      var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
      var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-block-race").name("동네").build());
      var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
      var v=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
      var a=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(v).status(RecruitmentApplication.Status.PENDING).build());
      return new ConflictFixture(author.getId(),applicant.getId(),r.getId(),r.getId(),a.getId(),a.getId(),applicant.getId());
   });
   var gate=mock(RecruitmentSafetyGate.class);
   var approval=new RecruitmentApprovalService(gate,idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var block=new sihyeong.johbab.safety.MemberBlockService(gate,access,members,blocks,applications,revisions,participants,offers);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
      var approve=pool.submit((Callable<String>)()->{start.await();try {tx.executeWithoutResult(t->approval.approve(f.author1(),"block-race",f.recruitment1(),f.application1()));return "APPROVED";}catch(sihyeong.johbab.common.exception.BizException ex){return ex.getErrorCode().getCode();}});
      var blocked=pool.submit((Callable<Boolean>)()->{start.await();return tx.execute(t->block.block(f.applicant(),f.author1(),false)).active();});
      start.countDown();var outcome=approve.get(30,TimeUnit.SECONDS);assertTrue(blocked.get(30,TimeUnit.SECONDS));
      tx.executeWithoutResult(t->{
         assertTrue(access.isBlocked(f.author1(),f.applicant()));
         var state=applications.findById(f.application1()).orElseThrow().getStatus();
         if(outcome.equals("APPROVED")) {assertEquals(RecruitmentApplication.Status.APPROVED,state);assertEquals(2,participants.countActive(f.recruitment1()));}
         else {assertTrue(List.of("C004","STATE_CHANGED").contains(outcome));assertEquals(RecruitmentApplication.Status.ENDED_BLOCK,state);assertEquals(0,participants.countActive(f.recruitment1()));}
      });
   } finally {pool.shutdownNow();}
 }

 record RevisionFixture(long author,long applicant,long application,long initial,long current) {}
 @Test void mysqlReconfirmationPersistsInitialAndConfirmedRevisions() {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
      var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());
      var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("신청자").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-revision").name("동네").build());
      var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("점심").participantCapacity(3).status(Recruitment.Status.OPEN).build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
      var first=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("한식").build());
      var application=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).initialRevision(first).confirmedRevision(first).status(RecruitmentApplication.Status.PENDING).build());
      var second=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(2).mealStart(start.plusHours(1)).mealEnd(start.plusHours(2)).food("양식").build());
      return new RevisionFixture(author.getId(),applicant.getId(),application.getId(),first.getId(),second.getId());
   });
   var service=new MyApplicationService(mock(RecruitmentSafetyGate.class),access,applications,recruitments,revisions,members,participants);
   tx.executeWithoutResult(t->service.reconfirm(f.applicant(),f.application(),f.current()));
   tx.executeWithoutResult(t->{var a=applications.findById(f.application()).orElseThrow();assertEquals(f.initial(),a.getInitialRevision().getId());assertEquals(f.current(),a.getConfirmedRevision().getId());});
 }
}
