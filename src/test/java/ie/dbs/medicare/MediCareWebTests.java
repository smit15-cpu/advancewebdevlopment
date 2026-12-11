package ie.dbs.medicare;

import ie.dbs.medicare.appointment.Appointment;
import ie.dbs.medicare.appointment.AppointmentRepository;
import ie.dbs.medicare.appointment.AppointmentService;
import ie.dbs.medicare.appointment.AppointmentStatus;
import ie.dbs.medicare.doctor.DoctorRepository;
import ie.dbs.medicare.patient.PatientRepository;
import ie.dbs.medicare.security.StaffRole;
import ie.dbs.medicare.security.StaffService;
import ie.dbs.medicare.security.StaffUser;
import ie.dbs.medicare.waitlist.WaitlistRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class MediCareWebTests {
    private static final String TEST_TOKEN = "test-session-token";
    private static final String DOCTOR_EMAIL = "aoife@medicare.example";
    private static final String PATIENT_EMAIL = "maya@medicare.example";

    @Autowired MockMvc mockMvc;
    @Autowired DoctorRepository doctors;
    @Autowired PatientRepository patients;
    @Autowired AppointmentRepository appointments;
    @Autowired StaffService staff;
    @Autowired WaitlistRepository waitlist;

    private final MockHttpSession admin = session(StaffRole.ADMIN, null);
    private final MockHttpSession reception = session(StaffRole.RECEPTION, null);

    @Test
    void anonymousVisitorIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/patients")).andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void signsInWithStoredAccountAndInvalidatesSessionOnLogout() throws Exception {
        staff.createAccount("clinic.test", "Test Administrator", "Clinic-Password25!", StaffRole.ADMIN, null);
        var loginPage = mockMvc.perform(get("/login")).andReturn();
        var beforeLogin = (MockHttpSession) loginPage.getRequest().getSession(false);
        String token = (String) beforeLogin.getAttribute("_csrf");
        String beforeId = beforeLogin.getId();

        mockMvc.perform(post("/login").session(beforeLogin).param("_csrf", token)
                        .param("username", "clinic.test").param("password", "incorrect"))
                .andExpect(redirectedUrl("/login?error"));

        var signedIn = mockMvc.perform(post("/login").session(beforeLogin).param("_csrf", token)
                        .param("username", "CLINIC.TEST").param("password", "Clinic-Password25!"))
                .andExpect(redirectedUrl("/")).andReturn();
        var newSession = (MockHttpSession) signedIn.getRequest().getSession(false);
        assertNotNull(newSession);
        assertNotEquals(beforeId, newSession.getId());
        assertTrue(beforeLogin.isInvalid());

        mockMvc.perform(get("/").session(newSession)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Test Administrator")));
        String freshToken = (String) newSession.getAttribute("_csrf");
        assertNotEquals(token, freshToken);
        mockMvc.perform(post("/logout").session(newSession).param("_csrf", freshToken))
                .andExpect(redirectedUrl("/login?signedOut"));
        assertTrue(newSession.isInvalid());
    }

    @Test
    void rejectsMissingOrIncorrectCsrfToken() throws Exception {
        mockMvc.perform(post("/doctors").session(admin)).andExpect(status().isForbidden());
        mockMvc.perform(post("/doctors").session(admin).param("_csrf", "wrong"))
                .andExpect(status().isForbidden());
        assertEquals(0, doctors.count());
    }

    @Test
    void createsReadsUpdatesAndDeletesDoctorAndPatient() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long patientId = createPatient("Maya O'Connor", PATIENT_EMAIL);

        mockMvc.perform(get("/doctors/" + doctorId + "/edit").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr Aoife Byrne")));
        mockMvc.perform(get("/patients/" + patientId + "/edit").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Maya")));
        mockMvc.perform(doctorForm("/doctors/" + doctorId, "Dr Aoife Byrne", DOCTOR_EMAIL))
                .andExpect(redirectedUrl("/doctors"));
        mockMvc.perform(patientForm("/patients/" + patientId, "Maya Byrne", PATIENT_EMAIL))
                .andExpect(redirectedUrl("/patients"));
        assertEquals("Cardiology", doctors.findById(doctorId).orElseThrow().getSpecialisation());
        assertEquals("Maya Byrne", patients.findById(patientId).orElseThrow().getName());

        mockMvc.perform(postAs(admin, "/doctors/" + doctorId + "/delete"))
                .andExpect(redirectedUrl("/doctors"));
        mockMvc.perform(postAs(admin, "/patients/" + patientId + "/delete"))
                .andExpect(redirectedUrl("/patients"));
        assertEquals(0, doctors.count());
        assertEquals(0, patients.count());
    }

    @Test
    void validatesInvalidAndDuplicateDirectoryDetails() throws Exception {
        mockMvc.perform(postAs(admin, "/doctors").param("email", "invalid"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("doctorForm", "email"));
        createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        mockMvc.perform(doctorForm("/doctors", "Dr Another Byrne", "AOIFE@medicare.example"))
                .andExpect(model().attributeHasFieldErrors("doctorForm", "email"));
        mockMvc.perform(postAs(admin, "/patients").param("dateOfBirth", "not-a-date"))
                .andExpect(model().attributeHasFieldErrors("patientForm", "dateOfBirth"));
        assertEquals(1, doctors.count());
        assertEquals(0, patients.count());
    }

    @Test
    void preventsDoubleBookingAndReusesACancelledSlot() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long patientId = createPatient("Maya O'Connor", PATIENT_EMAIL);
        long secondPatient = createPatient("Alex Doyle", "alex@medicare.example");
        long secondDoctor = createDoctor("Dr Conor Walsh", "conor@medicare.example");
        LocalDateTime slot = futureSlot();
        long appointmentId = book(doctorId, patientId, slot);
        assertEquals(doctorId, appointments.findOneById(appointmentId).orElseThrow().getDoctor().getId());
        assertEquals(patientId, appointments.findOneById(appointmentId).orElseThrow().getPatient().getId());

        mockMvc.perform(appointmentForm(reception, "/appointments", doctorId, secondPatient, slot, "BOOKED"))
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "appointmentTime"));
        mockMvc.perform(appointmentForm(reception, "/appointments", secondDoctor, patientId, slot, "BOOKED"))
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "appointmentTime"));
        mockMvc.perform(postAs(reception, "/appointments/" + appointmentId + "/cancel"))
                .andExpect(redirectedUrl("/appointments"));
        assertEquals(AppointmentStatus.CANCELLED, appointments.findById(appointmentId).orElseThrow().getStatus());
        book(doctorId, patientId, slot);
        assertEquals(2, appointments.count());
    }

    @Test
    void fillsACancelledSlotFromMatchingWaitlistRequestsInJoinOrder() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long otherDoctor = createDoctor("Dr Conor Walsh", "conor@medicare.example");
        long original = createPatient("Original patient", PATIENT_EMAIL);
        long first = createPatient("First in queue", "first@medicare.example");
        long second = createPatient("Second in queue", "second@medicare.example");
        long wrongDoctor = createPatient("Wrong doctor", "wrong-doctor@medicare.example");
        long wrongTime = createPatient("Wrong time", "wrong-time@medicare.example");
        long alreadyBooked = createPatient("Already booked", "booked@medicare.example");
        LocalDateTime slot = futureSlot();
        long source = book(doctorId, original, slot);
        book(otherDoctor, alreadyBooked, slot);

        mockMvc.perform(waitlistForm(first, null, slot.minusMinutes(30), slot))
                .andExpect(redirectedUrl("/waitlist"));
        mockMvc.perform(waitlistForm(second, doctorId, slot, slot.plusMinutes(30)))
                .andExpect(redirectedUrl("/waitlist"));
        mockMvc.perform(waitlistForm(wrongDoctor, otherDoctor, slot, slot))
                .andExpect(redirectedUrl("/waitlist"));
        mockMvc.perform(waitlistForm(wrongTime, doctorId, slot.plusMinutes(30), slot.plusHours(1)))
                .andExpect(redirectedUrl("/waitlist"));
        mockMvc.perform(waitlistForm(alreadyBooked, null, slot, slot))
                .andExpect(redirectedUrl("/waitlist"));
        mockMvc.perform(postAs(reception, "/appointments/" + source + "/cancel"))
                .andExpect(flash().attribute("cancelledAppointmentId", source));

        String path = "/waitlist/slots/" + source;
        String page = mockMvc.perform(get(path).session(reception))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertTrue(page.contains("First in queue"));
        assertTrue(page.contains("Second in queue"));
        assertTrue(page.indexOf("First in queue") < page.indexOf("Second in queue"));
        assertFalse(page.contains("Wrong doctor"));
        assertFalse(page.contains("Wrong time"));
        assertFalse(page.contains("Already booked"));

        var requests = waitlist.findAllByOrderByJoinedAtAscIdAsc();
        mockMvc.perform(postAs(reception, path + "/book").param("entryId", requests.getFirst().getId().toString()))
                .andExpect(redirectedUrl("/appointments"));
        Appointment replacement = appointments.searchAppointments(doctorId, "", AppointmentStatus.BOOKED).getFirst();
        assertEquals(first, replacement.getPatient().getId());
        assertEquals(slot, replacement.getAppointmentTime());
        assertEquals("Waitlist follow-up", replacement.getReason());
        assertEquals(AppointmentStatus.CANCELLED, appointments.findById(source).orElseThrow().getStatus());
        assertFalse(waitlist.existsByPatientId(first));
        mockMvc.perform(get(path).session(reception))
                .andExpect(content().string(containsString("This slot has already been booked.")));
        mockMvc.perform(postAs(reception, path + "/book").param("entryId", requests.get(1).getId().toString()))
                .andExpect(flash().attributeExists("error"));
        assertTrue(waitlist.existsByPatientId(second));
    }

    @Test
    void validatesWaitlistRequestsAndProtectsReferencedPatientsAndDoctors() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long patientId = createPatient("Waitlist patient", PATIENT_EMAIL);
        LocalDateTime slot = futureSlot();

        mockMvc.perform(waitlistForm(patientId, doctorId, slot.plusHours(1), slot))
                .andExpect(model().attributeHasFieldErrors("waitlistForm", "availableUntil"));
        mockMvc.perform(waitlistForm(patientId, doctorId, slot, slot))
                .andExpect(redirectedUrl("/waitlist"));
        mockMvc.perform(waitlistForm(patientId, null, slot, slot))
                .andExpect(model().attributeHasFieldErrors("waitlistForm", "patientId"));
        mockMvc.perform(postAs(admin, "/patients/" + patientId + "/delete"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(postAs(admin, "/doctors/" + doctorId + "/delete"))
                .andExpect(flash().attributeExists("error"));
        long entryId = waitlist.findAllByOrderByJoinedAtAscIdAsc().getFirst().getId();
        mockMvc.perform(postAs(reception, "/waitlist/" + entryId + "/remove"))
                .andExpect(redirectedUrl("/waitlist"));
        assertFalse(waitlist.existsByPatientId(patientId));
    }

    @Test
    void protectsWaitlistRoutesWithRolesAndCsrf() throws Exception {
        var doctor = session(StaffRole.DOCTOR, 1L);
        mockMvc.perform(get("/waitlist")).andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/waitlist").session(doctor)).andExpect(status().isForbidden());
        mockMvc.perform(postAs(doctor, "/waitlist/slots/1/book").param("entryId", "1"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/waitlist").session(reception)).andExpect(status().isForbidden());
    }

    @Test
    void editsAndDeletesAppointmentsAndProtectsReferencedRecords() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long patientId = createPatient("Maya O'Connor", PATIENT_EMAIL);
        long appointmentId = book(doctorId, patientId, futureSlot());
        String path = "/appointments/" + appointmentId;
        LocalDateTime newSlot = futureSlot().plusMinutes(30);

        mockMvc.perform(get(path + "/edit").session(reception)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Edit appointment")));
        mockMvc.perform(appointmentForm(reception, path, doctorId, patientId, newSlot, "BOOKED"))
                .andExpect(redirectedUrl("/appointments"));
        assertEquals(newSlot, appointments.findById(appointmentId).orElseThrow().getAppointmentTime());
        mockMvc.perform(postAs(admin, "/patients/" + patientId + "/delete"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(postAs(admin, "/doctors/" + doctorId + "/delete"))
                .andExpect(flash().attributeExists("error"));
        mockMvc.perform(postAs(reception, path + "/delete")).andExpect(status().isForbidden());
        mockMvc.perform(postAs(admin, path + "/delete")).andExpect(redirectedUrl("/appointments"));
        assertEquals(0, appointments.count());
    }

    @Test
    void rejectsMissingRelationsAndInvalidSlots() throws Exception {
        mockMvc.perform(appointmentForm(admin, "/appointments", 999L, 998L, futureSlot(), "BOOKED"))
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "doctorId"));
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long patientId = createPatient("Maya O'Connor", PATIENT_EMAIL);
        mockMvc.perform(appointmentForm(admin, "/appointments", doctorId, patientId, futureSlot().plusMinutes(10), "BOOKED"))
                .andExpect(model().attributeHasFieldErrors("appointmentForm", "appointmentTime"));
        assertEquals(0, appointments.count());
    }

    @Test
    void onlyShowsAssignedDoctorAppointmentsAndScopesCompletion() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long otherDoctor = createDoctor("Dr Conor Walsh", "conor@medicare.example");
        long patientId = createPatient("Maya O'Connor", PATIENT_EMAIL);
        long otherPatient = createPatient("Alex Doyle", "alex@medicare.example");
        long own = pastBooking(doctorId, patientId);
        long unassigned = pastBooking(otherDoctor, otherPatient);
        var doctor = session(StaffRole.DOCTOR, doctorId);

        mockMvc.perform(get("/appointments").session(doctor)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Maya")))
                .andExpect(content().string(not(containsString("Alex Doyle"))));
        mockMvc.perform(postAs(doctor, "/appointments/" + unassigned + "/complete"))
                .andExpect(status().isNotFound());
        mockMvc.perform(postAs(doctor, "/appointments/" + own + "/complete"))
                .andExpect(redirectedUrl("/appointments"));
        assertEquals(AppointmentStatus.COMPLETED, appointments.findById(own).orElseThrow().getStatus());
        assertEquals(AppointmentStatus.BOOKED, appointments.findById(unassigned).orElseThrow().getStatus());
        mockMvc.perform(get("/patients").session(doctor)).andExpect(status().isForbidden());
        mockMvc.perform(get("/appointments/" + own + "/edit").session(doctor)).andExpect(status().isForbidden());
    }

    @Test
    void receptionCanManagePatientsAndReadTheDoctorDirectory() throws Exception {
        mockMvc.perform(get("/doctors").session(reception)).andExpect(status().isOk());
        mockMvc.perform(get("/doctors/new").session(reception)).andExpect(status().isForbidden());
        mockMvc.perform(get("/staff").session(reception)).andExpect(status().isForbidden());
        mockMvc.perform(postAs(reception, "/patients").param("name", "Maya")
                        .param("email", PATIENT_EMAIL).param("phone", "085 555 0101").param("dateOfBirth", "1999-04-12"))
                .andExpect(redirectedUrl("/patients"));
        long patientId = patients.findByEmailIgnoreCase(PATIENT_EMAIL).orElseThrow().getId();
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long appointmentId = pastBooking(doctorId, patientId);
        mockMvc.perform(appointmentForm(reception, "/appointments/" + appointmentId, doctorId, patientId,
                        pastSlot(), "COMPLETED")).andExpect(status().isForbidden());
        mockMvc.perform(postAs(reception, "/patients/" + patientId + "/delete")).andExpect(status().isForbidden());
    }

    @Test
    void searchesDoctorAndPatientNamesAndFiltersAppointmentStatus() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        long patientId = createPatient("Maya O'Connor", PATIENT_EMAIL);
        long otherDoctor = createDoctor("Dr Conor Walsh", "conor@medicare.example");
        long otherPatient = createPatient("Alex Doyle", "alex@medicare.example");
        book(doctorId, patientId, futureSlot());
        book(otherDoctor, otherPatient, futureSlot().plusMinutes(30));
        mockMvc.perform(get("/doctors").session(admin).param("search", "AOIFE"))
                .andExpect(content().string(containsString("Dr Aoife Byrne")))
                .andExpect(content().string(not(containsString("Dr Conor Walsh"))));
        mockMvc.perform(get("/appointments").session(admin).param("search", "Maya").param("status", "BOOKED"))
                .andExpect(content().string(containsString("Maya")))
                .andExpect(content().string(not(containsString("Alex Doyle"))));
        mockMvc.perform(get("/appointments").session(admin).param("search", "Maya").param("status", "CANCELLED"))
                .andExpect(content().string(containsString("No appointments to show")));
    }

    @Test
    void administratorCreatesLinkedDoctorAccount() throws Exception {
        long doctorId = createDoctor("Dr Aoife Byrne", DOCTOR_EMAIL);
        mockMvc.perform(get("/staff/new").session(admin)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr Aoife Byrne")));
        mockMvc.perform(postAs(admin, "/staff").param("username", "aoife.work").param("displayName", "Aoife Byrne")
                        .param("password", "Clinic-Doctor-25!").param("role", "DOCTOR").param("doctorId", "" + doctorId))
                .andExpect(redirectedUrl("/staff"));
        assertEquals(doctorId, staff.authenticate("aoife.work", "Clinic-Doctor-25!").orElseThrow().doctorId());
        mockMvc.perform(postAs(admin, "/doctors/" + doctorId + "/delete"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    void servesErrorForMissingRecordAndRendersAllPrimaryPages() throws Exception {
        mockMvc.perform(get("/patients/999999/edit").session(admin))
                .andExpect(status().isNotFound()).andExpect(view().name("error"));
        for (String path : new String[]{"/", "/doctors", "/patients", "/appointments", "/staff",
                "/doctors/new", "/patients/new", "/appointments/new", "/staff/new", "/waitlist", "/waitlist/new"}) {
            mockMvc.perform(get(path).session(admin)).andExpect(status().isOk())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));
        }
    }

    private long createDoctor(String name, String email) throws Exception {
        mockMvc.perform(doctorForm("/doctors", name, email)).andExpect(redirectedUrl("/doctors"));
        return doctors.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private MockHttpServletRequestBuilder doctorForm(String path, String name, String email) {
        return postAs(admin, path).param("name", name).param("specialisation", path.equals("/doctors") ? "General Practice" : "Cardiology")
                .param("email", email).param("phone", "01 555 0101");
    }

    private long createPatient(String name, String email) throws Exception {
        mockMvc.perform(patientForm("/patients", name, email)).andExpect(redirectedUrl("/patients"));
        return patients.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private MockHttpServletRequestBuilder patientForm(String path, String name, String email) {
        return postAs(admin, path).param("name", name).param("email", email).param("phone", "085 555 0101")
                .param("dateOfBirth", "1999-04-12");
    }

    private long book(long doctorId, long patientId, LocalDateTime slot) throws Exception {
        mockMvc.perform(appointmentForm(reception, "/appointments", doctorId, patientId, slot, "BOOKED"))
                .andExpect(redirectedUrl("/appointments"));
        return appointments.searchAppointments(doctorId, "", AppointmentStatus.BOOKED).getFirst().getId();
    }

    private long pastBooking(long doctorId, long patientId) {
        var appointment = new Appointment();
        appointment.setDoctor(doctors.getReferenceById(doctorId));
        appointment.setPatient(patients.getReferenceById(patientId));
        appointment.setAppointmentTime(pastSlot());
        appointment.setStatus(AppointmentStatus.BOOKED);
        appointment.setReason("Routine consultation");
        return appointments.saveAndFlush(appointment).getId();
    }

    private LocalDateTime pastSlot() {
        return LocalDate.now(AppointmentService.CLINIC_ZONE).minusWeeks(1)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atTime(10, 0);
    }

    private LocalDateTime futureSlot() {
        return LocalDate.now(AppointmentService.CLINIC_ZONE).plusWeeks(1)
                .with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(10, 0);
    }

    private MockHttpServletRequestBuilder appointmentForm(MockHttpSession session, String path, long doctorId,
                                                         long patientId, LocalDateTime time, String status) {
        return postAs(session, path).param("doctorId", Long.toString(doctorId)).param("patientId", Long.toString(patientId))
                .param("appointmentTime", time.toString()).param("status", status).param("reason", "Routine consultation");
    }

    private MockHttpServletRequestBuilder waitlistForm(long patientId, Long doctorId,
                                                       LocalDateTime from, LocalDateTime until) {
        return postAs(reception, "/waitlist")
                .param("patientId", Long.toString(patientId))
                .param("preferredDoctorId", doctorId == null ? "" : doctorId.toString())
                .param("availableFrom", from.toString())
                .param("availableUntil", until.toString())
                .param("reason", "Waitlist follow-up");
    }

    private MockHttpServletRequestBuilder postAs(MockHttpSession session, String path) {
        return post(path).session(session).param("_csrf", TEST_TOKEN);
    }

    private static MockHttpSession session(StaffRole role, Long doctorId) {
        var session = new MockHttpSession();
        session.setAttribute("viewer", new StaffUser("test", "Clinic Staff", role, doctorId));
        session.setAttribute("_csrf", TEST_TOKEN);
        return session;
    }
}
