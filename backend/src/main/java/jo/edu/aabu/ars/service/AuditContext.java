package jo.edu.aabu.ars.service;

import java.sql.CallableStatement;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Tells the database trigger who is changing a grade and why (ars_audit_ctx package), and ALWAYS clears it
 * afterwards so a pooled connection never carries one user's identity into the next request.
 * Must be called inside a Spring transaction so all statements share one connection.
 * Trust limit: the value comes from the application, not from the database (see M3 trust-model notes).
 */
@Component
public class AuditContext {
    private final JdbcTemplate jdbc;

    public AuditContext(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void run(String actor, String reason, Runnable work) {
        set(actor, reason);
        try {
            work.run();
        } finally {
            clear();
        }
    }

    private void set(String actor, String reason) {
        jdbc.execute((ConnectionCallback<Void>) con -> {
            try (CallableStatement cs = con.prepareCall("{call ars_audit_ctx.set_context(?, ?)}")) {
                cs.setString(1, actor);
                cs.setString(2, reason);
                cs.execute();
            }
            return null;
        });
    }

    private void clear() {
        jdbc.execute((ConnectionCallback<Void>) con -> {
            try (CallableStatement cs = con.prepareCall("{call ars_audit_ctx.clear_context}")) {
                cs.execute();
            }
            return null;
        });
    }
}
