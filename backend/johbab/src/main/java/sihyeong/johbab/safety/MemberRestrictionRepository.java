package sihyeong.johbab.safety;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.time.LocalDateTime;
public interface MemberRestrictionRepository extends JpaRepository<MemberRestriction,Long> {
    @Query("select count(r)>0 from MemberRestriction r where r.member.id=:member and r.active=true and (r.expiresAt is null or r.expiresAt>:now)")
    boolean isEffective(@Param("member") long memberId,@Param("now") LocalDateTime now);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MemberRestriction r where r.id=:id") Optional<MemberRestriction> findLocked(@Param("id") long id);
}
