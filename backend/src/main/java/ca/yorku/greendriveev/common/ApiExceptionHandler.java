package ca.yorku.greendriveev.common;

import ca.yorku.greendriveev.admin.exception.InvalidReportRequestException;
import ca.yorku.greendriveev.catalog.exception.InvalidCatalogQueryException;
import ca.yorku.greendriveev.catalog.exception.VehicleNotFoundException;
import ca.yorku.greendriveev.identity.exception.EmailAlreadyExistsException;
import ca.yorku.greendriveev.identity.exception.InvalidCredentialsException;
import ca.yorku.greendriveev.chat.service.ChatUnavailableException;
import ca.yorku.greendriveev.testdrive.exception.TestDriveSlotTakenException;
import ca.yorku.greendriveev.appraisal.exception.EstimateUnavailableException;
import ca.yorku.greendriveev.appraisal.exception.AppraisalNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Standard error JSON for the identity and catalog modules only
 * (timestamp, status, error, message, path). The older controllers keep their own format.
 */
@RestControllerAdvice(basePackages = {
        "ca.yorku.greendriveev.identity",
        "ca.yorku.greendriveev.catalog",
        "ca.yorku.greendriveev.chat",
        "ca.yorku.greendriveev.recommendation",
        "ca.yorku.greendriveev.testdrive",
        "ca.yorku.greendriveev.appraisal",
        "ca.yorku.greendriveev.loan",
        "ca.yorku.greendriveev.admin",
        "ca.yorku.greendriveev.analytics"})
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> validation(
            MethodArgumentNotValidException ex, HttpServletRequest req) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return body(HttpStatus.BAD_REQUEST, message.isEmpty() ? "Validation failed" : message, req);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> badRequest(Exception ex, HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, "Malformed request.", req);
    }

    @ExceptionHandler(EmailAlreadyExistsException.class)
    public ResponseEntity<Map<String, Object>> conflict(
            EmailAlreadyExistsException ex, HttpServletRequest req) {
        return body(HttpStatus.CONFLICT, ex.getMessage(), req);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<Map<String, Object>> unauthorized(
            InvalidCredentialsException ex, HttpServletRequest req) {
        return body(HttpStatus.UNAUTHORIZED, ex.getMessage(), req);
    }

    @ExceptionHandler(VehicleNotFoundException.class)
    public ResponseEntity<Map<String, Object>> notFound(
            VehicleNotFoundException ex, HttpServletRequest req) {
        return body(HttpStatus.NOT_FOUND, ex.getMessage(), req);
    }

    @ExceptionHandler(AppraisalNotFoundException.class)
    public ResponseEntity<Map<String, Object>> appraisalNotFound(
            AppraisalNotFoundException ex, HttpServletRequest req) {
        return body(HttpStatus.NOT_FOUND, ex.getMessage(), req);
    }

    @ExceptionHandler(InvalidCatalogQueryException.class)
    public ResponseEntity<Map<String, Object>> invalidCatalogQuery(
            InvalidCatalogQueryException ex,
            HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, ex.getMessage(), req);
    }

    @ExceptionHandler(ChatUnavailableException.class)
    public ResponseEntity<Map<String, Object>> chatUnavailable(
            ChatUnavailableException ex, HttpServletRequest req) {
        return body(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), req);
    }       

    @ExceptionHandler(TestDriveSlotTakenException.class)
    public ResponseEntity<Map<String, Object>> testDriveSlotTaken(
            TestDriveSlotTakenException ex, HttpServletRequest req) {
        return body(HttpStatus.CONFLICT, ex.getMessage(), req);
    }
    
    @ExceptionHandler(EstimateUnavailableException.class)
    public ResponseEntity<Map<String, Object>> estimateUnavailable(
            EstimateUnavailableException ex, HttpServletRequest req) {
        return body(HttpStatus.UNPROCESSABLE_CONTENT, ex.getMessage(), req);
    }

    @ExceptionHandler(InvalidReportRequestException.class)
    public ResponseEntity<Map<String, Object>> invalidReportRequest(
            InvalidReportRequestException ex, HttpServletRequest req) {
        return body(HttpStatus.BAD_REQUEST, ex.getMessage(), req);
    }

    private ResponseEntity<Map<String, Object>> body(
            HttpStatus status, String message, HttpServletRequest req) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("timestamp", Instant.now().toString());
        m.put("status", status.value());
        m.put("error", status.getReasonPhrase());
        m.put("message", message);
        m.put("path", req.getRequestURI());
        return ResponseEntity.status(status).body(m);
    }
}
