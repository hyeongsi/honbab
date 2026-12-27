package sihyeong.johbab.auditdelivery;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Comment;
@Entity
@Table(name="`TB_SEC_AUDIT_ALERT`")
@Comment("보안 감사 전달 장애 알림 상태")
public class AuditDeliveryAlert {
 public enum Status { IDLE, SENDING, UNKNOWN, ACCEPTED }
 @Id @Column(name="alert_key",length=32) @Comment("알림 종류") private String key;
 @Enumerated(EnumType.STRING) @Column(name="status",nullable=false,length=16) @Comment("전송 상태") private Status status;
 @Column(name="claim_token",length=36) @Comment("전송 시도 식별자") private String token;
 @Column(name="claimed_at") @Comment("전송 시작 시각 UTC") private LocalDateTime claimedAt;
 @Column(name="next_attempt_at") @Comment("다음 시도 시각 UTC") private LocalDateTime nextAttemptAt;
 @Column(name="updated_at",nullable=false) @Comment("상태 갱신 시각 UTC") private LocalDateTime updatedAt;
 protected AuditDeliveryAlert(){}
 public AuditDeliveryAlert(String key,LocalDateTime now){this.key=key;this.status=Status.IDLE;this.updatedAt=now;}
 public Status getStatus(){return status;} public LocalDateTime getClaimedAt(){return claimedAt;}
 public boolean claim(String token,LocalDateTime now){if(status!=Status.IDLE || (nextAttemptAt!=null && nextAttemptAt.isAfter(now)))return false;status=Status.SENDING;this.token=token;claimedAt=now;updatedAt=now;return true;}
 public void accepted(String token,LocalDateTime now){if(status==Status.SENDING&&token.equals(this.token)){status=Status.ACCEPTED;this.token=null;claimedAt=null;updatedAt=now;}}
 public void unknown(String token,LocalDateTime now){if(status==Status.SENDING&&token.equals(this.token)){status=Status.UNKNOWN;this.token=null;claimedAt=null;updatedAt=now;}}
 public void notSubmitted(String token,LocalDateTime now){if(status==Status.SENDING&&token.equals(this.token)){status=Status.IDLE;this.token=null;claimedAt=null;nextAttemptAt=now.plusMinutes(1);updatedAt=now;}}
 public void stale(LocalDateTime before,LocalDateTime now){if(status==Status.SENDING&&claimedAt!=null&&claimedAt.isBefore(before)){status=Status.UNKNOWN;token=null;claimedAt=null;updatedAt=now;}}
 public void healthy(LocalDateTime now){if(status==Status.ACCEPTED){status=Status.IDLE;nextAttemptAt=null;updatedAt=now;}}
 public boolean rearm(LocalDateTime now){if(status!=Status.UNKNOWN)return false;status=Status.IDLE;nextAttemptAt=null;updatedAt=now;return true;}
}
