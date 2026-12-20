package sihyeong.johbab.recruitment.application;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.notification.*;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;

@Service
public class ChangeTermsService {
    public record Result(String changeId,String state,String myResponse) {}
    public record Terms(String startAt,String endAt,String food) {}
    public record Detail(String changeId,String state,Terms baseTerms,Terms proposedTerms,String deadlineAt,String myResponse) {}
    private record Group(Recruitment recruitment,List<AppointmentMember> active) {}
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager entityManager;
    private final RecruitmentSafetyGate gate;
    private final RecruitmentMemberRepository members;
    private final RecruitmentRepository recruitments;
    private final RevisionRepository revisions;
    private final ChangeProposalRepository proposals;
    private final ChangeResponseRepository responses;
    private final AppointmentRepository appointments;
    private final AppointmentMemberRepository participants;
    private final RecruitmentAccessPolicy access;
    private final IdempotencyExecutor idempotency;
    private final UserNotificationService notifications;

    public ChangeTermsService(RecruitmentSafetyGate gate,RecruitmentMemberRepository members,RecruitmentRepository recruitments,
            RevisionRepository revisions,ChangeProposalRepository proposals,ChangeResponseRepository responses,
            AppointmentRepository appointments,AppointmentMemberRepository participants,RecruitmentAccessPolicy access,
            IdempotencyExecutor idempotency,UserNotificationService notifications){
        this.gate=gate;this.members=members;this.recruitments=recruitments;this.revisions=revisions;this.proposals=proposals;
        this.responses=responses;this.appointments=appointments;this.participants=participants;this.access=access;
        this.idempotency=idempotency;this.notifications=notifications;
    }

    @Transactional(readOnly=true)
    public Detail detail(long actor,long recruitmentId,long id) {
        gate.requireReady(actor,"READ_TERM_CHANGE","");
        if(actor<=0 || recruitmentId<=0 || id<=0) throw new BizException(CommonErrorCode.BAD_REQUEST);
        if(!members.existsById(actor)) throw new BizException(CommonErrorCode.UNAUTHORIZED);
        access.requireActive(actor);
        var c=proposals.findById(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(c.getRecruitment().getId()!=recruitmentId) throw new BizException(CommonErrorCode.NOT_FOUND);
        var mine=responses.findForMember(id,actor);
        long author=c.getRecruitment().getAuthor().getId();
        if(author!=actor && mine.isEmpty()) throw new BizException(CommonErrorCode.NOT_FOUND);
        if(author!=actor && (access.isRestricted(author) || (access.isBlocked(actor,author)
            && !(c.getRecruitment().getParticipantCapacity()>2 && participants.isActive(recruitmentId,actor)))))
            throw new BizException(CommonErrorCode.NOT_FOUND);
        var b=c.getBaseRevision();
        return new Detail(c.getId().toString(),c.getStatus().name(),new Terms(b.getMealStart().atOffset(ZoneOffset.UTC).toString(),b.getMealEnd().atOffset(ZoneOffset.UTC).toString(),b.getFood()),
            new Terms(c.getMealStart().atOffset(ZoneOffset.UTC).toString(),c.getMealEnd().atOffset(ZoneOffset.UTC).toString(),c.getFood()),
            c.getResponseDeadline().atOffset(ZoneOffset.UTC).toString(),mine.map(x->x.getStatus().name()).orElse(null));
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result propose(long actor,String key,long recruitmentId,long baseRevisionId,OffsetDateTime start,OffsetDateTime end,String food,OffsetDateTime requestedDeadline){
        gate.requireReady(actor,"PROPOSE_TERM_CHANGE",key);
        if(recruitmentId<=0 || baseRevisionId<=0 || start==null || end==null || food==null || food.isBlank() || food.length()>200)
            throw new BizException(CommonErrorCode.BAD_REQUEST);
        Group group=lockGroup(actor,recruitmentId);
        if(group.recruitment().getAuthor().getId()!=actor) throw new BizException(CommonErrorCode.NOT_FOUND);
        return idempotency.execute(actor,"PROPOSE_TERM_CHANGE",key,IdempotencyExecutor.fingerprint(recruitmentId,baseRevisionId,start,end,food,requestedDeadline),
            ()->proposeOnce(actor,group,baseRevisionId,start,end,food,requestedDeadline),r->r.changeId()+"|"+r.state()+"|"+r.myResponse(),ChangeTermsService::decode);
    }
    private Result proposeOnce(long actor,Group group,long baseId,OffsetDateTime start,OffsetDateTime end,String food,OffsetDateTime requested){
        var r=group.recruitment(); var now=LocalDateTime.now(ZoneOffset.UTC);
        if(r.getStatus()==Recruitment.Status.CANCELLED) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var base=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(r.getId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(base.getId()!=baseId || !proposals.findByRecruitmentIdAndStatus(r.getId(),ChangeProposal.Status.PENDING).isEmpty())
            throw new BizException(CommonErrorCode.STATE_CHANGED);
        var newStart=LocalDateTime.ofInstant(start.toInstant(),ZoneOffset.UTC);
        var newEnd=LocalDateTime.ofInstant(end.toInstant(),ZoneOffset.UTC);
        var deadline=ChangeDeadlinePolicy.deadline(base.getMealStart(),newStart,newEnd,requested==null?null:LocalDateTime.ofInstant(requested.toInstant(),ZoneOffset.UTC),now);
        var appointment=appointments.findByRecruitmentId(r.getId());
        if(!group.active().isEmpty() && (appointment.isEmpty() || appointment.get().getStatus()!=Appointment.Status.CONFIRMED))
            throw new BizException(CommonErrorCode.STATE_CHANGED);
        for(var p:group.active()) if(access.isRestricted(p.getMember().getId())) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var c=proposals.save(ChangeProposal.builder().createdById("member:"+actor).recruitment(r).baseRevision(base)
            .mealStart(newStart).mealEnd(newEnd).food(food.trim()).responseDeadline(deadline).status(ChangeProposal.Status.PENDING).build());
        for(var p:group.active()) if(p.getMember().getId()!=actor) {
            responses.save(ChangeResponse.builder().createdById("member:"+actor).proposal(c).appointmentMember(p).status(ChangeResponse.Status.PENDING).build());
            notifications.record(p.getMember().getId(),"change:"+c.getId()+":proposed",UserNotification.Kind.CHANGE_PROPOSED,c.getId());
        }
        if(group.active().isEmpty() || group.active().stream().allMatch(p->p.getMember().getId()==actor)) {
            apply(actor,group,c,appointment.orElse(null));
            return new Result(c.getId().toString(),c.getStatus().name(),"NONE");
        }
        return new Result(c.getId().toString(),c.getStatus().name(),"NONE");
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result respond(long actor,String key,long recruitmentId,long id,String decision) {
        gate.requireReady(actor,"RESPOND_TERM_CHANGE",key);
        if(!"AGREE".equals(decision) && !"REJECT".equals(decision)) throw new BizException(CommonErrorCode.BAD_REQUEST);
        Group group=lockGroup(actor,recruitmentId);
        return idempotency.execute(actor,"RESPOND_TERM_CHANGE",key,IdempotencyExecutor.fingerprint(recruitmentId,id,decision),
            ()->respondOnce(actor,group,id,decision),r->r.changeId()+"|"+r.state()+"|"+r.myResponse(),ChangeTermsService::decode);
    }
    private Result respondOnce(long actor,Group group,long id,String decision) {
        var c=proposals.findLocked(id,group.recruitment().getId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        if(c.getStatus()!=ChangeProposal.Status.PENDING || !now.isBefore(c.getResponseDeadline())) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var entries=responses.lockedForProposal(id);
        var mine=entries.stream().filter(x->x.getAppointmentMember().getMember().getId()==actor).findFirst().orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(mine.getStatus()!=ChangeResponse.Status.PENDING || mine.getAppointmentMember().getLeftAt()!=null) throw new BizException(CommonErrorCode.STATE_CHANGED);
        mine.recordUpdatedBy("member:"+actor);
        mine.respond("AGREE".equals(decision)?ChangeResponse.Status.AGREED:ChangeResponse.Status.REJECTED,now);
        if("REJECT".equals(decision)) leave(mine,now,"member:"+actor);
        responses.flush();
        entityManager.refresh(mine);
        if("REJECT".equals(decision)) entityManager.refresh(mine.getAppointmentMember());
        settle(group,c,entries,now,false);
        return new Result(c.getId().toString(),c.getStatus().name(),mine.getStatus().name());
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result withdraw(long actor,String key,long recruitmentId,long id) {
        gate.requireReady(actor,"WITHDRAW_TERM_CHANGE",key);
        Group group=lockGroup(actor,recruitmentId);
        if(group.recruitment().getAuthor().getId()!=actor) throw new BizException(CommonErrorCode.NOT_FOUND);
        return idempotency.execute(actor,"WITHDRAW_TERM_CHANGE",key,IdempotencyExecutor.fingerprint(recruitmentId,id),()->{
            var c=proposals.findLocked(id,recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
            if(c.getStatus()!=ChangeProposal.Status.PENDING || !LocalDateTime.now(ZoneOffset.UTC).isBefore(c.getResponseDeadline()))
                throw new BizException(CommonErrorCode.STATE_CHANGED);
            c.recordUpdatedBy("member:"+actor);c.finish(ChangeProposal.Status.WITHDRAWN);
            proposals.flush();entityManager.refresh(c);
            for(var p:group.active()) if(p.getMember().getId()!=actor)
                notifications.record(p.getMember().getId(),"change:"+id+":withdrawn",UserNotification.Kind.CHANGE_WITHDRAWN,id);
            return new Result(c.getId().toString(),c.getStatus().name(),"NONE");
        },r->r.changeId()+"|"+r.state()+"|"+r.myResponse(),ChangeTermsService::decode);
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result recheck(long actor,String key,long recruitmentId,long id) {
        gate.requireReady(actor,"RECHECK_TERM_CHANGE",key);
        Group group=lockGroup(actor,recruitmentId);
        if(group.recruitment().getAuthor().getId()!=actor && group.active().stream().noneMatch(p->p.getMember().getId()==actor))
            throw new BizException(CommonErrorCode.NOT_FOUND);
        return idempotency.execute(actor,"RECHECK_TERM_CHANGE",key,IdempotencyExecutor.fingerprint(recruitmentId,id),()->{
            var c=proposals.findLocked(id,recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
            var now=LocalDateTime.now(ZoneOffset.UTC);
            if(c.getStatus()!=ChangeProposal.Status.PENDING || !now.isBefore(c.getResponseDeadline())) throw new BizException(CommonErrorCode.STATE_CHANGED);
            var entries=responses.lockedForProposal(id);
            settle(group,c,entries,now,false);
            return new Result(c.getId().toString(),c.getStatus().name(),"NONE");
        },r->r.changeId()+"|"+r.state()+"|"+r.myResponse(),ChangeTermsService::decode);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void processDue(long id) {
        long recruitmentId=proposals.recruitmentId(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        long author=recruitments.findAuthorId(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        gate.requireReady(author,"PROCESS_TERM_CHANGE","");
        Group group=lockGroup(author,recruitmentId);
        var c=proposals.findLocked(id,recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        if(c.getStatus()!=ChangeProposal.Status.PENDING) return;
        if(!now.isBefore(c.getResponseDeadline())) {expire(id);return;}
        if(ChangeDeadlinePolicy.reminder(c.getBaseRevision().getMealStart(),c.getResponseDeadline(),now).isAfter(now)) return;
        var entries=responses.lockedForProposal(id);
        var pending=entries.stream().filter(x->x.getStatus()==ChangeResponse.Status.PENDING && x.getAppointmentMember().getLeftAt()==null).toList();
        if(pending.isEmpty()) return;
        notifications.recordIfMissing(author,"change:"+id+":reminder",UserNotification.Kind.CHANGE_REMINDER,id);
        for(var entry:pending) notifications.recordIfMissing(entry.getAppointmentMember().getMember().getId(),"change:"+id+":reminder",UserNotification.Kind.CHANGE_REMINDER,id);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Result expire(long id) {
        long recruitmentId=proposals.recruitmentId(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        long author=recruitments.findAuthorId(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        gate.requireReady(author,"EXPIRE_TERM_CHANGE","");
        Group group=lockGroup(author,recruitmentId);
        var c=proposals.findLocked(id,recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var now=LocalDateTime.now(ZoneOffset.UTC);
        if(c.getStatus()!=ChangeProposal.Status.PENDING || now.isBefore(c.getResponseDeadline())) throw new BizException(CommonErrorCode.STATE_CHANGED);
        var entries=responses.lockedForProposal(id);
        for(var entry:entries) if(entry.getStatus()==ChangeResponse.Status.PENDING && entry.getAppointmentMember().getLeftAt()==null) {
            entry.recordUpdatedBy("system:change-deadline");entry.respond(ChangeResponse.Status.EXPIRED,now);leave(entry,now,"system:change-deadline");
        }
        responses.flush();
        for(var entry:entries) {entityManager.refresh(entry);entityManager.refresh(entry.getAppointmentMember());}
        settle(group,c,entries,now,true);
        return new Result(c.getId().toString(),c.getStatus().name(),"NONE");
    }

    private void settle(Group group,ChangeProposal c,List<ChangeResponse> entries,LocalDateTime now,boolean deadline) {
        var expected=new HashSet<Long>();
        expected.add(group.recruitment().getAuthor().getId());
        for(var entry:entries) if(entry.getAppointmentMember().getLeftAt()==null) expected.add(entry.getAppointmentMember().getMember().getId());
        var actual=group.active().stream().filter(p->p.getLeftAt()==null).map(p->p.getMember().getId()).collect(java.util.stream.Collectors.toSet());
        if(!actual.equals(expected)) throw new BizException(CommonErrorCode.STATE_CHANGED);
        // Do not finalize while a restriction's participant cancellation is unresolved.
        if(group.active().stream().anyMatch(p->p.getLeftAt()==null && access.isRestricted(p.getMember().getId())))
            throw new BizException(CommonErrorCode.STATE_CHANGED);
        if(entries.stream().anyMatch(x->x.getStatus()==ChangeResponse.Status.PENDING && x.getAppointmentMember().getLeftAt()==null)) return;
        boolean agreed=entries.stream().anyMatch(x->x.getStatus()==ChangeResponse.Status.AGREED && x.getAppointmentMember().getLeftAt()==null);
        var appointment=appointments.findByRecruitmentId(group.recruitment().getId()).orElse(null);
        boolean conflict=group.active().stream().filter(x->x.getLeftAt()==null)
            .anyMatch(x->participants.overlapsOther(x.getMember().getId(),group.recruitment().getId(),c.getMealStart(),c.getMealEnd()));
        if(agreed && conflict && !deadline) return;
        if(agreed && !conflict) apply(group.recruitment().getAuthor().getId(),group,c,appointment);
        else {
            c.recordUpdatedBy("system:change-result");c.finish(ChangeProposal.Status.ENDED);
            if(!agreed && appointment!=null && group.active().stream().filter(x->x.getLeftAt()==null).count()<=1) {
                appointment.recordUpdatedBy("system:change-result");appointment.cancelForRestriction(now);
            }
        }
        proposals.flush();
        entityManager.refresh(c);
        if(appointment!=null) entityManager.refresh(appointment);
        long author=group.recruitment().getAuthor().getId();
        notifications.record(author,"change:"+c.getId()+":result",UserNotification.Kind.CHANGE_RESULT,c.getId());
        for(var entry:entries) notifications.record(entry.getAppointmentMember().getMember().getId(),"change:"+c.getId()+":result",UserNotification.Kind.CHANGE_RESULT,c.getId());
    }
    private void apply(long actor,Group group,ChangeProposal c,Appointment appointment) {
        var r=group.recruitment();var base=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(r.getId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if(!base.getId().equals(c.getBaseRevision().getId())) throw new BizException(CommonErrorCode.STATE_CHANGED);
        for(var p:group.active()) if(p.getLeftAt()==null && participants.overlapsOther(p.getMember().getId(),r.getId(),c.getMealStart(),c.getMealEnd())) throw new BizException(CommonErrorCode.STATE_CHANGED);
        revisions.save(RecruitmentRevision.builder().createdById("member:"+actor).recruitment(r).revisionNo(base.getRevisionNo()+1)
            .mealStart(c.getMealStart()).mealEnd(c.getMealEnd()).food(c.getFood()).build());
        if(appointment!=null){appointment.recordUpdatedBy("member:"+actor);appointment.updateTerms(c.getMealStart(),c.getMealEnd(),c.getFood());}
        c.recordUpdatedBy("member:"+actor);c.finish(ChangeProposal.Status.APPLIED);
    }
    private void leave(ChangeResponse response,LocalDateTime now,String actor) {
        var member=response.getAppointmentMember();member.recordUpdatedBy(actor);member.cancelParticipationForTerms(now);
    }
    private Group lockGroup(long actor,long recruitmentId) {
        if(actor<=0 || recruitmentId<=0) throw new BizException(CommonErrorCode.BAD_REQUEST);
        long author=recruitments.findAuthorId(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var observed=new HashSet<>(participants.activeMemberIds(recruitmentId));var ids=new TreeSet<Long>(observed);ids.add(actor);ids.add(author);
        for(long member:ids) members.findLocked(member).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var r=recruitments.findLocked(recruitmentId).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var active=participants.activeMembers(recruitmentId);
        var current=active.stream().map(p->p.getMember().getId()).collect(java.util.stream.Collectors.toSet());
        if(!current.equals(observed)) throw new BizException(CommonErrorCode.STATE_CHANGED);
        return new Group(r,active);
    }
    private static Result decode(String value) {var p=value.split("\\|",-1);return new Result(p[0],p[1],p[2]);}
}
