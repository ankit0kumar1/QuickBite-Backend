package com.quickbite.notification.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    // ── Validation errors (@Valid) ─────────────────────
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(
            MethodArgumentNotValidException ex) {

        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult()
                .getAllErrors()
                .forEach(error -> {
                    String field =
                        ((FieldError) error).getField();
                    String message =
                        error.getDefaultMessage();
                    errors.put(field, message);
                });

        Map<String, Object> response = new HashMap<>();
        response.put("status", 400);
        response.put("message", "Validation failed");
        response.put("errors", errors);
        response.put("timestamp",
                LocalDateTime.now().toString());

        log.warn("Validation error: {}", errors);

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }

    // ── Not found errors ───────────────────────────────
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handleRuntime(
            RuntimeException ex) {

        Map<String, Object> response = new HashMap<>();

        // Determine status based on message
        if (ex.getMessage() != null &&
                ex.getMessage().contains("not found")) {

            response.put("status", 404);
            response.put("message", ex.getMessage());
            response.put("timestamp",
                    LocalDateTime.now().toString());

            log.warn("Not found: {}", ex.getMessage());

            return ResponseEntity
                    .status(HttpStatus.NOT_FOUND)
                    .body(response);
        }

        // Generic server error
        response.put("status", 500);
        response.put("message", ex.getMessage());
        response.put("timestamp",
                LocalDateTime.now().toString());

        log.error("Server error: {}", ex.getMessage());

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(response);
    }

    // ── Missing header errors ──────────────────────────
    @ExceptionHandler(
        org.springframework.web.bind
            .MissingRequestHeaderException.class)
    public ResponseEntity<Map<String, Object>> handleMissingHeader(
            org.springframework.web.bind
                .MissingRequestHeaderException ex) {

        Map<String, Object> response = new HashMap<>();
        response.put("status", 400);
        response.put("message",
                "Missing required header: "
                + ex.getHeaderName());
        response.put("timestamp",
                LocalDateTime.now().toString());

        log.warn("Missing header: {}", ex.getHeaderName());

        return ResponseEntity
                .status(HttpStatus.BAD_REQUEST)
                .body(response);
    }
}