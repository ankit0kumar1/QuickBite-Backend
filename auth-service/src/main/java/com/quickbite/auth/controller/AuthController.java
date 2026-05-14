// controller/AuthController.java
package com.quickbite.auth.controller;

import com.quickbite.auth.dto.*;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // ─── Public Auth ──────────────────────────────────────────

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<PasswordResetResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(authService.requestPasswordReset(request));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
    }

    /**
     * OAuth2 callback endpoint — called by frontend after Google/GitHub redirect.
     * Body: { email, fullName, provider }
     */
    @PostMapping("/oauth2/callback")
    public ResponseEntity<AuthResponse> oauthCallback(
            @RequestBody Map<String, String> body) {
        String email    = body.get("email");
        String fullName = body.get("fullName");
        String provider = body.getOrDefault("provider", "GOOGLE");
        return ResponseEntity.ok(authService.oauthLogin(email, fullName, provider));
    }

    // ─── Profile (requires X-User-Id header from gateway) ─────

    @GetMapping("/profile")
    public ResponseEntity<User> getProfile(
            @RequestHeader("X-User-Id") Integer userId) {
        return ResponseEntity.ok(authService.getProfile(userId));
    }

    @PutMapping("/profile")
    public ResponseEntity<User> updateProfile(
            @RequestHeader("X-User-Id") Integer userId,
            @Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(authService.updateProfile(userId, request));
    }

    @PutMapping("/password")
    public ResponseEntity<Map<String, String>> changePassword(
            @RequestHeader("X-User-Id") Integer userId,
            @Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(userId, request);
        return ResponseEntity.ok(Map.of("message", "Password changed successfully"));
    }

    // ─── Admin Endpoints ──────────────────────────────────────

    @GetMapping("/admin/users")
    public ResponseEntity<List<User>> getAllUsers() {
        return ResponseEntity.ok(authService.getAllUsers());
    }

    @PutMapping("/admin/users/{userId}/suspend")
    public ResponseEntity<User> suspendUser(
            @PathVariable Integer userId) {
        return ResponseEntity.ok(authService.suspendUser(userId));
    }

    @PutMapping("/admin/users/{userId}/activate")
    public ResponseEntity<User> activateUser(
            @PathVariable Integer userId) {
        return ResponseEntity.ok(authService.activateUser(userId));
    }

    @DeleteMapping("/admin/users/{userId}")
    public ResponseEntity<Map<String, String>> deleteUser(
            @PathVariable Integer userId) {
        authService.deleteUser(userId);
        return ResponseEntity.ok(Map.of("message", "User deleted successfully"));
    }
}
