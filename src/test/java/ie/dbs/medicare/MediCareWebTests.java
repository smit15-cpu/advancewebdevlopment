package ie.dbs.medicare;

import ie.dbs.medicare.appointment.AppointmentRepository;
import ie.dbs.medicare.appointment.AppointmentService;
import ie.dbs.medicare.appointment.AppointmentStatus;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.PatientRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.ServletException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MediCareWebTests {
    @Autowired MockMvc mockMvc;
    @Autowired DoctorRepository doctors;
    @Autowired PatientRepository patients;
    @Autowired AppointmentRepository appointments;

    @Test
    void createsRelatedRecordsThroughWebsiteForms() throws Exception {
        long doctorId = createDoctor();
        long patientId = createPatient();
        bookAppointment(doctorId, patientId);

        var saved = appointments.findAll().getFirst();
        assertEquals(doctorId, saved.getDoctor().getId());
        assertEquals(patientId, saved.getPatient().getId());
        assertEquals(AppointmentStatus.BOOKED, saved.getStatus());
        assertEquals(1, appointments.count());
    }

    @Test
    void rejectsInvalidDoctorFormWithoutSavingIt() throws Exception {
        mockMvc.perform(post("/doctors").param("email", "invalid"))
                .andExpect(status().isOk())
                .andExpect(view().name("doctor/form"))
                .andExpect(model().attributeHasFieldErrors("doctorForm", "email"));
        assertEquals(0, doctors.count());
    }

    @Test
    void rejectsDuplicateEmail() throws Exception {
        createDoctor();
        mockMvc.perform(doctorForm())
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("doctorForm", "email"));
        assertEquals(1, doctors.count());
    }

    @Test
    void cancellationIsDisabledAndTheSlotStaysBooked() throws Exception {
        long doctorId = createDoctor();
        long patientId = createPatient();
        bookAppointment(doctorId, patientId);
        long id = appointments.findAll().getFirst().getId();

        mockMvc.perform(appointmentForm(doctorId, patientId))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "appointmentTime"));
        mockMvc.perform(post("/appointments/" + id + "/cancel"))
                .andExpect(status().isNotFound());
        assertEquals(AppointmentStatus.BOOKED, appointments.findById(id).orElseThrow().getStatus());
        assertEquals(1, appointments.count());
    }

    @Test
    void rejectsAnAppointmentWithMissingRelatedRecords() throws Exception {
        mockMvc.perform(appointmentForm(999999L, 999999L))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "doctorId"));
        assertEquals(0, appointments.count());
    }

    @Test
    void missingRecordThrowsWithoutACustomHandler() {
        ServletException exception = assertThrows(ServletException.class,
                () -> mockMvc.perform(post("/doctors/999999/delete")));
        assertInstanceOf(EntityNotFoundException.class, exception.getCause());
    }

    @Test
    void rendersPagesBeforeAndAfterAddingRecords() throws Exception {
        checkPages();
        long doctorId = createDoctor();
        long patientId = createPatient();
        bookAppointment(doctorId, patientId);
        long appointmentId = appointments.findAll().getFirst().getId();
        checkPages();

        for (String path : new String[]{"/doctors", "/patients", "/appointments"}) {
            String page = mockMvc.perform(get(path)).andReturn().getResponse().getContentAsString();
            assertTrue(page.matches("(?s).*<button\\b[^>]*\\bdisabled\\b[^>]*>Edit</button>.*"));
            assertFalse(page.contains("/edit"));
        }
        String appointmentsPage = mockMvc.perform(get("/appointments"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(appointmentsPage.matches("(?s).*<button\\b[^>]*\\bdisabled\\b[^>]*>Cancel</button>.*"));
        for (String path : new String[]{"/doctors/" + doctorId,
                "/patients/" + patientId, "/appointments/" + appointmentId}) {
            mockMvc.perform(get(path + "/edit")).andExpect(status().isNotFound());
            mockMvc.perform(post(path)).andExpect(status().isNotFound());
        }
        assertEquals("Dr Test (Demo)", doctors.findById(doctorId).orElseThrow().getName());
        assertEquals("Test Patient (Demo)", patients.findById(patientId).orElseThrow().getName());
        assertEquals(AppointmentStatus.BOOKED, appointments.findById(appointmentId).orElseThrow().getStatus());
    }

    @Test
    void removedApiRoutesAreUnavailable() throws Exception {
        for (String path : new String[]{"/api/doctors", "/api/patients", "/api/appointments"}) {
            mockMvc.perform(get(path)).andExpect(status().isNotFound());
            mockMvc.perform(post(path)).andExpect(status().isNotFound());
            mockMvc.perform(get(path + "/1")).andExpect(status().isNotFound());
        }
    }

    private void checkPages() throws Exception {
        for (String path : new String[]{"/", "/doctors", "/patients", "/appointments",
                "/doctors/new", "/patients/new", "/appointments/new"}) {
            mockMvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
        }
    }

    private long createDoctor() throws Exception {
        mockMvc.perform(doctorForm()).andExpect(redirectedUrl("/doctors"));
        return doctors.findByEmailIgnoreCase("test.doctor@medicare.example").orElseThrow().getId();
    }

    private MockHttpServletRequestBuilder doctorForm() {
        return post("/doctors")
                .param("name", "Dr Test (Demo)")
                .param("specialisation", "General Practice")
                .param("email", "test.doctor@medicare.example")
                .param("phone", "0100001001");
    }

    private long createPatient() throws Exception {
        mockMvc.perform(post("/patients")
                        .param("name", "Test Patient (Demo)")
                        .param("email", "test.patient@medicare.example")
                        .param("phone", "0100002001")
                        .param("dateOfBirth", "1999-04-12"))
                .andExpect(redirectedUrl("/patients"));
        return patients.findByEmailIgnoreCase("test.patient@medicare.example").orElseThrow().getId();
    }

    private void bookAppointment(long doctorId, long patientId) throws Exception {
        mockMvc.perform(appointmentForm(doctorId, patientId))
                .andExpect(redirectedUrl("/appointments"));
    }

    private MockHttpServletRequestBuilder appointmentForm(long doctorId, long patientId) {
        LocalDate day = LocalDate.now(AppointmentService.CLINIC_ZONE).plusWeeks(1);
        while (day.getDayOfWeek().getValue() > 5) {
            day = day.plusDays(1);
        }
        LocalDateTime slot = day.atTime(10, 0);
        return post("/appointments")
                .param("doctorId", Long.toString(doctorId))
                .param("patientId", Long.toString(patientId))
                .param("appointmentTime", slot.toString())
                .param("status", "BOOKED")
                .param("reason", "Demo test appointment");
    }
}
