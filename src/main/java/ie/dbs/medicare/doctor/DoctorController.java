package ie.dbs.medicare.doctor;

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
@RequestMapping("/doctors")
@StaffOnly({ADMIN, RECEPTION})
public class DoctorController {
    private final DoctorService doctorService;

    public DoctorController(DoctorService doctorService) {
        this.doctorService = doctorService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String search, Model model) {
        model.addAttribute("doctors", doctorService.searchDoctors(search.strip()));
        model.addAttribute("search", search.strip());
        return "doctor/list";
    }

    @StaffOnly(ADMIN)
    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("doctorForm", new DoctorForm());
        return "doctor/form";
    }

    @StaffOnly(ADMIN)
    @PostMapping
    public String create(@Valid @ModelAttribute DoctorForm doctorForm, BindingResult errors, Model model, RedirectAttributes redirect) {
        return save(null, doctorForm, errors, model, redirect);
    }

    @StaffOnly(ADMIN)
    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("doctorId", id);
        model.addAttribute("doctorForm", new DoctorForm(doctorService.getDoctor(id)));
        return "doctor/form";
    }

    @StaffOnly(ADMIN)
    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute DoctorForm doctorForm,
                         BindingResult errors, Model model, RedirectAttributes redirect) {
        return save(id, doctorForm, errors, model, redirect);
    }

    private String save(Long id, DoctorForm form, BindingResult errors, Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                doctorService.saveDoctor(id, form);
                redirect.addFlashAttribute("success", "Doctor saved successfully.");
                return "redirect:/doctors";
            } catch (FormException ex) {
                errors.rejectValue(ex.getField(), "invalid", ex.getMessage());
            }
        }
        model.addAttribute("doctorId", id);
        return "doctor/form";
    }

    @StaffOnly(ADMIN)
    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            doctorService.deleteDoctor(id);
            redirect.addFlashAttribute("success", "Doctor deleted.");
        } catch (FormException ex) {
            redirect.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/doctors";
    }
}
