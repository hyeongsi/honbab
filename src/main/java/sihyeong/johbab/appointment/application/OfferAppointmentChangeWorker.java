package sihyeong.johbab.appointment.application;

import java.time.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.*;
import sihyeong.johbab.appointment.infrastructure.OfferAppointmentChangeRepository;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.offer-change-expiration.enabled",havingValue="true")
public class OfferAppointmentChangeWorker {
    private final OfferAppointmentChangeRepository changes; private final OfferAppointmentChangeService service; private long cursor;
    public OfferAppointmentChangeWorker(OfferAppointmentChangeRepository changes,OfferAppointmentChangeService service){this.changes=changes;this.service=service;}
    @Scheduled(fixedDelayString="${app.offer-change-expiration.poll-ms:30000}")
    public synchronized void run(){
        try {
            var ids=changes.dueIds(LocalDateTime.now(ZoneOffset.UTC),cursor,PageRequest.of(0,50));
            if(ids.isEmpty()){cursor=0;return;}
            for(long id:ids){try{service.expire(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(OfferAppointmentChangeWorker.class).warn("event=OFFER_CHANGE_EXPIRATION_FAILED");}cursor=id;}
        }catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(OfferAppointmentChangeWorker.class).warn("event=OFFER_CHANGE_SCAN_FAILED");}
    }
}
