package ie.dbs.medicare.appointment;

import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.common.RecordAccessException;
import ie.dbs.medicare.doctor.Doctor;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.Patient;
import ie.dbs.medicare.patient.PatientRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class AppointmentService {
    private static final Logger log = LoggerFactory.getLogger(AppointmentService.class);

    public static final ZoneId CLINIC_ZONE = ZoneId.of("Europe/Dublin");
    private final AppointmentRepository appointmentRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;

    public AppointmentService(AppointmentRepository appointmentRepository, DoctorRepository doctorRepository, PatientRepository patientRepository) {
        this.appointmentRepository = appointmentRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
    }

    public List<Appointment> getAppointments(Long doctorId, String search, AppointmentStatus status) {
        return appointmentRepository.searchAppointments(doctorId, search, status);
    }

    public Appointment getAppointment(Long id) {
        return appointmentRepository.findOneById(id).orElseThrow(EntityNotFoundException::new);
    }

    @Transactional
    public Appointment saveAppointment(Long id, AppointmentForm form, boolean canComplete) {
        Appointment appointment;
        if (id == null) {
            appointment = new Appointment();
        } else {
            appointment = appointmentRepository.findByIdForUpdate(id)
                    .orElseThrow(EntityNotFoundException::new);
        }
        LocalDateTime time = form.getAppointmentTime();
        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        if (!canComplete && (appointment.getStatus() == AppointmentStatus.COMPLETED
                || form.getStatus() == AppointmentStatus.COMPLETED)) {
            throw new RecordAccessException();
        }
        if (appointment.getStatus() == AppointmentStatus.COMPLETED && form.getStatus() != AppointmentStatus.COMPLETED) {
            throw new FormException("status", "A completed appointment must keep its completed status");
        }
        boolean rescheduled = id == null || !time.equals(appointment.getAppointmentTime())
                || !form.getDoctorId().equals(appointment.getDoctor().getId())
                || !form.getPatientId().equals(appointment.getPatient().getId());
        if (rescheduled && (time.getDayOfWeek() == DayOfWeek.SATURDAY || time.getDayOfWeek() == DayOfWeek.SUNDAY
                || time.getHour() < 9 || time.getHour() >= 17
                || time.getMinute() % 30 != 0 || time.getSecond() != 0 || time.getNano() != 0)) {
            throw new FormException("appointmentTime", "Choose a Monday to Friday slot, every 30 minutes from 09:00 to 16:30 (Dublin time)");
        }
        boolean reopening = appointment.getStatus() == AppointmentStatus.CANCELLED && form.getStatus() == AppointmentStatus.BOOKED;
        if ((rescheduled || reopening) && !time.isAfter(now)) {
            throw new FormException("appointmentTime", "New bookings and rescheduled appointments must be in the future");
        }
        if (id == null && form.getStatus() != AppointmentStatus.BOOKED) {
            throw new FormException("status", "New appointments must start as Booked");
        }
        if (id != null && appointment.getStatus() == AppointmentStatus.CANCELLED
                && form.getStatus() == AppointmentStatus.COMPLETED) {
            throw new FormException("status", "A cancelled appointment cannot be completed");
        }
        if (form.getStatus() == AppointmentStatus.COMPLETED && time.isAfter(now)) {
            throw new FormException("status", "An appointment cannot be completed before its start time");
        }
        // Lock the related records so two requests cannot book the same slot together.
        Doctor doctor = doctorRepository.findByIdForUpdate(form.getDoctorId())
                .orElseThrow(() -> new FormException("doctorId", "The selected doctor no longer exists"));
        Patient patient = patientRepository.findByIdForUpdate(form.getPatientId())
                .orElseThrow(() -> new FormException("patientId", "The selected patient no longer exists"));
        if (form.getStatus() != AppointmentStatus.CANCELLED
                && appointmentRepository.countConflicts(doctor.getId(), patient.getId(), time, id == null ? -1L : id) > 0) {
            throw new FormException("appointmentTime", "The doctor or patient already has an appointment at this time. Choose another slot.");
        }
        appointment.setDoctor(doctor);
        appointment.setPatient(patient);
        appointment.setAppointmentTime(time);
        appointment.setStatus(form.getStatus());
        appointment.setReason(form.getReason());
        Appointment saved = appointmentRepository.save(appointment);
        log.info("Saved appointment record {} with status {}", saved.getId(), saved.getStatus());
        return saved;
    }

    @Transactional
    public boolean cancelAppointment(Long id) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(id).orElseThrow(EntityNotFoundException::new);
        if (appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new FormException("status", "A completed appointment cannot be cancelled");
        }
        appointment.setStatus(AppointmentStatus.CANCELLED);
        log.info("Cancelled appointment record {}", id);
        return appointment.getAppointmentTime().isAfter(LocalDateTime.now(CLINIC_ZONE));
    }

    @Transactional
    public void completeAppointment(Long id, Long doctorId) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(id).orElseThrow(EntityNotFoundException::new);
        if (doctorId == null || !doctorId.equals(appointment.getDoctor().getId())) {
            throw new EntityNotFoundException();
        }
        if (appointment.getStatus() != AppointmentStatus.BOOKED) {
            throw new FormException("status", "Only a booked appointment can be completed");
        }
        if (appointment.getAppointmentTime().isAfter(LocalDateTime.now(CLINIC_ZONE))) {
            throw new FormException("status", "An appointment cannot be completed before its start time");
        }
        appointment.setStatus(AppointmentStatus.COMPLETED);
        log.info("Completed appointment record {}", id);
    }

    @Transactional
    public void deleteAppointment(Long id) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(id).orElseThrow(EntityNotFoundException::new);
        appointmentRepository.delete(appointment);
        log.info("Deleted appointment record {}", id);
    }
}
