package sihyeong.johbab.auth;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:auth_logging;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop"})
class SecurityAuthenticationHttpTest {
 @LocalServerPort int port;
 @org.springframework.test.context.bean.override.mockito.MockitoBean sihyeong.johbab.idempotency.IdempotencyAuditGuard guard;
 @org.springframework.beans.factory.annotation.Autowired sihyeong.johbab.auditdelivery.AuditDeliveryRepository delivery;
 @Test void actualSecurityFilterLogsNoCredentials() throws Exception {
  var logger=(Logger)LoggerFactory.getLogger(SecurityAuthenticationEntryPoint.class);var appender=new ListAppender<ILoggingEvent>();appender.start();logger.addAppender(appender);
  try{var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1/operator/idempotency-redactions/audits?secret=query-value")).header("Authorization","Bearer hidden-token").GET().build();var response=HttpClient.newHttpClient().send(request,HttpResponse.BodyHandlers.ofString());assertTrue(response.statusCode()==401||response.statusCode()==403);
   var log=appender.list.stream().map(ILoggingEvent::getFormattedMessage).filter(s->s.contains("AUTHENTICATION_FAILURE")).findFirst().orElseThrow();assertTrue(log.contains("IDEMPOTENCY_OPERATOR"));assertFalse(log.contains("hidden-token"));assertFalse(log.contains("query-value"));
   var event=delivery.findAll().getFirst();assertEquals("AUTHENTICATION_FAILURE",event.getCategory());assertFalse(event.getPayload().contains("hidden-token"));assertFalse(event.getPayload().contains("query-value"));
  }finally{logger.detachAppender(appender);appender.stop();}
 }
}
