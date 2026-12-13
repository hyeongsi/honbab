package sihyeong.johbab.recruitment.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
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

    public enum Status { PENDING, APPROVED, REJECTED, CANCELLED, FULL, EXPIRED }
}
