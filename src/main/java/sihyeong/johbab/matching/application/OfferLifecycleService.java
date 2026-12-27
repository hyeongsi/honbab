package sihyeong.johbab.matching.application;

import java.time.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.recruitment.api.RecruitmentController.MealTerms;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@Service
public class OfferLifecycleService {
    public record Result(String offerId,String status) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentMemberRepository members;
    private final RecruitmentAreaRepository areas;
    private final MealOfferRepository offers;
    private final RecruitmentAccessPolicy access;
    private final IdempotencyExecutor idempotency;
    public OfferLifecycleService(RecruitmentSafetyGate gate,RecruitmentMemberRepository members,
            RecruitmentAreaRepository areas,MealOfferRepository offers,RecruitmentAccessPolicy access,IdempotencyExecutor idempotency) {
        this.gate=gate;this.members=members;this.areas=areas;this.offers=offers;this.access=access;this.idempotency=idempotency;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result create(long actor,String key,long recipient,long areaId,MealTerms terms,String meetingPlace) {
        gate.requireReady(actor,"CREATE_OFFER",key);
        if(actor<=0 || recipient<=0 || actor==recipient || areaId<=0 || terms==null || terms.startAt()==null
                || terms.endAt()==null || terms.food()==null || terms.food().isBlank() || terms.food().length()>200
                || meetingPlace==null || meetingPlace.isBlank() || meetingPlace.length()>500)
            throw new BizException(CommonErrorCode.BAD_REQUEST);
        lockPair(actor,recipient);
        return idempotency.execute(actor,"CREATE_OFFER",key,IdempotencyExecutor.fingerprint(recipient,areaId,terms.startAt(),terms.endAt(),terms.food(),meetingPlace),
            ()->createOnce(actor,recipient,areaId,terms,meetingPlace),r->r.offerId()+"|"+r.status(),value->decode(value));
    }

    private Result createOnce(long actor,long recipient,long areaId,MealTerms terms,String meetingPlace) {
        var start=terms.startAt().toInstant();var end=terms.endAt().toInstant();var now=LocalDateTime.now(ZoneOffset.UTC);
        if(!end.isAfter(start) || !start.isAfter(now.toInstant(ZoneOffset.UTC))) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var sender=members.findById(actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var target=members.findById(recipient).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        access.requireInteraction(actor,recipient);
        access.requireSelectedArea(actor,areaId);
        if(!target.isDiscoveryEnabled()) throw new BizException(CommonErrorCode.NOT_FOUND);
        var area=areas.findById(areaId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        List<MealOffer> pending=offers.pendingBetween(actor,recipient);
        for(var offer:pending) {
            if(!offer.getMealStart().isAfter(now)) {offer.recordUpdatedBy("system:offer-expiry");offer.expire(now);}
            else throw new BizException(CommonErrorCode.STATE_CHANGED);
        }
        if(offers.rejectedSince(actor,recipient,now.minusDays(3))) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var offer=offers.save(MealOffer.builder().createdById("member:"+actor).sender(sender).recipient(target).area(area)
            .mealStart(LocalDateTime.ofInstant(start,ZoneOffset.UTC)).mealEnd(LocalDateTime.ofInstant(end,ZoneOffset.UTC))
            .food(terms.food().trim()).meetingPlace(meetingPlace.trim()).status(MealOffer.Status.PENDING).build());
        return new Result(offer.getId().toString(),offer.getStatus().name());
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result cancel(long actor,String key,long id) {
        gate.requireReady(actor,"CANCEL_OFFER",key);
        long recipient=offers.recipientForSender(id,actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        lockPair(actor,recipient);
        return idempotency.execute(actor,"CANCEL_OFFER",key,IdempotencyExecutor.fingerprint(id),()-> {
            var offer=offers.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
            if(offer.getSender().getId()!=actor || offer.getRecipient().getId()!=recipient)
                throw new BizException(CommonErrorCode.NOT_FOUND);
            var now=LocalDateTime.now(ZoneOffset.UTC);
            if(offer.getStatus()!=MealOffer.Status.PENDING || !offer.getMealStart().isAfter(now))
                throw new BizException(CommonErrorCode.STATE_CHANGED);
            offer.recordUpdatedBy("member:"+actor);offer.cancel(now);
            return new Result(Long.toString(id),offer.getStatus().name());
        },r->r.offerId()+"|"+r.status(),value->decode(value));
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result reject(long actor,String key,long id) {
        gate.requireReady(actor,"REJECT_OFFER",key);
        long sender=offers.senderForRecipient(id,actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        lockPair(actor,sender);
        return idempotency.execute(actor,"REJECT_OFFER",key,IdempotencyExecutor.fingerprint(id),()->{
            var offer=offers.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
            if(offer.getRecipient().getId()!=actor || offer.getSender().getId()!=sender)
                throw new BizException(CommonErrorCode.NOT_FOUND);
            var now=LocalDateTime.now(ZoneOffset.UTC);
            if(offer.getStatus()!=MealOffer.Status.PENDING || !offer.getMealStart().isAfter(now))
                throw new BizException(CommonErrorCode.STATE_CHANGED);
            offer.recordUpdatedBy("member:"+actor);offer.reject(now);
            return new Result(Long.toString(id),offer.getStatus().name());
        },r->r.offerId()+"|"+r.status(),value->decode(value));
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public boolean expireOne(long id,LocalDateTime now) {
        long sender=offers.senderId(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        long recipient=offers.recipientId(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        gate.requireReady(sender,"EXPIRE_OFFER","");
        lockPair(sender,recipient);
        var offer=offers.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(offer.getSender().getId()!=sender || offer.getRecipient().getId()!=recipient)
            throw new BizException(CommonErrorCode.STATE_CHANGED);
        if(offer.getStatus()!=MealOffer.Status.PENDING || offer.getMealStart().isAfter(now)) return false;
        offer.recordUpdatedBy("system:offer-expiry");offer.expire(now);return true;
    }

    private void lockPair(long a,long b) {
        members.findLocked(Math.min(a,b)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(Math.max(a,b)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
    }
    private static Result decode(String value){var parts=value.split("\\|",-1);return new Result(parts[0],parts[1]);}
}
