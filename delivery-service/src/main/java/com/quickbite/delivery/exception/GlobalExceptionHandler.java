// exception/GlobalExceptionHandler.java
package com.quickbite.delivery.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handle(
            RuntimeException ex) {

        HttpStatus status = ex.getMessage()
            .contains("not found")
                ? HttpStatus.NOT_FOUND
                : HttpStatus.BAD_REQUEST;

        log.error("RuntimeException: {}", ex.getMessage());

        return ResponseEntity.status(status)
            .body(Map.of(
                "timestamp",
                    LocalDateTime.now().toString(),
                "status",  status.value(),
                "message", ex.getMessage()
            ));
    }

    @ExceptionHandler(
        MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>>
            handleValidation(
                MethodArgumentNotValidException ex) {

        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult()
            .getFieldErrors()
            .forEach(e -> errors.put(
                e.getField(),
                e.getDefaultMessage()));

        return ResponseEntity
            .status(HttpStatus.BAD_REQUEST)
            .body(Map.of(
                "timestamp",
                    LocalDateTime.now().toString(),
                "status",  400,
                "message", "Validation failed",
                "errors",  errors
            ));
    }
}