package sihyeong.johbab.auditdelivery;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import sihyeong.johbab.idempotency.IdempotencyRedactionAuditRepository;
@Configuration @EnableScheduling
@ConditionalOnProperty(name="app.security-audit-alert.email.enabled",havingValue="true")
public class AuditDeliveryMailWorker {
 private static final Logger log=LoggerFactory.getLogger(AuditDeliveryMailWorker.class);
 private final AuditDeliveryRepository events;private final IdempotencyRedactionAuditRepository audits;private final AuditDeliveryAlertTransactions tx;private final JavaMailSender sender;
 private final String from,to;private final long ageSeconds;
 public AuditDeliveryMailWorker(AuditDeliveryRepository events,IdempotencyRedactionAuditRepository audits,AuditDeliveryAlertTransactions tx,JavaMailSender sender,
  @Value("${app.security-audit-alert.email.from:}") String from,@Value("${app.security-audit-alert.email.to:}") String to,@Value("${app.security-audit-alert.email.min-age-seconds:}") String age,
  @Value("${spring.mail.properties.mail.smtp.ssl.enable:false}") boolean ssl,@Value("${spring.mail.properties.mail.smtp.starttls.enable:false}") boolean starttls,@Value("${spring.mail.properties.mail.smtp.starttls.required:false}") boolean required,
  @Value("${spring.mail.properties.mail.smtp.ssl.checkserveridentity:false}") boolean checkIdentity,@Value("${spring.mail.properties.mail.smtp.auth:false}") boolean auth,
  @Value("${spring.mail.properties.mail.smtp.ssl.trust:}") String trustOverride,@Value("${spring.mail.protocol:smtp}") String protocol,
  @Value("${spring.mail.properties.mail.smtp.connectiontimeout:}") String connectionTimeout,@Value("${spring.mail.properties.mail.smtp.timeout:}") String readTimeout,@Value("${spring.mail.properties.mail.smtp.writetimeout:}") String writeTimeout){
  this.events=events;this.audits=audits;this.tx=tx;this.sender=sender;this.from=from;this.to=to;
  if(from.isBlank()||to.isBlank()||from.contains("\n")||from.contains("\r")||to.contains("\n")||to.contains("\r")||!(ssl||(starttls&&required))||!checkIdentity||!auth||!trustOverride.isBlank()||!protocol.equals("smtp"))throw new IllegalArgumentException("Explicit email addresses and mandatory TLS are required");
  try{var f=new jakarta.mail.internet.InternetAddress(from,true);f.validate();var t=new jakarta.mail.internet.InternetAddress(to,true);t.validate();long n=Long.parseLong(age);if(Integer.parseInt(connectionTimeout)<1||Integer.parseInt(readTimeout)<1||Integer.parseInt(writeTimeout)<1)throw new IllegalArgumentException();if(n<1||n>31536000)throw new IllegalArgumentException();this.ageSeconds=n;}catch(Exception ex){throw new IllegalArgumentException("Explicit valid recipient and alert threshold are required");}
 }
 @Scheduled(fixedDelayString="${app.security-audit-alert.email.poll-ms:30000}") public void run(){try{runOnce();}catch(RuntimeException e){log.error("event=SECURITY_AUDIT_ALERT_MONITOR_FAILURE");}}
 public void runOnce(){
  var now=LocalDateTime.now(ZoneOffset.UTC);tx.stale(now.minusMinutes(5),now);var before=now.minusSeconds(ageSeconds);
  boolean overdue=events.overdue(AuditDeliveryEvent.Status.VERIFIED,before)>0 || audits.countUndeliveredBefore(before)>0 || events.receiptProblems(AuditDeliveryEvent.Status.VERIFIED,before,now)>0;
  if(!overdue){tx.healthy(now);return;}var token=tx.claim(now);if(token==null)return;
  try{var message=new SimpleMailMessage();message.setFrom(from);message.setTo(to);message.setSubject("보안 감사 전달 확인 필요");message.setText("보안 감사 전달이 지연되고 있습니다. 운영 상태를 확인해 주세요.");sender.send(message);}
  catch(MailAuthenticationException e){tx.notSubmitted(token,LocalDateTime.now(ZoneOffset.UTC));log.error("event=SECURITY_AUDIT_ALERT_RETRY");return;}
  catch(RuntimeException e){if(connectionFailed(e)){tx.notSubmitted(token,LocalDateTime.now(ZoneOffset.UTC));log.error("event=SECURITY_AUDIT_ALERT_RETRY");}else{tx.unknown(token,LocalDateTime.now(ZoneOffset.UTC));log.error("event=SECURITY_AUDIT_ALERT_UNKNOWN");}return;}
  tx.accepted(token,LocalDateTime.now(ZoneOffset.UTC));
 }
 private boolean connectionFailed(Throwable e){for(Throwable c=e;c!=null;c=c.getCause()){if(c instanceof java.net.ConnectException||c instanceof java.net.UnknownHostException)return true;if(c.getCause()==c)break;}return false;}
}
