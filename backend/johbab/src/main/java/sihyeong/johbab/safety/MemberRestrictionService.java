package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
@Service
public class MemberRestrictionService {
    public record Result(String restrictionId,boolean active,boolean effectsPending) {}
    private final RecruitmentSafetyGate gate;private final RestrictionOperatorAuthorization authorization;
    private final RecruitmentMemberRepository members;private final MemberRestrictionRepository restrictions;
    private final ApplicationRepository applications;private final RevisionRepository revisions;private final MealOfferRepository offers;
    public MemberRestrictionService(RecruitmentSafetyGate gate,RestrictionOperatorAuthorization authorization,RecruitmentMemberRepository members,MemberRestrictionRepository restrictions,ApplicationRepository applications,RevisionRepository revisions,MealOfferRepository offers) {
        this.gate=gate;this.authorization=authorization;this.members=members;this.restrictions=restrictions;this.applications=applications;this.revisions=revisions;this.offers=offers;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result issue(long operator,long memberId,int days) {
        gate.requireReady(operator,"ISSUE_RESTRICTION","");authorization.requireAuthorized(operator);
        if(memberId<=0 || !Set.of(1,7,30).contains(days)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var member=members.findLocked(memberId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var pending=applications.pendingAffectedByRestriction(memberId);var snapshots=new ArrayList<RecruitmentRevision>();
        for(var application:pending) snapshots.add(revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(application.getRecruitment().getId()).orElseThrow(()->new BizException(CommonErrorCode.STATE_CHANGED)));
        var pendingOffers=offers.pendingAffectedByRestriction(memberId);
        var now=LocalDateTime.now(ZoneOffset.UTC);var restriction=restrictions.save(MemberRestriction.create(member,operator,now,days));
        for(int i=0;i<pending.size();i++){var a=pending.get(i);a.recordUpdatedBy("member:"+operator);a.endForRestriction(now,snapshots.get(i));}
        for(var offer:pendingOffers){offer.recordUpdatedBy("member:"+operator);offer.endForRestriction(now);}
        return new Result(restriction.getId().toString(),true,true);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result release(long operator,long id) {
        gate.requireReady(operator,"RELEASE_RESTRICTION","");authorization.requireAuthorized(operator);
        var initial=restrictions.findById(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(initial.getMemberId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var restriction=restrictions.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        restriction.release(operator,LocalDateTime.now(ZoneOffset.UTC));
        return new Result(restriction.getId().toString(),false,restriction.isEffectsPending());
    }
}
