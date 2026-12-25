package jo.edu.aabu.ars.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import jo.edu.aabu.ars.dto.Dtos.GradeEntryRequest;
import jo.edu.aabu.ars.dto.Dtos.LecturerOffering;
import jo.edu.aabu.ars.dto.Dtos.OfferingStudent;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.service.LecturerService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** FR03, FR04. Role LECTURER enforced in SecurityConfig; section ownership enforced in LecturerService. */
@RestController
@RequestMapping("/api/lecturer")
public class LecturerController {
    private final LecturerService service;

    public LecturerController(LecturerService service) { this.service = service; }

    @GetMapping("/offerings")
    public List<LecturerOffering> offerings(@AuthenticationPrincipal AppUserPrincipal me) { return service.offerings(me); }

    @GetMapping("/offerings/{id}/students")
    public List<OfferingStudent> students(@PathVariable long id, @AuthenticationPrincipal AppUserPrincipal me,
                                          HttpServletRequest request) {
        return service.students(id, me, request);
    }

    @PostMapping("/offerings/{id}/grades")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enterGrade(@PathVariable long id, @Valid @RequestBody GradeEntryRequest body,
                           @AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        service.enterGrade(id, body, me, request);
    }

    @PostMapping("/offerings/{id}/submit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(@PathVariable long id, @AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        service.submit(id, me, request);
    }
}
