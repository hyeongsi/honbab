package sihyeong.johbab.idempotency;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface IdempotencyRepository extends JpaRepository<IdempotencyRecord,Long> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select r from IdempotencyRecord r where r.id = :id")
    Optional<IdempotencyRecord> findLockedById(@org.springframework.data.repository.query.Param("id") long id);
    @org.springframework.data.jpa.repository.Query("select r from IdempotencyRecord r where r.id > :after and r.createdAt is not null and r.createdAt < :cutoff and r.resultValue is not null order by r.id")
    java.util.List<IdempotencyRecord> eligible(@org.springframework.data.repository.query.Param("after") long after,@org.springframework.data.repository.query.Param("cutoff") java.time.LocalDateTime cutoff,org.springframework.data.domain.Pageable page);
    Optional<IdempotencyRecord> findByMemberIdAndOperationAndKeyHash(long memberId,String operation,String keyHash);
}
