package sihyeong.johbab.safety;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Comment;
import sihyeong.johbab.member.domain.entity.Member;
@Entity
@Table(name="`TB_SAF_RESTRICTION`")
@Comment("회원 이용 제한")
public class MemberRestriction {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Comment("식별자") private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="member_id",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("제한 대상 회원") private Member member;
    @Column(nullable=false) @Comment("제한 활성 상태") private boolean active;
    @Column(name="starts_at") @Comment("제한 시작 시각") private LocalDateTime startsAt;
    @Column(name="expires_at") @Comment("제한 만료 시각") private LocalDateTime expiresAt;
    @Column(name="released_at") @Comment("제한 해제 시각") private LocalDateTime releasedAt;
    @Column(name="operator_member_id",columnDefinition="BIGINT UNSIGNED") @Comment("제한 조치 운영자") private Long operatorMemberId;
    @Column(name="released_by_member_id",columnDefinition="BIGINT UNSIGNED") @Comment("해제 조치 운영자") private Long releasedByMemberId;
    @Column(name="effects_pending",nullable=false) @ColumnDefault("false") @Comment("후속 조치 미완료 여부") private boolean effectsPending;
    @Column(name="cancellation_status",length=20) @Enumerated(EnumType.STRING) @Comment("약속 취소 처리 상태") private CancellationStatus cancellationStatus;
    @Column(name="cancellation_failures",nullable=false) @ColumnDefault("0") @Comment("약속 취소 실패 횟수") private int cancellationFailures;
    @Column(name="cancellation_next_at") @Comment("약속 취소 다음 시도 시각") private LocalDateTime cancellationNextAt;
    public enum CancellationStatus { PENDING, COMPLETE, REVIEW, APPEAL_REVIEW }
    public Long getId(){return id;}
    public LocalDateTime getStartsAt(){return startsAt;}
    public CancellationStatus getCancellationStatus(){return cancellationStatus;}
    public int getCancellationFailures(){return cancellationFailures;}
    public LocalDateTime getCancellationNextAt(){return cancellationNextAt;}
    public void cancellationComplete(){cancellationStatus=CancellationStatus.COMPLETE;cancellationNextAt=null;}
    public void cancellationNeedsReview(){cancellationStatus=CancellationStatus.REVIEW;cancellationNextAt=null;}
    public void cancellationFailed(LocalDateTime now){
        cancellationFailures++;
        if(cancellationFailures>3){cancellationNeedsReview();return;}
        cancellationStatus=CancellationStatus.PENDING;
        cancellationNextAt=now.plusMinutes(new int[]{1,5,10}[cancellationFailures-1]);
    }
    public void retryCancellation(LocalDateTime now) {
        if (!active || cancellationStatus != CancellationStatus.REVIEW) throw new IllegalStateException("Cannot retry this state");
        cancellationFailures=0; cancellationStatus=CancellationStatus.PENDING; cancellationNextAt=now;
    }
    public boolean isActive(){return active;}
    public boolean isEffectsPending(){return effectsPending;}
    public LocalDateTime getExpiresAt(){return expiresAt;}
    public Long getMemberId(){return member.getId();}
    public static MemberRestriction create(Member member,long operator,LocalDateTime now,int days) {
        var restriction=new MemberRestriction(member,true);restriction.startsAt=now;restriction.expiresAt=now.plusDays(days);restriction.operatorMemberId=operator;restriction.effectsPending=true;restriction.cancellationStatus=CancellationStatus.PENDING;restriction.cancellationNextAt=now;return restriction;
    }
    public void release(long operator,LocalDateTime now) {if(active){active=false;releasedAt=now;releasedByMemberId=operator;if(cancellationStatus==CancellationStatus.PENDING || cancellationStatus==CancellationStatus.REVIEW){cancellationStatus=CancellationStatus.APPEAL_REVIEW;cancellationNextAt=null;}}}
    protected MemberRestriction() {}
    public MemberRestriction(Member member, boolean active) {this.member=member;this.active=active;}
}
