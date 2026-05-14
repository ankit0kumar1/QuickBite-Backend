// dto/AgentRequest.java
package com.quickbite.delivery.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AgentRequest {

    @NotNull(message = "userId is required")
    private Integer userId;

    @NotBlank(message = "fullName is required")
    private String fullName;

    @NotBlank(message = "phone is required")
    private String phone;

    private String vehicleType;
    private String vehicleNumber;
    private String licenseNumber;
}
