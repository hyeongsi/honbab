package sihyeong.johbab.area.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import sihyeong.johbab.common.domain.AuditableEntity;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_GEO_AREA`", uniqueConstraints = {@UniqueConstraint(name = "uk_geo_area_1", columnNames = {"`EXTERNAL_AREA_CD`"})})
@Comment("행정 지역")
public class Area extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("행정 지역 식별자")
    private Long id;

    @Column(name = "`EXTERNAL_AREA_CD`", nullable = false, length = 32)
    @Comment("외부 행정구역 코드")
    private String externalAreaCode;

    @Column(name = "`AREA_NM`", nullable = false, length = 100)
    @Comment("행정 지역명")
    private String name;
}
