package sihyeong.johbab.appointment;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import java.util.concurrent.*;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.safety.MemberBlockService;

@EnabledIfEnvironmentVariable(named="HONBAB_TEST_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.datasource.url=${HONBAB_TEST_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=create-drop","spring.jpa.properties.hibernate.jdbc.time_zone=UTC"})
class OfferAppointmentChangeMySqlTest extends OfferAppointmentChangeServiceTest {
 @Autowired MemberBlockService blockService;
 @Test void resultLookupRacingBlockNeverRemainsVisibleAfterBlock() throws Exception {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);
  service.propose(f.a(),"race-proposal",f.appointment(),start,start.plusHours(1),"new",null);
  var pool=Executors.newFixedThreadPool(2);var startBoth=new CountDownLatch(1);
  try {
   var read=pool.submit(()->{startBoth.await();try{return service.proposalResult(f.a(),"race-proposal",f.appointment(),start,start.plusHours(1),"new",null).status();}catch(BizException e){return "DENIED";}});
   var block=pool.submit(()->{startBoth.await();return blockService.block(f.b(),f.a(),true);});
   startBoth.countDown();var observed=read.get(20,TimeUnit.SECONDS);assertTrue(observed.equals("CONFIRMED") || observed.equals("DENIED"));assertTrue(block.get(20,TimeUnit.SECONDS).active());
   assertThrows(BizException.class,()->service.proposalResult(f.a(),"race-proposal",f.appointment(),start,start.plusHours(1),"new",null));
  } finally {pool.shutdownNow();}
 }
 @Test void resultLookupRacingCommitIsUnknownOrConfirmedAndEventuallyConfirmed() throws Exception {
  var f=fixture();var start=OffsetDateTime.now(ZoneOffset.UTC).plusDays(3).withNano(0);var pool=Executors.newFixedThreadPool(2);var begin=new CountDownLatch(1);
  try {
   var write=pool.submit(()->{begin.await();return service.propose(f.a(),"race-key",f.appointment(),start,start.plusHours(1),"new",null);});
   var read=pool.submit(()->{begin.await();return service.proposalResult(f.a(),"race-key",f.appointment(),start,start.plusHours(1),"new",null);});
   begin.countDown();var proposal=write.get(20,TimeUnit.SECONDS);var first=read.get(20,TimeUnit.SECONDS);
   assertTrue(first.status().equals("UNKNOWN") || (first.status().equals("CONFIRMED") && first.changeId().equals(proposal.changeId())));
   var finalResult=service.proposalResult(f.a(),"race-key",f.appointment(),start,start.plusHours(1),"new",null);assertEquals("CONFIRMED",finalResult.status());assertEquals(proposal.changeId(),finalResult.changeId());
  } finally {pool.shutdownNow();}
 }
}
