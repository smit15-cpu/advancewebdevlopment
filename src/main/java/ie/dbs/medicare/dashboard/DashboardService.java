package ie.dbs.medicare.dashboard;

import ie.dbs.medicare.appointment.*;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DashboardService {
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;
    private final AppointmentRepository appointmentRepository;

    public DashboardService(DoctorRepository doctorRepository, PatientRepository patientRepository, AppointmentRepository appointmentRepository) {
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
        this.appointmentRepository = appointmentRepository;
    }

    public DashboardSummary getSummary(Long doctorId) {
        LocalDateTime now = LocalDateTime.now(AppointmentService.CLINIC_ZONE);
        LocalDateTime start = now.toLocalDate().atStartOfDay();
        if (doctorId != null) {
            long todayCount = appointmentRepository.countByDoctorIdAndStatusAndAppointmentTimeGreaterThanEqualAndAppointmentTimeLessThan(
                    doctorId, AppointmentStatus.BOOKED, start, start.plusDays(1));
            List<Appointment> upcoming = appointmentRepository.findTop6ByDoctorIdAndStatusAndAppointmentTimeGreaterThanEqualOrderByAppointmentTimeAsc(
                    doctorId, AppointmentStatus.BOOKED, now);
            return new DashboardSummary(0, 0, todayCount, upcoming);
        }
        long doctorCount = doctorRepository.count();
        long patientCount = patientRepository.count();
        long todayCount = appointmentRepository.countByStatusAndAppointmentTimeGreaterThanEqualAndAppointmentTimeLessThan(
                AppointmentStatus.BOOKED, start, start.plusDays(1));
        List<Appointment> upcoming = appointmentRepository.findTop6ByStatusAndAppointmentTimeGreaterThanEqualOrderByAppointmentTimeAsc(
                AppointmentStatus.BOOKED, now);

        return new DashboardSummary(doctorCount, patientCount, todayCount, upcoming);
    }
}
