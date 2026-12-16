package sihyeong.johbab.appointment.infrastructure;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import sihyeong.johbab.appointment.domain.entity.Appointment;
public interface AppointmentRepository extends JpaRepository<Appointment,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Appointment> findByRecruitmentId(long recruitmentId);
}
