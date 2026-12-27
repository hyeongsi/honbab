package sihyeong.johbab.auditdelivery;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import sihyeong.johbab.idempotency.IdempotencyRedactionAuditRepository;
class AuditDeliveryMailWorkerTest {
 final AuditDeliveryRepository events=mock(AuditDeliveryRepository.class);final IdempotencyRedactionAuditRepository audits=mock(IdempotencyRedactionAuditRepository.class);final AuditDeliveryAlertTransactions tx=mock(AuditDeliveryAlertTransactions.class);final JavaMailSender sender=mock(JavaMailSender.class);
 AuditDeliveryMailWorker create(boolean tls,boolean verify,String age){return new AuditDeliveryMailWorker(events,audits,tx,sender,"sender@example.test","ops@example.test",age,false,tls,tls,verify,true,"","smtp","5000","5000","5000");}
 @Test void requiresExplicitTlsIdentityAddressesAndThreshold(){assertThrows(IllegalArgumentException.class,()->create(false,true,"60"));assertThrows(IllegalArgumentException.class,()->create(true,false,"60"));assertThrows(IllegalArgumentException.class,()->create(true,true,""));assertDoesNotThrow(()->create(true,true,"60"));assertThrows(IllegalArgumentException.class,()->new AuditDeliveryMailWorker(events,audits,tx,sender,"sender@example.test","ops@example.test","60",false,true,true,true,true,"*","smtp","5000","5000","5000"));}
 @Test void acceptedMeansSmtpAcceptanceAndContainsNoAuditContent(){when(events.overdue(any(),any())).thenReturn(1L);when(tx.claim(any())).thenReturn("claim");create(true,true,"60").runOnce();var m=ArgumentCaptor.forClass(SimpleMailMessage.class);verify(sender).send(m.capture());assertEquals("ops@example.test",m.getValue().getTo()[0]);assertFalse(m.getValue().getText().contains("token"));verify(tx).accepted(eq("claim"),any());}
 @Test void uncertainFailureNeverImmediatelyRetries(){when(events.overdue(any(),any())).thenReturn(1L);when(tx.claim(any())).thenReturn("claim").thenReturn(null);doThrow(new MailSendException("unknown")).when(sender).send(any(SimpleMailMessage.class));var worker=create(true,true,"60");worker.runOnce();worker.runOnce();verify(tx).unknown(eq("claim"),any());verify(sender,times(1)).send(any(SimpleMailMessage.class));verify(tx,never()).notSubmitted(anyString(),any());}
 @Test void confirmedPreconnectionFailureCanRetry(){when(events.overdue(any(),any())).thenReturn(1L);when(tx.claim(any())).thenReturn("claim");doThrow(new MailSendException("connect",new java.net.ConnectException())).when(sender).send(any(SimpleMailMessage.class));create(true,true,"60").runOnce();verify(tx).notSubmitted(eq("claim"),any());verify(tx,never()).accepted(anyString(),any());}
 @Test void stateNeverRepeatsAmbiguousAlertAutomatically(){var now=LocalDateTime.now(ZoneOffset.UTC);var a=new AuditDeliveryAlert("DELIVERY",now);assertTrue(a.claim("a",now));a.unknown("a",now);assertFalse(a.claim("b",now));a.healthy(now);assertEquals(AuditDeliveryAlert.Status.UNKNOWN,a.getStatus());assertTrue(a.rearm(now));assertTrue(a.claim("b",now));a.accepted("b",now);assertFalse(a.claim("c",now));a.healthy(now);assertTrue(a.claim("c",now));}
}
