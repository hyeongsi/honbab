package sihyeong.johbab.recruitment.domain.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Check;
import sihyeong.johbab.common.domain.AuditableEntity;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_RCT_REVISION`", uniqueConstraints = {@UniqueConstraint(name = "uk_rct_revision_1", columnNames = {"`RECRUITMENT_ID`", "`REVISION_NO`"})})
@Check(name = "ck_revision_number", constraints = "REVISION_NO > 0")
@Check(name = "ck_revision_meal_time", constraints = "MEAL_END_DTM > MEAL_START_DTM")
public class RecruitmentRevision extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`REVISION_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`RECRUITMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Recruitment recruitment;

    @Column(name = "`REVISION_NO`", nullable = false, columnDefinition = "INT UNSIGNED")
    private int revisionNo;

    @Column(name = "`MEAL_START_DTM`", nullable = false)
    private LocalDateTime mealStart;

    @Column(name = "`MEAL_END_DTM`", nullable = false)
    private LocalDateTime mealEnd;

    @Column(name = "`FOOD_NM`", nullable = false, length = 200)
    private String food;
}
