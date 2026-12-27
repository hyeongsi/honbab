package sihyeong.johbab.member.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.ColumnDefault;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import sihyeong.johbab.common.domain.AuditableEntity;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_MBR_MEMBER`", indexes = {@Index(name = "ix_mbr_member_1", columnList = "`DISCOVERY_ENABLED_YN`, `MEMBER_ID`")})
@Comment("회원 프로필")
public class Member extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("회원 식별자")
    private Long id;

    @Column(name = "`NICKNAME_NM`", nullable = false, length = 50)
    @Comment("회원 닉네임")
    private String nickname;

    @Column(name = "`INTRODUCTION_CN`", length = 1000)
    @Comment("회원 소개")
    private String introduction;

    @Column(name = "`PROFILE_PHOTO_REFERENCE_VAL`", length = 512)
    @Comment("프로필 사진 참조")
    private String profilePhotoReference;

    @ColumnDefault("false")
    @Column(name = "`DISCOVERY_ENABLED_YN`", nullable = false)
    @Comment("사람 찾기 노출 여부")
    private boolean discoveryEnabled;

    public void updateProfile(String nickname, String introduction, String actor) {
        this.nickname = nickname;
        this.introduction = introduction;
        recordUpdatedBy(actor);
    }
}
