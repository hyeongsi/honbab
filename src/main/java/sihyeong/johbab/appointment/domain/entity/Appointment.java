package sihyeong.johbab.appointment.domain.entity;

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
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_APM_APPOINTMENT`")
@Comment("식사 약속")
@Check(name = "ck_appointment_meal_time", constraints = "MEAL_END_DTM > MEAL_START_DTM")
@Check(name = "ck_appointment_source", constraints = "(RECRUITMENT_ID is null and OFFER_ID is not null) or (RECRUITMENT_ID is not null and OFFER_ID is null)")
public class Appointment extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`APPOINTMENT_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("약속 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "`RECRUITMENT_ID`", nullable = true, unique = true, columnDefinition = "BIGINT UNSIGNED")
    @Comment("모집 식별자")
    private Recruitment recruitment;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "`OFFER_ID`", nullable = true, unique = true, columnDefinition = "BIGINT UNSIGNED")
    @Comment("식사 제안 식별자")
    private MealOffer offer;

    @Column(name = "`MEAL_START_DTM`", nullable = false)
    @Comment("식사 시작 일시")
    private LocalDateTime mealStart;

    @Column(name = "`MEAL_END_DTM`", nullable = false)
    @Comment("식사 종료 일시")
    private LocalDateTime mealEnd;

    @Column(name = "`FOOD_NM`", nullable = false, length = 200)
    @Comment("식사 음식명")
    private String food;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`APPOINTMENT_STATUS_CD`", nullable = false, length = 20)
    @Comment("약속 상태 코드")
    private Status status;

    @Column(name="`CANCELLED_AT_DTM`") @Comment("약속 취소 일시")
    private LocalDateTime cancelledAt;
    public void cancelForRestriction(LocalDateTime now) { if(status==Status.CONFIRMED) {status=Status.CANCELLED;cancelledAt=now;} }

    public void updateTerms(LocalDateTime start,LocalDateTime end,String food) {
        if(status!=Status.CONFIRMED || start==null || end==null || !end.isAfter(start) || food==null || food.isBlank())
            throw new IllegalStateException("Invalid appointment terms");
        this.mealStart=start;this.mealEnd=end;this.food=food;
    }
    public enum Status { CONFIRMED, CANCELLED }
}
