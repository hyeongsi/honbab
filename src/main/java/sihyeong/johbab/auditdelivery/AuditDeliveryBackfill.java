package sihyeong.johbab.auditdelivery;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.idempotency.IdempotencyAuditGuard;
import sihyeong.johbab.idempotency.IdempotencyRedactionAuditRepository;
@Service
public class AuditDeliveryBackfill {
 private final IdempotencyRedactionAuditRepository audits;private final AuditDeliveryRepository events;private final AuditDeliveryRecorder recorder;private final IdempotencyAuditGuard guard;
 public AuditDeliveryBackfill(IdempotencyRedactionAuditRepository audits,AuditDeliveryRepository events,AuditDeliveryRecorder recorder,IdempotencyAuditGuard guard){this.audits=audits;this.events=events;this.recorder=recorder;this.guard=guard;}
 public java.util.List<Long> candidates(){return audits.undelivered(PageRequest.of(0,50));}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void enqueue(long id){guard.requireAppendOnly();if(events.existsBySourceAuditId(id))return;var audit=audits.findById(id).orElse(null);if(audit!=null)recorder.audit(audit);}
}
