package sihyeong.johbab.idempotency;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class IdempotencyBatchItemProcessor {
 private final IdempotencyRedactionService redaction; private final IdempotencyRedactionAuditRepository audits; private final IdempotencyAuditGuard guard; private final sihyeong.johbab.auditdelivery.AuditDeliveryRecorder delivery;
 public IdempotencyBatchItemProcessor(IdempotencyRedactionService redaction,IdempotencyRedactionAuditRepository audits,IdempotencyAuditGuard guard,sihyeong.johbab.auditdelivery.AuditDeliveryRecorder delivery){this.redaction=redaction;this.audits=audits;this.guard=guard;this.delivery=delivery;}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public boolean process(String run,long operator,long id,long member,LocalDateTime cutoff){
   guard.requireAppendOnly();
   if(!redaction.redact(id,member,cutoff)) return false;
   var saved=audits.saveAndFlush(new IdempotencyRedactionAudit(run,operator,"REDACTED",id,cutoff,null));delivery.audit(saved);
   return true;
 }
}
