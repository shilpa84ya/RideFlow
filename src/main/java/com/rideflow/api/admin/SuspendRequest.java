package com.rideflow.api.admin;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SuspendRequest {
    @NotBlank(message = "Reason for suspension is required")
    private String reason;
}
