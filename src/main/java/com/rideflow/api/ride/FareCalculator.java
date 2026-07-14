package com.rideflow.api.ride;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class FareCalculator {

    private static final double EARTH_RADIUS_KM = 6371.0;
    
    public static final BigDecimal BASE_FARE = new BigDecimal("5.00");
    public static final BigDecimal DISTANCE_RATE = new BigDecimal("1.50");
    public static final BigDecimal TIME_RATE = new BigDecimal("0.20");
    public static final BigDecimal MINIMUM_FARE = new BigDecimal("5.00");
    private static final double AVERAGE_SPEED_KM_PER_MIN = 0.5; // 30 km/h

    public double calculateHaversineDistance(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                   Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                   Math.sin(dLon / 2) * Math.sin(dLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        return EARTH_RADIUS_KM * c;
    }

    public BigDecimal estimateDistanceFare(double distance) {
        return BigDecimal.valueOf(distance)
                .multiply(DISTANCE_RATE)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal estimateTimeFare(double distance) {
        double durationMinutes = distance / AVERAGE_SPEED_KM_PER_MIN;
        return BigDecimal.valueOf(durationMinutes)
                .multiply(TIME_RATE)
                .setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal calculateTotalFare(BigDecimal distanceFare, BigDecimal timeFare) {
        BigDecimal total = BASE_FARE.add(distanceFare).add(timeFare);
        return total.max(MINIMUM_FARE).setScale(2, RoundingMode.HALF_UP);
    }
}
