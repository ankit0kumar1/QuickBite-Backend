package com.quickbite.gateway.filter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

class JwtAuthFilterTest {

    private static final String SECRET = "quickbite_super_secret_key_must_be_at_least_32_characters_long";

    private JwtAuthFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthFilter();
        ReflectionTestUtils.setField(filter, "secret", SECRET);
    }

    @Test
    void publicRouteBypassesAuthentication() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/login").build());
        AtomicBoolean chainCalled = new AtomicBoolean(false);
        GatewayFilterChain chain = e -> {
            chainCalled.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertTrue(chainCalled.get());
        assertNull(exchange.getResponse().getStatusCode());
    }

    @Test
    void publicGetRouteBypassesAuthenticationButProtectedGetDoesNot() {
        MockServerWebExchange publicExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/restaurants/10").build());
        AtomicBoolean publicCalled = new AtomicBoolean(false);

        filter.filter(publicExchange, e -> {
            publicCalled.set(true);
            return Mono.empty();
        }).block();

        assertTrue(publicCalled.get());

        MockServerWebExchange protectedExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/restaurants/my").build());
        filter.filter(protectedExchange, e -> Mono.empty()).block();

        assertEquals(HttpStatus.UNAUTHORIZED, protectedExchange.getResponse().getStatusCode());
    }

    @Test
    void missingOrInvalidAuthorizationHeaderReturnsUnauthorized() {
        MockServerWebExchange missing = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders/my").build());

        filter.filter(missing, e -> Mono.empty()).block();

        assertEquals(HttpStatus.UNAUTHORIZED, missing.getResponse().getStatusCode());

        MockServerWebExchange invalid = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer broken")
                        .build());

        filter.filter(invalid, e -> Mono.empty()).block();

        assertEquals(HttpStatus.UNAUTHORIZED, invalid.getResponse().getStatusCode());
    }

    @Test
    void validTokenAddsUserHeadersAndContinuesChain() {
        String token = token();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .build());
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();

        filter.filter(exchange, e -> {
            forwardedExchange.set(e);
            return Mono.empty();
        }).block();

        assertEquals("40", forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Id"));
        assertEquals("CUSTOMER", forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Role"));
        assertEquals("ankit@example.com", forwardedExchange.get().getRequest().getHeaders().getFirst("X-User-Email"));
    }

    @Test
    void adminEndpointRejectsAuthenticatedNonAdminRole() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/auth/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("CUSTOMER"))
                        .build());

        filter.filter(exchange, e -> Mono.empty()).block();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
    }

    @Test
    void ownerEndpointAllowsOwnerAndRejectsCustomer() {
        MockServerWebExchange allowed = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("OWNER"))
                        .build());
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.filter(allowed, e -> {
            chainCalled.set(true);
            return Mono.empty();
        }).block();

        assertTrue(chainCalled.get());

        MockServerWebExchange rejected = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/restaurants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("CUSTOMER"))
                        .build());

        filter.filter(rejected, e -> Mono.empty()).block();

        assertEquals(HttpStatus.FORBIDDEN, rejected.getResponse().getStatusCode());
    }

    @Test
    void unknownRoleIsRejectedBeforeHeadersAreForwarded() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("SUPPORT"))
                        .build());

        filter.filter(exchange, e -> Mono.empty()).block();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
    }

    @Test
    void clientSuppliedUserHeadersAreReplacedWithTokenClaims() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token("CUSTOMER"))
                        .header("X-User-Id", "999")
                        .header("X-User-Role", "ADMIN")
                        .header("X-User-Email", "spoof@example.com")
                        .build());
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();

        filter.filter(exchange, e -> {
            forwardedExchange.set(e);
            return Mono.empty();
        }).block();

        HttpHeaders headers = forwardedExchange.get().getRequest().getHeaders();
        assertEquals(List.of("40"), headers.get("X-User-Id"));
        assertEquals(List.of("CUSTOMER"), headers.get("X-User-Role"));
        assertEquals(List.of("ankit@example.com"), headers.get("X-User-Email"));
    }

    @Test
    void optionsRequestsBypassAuthenticationAndFilterRunsEarly() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.method(HttpMethod.OPTIONS, "/api/v1/orders").build());
        AtomicBoolean chainCalled = new AtomicBoolean(false);

        filter.filter(exchange, e -> {
            chainCalled.set(true);
            return Mono.empty();
        }).block();

        assertTrue(chainCalled.get());
        assertEquals(-1, filter.getOrder());
    }

    private String token() {
        return token("CUSTOMER");
    }

    private String token(String role) {
        SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .setSubject("ankit@example.com")
                .claim("role", role)
                .claim("userId", 40)
                .setIssuedAt(new Date())
                .signWith(key)
                .compact();
    }
}
