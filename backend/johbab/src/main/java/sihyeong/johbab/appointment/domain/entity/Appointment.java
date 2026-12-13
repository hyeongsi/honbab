package sihyeong.johbab.appointment.domain.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Check;
import sihyeong.johbab.common.domain.AuditableEntity;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_APM_APPOINTMENT`")
@Check(name = "ck_appointment_meal_time", constraints = "MEAL_END_DTM > MEAL_START_DTM")
@Check(name = "ck_appointment_source", constraints = "(RECRUITMENT_ID is null and OFFER_ID is not null) or (RECRUITMENT_ID is not null and OFFER_ID is null)")
public class Appointment extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`APPOINTMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "`RECRUITMENT_ID`", nullable = true, unique = true, columnDefinition = "BIGINT UNSIGNED")
    private Recruitment recruitment;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "`OFFER_ID`", nullable = true, unique = true, columnDefinition = "BIGINT UNSIGNED")
    private MealOffer offer;

    @Column(name = "`MEAL_START_DTM`", nullable = false)
    private LocalDateTime mealStart;

    @Column(name = "`MEAL_END_DTM`", nullable = false)
    private LocalDateTime mealEnd;

    @Column(name = "`FOOD_NM`", nullable = false, length = 200)
    private String food;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`APPOINTMENT_STATUS_CD`", nullable = false, length = 20)
    private Status status;

    public enum Status { CONFIRMED, CANCELLED }
}
