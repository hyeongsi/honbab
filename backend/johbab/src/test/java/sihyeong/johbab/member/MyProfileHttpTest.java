package sihyeong.johbab.member;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import java.time.Instant;
import java.util.List;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.Test;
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
import org.springframework.web.filter.OncePerRequestFilter;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.infrastructure.RecruitmentMemberRepository;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT, properties={
 "spring.config.import=optional:classpath:config/database-dev.properties",
 "spring.datasource.url=jdbc:h2:mem:profile_http;MODE=MySQL;DB_CLOSE_DELAY=-1",
 "spring.datasource.username=sa", "spring.datasource.password=", "spring.datasource.driver-class-name=org.h2.Driver",
 "spring.jpa.hibernate.ddl-auto=create-drop"})
@Import(MyProfileHttpTest.TestAuth.class)
class MyProfileHttpTest {
 @LocalServerPort int port;
 @Autowired RecruitmentMemberRepository members;
 @TestConfiguration static class TestAuth {
  @Bean @Order(0) SecurityFilterChain testChain(HttpSecurity http) throws Exception {
   return http.securityMatcher("/api/v1/me/profile").csrf(c -> c.disable()).authorizeHttpRequests(a -> a.anyRequest().authenticated())
    .addFilterBefore(new OncePerRequestFilter() {
     @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
      throws java.io.IOException,jakarta.servlet.ServletException {
       String h=req.getHeader("Authorization");
       if(h!=null && h.matches("Bearer [0-9]+")) {
        String id=h.substring(7);
        Jwt jwt=Jwt.withTokenValue("test").header("alg","none").subject(id).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(),id));
       }
       chain.doFilter(req,res);
     }
    },AnonymousAuthenticationFilter.class).build();
  }
 }
 @Test void authenticatedHttpUpdatesOnlyOwnProfile() throws Exception {
  long a=members.saveAndFlush(Member.builder().createdById("test").nickname("first").build()).getId();
  long b=members.saveAndFlush(Member.builder().createdById("test").nickname("second").build()).getId();
  var client=HttpClient.newHttpClient();
  var uri=URI.create("http://127.0.0.1:"+port+"/api/v1/me/profile");
  assertEquals(401,client.send(HttpRequest.newBuilder(uri).GET().build(),HttpResponse.BodyHandlers.ofString()).statusCode());
  var patch=HttpRequest.newBuilder(uri).header("Authorization","Bearer "+a).header("Content-Type","application/json")
   .method("PATCH",HttpRequest.BodyPublishers.ofString("{\"nickname\":\"changed\"}")).build();
  assertEquals(200,client.send(patch,HttpResponse.BodyHandlers.ofString()).statusCode());
  var get=HttpRequest.newBuilder(uri).header("Authorization","Bearer "+b).GET().build();
  var response=client.send(get,HttpResponse.BodyHandlers.ofString());
  assertEquals(200,response.statusCode());
  assertTrue(response.body().contains("\"nickname\":\"second\""));
  assertFalse(response.body().contains("changed"));
 }
}
