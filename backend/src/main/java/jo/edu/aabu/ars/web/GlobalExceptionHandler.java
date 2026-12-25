package jo.edu.aabu.ars.web;

import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** FR09: clients only ever see generic messages. Details (ORA- codes, SQL) go to the server log with a correlation id. */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static ResponseEntity<Map<String, Object>> body(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, Object>> api(ApiException e) {
        return body(e.getStatus(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e) {
        List<String> fields = e.getBindingResult().getFieldErrors().stream().map(f -> f.getField()).distinct().toList();
        return ResponseEntity.badRequest().body(Map.of("error", "Invalid input", "fields", fields));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            ConstraintViolationException.class, MissingServletRequestParameterException.class})
    ResponseEntity<Map<String, Object>> badRequest(Exception e) {
        return body(HttpStatus.BAD_REQUEST, "Invalid request");
    }

    /** Errors raised by ARS_API itself: -20010 = not authorised, -20011..-20019 = not allowed in the current state. */
    @ExceptionHandler(UncategorizedSQLException.class)
    ResponseEntity<Map<String, Object>> apiError(UncategorizedSQLException e) {
        int code = e.getSQLException() == null ? 0 : e.getSQLException().getErrorCode();
        if (code == 20010) return body(HttpStatus.FORBIDDEN, "Access denied");
        if (code >= 20011 && code <= 20019) return body(HttpStatus.CONFLICT, "The operation is not allowed in the current state");
        return unexpected(e);
    }

    @ExceptionHandler(DuplicateKeyException.class)
    ResponseEntity<Map<String, Object>> duplicate(DuplicateKeyException e) {
        LOG.warn("Duplicate key: {}", e.getMostSpecificCause().getMessage());
        return body(HttpStatus.CONFLICT, "A record with the same unique value already exists");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, Object>> integrity(DataIntegrityViolationException e) {
        LOG.warn("Data rule violated: {}", e.getMostSpecificCause().getMessage());
        return body(HttpStatus.CONFLICT, "The operation violates a data rule");
    }

    /** 404 / 405 / 415 raised by Spring MVC itself. */
    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Map<String, Object>> methodNotAllowed(Exception e) {
        return body(((ErrorResponse) e).getStatusCode(), "Request not supported");
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    ResponseEntity<Map<String, Object>> notFound(Exception e) {
        return body(HttpStatus.NOT_FOUND, "Not found");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception e) {
        String id = UUID.randomUUID().toString().substring(0, 8);
        LOG.error("Unexpected error [{}]", id, e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Unexpected server error", "reference", id));
    }
}
