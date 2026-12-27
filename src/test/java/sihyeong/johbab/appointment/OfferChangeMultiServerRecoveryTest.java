package sihyeong.johbab.appointment;

import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import java.sql.*;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import javax.sql.DataSource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.filter.OncePerRequestFilter;
import sihyeong.johbab.JohbabApplication;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.notification.UserNotificationService;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;

@EnabledIfEnvironmentVariable(named="HONBAB_OFFER_RECOVERY_MYSQL_URL",matches=".+")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.url=${HONBAB_OFFER_RECOVERY_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.properties.hibernate.jdbc.time_zone=UTC","spring.datasource.hikari.connection-timeout=3000","spring.datasource.hikari.validation-timeout=1000"})
@Import(OfferChangeMultiServerRecoveryTest.TestAuth.class)
@ContextConfiguration(initializers=OfferChangeMultiServerRecoveryTest.IsolatedDatabaseGuard.class)
class OfferChangeMultiServerRecoveryTest {
 private static final String CONTAINER="codex-offer-recovery-multinode";
 @LocalServerPort int port; @MockitoBean RecruitmentSafetyGate gate;
 @MockitoSpyBean UserNotificationService notifications;
 @Autowired PlatformTransactionManager manager; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas;
 @Autowired MealOfferRepository offers; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants; @Autowired DataSource dataSource;
 @TestConfiguration static class TestAuth {
  @Bean @Order(0) SecurityFilterChain recoveryTestSecurity(HttpSecurity http)throws Exception {
   return http.securityMatcher("/api/v1/appointments/**").csrf(c->c.disable()).authorizeHttpRequests(a->a.anyRequest().authenticated()).addFilterBefore(new OncePerRequestFilter(){
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)throws java.io.IOException,jakarta.servlet.ServletException{
     var h=req.getHeader("Authorization");if(h!=null && h.matches("Bearer [0-9]+")){var id=h.substring(7);var jwt=Jwt.withTokenValue("test").header("alg","none").subject(id).issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(300)).build();SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(),id));}chain.doFilter(req,res);
    }
   },AnonymousAuthenticationFilter.class).build();
  }
 }
 @TestConfiguration static class TestGate { @Bean @Primary RecruitmentSafetyGate testOnlyGate(){return (member,operation,key)->{};} }
 public static class IsolatedDatabaseGuard implements org.springframework.context.ApplicationContextInitializer<ConfigurableApplicationContext> {
  @Override public void initialize(ConfigurableApplicationContext context){try{verifyIsolatedContainer();}catch(Exception e){throw new IllegalStateException("전용 테스트 DB를 확인할 수 없습니다.",e);}}
 }
 public static class NodeMain {
  public static void main(String[] args)throws Exception {verifyIsolatedContainer();new SpringApplication(JohbabApplication.class,TestAuth.class,TestGate.class).run(args);}
 }
 record Fixture(long a,long appointment) {}
 Fixture fixture(){return new TransactionTemplate(manager).execute(t->{
  var a=members.saveAndFlush(Member.builder().createdById("test").nickname("sender").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("recipient").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("multi-recovery-"+a.getId()).name("area").build());var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);var start=now.plusDays(2);
  var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("old").meetingPlace("test").status(MealOffer.Status.ACCEPTED).build());
  var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(offer).mealStart(start).mealEnd(start.plusHours(1)).food("old").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now).build());return new Fixture(a.getId(),ap.getId());
 });}
 static String docker(String... args)throws Exception {
  var cmd=new java.util.ArrayList<String>();cmd.add("docker");cmd.addAll(List.of(args));var process=new ProcessBuilder(cmd).redirectErrorStream(true).start();
  if(!process.waitFor(40,TimeUnit.SECONDS)){process.destroyForcibly();throw new IllegalStateException("Docker timeout");}
  var text=new String(process.getInputStream().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8).trim();if(process.exitValue()!=0)throw new IllegalStateException("Docker command failed: "+text);return text;
 }
 static void verifyIsolatedContainer()throws Exception {
  if(!CONTAINER.equals(System.getenv("HONBAB_OFFER_RECOVERY_CONTAINER")))throw new IllegalStateException("격리 컨테이너 이름 불일치");
  if(!"offer-recovery-isolated".equals(docker("inspect","-f","{{.Config.Labels.honbab_test}}",CONTAINER)))throw new IllegalStateException("격리 컨테이너 라벨 불일치");
  String url=System.getenv("HONBAB_OFFER_RECOVERY_MYSQL_URL");
  var match=java.util.regex.Pattern.compile("^jdbc:mysql://127\\.0\\.0\\.1:(\\d{1,5})/offer_multinode_test(?:\\?.*)?$").matcher(url==null?"":url);
  if(!match.matches() || !docker("port",CONTAINER,"3306/tcp").equals("127.0.0.1:"+match.group(1)))throw new IllegalStateException("격리 DB 주소 또는 포트 불일치");
 }
 static void awaitDatabase()throws Exception {for(int i=0;i<40;i++){try{if(docker("exec",CONTAINER,"mysqladmin","ping","-h","127.0.0.1","-uroot").contains("alive"))return;}catch(Exception ignored){}Thread.sleep(500);}throw new IllegalStateException("Test database did not recover");}
 static void crashAndRestart()throws Exception {verifyIsolatedContainer();docker("kill","--signal","KILL",CONTAINER);docker("start",CONTAINER);awaitDatabase();}
 static HttpResponse<String> post(int port,long actor,String path,String key,String body)throws Exception {
  var req=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(Duration.ofSeconds(12)).header("Authorization","Bearer "+actor).header("Idempotency-Key",key).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build();
  return HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build().send(req,HttpResponse.BodyHandlers.ofString());
 }
 static String jsonStart(){var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);return "{\"startAt\":\""+start+"\",\"endAt\":\""+start.plusHours(1)+"\",\"food\":\"new\"}";}
 static boolean confirmed(HttpResponse<String> r){return r.statusCode()==200 && r.body().contains("\"status\":\"CONFIRMED\"");}
 @Test void twoNodesRecoverCommittedAndInFlightRequestsAfterMysqlRestart() throws Exception {
  verifyIsolatedContainer();var fixture=fixture();var body=jsonStart();var path="/api/v1/appointments/"+fixture.appointment()+"/offer-changes";
  var app=new SpringApplication(JohbabApplication.class,TestAuth.class,TestGate.class);
  try(ConfigurableApplicationContext nodeB=app.run("--server.port=0","--spring.datasource.url="+System.getenv("HONBAB_OFFER_RECOVERY_MYSQL_URL"),"--spring.datasource.username=root","--spring.datasource.password=","--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","--spring.jpa.hibernate.ddl-auto=validate","--spring.jpa.properties.hibernate.jdbc.time_zone=UTC","--spring.datasource.hikari.connection-timeout=3000","--spring.datasource.hikari.validation-timeout=1000")){
   int other=((WebServerApplicationContext)nodeB).getWebServer().getPort();assertNotEquals(port,other);
   assertEquals(200,post(port,fixture.a(),path,"committed-key",body).statusCode());
   assertTrue(confirmed(post(other,fixture.a(),path+"/result","committed-key",body)));
   crashAndRestart();
   boolean recovered=false;for(int i=0;i<15 && !recovered;i++){try{recovered=confirmed(post(other,fixture.a(),path+"/result","committed-key",body));}catch(Exception ignored){}if(!recovered)Thread.sleep(500);}
   assertTrue(recovered,"다른 서버가 DB 재시작 후 커밋된 결과를 복구해야 합니다.");
   assertTrue(confirmed(post(port,fixture.a(),path+"/result","committed-key",body)));
   assertEquals(200,post(other,fixture.a(),path,"committed-key",body).statusCode());
   try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?")){ps.setLong(1,fixture.appointment());try(ResultSet rs=ps.executeQuery()){assertTrue(rs.next());assertEquals(1,rs.getLong(1));}}
   var inFlight=fixture();var nextBody=jsonStart();var nextPath="/api/v1/appointments/"+inFlight.appointment()+"/offer-changes";var executor=Executors.newSingleThreadExecutor();
   Connection lock=dataSource.getConnection();
   try {
    lock.setAutoCommit(false);
    try(PreparedStatement hold=lock.prepareStatement("select MEMBER_ID from TB_MBR_MEMBER where MEMBER_ID=? for update")){hold.setLong(1,inFlight.a());hold.executeQuery().close();}
    var request=executor.submit(()->post(other,inFlight.a(),nextPath,"inflight-key",nextBody));
    boolean waiting=false;
    for(int i=0;i<30 && !waiting;i++){try(Connection c=dataSource.getConnection();Statement s=c.createStatement();ResultSet rs=s.executeQuery("select count(*) from information_schema.innodb_trx where trx_state='LOCK WAIT'")){rs.next();waiting=rs.getInt(1)>0;}if(!waiting)Thread.sleep(200);}
    assertTrue(waiting,"서버 요청이 잠금을 기다리는 중이어야 장애 시점을 확인할 수 있습니다.");
    crashAndRestart();
    try{request.get(20,TimeUnit.SECONDS);}catch(ExecutionException | TimeoutException ignored){}
    HttpResponse<String> status=null;for(int i=0;i<20;i++){try{status=post(port,inFlight.a(),nextPath+"/result","inflight-key",nextBody);if(status.statusCode()==200)break;}catch(Exception ignored){}Thread.sleep(500);}
    assertNotNull(status);assertEquals(200,status.statusCode());boolean known=confirmed(status);assertTrue(known || status.body().contains("\"status\":\"UNKNOWN\""));
    try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?")){ps.setLong(1,inFlight.appointment());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(known?1:0,rs.getLong(1));}}
    try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_API_IDEMPOTENCY where member_id=? and operation='PROPOSE_OFFER_APPOINTMENT_CHANGE'")){ps.setLong(1,inFlight.a());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(known?1:0,rs.getLong(1));}}
    try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_NTF_INBOX where MEMBER_ID=? and KIND_CD='OFFER_CHANGE_PROPOSED'")){ps.setLong(1,inFlight.a());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(known?1:0,rs.getLong(1));}}
   } finally {try{lock.close();}catch(SQLException expectedAfterDatabaseCrash){}executor.shutdownNow();}
  }
  assertTrue(confirmed(post(port,fixture.a(),path+"/result","committed-key",body)),"다른 서버가 종료돼도 커밋된 결과를 조회해야 합니다.");
 }
 @Test void separateServerProcessRestartsAndReadsCommittedResult() throws Exception {
  verifyIsolatedContainer();String classpath=System.getProperty("honbab.recovery.test.classpath");
  Assumptions.assumeTrue(classpath!=null && !classpath.isBlank(),"별도 JVM 검증에는 recovery-classpath.gradle이 필요합니다.");
  var fixture=fixture();var body=jsonStart();var path="/api/v1/appointments/"+fixture.appointment()+"/offer-changes";
  assertEquals(200,post(port,fixture.a(),path,"separate-node-key",body).statusCode());
  int childPort;try(var socket=new java.net.ServerSocket(0,1,java.net.InetAddress.getLoopbackAddress())){childPort=socket.getLocalPort();}
  var argsFile=java.nio.file.Files.createTempFile("honbab-recovery-node-",".args");
  var args=List.of("-cp",classpath.replace('\\','/'),NodeMain.class.getName(),"--server.port="+childPort,"--spring.datasource.url="+System.getenv("HONBAB_OFFER_RECOVERY_MYSQL_URL"),"--spring.datasource.username=root","--spring.datasource.password=","--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","--spring.jpa.hibernate.ddl-auto=validate","--spring.jpa.properties.hibernate.jdbc.time_zone=UTC","--spring.datasource.hikari.connection-timeout=3000","--spring.datasource.hikari.validation-timeout=1000");
  var lines=args.stream().map(s->"\""+s.replace("\\","\\\\").replace("\"","\\\"")+"\"").toList();java.nio.file.Files.write(argsFile,lines,java.nio.charset.StandardCharsets.UTF_8);
  var javaExecutable=java.nio.file.Path.of(System.getProperty("java.home"),"bin",System.getProperty("os.name").startsWith("Windows")?"java.exe":"java").toString();
  Process child=null;
  try {
   child=startNode(javaExecutable,argsFile,childPort);
   assertTrue(confirmed(post(childPort,fixture.a(),path+"/result","separate-node-key",body)));
   crashAndRestart();
   boolean recovered=false;for(int i=0;i<20 && !recovered;i++){try{recovered=confirmed(post(childPort,fixture.a(),path+"/result","separate-node-key",body));}catch(Exception ignored){}if(!recovered)Thread.sleep(500);}
   assertTrue(recovered,"별도 JVM 서버가 DB 장애 복구 후 결과를 조회해야 합니다.");
   child.destroyForcibly();assertTrue(child.waitFor(20,TimeUnit.SECONDS));child=null;
   boolean parentRecovered=false;for(int i=0;i<20 && !parentRecovered;i++){try{parentRecovered=confirmed(post(port,fixture.a(),path+"/result","separate-node-key",body));}catch(Exception ignored){}if(!parentRecovered)Thread.sleep(500);}
   assertTrue(parentRecovered,"남은 서버가 DB 장애와 다른 서버 종료 뒤 결과를 조회해야 합니다.");
   child=startNode(javaExecutable,argsFile,childPort);
   assertTrue(confirmed(post(childPort,fixture.a(),path+"/result","separate-node-key",body)));
  } finally {
   if(child!=null && child.isAlive()){child.destroyForcibly();child.waitFor(20,TimeUnit.SECONDS);}
   java.nio.file.Files.deleteIfExists(argsFile);
  }
 }
 private static Process startNode(String javaExecutable,java.nio.file.Path argsFile,int port)throws Exception {
  var process=new ProcessBuilder(javaExecutable,"@"+argsFile.toAbsolutePath()).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
  for(int i=0;i<120;i++){
   if(!process.isAlive())throw new IllegalStateException("별도 테스트 서버 시작 실패: exit="+process.exitValue());
   try(var socket=new java.net.Socket()){socket.connect(new java.net.InetSocketAddress("127.0.0.1",port),300);return process;}catch(java.io.IOException ignored){}
   Thread.sleep(500);
  }
  process.destroyForcibly();process.waitFor(20,TimeUnit.SECONDS);throw new IllegalStateException("별도 테스트 서버 시작 제한 시간 초과");
 }
 @Test void mysqlCrashAfterWritesBeforeCommitDoesNotLeavePartialResult() throws Exception {
  verifyIsolatedContainer();var f=fixture();var body=jsonStart();var path="/api/v1/appointments/"+f.appointment()+"/offer-changes";
  var written=new CountDownLatch(1);var release=new CountDownLatch(1);var executor=Executors.newSingleThreadExecutor();
  UserNotificationService target=org.springframework.test.util.AopTestUtils.getUltimateTargetObject(notifications);
  org.mockito.Mockito.doAnswer(invocation->{Object result=invocation.callRealMethod();if(((Long)invocation.getArgument(0)).longValue()==f.a()){written.countDown();if(!release.await(40,TimeUnit.SECONDS))throw new IllegalStateException("테스트 장애 주입 대기 시간 초과");}return result;})
    .when(target).record(org.mockito.ArgumentMatchers.anyLong(),org.mockito.ArgumentMatchers.anyString(),org.mockito.ArgumentMatchers.any(),org.mockito.ArgumentMatchers.anyLong());
  try {
   var future=executor.submit(()->post(port,f.a(),path,"uncommitted-key",body));
   assertTrue(written.await(25,TimeUnit.SECONDS),"알림과 변경 이력이 기록된 뒤 커밋 전이어야 합니다.");
   try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?")){ps.setLong(1,f.appointment());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(0,rs.getLong(1));}}
   crashAndRestart();release.countDown();
   try{var response=future.get(20,TimeUnit.SECONDS);assertNotEquals(200,response.statusCode());}catch(ExecutionException | TimeoutException expectedFailure){}
   HttpResponse<String> result=null;for(int i=0;i<20;i++){try{result=post(port,f.a(),path+"/result","uncommitted-key",body);if(result.statusCode()==200)break;}catch(Exception ignored){}Thread.sleep(500);}
   assertNotNull(result);assertEquals(200,result.statusCode());assertTrue(result.body().contains("\"status\":\"UNKNOWN\""));
   try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?")){ps.setLong(1,f.appointment());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(0,rs.getLong(1));}}
   try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_API_IDEMPOTENCY where member_id=? and operation='PROPOSE_OFFER_APPOINTMENT_CHANGE'")){ps.setLong(1,f.a());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(0,rs.getLong(1));}}
   try(Connection c=dataSource.getConnection();PreparedStatement ps=c.prepareStatement("select count(*) from TB_NTF_INBOX where MEMBER_ID=? and KIND_CD='OFFER_CHANGE_PROPOSED'")){ps.setLong(1,f.a());try(ResultSet rs=ps.executeQuery()){rs.next();assertEquals(0,rs.getLong(1));}}
  } finally {release.countDown();executor.shutdownNow();org.mockito.Mockito.reset(target);}
 }
}
