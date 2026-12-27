package sihyeong.johbab.safety;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface RestrictionRecoveryAlertRepository extends JpaRepository<RestrictionRecoveryAlert,Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from RestrictionRecoveryAlert a where a.id=:id")
    java.util.Optional<RestrictionRecoveryAlert> findLocked(@Param("id") long id);
    @Query("select a.id from RestrictionRecoveryAlert a where a.deliveryStatus in :statuses and (a.nextAttemptAt is null or a.nextAttemptAt<=:now) order by a.id")
    List<Long> due(@Param("statuses") java.util.Collection<RestrictionRecoveryAlert.DeliveryStatus> statuses,@Param("now") java.time.LocalDateTime now,Pageable pageable);
    @Query("select a.id from RestrictionRecoveryAlert a where a.deliveryStatus=:status and a.claimedAt<:before order by a.id")
    List<Long> stale(@Param("status") RestrictionRecoveryAlert.DeliveryStatus status,@Param("before") java.time.LocalDateTime before,Pageable pageable);
    @Query("select a from RestrictionRecoveryAlert a join fetch a.restriction where (:afterId is null or a.id > :afterId) order by a.id")
    List<RestrictionRecoveryAlert> list(@Param("afterId") Long afterId,Pageable pageable);
    @Query("select a from RestrictionRecoveryAlert a where a.restriction.id=:restrictionId order by a.id")
    List<RestrictionRecoveryAlert> findByRestrictionIdOrderByIdAsc(@Param("restrictionId") long restrictionId);
}
