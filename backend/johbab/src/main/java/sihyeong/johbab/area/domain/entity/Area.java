package sihyeong.johbab.area.domain.entity;

import jakarta.persistence.*;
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
public class Area extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "`EXTERNAL_AREA_CD`", nullable = false, length = 32)
    private String externalAreaCode;

    @Column(name = "`AREA_NM`", nullable = false, length = 100)
    private String name;
}
