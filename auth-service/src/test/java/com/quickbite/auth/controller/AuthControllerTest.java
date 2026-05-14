package com.quickbite.auth.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.auth.dto.AuthResponse;
import com.quickbite.auth.dto.LoginRequest;
import com.quickbite.auth.dto.PasswordChangeRequest;
import com.quickbite.auth.dto.ProfileUpdateRequest;
import com.quickbite.auth.dto.RegisterRequest;
import com.quickbite.auth.entity.User;
import com.quickbite.auth.service.AuthService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController controller;

    @Test
    void publicAuthEndpointsDelegateToService() {
        RegisterRequest register = new RegisterRequest();
        LoginRequest login = new LoginRequest();
        AuthResponse response = AuthResponse.builder().token("jwt").build();

        when(authService.register(register)).thenReturn(response);
        when(authService.login(login)).thenReturn(response);
        when(authService.oauthLogin("a@b.com", "A B", "GOOGLE")).thenReturn(response);

        assertEquals(response, controller.register(register).getBody());
        assertEquals(response, controller.login(login).getBody());
        assertEquals(response, controller.oauthCallback(Map.of("email", "a@b.com", "fullName", "A B")).getBody());
    }

    @Test
    void profileEndpointsUseUserHeader() {
        User user = User.builder().userId(9).fullName("Ankit").build();
        ProfileUpdateRequest update = new ProfileUpdateRequest();
        PasswordChangeRequest password = new PasswordChangeRequest();

        when(authService.getProfile(9)).thenReturn(user);
        when(authService.updateProfile(9, update)).thenReturn(user);

        assertEquals(user, controller.getProfile(9).getBody());
        assertEquals(user, controller.updateProfile(9, update).getBody());
        assertEquals("Password changed successfully", controller.changePassword(9, password).getBody().get("message"));
        verify(authService).changePassword(9, password);
    }

    @Test
    void adminEndpointsDelegate() {
        User user = User.builder().userId(5).build();
        when(authService.getAllUsers()).thenReturn(List.of(user));
        when(authService.suspendUser(5)).thenReturn(user);
        when(authService.activateUser(5)).thenReturn(user);

        assertEquals(1, controller.getAllUsers().getBody().size());
        assertEquals(user, controller.suspendUser(5).getBody());
        assertEquals(user, controller.activateUser(5).getBody());
        assertEquals("User deleted successfully", controller.deleteUser(5).getBody().get("message"));
        verify(authService).deleteUser(5);
    }
}
