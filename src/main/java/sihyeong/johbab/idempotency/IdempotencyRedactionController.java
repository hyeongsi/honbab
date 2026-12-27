package sihyeong.johbab.idempotency;
import java.security.Principal;
import org.springframework.web.bind.annotation.*;
import sihyeong.johbab.common.response.ApiResponse;
@RestController
@RequestMapping("/api/v1/operator/idempotency-redactions")
public class IdempotencyRedactionController {
 private final IdempotencyRedactionBatch batch;
 private final sihyeong.johbab.auditdelivery.AuditDeliveryRepository delivery;
 private final sihyeong.johbab.auditdelivery.ImmutableAuditDestination destination;
 private final IdempotencyRedactionAuditRepository audits;
 private final boolean workerEnabled;
 private final sihyeong.johbab.auditdelivery.AuditDeliveryAlertRepository alerts;
 private final IdempotencyAlertAdmin alertAdmin;
 private final boolean mailEnabled;
 public IdempotencyRedactionController(IdempotencyRedactionBatch batch,sihyeong.johbab.auditdelivery.AuditDeliveryRepository delivery,sihyeong.johbab.auditdelivery.ImmutableAuditDestination destination,IdempotencyRedactionAuditRepository audits,sihyeong.johbab.auditdelivery.AuditDeliveryAlertRepository alerts,IdempotencyAlertAdmin alertAdmin,@org.springframework.beans.factory.annotation.Value("${app.security-audit-delivery.enabled:false}") boolean workerEnabled,@org.springframework.beans.factory.annotation.Value("${app.security-audit-alert.email.enabled:false}") boolean mailEnabled){this.batch=batch;this.delivery=delivery;this.destination=destination;this.audits=audits;this.alerts=alerts;this.alertAdmin=alertAdmin;this.workerEnabled=workerEnabled;this.mailEnabled=mailEnabled;}
 public record DeliveryHealth(boolean workerEnabled,boolean destinationReady,boolean mailEnabled,String mailStatus,long auditNotQueued,long pending,long claimed,long unknown,long verified,long verifiedWithoutReceipt,long verifiedExpired) {}
 @GetMapping("/delivery-health") public ApiResponse<DeliveryHealth> deliveryHealth(Principal principal){
  batch.authorize(principal);boolean ready;try{ready=destination.ready();}catch(RuntimeException e){ready=false;}
  var P=sihyeong.johbab.auditdelivery.AuditDeliveryEvent.Status.PENDING;var C=sihyeong.johbab.auditdelivery.AuditDeliveryEvent.Status.CLAIMED;var U=sihyeong.johbab.auditdelivery.AuditDeliveryEvent.Status.UNKNOWN;var V=sihyeong.johbab.auditdelivery.AuditDeliveryEvent.Status.VERIFIED;
  return ApiResponse.success(new DeliveryHealth(workerEnabled,ready,mailEnabled,alerts.findById("DELIVERY").map(a->a.getStatus().name()).orElse("NOT_INITIALIZED"),audits.countUndelivered(),delivery.countByStatus(P),delivery.countByStatus(C),delivery.countByStatus(U),delivery.countByStatus(V),delivery.missingReceipt(V),delivery.expiredReceipt(V,java.time.LocalDateTime.now(java.time.ZoneOffset.UTC))));
 }
 @PostMapping("/delivery-alert/rearm") public ApiResponse<Void> rearmAlert(Principal principal){alertAdmin.rearm(principal);return ApiResponse.success();}
 public record DeliveryItem(long id,String eventId,String category,String status,java.time.LocalDateTime createdAt,java.time.LocalDateTime verifiedAt,String reference,java.time.LocalDateTime retainUntil) {}
 public record DeliveryPage(java.util.List<DeliveryItem> items,long nextAfterId,boolean hasMore) {}
 @GetMapping("/delivery-events") public ApiResponse<DeliveryPage> deliveryEvents(Principal principal,@RequestParam(defaultValue="0") long afterId,@RequestParam(defaultValue="50") int limit){
  batch.authorize(principal);if(afterId<0 || limit<1 || limit>100)throw new sihyeong.johbab.common.exception.BizException(sihyeong.johbab.common.response.code.CommonErrorCode.BAD_REQUEST);
  var rows=delivery.findByIdGreaterThanOrderById(afterId,org.springframework.data.domain.PageRequest.of(0,limit+1));var view=rows.subList(0,Math.min(limit,rows.size()));
  var items=view.stream().map(e->new DeliveryItem(e.getId(),e.getEventId(),e.getCategory(),e.getStatus().name(),e.getCreatedAt(),e.getVerifiedAt(),e.getReceiptReference(),e.getReceiptRetentionAt())).toList();
  return ApiResponse.success(new DeliveryPage(items,items.isEmpty()?afterId:items.getLast().id(),rows.size()>limit));
 }
 @GetMapping("/audits") public ApiResponse<IdempotencyRedactionBatch.AuditPage> audits(Principal principal,@RequestParam(defaultValue="0") long afterId,@RequestParam(defaultValue="50") int limit){return ApiResponse.success(batch.audits(principal,afterId,limit));}
 @GetMapping("/runs/{runId}") public ApiResponse<IdempotencyRedactionBatch.RunStatus> status(Principal principal,@PathVariable String runId){return ApiResponse.success(batch.status(principal,runId));}
 @PostMapping("/runs/{runId}/resume") public ApiResponse<IdempotencyRedactionBatch.Result> resume(Principal principal,@PathVariable String runId,@RequestParam(defaultValue="50") int limit){return ApiResponse.success(batch.resume(principal,runId,limit));}
 @PostMapping("/runs") public ApiResponse<IdempotencyRedactionBatch.Result> run(Principal principal,@RequestParam(defaultValue="0") long afterId,@RequestParam(defaultValue="50") int limit){return ApiResponse.success(batch.run(principal,afterId,limit));}
}
