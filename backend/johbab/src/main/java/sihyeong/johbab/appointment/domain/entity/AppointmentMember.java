package sihyeong.johbab.appointment.domain.entity;

import jakarta.persistence.*;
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
@Check(name = "ck_appointment_member_time", constraints = "LEFT_AT_DTM is null or LEFT_AT_DTM >= JOINED_AT_DTM")
public class AppointmentMember extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`APPOINTMENT_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`APPOINTMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Appointment appointment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Member member;

    @Column(name = "`JOINED_AT_DTM`", nullable = false)
    private LocalDateTime joinedAt;

    @Column(name = "`LEFT_AT_DTM`")
    private LocalDateTime leftAt;

    @Column(name = "`REPORT_BASIS_MEAL_START_DTM`")
    private LocalDateTime reportBasisMealStart;
}
