// dto/RegisterRequest.java
package com.quickbite.auth.dto;

import com.quickbite.auth.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "Full name is required")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    @NotBlank(message = "Password is required")
    @Pattern(
    	    regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@#$%^&+=!]).{8,}$",
    	    message = "Password must have at least 8 characters, 1 uppercase, 1 lowercase, 1 number, and 1 special character"
    	)
    private String password;

    private String phone;

    private User.Role role = User.Role.CUSTOMER; // default role
}