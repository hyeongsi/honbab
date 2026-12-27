package sihyeong.johbab.recruitment.infrastructure;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import sihyeong.johbab.member.domain.entity.MemberArea;
public interface RecruitmentMemberAreaRepository extends JpaRepository<MemberArea,Long> {
    boolean existsByMemberIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(long id, LocalDateTime threshold);
    boolean existsByMemberIdAndAreaId(long memberId,long areaId);
    boolean existsByMemberIdAndAreaIdAndPrimaryAreaFalse(long memberId,long areaId);
    boolean existsByMemberIdAndAreaIdAndPrimaryAreaTrueAndAreaVerifiedAtAfter(long memberId,long areaId,LocalDateTime threshold);
}
