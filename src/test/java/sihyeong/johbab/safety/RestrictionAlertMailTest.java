package sihyeong.johbab.safety;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import sihyeong.johbab.member.domain.entity.Member;
class RestrictionAlertMailTest {
    @Test void retriesKnownFailuresAtOneFiveTenMinutesAndThenStops(){
        var now=LocalDateTime.of(2026,1,1,0,0);var a=RestrictionRecoveryAlert.create(mock(MemberRestriction.class),RestrictionRecoveryAlert.Kind.INITIAL_FAILURE,now);
        assertTrue(a.claim(now));a.failed(now);assertEquals(now.plusMinutes(1),a.getNextAttemptAt());assertFalse(a.claim(now));
        assertTrue(a.claim(now.plusMinutes(1)));a.failed(now.plusMinutes(1));assertEquals(now.plusMinutes(6),a.getNextAttemptAt());
        assertTrue(a.claim(now.plusMinutes(6)));a.failed(now.plusMinutes(6));assertEquals(now.plusMinutes(16),a.getNextAttemptAt());
        assertTrue(a.claim(now.plusMinutes(16)));a.failed(now.plusMinutes(16));assertEquals(RestrictionRecoveryAlert.DeliveryStatus.FAILED,a.getDeliveryStatus());assertFalse(a.claim(now.plusDays(1)));
    }
    @Test void unknownOutcomeIsNotRetried(){
        var now=LocalDateTime.now();var a=RestrictionRecoveryAlert.create(mock(MemberRestriction.class),RestrictionRecoveryAlert.Kind.FINAL_FAILURE,now);
        assertTrue(a.claim(now));a.unknown();assertFalse(a.claim(now.plusDays(1)));assertEquals(RestrictionRecoveryAlert.DeliveryStatus.UNKNOWN,a.getDeliveryStatus());
    }
    @Test void smtpResultsAreRecordedWithoutSensitiveContent(){
        var repo=mock(RestrictionRecoveryAlertRepository.class);var tx=mock(RestrictionAlertDeliveryTransactions.class);var sender=mock(JavaMailSender.class);
        when(tx.claim(anyLong(),any())).thenReturn(true);var worker=new RestrictionAlertMailWorker(repo,tx,sender,"from@example.test","to@example.test");var now=LocalDateTime.now();
        worker.deliver(1,now);verify(tx).accepted(1);var msg=org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);verify(sender).send(msg.capture());assertFalse(msg.getValue().getText().contains("1"));
        doThrow(new MailAuthenticationException("test")).when(sender).send(any(SimpleMailMessage.class));worker.deliver(2,now);verify(tx).failed(eq(2L),any());
        doThrow(new MailSendException("unknown")).when(sender).send(any(SimpleMailMessage.class));worker.deliver(3,now);verify(tx).unknown(3);
        doThrow(new MailSendException("connect",new java.net.ConnectException())).when(sender).send(any(SimpleMailMessage.class));worker.deliver(4,now);verify(tx).failed(eq(4L),any());
    }
}
