package sihyeong.johbab.recruitment.application;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;
@Service
public class RecruitmentApprovalService {
    public record Approval(String applicationId,String status,String appointmentId) {}
    private final RecruitmentSafetyGate gate;
    private final IdempotencyExecutor idempotency;
    private final RecruitmentAccessPolicy access;
    private final RecruitmentRepository recruitments;
    private final ApplicationRepository applications;
    private final RevisionRepository revisions;
    private final ChangeProposalRepository changes;
    private final AppointmentRepository appointments;
    private final AppointmentMemberRepository participants;
    private final RecruitmentMemberRepository members;
    public RecruitmentApprovalService(RecruitmentSafetyGate gate,IdempotencyExecutor idempotency,RecruitmentAccessPolicy access,RecruitmentRepository recruitments,ApplicationRepository applications,RevisionRepository revisions,ChangeProposalRepository changes,AppointmentRepository appointments,AppointmentMemberRepository participants,RecruitmentMemberRepository members) {
        this.gate=gate;this.idempotency=idempotency;this.access=access;this.recruitments=recruitments;this.applications=applications;this.revisions=revisions;this.changes=changes;this.appointments=appointments;this.participants=participants;this.members=members;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Approval approve(long actor,String key,long recruitmentId,long applicationId) {
        gate.requireReady(actor,"APPROVE_APPLICATION",key);
        long applicantId=applications.findApplicantId(applicationId,recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(actor==applicantId) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var observedParticipants = new java.util.HashSet<>(participants.activeMemberIds(recruitmentId));
        var lockIds = new java.util.TreeSet<Long>(observedParticipants);
        lockIds.add(actor);
        lockIds.add(applicantId);
        for (long memberId : lockIds)
            members.findLocked(memberId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        return idempotency.execute(actor,"APPROVE_APPLICATION",key,IdempotencyExecutor.fingerprint(recruitmentId,applicationId),
            () -> approveOnce(actor,recruitmentId,applicationId,observedParticipants), a -> a.applicationId()+"|"+a.status()+"|"+a.appointmentId(), encoded -> {var v=encoded.split("\\|",-1);return new Approval(v[0],v[1],v[2]);});
    }
    private Approval approveOnce(long actor,long recruitmentId,long applicationId,java.util.Set<Long> observedParticipants) {
        var r=recruitments.findLocked(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(!r.getAuthor().getId().equals(actor)) throw new BizException(CommonErrorCode.NOT_FOUND);
        var a=applications.findLocked(applicationId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(!a.getRecruitment().getId().equals(recruitmentId)) throw new BizException(CommonErrorCode.NOT_FOUND);
        var rev=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(r.getStatus()!=Recruitment.Status.OPEN || a.getStatus()!=RecruitmentApplication.Status.PENDING || !a.getConfirmedRevision().getId().equals(rev.getId()) || !rev.getMealStart().isAfter(LocalDateTime.now(ZoneOffset.UTC)) || !changes.findByRecruitmentIdAndStatus(recruitmentId,ChangeProposal.Status.PENDING).isEmpty()) throw new BizException(CommonErrorCode.STATE_CHANGED);
        long applicantId=a.getApplicant().getId();
        if(applicantId==actor) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var applicant=members.findLocked(applicantId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        access.requireInteraction(actor,applicantId);
        var active=participants.activeMembers(recruitmentId);
        var currentParticipants = active.stream().map(m -> m.getMember().getId()).collect(java.util.stream.Collectors.toSet());
        if (!currentParticipants.equals(observedParticipants)) throw new BizException(CommonErrorCode.STATE_CHANGED);
        long confirmed=active.isEmpty()?1:active.size();
        if(confirmed>=r.getParticipantCapacity()) throw new BizException(CommonErrorCode.STATE_CHANGED);
        for(var current:active) {
            long currentId=current.getMember().getId();
            if(access.isRestricted(currentId) || access.isBlocked(currentId,applicantId)) throw new BizException(CommonErrorCode.STATE_CHANGED);
        }
        if(participants.overlapsOther(actor,recruitmentId,rev.getMealStart(),rev.getMealEnd()) || participants.overlapsOther(applicantId,recruitmentId,rev.getMealStart(),rev.getMealEnd())) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var existing=appointments.findByRecruitmentId(recruitmentId);
        if(existing.isPresent() && existing.get().getStatus()!=Appointment.Status.CONFIRMED) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var now=LocalDateTime.now(ZoneOffset.UTC);
        Appointment appointment;
        if(existing.isPresent()) {
            appointment=existing.get();
            if(active.isEmpty() || active.stream().noneMatch(m -> m.getMember().getId().equals(actor))) throw new BizException(CommonErrorCode.STATE_CHANGED);
        } else {
            appointment=appointments.save(Appointment.builder().createdById("member:"+actor).recruitment(r).mealStart(rev.getMealStart()).mealEnd(rev.getMealEnd()).food(rev.getFood()).status(Appointment.Status.CONFIRMED).build());
            participants.save(AppointmentMember.builder().createdById("member:"+actor).appointment(appointment).member(r.getAuthor()).joinedAt(now).build());
        }
        participants.save(AppointmentMember.builder().createdById("member:"+actor).appointment(appointment).member(applicant).joinedAt(now).build());
        var pendingApplications = confirmed+1==r.getParticipantCapacity()
            ? applications.findByRecruitmentIdAndStatus(recruitmentId,RecruitmentApplication.Status.PENDING)
            : java.util.List.<RecruitmentApplication>of();
        a.recordUpdatedBy("member:"+actor); a.approvePending();
        if(confirmed+1==r.getParticipantCapacity()) {
            r.recordUpdatedBy("member:"+actor); r.closeForCapacity();
            for(var pending:pendingApplications) {
                if(!pending.getId().equals(applicationId)) {pending.recordUpdatedBy("member:"+actor);pending.finishForCapacity();}
            }
        }
        return new Approval(a.getId().toString(),a.getStatus().name(),appointment.getId().toString());
    }
}
