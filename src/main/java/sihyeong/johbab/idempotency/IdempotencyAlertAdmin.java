package sihyeong.johbab.idempotency;
import java.security.Principal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.auditdelivery.AuditDeliveryAlertTransactions;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
@Service
public class IdempotencyAlertAdmin {
 private final IdempotencyRedactionBatch batch;private final IdempotencyRedactionAuditWriter audit;private final AuditDeliveryAlertTransactions alerts;private final IdempotencyAuditGuard guard;
 public IdempotencyAlertAdmin(IdempotencyRedactionBatch batch,IdempotencyRedactionAuditWriter audit,AuditDeliveryAlertTransactions alerts,IdempotencyAuditGuard guard){this.batch=batch;this.audit=audit;this.alerts=alerts;this.guard=guard;}
 @Transactional public void rearm(Principal principal){
  long operator=batch.authorize(principal);guard.requireAppendOnly();var now=LocalDateTime.now(ZoneOffset.UTC);
  audit.record(UUID.randomUUID().toString(),operator,"ALERT_REARM_REQUESTED",null,now,null);
  if(!alerts.rearm(now))throw new BizException(CommonErrorCode.STATE_CHANGED);
 }
}
