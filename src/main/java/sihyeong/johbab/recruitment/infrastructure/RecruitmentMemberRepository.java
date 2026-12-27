package sihyeong.johbab.recruitment.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import sihyeong.johbab.member.domain.entity.Member;
public interface RecruitmentMemberRepository extends JpaRepository<Member,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findLocked(@Param("id") long id);
}
