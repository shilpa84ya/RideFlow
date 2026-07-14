package com.rideflow.api.vehicle;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class RegisterVehicleRequest {

    @NotBlank(message = "Make is required")
    private String make;

    @NotBlank(message = "Model is required")
    private String model;

    @NotBlank(message = "License plate is required")
    @Pattern(regexp = "^[A-Z0-9- ]{3,20}$", message = "License plate must be alphanumeric and between 3 and 20 characters")
    private String licensePlate;

    @NotBlank(message = "Color is required")
    private String color;
}
