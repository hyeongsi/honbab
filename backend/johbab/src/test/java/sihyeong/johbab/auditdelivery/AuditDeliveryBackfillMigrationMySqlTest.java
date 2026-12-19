package sihyeong.johbab.auditdelivery;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
@EnabledIfEnvironmentVariable(named="HONBAB_BACKFILL_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=${HONBAB_BACKFILL_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate"})
class AuditDeliveryBackfillMigrationMySqlTest {
 @MockitoBean ImmutableAuditDestination destination;
 @Autowired AuditDeliveryWorker worker;@Autowired AuditDeliveryRepository events;
 @Test void queuesExistingAuditOnceWithoutPretendingToDeliver(){
  when(destination.ready()).thenReturn(false);worker.runOnce();worker.runOnce();
  var rows=events.findAll();assertEquals(1,rows.size());assertEquals("IDEMPOTENCY_AUDIT",rows.getFirst().getCategory());assertEquals(AuditDeliveryEvent.Status.PENDING,rows.getFirst().getStatus());assertTrue(rows.getFirst().getPayload().contains("11111111-1111-1111-1111-111111111111"));
 }
}
