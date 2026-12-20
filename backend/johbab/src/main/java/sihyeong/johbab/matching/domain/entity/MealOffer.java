package sihyeong.johbab.matching.domain.entity;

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
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.common.domain.AuditableEntity;
import sihyeong.johbab.member.domain.entity.Member;

@Getter
@SuperBuilder
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "`TB_MCH_OFFER`", indexes = {@Index(name = "ix_mch_offer_1", columnList = "`SENDER_MEMBER_ID`, `RECIPIENT_MEMBER_ID`, `OFFER_STATUS_CD`"), @Index(name = "ix_mch_offer_2", columnList = "`RECIPIENT_MEMBER_ID`, `OFFER_STATUS_CD`, `CREATED_AT_DTM`"), @Index(name = "ix_mch_offer_3", columnList = "`AREA_ID`"), @Index(name = "ix_mch_offer_4", columnList = "`OFFER_STATUS_CD`, `MEAL_START_DTM`")})
@Comment("개인 간 식사 제안")
@Check(name = "ck_offer_distinct_members", constraints = "SENDER_MEMBER_ID <> RECIPIENT_MEMBER_ID")
@Check(name = "ck_offer_meal_time", constraints = "MEAL_END_DTM > MEAL_START_DTM")
public class MealOffer extends AuditableEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "`OFFER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("식사 제안 식별자")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`SENDER_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("발신자 회원 식별자")
    private Member sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`RECIPIENT_MEMBER_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("수신자 회원 식별자")
    private Member recipient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "`AREA_ID`", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    @Comment("행정 지역 식별자")
    private Area area;

    @Column(name = "`MEAL_START_DTM`", nullable = false)
    @Comment("식사 시작 일시")
    private LocalDateTime mealStart;

    @Column(name = "`MEAL_END_DTM`", nullable = false)
    @Comment("식사 종료 일시")
    private LocalDateTime mealEnd;

    @Column(name = "`FOOD_NM`", nullable = false, length = 200)
    @Comment("식사 음식명")
    private String food;

    @Column(name = "`MEETING_PLACE_CN`", nullable = false, length = 500)
    @Comment("만남 장소")
    private String meetingPlace;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "`OFFER_STATUS_CD`", nullable = false, length = 20)
    @Comment("식사 제안 상태 코드")
    private Status status;

    @Column(name = "`PROCESSED_AT_DTM`")
    @Comment("응답 또는 처리 일시")
    private LocalDateTime processedAt;

    @Column(name="`ENDED_BY_MEMBER_ID`", columnDefinition="BIGINT UNSIGNED")
    @Comment("종료 조치 회원 식별자")
    private Long endedByMemberId;
    public void endForBlock(long blocker,LocalDateTime at) {
        if(status!=Status.PENDING) throw new IllegalStateException("Offer is not pending");
        status=Status.ENDED_BLOCK;processedAt=at;endedByMemberId=blocker;
    }
    public void endForRestriction(LocalDateTime at) {
        if(status!=Status.PENDING) throw new IllegalStateException("Offer is not pending");
        status=Status.ENDED_RESTRICTION;processedAt=at;endedByMemberId=null;
    }
    public void reject(LocalDateTime at) {
        if(status!=Status.PENDING) throw new IllegalStateException("Offer is not pending");
        status=Status.REJECTED; processedAt=at;
    }
    public void cancel(LocalDateTime at) {
        if(status!=Status.PENDING) throw new IllegalStateException("Offer is not pending");
        status=Status.CANCELLED; processedAt=at;
    }
    public void expire(LocalDateTime at) {
        if(status!=Status.PENDING || mealStart.isAfter(at)) throw new IllegalStateException("Offer is not due");
        status=Status.EXPIRED; processedAt=at;
    }
    public void accept(LocalDateTime at) {
        if(status!=Status.PENDING) throw new IllegalStateException("Offer is not pending");
        status=Status.ACCEPTED; processedAt=at;
    }
    public enum Status { PENDING, ACCEPTED, REJECTED, CANCELLED, EXPIRED, ENDED_BLOCK, ENDED_RESTRICTION }
}
