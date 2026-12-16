package sihyeong.johbab.recruitment.infrastructure;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import sihyeong.johbab.recruitment.domain.entity.RecruitmentRevision;
public interface RevisionRepository extends JpaRepository<RecruitmentRevision,Long> {
    Optional<RecruitmentRevision> findFirstByRecruitmentIdOrderByRevisionNoDesc(long recruitmentId);
}
