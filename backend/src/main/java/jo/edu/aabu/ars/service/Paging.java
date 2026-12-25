package jo.edu.aabu.ars.service;

import java.util.Map;
import java.util.Set;
import jo.edu.aabu.ars.web.ApiException;
import org.springframework.http.HttpStatus;

/** Input protection for paging, sorting and filter values (FR08, SR06). */
final class Paging {
    private Paging() {}

    static final int MAX_SIZE = 50;

    static int size(int size) { return Math.min(Math.max(size, 1), MAX_SIZE); }
    static int page(int page) { return Math.max(page, 0); }
    static int offset(int page, int size) { return page(page) * size(size); }

    /** Returns the SQL column for a client-supplied sort key, only if it is in the allow-list. */
    static String column(Map<String, String> allowList, String key, String defaultKey) {
        String k = (key == null || key.isBlank()) ? defaultKey : key;
        String col = allowList.get(k);
        if (col == null) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid sort field");
        return col;
    }

    static String direction(String dir) {
        if (dir == null || dir.isBlank() || dir.equalsIgnoreCase("asc")) return "ASC";
        if (dir.equalsIgnoreCase("desc")) return "DESC";
        throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid sort direction");
    }

    static String oneOf(Set<String> allowed, String value, String what) {
        if (value == null || value.isBlank()) return null;
        String v = value.trim().toUpperCase(java.util.Locale.ROOT);
        if (!allowed.contains(v)) throw new ApiException(HttpStatus.BAD_REQUEST, "Invalid " + what);
        return v;
    }
}
