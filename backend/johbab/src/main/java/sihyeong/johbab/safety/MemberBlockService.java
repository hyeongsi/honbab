package sihyeong.johbab.safety;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;

@Service
public class MemberBlockService {
    public record BlockResult(String memberId,boolean active) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentAccessPolicy access;
    private final RecruitmentMemberRepository members;
    private final MemberBlockRepository blocks;
    private final ApplicationRepository applications;
    private final RevisionRepository revisions;
    private final AppointmentMemberRepository participants;
    private final MealOfferRepository offers;
    public MemberBlockService(RecruitmentSafetyGate gate,RecruitmentAccessPolicy access,RecruitmentMemberRepository members,MemberBlockRepository blocks,ApplicationRepository applications,RevisionRepository revisions,AppointmentMemberRepository participants,MealOfferRepository offers) {
        this.gate=gate;this.access=access;this.members=members;this.blocks=blocks;this.applications=applications;this.revisions=revisions;this.participants=participants;this.offers=offers;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public BlockResult block(long actor,long target,boolean groupImpactAcknowledged) {
        gate.requireReady(actor,"BLOCK_MEMBER","");
        if(actor<=0 || target<=0 || actor==target) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var first=members.findLocked(Math.min(actor,target)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var second=members.findLocked(Math.max(actor,target)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var self=actor<target?first:second;var other=actor<target?second:first;
        access.requireActive(actor);
        var existing=blocks.findByBlockerIdAndBlockedId(actor,target);
        if(existing.isPresent() && existing.get().isActive()) return new BlockResult(Long.toString(target),true);
        if(participants.sharesActiveGroup(actor,target) && !groupImpactAcknowledged) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var pending=applications.pendingBetween(actor,target);
        var snapshots=new java.util.ArrayList<sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision>();
        for(var application:pending) snapshots.add(revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(application.getRecruitment().getId()).orElseThrow(()->new BizException(CommonErrorCode.STATE_CHANGED)));
        var pendingOffers=offers.pendingBetween(actor,target);
        if(existing.isPresent()) existing.get().activate(); else blocks.save(new MemberBlock(self,other,true));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        for(int i=0;i<pending.size();i++) {
            var application=pending.get(i);
            application.recordUpdatedBy("member:"+actor); application.endForBlock(actor,now,snapshots.get(i));
        }
        for(var offer:pendingOffers) {offer.recordUpdatedBy("member:"+actor);offer.endForBlock(actor,now);}
        return new BlockResult(Long.toString(target),true);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public BlockResult unblock(long actor,long target) {
        gate.requireReady(actor,"UNBLOCK_MEMBER","");
        if(actor<=0 || target<=0 || actor==target) throw new BizException(CommonErrorCode.BAD_REQUEST);
        members.findLocked(Math.min(actor,target)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(Math.max(actor,target)).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        access.requireActive(actor);
        blocks.findByBlockerIdAndBlockedId(actor,target).ifPresent(MemberBlock::deactivate);
        return new BlockResult(Long.toString(target),false);
    }
}
