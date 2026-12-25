package jo.edu.aabu.ars.repo;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import jo.edu.aabu.ars.dto.Dtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * All academic-data SQL. Every value is a bind variable; the only text spliced into a statement is an
 * ORDER BY column/direction taken from a fixed allow-list in the service layer (SR06).
 * M3: reads use the approved views V_* (row filtering by VPD); every change is a call to the ARS_API package.
 */
@Repository
public class AcademicRepository {
    private final JdbcTemplate jdbc;
    private final ApiCaller api;

    public AcademicRepository(JdbcTemplate jdbc, ApiCaller api) {
        this.jdbc = jdbc;
        this.api = api;
    }

    public record OfferingInfo(long lecturerId, String status) {}
    public record GradeContext(String status, BigDecimal grade) {}
    public record PendingRequest(long requestId, long enrollmentId, BigDecimal proposedGrade, String reason,
                                 long requestedBy, String status) {}

    // ------------------------------------------------------------------ student (own data)
    private static final RowMapper<StudentProfile> STUDENT = (rs, n) -> new StudentProfile(
            rs.getLong("student_id"), rs.getString("full_name"), rs.getString("national_id"),
            rs.getDate("dob").toLocalDate(), rs.getString("phone"));

    public Optional<StudentProfile> findStudent(long studentId) {
        return jdbc.query("SELECT student_id, full_name, national_id, dob, phone FROM v_students WHERE student_id = ?",
                STUDENT, studentId).stream().findFirst();
    }

    private static final String ENROLLMENT_SELECT =
            "SELECT e.enrollment_id, c.code, c.title, c.credit_hours, o.term, o.section_no, o.status, "
                    + "CASE WHEN o.status = 'PUBLISHED' THEN e.grade END AS grade "
                    + "FROM v_enrollments e JOIN v_course_offerings o ON o.offering_id = e.offering_id "
                    + "JOIN v_courses c ON c.course_id = o.course_id WHERE e.student_id = ?";

    private static final RowMapper<EnrollmentView> ENROLLMENT = (rs, n) -> new EnrollmentView(
            rs.getLong("enrollment_id"), rs.getString("code"), rs.getString("title"), rs.getInt("credit_hours"),
            rs.getString("term"), rs.getInt("section_no"), rs.getString("status"), rs.getBigDecimal("grade"));

    /** Grade is returned only when the section is PUBLISHED (BR06); otherwise NULL. */
    public List<EnrollmentView> studentEnrollments(long studentId) {
        return jdbc.query(ENROLLMENT_SELECT + " ORDER BY o.term, c.code", ENROLLMENT, studentId);
    }

    public List<EnrollmentView> studentPublishedGrades(long studentId) {
        return jdbc.query(ENROLLMENT_SELECT + " AND o.status = 'PUBLISHED' ORDER BY o.term, c.code", ENROLLMENT, studentId);
    }

    // ------------------------------------------------------------------ lecturer
    public List<LecturerOffering> lecturerOfferings(long lecturerId) {
        return jdbc.query("SELECT o.offering_id, c.code, c.title, o.term, o.section_no, o.status, "
                        + "(SELECT COUNT(*) FROM v_enrollments e WHERE e.offering_id = o.offering_id) AS enrolled, "
                        + "(SELECT COUNT(*) FROM v_enrollments e WHERE e.offering_id = o.offering_id AND e.grade IS NOT NULL) AS graded "
                        + "FROM v_course_offerings o JOIN v_courses c ON c.course_id = o.course_id "
                        + "WHERE o.lecturer_id = ? ORDER BY o.term, c.code",
                (rs, n) -> new LecturerOffering(rs.getLong("offering_id"), rs.getString("code"), rs.getString("title"),
                        rs.getString("term"), rs.getInt("section_no"), rs.getString("status"),
                        rs.getInt("enrolled"), rs.getInt("graded")),
                lecturerId);
    }

    public Optional<OfferingInfo> findOffering(long offeringId) {
        return jdbc.query("SELECT lecturer_id, status FROM v_course_offerings WHERE offering_id = ?",
                (rs, n) -> new OfferingInfo(rs.getLong("lecturer_id"), rs.getString("status")),
                offeringId).stream().findFirst();
    }

    public List<OfferingStudent> offeringStudents(long offeringId) {
        return jdbc.query("SELECT e.enrollment_id, s.student_id, s.full_name, e.grade FROM v_enrollments e "
                        + "JOIN v_student_names s ON s.student_id = e.student_id WHERE e.offering_id = ? ORDER BY s.full_name, s.student_id",
                (rs, n) -> new OfferingStudent(rs.getLong("enrollment_id"), rs.getLong("student_id"),
                        rs.getString("full_name"), rs.getBigDecimal("grade")),
                offeringId);
    }

    /** Lecturer grade entry: the enrollment must belong to the given offering (IDOR guard). */
    public int updateGradeInOffering(long enrollmentId, long offeringId, BigDecimal grade) {
        return api.callInt("set_grade_lecturer", enrollmentId, offeringId, grade);
    }

    public int countUngraded(long offeringId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM v_enrollments WHERE offering_id = ? AND grade IS NULL", Integer.class, offeringId);
        return n == null ? 0 : n;
    }

    /** Forward-only status change (BR05): only moves from {@code from} to {@code to}. */
    public int changeStatus(long offeringId, String from, String to) {
        return api.callInt("change_status", offeringId, from, to);
    }

    // ------------------------------------------------------------------ registrar: students
    private static String studentWhere(String q, List<Object> args) {
        if (q == null || q.isBlank()) return "";
        args.add("%" + Db.escapeLike(q.trim().toLowerCase(java.util.Locale.ROOT)) + "%");
        return " WHERE LOWER(full_name) LIKE ? ESCAPE '\\'";
    }

    public long countStudents(String q) {
        List<Object> args = new ArrayList<>();
        String where = studentWhere(q, args);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM v_students" + where, Long.class, args.toArray());
        return n == null ? 0 : n;
    }

    /** orderColumn / orderDir are already validated against an allow-list by the caller. */
    public List<StudentProfile> students(String q, String orderColumn, String orderDir, int offset, int size) {
        List<Object> args = new ArrayList<>();
        String where = studentWhere(q, args);
        args.add(offset);
        args.add(size);
        return jdbc.query("SELECT student_id, full_name, national_id, dob, phone FROM v_students" + where
                + " ORDER BY " + orderColumn + " " + orderDir + ", student_id OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                STUDENT, args.toArray());
    }

    public void insertStudent(StudentRequest r) {
        api.callInt("create_student", r.fullName().trim(), r.nationalId(), r.dob(), r.phone());
    }

    public int updateStudent(long id, StudentRequest r) {
        return api.callInt("update_student", id, r.fullName().trim(), r.nationalId(), r.dob(), r.phone());
    }

    // ------------------------------------------------------------------ registrar: courses
    private static final RowMapper<CourseRow> COURSE = (rs, n) -> new CourseRow(
            rs.getLong("course_id"), rs.getString("code"), rs.getString("title"), rs.getInt("credit_hours"));

    private static String courseWhere(String q, List<Object> args) {
        if (q == null || q.isBlank()) return "";
        String like = "%" + Db.escapeLike(q.trim().toLowerCase(java.util.Locale.ROOT)) + "%";
        args.add(like);
        args.add(like);
        return " WHERE (LOWER(code) LIKE ? ESCAPE '\\' OR LOWER(title) LIKE ? ESCAPE '\\')";
    }

    public long countCourses(String q) {
        List<Object> args = new ArrayList<>();
        String where = courseWhere(q, args);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM v_courses" + where, Long.class, args.toArray());
        return n == null ? 0 : n;
    }

    public List<CourseRow> courses(String q, String orderColumn, String orderDir, int offset, int size) {
        List<Object> args = new ArrayList<>();
        String where = courseWhere(q, args);
        args.add(offset);
        args.add(size);
        return jdbc.query("SELECT course_id, code, title, credit_hours FROM v_courses" + where
                + " ORDER BY " + orderColumn + " " + orderDir + ", course_id OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                COURSE, args.toArray());
    }

    public void insertCourse(CourseRequest r) {
        api.callInt("create_course", r.code(), r.title(), r.creditHours());
    }

    public int updateCourse(long id, CourseRequest r) {
        return api.callInt("update_course", id, r.code(), r.title(), r.creditHours());
    }

    // ------------------------------------------------------------------ registrar: lecturers / offerings / enrollments
    public List<LecturerRow> lecturers() {
        return jdbc.query("SELECT lecturer_id, full_name, department FROM v_lecturers ORDER BY full_name",
                (rs, n) -> new LecturerRow(rs.getLong("lecturer_id"), rs.getString("full_name"), rs.getString("department")));
    }

    public List<OfferingRow> offerings(String status, String term) {
        List<Object> args = new ArrayList<>();
        List<String> parts = new ArrayList<>();
        if (status != null) { parts.add("o.status = ?"); args.add(status); }
        if (term != null && !term.isBlank()) { parts.add("o.term = ?"); args.add(term.trim()); }
        String where = parts.isEmpty() ? "" : " WHERE " + String.join(" AND ", parts);
        return jdbc.query("SELECT o.offering_id, o.course_id, c.code, c.title, o.lecturer_id, l.full_name AS lecturer_name, "
                        + "o.term, o.section_no, o.status FROM v_course_offerings o "
                        + "JOIN v_courses c ON c.course_id = o.course_id JOIN v_lecturers l ON l.lecturer_id = o.lecturer_id"
                        + where + " ORDER BY o.term DESC, c.code, o.section_no FETCH FIRST 200 ROWS ONLY",
                (rs, n) -> new OfferingRow(rs.getLong("offering_id"), rs.getLong("course_id"), rs.getString("code"),
                        rs.getString("title"), rs.getLong("lecturer_id"), rs.getString("lecturer_name"),
                        rs.getString("term"), rs.getInt("section_no"), rs.getString("status")),
                args.toArray());
    }

    public void insertOffering(OfferingRequest r) {
        api.callInt("create_offering", r.courseId(), r.lecturerId(), r.term(), r.sectionNo());
    }

    public int updateOpenOffering(long id, OfferingRequest r) {
        return api.callInt("update_open_offering", id, r.courseId(), r.lecturerId(), r.term(), r.sectionNo());
    }

    /** Enrol only into an OPEN section (single statement; 0 rows = section missing or closed). */
    public int enrollIfOpen(long studentId, long offeringId) {
        return api.callInt("enroll_if_open", studentId, offeringId);
    }

    // ------------------------------------------------------------------ registrar: grade-change workflow
    public Optional<GradeContext> gradeContext(long enrollmentId) {
        return jdbc.query("SELECT o.status, e.grade FROM v_enrollments e JOIN v_course_offerings o ON o.offering_id = e.offering_id "
                        + "WHERE e.enrollment_id = ?",
                (rs, n) -> new GradeContext(rs.getString("status"), rs.getBigDecimal("grade")),
                enrollmentId).stream().findFirst();
    }

    public boolean pendingRequestExists(long enrollmentId) {
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM v_grade_change_requests WHERE enrollment_id = ? AND status = 'PENDING'",
                Integer.class, enrollmentId);
        return n != null && n > 0;
    }

    public void insertGradeChange(long enrollmentId, BigDecimal proposed, String reason, long requestedBy) {
        // the requester is taken from the identity in the session (ARS_CTX), not from this argument
        api.callInt("create_grade_change", enrollmentId, proposed, reason.trim());
    }

    public Optional<PendingRequest> findRequest(long requestId) {
        return jdbc.query("SELECT request_id, enrollment_id, proposed_grade, reason, requested_by, status "
                        + "FROM v_grade_change_requests WHERE request_id = ?",
                (rs, n) -> new PendingRequest(rs.getLong("request_id"), rs.getLong("enrollment_id"),
                        rs.getBigDecimal("proposed_grade"), rs.getString("reason"), rs.getLong("requested_by"),
                        rs.getString("status")),
                requestId).stream().findFirst();
    }

    /** Atomic claim: only a PENDING request, and never by its own requester (four-eyes, also a CHECK in the table). */
    public int markReviewed(long requestId, String newStatus, long reviewerId) {
        // the reviewer comes from ARS_CTX; the package refuses a review by the requester (four-eyes rule)
        return api.callInt("mark_reviewed", requestId, newStatus);
    }

    /** Applies an approved change; ARS_API sets the audit context so the trigger logs actor, old/new grade and reason. */
    public int applyApprovedGrade(long enrollmentId, BigDecimal grade, String reason) {
        return api.callInt("apply_approved_grade", enrollmentId, grade, reason);
    }

    public List<GradeChangeRow> gradeChanges(String status) {
        List<Object> args = new ArrayList<>();
        String where = "";
        if (status != null) { where = " WHERE r.status = ?"; args.add(status); }
        return jdbc.query("SELECT r.request_id, r.enrollment_id, s.full_name, c.code, e.grade AS current_grade, "
                        + "r.proposed_grade, r.reason, u1.username AS requested_by, u2.username AS reviewed_by, "
                        + "r.status, r.requested_at, r.reviewed_at FROM v_grade_change_requests r "
                        + "JOIN v_enrollments e ON e.enrollment_id = r.enrollment_id "
                        + "JOIN v_student_names s ON s.student_id = e.student_id "
                        + "JOIN v_course_offerings o ON o.offering_id = e.offering_id "
                        + "JOIN v_courses c ON c.course_id = o.course_id "
                        + "JOIN v_app_users u1 ON u1.user_id = r.requested_by "
                        + "LEFT JOIN v_app_users u2 ON u2.user_id = r.reviewed_by"
                        + where + " ORDER BY r.request_id DESC FETCH FIRST 200 ROWS ONLY",
                (rs, n) -> new GradeChangeRow(rs.getLong("request_id"), rs.getLong("enrollment_id"),
                        rs.getString("full_name"), rs.getString("code"), rs.getBigDecimal("current_grade"),
                        rs.getBigDecimal("proposed_grade"), rs.getString("reason"), rs.getString("requested_by"),
                        rs.getString("reviewed_by"), rs.getString("status"),
                        Db.ldt(rs, "requested_at"), Db.ldt(rs, "reviewed_at")),
                args.toArray());
    }
}
