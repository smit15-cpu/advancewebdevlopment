package ie.dbs.medicare.appointment;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {
    boolean existsByDoctorId(Long doctorId);
    boolean existsByPatientId(Long patientId);
    boolean existsByDoctorIdAndAppointmentTimeAndStatusNot(Long doctorId, LocalDateTime time, AppointmentStatus status);
    long countByStatusAndAppointmentTimeGreaterThanEqualAndAppointmentTimeLessThan(AppointmentStatus status, LocalDateTime start, LocalDateTime end);
    @EntityGraph(attributePaths = {"doctor", "patient"})
    List<Appointment> findTop6ByStatusAndAppointmentTimeGreaterThanEqualOrderByAppointmentTimeAsc(AppointmentStatus status, LocalDateTime now);
    long countByDoctorIdAndStatusAndAppointmentTimeGreaterThanEqualAndAppointmentTimeLessThan(
            Long doctorId, AppointmentStatus status, LocalDateTime start, LocalDateTime end);

    @EntityGraph(attributePaths = {"doctor", "patient"})
    List<Appointment> findTop6ByDoctorIdAndStatusAndAppointmentTimeGreaterThanEqualOrderByAppointmentTimeAsc(
            Long doctorId, AppointmentStatus status, LocalDateTime now);

    @EntityGraph(attributePaths = {"doctor", "patient"})
    Optional<Appointment> findOneById(Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Appointment a where a.id = :id")
    Optional<Appointment> findByIdForUpdate(@Param("id") Long id);
    @Query("""
        select count(a) from Appointment a
        where a.status <> ie.dbs.medicare.appointment.AppointmentStatus.CANCELLED
          and a.appointmentTime = :time and a.id <> :excludedId
          and (a.doctor.id = :doctorId or a.patient.id = :patientId)
        """)
    long countConflicts(@Param("doctorId") Long doctorId, @Param("patientId") Long patientId,
                        @Param("time") LocalDateTime time, @Param("excludedId") Long excludedId);
    @Query("""
        select a from Appointment a join fetch a.doctor join fetch a.patient
        where coalesce(:doctorId, a.doctor.id) = a.doctor.id
          and coalesce(:status, a.status) = a.status
          and (locate(lower(:search), lower(a.doctor.name)) > 0
               or locate(lower(:search), lower(a.patient.name)) > 0)
        order by a.appointmentTime desc, a.id desc
        """)
    List<Appointment> searchAppointments(@Param("doctorId") Long doctorId,
                                         @Param("search") String search,
                                         @Param("status") AppointmentStatus status);
}
