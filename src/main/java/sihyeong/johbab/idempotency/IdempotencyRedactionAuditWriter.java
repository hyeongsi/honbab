package sihyeong.johbab.idempotency;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class IdempotencyRedactionAuditWriter {
 private final IdempotencyRedactionAuditRepository audits; private final IdempotencyAuditGuard guard; private final sihyeong.johbab.auditdelivery.AuditDeliveryRecorder delivery;
 public IdempotencyRedactionAuditWriter(IdempotencyRedactionAuditRepository audits,IdempotencyAuditGuard guard,sihyeong.johbab.auditdelivery.AuditDeliveryRecorder delivery){this.audits=audits;this.guard=guard;this.delivery=delivery;}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void record(String run,long operator,String event,Long record,LocalDateTime cutoff,Integer count){guard.requireAppendOnly();var saved=audits.saveAndFlush(new IdempotencyRedactionAudit(run,operator,event,record,cutoff,count));delivery.audit(saved);}
}
