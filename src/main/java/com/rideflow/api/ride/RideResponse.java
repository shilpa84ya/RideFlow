package com.rideflow.api.ride;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RideResponse {
    private UUID id;
    private UUID customerId;
    private String customerName;
    private UUID driverId;
    private String driverName;
    private String status;
    private Double pickupLatitude;
    private Double pickupLongitude;
    private Double destinationLatitude;
    private Double destinationLongitude;
    private String pickupAddress;
    private String destinationAddress;
    private BigDecimal baseFare;
    private BigDecimal distanceFare;
    private BigDecimal timeFare;
    private BigDecimal totalFare;
    private LocalDateTime driverRespondDeadline;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
