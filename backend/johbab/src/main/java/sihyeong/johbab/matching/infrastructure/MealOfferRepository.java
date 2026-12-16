package sihyeong.johbab.matching.infrastructure;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.matching.domain.entity.MealOffer;
public interface MealOfferRepository extends JpaRepository<MealOffer,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MealOffer o where o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING and (o.sender.id=:member or o.recipient.id=:member) order by o.id")
    List<MealOffer> pendingAffectedByRestriction(@Param("member") long member);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MealOffer o where o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING and ((o.sender.id=:one and o.recipient.id=:two) or (o.sender.id=:two and o.recipient.id=:one)) order by o.id")
    List<MealOffer> pendingBetween(@Param("one") long one,@Param("two") long two);
}
