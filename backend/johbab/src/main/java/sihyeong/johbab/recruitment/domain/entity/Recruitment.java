package sihyeong.johbab.recruitment.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Check;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.common.domain.AuditableEntity;
import sihyeong.johbab.member.domain.entity.Member;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_RCT_RECRUITMENT`", indexes = {@Index(name = "ix_rct_recruitment_1", columnList = "`AREA_ID`, `RECRUITMENT_STATUS_CD`, `RECRUITMENT_ID`"), @Index(name = "ix_rct_recruitment_2", columnList = "`AUTHOR_MEMBER_ID`, `RECRUITMENT_ID`")})
@Check(name = "ck_recruitment_capacity", constraints = "PARTICIPANT_CAPACITY_CNT between 2 and 4")
public class Recruitment extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`RECRUITMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`AUTHOR_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Member author;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Area area;

    @Column(name = "`RECRUITMENT_TITLE_NM`", nullable = false, length = 200)
    private String title;

    @Column(name = "`RECRUITMENT_DESCRIPTION_CN`", columnDefinition = "TEXT")
    private String description;

    @Column(name = "`MEETING_PLACE_CN`", length = 500)
    private String meetingPlace;

    @Column(name = "`PARTICIPANT_CAPACITY_CNT`", nullable = false, columnDefinition = "TINYINT UNSIGNED")
    private int participantCapacity;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`RECRUITMENT_STATUS_CD`", nullable = false, length = 20)
    private Status status;

    @Column(name = "`CANCELLATION_REASON_CN`", length = 1000)
    private String cancellationReason;

    public enum Status { OPEN, CLOSED, CANCELLED }
}
