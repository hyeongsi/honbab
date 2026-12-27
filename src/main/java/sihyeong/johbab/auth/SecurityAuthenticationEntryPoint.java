package sihyeong.johbab.auth;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
/** Only fixed event categories are logged: never credentials, URLs, identifiers or exception messages. */
@Component
public class SecurityAuthenticationEntryPoint implements AuthenticationEntryPoint {
 private static final Logger log=LoggerFactory.getLogger(SecurityAuthenticationEntryPoint.class);
 private final sihyeong.johbab.auditdelivery.AuditDeliveryRecorder delivery;
 public SecurityAuthenticationEntryPoint(sihyeong.johbab.auditdelivery.AuditDeliveryRecorder delivery){this.delivery=delivery;}
 private final BearerTokenAuthenticationEntryPoint delegate=new BearerTokenAuthenticationEntryPoint();
 @Override public void commence(HttpServletRequest request,HttpServletResponse response,AuthenticationException exception) throws IOException {
   String path=request.getServletPath();
   String area=path!=null && path.startsWith("/api/v1/operator/idempotency-redactions/")?"IDEMPOTENCY_OPERATOR":"OTHER";
   log.warn("event=AUTHENTICATION_FAILURE area={}",area);
   try {delivery.authenticationFailure(area);} catch(RuntimeException e){log.error("event=SECURITY_AUDIT_EVENT_PERSISTENCE_FAILURE");}
   delegate.commence(request,response,exception);
 }
}
