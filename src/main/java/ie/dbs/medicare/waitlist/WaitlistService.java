package ie.dbs.medicare.waitlist;

import ie.dbs.medicare.appointment.*;
import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.doctor.Doctor;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.Patient;
import ie.dbs.medicare.patient.PatientRepository;
import jakarta.persistence.EntityNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static ie.dbs.medicare.appointment.AppointmentService.CLINIC_ZONE;

@Service
@Transactional(readOnly = true)
public class WaitlistService {
    private static final Logger log = LoggerFactory.getLogger(WaitlistService.class);

    private final WaitlistRepository waitlist;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final AppointmentRepository appointments;
    private final AppointmentService appointmentService;

    public WaitlistService(WaitlistRepository waitlist, DoctorRepository doctors, PatientRepository patients,
                           AppointmentRepository appointments, AppointmentService appointmentService) {
        this.waitlist = waitlist;
        this.doctors = doctors;
        this.patients = patients;
        this.appointments = appointments;
        this.appointmentService = appointmentService;
    }

    public List<WaitlistEntry> getEntries() {
        return waitlist.findAllByOrderByJoinedAtAscIdAsc();
    }

    @Transactional
    public void add(WaitlistForm form) {
        LocalDateTime now = LocalDateTime.now(CLINIC_ZONE);
        if (form.getAvailableUntil().isBefore(form.getAvailableFrom())) {
            throw new FormException("availableUntil", "The latest start must be on or after the earliest start");
        }
        if (!form.getAvailableUntil().isAfter(now)) {
            throw new FormException("availableUntil", "The latest start must be in the future");
        }

        Doctor preferredDoctor = form.getPreferredDoctorId() == null ? null
                : doctors.findByIdForUpdate(form.getPreferredDoctorId())
                        .orElseThrow(() -> new FormException("preferredDoctorId", "The selected doctor no longer exists"));
        Patient patient = patients.findByIdForUpdate(form.getPatientId())
                .orElseThrow(() -> new FormException("patientId", "The selected patient no longer exists"));
        if (waitlist.existsByPatientId(patient.getId())) {
            throw new FormException("patientId", "This patient already has a waitlist request");
        }
        WaitlistEntry saved = waitlist.save(new WaitlistEntry(patient, preferredDoctor, form, now));
        log.info("Added waitlist request {}", saved.getId());
    }

    @Transactional
    public void remove(Long id) {
        WaitlistEntry entry = waitlist.findByIdForUpdate(id).orElseThrow(EntityNotFoundException::new);
        waitlist.delete(entry);
        log.info("Removed waitlist request {}", id);
    }

    public SlotMatches getMatches(Long appointmentId) {
        Appointment slot = appointmentService.getAppointment(appointmentId);
        checkCancelledSlot(slot);
        Long doctorId = slot.getDoctor().getId();
        LocalDateTime time = slot.getAppointmentTime();
        boolean available = !appointments.existsByDoctorIdAndAppointmentTimeAndStatusNot(
                doctorId, time, AppointmentStatus.CANCELLED);
        return new SlotMatches(slot, available, available ? waitlist.findMatches(doctorId, time) : List.of());
    }

    @Transactional
    public void book(Long appointmentId, Long entryId) {
        Appointment slot = appointments.findByIdForUpdate(appointmentId).orElseThrow(EntityNotFoundException::new);
        checkCancelledSlot(slot);
        WaitlistEntry entry = waitlist.findByIdForUpdate(entryId)
                .orElseThrow(() -> new FormException("patientId", "This request is no longer on the waitlist"));
        Long doctorId = slot.getDoctor().getId();
        LocalDateTime time = slot.getAppointmentTime();
        if ((entry.getPreferredDoctor() != null && !doctorId.equals(entry.getPreferredDoctor().getId()))
                || time.isBefore(entry.getAvailableFrom()) || time.isAfter(entry.getAvailableUntil())) {
            throw new FormException("appointmentTime", "This slot does not match the patient's waitlist request");
        }

        // Use the usual booking rules and remove the request only if the booking succeeds.
        AppointmentForm form = new AppointmentForm();
        form.setDoctorId(doctorId);
        form.setPatientId(entry.getPatient().getId());
        form.setAppointmentTime(time);
        form.setReason(entry.getReason());
        Appointment booking = appointmentService.saveAppointment(null, form, false);
        waitlist.delete(entry);
        log.info("Filled cancelled appointment slot {} with booking {} from waitlist request {}",
                appointmentId, booking.getId(), entryId);
    }

    private void checkCancelledSlot(Appointment slot) {
        if (slot.getStatus() != AppointmentStatus.CANCELLED
                || !slot.getAppointmentTime().isAfter(LocalDateTime.now(CLINIC_ZONE))) {
            throw new FormException("appointmentTime", "Choose a future cancelled appointment to find waitlist matches");
        }
    }

    public record SlotMatches(Appointment slot, boolean available, List<WaitlistEntry> entries) {
    }
}
