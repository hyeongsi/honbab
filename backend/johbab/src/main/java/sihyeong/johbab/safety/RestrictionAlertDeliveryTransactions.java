package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class RestrictionAlertDeliveryTransactions {
    private final RestrictionRecoveryAlertRepository alerts;
    public RestrictionAlertDeliveryTransactions(RestrictionRecoveryAlertRepository alerts){this.alerts=alerts;}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public boolean claim(long id,LocalDateTime now){return alerts.findLocked(id).map(a->a.claim(now)).orElse(false);}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void accepted(long id){alerts.findLocked(id).ifPresent(RestrictionRecoveryAlert::accepted);}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void failed(long id,LocalDateTime now){alerts.findLocked(id).ifPresent(a->a.failed(now));}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void unknown(long id){alerts.findLocked(id).ifPresent(RestrictionRecoveryAlert::unknown);}
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void expireClaim(long id,LocalDateTime before){alerts.findLocked(id).ifPresent(a->{if(a.getDeliveryStatus()==RestrictionRecoveryAlert.DeliveryStatus.SENDING && a.getClaimedAt()!=null && a.getClaimedAt().isBefore(before))a.unknown();});}
}
