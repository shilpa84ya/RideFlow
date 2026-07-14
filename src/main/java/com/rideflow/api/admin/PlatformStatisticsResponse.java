package com.rideflow.api.admin;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformStatisticsResponse {
    private long totalRides;
    private long completedRides;
    private long cancelledRides;
    private long failedRides;
    private double successRate;
    private double cancellationRate;
    private double failedAssignmentRate;
    private long totalCustomers;
    private long totalDrivers;
    private double redisCacheHitRatio;
}
