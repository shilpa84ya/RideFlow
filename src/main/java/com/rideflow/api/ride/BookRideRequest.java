package com.rideflow.api.ride;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class BookRideRequest {

    @NotNull(message = "Pickup latitude is required")
    @Min(value = -90, message = "Pickup latitude must be >= -90")
    @Max(value = 90, message = "Pickup latitude must be <= 90")
    private Double pickupLatitude;

    @NotNull(message = "Pickup longitude is required")
    @Min(value = -180, message = "Pickup longitude must be >= -180")
    @Max(value = 180, message = "Pickup longitude must be <= 180")
    private Double pickupLongitude;

    @NotNull(message = "Destination latitude is required")
    @Min(value = -90, message = "Destination latitude must be >= -90")
    @Max(value = 90, message = "Destination latitude must be <= 90")
    private Double destinationLatitude;

    @NotNull(message = "Destination longitude is required")
    @Min(value = -180, message = "Destination longitude must be >= -180")
    @Max(value = 180, message = "Destination longitude must be <= 180")
    private Double destinationLongitude;

    @NotBlank(message = "Pickup address is required")
    private String pickupAddress;

    @NotBlank(message = "Destination address is required")
    private String destinationAddress;
}
