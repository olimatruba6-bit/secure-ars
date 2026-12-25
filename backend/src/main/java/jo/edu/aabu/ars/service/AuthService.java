package jo.edu.aabu.ars.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;
import jo.edu.aabu.ars.dto.Dtos.LoginRequest;
import jo.edu.aabu.ars.dto.Dtos.MeResponse;
import jo.edu.aabu.ars.repo.UserRepository;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.web.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private static final String GENERIC = "Invalid username or password";

    private final AuthenticationManager authManager;
    private final SecurityContextRepository contextRepository;
    private final UserRepository users;
    private final SecurityEventService events;
    private final int maxFailed;
    private final int lockoutMinutes;

    public AuthService(AuthenticationManager authManager, SecurityContextRepository contextRepository,
                       UserRepository users, SecurityEventService events,
                       @Value("${app.security.max-failed-logins}") int maxFailed,
                       @Value("${app.security.lockout-minutes}") int lockoutMinutes) {
        this.authManager = authManager;
        this.contextRepository = contextRepository;
        this.users = users;
        this.events = events;
        this.maxFailed = maxFailed;
        this.lockoutMinutes = lockoutMinutes;
    }

    public static MeResponse toMe(AppUserPrincipal p) {
        return new MeResponse(p.getUserId(), p.getUsername(), p.getRole(), p.getStudentId(), p.getLecturerId());
    }

    /** Same generic answer for every failure so the client cannot tell which accounts exist, are disabled or locked. */
    public MeResponse login(LoginRequest req, HttpServletRequest request, HttpServletResponse response) {
        String username = req.username().trim().toLowerCase(Locale.ROOT);
        String ip = request.getRemoteAddr();
        try {
            Authentication auth = authManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, req.password()));
            AppUserPrincipal principal = (AppUserPrincipal) auth.getPrincipal();

            if (request.getSession(false) != null) {
                request.changeSessionId();                       // session-fixation protection
            }
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
            contextRepository.saveContext(context, request, response);

            users.resetFailures(principal.getUserId());
            events.log(username, "LOGIN", "SUCCESS", ip, "login");
            return toMe(principal);
        } catch (DisabledException e) {
            events.log(username, "LOGIN", "DENIED", ip, "disabled account");
            throw new ApiException(HttpStatus.UNAUTHORIZED, GENERIC);
        } catch (LockedException e) {
            events.log(username, "LOGIN", "DENIED", ip, "account temporarily locked");
            throw new ApiException(HttpStatus.UNAUTHORIZED, GENERIC);
        } catch (AuthenticationException e) {
            onBadCredentials(username, ip);
            throw new ApiException(HttpStatus.UNAUTHORIZED, GENERIC);
        }
    }

    private void onBadCredentials(String username, String ip) {
        Optional<AppUserPrincipal> found = users.findByUsername(username);
        if (found.isEmpty()) {
            events.log(username, "LOGIN", "FAILURE", ip, "unknown user");
            return;
        }
        AppUserPrincipal u = found.get();
        LocalDateTime now = LocalDateTime.now();
        boolean lockExpired = u.getLockedUntil() != null && !u.getLockedUntil().isAfter(now);
        int attempts = (lockExpired ? 0 : u.getFailedAttempts()) + 1;
        LocalDateTime lockUntil = attempts >= maxFailed ? now.plusMinutes(lockoutMinutes) : null;
        users.saveFailure(u.getUserId(), attempts, lockUntil);
        events.log(username, "LOGIN", "FAILURE", ip, "bad credentials, attempt " + attempts);
        if (lockUntil != null) {
            events.log(username, "ACCOUNT_LOCKED", "DENIED", ip, "locked for " + lockoutMinutes + " minutes");
        }
    }

    public void logout(AppUserPrincipal me, HttpServletRequest request) {
        events.log(me.getUsername(), "LOGOUT", "SUCCESS", request.getRemoteAddr(), "logout");
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
        SecurityContextHolder.clearContext();
    }
}
