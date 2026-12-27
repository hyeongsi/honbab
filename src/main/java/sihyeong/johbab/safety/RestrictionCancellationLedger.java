package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class RestrictionCancellationLedger {
    private final MemberRestrictionRepository restrictions;
    private final RestrictionRecoveryAlertRepository alerts;
    public RestrictionCancellationLedger(MemberRestrictionRepository restrictions,RestrictionRecoveryAlertRepository alerts){this.restrictions=restrictions;this.alerts=alerts;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void recordFailure(long id,LocalDateTime now){
        var r=restrictions.findLocked(id).orElseThrow();
        if(!r.isActive() || r.getCancellationStatus()!=MemberRestriction.CancellationStatus.PENDING || (r.getCancellationNextAt()!=null && r.getCancellationNextAt().isAfter(now))) return;
        r.cancellationFailed(now);
        if(r.getCancellationFailures()==1) alerts.save(RestrictionRecoveryAlert.create(r,RestrictionRecoveryAlert.Kind.INITIAL_FAILURE,now));
        if(r.getCancellationStatus()==MemberRestriction.CancellationStatus.REVIEW) alerts.save(RestrictionRecoveryAlert.create(r,RestrictionRecoveryAlert.Kind.FINAL_FAILURE,now));
    }
}
