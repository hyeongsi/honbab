package sihyeong.johbab.safety;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.PageRequest;
import org.springframework.mail.MailAuthenticationException;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
@Configuration
@EnableScheduling
@ConditionalOnProperty(name="app.restriction-alert-mail.enabled",havingValue="true")
public class RestrictionAlertMailWorker {
    private static final Logger log=LoggerFactory.getLogger(RestrictionAlertMailWorker.class);
    private final RestrictionRecoveryAlertRepository alerts;
    private final RestrictionAlertDeliveryTransactions tx;
    private final JavaMailSender sender;
    private final String from,to;
    public RestrictionAlertMailWorker(RestrictionRecoveryAlertRepository alerts,RestrictionAlertDeliveryTransactions tx,JavaMailSender sender,@Value("${app.restriction-alert-mail.from}") String from,@Value("${app.restriction-alert-mail.to}") String to){
        if(from.isBlank() || to.isBlank())throw new IllegalArgumentException("mail sender and recipient are required");
        this.alerts=alerts;this.tx=tx;this.sender=sender;this.from=from;this.to=to;
    }
    @Scheduled(fixedDelayString="${app.restriction-alert-mail.poll-ms:30000}")
    public void run(){
        var now=LocalDateTime.now(ZoneOffset.UTC);var page=PageRequest.of(0,50);
        for(long id:alerts.stale(RestrictionRecoveryAlert.DeliveryStatus.SENDING,now.minusMinutes(10),page))tx.expireClaim(id,now.minusMinutes(10));
        for(long id:alerts.due(List.of(RestrictionRecoveryAlert.DeliveryStatus.WAITING_CONFIGURATION,RestrictionRecoveryAlert.DeliveryStatus.RETRY),now,page))deliver(id,now);
    }
    private boolean connectionFailed(Throwable error){
        for(Throwable cause=error;cause!=null;cause=cause.getCause()) {
            if(cause instanceof java.net.ConnectException || cause instanceof java.net.UnknownHostException) return true;
            if(cause.getCause()==cause) break;
        }
        return false;
    }
    void deliver(long id,LocalDateTime now){
        if(!tx.claim(id,now))return;
        try {
            var message=new SimpleMailMessage();message.setFrom(from);message.setTo(to);
            message.setSubject("이용 제한 후속 처리 확인 필요");
            message.setText("이용 제한 후속 처리에 실패했습니다. 운영 화면에서 확인해 주세요.");
            sender.send(message);
        } catch(MailAuthenticationException ex) {tx.failed(id,LocalDateTime.now(ZoneOffset.UTC));return;}
        catch(RuntimeException ex) {
            if(connectionFailed(ex)) tx.failed(id,LocalDateTime.now(ZoneOffset.UTC));
            else {log.warn("운영 알림 발송 결과 확인 필요: {}",id);tx.unknown(id);}
            return;
        }
        // 수락 기록 실패 시 SENDING을 유지하고 복구 작업이 UNKNOWN으로 전환한다.
        tx.accepted(id);
    }
}
