package com.quickbite.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.security.Key;
import java.util.List;
import java.util.Set;

@Component
public class JwtAuthFilter
        implements GlobalFilter, Ordered {

    @Value("${jwt.secret}")
    private String secret;

    // ── Public routes — no JWT needed ─────────────────
    private static final List<String> PUBLIC_ROUTES = List.of(
        "/api/v1/auth/register",
        "/api/v1/auth/login",
        "/api/v1/auth/forgot-password",
        "/api/v1/auth/reset-password",
        "/api/v1/auth/oauth2/callback"  // OAuth2 social login
    );

    // ── Prefixes for routes that don't need exact match ──
    private static final List<String> PUBLIC_PREFIXES = List.of(
        "/api/v1/auth/forgot-password",
        "/api/v1/auth/reset-password",
        "/oauth2/",
        "/login/oauth2/",
        "/swagger-ui",
        "/v3/api-docs",
        "/webjars/"
    );

    // ── Public GET routes — no JWT needed ─────────────
    private static final List<String> PUBLIC_GET_PREFIXES = List.of(
        "/api/v1/restaurants",
        "/api/v1/menu",
        "/api/v1/reviews/restaurant",  // ← anyone can read reviews
        "/api/v1/reviews/avg"          // ← anyone can see ratings
    );

    // ── Authenticated GET sub-paths that must NOT be
    //    treated as public even though they start with
    //    a public prefix ────────────────────────────────
    private static final List<String> AUTHENTICATED_GET_PATHS = List.of(
        "/api/v1/restaurants/my",
        "/api/v1/restaurants/pending"
    );

    private static final Set<String> ALL_ROLES = Set.of(
        "CUSTOMER", "OWNER", "ADMIN", "AGENT"
    );

    private static final List<RoleRule> ROLE_RULES = List.of(
        RoleRule.prefix(null, "/api/v1/auth/admin", "ADMIN"),

        RoleRule.exact(HttpMethod.GET, "/api/v1/restaurants/my", "OWNER"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/restaurants/pending", "ADMIN"),
        RoleRule.exact(HttpMethod.POST, "/api/v1/restaurants", "OWNER"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/restaurants/[^/]+/approve$", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/restaurants/[^/]+/toggle$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/restaurants/[^/]+/rating$", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/restaurants/[^/]+$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.DELETE, "^/api/v1/restaurants/[^/]+$", "ADMIN"),
        RoleRule.regex(HttpMethod.GET, "^/api/v1/restaurants/[^/]+/analytics$", "OWNER", "ADMIN"),

        RoleRule.methodsPrefix(Set.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.DELETE),
            "/api/v1/menu", "OWNER", "ADMIN"),

        RoleRule.prefix(null, "/api/v1/cart", "CUSTOMER"),

        RoleRule.exact(HttpMethod.POST, "/api/v1/orders", "CUSTOMER"),
        RoleRule.prefix(null, "/api/v1/orders/admin", "ADMIN"),
        RoleRule.prefix(null, "/api/v1/orders/my", "CUSTOMER"),
        RoleRule.regex(HttpMethod.GET, "^/api/v1/orders/restaurant/[^/]+$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.GET, "^/api/v1/orders/count/[^/]+$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/orders/[^/]+/delivery-agent/[^/]+$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/orders/[^/]+/status$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/orders/[^/]+/cancel$", "CUSTOMER", "ADMIN"),
        RoleRule.regex(HttpMethod.POST, "^/api/v1/orders/[^/]+/reorder$", "CUSTOMER"),

        RoleRule.exact(HttpMethod.POST, "/api/v1/reviews", "CUSTOMER"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/reviews/my", "CUSTOMER"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/reviews/all", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/reviews/[^/]+/verify$", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/reviews/[^/]+$", "CUSTOMER"),
        RoleRule.regex(HttpMethod.DELETE, "^/api/v1/reviews/[^/]+$", "ADMIN"),

        RoleRule.exact(HttpMethod.POST, "/api/v1/notifications/send", "ADMIN"),
        RoleRule.exact(HttpMethod.POST, "/api/v1/notifications/bulk", "ADMIN"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/notifications/all", "ADMIN"),

        RoleRule.exact(HttpMethod.POST, "/api/v1/delivery/agents/register", "AGENT"),
        RoleRule.prefix(null, "/api/v1/delivery/agents/me", "AGENT"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/delivery/agents/available", "OWNER", "ADMIN"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/delivery/agents", "ADMIN"),
        RoleRule.regex(HttpMethod.GET, "^/api/v1/delivery/agents/[^/]+$", "OWNER", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/delivery/agents/[^/]+/(verify|reject|deactivate)$", "ADMIN"),
        RoleRule.regex(HttpMethod.DELETE, "^/api/v1/delivery/agents/[^/]+$", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/delivery/agents/[^/]+/rating$", "ADMIN"),
        RoleRule.prefix(null, "/api/v1/delivery/assignments/available", "AGENT"),
        RoleRule.prefix(null, "/api/v1/delivery/assignments/claim", "AGENT"),
        RoleRule.prefix(null, "/api/v1/delivery/assignments/assign", "OWNER", "ADMIN"),
        RoleRule.prefix(null, "/api/v1/delivery/assignments/my", "AGENT"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/delivery/assignments/[^/]+/(pickup|deliver|fail)$", "AGENT", "ADMIN"),

        RoleRule.prefix(null, "/api/v1/payments/wallet", "CUSTOMER"),
        RoleRule.exact(HttpMethod.POST, "/api/v1/payments/initiate", "CUSTOMER"),
        RoleRule.exact(HttpMethod.POST, "/api/v1/payments/verify", "CUSTOMER"),
        RoleRule.exact(HttpMethod.GET, "/api/v1/payments/my", "CUSTOMER"),
        RoleRule.exact(HttpMethod.POST, "/api/v1/payments/refund", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/payments/[^/]+/status$", "ADMIN"),
        RoleRule.regex(HttpMethod.PUT, "^/api/v1/payments/cod/[^/]+/confirm$", "AGENT", "ADMIN")
    );

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            GatewayFilterChain chain) {

        ServerHttpRequest request = exchange.getRequest();
        String path   = request.getPath().value();
        HttpMethod method = request.getMethod();

        // ── 1. Always allow OPTIONS (CORS preflight) ──
        if (HttpMethod.OPTIONS.equals(method)) {
            return chain.filter(exchange);
        }

        // ── 2. Always allow public POST routes ────────
        if (isPublicRoute(path)) {
            return chain.filter(exchange);
        }

        // ── 3. Allow public GET routes ────────────────
        if (HttpMethod.GET.equals(method)
                && isPublicGetRoute(path)) {
            return chain.filter(exchange);
        }

        // ── 4. All other routes → validate JWT ────────
        String authHeader = request.getHeaders()
            .getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null
                || !authHeader.startsWith("Bearer ")) {
            return unauthorized(exchange,
                "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(7);

        try {
            Claims claims = validateToken(token);

            // Extract user info from token
            String  email  = claims.getSubject();
            String  role   = claims.get(
                                "role", String.class);
            Integer userId = claims.get(
                                "userId", Integer.class);

            // ── 5. Forward user info as headers ───────
            if (role == null || !ALL_ROLES.contains(role)) {
                return forbidden(exchange, "Role is not allowed");
            }

            if (userId == null || email == null || email.isBlank()) {
                return unauthorized(exchange, "Invalid token claims");
            }

            if (!isRoleAllowed(method, path, role)) {
                return forbidden(exchange, "Insufficient role permissions");
            }

            ServerHttpRequest mutatedRequest = request
                .mutate()
                .headers(headers -> {
                    headers.remove("X-User-Id");
                    headers.remove("X-User-Role");
                    headers.remove("X-User-Email");
                })
                .header("X-User-Id",
                    String.valueOf(userId))
                .header("X-User-Role",  role)
                .header("X-User-Email", email)
                .build();

            return chain.filter(
                exchange.mutate()
                    .request(mutatedRequest)
                    .build()
            );

        } catch (JwtException | IllegalArgumentException e) {
            return unauthorized(exchange,
                "Invalid or expired token");
        }
    }

    @Override
    public int getOrder() {
        return -1; // run before all other filters
    }

    // ── Helpers ───────────────────────────────────────

    private boolean isPublicRoute(String path) {
        String normalizedPath = normalizePath(path);
        if (PUBLIC_ROUTES.stream().anyMatch(normalizedPath::equals)) {
            return true;
        }
        return PUBLIC_PREFIXES.stream()
            .anyMatch(prefix -> startsWithPathSegment(normalizedPath, prefix));
    }

    private boolean isPublicGetRoute(String path) {
        String normalizedPath = normalizePath(path);
        // First check if this path explicitly requires auth
        if (AUTHENTICATED_GET_PATHS.stream()
                .anyMatch(authPath -> startsWithPathSegment(normalizedPath, authPath))) {
            return false;
        }
        return PUBLIC_GET_PREFIXES.stream()
            .anyMatch(prefix -> startsWithPathSegment(normalizedPath, prefix));
    }

    private String normalizePath(String path) {
        if (path != null && path.length() > 1 && path.endsWith("/")) {
            return path.substring(0, path.length() - 1);
        }
        return path;
    }

    private boolean startsWithPathSegment(String path, String prefix) {
        String normalizedPrefix = normalizePath(prefix);
        return path.equals(normalizedPrefix) || path.startsWith(normalizedPrefix + "/");
    }

    private boolean isRoleAllowed(HttpMethod method, String path, String role) {
        String normalizedPath = normalizePath(path);
        return ROLE_RULES.stream()
            .filter(rule -> rule.matches(method, normalizedPath))
            .findFirst()
            .map(rule -> rule.allowedRoles().contains(role))
            .orElse(true);
    }

    private Claims validateToken(String token) {
        Key key = Keys.hmacShaKeyFor(secret.getBytes());
        return Jwts.parserBuilder()
                .setSigningKey(key)
                .build()
                .parseClaimsJws(token)
                .getBody();
    }

    private Mono<Void> unauthorized(
            ServerWebExchange exchange,
            String message) {
        return error(exchange, HttpStatus.UNAUTHORIZED, 401, message);
    }

    private Mono<Void> forbidden(
            ServerWebExchange exchange,
            String message) {
        return error(exchange, HttpStatus.FORBIDDEN, 403, message);
    }

    private Mono<Void> error(
            ServerWebExchange exchange,
            HttpStatus status,
            int statusCode,
            String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders()
            .add("Content-Type", "application/json");
        String body = String.format(
            "{\"status\":%d,\"message\":\"%s\"}", statusCode, message);
        return response.writeWith(
            Mono.just(response.bufferFactory()
                .wrap(body.getBytes()))
        );
    }

    private record RoleRule(
            Set<HttpMethod> methods,
            String path,
            String regex,
            Set<String> allowedRoles) {

        static RoleRule exact(HttpMethod method, String path, String... roles) {
            return new RoleRule(Set.of(method), path, null, Set.of(roles));
        }

        static RoleRule prefix(HttpMethod method, String path, String... roles) {
            return new RoleRule(method == null ? Set.of() : Set.of(method),
                normalizeRulePath(path) + "/**", null, Set.of(roles));
        }

        static RoleRule methodsPrefix(Set<HttpMethod> methods, String path, String... roles) {
            return new RoleRule(methods, normalizeRulePath(path) + "/**", null, Set.of(roles));
        }

        static RoleRule regex(HttpMethod method, String regex, String... roles) {
            return new RoleRule(Set.of(method), null, regex, Set.of(roles));
        }

        boolean matches(HttpMethod method, String normalizedPath) {
            if (!methods.isEmpty() && !methods.contains(method)) {
                return false;
            }
            if (regex != null) {
                return normalizedPath.matches(regex);
            }
            if (path.endsWith("/**")) {
                String prefix = path.substring(0, path.length() - 3);
                return normalizedPath.equals(prefix) || normalizedPath.startsWith(prefix + "/");
            }
            return normalizedPath.equals(path);
        }

        private static String normalizeRulePath(String path) {
            if (path != null && path.length() > 1 && path.endsWith("/")) {
                return path.substring(0, path.length() - 1);
            }
            return path;
        }
    }
}
