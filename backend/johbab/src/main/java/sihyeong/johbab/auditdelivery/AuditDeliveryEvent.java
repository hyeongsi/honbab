package sihyeong.johbab.auditdelivery;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.hibernate.annotations.Comment;
@Entity
@Table(name="`TB_SEC_AUDIT_DELIVERY`",indexes=@Index(name="ix_sec_audit_delivery_due",columnList="status,next_attempt_at,id"))
@Comment("보안 감사 외부 전달 대기")
public class AuditDeliveryEvent {
 public enum Status { PENDING, CLAIMED, UNKNOWN, VERIFIED }
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Comment("전달 식별자") private Long id;
 @Column(name="event_id",nullable=false,unique=true,length=36,updatable=false) @Comment("외부 멱등 이벤트 식별자") private String eventId;
 @Column(name="source_audit_id",unique=true,updatable=false) @Comment("원본 감사 식별자") private Long sourceAuditId;
 @Column(name="category",nullable=false,length=32,updatable=false) @Comment("이벤트 분류") private String category;
 @Column(name="payload",nullable=false,length=1500,updatable=false) @Comment("최소 감사 이벤트") private String payload;
 @Column(name="created_at",nullable=false,updatable=false) @Comment("생성 시각 UTC") private LocalDateTime createdAt;
 @Enumerated(EnumType.STRING) @Column(name="status",nullable=false,length=16) @Comment("전달 상태") private Status status;
 @Column(name="claim_token",length=36) @Comment("전송 시도 식별자") private String claimToken;
 @Column(name="claimed_at") @Comment("전송 시작 시각") private LocalDateTime claimedAt;
 @Column(name="next_attempt_at") @Comment("다음 검사 시각") private LocalDateTime nextAttemptAt;
 @Column(name="verified_at") @Comment("외부 불변 저장 확인 시각") private LocalDateTime verifiedAt;
 @Column(name="receipt_reference",length=2048) @Comment("외부 저장 버전 참조") private String receiptReference;
 @Column(name="receipt_retention_at") @Comment("외부 보존 만료 시각 UTC") private LocalDateTime receiptRetentionAt;
 protected AuditDeliveryEvent(){}
 public AuditDeliveryEvent(String category,String payload){this(category,payload,null);}
 public AuditDeliveryEvent(String category,String payload,Long sourceAuditId){this.sourceAuditId=sourceAuditId;this.eventId=UUID.randomUUID().toString();this.category=category;this.payload=payload;this.createdAt=LocalDateTime.now(ZoneOffset.UTC);this.status=Status.PENDING;}
 public Long getId(){return id;} public String getEventId(){return eventId;} public String getCategory(){return category;} public String getPayload(){return payload;} public LocalDateTime getCreatedAt(){return createdAt;} public String getReceiptReference(){return receiptReference;} public LocalDateTime getReceiptRetentionAt(){return receiptRetentionAt;} public LocalDateTime getVerifiedAt(){return verifiedAt;} public Status getStatus(){return status;} public String getClaimToken(){return claimToken;} public LocalDateTime getClaimedAt(){return claimedAt;}
 public boolean claim(String token,LocalDateTime now){if(status!=Status.PENDING || (nextAttemptAt!=null && nextAttemptAt.isAfter(now)))return false;status=Status.CLAIMED;claimToken=token;claimedAt=now;return true;}
 public void uncertain(String token,LocalDateTime now){if(status==Status.CLAIMED && token.equals(claimToken)){status=Status.UNKNOWN;nextAttemptAt=now;claimToken=null;claimedAt=null;}}
 public void notSubmitted(String token,LocalDateTime next){if(status==Status.CLAIMED && token.equals(claimToken)){status=Status.PENDING;nextAttemptAt=next;claimToken=null;claimedAt=null;}}
 public void stale(LocalDateTime before,LocalDateTime now){if(status==Status.CLAIMED && claimedAt!=null && claimedAt.isBefore(before)){status=Status.UNKNOWN;nextAttemptAt=now;claimToken=null;claimedAt=null;}}
 public void verifiedClaim(String token,LocalDateTime now,String reference,LocalDateTime until){if(status==Status.CLAIMED && token.equals(claimToken)){status=Status.VERIFIED;verifiedAt=now;receiptReference=reference;receiptRetentionAt=until;claimToken=null;claimedAt=null;nextAttemptAt=null;}}
 public void verifiedUnknown(LocalDateTime now,String reference,LocalDateTime until){if(status==Status.UNKNOWN){status=Status.VERIFIED;verifiedAt=now;receiptReference=reference;receiptRetentionAt=until;nextAttemptAt=null;}}
 public void deferUnknown(LocalDateTime next){if(status==Status.UNKNOWN)nextAttemptAt=next;}
}
