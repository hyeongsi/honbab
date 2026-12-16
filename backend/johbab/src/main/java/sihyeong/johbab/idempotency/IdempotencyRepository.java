package sihyeong.johbab.idempotency;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
public interface IdempotencyRepository extends JpaRepository<IdempotencyRecord,Long> {
    Optional<IdempotencyRecord> findByMemberIdAndOperationAndKeyHash(long memberId,String operation,String keyHash);
}
