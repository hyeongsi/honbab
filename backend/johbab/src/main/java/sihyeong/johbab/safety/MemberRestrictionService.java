package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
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
    public record Unresolved(String restrictionId,String cancellationStatus,int failures,LocalDateTime nextAttemptAt) {}
    public record UnresolvedPage(java.util.List<Unresolved> items,String nextCursor) {}
    @Transactional(readOnly=true)
    public UnresolvedPage unresolved(long operator,Long afterId,int limit) {
        gate.requireReady(operator,"VIEW_RESTRICTION_RECOVERY",""); authorization.requireAuthorized(operator);
        if(limit<1 || limit>100 || (afterId!=null && afterId<=0)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var rows=restrictions.findUnresolved(java.util.List.of(MemberRestriction.CancellationStatus.PENDING,MemberRestriction.CancellationStatus.REVIEW,MemberRestriction.CancellationStatus.APPEAL_REVIEW),afterId,org.springframework.data.domain.PageRequest.of(0,limit+1));
        boolean more=rows.size()>limit;
        var visible=rows.subList(0,Math.min(limit,rows.size()));
        return new UnresolvedPage(visible.stream().map(r->new Unresolved(r.getId().toString(),r.getCancellationStatus().name(),r.getCancellationFailures(),r.getCancellationNextAt())).toList(),more?visible.get(visible.size()-1).getId().toString():null);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void retry(long operator,long id) {
        gate.requireReady(operator,"RETRY_RESTRICTION_RECOVERY",""); authorization.requireAuthorized(operator);
        long memberId=restrictions.findMemberId(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(memberId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var restriction=restrictions.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(!restriction.isActive() || restriction.getCancellationStatus()!=MemberRestriction.CancellationStatus.REVIEW) throw new BizException(CommonErrorCode.STATE_CHANGED);
        restriction.retryCancellation(LocalDateTime.now(ZoneOffset.UTC));
        events.publishEvent(new RestrictionCancellationCoordinator.RestrictionIssued(id));
    }
    private final RecruitmentSafetyGate gate;private final RestrictionOperatorAuthorization authorization;
    private final RecruitmentMemberRepository members;private final MemberRestrictionRepository restrictions;
    private final ApplicationRepository applications;private final RevisionRepository revisions;private final MealOfferRepository offers;private final ApplicationEventPublisher events;
    public MemberRestrictionService(RecruitmentSafetyGate gate,RestrictionOperatorAuthorization authorization,RecruitmentMemberRepository members,MemberRestrictionRepository restrictions,ApplicationRepository applications,RevisionRepository revisions,MealOfferRepository offers,ApplicationEventPublisher events) {
        this.gate=gate;this.authorization=authorization;this.members=members;this.restrictions=restrictions;this.applications=applications;this.revisions=revisions;this.offers=offers;this.events=events;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result issue(long operator,long memberId,int days) {
        gate.requireReady(operator,"ISSUE_RESTRICTION","");authorization.requireAuthorized(operator);
        if(memberId<=0 || !Set.of(1,7,30).contains(days)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var member=members.findLocked(memberId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        var restriction=restrictions.save(MemberRestriction.create(member,operator,now,days));
        events.publishEvent(new RestrictionCancellationCoordinator.RestrictionIssued(restriction.getId()));
        return new Result(restriction.getId().toString(),true,true);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result release(long operator,long id) {
        gate.requireReady(operator,"RELEASE_RESTRICTION","");authorization.requireAuthorized(operator);
        long memberId=restrictions.findMemberId(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(memberId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var restriction=restrictions.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        restriction.release(operator,LocalDateTime.now(ZoneOffset.UTC));
        return new Result(restriction.getId().toString(),false,restriction.isEffectsPending());
    }
}
