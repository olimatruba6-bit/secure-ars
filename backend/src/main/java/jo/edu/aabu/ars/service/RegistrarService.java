package jo.edu.aabu.ars.service;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import jo.edu.aabu.ars.dto.Dtos.*;
import jo.edu.aabu.ars.repo.AcademicRepository;
import jo.edu.aabu.ars.repo.AcademicRepository.GradeContext;
import jo.edu.aabu.ars.repo.AcademicRepository.PendingRequest;
import jo.edu.aabu.ars.repo.UserRepository;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrarService {
    // allow-lists for dynamic ORDER BY (SR06): client key -> SQL column
    private static final Map<String, String> STUDENT_SORT =
            Map.of("id", "student_id", "name", "full_name", "dob", "dob");
    private static final Map<String, String> COURSE_SORT =
            Map.of("id", "course_id", "code", "code", "title", "title", "credits", "credit_hours");
    private static final Set<String> OFFERING_STATUS = Set.of("OPEN", "SUBMITTED", "PUBLISHED");
    private static final Set<String> REQUEST_STATUS = Set.of("PENDING", "APPROVED", "REJECTED");
    private static final Set<String> ROLES = Set.of("STUDENT", "LECTURER", "REGISTRAR", "AUDITOR");

    private final AcademicRepository repo;
    private final UserRepository users;
    private final SecurityEventService events;

    public RegistrarService(AcademicRepository repo, UserRepository users, SecurityEventService events) {
        this.repo = repo;
        this.users = users;
        this.events = events;
    }

    // ---------------------------------------------------------------- students
    public PageResult<StudentProfile> students(String q, String sort, String dir, int page, int size) {
        String col = Paging.column(STUDENT_SORT, sort, "id");
        String d = Paging.direction(dir);
        int s = Paging.size(size);
        return new PageResult<>(repo.students(q, col, d, Paging.offset(page, s), s),
                Paging.page(page), s, repo.countStudents(q));
    }

    public void createStudent(StudentRequest r) { repo.insertStudent(r); }

    public void updateStudent(long id, StudentRequest r) {
        if (repo.updateStudent(id, r) == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Not found");
    }

    // ---------------------------------------------------------------- courses
    public PageResult<CourseRow> courses(String q, String sort, String dir, int page, int size) {
        String col = Paging.column(COURSE_SORT, sort, "code");
        String d = Paging.direction(dir);
        int s = Paging.size(size);
        return new PageResult<>(repo.courses(q, col, d, Paging.offset(page, s), s),
                Paging.page(page), s, repo.countCourses(q));
    }

    public void createCourse(CourseRequest r) { repo.insertCourse(r); }

    public void updateCourse(long id, CourseRequest r) {
        if (repo.updateCourse(id, r) == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Not found");
    }

    // ---------------------------------------------------------------- lecturers / offerings / enrollments
    public List<LecturerRow> lecturers() { return repo.lecturers(); }

    public List<OfferingRow> offerings(String status, String term) {
        return repo.offerings(Paging.oneOf(OFFERING_STATUS, status, "status"), term);
    }

    public void createOffering(OfferingRequest r) { repo.insertOffering(r); }

    public void updateOffering(long id, OfferingRequest r) {
        if (repo.updateOpenOffering(id, r) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Section not found or not OPEN");
        }
    }

    @Transactional
    public void publishOffering(long id, AppUserPrincipal me, HttpServletRequest request) {
        if (repo.changeStatus(id, "SUBMITTED", "PUBLISHED") == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Only a SUBMITTED section can be published");
        }
        events.log(me.getUsername(), "GRADE_CHANGE", "SUCCESS", request.getRemoteAddr(), "offering " + id + " published");
    }

    public List<OfferingStudent> offeringStudents(long offeringId) { return repo.offeringStudents(offeringId); }

    public void enroll(EnrollmentRequest r) {
        if (repo.enrollIfOpen(r.studentId(), r.offeringId()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Section not found or not OPEN");
        }
    }

    // ---------------------------------------------------------------- grade-change workflow (FR06, BR07)
    @Transactional
    public void requestGradeChange(GradeChangeCreate r, AppUserPrincipal me, HttpServletRequest request) {
        GradeContext ctx = repo.gradeContext(r.enrollmentId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Enrollment not found"));
        if ("OPEN".equals(ctx.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "Section is still OPEN: the lecturer enters grades directly");
        }
        if (ctx.grade() != null && ctx.grade().compareTo(r.proposedGrade()) == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Proposed grade equals the current grade");
        }
        if (repo.pendingRequestExists(r.enrollmentId())) {
            throw new ApiException(HttpStatus.CONFLICT, "A pending request already exists for this enrollment");
        }
        repo.insertGradeChange(r.enrollmentId(), r.proposedGrade(), r.reason(), me.getUserId());
        events.log(me.getUsername(), "GRADE_CHANGE", "SUCCESS", request.getRemoteAddr(),
                "grade change requested for enrollment " + r.enrollmentId());
    }

    public List<GradeChangeRow> gradeChanges(String status) {
        return repo.gradeChanges(Paging.oneOf(REQUEST_STATUS, status, "status"));
    }

    @Transactional
    public void approve(long requestId, AppUserPrincipal me, HttpServletRequest request) {
        PendingRequest pr = loadPendingForReview(requestId, me, request);
        GradeContext ctx = repo.gradeContext(pr.enrollmentId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Enrollment not found"));
        if ("OPEN".equals(ctx.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "Section is OPEN: the request is no longer applicable");
        }
        if (repo.markReviewed(requestId, "APPROVED", me.getUserId()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Request is no longer pending");
        }
        // the audit trigger records actor, old/new value, time and this reason
        repo.applyApprovedGrade(pr.enrollmentId(), pr.proposedGrade(), pr.reason() + " (request #" + requestId + ")");
        events.log(me.getUsername(), "GRADE_CHANGE", "SUCCESS", request.getRemoteAddr(),
                "request #" + requestId + " approved");
    }

    @Transactional
    public void reject(long requestId, AppUserPrincipal me, HttpServletRequest request) {
        loadPendingForReview(requestId, me, request);
        if (repo.markReviewed(requestId, "REJECTED", me.getUserId()) == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Request is no longer pending");
        }
        events.log(me.getUsername(), "GRADE_CHANGE", "SUCCESS", request.getRemoteAddr(),
                "request #" + requestId + " rejected");
    }

    private PendingRequest loadPendingForReview(long requestId, AppUserPrincipal me, HttpServletRequest request) {
        PendingRequest pr = repo.findRequest(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Request not found"));
        if (!"PENDING".equals(pr.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "Request is no longer pending");
        }
        if (pr.requestedBy() == me.getUserId()) {
            events.log(me.getUsername(), "ACCESS_DENIED", "DENIED", request.getRemoteAddr(),
                    "self-review of grade-change request #" + requestId);
            throw new ApiException(HttpStatus.FORBIDDEN, "A different registrar must review this request");
        }
        return pr;
    }

    // ---------------------------------------------------------------- accounts
    public PageResult<UserRow> users(String role, String q, int page, int size) {
        String r = Paging.oneOf(ROLES, role, "role");
        int s = Paging.size(size);
        return new PageResult<>(users.list(r, q, Paging.offset(page, s), s), Paging.page(page), s, users.count(r, q));
    }

    public void setActive(long userId, boolean active, AppUserPrincipal me, HttpServletRequest request) {
        if (userId == me.getUserId()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You cannot change your own account status");
        }
        if (users.setActive(userId, active) == 0) throw new ApiException(HttpStatus.NOT_FOUND, "Not found");
        events.log(me.getUsername(), "ACCOUNT_STATUS", "SUCCESS", request.getRemoteAddr(),
                "user " + userId + (active ? " enabled" : " disabled"));
    }
}
