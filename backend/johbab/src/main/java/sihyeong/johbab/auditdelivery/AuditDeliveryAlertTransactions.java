package sihyeong.johbab.auditdelivery;
import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class AuditDeliveryAlertTransactions {
 public static final String KEY="DELIVERY";
 private final AuditDeliveryAlertRepository alerts;
 public AuditDeliveryAlertTransactions(AuditDeliveryAlertRepository alerts){this.alerts=alerts;}
 private AuditDeliveryAlert locked(){return alerts.locked(KEY).orElseThrow(()->new IllegalStateException("Missing alert state migration"));}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public String claim(LocalDateTime now){var a=locked();var token=UUID.randomUUID().toString();return a.claim(token,now)?token:null;}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void accepted(String token,LocalDateTime now){locked().accepted(token,now);}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void unknown(String token,LocalDateTime now){locked().unknown(token,now);}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void notSubmitted(String token,LocalDateTime now){locked().notSubmitted(token,now);}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void stale(LocalDateTime before,LocalDateTime now){locked().stale(before,now);}
 @Transactional(propagation=Propagation.REQUIRES_NEW) public void healthy(LocalDateTime now){locked().healthy(now);}
 @Transactional public boolean rearm(LocalDateTime now){return locked().rearm(now);}
}
