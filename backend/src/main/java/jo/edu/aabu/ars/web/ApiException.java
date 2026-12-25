package jo.edu.aabu.ars.web;

import org.springframework.http.HttpStatus;

/** Business-rule or access failure with a message that is safe to show to the client (FR09). */
public class ApiException extends RuntimeException {
    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
}
