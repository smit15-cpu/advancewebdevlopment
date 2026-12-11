package ie.dbs.medicare.waitlist;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;

public interface WaitlistRepository extends JpaRepository<WaitlistEntry, Long> {
    boolean existsByPatientId(Long patientId);

    boolean existsByPreferredDoctorId(Long doctorId);

    @EntityGraph(attributePaths = {"patient", "preferredDoctor"})
    List<WaitlistEntry> findAllByOrderByJoinedAtAscIdAsc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WaitlistEntry w where w.id = :id")
    Optional<WaitlistEntry> findByIdForUpdate(Long id);

    @Query("""
        select w from WaitlistEntry w join fetch w.patient
        left join w.preferredDoctor doctor
        where (doctor is null or doctor.id = :doctorId)
          and :slot between w.availableFrom and w.availableUntil
          and not exists (
              select a.id from Appointment a
              where a.patient.id = w.patient.id and a.appointmentTime = :slot
                and a.status <> ie.dbs.medicare.appointment.AppointmentStatus.CANCELLED
          )
        order by w.joinedAt asc, w.id asc
        """)
    List<WaitlistEntry> findMatches(Long doctorId, LocalDateTime slot);
}
