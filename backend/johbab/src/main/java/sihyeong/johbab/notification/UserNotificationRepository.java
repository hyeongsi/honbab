package sihyeong.johbab.notification;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface UserNotificationRepository extends JpaRepository<UserNotification,Long> {
    boolean existsByMember_IdAndEventKey(long memberId,String eventKey);
    @Query("select n from UserNotification n where n.member.id=:member and n.id<:before order by n.id desc")
    List<UserNotification> before(@Param("member") long member,@Param("before") long before,Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from UserNotification n where n.id=:id and n.member.id=:member")
    Optional<UserNotification> findOwnLocked(@Param("id") long id,@Param("member") long member);
}
