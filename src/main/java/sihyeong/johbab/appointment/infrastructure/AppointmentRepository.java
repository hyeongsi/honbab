package sihyeong.johbab.appointment.infrastructure;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import sihyeong.johbab.appointment.domain.entity.Appointment;
public interface AppointmentRepository extends JpaRepository<Appointment,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select a from Appointment a where a.id=:id")
    Optional<Appointment> findLocked(@org.springframework.data.repository.query.Param("id") long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Appointment> findByRecruitmentId(long recruitmentId);
}
