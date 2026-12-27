package sihyeong.johbab.auditdelivery;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.idempotency.IdempotencyRedactionAudit;
@Service
public class AuditDeliveryRecorder {
 private final AuditDeliveryRepository events; private final sihyeong.johbab.idempotency.IdempotencyAuditGuard guard;
 public AuditDeliveryRecorder(AuditDeliveryRepository events,sihyeong.johbab.idempotency.IdempotencyAuditGuard guard){this.events=events;this.guard=guard;}
 /** Called in the same transaction as the audited change. */
 @Transactional(propagation=Propagation.MANDATORY)
 public void audit(IdempotencyRedactionAudit a){
  String payload="v1|"+a.getId()+"|"+a.getRunId()+"|"+a.getOperatorId()+"|"+a.getEventType()+"|"+a.getRecordId()+"|"+a.getCutoffAt().atOffset(ZoneOffset.UTC)+"|"+a.getCreatedAt().atOffset(ZoneOffset.UTC)+"|"+a.getItemCount();
  events.saveAndFlush(new AuditDeliveryEvent("IDEMPOTENCY_AUDIT",payload,a.getId()));
 }
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void authenticationFailure(String area){guard.requireAppendOnly();if(!area.equals("IDEMPOTENCY_OPERATOR")&&!area.equals("OTHER"))throw new IllegalArgumentException("invalid category");events.saveAndFlush(new AuditDeliveryEvent("AUTHENTICATION_FAILURE","v1|"+area));}
}
