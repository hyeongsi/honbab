package sihyeong.johbab.safety;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Comment;

@Entity
@Table(name="`TB_SAF_RECOVERY_ALERT`", indexes={@Index(name="ix_saf_recovery_alert_restriction",columnList="restriction_id,id")})
@Comment("이용 제한 후속 처리 실패 운영 알림")
public class RestrictionRecoveryAlert {
    public enum Kind { INITIAL_FAILURE, FINAL_FAILURE }
    public enum DeliveryStatus { WAITING_CONFIGURATION, SENDING, ACCEPTED, RETRY, FAILED, UNKNOWN }
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Comment("운영 알림 식별자")
    private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="restriction_id",nullable=false)
    @Comment("이용 제한 식별자") private MemberRestriction restriction;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) @Comment("운영 알림 종류")
    private Kind kind;
    @Enumerated(EnumType.STRING) @Column(name="delivery_status",nullable=false,length=30) @Comment("전달 상태")
    private DeliveryStatus deliveryStatus;
    @Column(name="created_at",nullable=false) @Comment("알림 생성 일시")
    private LocalDateTime createdAt;
    @Column(name="attempt_count",nullable=false) @Comment("발송 시도 횟수") private int attemptCount;
    @Column(name="next_attempt_at") @Comment("다음 발송 시각") private LocalDateTime nextAttemptAt;
    @Column(name="claimed_at") @Comment("발송 작업 시작 시각") private LocalDateTime claimedAt;
    public int getAttemptCount(){return attemptCount;}
    public LocalDateTime getNextAttemptAt(){return nextAttemptAt;}
    public LocalDateTime getClaimedAt(){return claimedAt;}
    public boolean claim(LocalDateTime now) {
        if(deliveryStatus!=DeliveryStatus.WAITING_CONFIGURATION && deliveryStatus!=DeliveryStatus.RETRY) return false;
        if(nextAttemptAt!=null && nextAttemptAt.isAfter(now)) return false;
        deliveryStatus=DeliveryStatus.SENDING; claimedAt=now; attemptCount++; return true;
    }
    public void accepted() { if(deliveryStatus==DeliveryStatus.SENDING){deliveryStatus=DeliveryStatus.ACCEPTED;nextAttemptAt=null;} }
    public void failed(LocalDateTime now) {
        if(deliveryStatus!=DeliveryStatus.SENDING) return;
        if(attemptCount>=4) {deliveryStatus=DeliveryStatus.FAILED;nextAttemptAt=null;return;}
        deliveryStatus=DeliveryStatus.RETRY;nextAttemptAt=now.plusMinutes(new int[]{1,5,10}[attemptCount-1]);
    }
    public void unknown() { if(deliveryStatus==DeliveryStatus.SENDING){deliveryStatus=DeliveryStatus.UNKNOWN;nextAttemptAt=null;} }
    protected RestrictionRecoveryAlert() {}
    public static RestrictionRecoveryAlert create(MemberRestriction restriction,Kind kind,LocalDateTime now) {
        var alert=new RestrictionRecoveryAlert(); alert.restriction=restriction; alert.kind=kind;
        alert.deliveryStatus=DeliveryStatus.WAITING_CONFIGURATION; alert.createdAt=now; return alert;
    }
    public Long getId(){return id;}
    public Long getRestrictionId(){return restriction.getId();}
    public Kind getKind(){return kind;}
    public DeliveryStatus getDeliveryStatus(){return deliveryStatus;}
    public LocalDateTime getCreatedAt(){return createdAt;}
}
