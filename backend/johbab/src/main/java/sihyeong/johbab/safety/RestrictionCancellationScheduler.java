package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.restriction-cancellation-worker.enabled",havingValue="true")
public class RestrictionCancellationScheduler {
    private final MemberRestrictionRepository restrictions;
    private final RestrictionCancellationCoordinator coordinator;
    public RestrictionCancellationScheduler(MemberRestrictionRepository restrictions,RestrictionCancellationCoordinator coordinator){this.restrictions=restrictions;this.coordinator=coordinator;}
    @Scheduled(fixedDelayString="${app.restriction-cancellation-worker.poll-ms:30000}")
    public void run(){var now=LocalDateTime.now(ZoneOffset.UTC);for(long id:restrictions.dueCancellations(now,PageRequest.of(0,50)))coordinator.attempt(id,now);}
}
