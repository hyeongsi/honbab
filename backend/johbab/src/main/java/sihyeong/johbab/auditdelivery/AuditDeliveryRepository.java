package sihyeong.johbab.auditdelivery;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AuditDeliveryRepository extends JpaRepository<AuditDeliveryEvent,Long>{
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select e from AuditDeliveryEvent e where e.id=:id") Optional<AuditDeliveryEvent> locked(@Param("id") long id);
 @Query("select e.id from AuditDeliveryEvent e where e.status=:status and (e.nextAttemptAt is null or e.nextAttemptAt<=:now) order by e.id") List<Long> due(@Param("status") AuditDeliveryEvent.Status status,@Param("now") LocalDateTime now,Pageable page);
 @Query("select e.id from AuditDeliveryEvent e where e.status=:status and e.claimedAt<:before order by e.id") List<Long> stale(@Param("status") AuditDeliveryEvent.Status status,@Param("before") LocalDateTime before,Pageable page);
 @Query("select count(e) from AuditDeliveryEvent e where e.status<>:verified and e.createdAt<=:before") long overdue(@Param("verified") AuditDeliveryEvent.Status verified,@Param("before") LocalDateTime before);
 boolean existsBySourceAuditId(long id);
 long countByStatus(AuditDeliveryEvent.Status status);
 @Query("select count(e) from AuditDeliveryEvent e where e.status=:status and (e.receiptReference is null or e.receiptRetentionAt is null)") long missingReceipt(@Param("status") AuditDeliveryEvent.Status status);
 @Query("select count(e) from AuditDeliveryEvent e where e.status=:status and e.receiptRetentionAt is not null and e.receiptRetentionAt<=:now") long expiredReceipt(@Param("status") AuditDeliveryEvent.Status status,@Param("now") LocalDateTime now);
 @Query("select count(e) from AuditDeliveryEvent e where e.status=:status and e.createdAt<=:before and (e.receiptReference is null or e.receiptRetentionAt is null or e.receiptRetentionAt<=:now)") long receiptProblems(@Param("status") AuditDeliveryEvent.Status status,@Param("before") LocalDateTime before,@Param("now") LocalDateTime now);
 java.util.List<AuditDeliveryEvent> findByIdGreaterThanOrderById(long id,Pageable page);
}
