package sihyeong.johbab.appointment.infrastructure;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import sihyeong.johbab.appointment.domain.entity.OfferAppointmentChange;

public interface OfferAppointmentChangeRepository extends JpaRepository<OfferAppointmentChange,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from OfferAppointmentChange c where c.id=:id and c.appointment.id=:appointment")
    Optional<OfferAppointmentChange> findLocked(@Param("id") long id,@Param("appointment") long appointment);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from OfferAppointmentChange c where c.appointment.id=:appointment and c.status=sihyeong.johbab.appointment.domain.entity.OfferAppointmentChange.Status.PENDING")
    List<OfferAppointmentChange> pending(@Param("appointment") long appointment);
    @Query("select c.appointment.id from OfferAppointmentChange c where c.id=:id") Optional<Long> appointmentId(@Param("id") long id);
    @Query("select c.id from OfferAppointmentChange c where c.status=sihyeong.johbab.appointment.domain.entity.OfferAppointmentChange.Status.PENDING and c.deadline<=:now and c.id>:after order by c.id")
    List<Long> dueIds(@Param("now") LocalDateTime now,@Param("after") long after,Pageable page);
}
