package sihyeong.johbab.chat.infrastructure;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.chat.domain.entity.ChatMessage;
public interface ChatMessageRepository extends JpaRepository<ChatMessage,Long> {
    @Query("select coalesce(max(m.id),0) from ChatMessage m where m.appointment.id=:appointment")
    long latestId(@Param("appointment") long appointment);
    @Query("select m from ChatMessage m join fetch m.sender where m.appointment.id=:appointment and m.id>:afterId and m.createdAt>=:joinedAt and (:until is null or m.createdAt<:until) order by m.id asc")
    List<ChatMessage> visibleAfter(@Param("appointment") long appointment,@Param("afterId") long afterId,@Param("joinedAt") LocalDateTime joinedAt,@Param("until") LocalDateTime until,Pageable page);
    @Query("select m from ChatMessage m join fetch m.sender where m.appointment.id=:appointment and m.id<:beforeId and m.createdAt>=:joinedAt and (:until is null or m.createdAt<:until) order by m.id desc")
    List<ChatMessage> visible(@Param("appointment") long appointment,@Param("beforeId") long beforeId,@Param("joinedAt") LocalDateTime joinedAt,@Param("until") LocalDateTime until,Pageable page);
}
