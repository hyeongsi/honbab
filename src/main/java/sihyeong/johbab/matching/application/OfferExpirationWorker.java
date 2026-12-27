package sihyeong.johbab.matching.application;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.offer-expiration.enabled",havingValue="true")
public class OfferExpirationWorker {
    private final MealOfferRepository offers;
    private final OfferLifecycleService service;
    private long cursor;
    private Long upperBound;
    public OfferExpirationWorker(MealOfferRepository offers,OfferLifecycleService service){this.offers=offers;this.service=service;}

    @Scheduled(fixedDelayString="${app.offer-expiration.poll-ms:30000}")
    public synchronized void run() {
        var now=LocalDateTime.now(ZoneOffset.UTC);
        try {
            if(upperBound==null) {
                upperBound=offers.maxDueId(now);
                cursor=0;
                if(upperBound==null) return;
            }
            var ids=offers.dueIds(now,cursor,upperBound,PageRequest.of(0,50));
            if(ids.isEmpty()){upperBound=null;cursor=0;return;}
            for(long id:ids) {
                try {service.expireOne(id,now);}
                catch(RuntimeException ex){org.slf4j.LoggerFactory.getLogger(OfferExpirationWorker.class).warn("event=OFFER_EXPIRATION_FAILED");}
                cursor=id;
            }
            if(cursor>=upperBound){upperBound=null;cursor=0;}
        } catch(RuntimeException ex) {
            // Preserve the cursor on lookup failure; a later invocation resumes the same sweep.
            org.slf4j.LoggerFactory.getLogger(OfferExpirationWorker.class).warn("event=OFFER_EXPIRATION_SCAN_FAILED");
        }
    }
}
