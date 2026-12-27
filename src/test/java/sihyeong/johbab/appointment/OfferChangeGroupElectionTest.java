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

@EnabledIfEnvironmentVariable(named="HONBAB_OFFER_GROUP_TEST",matches="1")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties={"spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate","spring.jpa.properties.hibernate.jdbc.time_zone=UTC","spring.datasource.hikari.connection-timeout=3000","spring.datasource.hikari.validation-timeout=1000"})
@Import(OfferChangeMultiServerRecoveryTest.TestAuth.class)
@ContextConfiguration(initializers=OfferChangeGroupElectionTest.Isolation.class)
class OfferChangeGroupElectionTest {
 private static final String GROUP="codex-offer-group-isolated";
 private static final Map<String,String> NODES=Map.of("codex-offer-group-a","HONBAB_OFFER_GROUP_A_URL","codex-offer-group-b","HONBAB_OFFER_GROUP_B_URL","codex-offer-group-c","HONBAB_OFFER_GROUP_C_URL");
 private static RecoveryTcpProxy proxy;private static Map<String,Integer> ports;
 @LocalServerPort int port;@MockitoBean RecruitmentSafetyGate gate;
 @Autowired PlatformTransactionManager manager;@Autowired RecruitmentMemberRepository members;@Autowired RecruitmentAreaRepository areas;
 @Autowired MealOfferRepository offers;@Autowired AppointmentRepository appointments;@Autowired AppointmentMemberRepository participants;
 public static class Isolation implements ApplicationContextInitializer<ConfigurableApplicationContext> {
  @Override public void initialize(ConfigurableApplicationContext context){try{
   verifyGroup();var values=new java.util.HashMap<String,Integer>();for(var entry:NODES.entrySet())values.put(entry.getKey(),verifiedPort(entry.getValue(),entry.getKey()));ports=Map.copyOf(values);
   proxy=new RecoveryTcpProxy(ports.get("codex-offer-group-a"));
   String url="jdbc:mysql://127.0.0.1:"+proxy.port()+"/offer_group_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&connectTimeout=1500&socketTimeout=3000";
   context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("isolatedGroupProxy",Map.of("spring.datasource.url",url)));
   context.addApplicationListener(event->{if(event instanceof ContextClosedEvent)try{proxy.close();}catch(Exception ignored){}});
  }catch(Exception ex){throw new IllegalStateException("격리 그룹 시험 환경이 아닙니다.",ex);}}
 }
 static String docker(String... args)throws Exception{return OfferChangeMultiServerRecoveryTest.docker(args);}
 static void verifyGroup()throws Exception {
  if(!"offer_group_isolated".equals(docker("network","inspect","-f","{{.Labels.honbab_test}}",GROUP)))throw new IllegalStateException("group network mismatch");
  for(String node:NODES.keySet())if(!"offer_group_isolated".equals(docker("inspect","-f","{{.Config.Labels.honbab_test}}",node)))throw new IllegalStateException("group node mismatch");
 }
 static int verifiedPort(String env,String container)throws Exception {
  String url=System.getenv(env);var match=java.util.regex.Pattern.compile("^jdbc:mysql://127\\.0\\.0\\.1:(\\d{1,5})/offer_group_test(?:\\?.*)?$").matcher(url==null?"":url);
  if(!match.matches() || !docker("port",container,"3306/tcp").equals("127.0.0.1:"+match.group(1)))throw new IllegalStateException("group DB address mismatch");return Integer.parseInt(match.group(1));
 }
 static Connection db(String node)throws SQLException{return DriverManager.getConnection(System.getenv(NODES.get(node)),"root","");}
 static String primary(String node)throws SQLException {try(var c=db(node);var s=c.createStatement();var r=s.executeQuery("select MEMBER_HOST from performance_schema.replication_group_members where MEMBER_STATE='ONLINE' and MEMBER_ROLE='PRIMARY'")){return r.next()?r.getString(1):null;}}
 static void waitAllExecuted()throws SQLException {
  String gtid;try(var c=db("codex-offer-group-a");var s=c.createStatement();var r=s.executeQuery("select @@global.gtid_executed")){r.next();gtid=r.getString(1);}
  for(String node:new String[]{"codex-offer-group-b","codex-offer-group-c"})try(var c=db(node);var s=c.prepareStatement("select wait_for_executed_gtid_set(?,30)")){s.setString(1,gtid);try(var r=s.executeQuery()){r.next();assertEquals(0,r.getInt(1));}}
 }
 record Fixture(long actor,long appointment) {}
 Fixture fixture(){return new TransactionTemplate(manager).execute(t->{
  var a=members.saveAndFlush(Member.builder().createdById("test").nickname("a").build());var b=members.saveAndFlush(Member.builder().createdById("test").nickname("b").build());
  var area=areas.saveAndFlush(Area.builder().createdById("test").externalAreaCode("election-"+a.getId()).name("area").build());var now=LocalDateTime.now(ZoneOffset.UTC).withNano(0);var start=now.plusDays(2);
  var offer=offers.saveAndFlush(MealOffer.builder().createdById("test").sender(a).recipient(b).area(area).mealStart(start).mealEnd(start.plusHours(1)).food("old").meetingPlace("test").status(MealOffer.Status.ACCEPTED).build());
  var ap=appointments.saveAndFlush(Appointment.builder().createdById("test").offer(offer).mealStart(start).mealEnd(start.plusHours(1)).food("old").status(Appointment.Status.CONFIRMED).build());
  participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(a).joinedAt(now).build());participants.saveAndFlush(AppointmentMember.builder().createdById("test").appointment(ap).member(b).joinedAt(now).build());return new Fixture(a.getId(),ap.getId());
 });}
 @Test void groupAutomaticallyElectsNewPrimaryAndCommittedResultSurvives()throws Exception {
  assertEquals("codex-offer-group-a",primary("codex-offer-group-a"));var f=fixture();var body=OfferChangeMultiServerRecoveryTest.jsonStart();var path="/api/v1/appointments/"+f.appointment()+"/offer-changes";
  assertEquals(200,OfferChangeMultiServerRecoveryTest.post(port,f.actor(),path,"group-key",body).statusCode());waitAllExecuted();
  boolean paused=false;
  try {
   verifyGroup();docker("pause","codex-offer-group-a");paused=true;
   String elected=null;for(int i=0;i<60;i++){try{String b=primary("codex-offer-group-b"),c=primary("codex-offer-group-c");if(b!=null && b.equals(c) && !b.equals("codex-offer-group-a")){elected=b;break;}}catch(SQLException ignored){}Thread.sleep(500);}
   assertNotNull(elected,"두 생존 노드가 새 주 노드를 자동 선출해야 합니다.");proxy.switchTarget(ports.get(elected));
   boolean recovered=false;for(int i=0;i<20 && !recovered;i++){try{recovered=OfferChangeMultiServerRecoveryTest.confirmed(OfferChangeMultiServerRecoveryTest.post(port,f.actor(),path+"/result","group-key",body));}catch(Exception ignored){}if(!recovered)Thread.sleep(500);}
   assertTrue(recovered,"새 주 노드에서 확정 결과를 복구해야 합니다.");
   assertEquals(200,OfferChangeMultiServerRecoveryTest.post(port,f.actor(),path,"group-key",body).statusCode());
   try(var c=db(elected);var s=c.prepareStatement("select count(*) from TB_APM_OFFER_CHANGE where APPOINTMENT_ID=?")){s.setLong(1,f.appointment());try(var r=s.executeQuery()){r.next();assertEquals(1,r.getLong(1));}}
  } finally {if(paused)try{docker("unpause","codex-offer-group-a");}catch(Exception ignored){}}
 }
}
