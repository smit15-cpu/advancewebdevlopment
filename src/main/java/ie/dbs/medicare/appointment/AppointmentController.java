package ie.dbs.medicare.appointment;

import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.doctor.DoctorService;
import ie.dbs.medicare.patient.PatientService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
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
    public String list(Model model) {
        model.addAttribute("appointments", appointmentService.getAppointments());
        return "appointment/list";
    }

    private void addOptions(Model model) {
        model.addAttribute("doctors", doctorService.getDoctors());
        model.addAttribute("patients", patientService.getPatients());
        model.addAttribute("statuses", AppointmentStatus.values());
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("appointmentForm", new AppointmentForm());
        addOptions(model);
        return "appointment/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute AppointmentForm appointmentForm, BindingResult errors, Model model, RedirectAttributes redirect) {
        return save(null, appointmentForm, errors, model, redirect);
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("appointmentId", id);
        model.addAttribute("appointmentForm", new AppointmentForm(appointmentService.getAppointment(id)));
        addOptions(model);
        return "appointment/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute AppointmentForm appointmentForm,
                         BindingResult errors, Model model, RedirectAttributes redirect) {
        return save(id, appointmentForm, errors, model, redirect);
    }

    private String save(Long id, AppointmentForm form, BindingResult errors, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                appointmentService.saveAppointment(id, form);
                redirect.addFlashAttribute("success", "Appointment saved successfully.");
                return "redirect:/appointments";
            } catch (FormException ex) {
                errors.rejectValue(ex.getField(), "invalid", ex.getMessage());
            }
        }
        model.addAttribute("appointmentId", id);
        addOptions(model);
        return "appointment/form";
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            appointmentService.cancelAppointment(id);
            redirect.addFlashAttribute("success", "Appointment cancelled. The slot is available again.");
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/appointments";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        appointmentService.deleteAppointment(id);
        redirect.addFlashAttribute("success", "Appointment deleted.");
        return "redirect:/appointments";
    }
}
