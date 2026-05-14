package com.quickbite.auth.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret",
                "quickbite_test_secret_key_must_be_at_least_32_chars");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 60_000L);
    }

    @Test
    void generateTokenCanBeReadBack() {
        String token = jwtUtil.generateToken("user@example.com", "CUSTOMER", 42);

        assertTrue(jwtUtil.isTokenValid(token));
        assertEquals("user@example.com", jwtUtil.extractEmail(token));
        assertEquals("CUSTOMER", jwtUtil.extractRole(token));
        assertEquals(42, jwtUtil.extractUserId(token));
    }

    @Test
    void invalidOrExpiredTokenIsRejected() {
        assertFalse(jwtUtil.isTokenValid("not-a-jwt"));
        assertFalse(jwtUtil.isTokenValid(null));

        ReflectionTestUtils.setField(jwtUtil, "expiration", -1L);
        String expired = jwtUtil.generateToken("old@example.com", "ADMIN", 9);

        assertFalse(jwtUtil.isTokenValid(expired));
    }
}
