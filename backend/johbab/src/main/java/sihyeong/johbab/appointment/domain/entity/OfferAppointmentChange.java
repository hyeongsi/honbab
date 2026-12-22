package sihyeong.johbab.appointment.domain.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Comment;
import sihyeong.johbab.member.domain.entity.Member;

@Entity
@Table(name="`TB_APM_OFFER_CHANGE`", indexes=@Index(name="ix_offer_change_due",columnList="`STATUS_CD`, `DEADLINE_DTM`, `CHANGE_ID`"))
@Comment("직접 제안 약속의 조건 변경")
@org.hibernate.annotations.Check(name="ck_offer_change_parties",constraints="PROPOSER_ID <> RESPONDER_ID")
@org.hibernate.annotations.Check(name="ck_offer_change_period",constraints="PROPOSED_END_DTM > PROPOSED_START_DTM")
public class OfferAppointmentChange {
    public enum Status { PENDING, APPLIED, REJECTED, EXPIRED, WITHDRAWN }
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="`CHANGE_ID`",columnDefinition="BIGINT UNSIGNED") @Comment("변경 식별자") private Long id;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="`APPOINTMENT_ID`",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("약속") private Appointment appointment;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="`PROPOSER_ID`",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("제안자") private Member proposer;
    @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="`RESPONDER_ID`",nullable=false,columnDefinition="BIGINT UNSIGNED") @Comment("응답자") private Member responder;
    @Column(name="`BASE_START_DTM`",nullable=false) @Comment("기존 시작") private LocalDateTime baseStart;
    @Column(name="`BASE_END_DTM`",nullable=false) @Comment("기존 종료") private LocalDateTime baseEnd;
    @Column(name="`BASE_FOOD_NM`",nullable=false,length=200) @Comment("기존 음식") private String baseFood;
    @Column(name="`PROPOSED_START_DTM`",nullable=false) @Comment("변경 시작") private LocalDateTime proposedStart;
    @Column(name="`PROPOSED_END_DTM`",nullable=false) @Comment("변경 종료") private LocalDateTime proposedEnd;
    @Column(name="`PROPOSED_FOOD_NM`",nullable=false,length=200) @Comment("변경 음식") private String proposedFood;
    @Column(name="`DEADLINE_DTM`",nullable=false) @Comment("응답 기한") private LocalDateTime deadline;
    @Enumerated(EnumType.STRING) @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR) @Column(name="`STATUS_CD`",nullable=false,length=20) @Comment("변경 상태") private Status status;
    @Column(name="`CREATED_AT_DTM`",nullable=false) @Comment("제안 시각") private LocalDateTime createdAt;
    @Column(name="`FINISHED_AT_DTM`") @Comment("종료 시각") private LocalDateTime finishedAt;
    protected OfferAppointmentChange() {}
    public OfferAppointmentChange(Appointment appointment,Member proposer,Member responder,LocalDateTime start,LocalDateTime end,String food,LocalDateTime deadline,LocalDateTime now) {
        this.appointment=appointment;this.proposer=proposer;this.responder=responder;this.baseStart=appointment.getMealStart();this.baseEnd=appointment.getMealEnd();this.baseFood=appointment.getFood();
        this.proposedStart=start;this.proposedEnd=end;this.proposedFood=food;this.deadline=deadline;this.createdAt=now;this.status=Status.PENDING;
    }
    public Long getId(){return id;} public Appointment getAppointment(){return appointment;} public Member getProposer(){return proposer;} public Member getResponder(){return responder;}
    public LocalDateTime getBaseStart(){return baseStart;} public LocalDateTime getBaseEnd(){return baseEnd;} public String getBaseFood(){return baseFood;}
    public LocalDateTime getProposedStart(){return proposedStart;} public LocalDateTime getProposedEnd(){return proposedEnd;} public String getProposedFood(){return proposedFood;}
    public LocalDateTime getDeadline(){return deadline;} public Status getStatus(){return status;}
    public void finish(Status status,LocalDateTime now){if(this.status!=Status.PENDING || status==Status.PENDING)throw new IllegalStateException();this.status=status;this.finishedAt=now;}
}
