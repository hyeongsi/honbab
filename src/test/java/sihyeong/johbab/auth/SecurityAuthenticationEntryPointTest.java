package sihyeong.johbab.auth;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
class SecurityAuthenticationEntryPointTest {
 @Test void logsOnlyFixedCategoriesAndNeverSecretsOrInput() throws Exception {
  var logger=(Logger)LoggerFactory.getLogger(SecurityAuthenticationEntryPoint.class);var appender=new ListAppender<ILoggingEvent>();appender.start();logger.addAppender(appender);
  try{var request=new MockHttpServletRequest();request.setServletPath("/api/v1/operator/idempotency-redactions/runs");request.setQueryString("token=secret-query");request.addHeader("Authorization","Bearer secret-token");var response=new MockHttpServletResponse();
   new SecurityAuthenticationEntryPoint(org.mockito.Mockito.mock(sihyeong.johbab.auditdelivery.AuditDeliveryRecorder.class)).commence(request,response,new BadCredentialsException("secret-error"));assertEquals(401,response.getStatus());
   var message=appender.list.getFirst().getFormattedMessage();assertTrue(message.contains("AUTHENTICATION_FAILURE"));assertTrue(message.contains("IDEMPOTENCY_OPERATOR"));assertFalse(message.contains("secret"));assertFalse(message.contains("token="));
  }finally{logger.detachAppender(appender);appender.stop();}
 }
 @Test void deliveryPersistenceFailureStillRejectsAuthentication() throws Exception {
  var recorder=org.mockito.Mockito.mock(sihyeong.johbab.auditdelivery.AuditDeliveryRecorder.class);org.mockito.Mockito.doThrow(new IllegalStateException("hidden-secret")).when(recorder).authenticationFailure("OTHER");
  var logger=(Logger)LoggerFactory.getLogger(SecurityAuthenticationEntryPoint.class);var appender=new ListAppender<ILoggingEvent>();appender.start();logger.addAppender(appender);
  try{var request=new MockHttpServletRequest();request.setServletPath("/api/test");var response=new MockHttpServletResponse();new SecurityAuthenticationEntryPoint(recorder).commence(request,response,new BadCredentialsException("hidden-secret"));
   assertEquals(401,response.getStatus());assertTrue(appender.list.stream().anyMatch(e->e.getFormattedMessage().contains("SECURITY_AUDIT_EVENT_PERSISTENCE_FAILURE")));assertFalse(appender.list.stream().anyMatch(e->e.getFormattedMessage().contains("hidden-secret")));
  }finally{logger.detachAppender(appender);appender.stop();}
 }
}
