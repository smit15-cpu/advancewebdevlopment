package ie.dbs.medicare.patient;

import ie.dbs.medicare.security.StaffOnly;
import static ie.dbs.medicare.security.StaffRole.*;

import ie.dbs.medicare.common.FormException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/patients")
@StaffOnly({ADMIN, RECEPTION})
public class PatientController {
    private final PatientService patientService;

    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String search, Model model) {
        model.addAttribute("patients", patientService.searchPatients(search.strip()));
        model.addAttribute("search", search.strip());
        return "patient/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("patientForm", new PatientForm());
        return "patient/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute PatientForm patientForm, BindingResult errors, Model model, RedirectAttributes redirect) {
        return save(null, patientForm, errors, model, redirect);
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("patientId", id);
        model.addAttribute("patientForm", new PatientForm(patientService.getPatient(id)));
        return "patient/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute PatientForm patientForm,
                         BindingResult errors, Model model, RedirectAttributes redirect) {
        return save(id, patientForm, errors, model, redirect);
    }

    private String save(Long id, PatientForm form, BindingResult errors, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                patientService.savePatient(id, form);
                redirect.addFlashAttribute("success", "Patient saved successfully.");
                return "redirect:/patients";
            } catch (FormException ex) {
                errors.rejectValue(ex.getField(), "invalid", ex.getMessage());
            }
        }
        model.addAttribute("patientId", id);
        return "patient/form";
    }

    @StaffOnly(ADMIN)
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            patientService.deletePatient(id);
            redirect.addFlashAttribute("success", "Patient deleted.");
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/patients";
    }
}
