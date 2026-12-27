package sihyeong.johbab.matching.application;

import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@Service
public class OfferReadService {
    public record Person(String memberId,String nickname) {}
    public record Terms(String startAt,String endAt,String food) {}
    public record Summary(String offerId,String status,Person counterparty,Terms mealTerms,String areaId) {}
    public record Detail(String offerId,String status,Person sender,Person recipient,Terms mealTerms,String areaId,String meetingPlace,String processedAt) {}
    public record Page(List<Summary> items,String nextCursor) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentMemberRepository members;
    private final MealOfferRepository offers;
    private final RecruitmentAccessPolicy access;
    public OfferReadService(RecruitmentSafetyGate gate,RecruitmentMemberRepository members,MealOfferRepository offers,RecruitmentAccessPolicy access) {
        this.gate=gate;this.members=members;this.offers=offers;this.access=access;
    }
    @Transactional(readOnly=true)
    public Page list(long actor,String direction,int limit,String cursor) {
        gate.requireReady(actor,"LIST_OFFERS","");
        if(actor<=0 || !("sent".equals(direction)||"received".equals(direction)) || limit<1 || limit>50) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        access.requireActive(actor);
        long before=decode(actor,direction,limit,cursor);
        var rows="sent".equals(direction)?offers.sentBefore(actor,before,PageRequest.of(0,limit+1)):offers.receivedBefore(actor,before,PageRequest.of(0,limit+1));
        var visible=rows.subList(0,Math.min(limit,rows.size()));
        var items=visible.stream().map(o->summary(actor,o)).toList();
        return new Page(items,rows.size()>limit?encode(actor,direction,limit,visible.getLast().getId()):null);
    }
    @Transactional(readOnly=true)
    public Detail detail(long actor,long id) {
        gate.requireReady(actor,"READ_OFFER","");
        if(actor<=0 || id<=0) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        access.requireActive(actor);
        var offer=offers.findForMember(id,actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(isEnded(offer)) return new Detail(Long.toString(id),status(actor,offer),null,null,null,null,null,null);
        if(!canView(actor,offer)) throw new BizException(CommonErrorCode.NOT_FOUND);
        return new Detail(Long.toString(id),offer.getStatus().name(),person(offer.getSender()),person(offer.getRecipient()),terms(offer),
            offer.getArea().getId().toString(),offer.getMeetingPlace(),offer.getProcessedAt()==null?null:offer.getProcessedAt().atOffset(ZoneOffset.UTC).toString());
    }
    private Summary summary(long actor,MealOffer offer) {
        if(isEnded(offer)) return new Summary(offer.getId().toString(),status(actor,offer),null,null,null);
        if(!canView(actor,offer)) return new Summary(offer.getId().toString(),"UNAVAILABLE",null,null,null);
        var other=offer.getSender().getId()==actor?offer.getRecipient():offer.getSender();
        return new Summary(offer.getId().toString(),offer.getStatus().name(),person(other),terms(offer),offer.getArea().getId().toString());
    }
    private boolean canView(long actor,MealOffer offer) {
        long other=offer.getSender().getId()==actor?offer.getRecipient().getId():offer.getSender().getId();
        return !access.isBlocked(actor,other) && !access.isRestricted(other);
    }
    private boolean isEnded(MealOffer o) {return o.getStatus()==MealOffer.Status.ENDED_BLOCK || o.getStatus()==MealOffer.Status.ENDED_RESTRICTION;}
    private String status(long actor,MealOffer o) {
        return o.getStatus()==MealOffer.Status.ENDED_BLOCK && o.getEndedByMemberId()!=null && o.getEndedByMemberId()==actor?"ENDED_BLOCK_BY_SELF":"ENDED";
    }
    private Person person(sihyeong.johbab.member.domain.entity.Member m){return new Person(m.getId().toString(),m.getNickname());}
    private Terms terms(MealOffer o){return new Terms(o.getMealStart().atOffset(ZoneOffset.UTC).toString(),o.getMealEnd().atOffset(ZoneOffset.UTC).toString(),o.getFood());}
    private static String encode(long actor,String direction,int limit,long before){
        return Base64.getUrlEncoder().withoutPadding().encodeToString((actor+":"+direction+":"+limit+":"+before).getBytes(StandardCharsets.UTF_8));
    }
    private static long decode(long actor,String direction,int limit,String cursor) {
        if(cursor==null) return Long.MAX_VALUE;
        if(cursor.length()>256) throw new BizException(CommonErrorCode.BAD_REQUEST);
        try {
            var parts=new String(Base64.getUrlDecoder().decode(cursor),StandardCharsets.UTF_8).split(":",-1);
            if(parts.length!=4 || Long.parseLong(parts[0])!=actor || !parts[1].equals(direction) || Integer.parseInt(parts[2])!=limit) throw new IllegalArgumentException();
            long before=Long.parseLong(parts[3]);if(before<=0) throw new IllegalArgumentException();return before;
        } catch(IllegalArgumentException ex){throw new BizException(CommonErrorCode.BAD_REQUEST);}
    }
}
