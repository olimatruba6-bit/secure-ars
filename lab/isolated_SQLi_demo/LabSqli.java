import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * SQL-injection LAB (SR05, test T7). Runs ONLY against the separate LAB_DEMO schema.
 * Part 1: a deliberately vulnerable search (string concatenation) attacked in-band and blind.
 * Part 2: the SAME payloads against the fixed search (bind variable) - they find nothing.
 *
 * Run:  set LAB_PASSWORD=...   then   java -cp <ojdbc11.jar> LabSqli.java
 */
public class LabSqli {
    static final String SEARCH_VULNERABLE = "SELECT id, full_name, national_id FROM lab_students WHERE full_name LIKE '%";
    static final String SEARCH_FIXED = "SELECT id, full_name, national_id FROM lab_students WHERE full_name LIKE ?";

    public static void main(String[] args) throws Exception {
        String pwd = System.getenv("LAB_PASSWORD");
        if (pwd == null || pwd.isBlank()) { System.err.println("Set LAB_PASSWORD first."); return; }
        String host = System.getenv().getOrDefault("COMPUTERNAME", "localhost");
        String url = System.getenv().getOrDefault("LAB_URL", "jdbc:oracle:thin:@//" + host + ":1521/FREEPDB1");

        String[][] payloads = {
            {"normal search",            "Omar"},
            {"in-band: tautology (always true)", "zzz' OR 1=1 --"},
            {"in-band: UNION (steals the other table)", "zzz' UNION SELECT 0, username, password_hash FROM lab_users --"},
        };

        try (Connection c = DriverManager.getConnection(url, "LAB_DEMO", pwd)) {
            System.out.println("=== PART 1: VULNERABLE search (string concatenation) ===");
            for (String[] p : payloads) vulnerable(c, p[0], p[1]);
            blind(c, true);

            System.out.println();
            System.out.println("=== PART 2: FIXED search (PreparedStatement with a bind variable) ===");
            for (String[] p : payloads) fixed(c, p[0], p[1]);
            blind(c, false);

            System.out.println();
            System.out.println("Conclusion: with concatenation the payloads read data they should never reach; with a bind variable");
            System.out.println("the same payloads are plain text and match nothing.");
        }
    }

    static void vulnerable(Connection c, String label, String term) {
        String sql = SEARCH_VULNERABLE + term + "%'";
        System.out.println();
        System.out.println("[" + label + "]");
        System.out.println("  payload  : " + term);
        System.out.println("  SQL sent : " + sql);
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            print(rs);
        } catch (SQLException e) {
            System.out.println("  result   : SQL error: " + firstLine(e.getMessage()));
        }
    }

    static void fixed(Connection c, String label, String term) {
        System.out.println();
        System.out.println("[" + label + "]");
        System.out.println("  payload  : " + term);
        System.out.println("  SQL sent : " + SEARCH_FIXED + "   (bind value is the payload as plain text)");
        try (PreparedStatement ps = c.prepareStatement(SEARCH_FIXED)) {
            ps.setString(1, "%" + term + "%");
            try (ResultSet rs = ps.executeQuery()) { print(rs); }
        } catch (SQLException e) {
            System.out.println("  result   : SQL error: " + firstLine(e.getMessage()));
        }
    }

    /** Blind (boolean) injection: no data is shown, but "rows returned or not" leaks the first characters of a hash. */
    static void blind(Connection c, boolean vulnerableMode) {
        System.out.println();
        System.out.println("[blind: guess the first 3 characters of the admin hash, one character at a time]");
        StringBuilder found = new StringBuilder();
        String alphabet = "0123456789abcdef";
        for (int pos = 1; pos <= 3; pos++) {
            char hit = '?';
            for (char ch : alphabet.toCharArray()) {
                String term = "zzz' OR (SELECT COUNT(*) FROM lab_users WHERE username='admin' AND SUBSTR(password_hash,"
                        + pos + ",1)='" + ch + "')>0 --";
                if (countRows(c, term, vulnerableMode) > 0) { hit = ch; break; }
            }
            found.append(hit);
        }
        System.out.println("  recovered prefix: " + found + (vulnerableMode ? "   <-- leaked without ever seeing the data" : "   (nothing leaked)"));
    }

    static int countRows(Connection c, String term, boolean vulnerableMode) {
        try {
            if (vulnerableMode) {
                try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(SEARCH_VULNERABLE + term + "%'")) {
                    int n = 0; while (rs.next()) n++; return n;
                }
            }
            try (PreparedStatement ps = c.prepareStatement(SEARCH_FIXED)) {
                ps.setString(1, "%" + term + "%");
                try (ResultSet rs = ps.executeQuery()) { int n = 0; while (rs.next()) n++; return n; }
            }
        } catch (SQLException e) { return 0; }
    }

    static void print(ResultSet rs) throws SQLException {
        List<String> rows = new ArrayList<>();
        while (rs.next()) rows.add(rs.getString(1) + " | " + rs.getString(2) + " | " + rs.getString(3));
        System.out.println("  result   : " + rows.size() + " row(s)");
        for (String r : rows) System.out.println("             " + r);
    }

    static String firstLine(String s) { return s == null ? "" : s.split("\n")[0]; }
}
