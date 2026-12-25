package jo.edu.aabu.ars.service;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import jo.edu.aabu.ars.dto.Dtos.EnrollmentView;
import jo.edu.aabu.ars.dto.Dtos.StudentProfile;
import jo.edu.aabu.ars.repo.AcademicRepository;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class StudentService {
    private final AcademicRepository repo;
    private final SecurityEventService events;

    public StudentService(AcademicRepository repo, SecurityEventService events) {
        this.repo = repo;
        this.events = events;
    }

    /** The student id always comes from the server-side session, never from the request. */
    public StudentProfile profile(AppUserPrincipal me) {
        return repo.findStudent(me.getStudentId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Not found"));
    }

    public List<EnrollmentView> enrollments(AppUserPrincipal me) {
        return repo.studentEnrollments(me.getStudentId());
    }

    public List<EnrollmentView> publishedGrades(AppUserPrincipal me) {
        return repo.studentPublishedGrades(me.getStudentId());
    }

    /** IDOR guard for /api/students/{id}/grades: any id other than the caller's own is refused and logged. */
    public List<EnrollmentView> publishedGradesFor(long requestedStudentId, AppUserPrincipal me, HttpServletRequest request) {
        if (me.getStudentId() == null || me.getStudentId() != requestedStudentId) {
            events.log(me.getUsername(), "ACCESS_DENIED", "DENIED", request.getRemoteAddr(),
                    "IDOR attempt: student id " + requestedStudentId);
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return repo.studentPublishedGrades(requestedStudentId);
    }
}
