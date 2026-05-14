package com.quickbite.auth.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class GlobalExceptionHandlerTest {

    @Test
    void runtimeExceptionReturnsBadRequestBody() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        var response = handler.handleRuntimeException(new RuntimeException("bad input"));

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(400, response.getBody().get("status"));
        assertEquals("bad input", response.getBody().get("message"));
    }
}
