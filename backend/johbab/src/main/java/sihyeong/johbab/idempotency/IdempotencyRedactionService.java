package sihyeong.johbab.idempotency;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

/** Internal item primitive; the operator batch records each successful change in the same transaction. */
@Service
public class IdempotencyRedactionService {
    private final IdempotencyRepository records;
    private final RecruitmentMemberRepository members;
    private final boolean enabled;
    public IdempotencyRedactionService(IdempotencyRepository records,RecruitmentMemberRepository members,@Value("${app.idempotency.redaction.enabled:false}") boolean enabled){this.records=records;this.members=members;this.enabled=enabled;}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public boolean redact(long id,long memberId,LocalDateTime cutoff){
        if(!enabled) throw new IllegalStateException("Idempotency redaction is disabled");
        if(id<=0 || memberId<=0 || cutoff==null || cutoff.isAfter(LocalDateTime.now(ZoneOffset.UTC))) throw new IllegalArgumentException("Invalid redaction request");
        // Same actor lock as execute; never delete the key or race an in-flight replay.
        if(members.findLocked(memberId).isEmpty()) return false;
        var record=records.findLockedById(id).orElse(null);
        return record!=null && record.getMemberId().equals(memberId) && record.redactBefore(cutoff);
    }
}
