package sihyeong.johbab.safety;
import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import sihyeong.johbab.member.domain.entity.Member;
@Entity
@Table(name="`TB_SAF_BLOCK`", uniqueConstraints=@UniqueConstraint(name="uk_saf_block_pair",columnNames={"blocker_id","blocked_id"}))
@Comment("회원 차단 현재 상태")
public class MemberBlock {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Comment("식별자") private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="blocker_id",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("차단한 회원") private Member blocker;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="blocked_id",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("차단된 회원") private Member blocked;
    @Column(nullable=false) @Comment("차단 활성 상태") private boolean active;
    @Column(name="active_since") @Comment("차단 시작 시각") private java.time.LocalDateTime activeSince;
    public java.time.LocalDateTime getActiveSince(){return activeSince;}
    public boolean isActive() { return active; }
    public void activate() { active=true; activeSince=java.time.LocalDateTime.now(java.time.ZoneOffset.UTC); }
    public void deactivate() { active=false; }
    protected MemberBlock() {}
    public MemberBlock(Member blocker, Member blocked, boolean active) {this.blocker=blocker;this.blocked=blocked;this.active=active;this.activeSince=active?java.time.LocalDateTime.now(java.time.ZoneOffset.UTC):null;}
}
