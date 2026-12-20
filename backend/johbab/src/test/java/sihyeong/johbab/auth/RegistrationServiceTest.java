package sihyeong.johbab.auth;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@SpringBootTest(properties = {
 "spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=jdbc:h2:mem:registration_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa", "spring.datasource.password=",
 "spring.datasource.driver-class-name=org.h2.Driver", "spring.jpa.hibernate.ddl-auto=create-drop"
})
class RegistrationServiceTest {
 @Autowired RegistrationService service;
 @Autowired ExternalIdentityRepository identities;
 @Autowired RecruitmentMemberRepository members;

 private Jwt token(String sub, String use, String client, String aud) {
  return Jwt.withTokenValue("test").header("alg","RS256").issuer("https://issuer.example").subject(sub)
   .audience(List.of(aud)).claim("token_use",use).claim("client_id",client)
   .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();
 }
 @Test void cognitoValidatorRejectsIdTokensWrongClientAndWrongAudience() {
  var v=ApiSecurityConfiguration.cognitoValidators("https://issuer.example","api","client");
  assertFalse(v.validate(token("one","access","client","api")).hasErrors());
  assertTrue(v.validate(token("one","id","client","api")).hasErrors());
  assertTrue(v.validate(token("one","access","other","api")).hasErrors());
  assertTrue(v.validate(token("one","access","client","other")).hasErrors());
 }
 @Test void registersOnceAndDoesNotLinkOtherSubjects() {
  var a=service.register(token("one","access","client","api"),"first");
  var again=service.register(token("one","access","client","api"),"ignored");
  var b=service.register(token("two","access","client","api"),"second");
  assertEquals(a.memberId(),again.memberId());
  assertNotEquals(a.memberId(),b.memberId());
  assertEquals("first",members.findById(Long.parseLong(a.memberId())).orElseThrow().getNickname());
  assertEquals(Long.parseLong(a.memberId()),identities.findByIssuerAndSubject("https://issuer.example","one").orElseThrow().getMember().getId());
  assertThrows(BizException.class,()->service.register(token("three","access","client","api")," "));
 }
}
