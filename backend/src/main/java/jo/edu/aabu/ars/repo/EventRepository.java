package jo.edu.aabu.ars.repo;

import java.util.ArrayList;
import java.util.List;
import jo.edu.aabu.ars.dto.Dtos.GradeAuditRow;
import jo.edu.aabu.ars.dto.Dtos.SecurityEventRow;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** M3: writes go through ARS_API.LOG_EVENT; reads through V_SECURITY_EVENTS / V_GRADE_AUDIT (VPD: auditor only). */
@Repository
public class EventRepository {
    private final JdbcTemplate jdbc;
    private final ApiCaller api;

    public EventRepository(JdbcTemplate jdbc, ApiCaller api) {
        this.jdbc = jdbc;
        this.api = api;
    }

    public void insert(String actor, String type, String outcome, String ip, String details) {
        api.callVoid("log_event", Db.trunc(actor, 100), type, outcome, Db.trunc(ip, 45), Db.trunc(details, 200));
    }

    private static String where(String type, String outcome, String actor, List<Object> args) {
        List<String> parts = new ArrayList<>();
        if (type != null) { parts.add("event_type = ?"); args.add(type); }
        if (outcome != null) { parts.add("outcome = ?"); args.add(outcome); }
        if (actor != null && !actor.isBlank()) { parts.add("actor = ?"); args.add(actor.trim()); }
        return parts.isEmpty() ? "" : " WHERE " + String.join(" AND ", parts);
    }

    public long countEvents(String type, String outcome, String actor) {
        List<Object> args = new ArrayList<>();
        String where = where(type, outcome, actor, args);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM v_security_events" + where, Long.class, args.toArray());
        return n == null ? 0 : n;
    }

    public List<SecurityEventRow> events(String type, String outcome, String actor, int offset, int size) {
        List<Object> args = new ArrayList<>();
        String where = where(type, outcome, actor, args);
        args.add(offset);
        args.add(size);
        return jdbc.query("SELECT event_id, actor, event_type, outcome, event_time, source_ip, details "
                        + "FROM v_security_events" + where
                        + " ORDER BY event_time DESC, event_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                (rs, n) -> new SecurityEventRow(rs.getLong("event_id"), rs.getString("actor"),
                        rs.getString("event_type"), rs.getString("outcome"), Db.ldt(rs, "event_time"),
                        rs.getString("source_ip"), rs.getString("details")),
                args.toArray());
    }

    public long countGradeAudit() {
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM v_grade_audit", Long.class);
        return n == null ? 0 : n;
    }

    public List<GradeAuditRow> gradeAudit(int offset, int size) {
        return jdbc.query("SELECT event_id, enrollment_id, old_grade, new_grade, actor, event_time, reason "
                        + "FROM v_grade_audit ORDER BY event_time DESC, event_id DESC OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                (rs, n) -> new GradeAuditRow(rs.getLong("event_id"), rs.getLong("enrollment_id"),
                        rs.getBigDecimal("old_grade"), rs.getBigDecimal("new_grade"), rs.getString("actor"),
                        Db.ldt(rs, "event_time"), rs.getString("reason")),
                offset, size);
    }
}
