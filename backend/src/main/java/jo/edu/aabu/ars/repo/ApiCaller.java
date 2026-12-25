package jo.edu.aabu.ars.repo;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.Collections;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Calls the ARS_API package. The procedure name always comes from the code, never from user input;
 * every value is a bind variable.
 */
@Component
public class ApiCaller {
    private final JdbcTemplate jdbc;

    public ApiCaller(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Calls a package FUNCTION that returns a number (usually the number of rows changed). */
    public int callInt(String function, Object... args) {
        String sql = "{? = call ars_api." + function + "(" + marks(args.length) + ")}";
        Integer result = jdbc.execute((ConnectionCallback<Integer>) con -> {
            try (CallableStatement cs = con.prepareCall(sql)) {
                cs.registerOutParameter(1, Types.NUMERIC);
                bind(cs, 2, args);
                cs.execute();
                return cs.getInt(1);
            }
        });
        return result == null ? 0 : result;
    }

    /** Calls a package PROCEDURE. */
    public void callVoid(String procedure, Object... args) {
        String sql = "{call ars_api." + procedure + "(" + marks(args.length) + ")}";
        jdbc.execute((ConnectionCallback<Void>) con -> {
            try (CallableStatement cs = con.prepareCall(sql)) {
                bind(cs, 1, args);
                cs.execute();
                return null;
            }
        });
    }

    private static String marks(int n) { return String.join(", ", Collections.nCopies(n, "?")); }

    private static void bind(CallableStatement cs, int start, Object[] args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            Object a = args[i];
            int idx = start + i;
            if (a == null) cs.setNull(idx, Types.VARCHAR);
            else if (a instanceof String s) cs.setString(idx, s);
            else if (a instanceof Long l) cs.setLong(idx, l);
            else if (a instanceof Integer n) cs.setInt(idx, n);
            else if (a instanceof BigDecimal b) cs.setBigDecimal(idx, b);
            else if (a instanceof LocalDate d) cs.setDate(idx, Date.valueOf(d));
            else if (a instanceof Timestamp t) cs.setTimestamp(idx, t);
            else if (a instanceof Boolean b) cs.setInt(idx, b ? 1 : 0);
            else throw new SQLException("Unsupported parameter type: " + a.getClass().getSimpleName());
        }
    }
}
