package sihyeong.johbab.appointment.domain.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Comment;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Check;
import sihyeong.johbab.common.domain.AuditableEntity;
import sihyeong.johbab.member.domain.entity.Member;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_APM_MEMBER`", indexes = {@Index(name = "ix_apm_member_1", columnList = "`APPOINTMENT_ID`, `LEFT_AT_DTM`"), @Index(name = "ix_apm_member_2", columnList = "`MEMBER_ID`, `LEFT_AT_DTM`, `APPOINTMENT_ID`")})
@Comment("약속 참여 이력")
@Check(name = "ck_appointment_member_time", constraints = "LEFT_AT_DTM is null or LEFT_AT_DTM >= JOINED_AT_DTM")
public class AppointmentMember extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`APPOINTMENT_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("약속 참여 이력 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`APPOINTMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("약속 식별자")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("회원 식별자")
    private Member member;

    @Column(name = "`JOINED_AT_DTM`", nullable = false)
    @Comment("약속 참여 확정 일시")
    private LocalDateTime joinedAt;

    @Column(name = "`LEFT_AT_DTM`")
    @Comment("약속 참여 취소 일시")
    private LocalDateTime leftAt;

    @Column(name = "`REPORT_BASIS_MEAL_START_DTM`")
    @Comment("참여 취소 당시 신고 기준 식사 시작 일시")
    private LocalDateTime reportBasisMealStart;
    @Column(name="`RESTRICTION_READ_BEFORE_DTM`") @Comment("제한에 따른 채팅 읽기 상한")
    private LocalDateTime restrictionReadBefore;
    @Column(name="`LEFT_MEAL_END_DTM`") @Comment("참여 취소 당시 식사 종료 시각")
    private LocalDateTime leftMealEnd;
    @Column(name="`LEFT_FOOD_NM`",length=200) @Comment("참여 취소 당시 음식")
    private String leftFood;
    public void cancelParticipationForTerms(LocalDateTime now) {
        if(leftAt!=null) throw new IllegalStateException("Participant already left");
        if(now.isBefore(joinedAt)) throw new IllegalStateException("Invalid cancellation time");
        leftAt=now;reportBasisMealStart=appointment.getMealStart();leftMealEnd=appointment.getMealEnd();leftFood=appointment.getFood();
    }
    public void cancelParticipationForRestriction(LocalDateTime now,LocalDateTime restrictionStart) {
        if(leftAt!=null) return;
        if(now.isBefore(joinedAt)) throw new IllegalStateException("종료 시각이 참여 시각보다 빠릅니다.");
        leftAt=now;reportBasisMealStart=appointment.getMealStart();leftMealEnd=appointment.getMealEnd();leftFood=appointment.getFood();restrictionReadBefore=restrictionStart;
    }
}
