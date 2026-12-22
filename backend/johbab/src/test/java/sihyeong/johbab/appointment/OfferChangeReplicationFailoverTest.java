package sihyeong.johbab.appointment;

import static org.junit.jupiter.api.Assertions.*;
import java.sql.*;
import java.time.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.*;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.core.env.MapPropertySource;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import sihyeong.johbab.appointment.domain.entity.*;
import sihyeong.johbab.appointment.infrastructure.*;
import sihyeong.johbab.area.domain.entity.Area;
import sihyeong.johbab.matching.domain.entity.MealOffer;
import sihyeong.johbab.matching.infrastructure.MealOfferRepository;
import sihyeong.johbab.member.domain.entity.Member;
import sihyeong.johbab.recruitment.application.RecruitmentSafetyGate;
import sihyeong.johbab.recruitment.infrastructure.*;

@EnabledIfEnvironmentVariable(named="HONBAB_OFFER_REPLICATION_TEST",matches="1")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.properties.hibernate.jdbc.time_zone=UTC","spring.datasource.hikari.connection-timeout=3000","spring.datasource.hikari.validation-timeout=1000"})
@Import(OfferChangeMultiServerRecoveryTest.TestAuth.class)
@ContextConfiguration(initializers=OfferChangeReplicationFailoverTest.Isolation.class)
class OfferChangeReplicationFailoverTest {
 private static final String SOURCE="codex-offer-source-isolated",REPLICA="codex-offer-replica-isolated",NET="codex-offer-replication-isolated";
 private static RecoveryTcpProxy proxy; private static int sourcePort,replicaPort;
 @LocalServerPort int port; @MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager; @Autowired RecruitmentMemberRepository members; @Autowired RecruitmentAreaRepository areas;
 @Autowired MealOfferRepository offers; @Autowired AppointmentRepository appointments; @Autowired AppointmentMemberRepository participants;
 public static class Isolation implements ApplicationContextInitializer<ConfigurableApplicationContext> {
  @Override public void initialize(ConfigurableApplicationContext context){try{
   for(var name:new String[]{SOURCE,REPLICA})if(!"offer_replication_isolated".equals(docker("inspect","-f","{{.Config.Labels.honbab_test}}",name)))throw new IllegalStateException("container label mismatch");
   if(!"offer_replication_isolated".equals(docker("network","inspect","-f","{{.Labels.honbab_test}}",NET)))throw new IllegalStateException("network label mismatch");
   sourcePort=verifiedPort("HONBAB_OFFER_SOURCE_URL",SOURCE);replicaPort=verifiedPort("HONBAB_OFFER_REPLICA_URL",REPLICA);
   proxy=new RecoveryTcpProxy(sourcePort);
   String url="jdbc:mysql://127.0.0.1:"+proxy.port()+"/offer_replication_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&connectTimeout=1500&socketTimeout=3000";
   context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("isolatedOfferProxy",Map.of("spring.datasource.url",url)));
   context.addApplicationListener(event->{if(event instanceof ContextClosedEvent)try{proxy.close();}catch(Exception ignored){}});
  }catch(Exception ex){throw new IllegalStateException("격리 복제 테스트 환경이 아닙니다.",ex);}}
 }
 static String docker(String... args)throws Exception{return OfferChangeMultiServerRecoveryTest.docker(args);}
 static int verifiedPort(String env,String container)throws Exception {
  var match=java.util.regex.Pattern.compile("^jdbc:mysql://127\\.0\\.0\\.1:(\\d{1,5})/offer_replication_test(?:\\?.*)?$").matcher(System.getenv(env)==null?"":System.getenv(env));
  if(!match.matches() || !docker("port",container,"3306/tcp").equals("127.0.0.1:"+match.group(1)))throw new IllegalStateException("isolated DB address mismatch");return Integer.parseInt(match.group(1));
 }
 static Connection db(String env)throws SQLException{return DriverManager.getConnection(System.getenv(env),"root","");}
 static void execute(String env,String sql)throws SQLException {try(var c=db(env);var s=c.createStatement()){s.execute(sql);}}
 static long count(String env,String sql,long arg)throws SQLException {try(var c=db(env);var s=c.prepareStatement(sql)){s.setLong(1,arg);try(var rows=s.executeQuery()){rows.next();return rows.getLong(1);}}}
 static void waitReplica()throws SQLException {
  String gtid;try(var c=db("HONBAB_OFFER_SOURCE_URL");var s=c.createStatement();var r=s.executeQuery("select @@global.gtid_executed")){r.next();gtid=r.getString(1);}
  try(var c=db("HONBAB_OFFER_REPLICA_URL");var s=c.prepareStatement("select wait_for_executed_gtid_set(?,30)")){s.setString(1,gtid);try(var r=s.executeQuery()){r.next();assertEquals(0,r.getInt(1),"복제본이 원본 GTID에 도달해야 합니다.");}}
 }
 record Fixture(long actor,long appointment) {}
 Fixture fixture(){return new TransactionTemplate(manager).execute(t->{
  var a=members.saveAndFlush(Member.builder().createdById("test").nickname("a").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("b").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("partition-"+a.getId()).name("area").build());var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);var start=now.plusDays(2);
  var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("old").meetingPlace("test").status(MealOffer.Status.ACCEPTED).build());
  var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(offer).mealStart(start).mealEnd(start.plusHours(1)).food("old").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now).build());return new Fixture(a.getId(),ap.getId());
 });}
 java.net.http.HttpResponse<String> post(Fixture f,String suffix,String key,String body)throws Exception{return OfferChangeMultiServerRecoveryTest.post(port,f.actor(),"/api/v1/appointments/"+f.appointment()+"/offer-changes"+suffix,key,body);}
 java.net.http.HttpResponse<String> awaitResult(Fixture f,String key,String body,String expected)throws Exception {
  java.net.http.HttpResponse<String> result=null;for(int i=0;i<20;i++){try{result=post(f,"/result",key,body);if(result.statusCode()==200 && result.body().contains("\"status\":\""+expected+"\""))return result;}catch(Exception ignored){}Thread.sleep(500);}fail("결과 확인 실패: "+(result==null?"no response":result.statusCode()+" "+result.body()));return null;
 }
 @Test void partitionAndTestControlledPromotionPreserveUnknownOnReplicationLoss()throws Exception {
  var synced=fixture();var lagged=fixture();waitReplica();var body=OfferChangeMultiServerRecoveryTest.jsonStart();
  assertEquals(200,post(synced,"","synced-key",body).statusCode());waitReplica();
  assertEquals(1,count("HONBAB_OFFER_REPLICA_URL","select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?",synced.appointment()));
  proxy.partition();try {try {var unavailable=post(synced,"/result","synced-key",body);assertTrue(unavailable.statusCode()>=500,"DB 단절을 정상 조회로 표시하면 안 됩니다.");}catch(java.io.IOException expected){} }finally{proxy.restore();}
  awaitResult(synced,"synced-key",body,"CONFIRMED");
  boolean disconnected=false,paused=false;
  try {
   docker("network","disconnect",NET,REPLICA);disconnected=true;
   assertEquals(200,post(lagged,"","lagged-key",body).statusCode());
   assertEquals(1,count("HONBAB_OFFER_SOURCE_URL","select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?",lagged.appointment()));
   assertEquals(0,count("HONBAB_OFFER_REPLICA_URL","select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?",lagged.appointment()));
   // Test-only deterministic controller: fence the old writer before promoting the lagging replica.
   execute("HONBAB_OFFER_SOURCE_URL","set global super_read_only=ON");docker("pause",SOURCE);paused=true;
   execute("HONBAB_OFFER_REPLICA_URL","stop replica");execute("HONBAB_OFFER_REPLICA_URL","set global super_read_only=OFF");
   proxy.switchTarget(replicaPort);
   awaitResult(synced,"synced-key",body,"CONFIRMED");awaitResult(lagged,"lagged-key",body,"UNKNOWN");
   assertEquals(200,post(synced,"","synced-key",body).statusCode());
   assertEquals(1,count("HONBAB_OFFER_REPLICA_URL","select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?",synced.appointment()));
   assertEquals(0,count("HONBAB_OFFER_REPLICA_URL","select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?",lagged.appointment()));
  } finally {
   try{execute("HONBAB_OFFER_REPLICA_URL","set global super_read_only=ON");}catch(Exception ignored){}
   if(paused)try{docker("unpause",SOURCE);}catch(Exception ignored){}
   if(disconnected)try{docker("network","connect",NET,REPLICA);}catch(Exception ignored){}
  }
 }
}
