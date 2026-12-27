package sihyeong.johbab.recruitment.application;
import java.nio.charset.StandardCharsets;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;
@Service
public class RecruitmentQueryService {
    public record Terms(String startAt,String endAt,String food) {}
    public record AreaSummary(String areaId,String name) {}
    public record Profile(String memberId,String nickname,String introduction,String photo) {}
    public record Card(String recruitmentId,String title,Terms mealTerms,AreaSummary area,long confirmedCount,int capacity,String status) {}
    public record Detail(String recruitmentId,String title,Terms mealTerms,AreaSummary area,long confirmedCount,int capacity,String status,String description,Profile author,String revisionId,String meetingPlace) {}
    public record Listing(List<Card> items,String nextCursor) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentAccessPolicy access;
    private final RecruitmentRepository recruitments;
    private final RevisionRepository revisions;
    private final AppointmentMemberRepository participants;
    private final RecruitmentMemberRepository members;
    public RecruitmentQueryService(RecruitmentSafetyGate gate,RecruitmentAccessPolicy access,RecruitmentRepository recruitments,RevisionRepository revisions,AppointmentMemberRepository participants,RecruitmentMemberRepository members) {
        this.gate=gate;this.access=access;this.recruitments=recruitments;this.revisions=revisions;this.participants=participants;this.members=members;
    }
    @Transactional(readOnly=true)
    public Listing list(long actor,long area,int limit,String cursor) {
        gate.requireReady(actor,"READ_RECRUITMENTS","");
        if(area<=0 || limit<1 || limit>50) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        access.requireActive(actor);
        access.requireSelectedArea(actor,area);
        int page=decode(cursor,area,limit);
        var result=recruitments.visibleByArea(actor,area,PageRequest.of(page,limit));
        var cards=result.getContent().stream().map(this::card).toList();
        String next=result.hasNext()?encode(page+1,area,limit):null;
        return new Listing(cards,next);
    }
    @Transactional(readOnly=true)
    public Detail detail(long actor,long id) {
        gate.requireReady(actor,"READ_RECRUITMENT","");
        if(id<=0) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        access.requireActive(actor);
        var r=recruitments.findById(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        long author=r.getAuthor().getId();
        if(access.isRestricted(author)) throw new BizException(CommonErrorCode.NOT_FOUND);
        boolean confirmed=participants.isActive(id,actor);
        if(access.isBlocked(actor,author) && !(r.getParticipantCapacity()>2 && confirmed)) throw new BizException(CommonErrorCode.NOT_FOUND);
        var rev=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var m=r.getAuthor();
        var summary=card(r);
        return new Detail(summary.recruitmentId(),summary.title(),summary.mealTerms(),summary.area(),summary.confirmedCount(),summary.capacity(),summary.status(),r.getDescription(),new Profile(m.getId().toString(),m.getNickname(),m.getIntroduction(),null),rev.getId().toString(),actor==author || confirmed ? r.getMeetingPlace() : null);
    }
    private Card card(Recruitment r) {
        var rev=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(r.getId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var terms=new Terms(rev.getMealStart().atOffset(ZoneOffset.UTC).toString(),rev.getMealEnd().atOffset(ZoneOffset.UTC).toString(),rev.getFood());
        return new Card(r.getId().toString(),r.getTitle(),terms,new AreaSummary(r.getArea().getId().toString(),r.getArea().getName()),Math.max(1,participants.countActive(r.getId())),r.getParticipantCapacity(),r.getStatus().name());
    }
    private static String encode(int page,long area,int limit) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString((area+":"+limit+":"+page).getBytes(StandardCharsets.UTF_8));
    }
    private static int decode(String cursor,long area,int limit) {
        if(cursor==null) return 0;
        try {
            var parts=new String(Base64.getUrlDecoder().decode(cursor),StandardCharsets.UTF_8).split(":",-1);
            if(parts.length!=3 || Long.parseLong(parts[0])!=area || Integer.parseInt(parts[1])!=limit) throw new IllegalArgumentException();
            int page=Integer.parseInt(parts[2]); if(page<0 || page>1000000) throw new IllegalArgumentException(); return page;
        } catch(IllegalArgumentException ex) {throw new BizException(CommonErrorCode.BAD_REQUEST);}
    }
}
