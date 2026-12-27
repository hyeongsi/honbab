package sihyeong.johbab.recruitment.application;
import java.time.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.*;
import sihyeong.johbab.recruitment.infrastructure.ChangeProposalRepository;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.change-deadline.enabled",havingValue="true")
public class ChangeDeadlineWorker {
    private final ChangeProposalRepository proposals;
    private final ChangeTermsService service;
    private long cursor; private Long upperBound;
    public ChangeDeadlineWorker(ChangeProposalRepository proposals,ChangeTermsService service){this.proposals=proposals;this.service=service;}
    @Scheduled(fixedDelayString="${app.change-deadline.poll-ms:30000}")
    public synchronized void run() {
        try {
            var threshold=LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10);
            if(upperBound==null){upperBound=proposals.maxRelevantId(threshold);cursor=0;if(upperBound==null)return;}
            var ids=proposals.relevantIds(threshold,cursor,upperBound,PageRequest.of(0,50));
            if(ids.isEmpty()){upperBound=null;cursor=0;return;}
            for(long id:ids){try{service.processDue(id);}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(ChangeDeadlineWorker.class).warn("event=CHANGE_DEADLINE_FAILED");}cursor=id;}
            if(cursor>=upperBound){upperBound=null;cursor=0;}
        } catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(ChangeDeadlineWorker.class).warn("event=CHANGE_DEADLINE_SCAN_FAILED");}
    }
}
