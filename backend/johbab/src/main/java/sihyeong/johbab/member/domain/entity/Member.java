package sihyeong.johbab.member.domain.entity;

import jakarta.persistence.*;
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
public class Member extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "`NICKNAME_NM`", nullable = false, length = 50)
    private String nickname;

    @Column(name = "`INTRODUCTION_CN`", length = 1000)
    private String introduction;

    @Column(name = "`PROFILE_PHOTO_REFERENCE_VAL`", length = 512)
    private String profilePhotoReference;

    @ColumnDefault("false")
    @Column(name = "`DISCOVERY_ENABLED_YN`", nullable = false)
    private boolean discoveryEnabled;
}
