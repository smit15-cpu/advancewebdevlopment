package ie.dbs.medicare.setup;

import ie.dbs.medicare.appointment.Appointment;
import ie.dbs.medicare.appointment.AppointmentRepository;
import ie.dbs.medicare.appointment.AppointmentService;
import ie.dbs.medicare.appointment.AppointmentStatus;
import ie.dbs.medicare.doctor.Doctor;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.Patient;
import ie.dbs.medicare.patient.PatientRepository;
import ie.dbs.medicare.security.StaffRole;
import ie.dbs.medicare.security.StaffService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Set up the sample clinic only when running locally on the loopback address.
@Component
@Profile("local & !production")
@ConditionalOnProperty(name = "server.address", havingValue = "127.0.0.1")
public class LocalClinicSetup implements ApplicationRunner {
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final AppointmentRepository appointments;
    private final StaffService staff;

    public LocalClinicSetup(DoctorRepository doctors, PatientRepository patients,
                            AppointmentRepository appointments, StaffService staff) {
        this.doctors = doctors;
        this.patients = patients;
        this.appointments = appointments;
        this.staff = staff;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        // An existing sample admin means the clinic has already been set up.
        if (staff.hasAccount("clinic.admin")) {
            return;
        }
        Doctor aoife = doctor("Dr Aoife Byrne", "General Practice", "aoife.byrne", "01 555 0101");
        Doctor daniel = doctor("Dr Daniel Murphy", "Cardiology", "daniel.murphy", "01 555 0102");
        Doctor niamh = doctor("Dr Niamh Kelly", "Paediatrics", "niamh.kelly", "01 555 0103");
        Doctor conor = doctor("Dr Conor Walsh", "Dermatology", "conor.walsh", "01 555 0104");
        Doctor sara = doctor("Dr Sara Nolan", "General Practice", "sara.nolan", "01 555 0105");

        Patient maya = patient("Maya O'Connor", "maya.oconnor", "085 555 0101", "1991-04-15");
        Patient jack = patient("Jack Ryan", "jack.ryan", "085 555 0102", "1985-09-10");
        Patient ella = patient("Ella Doyle", "ella.doyle", "085 555 0103", "2006-06-22");
        Patient adam = patient("Adam Daly", "adam.daly", "085 555 0104", "1974-03-19");
        Patient sophie = patient("Sophie Clarke", "sophie.clarke", "085 555 0105", "2014-12-01");
        Patient leah = patient("Leah Brennan", "leah.brennan", "085 555 0106", "1998-07-26");
        Patient noah = patient("Noah Hogan", "noah.hogan", "085 555 0107", "1990-11-12");
        Patient emma = patient("Emma Quinn", "emma.quinn", "085 555 0108", "1988-02-20");

        LocalDate today = LocalDate.now(AppointmentService.CLINIC_ZONE);
        LocalDate first = workday(today.plusDays(1), 1);
        LocalDate second = workday(first.plusDays(1), 1);
        LocalDate previous = workday(today.minusDays(1), -1);
        if (today.getDayOfWeek().getValue() <= 5) {
            appointment(aoife, noah, today.atTime(9, 0), AppointmentStatus.BOOKED, "Routine check-up");
            appointment(daniel, jack, today.atTime(10, 30), AppointmentStatus.BOOKED, "Cardiology follow-up");
            appointment(sara, leah, today.atTime(14, 0), AppointmentStatus.BOOKED, "General consultation");
        }
        appointment(aoife, maya, first.atTime(9, 0), AppointmentStatus.BOOKED, "Annual check-up");
        appointment(daniel, adam, first.atTime(9, 30), AppointmentStatus.BOOKED, "Cardiology consultation");
        appointment(niamh, sophie, first.atTime(10, 0), AppointmentStatus.BOOKED, "Child health review");
        appointment(conor, ella, first.atTime(11, 0), AppointmentStatus.BOOKED, "Skin consultation");
        appointment(sara, leah, first.atTime(13, 30), AppointmentStatus.BOOKED, "Blood pressure review");
        appointment(aoife, emma, second.atTime(11, 30), AppointmentStatus.BOOKED, "Follow-up consultation");
        appointment(daniel, noah, previous.atTime(13, 0), AppointmentStatus.COMPLETED, "Routine follow-up");
        appointment(aoife, jack, previous.atTime(14, 0), AppointmentStatus.BOOKED, "General consultation");
        appointment(conor, emma, previous.atTime(15, 30), AppointmentStatus.CANCELLED, "Skin review");

        staff.createAccount("clinic.admin", "Morgan Reid", "MediCare-Admin25!", StaffRole.ADMIN, null);
        staff.createAccount("clinic.reception", "Alex Flynn", "MediCare-Desk25!", StaffRole.RECEPTION, null);
        staff.createAccount("clinic.doctor", aoife.getName(), "MediCare-Doctor25!", StaffRole.DOCTOR, aoife.getId());
    }

    private Doctor doctor(String name, String specialisation, String handle, String phone) {
        String email = handle + "@medicare.example";
        return doctors.findByEmailIgnoreCase(email).orElseGet(() -> {
            Doctor doctor = new Doctor();
            doctor.setName(name);
            doctor.setSpecialisation(specialisation);
            doctor.setEmail(email);
            doctor.setPhone(phone);
            return doctors.save(doctor);
        });
    }

    private Patient patient(String name, String handle, String phone, String birthDate) {
        String email = handle + "@medicare.example";
        return patients.findByEmailIgnoreCase(email).orElseGet(() -> {
            Patient patient = new Patient();
            patient.setName(name);
            patient.setEmail(email);
            patient.setPhone(phone);
            patient.setDateOfBirth(LocalDate.parse(birthDate));
            return patients.save(patient);
        });
    }

    private void appointment(Doctor doctor, Patient patient, LocalDateTime time, AppointmentStatus status, String reason) {
        if (appointments.countConflicts(doctor.getId(), patient.getId(), time, -1L) > 0) {
            return;
        }
        Appointment appointment = new Appointment();
        appointment.setDoctor(doctor);
        appointment.setPatient(patient);
        appointment.setAppointmentTime(time);
        appointment.setStatus(status);
        appointment.setReason(reason);
        appointments.save(appointment);
    }

    private LocalDate workday(LocalDate date, int direction) {
        while (date.getDayOfWeek().getValue() > 5) {
            date = date.plusDays(direction);
        }
        return date;
    }
}
