package ie.dbs.medicare.common;

import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
public class WebErrors {
    private static final Logger log = LoggerFactory.getLogger(WebErrors.class);

    @ExceptionHandler(EntityNotFoundException.class)
    public String missingRecord(HttpServletResponse response, Model model) {
        response.setStatus(404);
        model.addAttribute("status", 404);
        return "error";
    }

    @ExceptionHandler(RecordAccessException.class)
    public String forbiddenRecord(HttpServletResponse response, Model model) {
        response.setStatus(403);
        model.addAttribute("status", 403);
        return "error";
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String recordConflict(HttpServletResponse response, Model model) {
        log.warn("A record change conflicted with existing data");
        response.setStatus(409);
        model.addAttribute("status", 409);
        return "error";
    }
}
