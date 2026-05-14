// service/AuthServiceImpl.java
package com.quickbite.auth.service;

import com.quickbite.auth.dto.*;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.repository.UserRepository;
import com.quickbite.auth.security.JwtUtil;
import lombok.RequiredArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final int RESET_TOKEN_EXPIRY_MINUTES = 15;
    private static final int RESET_REQUEST_COOLDOWN_SECONDS = 60;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final PasswordResetEmailService passwordResetEmailService;

    @Value("${quickbite.frontend.reset-password-url:http://localhost:3000/reset-password}")
    private String resetPasswordUrl;

    @Override
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already registered");
        }
        User user = User.builder()
                .fullName(request.getFullName())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone())
                .role(request.getRole())
                .isActive(true)
                .build();
        userRepository.save(user);
        String token = jwtUtil.generateToken(user.getEmail(), user.getRole().name(), user.getUserId());
        return AuthResponse.builder()
                .token(token)
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .role(user.getRole())
                .userId(user.getUserId())
                .message("Registration successful")
                .build();
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("Invalid email or password"));
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new RuntimeException("Invalid email or password");
        }
        if (!user.getIsActive()) {
            throw new RuntimeException("Account is suspended. Please contact support.");
        }
        String token = jwtUtil.generateToken(user.getEmail(), user.getRole().name(), user.getUserId());
        return AuthResponse.builder()
                .token(token)
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .role(user.getRole())
                .userId(user.getUserId())
                .message("Login successful")
                .build();
    }

    @Override
    public PasswordResetResponse requestPasswordReset(ForgotPasswordRequest request) {
        String genericMessage = "If an account exists for this email, a password reset link has been sent.";
        return userRepository.findByEmail(request.getEmail())
                .map(user -> {
                    if (isResetCooldownActive(user)) {
                        return PasswordResetResponse.builder()
                                .message(genericMessage)
                                .build();
                    }

                    String token = generateResetToken();
                    user.setResetPasswordToken(hashToken(token));
                    user.setResetPasswordTokenExpiresAt(LocalDateTime.now().plusMinutes(RESET_TOKEN_EXPIRY_MINUTES));
                    user.setResetPasswordRequestedAt(LocalDateTime.now());
                    userRepository.save(user);

                    String resetLink = resetPasswordUrl + "?token=" + token;
                    try {
                        passwordResetEmailService.sendPasswordResetEmail(user, resetLink);
                    } catch (IllegalStateException ex) {
                        user.setResetPasswordToken(null);
                        user.setResetPasswordTokenExpiresAt(null);
                        user.setResetPasswordRequestedAt(null);
                        userRepository.save(user);
                        throw ex;
                    }
                    return PasswordResetResponse.builder()
                            .message(genericMessage)
                            .build();
                })
                .orElseGet(() -> PasswordResetResponse.builder()
                        .message(genericMessage)
                        .build());
    }

    @Override
    public void resetPassword(ResetPasswordRequest request) {
        User user = userRepository.findByResetPasswordToken(hashToken(request.getToken()))
                .orElseThrow(() -> new RuntimeException("Invalid or expired reset link"));

        LocalDateTime expiresAt = user.getResetPasswordTokenExpiresAt();
        if (expiresAt == null || expiresAt.isBefore(LocalDateTime.now())) {
            user.setResetPasswordToken(null);
            user.setResetPasswordTokenExpiresAt(null);
            user.setResetPasswordRequestedAt(null);
            userRepository.save(user);
            throw new RuntimeException("Invalid or expired reset link");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setResetPasswordToken(null);
        user.setResetPasswordTokenExpiresAt(null);
        user.setResetPasswordRequestedAt(null);
        userRepository.save(user);
    }

    private boolean isResetCooldownActive(User user) {
        LocalDateTime requestedAt = user.getResetPasswordRequestedAt();
        return requestedAt != null
                && requestedAt.plusSeconds(RESET_REQUEST_COOLDOWN_SECONDS).isAfter(LocalDateTime.now());
    }

    private String generateResetToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    @Override
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    // ─── Profile Management ───────────────────────────────────

    @Override
    public User getProfile(Integer userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    @Override
    public User updateProfile(Integer userId, ProfileUpdateRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (request.getFullName() != null && !request.getFullName().isBlank()) {
            user.setFullName(request.getFullName());
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()) {
            user.setPhone(request.getPhone());
        }
        return userRepository.save(user);
    }

    @Override
    public void changePassword(Integer userId, PasswordChangeRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new RuntimeException("Current password is incorrect");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
    }

    // ─── Admin User Management ────────────────────────────────

    @Override
    public User suspendUser(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(false);
        return userRepository.save(user);
    }

    @Override
    public User activateUser(Integer userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setIsActive(true);
        return userRepository.save(user);
    }

    @Override
    public void deleteUser(Integer userId) {
        if (!userRepository.existsById(userId)) {
            throw new RuntimeException("User not found");
        }
        userRepository.deleteById(userId);
    }

    // ─── OAuth2 ───────────────────────────────────────────────
    // Called by the OAuth2 success handler after Google/GitHub login.
    // If user already exists, log them in; otherwise register them as CUSTOMER.
    @Override
    public AuthResponse oauthLogin(String email, String fullName, String provider) {
        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = User.builder()
                    .email(email)
                    .fullName(fullName)
                    // OAuth users have no password; use a placeholder hash
                    .passwordHash(passwordEncoder.encode("OAUTH_" + provider + "_" + email))
                    .role(User.Role.CUSTOMER)
                    .isActive(true)
                    .build();
            return userRepository.save(newUser);
        });
        if (!user.getIsActive()) {
            throw new RuntimeException("Account is suspended. Please contact support.");
        }
        String token = jwtUtil.generateToken(user.getEmail(), user.getRole().name(), user.getUserId());
        return AuthResponse.builder()
                .token(token)
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .role(user.getRole())
                .userId(user.getUserId())
                .message("OAuth login successful")
                .build();
    }
}
