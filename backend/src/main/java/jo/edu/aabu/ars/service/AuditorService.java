package jo.edu.aabu.ars.service;

import java.util.Set;
import jo.edu.aabu.ars.dto.Dtos.GradeAuditRow;
import jo.edu.aabu.ars.dto.Dtos.PageResult;
import jo.edu.aabu.ars.dto.Dtos.SecurityEventRow;
import jo.edu.aabu.ars.repo.EventRepository;
import org.springframework.stereotype.Service;

/** Read-only access to the logs for the Security Auditor (FR07). There is no write method here by design. */
@Service
public class AuditorService {
    private static final Set<String> TYPES =
            Set.of("LOGIN", "LOGOUT", "ACCOUNT_LOCKED", "ACCESS_DENIED", "GRADE_CHANGE", "ACCOUNT_STATUS");
    private static final Set<String> OUTCOMES = Set.of("SUCCESS", "FAILURE", "DENIED");

    private final EventRepository events;

    public AuditorService(EventRepository events) { this.events = events; }

    public PageResult<SecurityEventRow> events(String type, String outcome, String actor, int page, int size) {
        String t = Paging.oneOf(TYPES, type, "event type");
        String o = Paging.oneOf(OUTCOMES, outcome, "outcome");
        int s = Paging.size(size);
        return new PageResult<>(events.events(t, o, actor, Paging.offset(page, s), s), Paging.page(page), s,
                events.countEvents(t, o, actor));
    }

    public PageResult<GradeAuditRow> gradeAudit(int page, int size) {
        int s = Paging.size(size);
        return new PageResult<>(events.gradeAudit(Paging.offset(page, s), s), Paging.page(page), s, events.countGradeAudit());
    }
}
