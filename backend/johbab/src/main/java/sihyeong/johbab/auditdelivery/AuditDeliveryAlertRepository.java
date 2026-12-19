package sihyeong.johbab.auditdelivery;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
public interface AuditDeliveryAlertRepository extends JpaRepository<AuditDeliveryAlert,String>{
 @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE) @Query("select a from AuditDeliveryAlert a where a.key=:key") Optional<AuditDeliveryAlert> locked(@Param("key") String key);
}
