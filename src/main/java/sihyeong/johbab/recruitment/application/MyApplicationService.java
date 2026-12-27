package sihyeong.johbab.recruitment.application;

import java.time.ZoneOffset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.infrastructure.AppointmentMemberRepository;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication;
import sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@Service
public class MyApplicationService {
    public record Terms(String revisionId,String startAt,String endAt,String food) {}
    public record RecruitmentSummary(String recruitmentId,String title,String areaId,String areaName) {}
    public record Detail(String applicationId,String status,RecruitmentSummary recruitment,Terms initialTerms,boolean initialTermsKnown,Terms currentTerms,boolean needsReconfirmation) {}
    public record EndedSummary(String applicationId,String status,String scheduledStartAt,String scheduledEndAt) {}
    public record EndedByMeSummary(String applicationId,String status,String scheduledStartAt,String scheduledEndAt,String reason) {}
    public record Listing(List<Object> items,String nextCursor) {}
    public record Confirmation(String applicationId,String confirmedRevisionId,boolean needsReconfirmation) {}
    private final RecruitmentSafetyGate gate;
    private final RecruitmentAccessPolicy access;
    private final ApplicationRepository applications;
    private final RecruitmentRepository recruitments;
    private final RevisionRepository revisions;
    private final RecruitmentMemberRepository members;
    private final AppointmentMemberRepository participants;
    public MyApplicationService(RecruitmentSafetyGate gate,RecruitmentAccessPolicy access,ApplicationRepository applications,RecruitmentRepository recruitments,RevisionRepository revisions,RecruitmentMemberRepository members,AppointmentMemberRepository participants) {
        this.gate=gate;this.access=access;this.applications=applications;this.recruitments=recruitments;this.revisions=revisions;this.members=members;this.participants=participants;
    }
    @Transactional(readOnly=true)
    public Object detail(long actor,long id) {
        gate.requireReady(actor,"READ_MY_APPLICATION","");
        access.requireActive(actor);
        var a=applications.findById(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        return visibleDetail(actor,a);
    }
    private Object visibleDetail(long actor,RecruitmentApplication a) {
        long id=a.getId();
        if(!a.getApplicant().getId().equals(actor)) throw new BizException(CommonErrorCode.NOT_FOUND);
        if(a.getStatus()==RecruitmentApplication.Status.ENDED_BLOCK || a.getStatus()==RecruitmentApplication.Status.ENDED_RESTRICTION) {
            if(a.getStatus()==RecruitmentApplication.Status.ENDED_BLOCK && Long.valueOf(actor).equals(a.getEndedByMemberId())) return new EndedByMeSummary(Long.toString(id),"ENDED",time(a.getEndedMealStart()),time(a.getEndedMealEnd()),"BLOCKED_BY_ME");
            return new EndedSummary(Long.toString(id),"ENDED",time(a.getEndedMealStart()),time(a.getEndedMealEnd()));
        }
        var r=a.getRecruitment();var author=r.getAuthor().getId();
        if(access.isRestricted(author) || (access.isBlocked(actor,author) && !(r.getParticipantCapacity()>2 && participants.isActive(r.getId(),actor)))) throw new BizException(CommonErrorCode.NOT_FOUND);
        var current=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(r.getId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        boolean needs=a.getStatus()==RecruitmentApplication.Status.PENDING && !a.getConfirmedRevision().getId().equals(current.getId());
        return new Detail(Long.toString(id),a.getStatus().name(),new RecruitmentSummary(r.getId().toString(),r.getTitle(),r.getArea().getId().toString(),r.getArea().getName()),terms(a.getInitialRevision()),a.getInitialRevision()!=null,terms(current),needs);
    }
    @Transactional(readOnly=true)
    public Listing list(long actor,int limit,String cursor) {
        gate.requireReady(actor,"LIST_MY_APPLICATIONS","");
        access.requireActive(actor);
        if(limit<1 || limit>50) throw new BizException(CommonErrorCode.BAD_REQUEST);
        long before=decodeCursor(actor,limit,cursor);
        var result=new ArrayList<Object>();long last=before;boolean hasMore=false;
        for(int batch=0;batch<5 && result.size()<limit;batch++) {
            var rows=applications.findByApplicantIdAndIdLessThanOrderByIdDesc(actor,last,PageRequest.of(0,limit+1));
            if(rows.isEmpty()){hasMore=false;break;}
            int examined=0;
            for(var a:rows) {
                if(examined==limit || result.size()==limit) break;
                last=a.getId();examined++;
                try {result.add(visibleDetail(actor,a));}
                catch(BizException ex){if(ex.getErrorCode()!=CommonErrorCode.NOT_FOUND) throw ex;}
            }
            hasMore=rows.size()>examined;
            if(!hasMore) break;
        }
        return new Listing(List.copyOf(result),hasMore?encodeCursor(actor,limit,last):null);
    }
    private static String encodeCursor(long actor,int limit,long before) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString((actor+":"+limit+":"+before).getBytes(StandardCharsets.UTF_8));
    }
    private static long decodeCursor(long actor,int limit,String cursor) {
        if(cursor==null) return Long.MAX_VALUE;
        try {var v=new String(Base64.getUrlDecoder().decode(cursor),StandardCharsets.UTF_8).split(":",-1);
            if(v.length!=3 || Long.parseLong(v[0])!=actor || Integer.parseInt(v[1])!=limit) throw new IllegalArgumentException();
            long before=Long.parseLong(v[2]);if(before<=0)throw new IllegalArgumentException();return before;
        } catch(IllegalArgumentException ex){throw new BizException(CommonErrorCode.BAD_REQUEST);}
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Confirmation reconfirm(long actor,long applicationId,long revisionId) {
        gate.requireReady(actor,"RECONFIRM_APPLICATION","");
        if(applicationId<=0 || revisionId<=0) throw new BizException(CommonErrorCode.BAD_REQUEST);
        members.findLocked(actor).orElseThrow(()->new BizException(CommonErrorCode.UNAUTHORIZED));
        access.requireActive(actor);
        long recruitmentId=applications.findRecruitmentIdForApplicant(applicationId,actor).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var recruitment=recruitments.findLocked(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var a=applications.findLocked(applicationId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(!a.getApplicant().getId().equals(actor)) throw new BizException(CommonErrorCode.NOT_FOUND);
        access.requireInteraction(actor,recruitment.getAuthor().getId());
        var current=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(a.getStatus()!=RecruitmentApplication.Status.PENDING || recruitment.getStatus()!=sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN || !current.getMealStart().isAfter(java.time.LocalDateTime.now(ZoneOffset.UTC)) || !current.getId().equals(revisionId)) throw new BizException(CommonErrorCode.STATE_CHANGED);
        if(!a.getConfirmedRevision().getId().equals(revisionId)) {a.recordUpdatedBy("member:"+actor);a.confirmRevision(current);}
        return new Confirmation(Long.toString(applicationId),Long.toString(revisionId),false);
    }
    private static Terms terms(RecruitmentRevision r) {return r==null?null:new Terms(r.getId().toString(),time(r.getMealStart()),time(r.getMealEnd()),r.getFood());}
    private static String time(java.time.LocalDateTime value) {return value==null?null:value.atOffset(ZoneOffset.UTC).toString();}
}
