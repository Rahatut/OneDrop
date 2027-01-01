package com.LesMiserables.OneDrop.common.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.Map;

/** Every error response has the shape {"status": 400, "message": "..."}. */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Object> handleApi(ApiException ex) {
        return body(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation", ex);
        return body(HttpStatus.CONFLICT, "That record conflicts with an existing one");
    }

    // Two people changed the same rows at once; the database let only one through.
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Object> handleLock(PessimisticLockingFailureException ex) {
        log.warn("Lock failure", ex);
        return body(HttpStatus.CONFLICT, "Someone else just changed this. Please try again.");
    }

    // Internal details go to the log, never to the client.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex) {
        log.error("Unhandled error", ex);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "Something went wrong");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .orElse("Invalid request");
        return body(status, message);
    }

    // Keeps the right status for Spring MVC errors (404, 405, malformed JSON and so on).
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object ignored, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (ex instanceof MaxUploadSizeExceededException) {
            return body(status, "That file is larger than 5 MB");
        }
        HttpStatus resolved = HttpStatus.resolve(status.value());
        return body(status, resolved != null ? resolved.getReasonPhrase() : "Request failed");
    }

    private ResponseEntity<Object> body(HttpStatusCode status, String message) {
        return ResponseEntity.status(status).body(Map.of("status", status.value(), "message", message));
    }
}
