package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
@Service
public class RestrictionCancellationCoordinator {
    public record RestrictionIssued(long id) {}
    private static final Logger log=LoggerFactory.getLogger(RestrictionCancellationCoordinator.class);
    private final RestrictionCancellationProcessor processor;
    private final RestrictionCancellationLedger ledger;
    public RestrictionCancellationCoordinator(RestrictionCancellationProcessor processor,RestrictionCancellationLedger ledger){this.processor=processor;this.ledger=ledger;}
    @TransactionalEventListener(phase=TransactionPhase.AFTER_COMMIT)
    public void afterIssue(RestrictionIssued event){attempt(event.id(),LocalDateTime.now(ZoneOffset.UTC));}
    public void attempt(long id,LocalDateTime now){
        try {processor.process(id,now);}
        catch(RuntimeException ex) {
            log.warn("제한 후속 취소 실패: 제한 식별자 {}",id);
            try { ledger.recordFailure(id,now); }
            catch(RuntimeException ledgerFailure) { log.error("제한 취소 실패 기록 불가: 제한 식별자 {}",id); }
        }
    }
}
