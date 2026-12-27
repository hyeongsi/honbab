package sihyeong.johbab.recruitment.application;

import java.time.*;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
import sihyeong.johbab.recruitment.api.RecruitmentController.*;
import sihyeong.johbab.idempotency.IdempotencyExecutor;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;
import sihyeong.johbab.recruitment.domain.entity.*;
import sihyeong.johbab.recruitment.infrastructure.*;

@Service
public class RecruitmentService {
    private final RecruitmentSafetyGate gate;
    private final RecruitmentAccessPolicy access;
    private final IdempotencyExecutor idempotency;
    private final RecruitmentRepository recruitments;
    private final RevisionRepository revisions;
    private final ApplicationRepository applications;
    private final RecruitmentMemberRepository members;
    private final RecruitmentAreaRepository areas;
    private final RecruitmentMemberAreaRepository memberAreas;
    public RecruitmentService(RecruitmentSafetyGate gate, RecruitmentRepository recruitments, RevisionRepository revisions, ApplicationRepository applications, RecruitmentMemberRepository members, RecruitmentAreaRepository areas, RecruitmentMemberAreaRepository memberAreas, IdempotencyExecutor idempotency, RecruitmentAccessPolicy access) {
        this.access=access; this.idempotency=idempotency; this.gate=gate; this.recruitments=recruitments; this.revisions=revisions; this.applications=applications; this.members=members; this.areas=areas; this.memberAreas=memberAreas;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Created create(long actor, String key, CreateRequest request) {
        gate.requireReady(actor,"CREATE_RECRUITMENT",key);
        return idempotency.execute(actor,"CREATE_RECRUITMENT",key,IdempotencyExecutor.fingerprint(request.title(),request.mealTerms().startAt(),request.mealTerms().endAt(),request.mealTerms().food(),request.areaId(),request.capacity(),request.description(),request.meetingPlace()),
            () -> createOnce(actor,request), r -> r.recruitmentId()+"|"+r.status()+"|"+r.revisionId(), encoded -> {var v=encoded.split("\\|",-1);return new Created(v[0],v[1],v[2]);});
    }
    private Created createOnce(long actor, CreateRequest request) {
        var start=request.mealTerms().startAt().toInstant(); var end=request.mealTerms().endAt().toInstant();
        if (!end.isAfter(start) || !start.isAfter(Instant.now())) throw new BizException(CommonErrorCode.BAD_REQUEST);
        var member=members.findById(actor).orElseThrow(()->new BizException(CommonErrorCode.UNAUTHORIZED));
        access.requireActive(actor);
        var area=areas.findById(request.areaId()).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if (!memberAreas.existsByMemberIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(actor,LocalDateTime.now(ZoneOffset.UTC).minusDays(90)) || !memberAreas.existsByMemberIdAndAreaId(actor,area.getId())) throw new BizException(CommonErrorCode.FORBIDDEN);
        var recruitment=recruitments.save(Recruitment.builder().createdById("member:"+actor).author(member).area(area).title(request.title().trim()).description(request.description()).meetingPlace(request.meetingPlace()).participantCapacity(request.capacity()).status(Recruitment.Status.OPEN).build());
        var revision=revisions.save(RecruitmentRevision.builder().createdById("member:"+actor).recruitment(recruitment).revisionNo(1).mealStart(LocalDateTime.ofInstant(start,ZoneOffset.UTC)).mealEnd(LocalDateTime.ofInstant(end,ZoneOffset.UTC)).food(request.mealTerms().food().trim()).build());
        return new Created(recruitment.getId().toString(),recruitment.getStatus().name(),revision.getId().toString());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Applied apply(long actor, String key, long id, ApplyRequest request) {
        gate.requireReady(actor,"APPLY_RECRUITMENT",key);
        long author = recruitments.findAuthorId(id).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        if (actor == author) throw new BizException(CommonErrorCode.FORBIDDEN);
        // Match block, restriction, and approval lock order before touching the recruitment.
        members.findLocked(Math.min(actor, author)).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        members.findLocked(Math.max(actor, author)).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        return idempotency.execute(actor,"APPLY_RECRUITMENT",key,IdempotencyExecutor.fingerprint(id,request.note(),request.revisionId()),
            () -> applyOnce(actor,id,request), r -> r.applicationId()+"|"+r.status()+"|"+r.confirmedRevisionId(), encoded -> {var v=encoded.split("\\|",-1);return new Applied(v[0],v[1],v[2]);});
    }
    private Applied applyOnce(long actor, long id, ApplyRequest request) {
        var recruitment=recruitments.findLocked(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        var member=members.findById(actor).orElseThrow(()->new BizException(CommonErrorCode.UNAUTHORIZED));
        var revision=revisions.findFirstByRecruitmentIdOrderByRevisionNoDesc(id).orElseThrow(()->new BizException(CommonErrorCode.NOT_FOUND));
        if (recruitment.getAuthor().getId().equals(actor)) throw new BizException(CommonErrorCode.FORBIDDEN);
        access.requireInteraction(actor,recruitment.getAuthor().getId());
        if (recruitment.getStatus()!=Recruitment.Status.OPEN || !revision.getId().equals(request.revisionId()) || !revision.getMealStart().isAfter(LocalDateTime.now(ZoneOffset.UTC)) || applications.existsByRecruitmentIdAndApplicantIdAndStatusIn(id,actor,List.of(RecruitmentApplication.Status.PENDING,RecruitmentApplication.Status.APPROVED,RecruitmentApplication.Status.REJECTED))) throw new BizException(CommonErrorCode.STATE_CHANGED);
        access.requireSelectedArea(actor,recruitment.getArea().getId());
        var result=applications.save(RecruitmentApplication.builder().createdById("member:"+actor).recruitment(recruitment).applicant(member).initialRevision(revision).confirmedRevision(revision).note(request.note()).status(RecruitmentApplication.Status.PENDING).build());
        return new Applied(result.getId().toString(),result.getStatus().name(),revision.getId().toString());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ApplicationResult cancel(long actor, String key, long applicationId) {
        gate.requireReady(actor, "CANCEL_APPLICATION", key);
        return idempotency.execute(actor,"CANCEL_APPLICATION",key,IdempotencyExecutor.fingerprint(applicationId),
            () -> cancelOnce(actor,applicationId), r -> r.applicationId()+"|"+r.status(), encoded -> {var v=encoded.split("\\|",-1);return new ApplicationResult(v[0],v[1]);});
    }
    private ApplicationResult cancelOnce(long actor, long applicationId) {
        var initial = applications.findById(applicationId).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        long recruitmentId = initial.getRecruitment().getId();
        recruitments.findLocked(recruitmentId).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        var application = applications.findLocked(applicationId).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        if (!application.getApplicant().getId().equals(actor)) throw new BizException(CommonErrorCode.NOT_FOUND);
        if (application.getStatus() != RecruitmentApplication.Status.PENDING) throw new BizException(CommonErrorCode.STATE_CHANGED);
        application.recordUpdatedBy("member:" + actor);
        application.cancelPending();
        return new ApplicationResult(application.getId().toString(), application.getStatus().name());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ApplicationResult reject(long actor, String key, long recruitmentId, long applicationId) {
        gate.requireReady(actor, "REJECT_APPLICATION", key);
        return idempotency.execute(actor,"REJECT_APPLICATION",key,IdempotencyExecutor.fingerprint(recruitmentId,applicationId),
            () -> rejectOnce(actor,recruitmentId,applicationId), r -> r.applicationId()+"|"+r.status(), encoded -> {var v=encoded.split("\\|",-1);return new ApplicationResult(v[0],v[1]);});
    }
    private ApplicationResult rejectOnce(long actor, long recruitmentId, long applicationId) {
        var recruitment = recruitments.findLocked(recruitmentId).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        if (!recruitment.getAuthor().getId().equals(actor)) throw new BizException(CommonErrorCode.NOT_FOUND);
        var application = applications.findLocked(applicationId).orElseThrow(() -> new BizException(CommonErrorCode.NOT_FOUND));
        if (!application.getRecruitment().getId().equals(recruitmentId)) throw new BizException(CommonErrorCode.NOT_FOUND);
        if (application.getStatus() != RecruitmentApplication.Status.PENDING) throw new BizException(CommonErrorCode.STATE_CHANGED);
        application.recordUpdatedBy("member:" + actor);
        application.rejectPending();
        return new ApplicationResult(application.getId().toString(), application.getStatus().name());
    }
}