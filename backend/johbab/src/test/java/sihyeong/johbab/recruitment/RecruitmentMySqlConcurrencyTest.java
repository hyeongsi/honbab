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

 @Autowired RecruitmentMemberAreaRepository memberAreas;
 @org.junit.jupiter.api.RepeatedTest(10) void applicationRacingBlockNeverLeavesPendingApplication() throws Exception {
   var tx=new TransactionTemplate(manager); tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
      var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
      var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("applicant").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("race-" + java.util.UUID.randomUUID().toString().substring(0, 20)).name("area").build());
      memberAreas.saveAndFlush(sihyeong.johbab.member.domain.entity.MemberArea.builder().createdById("test").member(applicant).area(area).primaryArea(false).build());
      var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
      var rev=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("food").build());
      return new long[]{author.getId(),applicant.getId(),r.getId(),rev.getId()};
   });
   var gate=mock(RecruitmentSafetyGate.class);
   var writer=new RecruitmentService(gate,recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
   var blocker=new sihyeong.johbab.safety.MemberBlockService(gate,access,members,blocks,applications,revisions,participants,offers);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
     var apply=pool.submit((Callable<String>)()->{start.await();try {
       tx.executeWithoutResult(t->writer.apply(f[1],"apply-race",f[2],new sihyeong.johbab.recruitment.api.RecruitmentController.ApplyRequest(null,f[3])));
       return "OK";
     }catch(sihyeong.johbab.common.exception.BizException ex){return ex.getErrorCode().getCode();}});
     var block=pool.submit((Callable<Boolean>)()->{start.await();return tx.execute(t->blocker.block(f[0],f[1],false)).active();});
     start.countDown();var result=apply.get(30,TimeUnit.SECONDS);assertTrue(block.get(30,TimeUnit.SECONDS));
     assertTrue(List.of("OK","C004").contains(result),result);
     tx.executeWithoutResult(t->{
       assertTrue(access.isBlocked(f[0],f[1]));
       assertFalse(applications.existsByRecruitmentIdAndApplicantIdAndStatusIn(f[2],f[1],List.of(RecruitmentApplication.Status.PENDING)));
     });
   } finally {pool.shutdownNow();}
 }

 @Autowired sihyeong.johbab.safety.MemberRestrictionRepository restrictions;
 @Test void restrictionCommittedBeforeWaitingApplicationRejectsIt() throws Exception {
   var tx=new TransactionTemplate(manager); tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
      var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
      var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("applicant").build());
      var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("mysql-restriction-race").name("area").build());
      memberAreas.saveAndFlush(sihyeong.johbab.member.domain.entity.MemberArea.builder().createdById("test").member(applicant).area(area).primaryArea(false).build());
      var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(2).status(Recruitment.Status.OPEN).build());
      var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
      var rev=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("food").build());
      return new long[]{author.getId(),applicant.getId(),r.getId(),rev.getId()};
   });
   var gate=mock(RecruitmentSafetyGate.class);
   var writer=new RecruitmentService(gate,recruitments,revisions,applications,members,areas,memberAreas,idempotency,access);
   var restriction=new sihyeong.johbab.safety.MemberRestrictionService(gate,
      mock(sihyeong.johbab.safety.RestrictionOperatorAuthorization.class),members,restrictions,applications,revisions,offers,
      mock(org.springframework.context.ApplicationEventPublisher.class));
   var pool=Executors.newFixedThreadPool(2);var locked=new CountDownLatch(1);var release=new CountDownLatch(1);
   try {
     var restrict=pool.submit((Callable<Void>)()->{tx.executeWithoutResult(t->{
       restriction.issue(f[0],f[1],1); locked.countDown();
       try {if(!release.await(10,TimeUnit.SECONDS)) throw new IllegalStateException("timeout");}
       catch(InterruptedException ex){Thread.currentThread().interrupt();throw new IllegalStateException(ex);}
     });return null;});
     assertTrue(locked.await(10,TimeUnit.SECONDS));
     var apply=pool.submit((Callable<String>)()->{try {
       tx.executeWithoutResult(t->writer.apply(f[1],"restriction-race",f[2],new sihyeong.johbab.recruitment.api.RecruitmentController.ApplyRequest(null,f[3])));
       return "OK";
     }catch(sihyeong.johbab.common.exception.BizException ex){return ex.getErrorCode().getCode();}});
     release.countDown(); restrict.get(30,TimeUnit.SECONDS);
     assertEquals("C003",apply.get(30,TimeUnit.SECONDS));
     tx.executeWithoutResult(t->assertFalse(applications.existsByRecruitmentIdAndApplicantIdAndStatusIn(f[2],f[1],List.of(RecruitmentApplication.Status.PENDING))));
   } finally {release.countDown();pool.shutdownNow();}
 }

 record GroupFixture(long author,long existing,long applicant,long recruitment,long application) {}
 GroupFixture groupFixture(TransactionTemplate tx) {
   return tx.execute(status -> {
     var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
     var existing=members.saveAndFlush(Member.builder().createdById("test").nickname("existing").build());
     var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("applicant").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("group-"+java.util.UUID.randomUUID().toString().substring(0,20)).name("area").build());
     var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(4).status(Recruitment.Status.OPEN).build());
     var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(3);
     var rev=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("food").build());
     var a=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(rev).status(RecruitmentApplication.Status.PENDING).build());
     var ap=appointments.saveAndFlush(sihyeong.johbab.appointment.domain.entity.Appointment.builder().createdById("test").recruitment(r).mealStart(start).mealEnd(start.plusHours(1)).food("food").status(sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(sihyeong.johbab.appointment.domain.entity.AppointmentMember.builder().createdById("test").appointment(ap).member(author).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1)).build());
     participants.saveAndFlush(sihyeong.johbab.appointment.domain.entity.AppointmentMember.builder().createdById("test").appointment(ap).member(existing).joinedAt(LocalDateTime.now(ZoneOffset.UTC).minusDays(1)).build());
     return new GroupFixture(author.getId(),existing.getId(),applicant.getId(),r.getId(),a.getId());
   });
 }
 @Test void existingParticipantBlockCommittedBeforeGroupApprovalPreventsJoining() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=groupFixture(tx);var gate=mock(RecruitmentSafetyGate.class);
   var approval=new RecruitmentApprovalService(gate,idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var block=new sihyeong.johbab.safety.MemberBlockService(gate,access,members,blocks,applications,revisions,participants,offers);
   var pool=Executors.newFixedThreadPool(2);var changed=new CountDownLatch(1);var release=new CountDownLatch(1);
   try {
     var blocking=pool.submit((Callable<Void>)()->{tx.executeWithoutResult(t->{
       block.block(f.existing(),f.applicant(),false);changed.countDown();
       try {if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("timeout");}
       catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
     });return null;});
     assertTrue(changed.await(10,TimeUnit.SECONDS));
     var approving=pool.submit((Callable<String>)()->{try{tx.executeWithoutResult(t->approval.approve(f.author(),"group-block",f.recruitment(),f.application()));return "OK";}
       catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     release.countDown();blocking.get(30,TimeUnit.SECONDS);assertEquals("STATE_CHANGED",approving.get(30,TimeUnit.SECONDS));
     tx.executeWithoutResult(t->{assertEquals(2,participants.countActive(f.recruitment()));assertEquals(RecruitmentApplication.Status.PENDING,applications.findById(f.application()).orElseThrow().getStatus());});
   } finally {release.countDown();pool.shutdownNow();}
 }
 @Test void existingParticipantRestrictionCommittedBeforeGroupApprovalPreventsJoining() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=groupFixture(tx);var gate=mock(RecruitmentSafetyGate.class);
   var approval=new RecruitmentApprovalService(gate,idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var restriction=new sihyeong.johbab.safety.MemberRestrictionService(gate,mock(sihyeong.johbab.safety.RestrictionOperatorAuthorization.class),members,restrictions,applications,revisions,offers,mock(org.springframework.context.ApplicationEventPublisher.class));
   var pool=Executors.newFixedThreadPool(2);var changed=new CountDownLatch(1);var release=new CountDownLatch(1);
   try {
     var restricting=pool.submit((Callable<Void>)()->{tx.executeWithoutResult(t->{
       restriction.issue(f.author(),f.existing(),1);changed.countDown();
       try {if(!release.await(10,TimeUnit.SECONDS))throw new IllegalStateException("timeout");}
       catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException(e);}
     });return null;});
     assertTrue(changed.await(10,TimeUnit.SECONDS));
     var approving=pool.submit((Callable<String>)()->{try{tx.executeWithoutResult(t->approval.approve(f.author(),"group-restriction",f.recruitment(),f.application()));return "OK";}
       catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     release.countDown();restricting.get(30,TimeUnit.SECONDS);assertEquals("STATE_CHANGED",approving.get(30,TimeUnit.SECONDS));
     tx.executeWithoutResult(t->{assertEquals(2,participants.countActive(f.recruitment()));assertEquals(RecruitmentApplication.Status.PENDING,applications.findById(f.application()).orElseThrow().getStatus());});
   } finally {release.countDown();pool.shutdownNow();}
 }

 @Test void offerAcceptanceAndRecruitmentApprovalCannotCreateOverlappingAppointments() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(status -> {
     var author=members.saveAndFlush(Member.builder().createdById("test").nickname("author").build());
     var sender=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());
     var applicant=members.saveAndFlush(Member.builder().createdById("test").nickname("applicant").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-vs-recruit").name("area").build());
     var start=LocalDateTime.now(ZoneOffset.UTC).plusDays(4);
     var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("meal").participantCapacity(2).status(Recruitment.Status.OPEN).build());
     var rev=revisions.saveAndFlush(RecruitmentRevision.builder().createdById("test").recruitment(r).revisionNo(1).mealStart(start).mealEnd(start.plusHours(1)).food("food").build());
     var a=applications.saveAndFlush(RecruitmentApplication.builder().createdById("test").recruitment(r).applicant(applicant).confirmedRevision(rev).status(RecruitmentApplication.Status.PENDING).build());
     var offer=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(sender).recipient(applicant).area(area).mealStart(start.plusMinutes(20)).mealEnd(start.plusHours(2)).food("food").meetingPlace("place").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING).build());
     return new long[]{author.getId(),applicant.getId(),r.getId(),a.getId(),offer.getId()};
   });
   var gate=mock(RecruitmentSafetyGate.class);
   var approve=new RecruitmentApprovalService(gate,idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var accept=new sihyeong.johbab.matching.application.OfferAcceptanceService(gate,members,offers,appointments,participants,access,idempotency);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
     var a=pool.submit((Callable<String>)()->{start.await();try{tx.executeWithoutResult(t->approve.approve(f[0],"recruit-v-offer",f[2],f[3]));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     var b=pool.submit((Callable<String>)()->{start.await();try{tx.executeWithoutResult(t->accept.accept(f[1],"offer-v-recruit",f[4]));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     start.countDown();
     assertEquals(List.of("OK","STATE_CHANGED"),java.util.stream.Stream.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS)).sorted().toList());
   } finally {pool.shutdownNow();}
 }

 @Autowired sihyeong.johbab.safety.RestrictionCancellationProcessor restrictionProcessor;
 @Test void groupApprovalRacesRestrictionFollowupWithoutKeepingRestrictedParticipant() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=groupFixture(tx);var gate=mock(RecruitmentSafetyGate.class);
   var approval=new RecruitmentApprovalService(gate,idempotency,access,recruitments,applications,revisions,changes,appointments,participants,members);
   var restriction=new sihyeong.johbab.safety.MemberRestrictionService(gate,mock(sihyeong.johbab.safety.RestrictionOperatorAuthorization.class),members,restrictions,applications,revisions,offers,mock(org.springframework.context.ApplicationEventPublisher.class));
   long restrictionId=Long.parseLong(tx.execute(t->restriction.issue(f.author(),f.existing(),1)).restrictionId());
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
     var followup=pool.submit((Callable<Void>)()->{start.await();restrictionProcessor.process(restrictionId,LocalDateTime.now(ZoneOffset.UTC));return null;});
     var approving=pool.submit((Callable<String>)()->{start.await();try{tx.executeWithoutResult(t->approval.approve(f.author(),"recovery-race",f.recruitment(),f.application()));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     start.countDown();followup.get(30,TimeUnit.SECONDS);var outcome=approving.get(30,TimeUnit.SECONDS);
     assertTrue(List.of("OK","STATE_CHANGED").contains(outcome),outcome);
     tx.executeWithoutResult(t->{assertFalse(participants.isActive(f.recruitment(),f.existing()));
       if(outcome.equals("OK")) assertTrue(participants.isActive(f.recruitment(),f.applicant()));
       else assertEquals(RecruitmentApplication.Status.PENDING,applications.findById(f.application()).orElseThrow().getStatus());
     });
   } finally {pool.shutdownNow();}
 }

 @Test void offerAcceptanceAndCancellationCannotBothSucceed() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(t->{
     var sender=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());
     var recipient=members.saveAndFlush(Member.builder().createdById("test").nickname("recipient").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-cancel-race").name("area").build());
     var time=LocalDateTime.now(ZoneOffset.UTC).plusDays(1);
     var offer=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(sender).recipient(recipient).area(area).mealStart(time).mealEnd(time.plusHours(1)).food("food").meetingPlace("place").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING).build());
     return new long[]{sender.getId(),recipient.getId(),offer.getId()};
   });
   var gate=mock(RecruitmentSafetyGate.class);
   var accept=new sihyeong.johbab.matching.application.OfferAcceptanceService(gate,members,offers,appointments,participants,access,idempotency);
   var lifecycle=new sihyeong.johbab.matching.application.OfferLifecycleService(gate,members,areas,offers,access,idempotency);
   var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
   try {
     var a=pool.submit((Callable<String>)()->{start.await();try{tx.executeWithoutResult(t->accept.accept(f[1],"accept-race",f[2]));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     var b=pool.submit((Callable<String>)()->{start.await();try{tx.executeWithoutResult(t->lifecycle.cancel(f[0],"cancel-race",f[2]));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     start.countDown();assertEquals(List.of("OK","STATE_CHANGED"),java.util.stream.Stream.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS)).sorted().toList());
     tx.executeWithoutResult(t->{var offer=offers.findById(f[2]).orElseThrow();
       assertTrue(List.of(sihyeong.johbab.matching.domain.entity.MealOffer.Status.CANCELLED,sihyeong.johbab.matching.domain.entity.MealOffer.Status.ACCEPTED).contains(offer.getStatus()));
     });
   } finally {pool.shutdownNow();}
 }

 @Test void simultaneousOfferCreationAllowsOnlyOnePending() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(t->{
     var sender=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());
     var recipient=members.saveAndFlush(Member.builder().createdById("test").nickname("recipient").discoveryEnabled(true).build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-create-race").name("area").build());
     memberAreas.saveAndFlush(sihyeong.johbab.member.domain.entity.MemberArea.builder().createdById("test").member(sender).area(area).primaryArea(false).build());
     return new long[]{sender.getId(),recipient.getId(),area.getId()};
   });
   var gate=mock(RecruitmentSafetyGate.class);
   var service=new sihyeong.johbab.matching.application.OfferLifecycleService(gate,members,areas,offers,access,idempotency);
   var start=java.time.OffsetDateTime.now(ZoneOffset.UTC).plusDays(1);
   var terms=new sihyeong.johbab.recruitment.api.RecruitmentController.MealTerms(start,start.plusHours(1),"food");
   var pool=Executors.newFixedThreadPool(2);var latch=new CountDownLatch(1);
   try {
     Callable<String> a=()->{latch.await();try{tx.executeWithoutResult(t->service.create(f[0],"create-one",f[1],f[2],terms,"place"));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}};
     Callable<String> b=()->{latch.await();try{tx.executeWithoutResult(t->service.create(f[0],"create-two",f[1],f[2],terms,"place"));return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}};
     var first=pool.submit(a);var second=pool.submit(b);latch.countDown();
     assertEquals(List.of("OK","STATE_CHANGED"),java.util.stream.Stream.of(first.get(30,TimeUnit.SECONDS),second.get(30,TimeUnit.SECONDS)).sorted().toList());
   } finally {pool.shutdownNow();}
 }

 @Test void expirationWorkerRecoversFailedItemWithoutBlockingOthers() {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=tx.execute(t->{
     var a=members.saveAndFlush(Member.builder().createdById("test").nickname("a").build());
     var b=members.saveAndFlush(Member.builder().createdById("test").nickname("b").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("offer-expiration-worker").name("area").build());
     var time=LocalDateTime.now(ZoneOffset.UTC).minusHours(2);
     var first=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(time).mealEnd(time.plusHours(1)).food("food").meetingPlace("place").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING).build());
     var second=offers.saveAndFlush(sihyeong.johbab.matching.domain.entity.MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(time).mealEnd(time.plusHours(1)).food("food").meetingPlace("place").status(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING).build());
     return new long[]{first.getId(),second.getId()};
   });
   var real=new sihyeong.johbab.matching.application.OfferLifecycleService(mock(RecruitmentSafetyGate.class),members,areas,offers,access,idempotency);
   var service=mock(sihyeong.johbab.matching.application.OfferLifecycleService.class);
   org.mockito.Mockito.when(service.expireOne(org.mockito.ArgumentMatchers.eq(f[0]),org.mockito.ArgumentMatchers.any()))
     .thenThrow(new IllegalStateException("simulated")).thenAnswer(inv->tx.execute(t->real.expireOne(f[0],inv.getArgument(1))));
   org.mockito.Mockito.when(service.expireOne(org.mockito.ArgumentMatchers.eq(f[1]),org.mockito.ArgumentMatchers.any()))
     .thenAnswer(inv->tx.execute(t->real.expireOne(f[1],inv.getArgument(1))));
   var worker=new sihyeong.johbab.matching.application.OfferExpirationWorker(offers,service);
   worker.run();
   tx.executeWithoutResult(t->{assertEquals(sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING,offers.findById(f[0]).orElseThrow().getStatus());assertEquals(sihyeong.johbab.matching.domain.entity.MealOffer.Status.EXPIRED,offers.findById(f[1]).orElseThrow().getStatus());});
   worker.run();
   tx.executeWithoutResult(t->assertEquals(sihyeong.johbab.matching.domain.entity.MealOffer.Status.EXPIRED,offers.findById(f[0]).orElseThrow().getStatus()));
 }

 @org.springframework.test.context.bean.override.mockito.MockitoBean RecruitmentSafetyGate changeGate;
 @Autowired ChangeTermsService changeTerms;
 @Autowired sihyeong.johbab.notification.UserNotificationService inbox;
 @Test void simultaneousAgreeAndRejectOnlyOneResultCommits() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=groupFixture(tx);
   long revision=tx.execute(t->revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(f.recruitment()).orElseThrow().getId());
   var start=java.time.OffsetDateTime.now(ZoneOffset.UTC).plusDays(4);
   var proposal=changeTerms.propose(f.author(),"change-race",f.recruitment(),revision,start,start.plusHours(1),"new",null);
   long id=Long.parseLong(proposal.changeId());var pool=Executors.newFixedThreadPool(2);var latch=new CountDownLatch(1);
   try {
     Callable<String> agree=()->{latch.await();try{return changeTerms.respond(f.existing(),"race-agree",f.recruitment(),id,"AGREE").state();}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}};
     Callable<String> reject=()->{latch.await();try{return changeTerms.respond(f.existing(),"race-reject",f.recruitment(),id,"REJECT").state();}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}};
     var a=pool.submit(agree);var b=pool.submit(reject);latch.countDown();var outcomes=List.of(a.get(30,TimeUnit.SECONDS),b.get(30,TimeUnit.SECONDS));
     assertTrue(outcomes.contains("STATE_CHANGED"),outcomes.toString());
     assertTrue(outcomes.contains("APPLIED")||outcomes.contains("ENDED"),outcomes.toString());
     assertEquals(1,inbox.list(f.author(),Long.MAX_VALUE,20).items().stream().filter(x->x.kind().equals("CHANGE_RESULT")).count());
   } finally {pool.shutdownNow();}
 }

 @Autowired ChangeResponseRepository changeResponses;
 @Test void deadlineAndLateConsentNeverApplyExpiredProposal() throws Exception {
   var tx=new TransactionTemplate(manager);tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_READ_COMMITTED);
   var f=groupFixture(tx);
   long change=tx.execute(t->{
     var recruitment=recruitments.findById(f.recruitment()).orElseThrow();
     var base=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(f.recruitment()).orElseThrow();
     var member=participants.activeMembers(f.recruitment()).stream().filter(x->x.getMember().getId()==f.existing()).findFirst().orElseThrow();
     var now=LocalDateTime.now(ZoneOffset.UTC);
     var proposal=changes.saveAndFlush(ChangeProposal.builder().createdById("test").recruitment(recruitment).baseRevision(base).mealStart(now.plusDays(4)).mealEnd(now.plusDays(4).plusHours(1)).food("new").responseDeadline(now.minusSeconds(1)).status(ChangeProposal.Status.PENDING).build());
     changeResponses.saveAndFlush(ChangeResponse.builder().createdById("test").proposal(proposal).appointmentMember(member).status(ChangeResponse.Status.PENDING).build());
     return proposal.getId();
   });
   var pool=Executors.newFixedThreadPool(2);var latch=new CountDownLatch(1);
   try {
     var expired=pool.submit((Callable<Void>)()->{latch.await();changeTerms.processDue(change);return null;});
     var agree=pool.submit((Callable<String>)()->{latch.await();try{changeTerms.respond(f.existing(),"late-consent",f.recruitment(),change,"AGREE");return "OK";}catch(sihyeong.johbab.common.exception.BizException e){return e.getErrorCode().getCode();}});
     latch.countDown();expired.get(30,TimeUnit.SECONDS);assertEquals("STATE_CHANGED",agree.get(30,TimeUnit.SECONDS));
     tx.executeWithoutResult(t->{assertEquals(ChangeProposal.Status.ENDED,changes.findById(change).orElseThrow().getStatus());assertFalse(participants.isActive(f.recruitment(),f.existing()));});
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
