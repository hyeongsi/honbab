package sihyeong.johbab.appointment;
import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.*;
import java.util.List;
import java.util.concurrent.TimeUnit;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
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
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:appointment_http;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@Import(MyAppointmentHttpTest.TestAuth.class)
class MyAppointmentHttpTest {
 @LocalServerPort int port; @MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas; @Autowired RecruitmentRepository recruitments; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants;
 @TestConfiguration static class TestAuth {
  @Bean @Order(0) SecurityFilterChain testChain(HttpSecurity http)throws Exception {
   return http.securityMatcher("/api/v1/me/appointments", "/api/v1/me/appointments/**").csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().authenticated()).addFilterBefore(new OncePerRequestFilter(){
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws java.io.IOException,jakarta.servlet.ServletException{
     var h=req.getHeader("Authorization");if(h!=null && h.matches("Bearer [0-9]+")){var id=h.substring(7);var token=Jwt.withTokenValue("test").header("alg","none").subject(id).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(token,List.of(),id));}chain.doFilter(req,res);
    }
   },AnonymousAuthenticationFilter.class).build();
  }
 }
 record F(long member,long appointment){}
 F fixture(){return new TransactionTemplate(manager).execute(t->{
  var a=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("contract-"+a.getId()).name("동네").build());var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(a).area(area).title("약속").participantCapacity(3).status(Recruitment.Status.OPEN).build());
  var now=LocalDateTime.now(ZoneOffset.UTC);var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now.minusMinutes(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now.minusMinutes(1)).build());return new F(b.getId(),ap.getId());
 });}
 @Test void realHttpRequiresAuthenticationAndReturnsOwnSummary() throws Exception {
  var f=fixture();var client=HttpClient.newHttpClient();var uri=URI.create("http://127.0.0.1:"+port+"/api/v1/me/appointments?limit=30");
  assertEquals(401,client.send(HttpRequest.newBuilder(uri).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
  var response=client.send(HttpRequest.newBuilder(uri).header("Authorization","Bearer "+f.member()).GET().build(),HttpResponse.BodyHandlers.ofString());
  assertEquals(200,response.statusCode());assertTrue(response.body().contains("\"appointmentId\":\""+f.appointment()+"\""));assertTrue(response.body().contains("\"sourceType\":\"RECRUITMENT\""));assertFalse(response.body().contains("meetingPlace"));
 }
 @Test @EnabledIfEnvironmentVariable(named="HONBAB_FRONTEND_CHAT_DIR",matches=".+")
 void frontendAdapterReadsActualBackendHttp() throws Exception {
  var f=fixture();var builder=new ProcessBuilder("node","--test","tests/appointments.backend.integration.mjs").directory(new java.io.File(System.getenv("HONBAB_FRONTEND_CHAT_DIR"))).redirectErrorStream(true);
  var env=builder.environment();env.put("HONBAB_CONTRACT_URL","http://127.0.0.1:"+port);env.put("HONBAB_CONTRACT_ACTOR",Long.toString(f.member()));env.put("HONBAB_CONTRACT_APPOINTMENT",Long.toString(f.appointment()));
  var process=builder.start();assertTrue(process.waitFor(30,TimeUnit.SECONDS),"frontend contract test timeout");var output=new String(process.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);assertEquals(0,process.exitValue(),output);assertTrue(output.contains("pass 1"),output);
 }

 @Test void conflictHttpRequiresAuthenticationAndReturnsOwnData() throws Exception {
  var f=fixture();var client=HttpClient.newHttpClient();
  var start=java.net.URLEncoder.encode(OffsetDateTime.now(ZoneOffset.UTC).toString(),java.nio.charset.StandardCharsets.UTF_8);
  var end=java.net.URLEncoder.encode(OffsetDateTime.now(ZoneOffset.UTC).plusDays(2).toString(),java.nio.charset.StandardCharsets.UTF_8);
  var uri=URI.create("http://127.0.0.1:"+port+"/api/v1/me/appointments/conflicts?startAt="+start+"&endAt="+end);
  assertEquals(401,client.send(HttpRequest.newBuilder(uri).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
  var response=client.send(HttpRequest.newBuilder(uri).header("Authorization","Bearer "+f.member()).GET().build(),HttpResponse.BodyHandlers.ofString());
  assertEquals(200,response.statusCode(),response.body());assertTrue(response.body().contains("\"appointmentId\":\""+f.appointment()+"\""));assertFalse(response.body().contains("meetingPlace"));
 }

}