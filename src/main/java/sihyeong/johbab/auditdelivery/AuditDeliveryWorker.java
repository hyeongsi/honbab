package sihyeong.johbab.auditdelivery;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
@Service
public class AuditDeliveryWorker {
 private static final Logger log=LoggerFactory.getLogger(AuditDeliveryWorker.class);
 private final AuditDeliveryRepository events;private final AuditDeliveryTransactions tx;private final ImmutableAuditDestination destination;private final AuditDeliveryBackfill backfill;private final sihyeong.johbab.idempotency.IdempotencyAuditGuard guard;
 public AuditDeliveryWorker(AuditDeliveryRepository events,AuditDeliveryTransactions tx,ImmutableAuditDestination destination,AuditDeliveryBackfill backfill,sihyeong.johbab.idempotency.IdempotencyAuditGuard guard){this.events=events;this.tx=tx;this.destination=destination;this.backfill=backfill;this.guard=guard;}
 public void runOnce(){
  guard.requireAppendOnly();
  var now=LocalDateTime.now(ZoneOffset.UTC);var page=PageRequest.of(0,50);
  for(long id:backfill.candidates())try{backfill.enqueue(id);}catch(org.springframework.dao.DataIntegrityViolationException collision){log.warn("event=SECURITY_AUDIT_BACKFILL_RETRY");}
  for(long id:events.stale(AuditDeliveryEvent.Status.CLAIMED,now.minusMinutes(5),page))tx.stale(id,now.minusMinutes(5),now);
  try{if(!destination.ready()){log.error("event=SECURITY_AUDIT_DESTINATION_UNAVAILABLE");return;}}catch(RuntimeException e){log.error("event=SECURITY_AUDIT_DESTINATION_UNAVAILABLE");return;}
  for(long id:events.due(AuditDeliveryEvent.Status.UNKNOWN,now,page))inspectUnknown(id,now);
  for(long id:events.due(AuditDeliveryEvent.Status.PENDING,now,page))submit(id,now);
 }
 private void submit(long id,LocalDateTime now){
  var claim=tx.claim(id,now);if(claim==null)return;
  try{destination.submit(claim.event());}
  catch(ImmutableAuditDestination.NotSubmitted e){tx.notSubmitted(id,claim.token(),now.plusMinutes(1));log.error("event=SECURITY_AUDIT_DELIVERY_RETRY");return;}
  catch(Exception e){tx.uncertain(id,claim.token(),now);log.error("event=SECURITY_AUDIT_DELIVERY_UNCONFIRMED");return;}
  try{
   var proof=destination.inspect(claim.event());var checked=LocalDateTime.now(ZoneOffset.UTC);
   if(valid(proof,checked)){tx.verifiedClaim(id,claim.token(),checked,proof.reference(),LocalDateTime.ofInstant(proof.retainUntil(),ZoneOffset.UTC));return;}
  }catch(Exception ignored){}
  tx.uncertain(id,claim.token(),now);log.error("event=SECURITY_AUDIT_DELIVERY_UNCONFIRMED");
 }
 private boolean valid(ImmutableAuditDestination.Inspection proof,LocalDateTime now){return proof!=null && proof.observation()==ImmutableAuditDestination.Observation.VERIFIED && proof.reference()!=null && !proof.reference().isBlank() && proof.reference().length()<=2048 && proof.retainUntil()!=null && proof.retainUntil().isAfter(now.toInstant(ZoneOffset.UTC));}
 private void inspectUnknown(long id,LocalDateTime now){
  var event=tx.unknown(id);if(event==null)return;
  try{var proof=destination.inspect(event);var checked=LocalDateTime.now(ZoneOffset.UTC);if(valid(proof,checked)){tx.verifiedUnknown(id,checked,proof.reference(),LocalDateTime.ofInstant(proof.retainUntil(),ZoneOffset.UTC));return;}}catch(Exception ignored){}
  tx.deferUnknown(id,now.plusMinutes(1));log.error("event=SECURITY_AUDIT_DELIVERY_UNCONFIRMED");
 }
}
