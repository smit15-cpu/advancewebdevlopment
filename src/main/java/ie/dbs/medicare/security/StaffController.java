package ie.dbs.medicare.security;

import ie.dbs.medicare.common.FormException;
import ie.dbs.medicare.doctor.DoctorService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/staff")
@StaffOnly(StaffRole.ADMIN)
public class StaffController {
    private final StaffService staffService;
    private final DoctorService doctorService;

    public StaffController(StaffService staffService, DoctorService doctorService) {
        this.staffService = staffService;
        this.doctorService = doctorService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("accounts", staffService.getAccounts());
        return "staff/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        model.addAttribute("staffForm", new StaffForm());
        addOptions(model);
        return "staff/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute StaffForm staffForm, BindingResult errors,
                         Model model, RedirectAttributes redirect) {
        if (!errors.hasErrors()) {
            try {
                staffService.createAccount(staffForm.getUsername(), staffForm.getDisplayName(),
                        staffForm.getPassword(), staffForm.getRole(), staffForm.getDoctorId());
                redirect.addFlashAttribute("success", "Staff account created.");
                return "redirect:/staff";
            } catch (FormException ex) {
                errors.rejectValue(ex.getField(), "invalid", ex.getMessage());
            }
        }
        staffForm.setPassword(null);
        addOptions(model);
        return "staff/form";
    }

    private void addOptions(Model model) {
        model.addAttribute("roles", StaffRole.values());
        model.addAttribute("doctors", doctorService.getDoctors());
    }
}
