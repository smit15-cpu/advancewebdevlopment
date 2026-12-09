package ie.dbs.medicare;

import ie.dbs.medicare.appointment.AppointmentForm;
import ie.dbs.medicare.appointment.AppointmentRepository;
import ie.dbs.medicare.appointment.AppointmentService;
import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.PatientRepository;
import ie.dbs.medicare.security.StaffRepository;
import ie.dbs.medicare.setup.LocalClinicSetup;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.profiles.active=",
        "spring.config.import=classpath:application-test.properties",
        "spring.datasource.url=jdbc:h2:mem:medicare_seed_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class LocalClinicSetupTests {
    @Autowired MockMvc mockMvc;
    @Autowired LocalClinicSetup setup;
    @Autowired DoctorRepository doctors;
    @Autowired PatientRepository patients;
    @Autowired AppointmentRepository appointments;
    @Autowired AppointmentService appointmentService;
    @Autowired StaffRepository staff;

    @Test
    void createsUsableStaffAccountsAndKeepsExistingRecordsOnSecondStart() throws Exception {
        assertEquals(5, doctors.count());
        assertEquals(8, patients.count());
        long bookingCount = appointments.count();
        assertTrue(bookingCount >= 9);
        assertEquals(3, staff.count());
        setup.run(new DefaultApplicationArguments());
        assertEquals(5, doctors.count());
        assertEquals(8, patients.count());
        assertEquals(bookingCount, appointments.count());
        assertEquals(3, staff.count());

        var admin = signIn("clinic.admin", "MediCare-Admin25!");
        mockMvc.perform(get("/").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Clinic overview")))
                .andExpect(content().string(containsString("Dr Aoife Byrne")));
        mockMvc.perform(get("/staff").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(containsString("clinic.reception")));

        var reception = signIn("clinic.reception", "MediCare-Desk25!");
        mockMvc.perform(get("/appointments/new").session(reception)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr Aoife Byrne")));
        mockMvc.perform(get("/staff").session(reception)).andExpect(status().isForbidden());

        var doctor = signIn("clinic.doctor", "MediCare-Doctor25!");
        mockMvc.perform(get("/").session(doctor)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Your clinic day")))
                .andExpect(content().string(not(containsString("Dr Daniel Murphy"))));
        mockMvc.perform(get("/appointments").session(doctor)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr Aoife Byrne")))
                .andExpect(content().string(not(containsString("Dr Daniel Murphy"))));
    }

    @Test
    void acceptsOnlyOneOfTwoConcurrentBookingsForTheSameDoctor() throws Exception {
        long doctorId = doctors.findByEmailIgnoreCase("aoife.byrne@medicare.example").orElseThrow().getId();
        long mayaId = patients.findByEmailIgnoreCase("maya.oconnor@medicare.example").orElseThrow().getId();
        long jackId = patients.findByEmailIgnoreCase("jack.ryan@medicare.example").orElseThrow().getId();
        LocalDateTime slot = LocalDate.now(AppointmentService.CLINIC_ZONE).plusWeeks(2)
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(10, 0);
        CountDownLatch start = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var first = workers.submit(() -> tryBooking(start, doctorId, mayaId, slot));
            var second = workers.submit(() -> tryBooking(start, doctorId, jackId, slot));
            start.countDown();
            Long firstId = first.get(10, TimeUnit.SECONDS);
            Long secondId = second.get(10, TimeUnit.SECONDS);
            assertTrue(firstId == null ^ secondId == null);
            appointmentService.deleteAppointment(firstId == null ? secondId : firstId);
        } finally {
            workers.shutdownNow();
        }
    }

    private Long tryBooking(CountDownLatch start, long doctorId, long patientId, LocalDateTime slot)
            throws InterruptedException {
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Booking requests did not start");
        }
        var form = new AppointmentForm();
        form.setDoctorId(doctorId);
        form.setPatientId(patientId);
        form.setAppointmentTime(slot);
        form.setReason("Routine consultation");
        try {
            return appointmentService.saveAppointment(null, form, false).getId();
        } catch (FormException ex) {
            assertEquals("appointmentTime", ex.getField());
            return null;
        }
    }

    private MockHttpSession signIn(String username, String password) throws Exception {
        var beforeLogin = (MockHttpSession) mockMvc.perform(get("/login")).andReturn().getRequest().getSession(false);
        var signedIn = mockMvc.perform(post("/login").session(beforeLogin)
                        .param("_csrf", (String) beforeLogin.getAttribute("_csrf"))
                        .param("username", username).param("password", password))
                .andExpect(redirectedUrl("/")).andReturn();
        return (MockHttpSession) signedIn.getRequest().getSession(false);
    }
}
