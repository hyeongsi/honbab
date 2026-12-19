package sihyeong.johbab.idempotency;
import java.security.Principal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.api.RecruitmentController;
@Service
public class IdempotencyRedactionBatch {
 public record Result(String runId,int inspected,int redacted,long nextAfterId,boolean hasMore) {}
 private final IdempotencyRepository records; private final IdempotencyBatchItemProcessor items; private final IdempotencyRedactionAuditWriter audit;
 private final IdempotencyRedactionAuditRepository audits; private final IdempotencyAuditGuard guard; private final boolean enabled; private final String operators,retentionDays; private final sihyeong.johbab.safety.RecruitmentAccessPolicy access;
 public IdempotencyRedactionBatch(IdempotencyRepository records,IdempotencyBatchItemProcessor items,IdempotencyRedactionAuditWriter audit,IdempotencyRedactionAuditRepository audits,IdempotencyAuditGuard guard,sihyeong.johbab.safety.RecruitmentAccessPolicy access,@Value("${app.idempotency.redaction.enabled:false}") boolean enabled,@Value("${app.idempotency.redaction.operator-member-ids:}") String operators,@Value("${app.idempotency.redaction.retention-days:}") String retentionDays){this.records=records;this.items=items;this.audit=audit;this.audits=audits;this.guard=guard;this.access=access;this.enabled=enabled;this.operators=operators;this.retentionDays=retentionDays;}
 public Result run(Principal principal,long after,int limit){return runWithCutoff(principal,after,limit,null);}
 private Result runWithCutoff(Principal principal,long after,int limit,LocalDateTime maximumCutoff){
   long operator=authorize(principal); if(after<0 || limit<1 || limit>100) throw new BizException(CommonErrorCode.BAD_REQUEST);
   long days; try{days=Long.parseLong(retentionDays);if(days<1 || days>365000)throw new NumberFormatException();}catch(NumberFormatException e){audit.record(UUID.randomUUID().toString(),operator,"POLICY_BLOCKED",null,LocalDateTime.now(ZoneOffset.UTC),null);throw new BizException(CommonErrorCode.SERVICE_UNAVAILABLE);}
   if(!enabled){audit.record(UUID.randomUUID().toString(),operator,"POLICY_BLOCKED",null,LocalDateTime.now(ZoneOffset.UTC),null);throw new BizException(CommonErrorCode.SERVICE_UNAVAILABLE);}
   guard.requireAppendOnly();
   var policyCutoff=LocalDateTime.now(ZoneOffset.UTC).minusDays(days);
   final var cutoff=maximumCutoff!=null && policyCutoff.isAfter(maximumCutoff)?maximumCutoff:policyCutoff;String run=UUID.randomUUID().toString();
   audit.record(run,operator,"STARTED",null,cutoff,null);int inspected=0,redacted=0;long next=after;
   try {
     var rows=records.eligible(after,cutoff,PageRequest.of(0,limit+1));boolean more=rows.size()>limit;
     for(var record:rows.subList(0,Math.min(limit,rows.size()))){next=record.getId();inspected++;if(items.process(run,operator,record.getId(),record.getMemberId(),cutoff))redacted++;}
     audit.record(run,operator,"COMPLETED",null,cutoff,redacted);return new Result(run,inspected,redacted,next,more);
   } catch(RuntimeException ex){try{audit.record(run,operator,"FAILED",null,cutoff,redacted);}catch(RuntimeException auditFailure){ex.addSuppressed(auditFailure);}throw ex;}
 }
 public record RunStatus(String runId,String status,LocalDateTime cutoffAt,int committedItems) {}
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public RunStatus status(Principal principal,String runId){
   authorize(principal);guard.requireAppendOnly();
   try{if(!UUID.fromString(runId).toString().equals(runId))throw new IllegalArgumentException();}catch(IllegalArgumentException | NullPointerException e){throw new BizException(CommonErrorCode.BAD_REQUEST);}
   if(audits.countByRunIdAndEventType(runId,"STARTED")!=1) throw new BizException(CommonErrorCode.NOT_FOUND);
   var start=audits.findFirstByRunIdAndEventTypeOrderById(runId,"STARTED").orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
   boolean complete=audits.countByRunIdAndEventType(runId,"COMPLETED")>0;boolean failed=audits.countByRunIdAndEventType(runId,"FAILED")>0;
   return new RunStatus(runId,complete?"COMPLETED":failed?"FAILED":"INCOMPLETE",start.getCutoffAt(),Math.toIntExact(audits.countByRunIdAndEventType(runId,"REDACTED")));
 }
 public Result resume(Principal principal,String runId,int limit){
   var original=status(principal,runId);if(original.status().equals("COMPLETED"))throw new BizException(CommonErrorCode.STATE_CHANGED);
   if(limit<1 || limit>100)throw new BizException(CommonErrorCode.BAD_REQUEST);
   long operator=authorize(principal);audit.record(runId,operator,"RESUME_REQUESTED",null,original.cutoffAt(),null);
   // Current policy may be stricter; never widen the original cutoff.
   return runWithCutoff(principal,0,limit,original.cutoffAt());
 }
 public record AuditItem(long id,String runId,long operatorId,String event,Long recordId,LocalDateTime cutoffAt,LocalDateTime createdAt,Integer count) {}
 public record AuditPage(java.util.List<AuditItem> items,long nextAfterId,boolean hasMore) {}
 @org.springframework.transaction.annotation.Transactional(readOnly=true)
 public AuditPage audits(Principal principal,long after,int limit){
   authorize(principal);if(after<0 || limit<1 || limit>100)throw new BizException(CommonErrorCode.BAD_REQUEST);
   var rows=audits.findByIdGreaterThanOrderById(after,PageRequest.of(0,limit+1));var view=rows.subList(0,Math.min(limit,rows.size()));
   var items=view.stream().map(a->new AuditItem(a.getId(),a.getRunId(),a.getOperatorId(),a.getEventType(),a.getRecordId(),a.getCutoffAt(),a.getCreatedAt(),a.getItemCount())).toList();
   return new AuditPage(items,items.isEmpty()?after:items.getLast().id(),rows.size()>limit);
 }
 long authorize(Principal principal){
   if(!(principal instanceof JwtAuthenticationToken jwt) || !jwt.isAuthenticated()) throw new BizException(CommonErrorCode.UNAUTHORIZED);
   long operator=RecruitmentController.actor(principal);
   boolean authorized=java.util.Arrays.stream(operators.split(",")).map(String::trim).anyMatch(s->s.equals(Long.toString(operator)));
   if(!authorized || access.isRestricted(operator)){audit.record(UUID.randomUUID().toString(),operator,"DENIED",null,LocalDateTime.now(ZoneOffset.UTC),null);throw new BizException(CommonErrorCode.FORBIDDEN);}
   return operator;
 }
}
