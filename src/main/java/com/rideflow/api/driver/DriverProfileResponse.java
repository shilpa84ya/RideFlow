package com.rideflow.api.driver;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DriverProfileResponse {
    private UUID id;
    private String email;
    private String phone;
    private String name;
    private String status;
    private Double latitude;
    private Double longitude;
    private VehicleDto vehicle;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VehicleDto {
        private UUID id;
        private String make;
        private String model;
        private String licensePlate;
        private String color;
    }
}
