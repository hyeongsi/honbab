package sihyeong.johbab.auditdelivery;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import sihyeong.johbab.idempotency.*;
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="HONBAB_DELIVERY_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=${HONBAB_DELIVERY_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=create-drop"})
class AuditDeliveryWorkerMySqlTest {
 @MockitoBean ImmutableAuditDestination destination; @MockitoBean IdempotencyAuditGuard guard;
 @MockitoSpyBean AuditDeliveryRepository events;@Autowired AuditDeliveryWorker worker;@Autowired AuditDeliveryTransactions tx;
 @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;@Autowired IdempotencyRedactionAuditRepository audits;@Autowired IdempotencyRedactionAuditWriter writer;
 @BeforeEach void clear(){events.deleteAll();audits.deleteAll();}
 AuditDeliveryEvent event(){return events.saveAndFlush(new AuditDeliveryEvent("AUTHENTICATION_FAILURE","v1|OTHER"));}
 @Test void unavailableDestinationNeverMarksDelivered() throws Exception {
  var e=event();when(destination.ready()).thenReturn(false);worker.runOnce();assertEquals(AuditDeliveryEvent.Status.PENDING,events.findById(e.getId()).orElseThrow().getStatus());verify(destination,never()).submit(any());
 }
 @Test void ambiguousSubmissionIsInspectedWithoutResending() throws Exception {
  var e=event();when(destination.ready()).thenReturn(true);doThrow(new IllegalStateException("connection lost")).when(destination).submit(any());
  worker.runOnce();assertEquals(AuditDeliveryEvent.Status.UNKNOWN,events.findById(e.getId()).orElseThrow().getStatus());
  when(destination.inspect(any())).thenReturn(new ImmutableAuditDestination.Inspection(ImmutableAuditDestination.Observation.VERIFIED,"fixture-version",java.time.Instant.now().plusSeconds(3600)));worker.runOnce();var verified=events.findById(e.getId()).orElseThrow();assertEquals(AuditDeliveryEvent.Status.VERIFIED,verified.getStatus());assertEquals("fixture-version",verified.getReceiptReference());assertNotNull(verified.getReceiptRetentionAt());verify(destination,times(1)).submit(any());
 }
 @Test void staleClaimIsReconciledAndLateAcknowledgmentIsIgnored() throws Exception {
  var e=event();var now=LocalDateTime.now(ZoneOffset.UTC);var claim=tx.claim(e.getId(),now.minusMinutes(6));assertNotNull(claim);when(destination.ready()).thenReturn(true);when(destination.inspect(any())).thenReturn(ImmutableAuditDestination.Inspection.unknown());
  worker.runOnce();assertEquals(AuditDeliveryEvent.Status.UNKNOWN,events.findById(e.getId()).orElseThrow().getStatus());tx.verifiedClaim(e.getId(),claim.token(),now,"fixture-version",now.plusHours(1));assertEquals(AuditDeliveryEvent.Status.UNKNOWN,events.findById(e.getId()).orElseThrow().getStatus());verify(destination,never()).submit(any());
 }
 @Test void knownNotSubmittedIsRetriedLater() throws Exception {
  var e=event();when(destination.ready()).thenReturn(true);doThrow(new ImmutableAuditDestination.NotSubmitted()).when(destination).submit(any());worker.runOnce();worker.runOnce();assertEquals(AuditDeliveryEvent.Status.PENDING,events.findById(e.getId()).orElseThrow().getStatus());verify(destination,times(1)).submit(any());
 }
 @Test void inspectFailureAfterSubmitNeverTurnsIntoFreshRetry() throws Exception {
  var e=event();when(destination.ready()).thenReturn(true);when(destination.inspect(any())).thenThrow(new ImmutableAuditDestination.NotSubmitted());worker.runOnce();assertEquals(AuditDeliveryEvent.Status.UNKNOWN,events.findById(e.getId()).orElseThrow().getStatus());verify(destination,times(1)).submit(any());
 }
 @Test void auditAndOutboxAreAtomic(){
  String run=UUID.randomUUID().toString();writer.record(run,7,"STARTED",null,LocalDateTime.now(ZoneOffset.UTC),null);assertEquals(1,audits.count());assertEquals(1,events.count());
  doThrow(new IllegalStateException("outbox unavailable")).when(events).saveAndFlush(any());try{assertThrows(IllegalStateException.class,()->writer.record(UUID.randomUUID().toString(),7,"STARTED",null,LocalDateTime.now(ZoneOffset.UTC),null));assertEquals(1,audits.count());assertEquals(1,events.count());}finally{reset(events);}
 }
 @Test void existingAuditIsBackfilledOnlyOnce(){
  audits.saveAndFlush(new IdempotencyRedactionAudit(UUID.randomUUID().toString(),7,"STARTED",null,LocalDateTime.now(ZoneOffset.UTC),null));when(destination.ready()).thenReturn(false);
  worker.runOnce();worker.runOnce();assertEquals(1,events.count());assertEquals("IDEMPOTENCY_AUDIT",events.findAll().getFirst().getCategory());
 }
 @Test void concurrentWorkersClaimOnlyOnce() throws Exception {
  var e=event();when(destination.ready()).thenReturn(true);var began=new java.util.concurrent.CountDownLatch(1);var release=new java.util.concurrent.CountDownLatch(1);
  doAnswer(inv->{began.countDown();if(!release.await(5,java.util.concurrent.TimeUnit.SECONDS))throw new IllegalStateException("timeout");return null;}).when(destination).submit(any());
  when(destination.inspect(any())).thenReturn(new ImmutableAuditDestination.Inspection(ImmutableAuditDestination.Observation.VERIFIED,"fixture-version",java.time.Instant.now().plusSeconds(3600)));var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
  try{var first=pool.submit(()->worker.runOnce());assertTrue(began.await(5,java.util.concurrent.TimeUnit.SECONDS));var second=pool.submit(()->worker.runOnce());second.get(5,java.util.concurrent.TimeUnit.SECONDS);release.countDown();first.get(5,java.util.concurrent.TimeUnit.SECONDS);verify(destination,times(1)).submit(any());assertEquals(AuditDeliveryEvent.Status.VERIFIED,events.findById(e.getId()).orElseThrow().getStatus());}finally{release.countDown();pool.shutdownNow();}
 }
 @Test void missingReceiptNeverMarksVerified() throws Exception {
  var e=event();when(destination.ready()).thenReturn(true);when(destination.inspect(any())).thenReturn(new ImmutableAuditDestination.Inspection(ImmutableAuditDestination.Observation.VERIFIED,null,null));
  worker.runOnce();assertEquals(AuditDeliveryEvent.Status.UNKNOWN,events.findById(e.getId()).orElseThrow().getStatus());
 }
 @Test void oldVerifiedWithoutReceiptRemainsVisibleForReview(){
  var e=event();jdbc.update("update TB_SEC_AUDIT_DELIVERY set status='VERIFIED',verified_at=? where id=?",LocalDateTime.now(ZoneOffset.UTC),e.getId());
  assertEquals(1,events.countByStatus(AuditDeliveryEvent.Status.VERIFIED));assertEquals(1,events.missingReceipt(AuditDeliveryEvent.Status.VERIFIED));
 }
}
