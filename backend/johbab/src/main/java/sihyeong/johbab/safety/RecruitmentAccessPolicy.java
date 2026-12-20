package sihyeong.johbab.safety;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
@Service
public class RecruitmentAccessPolicy {
    private final MemberBlockRepository blocks;
    private final MemberRestrictionRepository restrictions;
    private final sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberAreaRepository areas;
    public RecruitmentAccessPolicy(MemberBlockRepository blocks, MemberRestrictionRepository restrictions, sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberAreaRepository areas) {this.blocks=blocks;this.restrictions=restrictions;this.areas=areas;}
    public void requireSelectedArea(long member,long area) {
        if(areas.existsByMemberIdAndAreaIdAndPrimaryAreaFalse(member,area)) return;
        if(areas.existsByMemberIdAndAreaIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(member,area,LocalDateTime.now(ZoneOffset.UTC).minusDays(90))) return;
        // Unregistered/current-location/adjacent areas need server-verifiable evidence not yet available.
        if(!areas.existsByMemberIdAndAreaId(member,area)) throw new BizException(CommonErrorCode.SERVICE_UNAVAILABLE);
        throw new BizException(CommonErrorCode.FORBIDDEN);
    }
    public void requireActive(long member) {
        if(restrictions.isEffective(member,LocalDateTime.now(ZoneOffset.UTC))) throw new BizException(CommonErrorCode.FORBIDDEN);
    }
    public boolean isRestricted(long member) { return restrictions.isEffective(member,LocalDateTime.now(ZoneOffset.UTC)); }
    public boolean isBlocked(long a,long b) { return a!=b && blocks.existsEitherDirection(a,b); }
    public boolean canSeeAuthor(long actor,long author) {
        return !restrictions.isEffective(author,LocalDateTime.now(ZoneOffset.UTC)) && (actor==author || !blocks.existsEitherDirection(actor,author));
    }
    public void requireInteraction(long actor,long other) {
        requireActive(actor);
        if(isRestricted(other) || isBlocked(actor,other)) throw new BizException(CommonErrorCode.NOT_FOUND);
    }
}
