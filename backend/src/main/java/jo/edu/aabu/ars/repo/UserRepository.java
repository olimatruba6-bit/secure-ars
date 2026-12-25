package jo.edu.aabu.ars.repo;

import java.sql.CallableStatement;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import jo.edu.aabu.ars.dto.Dtos.UserRow;
import jo.edu.aabu.ars.security.AppUserPrincipal;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** M3: reads go through the approved view V_APP_USERS (registrar only); everything else through ARS_API. */
@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;
    private final ApiCaller api;

    public UserRepository(JdbcTemplate jdbc, ApiCaller api) {
        this.jdbc = jdbc;
        this.api = api;
    }

    /** Login lookup: returns the password hash, so it exists only as an ARS_API function (no view exposes the hash). */
    public Optional<AppUserPrincipal> findByUsername(String username) {
        return jdbc.execute((ConnectionCallback<Optional<AppUserPrincipal>>) con -> {
            try (CallableStatement cs = con.prepareCall("{? = call ars_api.get_login(?)}")) {
                cs.registerOutParameter(1, Types.REF_CURSOR);
                cs.setString(2, username);
                cs.execute();
                try (ResultSet rs = (ResultSet) cs.getObject(1)) {
                    if (!rs.next()) return Optional.empty();
                    Timestamp lu = rs.getTimestamp("locked_until");
                    return Optional.of(new AppUserPrincipal(rs.getLong("user_id"), rs.getString("username"),
                            rs.getString("password_hash"), rs.getString("app_role"), rs.getInt("active") == 1,
                            rs.getInt("failed_attempts"), lu == null ? null : lu.toLocalDateTime(),
                            Db.nullableLong(rs, "student_id"), Db.nullableLong(rs, "lecturer_id")));
                }
            }
        });
    }

    public boolean isActive(long userId) { return api.callInt("is_active", userId) > 0; }

    public void resetFailures(long userId) { api.callVoid("reset_failures", userId); }

    public void saveFailure(long userId, int attempts, LocalDateTime lockedUntil) {
        api.callVoid("save_failure", userId, attempts, lockedUntil == null ? null : Timestamp.valueOf(lockedUntil));
    }

    public long count(String role, String q) {
        List<Object> args = new ArrayList<>();
        String where = where(role, q, args);
        Long n = jdbc.queryForObject("SELECT COUNT(*) FROM v_app_users" + where, Long.class, args.toArray());
        return n == null ? 0 : n;
    }

    public List<UserRow> list(String role, String q, int offset, int size) {
        List<Object> args = new ArrayList<>();
        String where = where(role, q, args);
        args.add(offset);
        args.add(size);
        return jdbc.query("SELECT user_id, username, app_role, active, failed_attempts, locked_until FROM v_app_users"
                        + where + " ORDER BY username OFFSET ? ROWS FETCH NEXT ? ROWS ONLY",
                (rs, n) -> new UserRow(rs.getLong("user_id"), rs.getString("username"), rs.getString("app_role"),
                        rs.getInt("active") == 1, rs.getInt("failed_attempts"), Db.ldt(rs, "locked_until")),
                args.toArray());
    }

    private static String where(String role, String q, List<Object> args) {
        List<String> parts = new ArrayList<>();
        if (role != null) { parts.add("app_role = ?"); args.add(role); }
        if (q != null && !q.isBlank()) {
            parts.add("username LIKE ? ESCAPE '\\'");
            args.add(Db.escapeLike(q.trim().toLowerCase(java.util.Locale.ROOT)) + "%");
        }
        return parts.isEmpty() ? "" : " WHERE " + String.join(" AND ", parts);
    }

    public int setActive(long userId, boolean active) { return api.callInt("set_user_active", userId, active ? 1 : 0); }
}
