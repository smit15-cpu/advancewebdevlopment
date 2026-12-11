package ie.dbs.medicare.patient;

import ie.dbs.medicare.appointment.AppointmentRepository;
import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.waitlist.WaitlistRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class PatientService {
    private static final Logger log = LoggerFactory.getLogger(PatientService.class);
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;
    private final WaitlistRepository waitlistRepository;

    public PatientService(PatientRepository patientRepository, AppointmentRepository appointmentRepository,
                          WaitlistRepository waitlistRepository) {
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
        this.waitlistRepository = waitlistRepository;
    }

    public List<Patient> getPatients() {
        return patientRepository.findAllByOrderByNameAsc();
    }

    public List<Patient> searchPatients(String search) {
        return search.isEmpty() ? getPatients() : patientRepository.searchDirectory(search);
    }

    public Patient getPatient(Long id) {
        return patientRepository.findById(id).orElseThrow(EntityNotFoundException::new);
    }

    @Transactional
    public Patient savePatient(Long id, PatientForm form) {
        Patient patient = id == null ? new Patient() : getPatient(id);
        Patient existing = patientRepository.findByEmailIgnoreCase(form.getEmail()).orElse(null);
        if (existing != null && !existing.getId().equals(id)) {
            throw new FormException("email", "A patient already uses this email address");
        }
        patient.setName(form.getName());
        patient.setDateOfBirth(form.getDateOfBirth());
        patient.setEmail(form.getEmail().toLowerCase(Locale.ROOT));
        patient.setPhone(form.getPhone());
        Patient saved = patientRepository.save(patient);
        log.info("Saved patient record {}", saved.getId());
        return saved;
    }

    @Transactional
    public void deletePatient(Long id) {
        Patient patient = patientRepository.findByIdForUpdate(id).orElseThrow(EntityNotFoundException::new);
        if (appointmentRepository.existsByPatientId(id)) {
            throw new FormException("patientId", "This patient has appointment records and cannot be deleted");
        }
        if (waitlistRepository.existsByPatientId(id)) {
            throw new FormException("patientId", "Remove this patient from the cancellation waitlist before deleting");
        }
        patientRepository.delete(patient);
        log.info("Deleted patient record {}", id);
    }
}
