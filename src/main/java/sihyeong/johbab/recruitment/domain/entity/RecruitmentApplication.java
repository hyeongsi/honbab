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
import sihyeong.johbab.common.domain.AuditableEntity;
import sihyeong.johbab.member.domain.entity.Member;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_RCT_APPLICATION`", indexes = {@Index(name = "ix_rct_application_1", columnList = "`RECRUITMENT_ID`, `APPLICATION_STATUS_CD`, `CREATED_AT_DTM`"), @Index(name = "ix_rct_application_2", columnList = "`APPLICANT_MEMBER_ID`, `APPLICATION_STATUS_CD`"), @Index(name = "ix_rct_application_3", columnList = "`CONFIRMED_REVISION_ID`")})
@Comment("모집 참여 신청")
public class RecruitmentApplication extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`APPLICATION_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 신청 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`RECRUITMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 식별자")
    private Recruitment recruitment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`APPLICANT_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("신청자 회원 식별자")
    private Member applicant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "`INITIAL_REVISION_ID`", updatable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("신청 당시 확인한 최초 모집 조건 이력 식별자")
    private RecruitmentRevision initialRevision;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`CONFIRMED_REVISION_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("신청자가 마지막으로 확인한 모집 조건 이력 식별자")
    private RecruitmentRevision confirmedRevision;

    @Column(name = "`APPLICATION_NOTE_CN`", length = 1000)
    @Comment("신청 메모")
    private String note;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`APPLICATION_STATUS_CD`", nullable = false, length = 24)
    @Comment("모집 신청 상태 코드")
    private Status status;

    @Column(name="`ENDED_AT_DTM`") @Comment("신청 종료 시각")
    private LocalDateTime endedAt;
    @Column(name="`ENDED_MEAL_START_DTM`") @Comment("종료 당시 식사 시작 시각")
    private LocalDateTime endedMealStart;
    @Column(name="`ENDED_MEAL_END_DTM`") @Comment("종료 당시 식사 종료 시각")
    private LocalDateTime endedMealEnd;
    @Column(name="`ENDED_BY_MEMBER_ID`", columnDefinition="BIGINT UNSIGNED") @Comment("종료 조치 회원 식별자")
    private Long endedByMemberId;
    public void endForBlock(long blocker, LocalDateTime at, RecruitmentRevision latest) {
        if(status != Status.PENDING) throw new IllegalStateException("Application is not pending");
        status=Status.ENDED_BLOCK; endedAt=at; endedByMemberId=blocker;
        endedMealStart=latest.getMealStart(); endedMealEnd=latest.getMealEnd();
    }
    public void endForRestriction(LocalDateTime at,RecruitmentRevision latest) {
        if(status!=Status.PENDING) throw new IllegalStateException("Application is not pending");
        status=Status.ENDED_RESTRICTION;endedAt=at;endedByMemberId=null;
        endedMealStart=latest.getMealStart();endedMealEnd=latest.getMealEnd();
    }
    public void confirmRevision(RecruitmentRevision revision) {
        if (status != Status.PENDING || !recruitment.getId().equals(revision.getRecruitment().getId())) throw new IllegalStateException("Invalid revision confirmation");
        confirmedRevision=revision;
    }
    public void approvePending() {
        if (status != Status.PENDING) throw new IllegalStateException("Application is not pending");
        status = Status.APPROVED;
    }
    public void finishForCapacity() {
        if (status != Status.PENDING) throw new IllegalStateException("Application is not pending");
        status = Status.FULL;
    }
    public void cancelPending() {
        if (status != Status.PENDING) throw new IllegalStateException("Application is not pending");
        status = Status.CANCELLED;
    }
    public void rejectPending() {
        if (status != Status.PENDING) throw new IllegalStateException("Application is not pending");
        status = Status.REJECTED;
    }
    public enum Status { PENDING, APPROVED, REJECTED, CANCELLED, FULL, EXPIRED, ENDED_BLOCK, ENDED_RESTRICTION }
}
