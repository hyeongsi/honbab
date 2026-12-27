package sihyeong.johbab.recruitment.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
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
@Table(name = "`TB_RCT_CHANGE_PROPOSAL`", indexes = {@Index(name = "ix_rct_change_proposal_1", columnList = "`RECRUITMENT_ID`, `PROPOSAL_STATUS_CD`"), @Index(name = "ix_rct_change_proposal_2", columnList = "`PROPOSAL_STATUS_CD`, `RESPONSE_DEADLINE_DTM`"), @Index(name = "ix_rct_change_proposal_3", columnList = "`BASE_REVISION_ID`")})
@Comment("모집 조건 변경 제안")
@Check(name = "ck_proposal_meal_time", constraints = "MEAL_END_DTM > MEAL_START_DTM")
public class ChangeProposal extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`PROPOSAL_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 조건 변경 제안 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`RECRUITMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 식별자")
    private Recruitment recruitment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`BASE_REVISION_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("변경 제안의 기준 모집 조건 이력 식별자")
    private RecruitmentRevision baseRevision;

    @Column(name = "`MEAL_START_DTM`", nullable = false)
    @Comment("식사 시작 일시")
    private LocalDateTime mealStart;

    @Column(name = "`MEAL_END_DTM`", nullable = false)
    @Comment("식사 종료 일시")
    private LocalDateTime mealEnd;

    @Column(name = "`FOOD_NM`", nullable = false, length = 200)
    @Comment("식사 음식명")
    private String food;

    @Column(name = "`RESPONSE_DEADLINE_DTM`", nullable = false)
    @Comment("조건 변경 응답 마감 일시")
    private LocalDateTime responseDeadline;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`PROPOSAL_STATUS_CD`", nullable = false, length = 20)
    @Comment("조건 변경 제안 상태 코드")
    private Status status;

    public void finish(Status outcome) {
        if(status!=Status.PENDING || (outcome!=Status.APPLIED && outcome!=Status.ENDED && outcome!=Status.WITHDRAWN))
            throw new IllegalStateException("Invalid change transition");
        status=outcome;
    }
    public enum Status { PENDING, APPLIED, WITHDRAWN, ENDED }
}
