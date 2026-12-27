package sihyeong.johbab.appointment.application;

import java.time.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.notification.*;
import sihyeong.johbab.recruitment.application.*;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@Service
public class OfferAppointmentChangeService {
    public record Result(String changeId,String state) {}
    public record LookupResult(String status,String changeId,String state) {}
    public record Terms(String startAt,String endAt,String food) {}
    public record Detail(String changeId,String appointmentId,String state,Terms baseTerms,Terms proposedTerms,String deadlineAt,boolean proposer) {}
    private final RecruitmentSafetyGate gate; private final RecruitmentMemberRepository members; private final AppointmentRepository appointments;
    private final AppointmentMemberRepository participants; private final OfferAppointmentChangeRepository changes;
    private final RecruitmentAccessPolicy access; private final IdempotencyExecutor idempotency; private final UserNotificationService notifications;
    public OfferAppointmentChangeService(RecruitmentSafetyGate gate,RecruitmentMemberRepository members,AppointmentRepository appointments,
            AppointmentMemberRepository participants,OfferAppointmentChangeRepository changes,RecruitmentAccessPolicy access,IdempotencyExecutor idempotency,UserNotificationService notifications) {
        this.gate=gate;this.members=members;this.appointments=appointments;this.participants=participants;this.changes=changes;this.access=access;this.idempotency=idempotency;this.notifications=notifications;
    }
    private record Pair(Appointment appointment,long first,long second) { long other(long actor){return first==actor?second:first;} }
    private Pair lockPair(long appointmentId) {
        if(appointmentId<=0)throw new BizException(CommonErrorCode.BAD_REQUEST);
        List<Long> ids=participants.memberIds(appointmentId);
        if(ids.size()!=2 || ids.get(0).equals(ids.get(1)))throw new BizException(CommonErrorCode.NOT_FOUND);
        members.findLocked(ids.get(0)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(ids.get(1)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var appointment=appointments.findLocked(appointmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(appointment.getOffer()==null)throw new BizException(CommonErrorCode.NOT_FOUND);
        return new Pair(appointment,ids.get(0),ids.get(1));
    }
    private void requirePair(Pair pair,long actor) {
        if(actor!=pair.first && actor!=pair.second)throw new BizException(CommonErrorCode.NOT_FOUND);
        if(pair.appointment.getStatus()!=Appointment.Status.CONFIRMED || participants.findActiveLocked(pair.appointment.getId(),pair.first).isEmpty() || participants.findActiveLocked(pair.appointment.getId(),pair.second).isEmpty())throw new BizException(CommonErrorCode.STATE_CHANGED);
        access.requireInteraction(actor,pair.other(actor));
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public LookupResult proposalResult(long actor,String key,long appointmentId,OffsetDateTime start,OffsetDateTime end,String food,OffsetDateTime deadline) {
        gate.requireReady(actor,"READ_OFFER_APPOINTMENT_CHANGE_RESULT","");
        if(start==null || end==null || food==null || food.isBlank() || food.length()>200)throw new BizException(CommonErrorCode.BAD_REQUEST);
        var pair=lockPair(appointmentId);requirePair(pair,actor);
        return lookup(actor,"PROPOSE_OFFER_APPOINTMENT_CHANGE",key,IdempotencyExecutor.fingerprint(appointmentId,start,end,food,deadline),appointmentId);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public LookupResult responseResult(long actor,String key,long appointmentId,long changeId,String decision) {
        gate.requireReady(actor,"READ_OFFER_APPOINTMENT_CHANGE_RESULT","");
        if(!"AGREE".equals(decision) && !"REJECT".equals(decision))throw new BizException(CommonErrorCode.BAD_REQUEST);
        var pair=lockPair(appointmentId);requirePair(pair,actor);
        var c=changes.findLocked(changeId,appointmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(c.getResponder().getId()!=actor)throw new BizException(CommonErrorCode.NOT_FOUND);
        return lookup(actor,"RESPOND_OFFER_APPOINTMENT_CHANGE",key,IdempotencyExecutor.fingerprint(appointmentId,changeId,decision),appointmentId);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public LookupResult withdrawalResult(long actor,String key,long appointmentId,long changeId) {
        gate.requireReady(actor,"READ_OFFER_APPOINTMENT_CHANGE_RESULT","");
        var pair=lockPair(appointmentId);requirePair(pair,actor);
        var c=changes.findLocked(changeId,appointmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(c.getProposer().getId()!=actor)throw new BizException(CommonErrorCode.NOT_FOUND);
        return lookup(actor,"WITHDRAW_OFFER_APPOINTMENT_CHANGE",key,IdempotencyExecutor.fingerprint(appointmentId,changeId),appointmentId);
    }
    private LookupResult lookup(long actor,String operation,String key,String fingerprint,long appointmentId) {
        var record=idempotency.lookup(actor,operation,key,fingerprint);
        if(record.isEmpty())return new LookupResult("UNKNOWN",null,null);
        Result result;
        try {result=decode(record.get());} catch(RuntimeException ex){throw new IllegalStateException("Invalid stored change result",ex);}
        var c=changes.findById(Long.parseLong(result.changeId())).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(c.getAppointment().getId()!=appointmentId || (c.getProposer().getId()!=actor && c.getResponder().getId()!=actor))throw new BizException(CommonErrorCode.NOT_FOUND);
        return new LookupResult("CONFIRMED",result.changeId(),result.state());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result propose(long actor,String key,long appointmentId,OffsetDateTime start,OffsetDateTime end,String food,OffsetDateTime requestedDeadline) {
        gate.requireReady(actor,"PROPOSE_OFFER_APPOINTMENT_CHANGE",key);
        if(start==null || end==null || food==null || food.isBlank() || food.length()>200)throw new BizException(CommonErrorCode.BAD_REQUEST);
        var pair=lockPair(appointmentId);requirePair(pair,actor);
        return idempotency.execute(actor,"PROPOSE_OFFER_APPOINTMENT_CHANGE",key,IdempotencyExecutor.fingerprint(appointmentId,start,end,food,requestedDeadline),()->{
            var now=now();var a=pair.appointment;
            var newStart=utc(start);var newEnd=utc(end);
            var deadline=ChangeDeadlinePolicy.deadline(a.getMealStart(),newStart,newEnd,requestedDeadline==null?null:utc(requestedDeadline),now);
            var pending=changes.pending(appointmentId);
            if(pending.size()>1)throw new BizException(CommonErrorCode.STATE_CHANGED);
            if(!pending.isEmpty()) {
                var old=pending.getFirst();
                if(now.isBefore(old.getDeadline()))throw new BizException(CommonErrorCode.STATE_CHANGED);
                old.finish(OfferAppointmentChange.Status.EXPIRED,now);notifyResult(old,pair);
                changes.flush();
            }
            var c=changes.save(new OfferAppointmentChange(a,members.getReferenceById(actor),members.getReferenceById(pair.other(actor)),newStart,newEnd,food.trim(),deadline,now));
            notifications.record(actor,"offer-change:"+c.getId()+":proposed",UserNotification.Kind.OFFER_CHANGE_PROPOSED,c.getId());
            notifications.record(pair.other(actor),"offer-change:"+c.getId()+":proposed",UserNotification.Kind.OFFER_CHANGE_PROPOSED,c.getId());
            return result(c);
        },OfferAppointmentChangeService::encode,OfferAppointmentChangeService::decode);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result respond(long actor,String key,long appointmentId,long changeId,String decision) {
        gate.requireReady(actor,"RESPOND_OFFER_APPOINTMENT_CHANGE",key);
        if(!"AGREE".equals(decision) && !"REJECT".equals(decision))throw new BizException(CommonErrorCode.BAD_REQUEST);
        var pair=lockPair(appointmentId);requirePair(pair,actor);
        return idempotency.execute(actor,"RESPOND_OFFER_APPOINTMENT_CHANGE",key,IdempotencyExecutor.fingerprint(appointmentId,changeId,decision),()->{
            var c=changes.findLocked(changeId,appointmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
            if(c.getResponder().getId()!=actor)throw new BizException(CommonErrorCode.NOT_FOUND);
            var now=now();if(c.getStatus()!=OfferAppointmentChange.Status.PENDING || !now.isBefore(c.getDeadline()))throw new BizException(CommonErrorCode.STATE_CHANGED);
            var a=pair.appointment;
            if(!a.getMealStart().equals(c.getBaseStart()) || !a.getMealEnd().equals(c.getBaseEnd()) || !a.getFood().equals(c.getBaseFood()))throw new BizException(CommonErrorCode.STATE_CHANGED);
            if("AGREE".equals(decision)) {
                if(!participants.conflictsExcept(pair.first,appointmentId,c.getProposedStart(),c.getProposedEnd()).isEmpty() || !participants.conflictsExcept(pair.second,appointmentId,c.getProposedStart(),c.getProposedEnd()).isEmpty())throw new BizException(CommonErrorCode.STATE_CHANGED);
                a.recordUpdatedBy("member:"+actor);a.updateTerms(c.getProposedStart(),c.getProposedEnd(),c.getProposedFood());c.finish(OfferAppointmentChange.Status.APPLIED,now);
            } else c.finish(OfferAppointmentChange.Status.REJECTED,now);
            notifyResult(c,pair);return result(c);
        },OfferAppointmentChangeService::encode,OfferAppointmentChangeService::decode);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result withdraw(long actor,String key,long appointmentId,long changeId) {
        gate.requireReady(actor,"WITHDRAW_OFFER_APPOINTMENT_CHANGE",key);
        var pair=lockPair(appointmentId);requirePair(pair,actor);
        return idempotency.execute(actor,"WITHDRAW_OFFER_APPOINTMENT_CHANGE",key,IdempotencyExecutor.fingerprint(appointmentId,changeId),()->{
            var c=changes.findLocked(changeId,appointmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
            if(c.getProposer().getId()!=actor)throw new BizException(CommonErrorCode.NOT_FOUND);
            var now=now();if(c.getStatus()!=OfferAppointmentChange.Status.PENDING || !now.isBefore(c.getDeadline()))throw new BizException(CommonErrorCode.STATE_CHANGED);
            c.finish(OfferAppointmentChange.Status.WITHDRAWN,now);
            notifications.record(pair.other(actor),"offer-change:"+changeId+":withdrawn",UserNotification.Kind.OFFER_CHANGE_WITHDRAWN,changeId);return result(c);
        },OfferAppointmentChangeService::encode,OfferAppointmentChangeService::decode);
    }
    @Transactional(readOnly=true)
    public Detail detail(long actor,long appointmentId,long changeId) {
        gate.requireReady(actor,"READ_OFFER_APPOINTMENT_CHANGE","");
        if(!participants.ownsActiveAppointment(actor,appointmentId))throw new BizException(CommonErrorCode.NOT_FOUND);
        var c=changes.findById(changeId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(c.getAppointment().getId()!=appointmentId || (c.getProposer().getId()!=actor && c.getResponder().getId()!=actor))throw new BizException(CommonErrorCode.NOT_FOUND);
        access.requireInteraction(actor,c.getProposer().getId()==actor?c.getResponder().getId():c.getProposer().getId());
        return new Detail(c.getId().toString(),Long.toString(appointmentId),c.getStatus().name(),terms(c.getBaseStart(),c.getBaseEnd(),c.getBaseFood()),terms(c.getProposedStart(),c.getProposedEnd(),c.getProposedFood()),c.getDeadline().atOffset(ZoneOffset.UTC).toString(),c.getProposer().getId()==actor);
    }
    @Transactional(readOnly=true)
    public Detail detailForNotification(long actor,long changeId) {
        gate.requireReady(actor,"READ_OFFER_APPOINTMENT_CHANGE","");
        long appointmentId=changes.appointmentId(changeId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        return detail(actor,appointmentId,changeId);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void expire(long changeId) {
        long appointmentId=changes.appointmentId(changeId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var pair=lockPair(appointmentId);gate.requireReady(pair.first,"EXPIRE_OFFER_APPOINTMENT_CHANGE","");
        var c=changes.findLocked(changeId,appointmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var now=now();if(c.getStatus()!=OfferAppointmentChange.Status.PENDING || now.isBefore(c.getDeadline()))return;
        c.finish(OfferAppointmentChange.Status.EXPIRED,now);notifyResult(c,pair);
    }
    private void notifyResult(OfferAppointmentChange c,Pair p) {String key="offer-change:"+c.getId()+":result";notifications.record(p.first,key,UserNotification.Kind.OFFER_CHANGE_RESULT,c.getId());notifications.record(p.second,key,UserNotification.Kind.OFFER_CHANGE_RESULT,c.getId());}
    private static Terms terms(LocalDateTime start,LocalDateTime end,String food){return new Terms(start.atOffset(ZoneOffset.UTC).toString(),end.atOffset(ZoneOffset.UTC).toString(),food);}
    private static LocalDateTime utc(OffsetDateTime d){return LocalDateTime.ofInstant(d.toInstant(),ZoneOffset.UTC);} private static LocalDateTime now(){return LocalDateTime.now(ZoneOffset.UTC);}
    private static Result result(OfferAppointmentChange c){return new Result(c.getId().toString(),c.getStatus().name());} private static String encode(Result r){return r.changeId()+"|"+r.state();}
    private static Result decode(String value){var p=value.split("\\|",-1);return new Result(p[0],p[1]);}
}
