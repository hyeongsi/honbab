package sihyeong.johbab.idempotency;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Comment;
@Entity
@Table(name="`TB_API_IDEMPOTENCY_AUDIT`",indexes=@Index(name="ix_idem_audit_run",columnList="run_id,id"))
@Comment("멱등 결과 정리 감사")
public class IdempotencyRedactionAudit {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Comment("감사 식별자") private Long id;
 @Column(name="run_id",nullable=false,length=36) @Comment("배치 실행 식별자") private String runId;
 @Column(name="operator_id",nullable=false) @Comment("실행 운영자 회원 식별자") private Long operatorId;
 @Column(name="event_type",nullable=false,length=24) @Comment("감사 이벤트") private String eventType;
 @Column(name="record_id") @Comment("정리 대상 기록 식별자") private Long recordId;
 @Column(name="cutoff_at",nullable=false) @Comment("적용 기준 UTC") private LocalDateTime cutoffAt;
 @Column(name="created_at",nullable=false) @Comment("감사 발생 시각 UTC") private LocalDateTime createdAt;
 @Column(name="item_count") @Comment("처리 건수") private Integer itemCount;
 protected IdempotencyRedactionAudit() {}
 public IdempotencyRedactionAudit(String runId,long operatorId,String eventType,Long recordId,LocalDateTime cutoffAt,Integer itemCount){this.runId=runId;this.operatorId=operatorId;this.eventType=eventType;this.recordId=recordId;this.cutoffAt=cutoffAt;this.itemCount=itemCount;this.createdAt=LocalDateTime.now(java.time.ZoneOffset.UTC);}
 public Long getId(){return id;}
 public String getRunId(){return runId;}
 public Long getOperatorId(){return operatorId;}
 public Long getRecordId(){return recordId;}
 public LocalDateTime getCutoffAt(){return cutoffAt;}
 public LocalDateTime getCreatedAt(){return createdAt;}
 public Integer getItemCount(){return itemCount;}
 public String getEventType(){return eventType;}
}
