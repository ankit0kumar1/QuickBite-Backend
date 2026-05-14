// exception/GlobalExceptionHandler.java
package com.quickbite.cart.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handle(
            RuntimeException ex) {

        HttpStatus status = ex.getMessage()
            .startsWith("DIFFERENT_RESTAURANT")
                ? HttpStatus.CONFLICT
                : HttpStatus.BAD_REQUEST;

        return ResponseEntity.status(status)
            .body(Map.of(
                "timestamp", LocalDateTime.now().toString(),
                "status",    status.value(),
                "message",   ex.getMessage()
            ));
    }
}