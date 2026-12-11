package ie.dbs.medicare.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.support.RequestDataValueProcessor;

@Configuration
class StaffWebSecurity implements WebMvcConfigurer {
    static final String STAFF = "viewer";
    static final String CSRF = "_csrf";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ClinicAccess());
    }

    @Bean
    RequestDataValueProcessor requestDataValueProcessor() {
        return new RequestDataValueProcessor() {
            @Override
            public String processAction(HttpServletRequest request, String action, String method) {
                return action;
            }

            @Override
            public String processFormFieldValue(HttpServletRequest request, String name, String value, String type) {
                return value;
            }

            @Override
            public Map<String, String> getExtraHiddenFields(HttpServletRequest request) {
                HttpSession session = request.getSession(false);
                String token = session == null ? null : (String) session.getAttribute(CSRF);
                return token == null ? Map.of() : Map.of(CSRF, token);
            }

            @Override
            public String processUrl(HttpServletRequest request, String url) {
                return url;
            }
        };
    }

    private static class ClinicAccess implements HandlerInterceptor {
        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
            response.setHeader("X-Content-Type-Options", "nosniff");
            response.setHeader("X-Frame-Options", "DENY");
            response.setHeader("Referrer-Policy", "same-origin");
            response.setHeader("Content-Security-Policy",
                    "default-src 'self'; base-uri 'none'; frame-ancestors 'none'; object-src 'none'; form-action 'self'");
            if (request.isSecure()) {
                response.setHeader("Strict-Transport-Security", "max-age=31536000");
            }

            if (!(handler instanceof HandlerMethod method)
                    || !method.getBeanType().getPackageName().startsWith("ie.dbs.medicare.")) {
                return true;
            }
            response.setHeader("Cache-Control", "no-store");
            StaffOnly access = method.getMethodAnnotation(StaffOnly.class);
            if (access == null) {
                access = method.getBeanType().getAnnotation(StaffOnly.class);
            }
            HttpSession session = request.getSession(false);
            StaffUser viewer = session == null ? null : (StaffUser) session.getAttribute(STAFF);

            if (access == null) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return false;
            }
            if (!access.anonymous() && viewer == null) {
                response.sendRedirect(request.getContextPath() + "/login");
                return false;
            }
            if (access.value().length > 0
                    && (viewer == null || !Arrays.asList(access.value()).contains(viewer.role()))) {
                response.sendError(HttpServletResponse.SC_FORBIDDEN);
                return false;
            }
            request.setAttribute(STAFF, viewer);
            // Require the session's CSRF token to protect form submissions from forged requests.
            if (!request.getMethod().equals("GET") && !request.getMethod().equals("HEAD")) {
                String stored = session == null ? null : (String) session.getAttribute(CSRF);
                String submitted = request.getParameter(CSRF);
                if (stored == null || submitted == null || !MessageDigest.isEqual(
                        stored.getBytes(StandardCharsets.UTF_8), submitted.getBytes(StandardCharsets.UTF_8))) {
                    response.sendError(HttpServletResponse.SC_FORBIDDEN);
                    return false;
                }
            } else {
                session = request.getSession();
                if (session.getAttribute(CSRF) == null) {
                    byte[] bytes = new byte[32];
                    RANDOM.nextBytes(bytes);
                    session.setAttribute(CSRF, Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
                }
            }
            return true;
        }
    }
}
