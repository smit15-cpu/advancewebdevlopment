package ie.dbs.medicare.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {
    private static final Logger log = LoggerFactory.getLogger(LoginController.class);
    private final StaffService staffService;
    private final LoginRateLimit rateLimit;

    public LoginController(StaffService staffService, LoginRateLimit rateLimit) {
        this.staffService = staffService;
        this.rateLimit = rateLimit;
    }

    @StaffOnly(anonymous = true)
    @GetMapping("/login")
    public String login(@RequestAttribute(value = StaffWebSecurity.STAFF, required = false) StaffUser viewer) {
        return viewer == null ? "login" : "redirect:/";
    }

    @StaffOnly(anonymous = true)
    @PostMapping("/login")
    public String signIn(@RequestParam(defaultValue = "") String username,
                         @RequestParam(defaultValue = "") String password,
                         HttpServletRequest request, HttpServletResponse response) {
        if (!rateLimit.allowAttempt(request.getRemoteAddr())) {
            response.setStatus(429);
            response.setHeader("Retry-After", "120");
            request.setAttribute("loginLimited", true);
            return "login";
        }
        StaffUser staff = staffService.authenticate(username, password).orElse(null);
        if (staff == null) {
            log.info("Staff sign-in failed");
            return "redirect:/login?error";
        }
        // Start a new session so sign-in does not reuse the anonymous session ID.
        request.getSession().invalidate();
        request.getSession().setAttribute(StaffWebSecurity.STAFF, staff);
        log.info("Staff signed in with role {}", staff.role());
        return "redirect:/";
    }

    @StaffOnly
    @PostMapping("/logout")
    public String signOut(HttpSession session) {
        session.invalidate();
        return "redirect:/login?signedOut";
    }
}
