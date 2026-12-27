package sihyeong.johbab.member.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import java.time.LocalDateTime;
import org.hibernate.annotations.ColumnDefault;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.common.domain.AuditableEntity;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_MBR_AREA`", uniqueConstraints = {@UniqueConstraint(name = "uk_mbr_area_1", columnNames = {"`MEMBER_ID`", "`AREA_ID`"})}, indexes = {@Index(name = "ix_mbr_area_1", columnList = "`AREA_ID`")})
@Comment("회원 등록 지역")
public class MemberArea extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`MEMBER_AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("회원 등록 지역 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("회원 식별자")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("행정 지역 식별자")
    private Area area;

    @ColumnDefault("false")
    @Column(name = "`PRIMARY_AREA_YN`", nullable = false)
    @Comment("주 활동 지역 여부")
    private boolean primaryArea;

    @Column(name = "`AREA_VERIFIED_AT_DTM`")
    @Comment("지역 마지막 확인 성공 일시")
    private LocalDateTime areaVerifiedAt;
}
