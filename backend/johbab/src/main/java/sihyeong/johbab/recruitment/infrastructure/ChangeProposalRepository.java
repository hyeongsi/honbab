package sihyeong.johbab.recruitment.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.List;
import sihyeong.johbab.recruitment.domain.entity.ChangeProposal;
public interface ChangeProposalRepository extends JpaRepository<ChangeProposal,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<ChangeProposal> findByRecruitmentIdAndStatus(long recruitmentId,ChangeProposal.Status status);
}
