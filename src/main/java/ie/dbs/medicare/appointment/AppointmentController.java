package ie.dbs.medicare.appointment;

import ie.dbs.medicare.security.StaffOnly;
import static ie.dbs.medicare.security.StaffRole.*;
import ie.dbs.medicare.security.StaffUser;
import java.util.List;
import java.time.LocalDateTime;

import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.common.RecordAccessException;
import ie.dbs.medicare.doctor.DoctorService;
import ie.dbs.medicare.patient.PatientService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@StaffOnly
@RequestMapping("/appointments")
public class AppointmentController {
    private final AppointmentService appointmentService;
    private final DoctorService doctorService;
    private final PatientService patientService;

    public AppointmentController(AppointmentService appointmentService, DoctorService doctorService, PatientService patientService) {
        this.appointmentService = appointmentService;
        this.doctorService = doctorService;
        this.patientService = patientService;
    }

    @GetMapping
    public String list(@RequestAttribute("viewer") StaffUser viewer,
                       @RequestParam(defaultValue = "") String search,
                       @RequestParam(required = false) AppointmentStatus status, Model model) {
        String query = search.strip();
        model.addAttribute("appointments", appointmentService.getAppointments(viewer.doctorId(), query, status));
        model.addAttribute("search", query);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("statuses", AppointmentStatus.values());
        model.addAttribute("clinicNow", LocalDateTime.now(AppointmentService.CLINIC_ZONE));
        return "appointment/list";
    }

    private void addOptions(Model model, StaffUser viewer) {
        model.addAttribute("doctors", doctorService.getDoctors());
        model.addAttribute("patients", patientService.getPatients());
        model.addAttribute("statuses", viewer.isAdmin() ? List.of(AppointmentStatus.values())
                : List.of(AppointmentStatus.BOOKED, AppointmentStatus.CANCELLED));
    }

    @StaffOnly({ADMIN, RECEPTION})
    @GetMapping("/new")
    public String createForm(@RequestAttribute("viewer") StaffUser viewer, Model model) {
        model.addAttribute("appointmentForm", new AppointmentForm());
        addOptions(model, viewer);
        return "appointment/form";
    }

    @StaffOnly({ADMIN, RECEPTION})
    @PostMapping
    public String create(@Valid @ModelAttribute AppointmentForm appointmentForm, BindingResult errors,
                         @RequestAttribute("viewer") StaffUser viewer, Model model, RedirectAttributes redirect) {
        return save(null, appointmentForm, errors, viewer, model, redirect);
    }

    @StaffOnly({ADMIN, RECEPTION})
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, @RequestAttribute("viewer") StaffUser viewer, Model model) {
        Appointment appointment = appointmentService.getAppointment(id);
        if (!viewer.isAdmin() && appointment.getStatus() == AppointmentStatus.COMPLETED) {
            throw new RecordAccessException();
        }
        model.addAttribute("appointmentId", id);
        model.addAttribute("appointmentForm", new AppointmentForm(appointment));
        addOptions(model, viewer);
        return "appointment/form";
    }

    @StaffOnly({ADMIN, RECEPTION})
    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute AppointmentForm appointmentForm,
                         BindingResult errors, @RequestAttribute("viewer") StaffUser viewer,
                         Model model, RedirectAttributes redirect) {
        return save(id, appointmentForm, errors, viewer, model, redirect);
    }

    private String save(Long id, AppointmentForm form, BindingResult errors, StaffUser viewer,
                        Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                appointmentService.saveAppointment(id, form, viewer.isAdmin());
                redirect.addFlashAttribute("success", "Appointment saved successfully.");
                return "redirect:/appointments";
            } catch (FormException ex) {
                errors.rejectValue(ex.getField(), "invalid", ex.getMessage());
            }
        }
        model.addAttribute("appointmentId", id);
        addOptions(model, viewer);
        return "appointment/form";
    }

    @StaffOnly({ADMIN, RECEPTION})
    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            if (appointmentService.cancelAppointment(id)) {
                redirect.addFlashAttribute("cancelledAppointmentId", id);
            }
            redirect.addFlashAttribute("success", "Appointment cancelled. The slot is available again.");
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/appointments";
    }

    @StaffOnly(DOCTOR)
    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Long id, @RequestAttribute("viewer") StaffUser viewer,
                           RedirectAttributes redirect) {
        try {
            appointmentService.completeAppointment(id, viewer.doctorId());
            redirect.addFlashAttribute("success", "Appointment marked as completed.");
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/appointments";
    }

    @StaffOnly(ADMIN)
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        appointmentService.deleteAppointment(id);
        redirect.addFlashAttribute("success", "Appointment deleted.");
        return "redirect:/appointments";
    }
}
