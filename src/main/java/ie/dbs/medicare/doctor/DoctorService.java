package ie.dbs.medicare.doctor;

import ie.dbs.medicare.appointment.AppointmentRepository;
import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.security.StaffRepository;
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
public class DoctorService {
    private static final Logger log = LoggerFactory.getLogger(DoctorService.class);
    private final DoctorRepository doctorRepository;
    private final AppointmentRepository appointmentRepository;
    private final StaffRepository staffRepository;
    private final WaitlistRepository waitlistRepository;

    public DoctorService(DoctorRepository doctorRepository, AppointmentRepository appointmentRepository,
                         StaffRepository staffRepository, WaitlistRepository waitlistRepository) {
        this.doctorRepository = doctorRepository;
        this.appointmentRepository = appointmentRepository;
        this.staffRepository = staffRepository;
        this.waitlistRepository = waitlistRepository;
    }

    public List<Doctor> getDoctors() {
        return doctorRepository.findAllByOrderByNameAsc();
    }

    public List<Doctor> searchDoctors(String search) {
        return search.isEmpty() ? getDoctors() : doctorRepository.searchDirectory(search);
    }

    public Doctor getDoctor(Long id) {
        return doctorRepository.findById(id).orElseThrow(EntityNotFoundException::new);
    }

    @Transactional
    public Doctor saveDoctor(Long id, DoctorForm form) {
        Doctor doctor = id == null ? new Doctor() : getDoctor(id);
        Doctor existing = doctorRepository.findByEmailIgnoreCase(form.getEmail()).orElse(null);
        if (existing != null && !existing.getId().equals(id)) {
            throw new FormException("email", "A doctor already uses this email address");
        }
        doctor.setName(form.getName());
        doctor.setSpecialisation(form.getSpecialisation());
        doctor.setEmail(form.getEmail().toLowerCase(Locale.ROOT));
        doctor.setPhone(form.getPhone());
        Doctor saved = doctorRepository.save(doctor);
        log.info("Saved doctor record {}", saved.getId());
        return saved;
    }

    @Transactional
    public void deleteDoctor(Long id) {
        Doctor doctor = doctorRepository.findByIdForUpdate(id).orElseThrow(EntityNotFoundException::new);
        if (appointmentRepository.existsByDoctorId(id)) {
            throw new FormException("doctorId", "This doctor has appointment records and cannot be deleted");
        }
        if (staffRepository.existsByDoctorId(id)) {
            throw new FormException("doctorId", "This doctor has a staff account and cannot be deleted");
        }
        if (waitlistRepository.existsByPreferredDoctorId(id)) {
            throw new FormException("doctorId", "This doctor is requested on the cancellation waitlist and cannot be deleted");
        }
        doctorRepository.delete(doctor);
        log.info("Deleted doctor record {}", id);
    }
}
