package jo.edu.aabu.ars.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Map;
import jo.edu.aabu.ars.dto.Dtos.LoginRequest;
import jo.edu.aabu.ars.dto.Dtos.MeResponse;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    /** The SPA calls this once to obtain the CSRF token (also sets the XSRF-TOKEN cookie). */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/auth/login")
    public MeResponse login(@Valid @RequestBody LoginRequest req, HttpServletRequest request,
                            HttpServletResponse response) {
        return auth.login(req, request, response);
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        auth.logout(me, request);
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AppUserPrincipal me) {
        return AuthService.toMe(me);
    }
}
