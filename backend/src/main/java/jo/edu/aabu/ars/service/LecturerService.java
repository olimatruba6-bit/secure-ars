package jo.edu.aabu.ars.service;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import jo.edu.aabu.ars.dto.Dtos.GradeEntryRequest;
import jo.edu.aabu.ars.dto.Dtos.LecturerOffering;
import jo.edu.aabu.ars.dto.Dtos.OfferingStudent;
import jo.edu.aabu.ars.repo.AcademicRepository;
import jo.edu.aabu.ars.repo.AcademicRepository.OfferingInfo;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import jo.edu.aabu.ars.web.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LecturerService {
    private final AcademicRepository repo;
    private final SecurityEventService events;

    public LecturerService(AcademicRepository repo, SecurityEventService events) {
        this.repo = repo;
        this.events = events;
    }

    public List<LecturerOffering> offerings(AppUserPrincipal me) {
        return repo.lecturerOfferings(me.getLecturerId());
    }

    public List<OfferingStudent> students(long offeringId, AppUserPrincipal me, HttpServletRequest request) {
        requireOwned(offeringId, me, request);
        return repo.offeringStudents(offeringId);
    }

    @Transactional
    public void enterGrade(long offeringId, GradeEntryRequest req, AppUserPrincipal me, HttpServletRequest request) {
        OfferingInfo offering = requireOwned(offeringId, me, request);
        if (!"OPEN".equals(offering.status())) {
            events.log(me.getUsername(), "ACCESS_DENIED", "DENIED", request.getRemoteAddr(),
                    "grade edit on closed offering " + offeringId + " (" + offering.status() + ")");
            throw new ApiException(HttpStatus.CONFLICT, "Grade entry is closed for this section");
        }
        int updated = repo.updateGradeInOffering(req.enrollmentId(), offeringId, req.grade());
        if (updated == 0) {
            events.log(me.getUsername(), "ACCESS_DENIED", "DENIED", request.getRemoteAddr(),
                    "enrollment " + req.enrollmentId() + " is not in offering " + offeringId);
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied");
        }
    }

    @Transactional
    public void submit(long offeringId, AppUserPrincipal me, HttpServletRequest request) {
        OfferingInfo offering = requireOwned(offeringId, me, request);
        if (!"OPEN".equals(offering.status())) {
            throw new ApiException(HttpStatus.CONFLICT, "The section is not OPEN");
        }
        if (repo.countUngraded(offeringId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "Every enrolled student must have a grade before submission");
        }
        if (repo.changeStatus(offeringId, "OPEN", "SUBMITTED") == 0) {
            throw new ApiException(HttpStatus.CONFLICT, "The section is not OPEN");
        }
        events.log(me.getUsername(), "GRADE_CHANGE", "SUCCESS", request.getRemoteAddr(),
                "offering " + offeringId + " submitted");
    }

    /** RBAC + ownership: the section must belong to the logged-in lecturer. Same answer for "missing" and "not yours". */
    private OfferingInfo requireOwned(long offeringId, AppUserPrincipal me, HttpServletRequest request) {
        OfferingInfo info = repo.findOffering(offeringId).orElse(null);
        if (info == null || me.getLecturerId() == null || info.lecturerId() != me.getLecturerId()) {
            events.log(me.getUsername(), "ACCESS_DENIED", "DENIED", request.getRemoteAddr(),
                    "offering " + offeringId + " is not owned by this lecturer");
            throw new ApiException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return info;
    }
}
