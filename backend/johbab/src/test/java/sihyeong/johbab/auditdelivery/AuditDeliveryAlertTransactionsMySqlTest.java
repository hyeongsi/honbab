package sihyeong.johbab.auditdelivery;
import static org.junit.jupiter.api.Assertions.*;
import java.time.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
@org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="HONBAB_ALERT_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=${HONBAB_ALERT_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate"})
class AuditDeliveryAlertTransactionsMySqlTest {
 @Autowired AuditDeliveryAlertRepository alerts;@Autowired AuditDeliveryAlertTransactions tx;
 @BeforeEach void setup(){alerts.deleteAll();alerts.saveAndFlush(new AuditDeliveryAlert("DELIVERY",LocalDateTime.now(ZoneOffset.UTC)));}
 @Test void concurrentClaimsAllowOnlyOneSender() throws Exception {
  var now=LocalDateTime.now(ZoneOffset.UTC);var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
  try{var a=pool.submit(()->{start.await();return tx.claim(now);});var b=pool.submit(()->{start.await();return tx.claim(now);});start.countDown();var x=a.get(10,TimeUnit.SECONDS);var y=b.get(10,TimeUnit.SECONDS);assertTrue((x==null) != (y==null));}finally{pool.shutdownNow();}
 }
 @Test void staleClaimRemainsUnknownUntilExplicitRearm(){var now=LocalDateTime.now(ZoneOffset.UTC);var token=tx.claim(now.minusMinutes(10));assertNotNull(token);tx.stale(now.minusMinutes(5),now);assertEquals(AuditDeliveryAlert.Status.UNKNOWN,alerts.findById("DELIVERY").orElseThrow().getStatus());tx.accepted(token,now);assertNull(tx.claim(now));assertTrue(tx.rearm(now));assertNotNull(tx.claim(now));}
}
