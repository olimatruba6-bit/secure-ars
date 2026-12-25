package jo.edu.aabu.ars.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import jo.edu.aabu.ars.dto.Dtos.*;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.service.RegistrarService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** FR05, FR06, FR08. Role REGISTRAR enforced in SecurityConfig. */
@RestController
@RequestMapping("/api/registrar")
public class RegistrarController {
    private final RegistrarService service;

    public RegistrarController(RegistrarService service) { this.service = service; }

    // ---- students
    @GetMapping("/students")
    public PageResult<StudentProfile> students(@RequestParam(required = false) String q,
                                               @RequestParam(required = false) String sort,
                                               @RequestParam(required = false) String dir,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return service.students(q, sort, dir, page, size);
    }

    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public void createStudent(@Valid @RequestBody StudentRequest body) { service.createStudent(body); }

    @PutMapping("/students/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateStudent(@PathVariable long id, @Valid @RequestBody StudentRequest body) {
        service.updateStudent(id, body);
    }

    // ---- courses
    @GetMapping("/courses")
    public PageResult<CourseRow> courses(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) String sort,
                                         @RequestParam(required = false) String dir,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "20") int size) {
        return service.courses(q, sort, dir, page, size);
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public void createCourse(@Valid @RequestBody CourseRequest body) { service.createCourse(body); }

    @PutMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateCourse(@PathVariable long id, @Valid @RequestBody CourseRequest body) {
        service.updateCourse(id, body);
    }

    // ---- lecturers, sections, enrolments
    @GetMapping("/lecturers")
    public List<LecturerRow> lecturers() { return service.lecturers(); }

    @GetMapping("/offerings")
    public List<OfferingRow> offerings(@RequestParam(required = false) String status,
                                       @RequestParam(required = false) String term) {
        return service.offerings(status, term);
    }

    @PostMapping("/offerings")
    @ResponseStatus(HttpStatus.CREATED)
    public void createOffering(@Valid @RequestBody OfferingRequest body) { service.createOffering(body); }

    @PutMapping("/offerings/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOffering(@PathVariable long id, @Valid @RequestBody OfferingRequest body) {
        service.updateOffering(id, body);
    }

    @PostMapping("/offerings/{id}/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@PathVariable long id, @AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        service.publishOffering(id, me, request);
    }

    @GetMapping("/offerings/{id}/enrollments")
    public List<OfferingStudent> offeringEnrollments(@PathVariable long id) { return service.offeringStudents(id); }

    @PostMapping("/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public void enroll(@Valid @RequestBody EnrollmentRequest body) { service.enroll(body); }

    // ---- grade-change workflow
    @PostMapping("/grade-changes")
    @ResponseStatus(HttpStatus.CREATED)
    public void requestChange(@Valid @RequestBody GradeChangeCreate body, @AuthenticationPrincipal AppUserPrincipal me,
                              HttpServletRequest request) {
        service.requestGradeChange(body, me, request);
    }

    @GetMapping("/grade-changes")
    public List<GradeChangeRow> gradeChanges(@RequestParam(required = false) String status) {
        return service.gradeChanges(status);
    }

    @PostMapping("/grade-changes/{id}/approve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@PathVariable long id, @AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        service.approve(id, me, request);
    }

    @PostMapping("/grade-changes/{id}/reject")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@PathVariable long id, @AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        service.reject(id, me, request);
    }

    // ---- accounts
    @GetMapping("/users")
    public PageResult<UserRow> users(@RequestParam(required = false) String role,
                                     @RequestParam(required = false) String q,
                                     @RequestParam(defaultValue = "0") int page,
                                     @RequestParam(defaultValue = "20") int size) {
        return service.users(role, q, page, size);
    }

    @PatchMapping("/users/{id}/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setActive(@PathVariable long id, @Valid @RequestBody ActiveRequest body,
                          @AuthenticationPrincipal AppUserPrincipal me, HttpServletRequest request) {
        service.setActive(id, body.active(), me, request);
    }
}
