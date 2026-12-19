package sihyeong.johbab.idempotency;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.List;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:idem_batch;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","app.idempotency.redaction.enabled=true","app.idempotency.redaction.operator-member-ids=100","app.idempotency.redaction.retention-days=1"})
@Import(IdempotencyRedactionBatchTest.TestAuth.class)
class IdempotencyRedactionBatchTest {
 @LocalServerPort int port; @Autowired JdbcTemplate jdbc; @Autowired RecruitmentMemberRepository members; @Autowired IdempotencyRepository records;
 @org.springframework.test.context.bean.override.mockito.MockitoBean IdempotencyAuditGuard guard;
 @MockitoSpyBean IdempotencyRedactionAuditRepository audits; @Autowired IdempotencyRedactionBatch batch; @Autowired IdempotencyAlertAdmin alertAdmin; @Autowired sihyeong.johbab.auditdelivery.AuditDeliveryAlertRepository alertStates;
 @TestConfiguration static class TestAuth {
  @Bean @Order(0) SecurityFilterChain testChain(HttpSecurity http)throws Exception {
   return http.securityMatcher("/api/v1/operator/idempotency-redactions/**").csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().authenticated()).addFilterBefore(new OncePerRequestFilter(){
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws java.io.IOException,ServletException{
     var h=req.getHeader("Authorization");if(h!=null && h.matches("Bearer [0-9]+")){var id=h.substring(7);var jwt=Jwt.withTokenValue("test").header("alg","none").subject(id).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(),id));}chain.doFilter(req,res);
    }
   },AnonymousAuthenticationFilter.class).build();
  }
 }
 IdempotencyRecord old(String suffix){var m=members.saveAndFlush(Member.builder().createdById("test").nickname("대상").build());var r=records.saveAndFlush(new IdempotencyRecord(m.getId(),"SEND_CHAT",suffix.repeat(64),"a".repeat(64),"private-result"));jdbc.update("update TB_API_IDEMPOTENCY set created_at=? where id=?",LocalDateTime.now().minusDays(3),r.getId());return r;}
 HttpResponse<String> run(String actor,String query)throws Exception{var builder=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1/operator/idempotency-redactions/runs"+query)).POST(HttpRequest.BodyPublishers.noBody());if(actor!=null)builder.header("Authorization","Bearer "+actor);return HttpClient.newHttpClient().send(builder.build(),HttpResponse.BodyHandlers.ofString());}
 @Test void authorizationCursorAndAudit() throws Exception {
  var first=old("b");var second=old("c");var fresh=records.saveAndFlush(new IdempotencyRecord(first.getMemberId(),"SEND_CHAT","d".repeat(64),"a".repeat(64),"fresh"));
  assertTrue(List.of(401,403).contains(run(null,"?limit=1").statusCode()));assertEquals(403,run("101","?limit=1").statusCode());
  var r=run("100","?limit=1&afterId="+(first.getId()-1));assertEquals(200,r.statusCode());assertTrue(r.body().contains("\"redacted\":1"));assertTrue(r.body().contains("\"hasMore\":true"));
  assertNull(records.findById(first.getId()).orElseThrow().getResultValue());assertEquals("private-result",records.findById(second.getId()).orElseThrow().getResultValue());assertEquals("fresh",records.findById(fresh.getId()).orElseThrow().getResultValue());
  var next=run("100","?limit=1&afterId="+first.getId());assertEquals(200,next.statusCode());assertNull(records.findById(second.getId()).orElseThrow().getResultValue());
  var auditUri=URI.create("http://127.0.0.1:"+port+"/api/v1/operator/idempotency-redactions/audits?limit=2");var client=HttpClient.newHttpClient();
  assertEquals(403,client.send(HttpRequest.newBuilder(auditUri).header("Authorization","Bearer 101").GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
  var listed=client.send(HttpRequest.newBuilder(auditUri).header("Authorization","Bearer 100").GET().build(),HttpResponse.BodyHandlers.ofString());assertEquals(200,listed.statusCode());assertTrue(listed.body().contains("\"hasMore\":true"));assertFalse(listed.body().contains("private-result"));
  var healthUri=URI.create("http://127.0.0.1:"+port+"/api/v1/operator/idempotency-redactions/delivery-health");
  assertEquals(403,client.send(HttpRequest.newBuilder(healthUri).header("Authorization","Bearer 101").GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
  var health=client.send(HttpRequest.newBuilder(healthUri).header("Authorization","Bearer 100").GET().build(),HttpResponse.BodyHandlers.ofString());assertEquals(200,health.statusCode());assertTrue(health.body().contains("\"destinationReady\":false"));
  var kinds=audits.findAll().stream().map(IdempotencyRedactionAudit::getEventType).toList();assertTrue(kinds.containsAll(List.of("DENIED","STARTED","REDACTED","COMPLETED")));
 }
 @Test void auditFailureRollsBackRecordChange() throws Exception {
  var target=old("e");doThrow(new IllegalStateException("audit unavailable")).when(audits).saveAndFlush(org.mockito.ArgumentMatchers.argThat(a->a!=null && a.getEventType().equals("REDACTED")));
  var jwt=Jwt.withTokenValue("test").header("alg","none").subject("100").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
  try{assertThrows(IllegalStateException.class,()->batch.run(new JwtAuthenticationToken(jwt,List.of(),"100"),target.getId()-1,50));assertEquals("private-result",records.findById(target.getId()).orElseThrow().getResultValue());var failed=audits.findAll().stream().filter(a->a.getEventType().equals("FAILED")).reduce((a,b)->b).orElseThrow();reset(audits);
   var op=new JwtAuthenticationToken(jwt,List.of(),"100");assertEquals("FAILED",batch.status(op,failed.getRunId()).status());
   var resumed=batch.resume(op,failed.getRunId(),50);assertTrue(resumed.redacted()>=1);assertNull(records.findById(target.getId()).orElseThrow().getResultValue());
  }finally{reset(audits);}
 }
 @Test void incompleteBatchResumesWithoutWideningOriginalCutoff(){
  var old=old("f");var newer=old("9");jdbc.update("update TB_API_IDEMPOTENCY set created_at=? where id=?",LocalDateTime.now(ZoneOffset.UTC).minusDays(10),old.getId());
  String run=java.util.UUID.randomUUID().toString();var originalCutoff=LocalDateTime.now(ZoneOffset.UTC).minusDays(5);
  audits.saveAndFlush(new IdempotencyRedactionAudit(run,100,"STARTED",null,originalCutoff,null));
  var jwt=Jwt.withTokenValue("test").header("alg","none").subject("100").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();var op=new JwtAuthenticationToken(jwt,List.of(),"100");
  assertEquals("INCOMPLETE",batch.status(op,run).status());var result=batch.resume(op,run,50);assertEquals(1,result.redacted());
  assertNull(records.findById(old.getId()).orElseThrow().getResultValue());assertEquals("private-result",records.findById(newer.getId()).orElseThrow().getResultValue());
  assertTrue(audits.findAll().stream().anyMatch(a->a.getEventType().equals("RESUME_REQUESTED")));
  audits.saveAndFlush(new IdempotencyRedactionAudit(run,100,"COMPLETED",null,originalCutoff,0));assertThrows(sihyeong.johbab.common.exception.BizException.class,()->batch.resume(op,run,50));
 }
 @Test void missingAuditProtectionBlocksRedaction(){
  var target=old("8");doThrow(new sihyeong.johbab.common.exception.BizException(sihyeong.johbab.common.response.code.CommonErrorCode.SERVICE_UNAVAILABLE)).when(guard).requireAppendOnly();
  var jwt=Jwt.withTokenValue("test").header("alg","none").subject("100").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
  try{assertThrows(sihyeong.johbab.common.exception.BizException.class,()->batch.run(new JwtAuthenticationToken(jwt,List.of(),"100"),target.getId()-1,50));assertEquals("private-result",records.findById(target.getId()).orElseThrow().getResultValue());}finally{reset(guard);}
 }
 @Test void operatorRearmRequiresAuthorizationAndRecordsAudit(){
  var now=LocalDateTime.now(ZoneOffset.UTC);var alert=new sihyeong.johbab.auditdelivery.AuditDeliveryAlert("DELIVERY",now);assertTrue(alert.claim("token",now));alert.unknown("token",now);alertStates.saveAndFlush(alert);
  var jwt=Jwt.withTokenValue("test").header("alg","none").subject("test").issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
  assertThrows(sihyeong.johbab.common.exception.BizException.class,()->alertAdmin.rearm(new JwtAuthenticationToken(jwt,List.of(),"101")));assertEquals(sihyeong.johbab.auditdelivery.AuditDeliveryAlert.Status.UNKNOWN,alertStates.findById("DELIVERY").orElseThrow().getStatus());
  alertAdmin.rearm(new JwtAuthenticationToken(jwt,List.of(),"100"));assertEquals(sihyeong.johbab.auditdelivery.AuditDeliveryAlert.Status.IDLE,alertStates.findById("DELIVERY").orElseThrow().getStatus());assertTrue(audits.findAll().stream().anyMatch(a->a.getEventType().equals("ALERT_REARM_REQUESTED")));
 }
}
