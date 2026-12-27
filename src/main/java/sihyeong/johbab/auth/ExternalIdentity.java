package sihyeong.johbab.auth;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import sihyeong.johbab.member.domain.entity.Member;

@Entity
@Table(name="`TB_SEC_IDENTITY`", uniqueConstraints=@UniqueConstraint(name="uk_identity_issuer_subject", columnNames={"issuer", "subject"}))
@Comment("외부 인증 회원 연결")
public class ExternalIdentity {
    @Comment("식별자") @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Comment("발급자") @Column(nullable=false, length=384) private String issuer;
    @Comment("주체") @Column(nullable=false, length=255) private String subject;
    @Comment("회원") @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="member_id",nullable=false,columnDefinition="BIGINT UNSIGNED") private Member member;
    protected ExternalIdentity() {}
    public ExternalIdentity(String issuer, String subject, Member member) { this.issuer=issuer; this.subject=subject; this.member=member; }
    public Member getMember() { return member; }
}
