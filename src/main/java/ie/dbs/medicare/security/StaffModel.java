package ie.dbs.medicare.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
class StaffModel {
    @ModelAttribute("viewer")
    StaffUser viewer(HttpServletRequest request) {
        return (StaffUser) request.getAttribute(StaffWebSecurity.STAFF);
    }
}
