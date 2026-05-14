package com.quickbite.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.quickbite.auth.dto.ForgotPasswordRequest;
import com.quickbite.auth.dto.LoginRequest;
import com.quickbite.auth.dto.PasswordChangeRequest;
import com.quickbite.auth.dto.ProfileUpdateRequest;
import com.quickbite.auth.dto.RegisterRequest;
import com.quickbite.auth.dto.ResetPasswordRequest;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.repository.UserRepository;
import com.quickbite.auth.security.JwtUtil;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @Mock
    private PasswordResetEmailService passwordResetEmailService;

    @InjectMocks
    private AuthServiceImpl service;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "resetPasswordUrl", "http://frontend/reset-password");
    }

    @Test
    void registerCreatesActiveUserAndReturnsToken() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Ankit Kumar");
        request.setEmail("ankit@example.com");
        request.setPassword("Password@1");
        request.setPhone("9999999999");
        request.setRole(User.Role.CUSTOMER);

        when(userRepository.existsByEmail("ankit@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password@1")).thenReturn("hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setUserId(7);
            return user;
        });
        when(jwtUtil.generateToken("ankit@example.com", "CUSTOMER", 7)).thenReturn("jwt");

        var response = service.register(request);

        assertEquals("jwt", response.getToken());
        assertEquals("Registration successful", response.getMessage());
        assertEquals(7, response.getUserId());
    }

    @Test
    void registerRejectsExistingEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("taken@example.com");
        when(userRepository.existsByEmail("taken@example.com")).thenReturn(true);

        assertThrows(RuntimeException.class, () -> service.register(request));
    }

    @Test
    void loginReturnsTokenForActiveUser() {
        LoginRequest request = new LoginRequest();
        request.setEmail("ankit@example.com");
        request.setPassword("Password@1");
        User user = user(10, "ankit@example.com", true);

        when(userRepository.findByEmail("ankit@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Password@1", "hash")).thenReturn(true);
        when(jwtUtil.generateToken("ankit@example.com", "CUSTOMER", 10)).thenReturn("jwt");

        var response = service.login(request);

        assertEquals("Login successful", response.getMessage());
        assertEquals("jwt", response.getToken());
    }

    @Test
    void loginRejectsBadPasswordAndSuspendedUser() {
        LoginRequest request = new LoginRequest();
        request.setEmail("ankit@example.com");
        request.setPassword("bad");
        User user = user(10, "ankit@example.com", true);

        when(userRepository.findByEmail("ankit@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("bad", "hash")).thenReturn(false);
        assertThrows(RuntimeException.class, () -> service.login(request));

        request.setPassword("Password@1");
        user.setIsActive(false);
        when(passwordEncoder.matches("Password@1", "hash")).thenReturn(true);
        assertThrows(RuntimeException.class, () -> service.login(request));
    }

    @Test
    void profileAndAdminOperationsUseRepository() {
        User user = user(20, "owner@example.com", true);
        when(userRepository.findAll()).thenReturn(List.of(user));
        when(userRepository.findById(20)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(userRepository.existsById(20)).thenReturn(true);

        assertEquals(1, service.getAllUsers().size());
        assertEquals("owner@example.com", service.getProfile(20).getEmail());

        ProfileUpdateRequest update = new ProfileUpdateRequest();
        update.setFullName("Owner Name");
        update.setPhone("8888888888");
        assertEquals("Owner Name", service.updateProfile(20, update).getFullName());

        assertFalse(service.suspendUser(20).getIsActive());
        assertTrue(service.activateUser(20).getIsActive());
        service.deleteUser(20);
        verify(userRepository).deleteById(20);
    }

    @Test
    void changePasswordValidatesCurrentPassword() {
        User user = user(30, "agent@example.com", true);
        PasswordChangeRequest request = new PasswordChangeRequest();
        request.setCurrentPassword("old");
        request.setNewPassword("NewPass@1");

        when(userRepository.findById(30)).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("old", "hash")).thenReturn(true);
        when(passwordEncoder.encode("NewPass@1")).thenReturn("new-hash");

        service.changePassword(30, request);

        assertEquals("new-hash", user.getPasswordHash());
        verify(userRepository).save(user);
    }

    @Test
    void oauthLoginCreatesUserWhenMissingAndRejectsSuspendedUser() {
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("OAUTH_GOOGLE_new@example.com")).thenReturn("oauth-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setUserId(44);
            return user;
        });
        when(jwtUtil.generateToken("new@example.com", "CUSTOMER", 44)).thenReturn("jwt");

        var response = service.oauthLogin("new@example.com", "New User", "GOOGLE");

        assertEquals("OAuth login successful", response.getMessage());
        assertEquals("jwt", response.getToken());

        User suspended = user(45, "old@example.com", false);
        when(userRepository.findByEmail("old@example.com")).thenReturn(Optional.of(suspended));
        assertThrows(RuntimeException.class, () -> service.oauthLogin("old@example.com", "Old User", "GOOGLE"));
    }

    @Test
    void requestPasswordResetStoresHashedTokenAndSendsEmail() {
        User user = user(51, "reset@example.com", true);
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("reset@example.com");

        when(userRepository.findByEmail("reset@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.requestPasswordReset(request);

        assertEquals("If an account exists for this email, a password reset link has been sent.",
                response.getMessage());
        assertTrue(user.getResetPasswordTokenExpiresAt().isAfter(LocalDateTime.now()));
        assertTrue(user.getResetPasswordToken().length() > 20);

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(passwordResetEmailService).sendPasswordResetEmail(any(User.class), linkCaptor.capture());
        assertTrue(linkCaptor.getValue().startsWith("http://frontend/reset-password?token="));
    }

    @Test
    void requestPasswordResetUsesGenericResponseForMissingUserAndCooldown() {
        ForgotPasswordRequest missing = new ForgotPasswordRequest();
        missing.setEmail("missing@example.com");
        when(userRepository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertEquals("If an account exists for this email, a password reset link has been sent.",
                service.requestPasswordReset(missing).getMessage());
        verifyNoInteractions(passwordResetEmailService);

        User coolingDown = user(52, "cooldown@example.com", true);
        coolingDown.setResetPasswordRequestedAt(LocalDateTime.now().minusSeconds(10));
        ForgotPasswordRequest cooldown = new ForgotPasswordRequest();
        cooldown.setEmail("cooldown@example.com");
        when(userRepository.findByEmail("cooldown@example.com")).thenReturn(Optional.of(coolingDown));

        assertEquals("If an account exists for this email, a password reset link has been sent.",
                service.requestPasswordReset(cooldown).getMessage());
    }

    @Test
    void requestPasswordResetClearsTokenWhenEmailFails() {
        User user = user(53, "fail@example.com", true);
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("fail@example.com");

        when(userRepository.findByEmail("fail@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        org.mockito.Mockito.doThrow(new IllegalStateException("mail down"))
                .when(passwordResetEmailService).sendPasswordResetEmail(any(User.class), any(String.class));

        assertThrows(IllegalStateException.class, () -> service.requestPasswordReset(request));
        assertEquals(null, user.getResetPasswordToken());
        assertEquals(null, user.getResetPasswordTokenExpiresAt());
        assertEquals(null, user.getResetPasswordRequestedAt());
    }

    @Test
    void resetPasswordUpdatesPasswordAndClearsResetState() {
        String token = "raw-reset-token";
        String hashedToken = hashTokenLikeService(token);
        User user = user(54, "reset-ok@example.com", true);
        user.setResetPasswordToken(hashedToken);
        user.setResetPasswordTokenExpiresAt(LocalDateTime.now().plusMinutes(5));
        user.setResetPasswordRequestedAt(LocalDateTime.now().minusMinutes(1));

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken(token);
        request.setNewPassword("NewPassword@1");

        when(userRepository.findByResetPasswordToken(hashedToken)).thenReturn(Optional.of(user));
        when(passwordEncoder.encode("NewPassword@1")).thenReturn("new-hash");

        service.resetPassword(request);

        assertEquals("new-hash", user.getPasswordHash());
        assertEquals(null, user.getResetPasswordToken());
        verify(userRepository).save(user);
    }

    @Test
    void resetPasswordRejectsMissingOrExpiredToken() {
        ResetPasswordRequest missing = new ResetPasswordRequest();
        missing.setToken("missing");
        when(userRepository.findByResetPasswordToken(hashTokenLikeService("missing"))).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> service.resetPassword(missing));

        ResetPasswordRequest expiredRequest = new ResetPasswordRequest();
        expiredRequest.setToken("expired");
        User expired = user(55, "expired@example.com", true);
        expired.setResetPasswordTokenExpiresAt(LocalDateTime.now().minusMinutes(1));
        when(userRepository.findByResetPasswordToken(hashTokenLikeService("expired"))).thenReturn(Optional.of(expired));

        assertThrows(RuntimeException.class, () -> service.resetPassword(expiredRequest));
        assertEquals(null, expired.getResetPasswordToken());
        verify(userRepository).save(expired);
    }

    private User user(Integer id, String email, boolean active) {
        return User.builder()
                .userId(id)
                .fullName("Test User")
                .email(email)
                .passwordHash("hash")
                .phone("9999999999")
                .role(User.Role.CUSTOMER)
                .isActive(active)
                .build();
    }

    private String hashTokenLikeService(String token) {
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
