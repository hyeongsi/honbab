package sihyeong.johbab.idempotency;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.safety.RecruitmentAccessPolicy;
class IdempotencyRedactionPolicyTest {
 JwtAuthenticationToken operator(){var jwt=Jwt.withTokenValue("test").header("alg","none").subject("test").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();return new JwtAuthenticationToken(jwt,List.of(),"7");}
 @Test void missingPolicyOrDisabledOrUntrustedPrincipalFailsClosed(){
  var records=mock(IdempotencyRepository.class);var items=mock(IdempotencyBatchItemProcessor.class);var audit=mock(IdempotencyRedactionAuditWriter.class);var access=mock(RecruitmentAccessPolicy.class);var audits=mock(IdempotencyRedactionAuditRepository.class);var guard=mock(IdempotencyAuditGuard.class);
  var missing=new IdempotencyRedactionBatch(records,items,audit,audits,guard,access,true,"7","");
  assertEquals(503,assertThrows(BizException.class,()->missing.run(operator(),0,10)).getErrorCode().getStatus().value());
  var disabled=new IdempotencyRedactionBatch(records,items,audit,audits,guard,access,false,"7","30");
  assertEquals(503,assertThrows(BizException.class,()->disabled.run(operator(),0,10)).getErrorCode().getStatus().value());
  assertEquals(401,assertThrows(BizException.class,()->disabled.run(()->"7",0,10)).getErrorCode().getStatus().value());
  when(access.isRestricted(7)).thenReturn(true);assertEquals(403,assertThrows(BizException.class,()->disabled.run(operator(),0,10)).getErrorCode().getStatus().value());
  verifyNoInteractions(records,items);
 }
}
