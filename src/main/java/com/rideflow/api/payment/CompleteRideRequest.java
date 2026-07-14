package com.rideflow.api.payment;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CompleteRideRequest {
    @NotNull(message = "Payment method is required")
    private PaymentMethod paymentMethod;
}
