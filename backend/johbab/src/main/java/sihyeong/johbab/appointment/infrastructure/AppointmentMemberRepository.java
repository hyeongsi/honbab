package sihyeong.johbab.appointment.infrastructure;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.appointment.domain.entity.AppointmentMember;
public interface AppointmentMemberRepository extends JpaRepository<AppointmentMember,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from AppointmentMember m where m.member.id=:member and m.leftAt is null and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.appointment.id<>:appointment and m.appointment.mealStart<:end and m.appointment.mealEnd>:start")
    List<AppointmentMember> conflictsExcept(@Param("member") long member,@Param("appointment") long appointment,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end);
    @Query("select m from AppointmentMember m join fetch m.appointment a where m.member.id=:member and m.leftAt is null and a.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and a.mealStart<:end and a.mealEnd>:start and (:exclude is null or a.id<>:exclude) and a.id<:before order by a.id desc")
    List<AppointmentMember> ownConflicts(@Param("member") long member,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end,@Param("exclude") Long exclude,@Param("before") long before,org.springframework.data.domain.Pageable pageable);
    @Query("select count(m)>0 from AppointmentMember m where m.member.id=:member and m.leftAt is null and m.appointment.id=:appointment and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED")
    boolean ownsActiveAppointment(@Param("member") long member,@Param("appointment") long appointment);
    @Query("select distinct m.appointment.id from AppointmentMember m where m.member.id=:member and m.appointment.id<:before order by m.appointment.id desc")
    List<Long> listOwnAppointmentIds(@Param("member") long member,@Param("before") long before,org.springframework.data.domain.Pageable pageable);
    @Query("select distinct m.member.id from AppointmentMember m where m.appointment.id=:appointment order by m.member.id")
    List<Long> memberIds(@Param("appointment") long appointment);
    @Query("select m from AppointmentMember m join fetch m.member where m.appointment.id=:appointment order by m.joinedAt desc,m.id desc")
    List<AppointmentMember> history(@Param("appointment") long appointment);
    @Query("select m.appointment.id from AppointmentMember m where m.member.id=:member and m.leftAt is null and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.appointment.mealStart>:since order by m.appointment.id")
    List<Long> confirmedAppointmentIds(@Param("member") long member,@Param("since") LocalDateTime since);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from AppointmentMember m where m.appointment.id=:appointment and m.member.id=:member and m.leftAt is null")
    java.util.Optional<AppointmentMember> findActiveLocked(@Param("appointment") long appointment,@Param("member") long member);
    @Query("select count(a)>0 from AppointmentMember a, AppointmentMember b where a.appointment=b.appointment and a.member.id=:one and b.member.id=:two and a.leftAt is null and b.leftAt is null and a.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and a.appointment.recruitment.participantCapacity>2")
    boolean sharesActiveGroup(@Param("one") long one,@Param("two") long two);
    @Query("select m.member.id from AppointmentMember m where m.appointment.recruitment.id=:recruitment and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.leftAt is null")
    List<Long> activeMemberIds(@Param("recruitment") long recruitment);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from AppointmentMember m join fetch m.member where m.appointment.recruitment.id=:recruitment and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.leftAt is null")
    List<AppointmentMember> activeMembers(@Param("recruitment") long recruitment);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from AppointmentMember m where m.member.id=:member and m.leftAt is null and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and (m.appointment.recruitment is null or m.appointment.recruitment.id<>:recruitment) and m.appointment.mealStart<:end and m.appointment.mealEnd>:start")
    List<AppointmentMember> findOverlapsOther(@Param("member") long member,@Param("recruitment") long recruitment,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from AppointmentMember m where m.member.id=:member and m.leftAt is null and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.appointment.mealStart<:end and m.appointment.mealEnd>:start")
    List<AppointmentMember> findOverlaps(@Param("member") long member,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end);
    default boolean overlapsOther(long member,long recruitment,LocalDateTime start,LocalDateTime end) {return !findOverlapsOther(member,recruitment,start,end).isEmpty();}
    @Query("select count(m) from AppointmentMember m where m.appointment.recruitment.id=:recruitment and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.leftAt is null")
    long countActive(@Param("recruitment") long recruitment);
    @Query("select count(m)>0 from AppointmentMember m where m.appointment.recruitment.id=:recruitment and m.member.id=:member and m.appointment.status=sihyeong.johbab.appointment.domain.entity.Appointment.Status.CONFIRMED and m.leftAt is null")
    boolean isActive(@Param("recruitment") long recruitment,@Param("member") long member);
}
