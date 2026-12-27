package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
@Service
public class RestrictionCancellationProcessor {
    private final MemberRestrictionRepository restrictions;
    private final RecruitmentMemberRepository members;
    private final RecruitmentRepository recruitments;
    private final RevisionRepository revisions;
    private final AppointmentRepository appointments;
    private final AppointmentMemberRepository participants;
    private final ApplicationRepository applications;
    private final MealOfferRepository offers;
    public RestrictionCancellationProcessor(MemberRestrictionRepository restrictions,RecruitmentMemberRepository members,RecruitmentRepository recruitments,RevisionRepository revisions,AppointmentRepository appointments,AppointmentMemberRepository participants,ApplicationRepository applications,MealOfferRepository offers) {
        this.restrictions=restrictions;this.members=members;this.recruitments=recruitments;this.revisions=revisions;this.appointments=appointments;this.participants=participants;this.applications=applications;this.offers=offers;
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW,isolation=Isolation.READ_COMMITTED)
    public void process(long restrictionId,LocalDateTime now) {
        long member=restrictions.findMemberId(restrictionId).orElseThrow();

        members.findLocked(member).orElseThrow();
        var restriction=restrictions.findLocked(restrictionId).orElseThrow();
        if(!restriction.isActive() || restriction.getCancellationStatus()!=MemberRestriction.CancellationStatus.PENDING) return;
        if(restriction.getCancellationNextAt()!=null && restriction.getCancellationNextAt().isAfter(now)) return;
        if(restriction.getStartsAt()==null) {restriction.cancellationNeedsReview();return;}
        var pendingApplications=applications.pendingAffectedByRestriction(member);
        var snapshots=new ArrayList<RecruitmentRevision>();
        for(var a:pendingApplications) snapshots.add(revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(a.getRecruitment().getId()).orElseThrow());
        var pendingOffers=offers.pendingAffectedByRestriction(member);
        boolean review=false;
        var cancelRecruitments=new LinkedHashMap<Long,Recruitment>();
        var cancelAppointments=new ArrayList<Appointment>();
        var leaveAppointments=new ArrayList<AppointmentMember>();
        for(long id:recruitments.activeAuthoredIds(member)) {
            var r=recruitments.findLocked(id).orElseThrow();
            var revision=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(id).orElseThrow();
            if(!revision.getMealStart().isAfter(restriction.getStartsAt())) continue;
            if(!revision.getMealStart().isAfter(now)){review=true;continue;}
            cancelRecruitments.put(id,r);
        }
        for(long id:participants.confirmedAppointmentIds(member,restriction.getStartsAt())) {
            var appointment=appointments.findLocked(id).orElseThrow();
            if(appointment.getStatus()!=Appointment.Status.CONFIRMED) continue;
            if(!appointment.getMealStart().isAfter(now)){review=true;continue;}
            var recruitment=appointment.getRecruitment();
            if(recruitment==null || recruitment.getParticipantCapacity()==2 || recruitment.getAuthor().getId().equals(member)) cancelAppointments.add(appointment);
            else participants.findActiveLocked(id,member).ifPresent(leaveAppointments::add);
        }
        var readCutoffs=new java.util.HashMap<Long,LocalDateTime>();
        for(var m:leaveAppointments){
            var related=restrictions.unresolvedForMembers(java.util.List.of(member),java.util.List.of(MemberRestriction.CancellationStatus.PENDING,MemberRestriction.CancellationStatus.REVIEW),m.getAppointment().getMealStart());
            LocalDateTime earliest=restriction.getStartsAt();
            for(var item:related){
                if(item.getStartsAt()==null){earliest=null;break;}
                if(item.getStartsAt().isBefore(earliest)) earliest=item.getStartsAt();
            }
            readCutoffs.put(m.getId(),earliest);
        }
        String actor="system:restriction:"+restrictionId;
        for(int i=0;i<pendingApplications.size();i++){var a=pendingApplications.get(i);a.recordUpdatedBy(actor);a.endForRestriction(now,snapshots.get(i));}
        for(var offer:pendingOffers){offer.recordUpdatedBy(actor);offer.endForRestriction(now);}
        for(var r:cancelRecruitments.values()){r.recordUpdatedBy(actor);r.cancelForRestriction();}
        for(var a:cancelAppointments){a.recordUpdatedBy(actor);a.cancelForRestriction(now);}
        for(var m:leaveAppointments){m.recordUpdatedBy(actor);m.cancelParticipationForRestriction(now,readCutoffs.get(m.getId()));}
        if(review) restriction.cancellationNeedsReview(); else restriction.cancellationComplete();
    }
}
