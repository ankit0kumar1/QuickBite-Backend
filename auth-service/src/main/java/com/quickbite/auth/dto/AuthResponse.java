// dto/AuthResponse.java
package com.quickbite.auth.dto;

import com.quickbite.auth.entity.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AuthResponse {

    private String token;
    private Integer userId;
    private String email;
    private String fullName;
    private String phone;
    private User.Role role;
    private String message;
}
