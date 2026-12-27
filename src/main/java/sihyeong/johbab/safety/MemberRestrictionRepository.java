package sihyeong.johbab.safety;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.time.LocalDateTime;
public interface MemberRestrictionRepository extends JpaRepository<MemberRestriction,Long> {
    @Query("select r from MemberRestriction r where r.member.id in :members and r.active=true and r.cancellationStatus in :statuses and (r.startsAt is null or r.startsAt<:mealStart) order by r.startsAt")
    java.util.List<MemberRestriction> unresolvedForMembers(@Param("members") java.util.Collection<Long> members,@Param("statuses") java.util.Collection<MemberRestriction.CancellationStatus> statuses,@Param("mealStart") LocalDateTime mealStart);
    @Query("select count(r)>0 from MemberRestriction r where r.member.id=:member and r.active=true and (r.expiresAt is null or r.expiresAt>:now)")
    boolean isEffective(@Param("member") long memberId,@Param("now") LocalDateTime now);
    @Query("select r.id from MemberRestriction r where r.active=true and r.cancellationStatus=sihyeong.johbab.safety.MemberRestriction.CancellationStatus.PENDING and (r.cancellationNextAt is null or r.cancellationNextAt<=:now) order by r.id")
    java.util.List<Long> dueCancellations(@Param("now") LocalDateTime now,org.springframework.data.domain.Pageable pageable);
    @Query("select r from MemberRestriction r where r.cancellationStatus in :statuses and (:afterId is null or r.id > :afterId) order by r.id")
    java.util.List<MemberRestriction> findUnresolved(@Param("statuses") java.util.Collection<MemberRestriction.CancellationStatus> statuses, @Param("afterId") Long afterId, org.springframework.data.domain.Pageable pageable);
    @Query("select r.member.id from MemberRestriction r where r.id=:id") Optional<Long> findMemberId(@Param("id") long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from MemberRestriction r where r.id=:id") Optional<MemberRestriction> findLocked(@Param("id") long id);
}
