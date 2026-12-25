package jo.edu.aabu.ars.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import jo.edu.aabu.ars.dto.Dtos.EnrollmentView;
import jo.edu.aabu.ars.dto.Dtos.StudentProfile;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.service.StudentService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** FR02. Role STUDENT is enforced in SecurityConfig; the student id comes from the session. */
@RestController
@RequestMapping("/api/students")
public class StudentController {
    private final StudentService service;

    public StudentController(StudentService service) { this.service = service; }

    @GetMapping("/me")
    public StudentProfile profile(@AuthenticationPrincipal AppUserPrincipal me) { return service.profile(me); }

    @GetMapping("/me/enrollments")
    public List<EnrollmentView> enrollments(@AuthenticationPrincipal AppUserPrincipal me) { return service.enrollments(me); }

    @GetMapping("/me/grades")
    public List<EnrollmentView> grades(@AuthenticationPrincipal AppUserPrincipal me) { return service.publishedGrades(me); }

    /** Exists so the IDOR test (T2) has a path that carries a student id: any id but your own is refused. */
    @GetMapping("/{studentId}/grades")
    public List<EnrollmentView> gradesFor(@PathVariable long studentId, @AuthenticationPrincipal AppUserPrincipal me,
                                          HttpServletRequest request) {
        return service.publishedGradesFor(studentId, me, request);
    }
}
