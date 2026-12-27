package sihyeong.johbab.idempotency;
import org.springframework.data.jpa.repository.JpaRepository;
public interface IdempotencyRedactionAuditRepository extends JpaRepository<IdempotencyRedactionAudit,Long> {
 @org.springframework.data.jpa.repository.Query("select a.id from IdempotencyRedactionAudit a where not exists (select e.id from AuditDeliveryEvent e where e.sourceAuditId=a.id) order by a.id")
 java.util.List<Long> undelivered(org.springframework.data.domain.Pageable page);
 @org.springframework.data.jpa.repository.Query("select count(a) from IdempotencyRedactionAudit a where not exists (select e.id from AuditDeliveryEvent e where e.sourceAuditId=a.id)")
 long countUndelivered();
 @org.springframework.data.jpa.repository.Query("select count(a) from IdempotencyRedactionAudit a where a.createdAt<=:before and not exists (select e.id from AuditDeliveryEvent e where e.sourceAuditId=a.id)")
 long countUndeliveredBefore(@org.springframework.data.repository.query.Param("before") java.time.LocalDateTime before);
 java.util.Optional<IdempotencyRedactionAudit> findFirstByRunIdAndEventTypeOrderById(String runId,String eventType);
 long countByRunIdAndEventType(String runId,String eventType);
 java.util.List<IdempotencyRedactionAudit> findByIdGreaterThanOrderById(long after,org.springframework.data.domain.Pageable page);
}
