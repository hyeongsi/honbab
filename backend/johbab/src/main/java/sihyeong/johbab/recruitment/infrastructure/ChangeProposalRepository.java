package sihyeong.johbab.recruitment.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.List;
import sihyeong.johbab.recruitment.domain.entity.ChangeProposal;
public interface ChangeProposalRepository extends JpaRepository<ChangeProposal,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from ChangeProposal c where c.id=:id and c.recruitment.id=:recruitment")
    java.util.Optional<ChangeProposal> findLocked(@org.springframework.data.repository.query.Param("id") long id,@org.springframework.data.repository.query.Param("recruitment") long recruitment);
    @org.springframework.data.jpa.repository.Query("select c.id from ChangeProposal c where c.status=sihyeong.johbab.recruitment.domain.entity.ChangeProposal.Status.PENDING and c.responseDeadline<=:now order by c.id")
    List<Long> dueIds(@org.springframework.data.repository.query.Param("now") java.time.LocalDateTime now,org.springframework.data.domain.Pageable page);
    @org.springframework.data.jpa.repository.Query("select c.recruitment.id from ChangeProposal c where c.id=:id")
    java.util.Optional<Long> recruitmentId(@org.springframework.data.repository.query.Param("id") long id);
    @org.springframework.data.jpa.repository.Query("select max(c.id) from ChangeProposal c where c.status=sihyeong.johbab.recruitment.domain.entity.ChangeProposal.Status.PENDING and (c.responseDeadline<=:threshold or c.baseRevision.mealStart<=:threshold)")
    Long maxRelevantId(@org.springframework.data.repository.query.Param("threshold") java.time.LocalDateTime threshold);
    @org.springframework.data.jpa.repository.Query("select c.id from ChangeProposal c where c.status=sihyeong.johbab.recruitment.domain.entity.ChangeProposal.Status.PENDING and (c.responseDeadline<=:threshold or c.baseRevision.mealStart<=:threshold) and c.id>:after and c.id<=:upper order by c.id")
    List<Long> relevantIds(@org.springframework.data.repository.query.Param("threshold") java.time.LocalDateTime threshold,@org.springframework.data.repository.query.Param("after") long after,@org.springframework.data.repository.query.Param("upper") long upper,org.springframework.data.domain.Pageable page);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ChangeProposal> findByRecruitmentIdAndStatus(long recruitmentId,ChangeProposal.Status status);
}
