package sihyeong.johbab.recruitment.infrastructure;
import java.util.Collection;
import java.util.Optional;
import java.util.List;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.JpaRepository;
import sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication;
public interface ApplicationRepository extends JpaRepository<RecruitmentApplication,Long> {
    @Query("select a.recruitment.id from RecruitmentApplication a where a.id=:id and a.applicant.id=:applicant")
    Optional<Long> findRecruitmentIdForApplicant(@Param("id") long id,@Param("applicant") long applicant);
    @Query("select a.applicant.id from RecruitmentApplication a where a.id=:id and a.recruitment.id=:recruitment")
    Optional<Long> findApplicantId(@Param("id") long id,@Param("recruitment") long recruitment);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from RecruitmentApplication a where a.id = :id")
    Optional<RecruitmentApplication> findLocked(@Param("id") long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from RecruitmentApplication a where a.status=sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING and (a.applicant.id=:member or a.recruitment.author.id=:member) order by a.recruitment.id,a.id")
    List<RecruitmentApplication> pendingAffectedByRestriction(@Param("member") long member);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from RecruitmentApplication a where a.status=sihyeong.johbab.recruitment.domain.entity.RecruitmentApplication.Status.PENDING and ((a.recruitment.author.id=:one and a.applicant.id=:two) or (a.recruitment.author.id=:two and a.applicant.id=:one)) order by a.recruitment.id,a.id")
    List<RecruitmentApplication> pendingBetween(@Param("one") long one,@Param("two") long two);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<RecruitmentApplication> findByRecruitmentIdAndStatus(long recruitmentId, RecruitmentApplication.Status status);
    List<RecruitmentApplication> findByApplicantIdAndIdLessThanOrderByIdDesc(long applicantId,long id,Pageable pageable);
    boolean existsByRecruitmentIdAndApplicantIdAndStatusIn(long recruitmentId,long applicantId,Collection<RecruitmentApplication.Status> statuses);
}
