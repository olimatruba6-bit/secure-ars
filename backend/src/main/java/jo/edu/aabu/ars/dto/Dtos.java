package jo.edu.aabu.ars.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Request/response shapes. Request records carry the validation rules (FR08, SR06). */
public final class Dtos {
    private Dtos() {}

    // ---- auth ----
    public record LoginRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank @Size(max = 128) String password) {}

    public record MeResponse(long userId, String username, String role, Long studentId, Long lecturerId) {}

    // ---- student ----
    public record StudentProfile(long studentId, String fullName, String nationalId, LocalDate dob, String phone) {}

    public record EnrollmentView(long enrollmentId, String courseCode, String courseTitle, int creditHours,
                                 String term, int sectionNo, String status, BigDecimal grade) {}

    // ---- lecturer ----
    public record LecturerOffering(long offeringId, String courseCode, String courseTitle, String term,
                                   int sectionNo, String status, int enrolled, int graded) {}

    public record OfferingStudent(long enrollmentId, long studentId, String fullName, BigDecimal grade) {}

    public record GradeEntryRequest(
            @NotNull Long enrollmentId,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal grade) {}

    // ---- registrar ----
    public record StudentRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Pattern(regexp = "^[0-9]{10}$") String nationalId,
            @NotNull @Past LocalDate dob,
            @Pattern(regexp = "^07[0-9]{8}$") String phone) {}

    public record CourseRequest(
            @NotBlank @Size(max = 12) @Pattern(regexp = "^[A-Za-z0-9]+$") String code,
            @NotBlank @Size(max = 120) String title,
            @Min(1) @Max(6) int creditHours) {}

    public record CourseRow(long courseId, String code, String title, int creditHours) {}

    public record LecturerRow(long lecturerId, String fullName, String department) {}

    public record OfferingRequest(
            @NotNull Long courseId,
            @NotNull Long lecturerId,
            @NotBlank @Pattern(regexp = "^[0-9]{4}-[1-3]$") String term,
            @NotNull @Min(1) @Max(99) Integer sectionNo) {}

    public record OfferingRow(long offeringId, long courseId, String courseCode, String courseTitle,
                              long lecturerId, String lecturerName, String term, int sectionNo, String status) {}

    public record EnrollmentRequest(@NotNull Long studentId, @NotNull Long offeringId) {}

    public record GradeChangeCreate(
            @NotNull Long enrollmentId,
            @NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal proposedGrade,
            @NotBlank @Size(min = 5, max = 400) String reason) {}

    public record GradeChangeRow(long requestId, long enrollmentId, String studentName, String courseCode,
                                 BigDecimal currentGrade, BigDecimal proposedGrade, String reason,
                                 String requestedBy, String reviewedBy, String status,
                                 LocalDateTime requestedAt, LocalDateTime reviewedAt) {}

    public record UserRow(long userId, String username, String role, boolean active,
                          int failedAttempts, LocalDateTime lockedUntil) {}

    public record ActiveRequest(@NotNull Boolean active) {}

    // ---- auditor ----
    public record SecurityEventRow(long eventId, String actor, String eventType, String outcome,
                                   LocalDateTime eventTime, String sourceIp, String details) {}

    public record GradeAuditRow(long eventId, long enrollmentId, BigDecimal oldGrade, BigDecimal newGrade,
                                String actor, LocalDateTime eventTime, String reason) {}

    // ---- paging ----
    public record PageResult<T>(List<T> items, int page, int size, long total) {}
}
