// service/AuthService.java
package com.quickbite.auth.service;

import java.util.List;

import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.dto.ForgotPasswordRequest;
import com.quickbite.auth.dto.LoginRequest;
import com.quickbite.auth.dto.ProfileUpdateRequest;
import com.quickbite.auth.dto.PasswordChangeRequest;
import com.quickbite.auth.dto.PasswordResetResponse;
import com.quickbite.auth.dto.RegisterRequest;
import com.quickbite.auth.dto.ResetPasswordRequest;
import com.quickbite.auth.entity.User;

public interface AuthService {
    AuthResponse register(RegisterRequest request);
    AuthResponse login(LoginRequest request);
    PasswordResetResponse requestPasswordReset(ForgotPasswordRequest request);
    void resetPassword(ResetPasswordRequest request);
    List<User> getAllUsers();

    // Profile management
    User getProfile(Integer userId);
    User updateProfile(Integer userId, ProfileUpdateRequest request);
    void changePassword(Integer userId, PasswordChangeRequest request);

    // Admin user management
    User suspendUser(Integer userId);
    User activateUser(Integer userId);
    void deleteUser(Integer userId);

    // OAuth2 – generate token for social-login user
    AuthResponse oauthLogin(String email, String fullName, String provider);
}
