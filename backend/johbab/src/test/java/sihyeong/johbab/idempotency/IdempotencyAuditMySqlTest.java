package sihyeong.johbab.idempotency;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.dao.DataAccessException;
import sihyeong.johbab.common.exception.BizException;
@EnabledIfEnvironmentVariable(named="HONBAB_AUDIT_MYSQL_URL",matches=".+")
@SpringBootTest(properties={"spring.config.import=optional:classpath:config/database-dev.properties","spring.datasource.url=${HONBAB_AUDIT_MYSQL_URL}","spring.datasource.username=root","spring.datasource.password=","spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","spring.jpa.hibernate.ddl-auto=validate"})
class IdempotencyAuditMySqlTest {
 @Autowired JdbcTemplate jdbc;@Autowired IdempotencyAuditGuard guard;
 @Test void appendOnlyTriggerAndMissingProtectionFailClosed() throws Exception {
  guard.requireAppendOnly();jdbc.update("insert into TB_API_IDEMPOTENCY_AUDIT(run_id,operator_id,event_type,cutoff_at,created_at) values ('test-run',1,'STARTED',NOW(6),NOW(6))");
  assertThrows(DataAccessException.class,()->jdbc.update("update TB_API_IDEMPOTENCY_AUDIT set event_type='MODIFIED' where run_id='test-run'"));
  assertThrows(DataAccessException.class,()->jdbc.update("delete from TB_API_IDEMPOTENCY_AUDIT where run_id='test-run'"));
  var eventId=java.util.UUID.randomUUID().toString();jdbc.update("insert into TB_SEC_AUDIT_DELIVERY(event_id,category,payload,created_at,status) values (?,'AUTHENTICATION_FAILURE','v1|OTHER',NOW(6),'PENDING')",eventId);
  assertThrows(DataAccessException.class,()->jdbc.update("update TB_SEC_AUDIT_DELIVERY set payload='changed' where event_id=?",eventId));
  assertThrows(DataAccessException.class,()->jdbc.update("delete from TB_SEC_AUDIT_DELIVERY where event_id=?",eventId));
  assertEquals(1,jdbc.update("update TB_SEC_AUDIT_DELIVERY set status='UNKNOWN' where event_id=?",eventId));
  jdbc.execute("CREATE USER 'codex_audit_test'@'%' IDENTIFIED BY 'temporary-test-password'");
  try{
   String db=jdbc.queryForObject("select database()",String.class);assertNotNull(db);assertTrue(db.matches("[a-zA-Z0-9_]+"));
   jdbc.execute("GRANT EXECUTE ON PROCEDURE "+db+".sp_idem_audit_guard TO 'codex_audit_test'@'%'");
   jdbc.execute("GRANT SELECT, INSERT ON "+db+".TB_API_IDEMPOTENCY_AUDIT TO 'codex_audit_test'@'%'");
   try(var limited=java.sql.DriverManager.getConnection(System.getenv("HONBAB_AUDIT_MYSQL_URL"),"codex_audit_test","temporary-test-password");var stmt=limited.createStatement()){
    try(var rows=stmt.executeQuery("CALL sp_idem_audit_guard()")){assertTrue(rows.next());assertEquals(4,rows.getInt(1));}
    assertThrows(java.sql.SQLException.class,()->stmt.execute("DROP TRIGGER tr_idem_audit_no_update"));
    assertThrows(java.sql.SQLException.class,()->stmt.execute("TRUNCATE TABLE TB_API_IDEMPOTENCY_AUDIT"));
   }
  }finally{jdbc.execute("DROP USER 'codex_audit_test'@'%'");}
  jdbc.execute("DROP TRIGGER tr_idem_audit_no_update");assertThrows(BizException.class,guard::requireAppendOnly);
 }
}
