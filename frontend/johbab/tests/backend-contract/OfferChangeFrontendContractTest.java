package sihyeong.johbab.appointment;

import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;

@EnabledIfEnvironmentVariable(named="HONBAB_OFFER_FRONTEND_DIR",matches=".+")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.url=jdbc:h2:mem:offer_frontend_contract;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@Import(OfferChangeFrontendContractTest.TestAuth.class)
class OfferChangeFrontendContractTest {
 @LocalServerPort int port; @MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas; @Autowired MealOfferRepository offers; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants;
 @TestConfiguration static class TestAuth {
  @Bean @Order(0) SecurityFilterChain testChain(HttpSecurity http)throws Exception {
   return http.securityMatcher("/api/v1/appointments/**","/api/v1/me/**").csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().authenticated()).addFilterBefore(new OncePerRequestFilter(){
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws java.io.IOException,jakarta.servlet.ServletException{
     var h=req.getHeader("Authorization");if(h!=null && h.matches("Bearer [0-9]+")){var id=h.substring(7);var token=Jwt.withTokenValue("test").header("alg","none").subject(id).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token,List.of(),id));}chain.doFilter(req,res);
    }
   },AnonymousAuthenticationFilter.class).build();
  }
 }
 @Test void frontendUsesActualBackendContract() throws Exception {
  var ids=new TransactionTemplate(manager).execute(t->{
   var a=members.saveAndFlush(Member.builder().createdById("test").nickname("a").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("b").build());
   var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("frontend-contract").name("area").build());var now=LocalDateTime.now(ZoneOffset.UTC);var start=now.plusDays(2);
   var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("old").meetingPlace("test").status(MealOffer.Status.ACCEPTED).build());
   var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(offer).mealStart(start).mealEnd(start.plusHours(1)).food("old").status(Appointment.Status.CONFIRMED).build());
   participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now).build());return new long[]{a.getId(),b.getId(),ap.getId()};
  });
  var builder=new ProcessBuilder("node","--test","tests/offerChanges.backend.integration.mjs").directory(new java.io.File(System.getenv("HONBAB_OFFER_FRONTEND_DIR"))).redirectErrorStream(true);
  var env=builder.environment();env.put("OFFER_API_URL","http://127.0.0.1:"+port);env.put("OFFER_ACTOR_A",Long.toString(ids[0]));env.put("OFFER_ACTOR_B",Long.toString(ids[1]));env.put("OFFER_APPOINTMENT",Long.toString(ids[2]));
  var process=builder.start();assertTrue(process.waitFor(30,TimeUnit.SECONDS));var output=new String(process.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);assertEquals(0,process.exitValue(),output);
 }
}
