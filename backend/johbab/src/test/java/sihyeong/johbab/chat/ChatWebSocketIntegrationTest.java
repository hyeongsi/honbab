package sihyeong.johbab.chat;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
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
import sihyeong.johbab.chat.application.ChatService;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
import sihyeong.johbab.recruitment.infrastructure.*;
import sihyeong.johbab.safety.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"app.chat.websocket.enabled=true","spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=jdbc:h2:mem:chat_socket;MODE=MySQL;DB_CLOSE_DELAY=-1","spring.datasource.username=sa","spring.datasource.password=","spring.datasource.driver-class-name=org.h2.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
@Import(ChatWebSocketIntegrationTest.TestAuth.class)
class ChatWebSocketIntegrationTest {
 @LocalServerPort int port;
 @MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager;
 @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas; @Autowired RecruitmentRepository recruitments;
 @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants; @Autowired MemberRestrictionRepository restrictions;
 @Autowired ChatService chat;
 @TestConfiguration static class TestAuth {
   @Bean @Order(0) SecurityFilterChain testChain(HttpSecurity http) throws Exception {
     return http.securityMatcher("/ws/**").csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().authenticated()).addFilterBefore(new OncePerRequestFilter(){
       @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws java.io.IOException,jakarta.servlet.ServletException {
         var h=request.getHeader("Authorization");
         if(h!=null && h.matches("Bearer [0-9]+")){
           var id=h.substring(7);var jwt=Jwt.withTokenValue("test").header("alg","none").subject(id).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();
           SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(),id));
         }
         chain.doFilter(request,response);
       }
     },AnonymousAuthenticationFilter.class).build();
   }
 }
 @TestConfiguration static class SecondNodeGate {
   @Bean @org.springframework.context.annotation.Primary RecruitmentSafetyGate testGate(){return (member,operation,key)->{};}
 }
 static class Listener implements WebSocket.Listener {
   final BlockingQueue<String> messages=new LinkedBlockingQueue<>();final CompletableFuture<Integer> closed=new CompletableFuture<>();
   public void onOpen(WebSocket socket){socket.request(1);}
   public CompletionStage<?> onText(WebSocket socket,CharSequence data,boolean last){messages.add(data.toString());socket.request(1);return null;}
   public CompletionStage<?> onClose(WebSocket socket,int status,String reason){closed.complete(status);return null;}
 }
 record Fixture(long author,long user,long stranger,long appointment) {}
 @Test void committedMessageIsNotifiedOnceAndRestrictionStopsDelivery() throws Exception {
   var tx=new TransactionTemplate(manager);
   var f=tx.execute(t->{
     var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자").build());var user=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자").build());var stranger=members.saveAndFlush(Member.builder().createdById("test").nickname("외부인").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("socket-group").name("동네").build());var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("모임").participantCapacity(3).status(Recruitment.Status.OPEN).build());
     var now=LocalDateTime.now(ZoneOffset.UTC);var a=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(author).joinedAt(now.minusHours(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(user).joinedAt(now.minusHours(1)).build());
     return new Fixture(author.getId(),user.getId(),stranger.getId(),a.getId());
   });
   var client=HttpClient.newHttpClient();var url=URI.create("ws://127.0.0.1:"+port+"/ws/chat/"+f.appointment());var listener=new Listener();
   assertThrows(ExecutionException.class,()->client.newWebSocketBuilder().buildAsync(url,new Listener()).get(10,TimeUnit.SECONDS));
   var socket=client.newWebSocketBuilder().header("Authorization","Bearer "+f.user()).buildAsync(url,listener).get(10,TimeUnit.SECONDS);
   assertEquals("{\"type\":\"messages_changed\"}",listener.messages.poll(5,TimeUnit.SECONDS));
   var outsider=new Listener();var outsiderSocket=client.newWebSocketBuilder().header("Authorization","Bearer "+f.stranger()).buildAsync(url,outsider).get(10,TimeUnit.SECONDS);
   assertEquals(1008,outsider.closed.get(10,TimeUnit.SECONDS));
   tx.executeWithoutResult(t->{chat.send(f.author(),f.appointment(),"rollback","취소될 메시지");t.setRollbackOnly();});
   assertNull(listener.messages.poll(300,TimeUnit.MILLISECONDS));
   chat.send(f.author(),f.appointment(),"sent","메시지");
   assertEquals("{\"type\":\"messages_changed\"}",listener.messages.poll(5,TimeUnit.SECONDS));
   chat.send(f.author(),f.appointment(),"sent","메시지");assertNull(listener.messages.poll(300,TimeUnit.MILLISECONDS));
   tx.executeWithoutResult(t->{var member=members.findById(f.user()).orElseThrow();restrictions.saveAndFlush(MemberRestriction.create(member,f.author(),LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1),7));});
   chat.send(f.author(),f.appointment(),"after-restriction","제한 이후");
   assertEquals(1008,listener.closed.get(10,TimeUnit.SECONDS));assertNull(listener.messages.poll(300,TimeUnit.MILLISECONDS));
   socket.abort();outsiderSocket.abort();
 }
 @Test void independentNodesPollSharedDatabaseAndReconnectSyncRecovers() throws Exception {
   var tx=new TransactionTemplate(manager);
   var f=tx.execute(t->{
     var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자2").build());var user=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자2").build());var stranger=members.saveAndFlush(Member.builder().createdById("test").nickname("외부인2").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("socket-nodes").name("동네").build());var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("모임").participantCapacity(3).status(Recruitment.Status.OPEN).build());
     var now=LocalDateTime.now(ZoneOffset.UTC);var a=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(author).joinedAt(now.minusHours(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(user).joinedAt(now.minusHours(1)).build());
     return new Fixture(author.getId(),user.getId(),stranger.getId(),a.getId());
   });
   var node=new sihyeong.johbab.chat.realtime.ChatSocketHandler(chat);
   var session=org.mockito.Mockito.mock(org.springframework.web.socket.WebSocketSession.class);
   org.mockito.Mockito.when(session.getId()).thenReturn("remote-node-session");org.mockito.Mockito.when(session.getUri()).thenReturn(URI.create("ws://localhost/ws/chat/"+f.appointment()));org.mockito.Mockito.when(session.isOpen()).thenReturn(true);
   var jwt=Jwt.withTokenValue("test").header("alg","none").subject(Long.toString(f.user())).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(120)).build();
   org.mockito.Mockito.when(session.getPrincipal()).thenReturn(new JwtAuthenticationToken(jwt,List.of(),Long.toString(f.user())));
   node.afterConnectionEstablished(session);
   org.mockito.Mockito.verify(session,org.mockito.Mockito.times(1)).sendMessage(org.mockito.ArgumentMatchers.any());
   var first=chat.send(f.author(),f.appointment(),"remote-1","첫째");
   org.mockito.Mockito.verify(session,org.mockito.Mockito.times(1)).sendMessage(org.mockito.ArgumentMatchers.any());
   node.poll();node.poll();node.afterMessage(new ChatService.ChatMessageStored(f.appointment(),Long.parseLong(first.messageId())));
   org.mockito.Mockito.verify(session,org.mockito.Mockito.times(2)).sendMessage(org.mockito.ArgumentMatchers.any());
   node.afterConnectionClosed(session,org.springframework.web.socket.CloseStatus.NORMAL);
   chat.send(f.author(),f.appointment(),"remote-2","둘째");chat.send(f.author(),f.appointment(),"remote-3","셋째");
   node.afterConnectionEstablished(session);
   org.mockito.Mockito.verify(session,org.mockito.Mockito.times(3)).sendMessage(org.mockito.ArgumentMatchers.any());
   var page=chat.sync(f.user(),f.appointment(),Long.parseLong(first.messageId()),1);
   assertEquals(List.of("둘째"),page.items().stream().map(ChatService.Message::body).toList());assertTrue(page.hasMore());
   var next=chat.sync(f.user(),f.appointment(),Long.parseLong(page.lastMessageId()),1);
   assertEquals(List.of("셋째"),next.items().stream().map(ChatService.Message::body).toList());assertFalse(next.hasMore());
 }
 @Test void twoIndependentServersDeliverUsingSharedDatabase() throws Exception {
   var tx=new TransactionTemplate(manager);
   var f=tx.execute(t->{
     var author=members.saveAndFlush(Member.builder().createdById("test").nickname("작성자3").build());var user=members.saveAndFlush(Member.builder().createdById("test").nickname("참여자3").build());var stranger=members.saveAndFlush(Member.builder().createdById("test").nickname("외부인3").build());
     var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("socket-servers").name("동네").build());var r=recruitments.saveAndFlush(Recruitment.builder().createdById("test").author(author).area(area).title("모임").participantCapacity(3).status(Recruitment.Status.OPEN).build());
     var now=LocalDateTime.now(ZoneOffset.UTC);var a=appointments.saveAndFlush(Appointment.builder().createdById("test").recruitment(r).mealStart(now.plusDays(1)).mealEnd(now.plusDays(1).plusHours(1)).food("한식").status(Appointment.Status.CONFIRMED).build());
     participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(author).joinedAt(now.minusHours(1)).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(a).member(user).joinedAt(now.minusHours(1)).build());
     return new Fixture(author.getId(),user.getId(),stranger.getId(),a.getId());
   });
   try(var second=new org.springframework.boot.builder.SpringApplicationBuilder(sihyeong.johbab.JohbabApplication.class,TestAuth.class,SecondNodeGate.class).run(
      "--server.port=0","--app.chat.websocket.enabled=true","--app.chat.websocket.poll-ms=250","--spring.config.import=optional:classpath:config/database-dev.properties",
      "--spring.datasource.url=jdbc:h2:mem:chat_socket;MODE=MySQL;DB_CLOSE_DELAY=-1","--spring.datasource.username=sa","--spring.datasource.password=","--spring.datasource.driver-class-name=org.h2.Driver","--spring.jpa.hibernate.ddl-auto=none","--spring.jpa.properties.hibernate.jdbc.time_zone=UTC")) {
      int nodePort=Integer.parseInt(second.getEnvironment().getProperty("local.server.port"));var url=URI.create("ws://127.0.0.1:"+nodePort+"/ws/chat/"+f.appointment());
      var listener=new Listener();var socket=HttpClient.newHttpClient().newWebSocketBuilder().header("Authorization","Bearer "+f.user()).buildAsync(url,listener).get(10,TimeUnit.SECONDS);
      assertEquals("{\"type\":\"messages_changed\"}",listener.messages.poll(5,TimeUnit.SECONDS));
      var first=chat.send(f.author(),f.appointment(),"other-node","원격 서버 메시지");
      assertEquals("{\"type\":\"messages_changed\"}",listener.messages.poll(10,TimeUnit.SECONDS));
      assertNull(listener.messages.poll(750,TimeUnit.MILLISECONDS));
      var sync=chat.sync(f.user(),f.appointment(),0,30);assertEquals(List.of(first.messageId()),sync.items().stream().map(ChatService.Message::messageId).toList());
      socket.abort();
   }
 }
}
