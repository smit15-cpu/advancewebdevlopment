package ie.dbs.medicare.waitlist;

import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.doctor.DoctorService;
import ie.dbs.medicare.patient.PatientService;
import ie.dbs.medicare.security.StaffOnly;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import static ie.dbs.medicare.appointment.AppointmentService.CLINIC_ZONE;
import static ie.dbs.medicare.security.StaffRole.ADMIN;
import static ie.dbs.medicare.security.StaffRole.RECEPTION;

@Controller
@StaffOnly({ADMIN, RECEPTION})
@RequestMapping("/waitlist")
public class WaitlistController {
    private final WaitlistService waitlist;
    private final DoctorService doctors;
    private final PatientService patients;

    public WaitlistController(WaitlistService waitlist, DoctorService doctors, PatientService patients) {
        this.waitlist = waitlist;
        this.doctors = doctors;
        this.patients = patients;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("entries", waitlist.getEntries());
        model.addAttribute("clinicNow", LocalDateTime.now(CLINIC_ZONE));
        return "waitlist/list";
    }

    @GetMapping("/new")
    public String newRequest(Model model) {
        model.addAttribute("waitlistForm", new WaitlistForm());
        return showForm(model);
    }

    @PostMapping
    public String add(@Valid @ModelAttribute WaitlistForm waitlistForm, BindingResult errors,
                      Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                waitlist.add(waitlistForm);
                redirect.addFlashAttribute("success", "Patient added to the cancellation waitlist.");
                return "redirect:/waitlist";
            } catch (FormException ex) {
                errors.rejectValue(ex.getField(), "invalid", ex.getMessage());
            }
        }
        return showForm(model);
    }

    private String showForm(Model model) {
        model.addAttribute("doctors", doctors.getDoctors());
        model.addAttribute("patients", patients.getPatients());
        return "waitlist/form";
    }

    @PostMapping("/{id}/remove")
    public String remove(@PathVariable Long id, RedirectAttributes redirect) {
        waitlist.remove(id);
        redirect.addFlashAttribute("success", "Waitlist request removed.");
        return "redirect:/waitlist";
    }

    @GetMapping("/slots/{id}")
    public String matches(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("matches", waitlist.getMatches(id));
            return "waitlist/matches";
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
            return "redirect:/appointments";
        }
    }

    @PostMapping("/slots/{id}/book")
    public String book(@PathVariable Long id, @RequestParam Long entryId, RedirectAttributes redirect) {
        try {
            waitlist.book(id, entryId);
            redirect.addFlashAttribute("success", "Appointment booked from the waitlist.");
            return "redirect:/appointments";
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
            return "redirect:/waitlist/slots/" + id;
        }
    }
}
