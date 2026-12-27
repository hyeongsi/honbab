package sihyeong.johbab.idempotency;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import sihyeong.johbab.common.exception.BizException;
import sihyeong.johbab.common.response.code.CommonErrorCode;
/** Fail closed when the MySQL append-only audit triggers are unavailable. */
@Component
public class IdempotencyAuditGuard {
 private static final org.slf4j.Logger log=org.slf4j.LoggerFactory.getLogger(IdempotencyAuditGuard.class);
 private final JdbcTemplate jdbc;
 public IdempotencyAuditGuard(JdbcTemplate jdbc){this.jdbc=jdbc;}
 public void requireAppendOnly(){
   try {
     var n=jdbc.queryForObject("CALL sp_idem_audit_guard()",Integer.class);
     if(n!=null && n==4) return;
   } catch(org.springframework.dao.DataAccessException ignored) { }
   log.error("event=IDEMPOTENCY_AUDIT_PROTECTION_UNAVAILABLE");
   throw new BizException(CommonErrorCode.SERVICE_UNAVAILABLE);
 }
}
