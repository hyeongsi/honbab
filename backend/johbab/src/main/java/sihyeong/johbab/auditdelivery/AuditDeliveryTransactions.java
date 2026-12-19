package sihyeong.johbab.auditdelivery;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
@Service
public class AuditDeliveryTransactions {
 public record Claim(long id,String token,ImmutableAuditDestination.Envelope event){}
 private final AuditDeliveryRepository events;
 public AuditDeliveryTransactions(AuditDeliveryRepository events){this.events=events;}
 private ImmutableAuditDestination.Envelope envelope(AuditDeliveryEvent e){return new ImmutableAuditDestination.Envelope(e.getEventId(),e.getCategory(),e.getPayload(),e.getCreatedAt().atOffset(ZoneOffset.UTC).toString());}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public Claim claim(long id,LocalDateTime now){var e=events.locked(id).orElse(null);String token=UUID.randomUUID().toString();if(e==null || !e.claim(token,now))return null;return new Claim(id,token,envelope(e));}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void uncertain(long id,String token,LocalDateTime now){events.locked(id).ifPresent(e->e.uncertain(token,now));}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void notSubmitted(long id,String token,LocalDateTime next){events.locked(id).ifPresent(e->e.notSubmitted(token,next));}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void stale(long id,LocalDateTime before,LocalDateTime now){events.locked(id).ifPresent(e->e.stale(before,now));}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void verifiedClaim(long id,String token,LocalDateTime now,String reference,LocalDateTime until){events.locked(id).ifPresent(e->e.verifiedClaim(token,now,reference,until));}
 @Transactional(readOnly=true,propagation=Propagation.REQUIRES_NEW)
 public ImmutableAuditDestination.Envelope unknown(long id){var e=events.findById(id).orElse(null);return e!=null && e.getStatus()==AuditDeliveryEvent.Status.UNKNOWN?envelope(e):null;}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void verifiedUnknown(long id,LocalDateTime now,String reference,LocalDateTime until){events.locked(id).ifPresent(e->e.verifiedUnknown(now,reference,until));}
 @Transactional(propagation=Propagation.REQUIRES_NEW)
 public void deferUnknown(long id,LocalDateTime next){events.locked(id).ifPresent(e->e.deferUnknown(next));}
}
