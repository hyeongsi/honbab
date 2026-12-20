package sihyeong.johbab.matching.infrastructure;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.matching.domain.entity.MealOffer;
public interface MealOfferRepository extends JpaRepository<MealOffer,Long> {
    @Query("select o from MealOffer o join fetch o.sender join fetch o.recipient join fetch o.area where o.sender.id=:actor and o.id<:before order by o.id desc")
    List<MealOffer> sentBefore(@Param("actor") long actor,@Param("before") long before,org.springframework.data.domain.Pageable page);
    @Query("select o from MealOffer o join fetch o.sender join fetch o.recipient join fetch o.area where o.recipient.id=:actor and o.id<:before order by o.id desc")
    List<MealOffer> receivedBefore(@Param("actor") long actor,@Param("before") long before,org.springframework.data.domain.Pageable page);
    @Query("select o from MealOffer o join fetch o.sender join fetch o.recipient join fetch o.area where o.id=:id and (o.sender.id=:actor or o.recipient.id=:actor)")
    java.util.Optional<MealOffer> findForMember(@Param("id") long id,@Param("actor") long actor);
    @Query("select o.recipient.id from MealOffer o where o.id=:id and o.sender.id=:sender")
    java.util.Optional<Long> recipientForSender(@Param("id") long id,@Param("sender") long sender);
    @Query("select max(o.id) from MealOffer o where o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING and o.mealStart<=:now")
    Long maxDueId(@Param("now") java.time.LocalDateTime now);
    @Query("select o.id from MealOffer o where o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING and o.mealStart<=:now and o.id>:after and o.id<=:upper order by o.id")
    List<Long> dueIds(@Param("now") java.time.LocalDateTime now,@Param("after") long after,@Param("upper") long upper,org.springframework.data.domain.Pageable page);
    @Query("select count(o)>0 from MealOffer o where o.sender.id=:sender and o.recipient.id=:recipient and o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.REJECTED and o.processedAt>:since")
    boolean rejectedSince(@Param("sender") long sender,@Param("recipient") long recipient,@Param("since") java.time.LocalDateTime since);
    @Query("select o.sender.id from MealOffer o where o.id=:id")
    java.util.Optional<Long> senderId(@Param("id") long id);
    @Query("select o.recipient.id from MealOffer o where o.id=:id")
    java.util.Optional<Long> recipientId(@Param("id") long id);
    @Query("select o.sender.id from MealOffer o where o.id=:id and o.recipient.id=:recipient")
    java.util.Optional<Long> senderForRecipient(@Param("id") long id,@Param("recipient") long recipient);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MealOffer o where o.id=:id")
    java.util.Optional<MealOffer> findLocked(@Param("id") long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MealOffer o where o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING and (o.sender.id=:member or o.recipient.id=:member) order by o.id")
    List<MealOffer> pendingAffectedByRestriction(@Param("member") long member);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from MealOffer o where o.status=sihyeong.johbab.matching.domain.entity.MealOffer.Status.PENDING and ((o.sender.id=:one and o.recipient.id=:two) or (o.sender.id=:two and o.recipient.id=:one)) order by o.id")
    List<MealOffer> pendingBetween(@Param("one") long one,@Param("two") long two);
}
