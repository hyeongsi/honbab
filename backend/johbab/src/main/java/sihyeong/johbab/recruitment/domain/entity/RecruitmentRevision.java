package sihyeong.johbab.recruitment.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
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
@Comment("모집 식사 조건 이력")
@Check(name = "ck_revision_number", constraints = "REVISION_NO > 0")
@Check(name = "ck_revision_meal_time", constraints = "MEAL_END_DTM > MEAL_START_DTM")
public class RecruitmentRevision extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`REVISION_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 조건 이력 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`RECRUITMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 식별자")
    private Recruitment recruitment;

    @Column(name = "`REVISION_NO`", nullable = false, columnDefinition = "INT UNSIGNED")
    @Comment("모집 조건 이력 순번")
    private int revisionNo;

    @Column(name = "`MEAL_START_DTM`", nullable = false)
    @Comment("식사 시작 일시")
    private LocalDateTime mealStart;

    @Column(name = "`MEAL_END_DTM`", nullable = false)
    @Comment("식사 종료 일시")
    private LocalDateTime mealEnd;

    @Column(name = "`FOOD_NM`", nullable = false, length = 200)
    @Comment("식사 음식명")
    private String food;
}
