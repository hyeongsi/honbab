package sihyeong.johbab.recruitment.infrastructure;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.recruitment.domain.entity.ChangeResponse;
public interface ChangeResponseRepository extends JpaRepository<ChangeResponse,Long> {
    @Query("select r from ChangeResponse r where r.proposal.id=:proposal and r.appointmentMember.member.id=:member")
    java.util.Optional<ChangeResponse> findForMember(@Param("proposal") long proposal,@Param("member") long member);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ChangeResponse r join fetch r.appointmentMember p join fetch p.member where r.proposal.id=:proposal order by r.id")
    List<ChangeResponse> lockedForProposal(@Param("proposal") long proposal);
}
