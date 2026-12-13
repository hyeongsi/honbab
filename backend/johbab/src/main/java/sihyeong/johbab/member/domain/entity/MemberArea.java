package sihyeong.johbab.member.domain.entity;

import jakarta.persistence.*;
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
public class MemberArea extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`MEMBER_AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Area area;

    @ColumnDefault("false")
    @Column(name = "`PRIMARY_AREA_YN`", nullable = false)
    private boolean primaryArea;

    @Column(name = "`AREA_VERIFIED_AT_DTM`")
    private LocalDateTime areaVerifiedAt;
}
