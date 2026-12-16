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
    public Long getId(){return id;}
    public boolean isActive(){return active;}
    public boolean isEffectsPending(){return effectsPending;}
    public LocalDateTime getExpiresAt(){return expiresAt;}
    public Long getMemberId(){return member.getId();}
    public static MemberRestriction create(Member member,long operator,LocalDateTime now,int days) {
        var restriction=new MemberRestriction(member,true);restriction.startsAt=now;restriction.expiresAt=now.plusDays(days);restriction.operatorMemberId=operator;restriction.effectsPending=true;return restriction;
    }
    public void release(long operator,LocalDateTime now) {if(active){active=false;releasedAt=now;releasedByMemberId=operator;}}
    protected MemberRestriction() {}
    public MemberRestriction(Member member, boolean active) {this.member=member;this.active=active;}
}
