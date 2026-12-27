package sihyeong.johbab.auditdelivery;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
@Configuration @EnableScheduling
@ConditionalOnProperty(name="app.security-audit-delivery.enabled",havingValue="true")
public class AuditDeliveryScheduler {
 private final AuditDeliveryWorker worker;
 public AuditDeliveryScheduler(AuditDeliveryWorker worker){this.worker=worker;}
 @Scheduled(fixedDelayString="${app.security-audit-delivery.poll-ms:30000}") public void run(){try{worker.runOnce();}catch(RuntimeException e){org.slf4j.LoggerFactory.getLogger(AuditDeliveryScheduler.class).error("event=SECURITY_AUDIT_DELIVERY_WORKER_FAILURE");}}
}
