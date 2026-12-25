package jo.edu.aabu.ars.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import jo.edu.aabu.ars.service.SecurityEventService;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;

/** Every refused request (wrong role, bad CSRF token) is answered with a generic 403 and written to SECURITY_EVENTS. */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {
    private final SecurityEventService events;

    public RestAccessDeniedHandler(SecurityEventService events) { this.events = events; }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException ex) throws IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String actor = (auth == null) ? "anonymous" : auth.getName();
        String what = (ex instanceof CsrfException) ? "CSRF token rejected: " : "role not permitted: ";
        events.log(actor, "ACCESS_DENIED", "DENIED", request.getRemoteAddr(),
                what + request.getMethod() + " " + request.getRequestURI());
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"Access denied\"}");
    }
}
