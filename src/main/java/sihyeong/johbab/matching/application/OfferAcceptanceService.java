package sihyeong.johbab.matching.application;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.domain.entity.Appointment;
import sihyeong.johbab.appointment.domain.entity.AppointmentMember;
import sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository;
import sihyeong.johbab.appointment.infrastructure.AppointmentRepository;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@Service
public class OfferAcceptanceService {
    public record Result(String offerId,String status,String appointmentId) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentMemberRepository members;
    private final MealOfferRepository offers;
    private final AppointmentRepository appointments;
    private final AppointmentMemberRepository participants;
    private final RecruitmentAccessPolicy access;
    private final IdempotencyExecutor idempotency;

    public OfferAcceptanceService(RecruitmentSafetyGate gate, RecruitmentMemberRepository members,
            MealOfferRepository offers, AppointmentRepository appointments, AppointmentMemberRepository participants,
            RecruitmentAccessPolicy access, IdempotencyExecutor idempotency) {
        this.gate=gate; this.members=members; this.offers=offers; this.appointments=appointments;
        this.participants=participants; this.access=access; this.idempotency=idempotency;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result accept(long actor,String key,long offerId) {
        gate.requireReady(actor,"ACCEPT_OFFER",key);
        long sender=offers.senderForRecipient(offerId,actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(sender==actor) throw new BizException(CommonErrorCode.STATE_CHANGED);
        members.findLocked(Math.min(actor,sender)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(Math.max(actor,sender)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        return idempotency.execute(actor,"ACCEPT_OFFER",key,IdempotencyExecutor.fingerprint(offerId),
            ()->acceptOnce(actor,sender,offerId), r->r.offerId()+"|"+r.status()+"|"+r.appointmentId(),
            value->{var parts=value.split("\\|",-1); return new Result(parts[0],parts[1],parts[2]);});
    }

    private Result acceptOnce(long actor,long sender,long offerId) {
        var offer=offers.findLocked(offerId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(offer.getRecipient().getId()!=actor || offer.getSender().getId()!=sender)
            throw new BizException(CommonErrorCode.NOT_FOUND);
        access.requireInteraction(actor,sender);
        var now=LocalDateTime.now(ZoneOffset.UTC);
        if(offer.getStatus()!=MealOffer.Status.PENDING || !offer.getMealStart().isAfter(now))
            throw new BizException(CommonErrorCode.STATE_CHANGED);
        if(!participants.findOverlaps(actor,offer.getMealStart(),offer.getMealEnd()).isEmpty()
                || !participants.findOverlaps(sender,offer.getMealStart(),offer.getMealEnd()).isEmpty())
            throw new BizException(CommonErrorCode.STATE_CHANGED);
        String auditor="member:"+actor;
        var appointment=appointments.save(Appointment.builder().createdById(auditor).offer(offer)
            .mealStart(offer.getMealStart()).mealEnd(offer.getMealEnd()).food(offer.getFood())
            .status(Appointment.Status.CONFIRMED).build());
        participants.save(AppointmentMember.builder().createdById(auditor).appointment(appointment).member(offer.getSender()).joinedAt(now).build());
        participants.save(AppointmentMember.builder().createdById(auditor).appointment(appointment).member(offer.getRecipient()).joinedAt(now).build());
        offer.recordUpdatedBy(auditor);
        offer.accept(now);
        return new Result(Long.toString(offerId),offer.getStatus().name(),appointment.getId().toString());
    }
}
