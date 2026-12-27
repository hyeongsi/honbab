package sihyeong.johbab.safety;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface MemberBlockRepository extends JpaRepository<MemberBlock,Long> {
    Optional<MemberBlock> findByBlockerIdAndBlockedId(long blockerId,long blockedId);
    @Query("select count(b)>0 from MemberBlock b where b.active=true and ((b.blocker.id=:a and b.blocked.id=:b) or (b.blocker.id=:b and b.blocked.id=:a))")
    boolean existsEitherDirection(@Param("a") long a,@Param("b") long b);
    @Query("select b from MemberBlock b where b.active=true and ((b.blocker.id=:a and b.blocked.id=:b) or (b.blocker.id=:b and b.blocked.id=:a))")
    java.util.List<MemberBlock> activeBetween(@Param("a") long a,@Param("b") long b);
}
