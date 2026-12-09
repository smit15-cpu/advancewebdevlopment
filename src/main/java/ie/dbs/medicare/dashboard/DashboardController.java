package ie.dbs.medicare.dashboard;

import ie.dbs.medicare.security.StaffOnly;
import ie.dbs.medicare.security.StaffUser;
import org.springframework.web.bind.annotation.RequestAttribute;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@StaffOnly
public class DashboardController {
    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping({"/", "/dashboard"})
    public String dashboard(@RequestAttribute("viewer") StaffUser viewer, Model model) {
        model.addAttribute("summary", dashboardService.getSummary(viewer.doctorId()));
        model.addAttribute("clinicDate", java.time.LocalDate.now(ie.dbs.medicare.appointment.AppointmentService.CLINIC_ZONE));
        return "dashboard";
    }
}
