// dto/ProfileUpdateRequest.java
package com.quickbite.auth.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateRequest {

    @Size(min = 2, max = 100, message = "Name must be 2–100 characters")
    private String fullName;

    @Size(min = 10, max = 15, message = "Phone must be 10–15 digits")
    private String phone;
}
