package sihyeong.johbab.recruitment.infrastructure;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.recruitment.domain.entity.Recruitment;
public interface RecruitmentRepository extends JpaRepository<Recruitment,Long> {
    @Query(value="""
        select r from Recruitment r, RecruitmentRevision v
        where r.area.id=:area and r.status <> sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.CANCELLED
        and v.recruitment=r and v.revisionNo=(select max(v2.revisionNo) from RecruitmentRevision v2 where v2.recruitment=r)
        and not exists (select b.id from MemberBlock b where b.active=true and ((b.blocker.id=:actor and b.blocked=r.author) or (b.blocker=r.author and b.blocked.id=:actor)))
        and not exists (select x.id from MemberRestriction x where x.member=r.author and x.active=true and (x.expiresAt is null or x.expiresAt>current_timestamp))
        order by case when r.status=sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.OPEN then 0 else 1 end, v.mealStart, r.id
        """, countQuery="""
        select count(r) from Recruitment r where r.area.id=:area and r.status <> sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.CANCELLED
        and exists (select v.id from RecruitmentRevision v where v.recruitment=r)
        and not exists (select b.id from MemberBlock b where b.active=true and ((b.blocker.id=:actor and b.blocked=r.author) or (b.blocker=r.author and b.blocked.id=:actor)))
        and not exists (select x.id from MemberRestriction x where x.member=r.author and x.active=true and (x.expiresAt is null or x.expiresAt>current_timestamp))
        """)
    Page<Recruitment> visibleByArea(@Param("actor") long actor,@Param("area") long area,Pageable pageable);
    @Query("select r.id from Recruitment r where r.author.id=:author and r.status<>sihyeong.johbab.recruitment.domain.entity.Recruitment.Status.CANCELLED order by r.id")
    java.util.List<Long> activeAuthoredIds(@Param("author") long author);
    @Query("select r.author.id from Recruitment r where r.id=:id")
    Optional<Long> findAuthorId(@Param("id") long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE) @Query("select r from Recruitment r where r.id = :id")
    Optional<Recruitment> findLocked(@Param("id") long id);
}
