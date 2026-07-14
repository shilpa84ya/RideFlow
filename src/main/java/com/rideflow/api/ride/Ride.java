package com.rideflow.api.ride;

import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.driver.DriverProfile;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "rides")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Ride {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id", nullable = false)
    private CustomerProfile customer;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_id")
    private DriverProfile driver;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RideStatus status;

    @Column(name = "pickup_latitude", nullable = false)
    private Double pickupLatitude;

    @Column(name = "pickup_longitude", nullable = false)
    private Double pickupLongitude;

    @Column(name = "destination_latitude", nullable = false)
    private Double destinationLatitude;

    @Column(name = "destination_longitude", nullable = false)
    private Double destinationLongitude;

    @Column(name = "pickup_address", nullable = false)
    private String pickupAddress;

    @Column(name = "destination_address", nullable = false)
    private String destinationAddress;

    @Column(name = "base_fare", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseFare;

    @Column(name = "distance_fare", nullable = false, precision = 10, scale = 2)
    private BigDecimal distanceFare;

    @Column(name = "time_fare", nullable = false, precision = 10, scale = 2)
    private BigDecimal timeFare;

    @Column(name = "total_fare", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalFare;

    @Column(name = "driver_respond_deadline")
    private LocalDateTime driverRespondDeadline;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public void transitionTo(RideStatus targetStatus) {
        if (!isValidTransition(this.status, targetStatus)) {
            throw new com.rideflow.api.common.exception.BadRequestException(
                    "Invalid ride state transition from " + this.status + " to " + targetStatus
            );
        }
        this.status = targetStatus;
    }

    private boolean isValidTransition(RideStatus current, RideStatus target) {
        if (current == target) {
            return true;
        }
        return switch (current) {
            case REQUESTED -> target == RideStatus.SEARCHING_DRIVER || target == RideStatus.CANCELLED;
            case SEARCHING_DRIVER -> target == RideStatus.DRIVER_ASSIGNED || target == RideStatus.FAILED || target == RideStatus.CANCELLED;
            case DRIVER_ASSIGNED -> target == RideStatus.DRIVER_ACCEPTED || target == RideStatus.SEARCHING_DRIVER || target == RideStatus.CANCELLED;
            case DRIVER_ACCEPTED -> target == RideStatus.DRIVER_ARRIVING || target == RideStatus.CANCELLED;
            case DRIVER_ARRIVING -> target == RideStatus.RIDE_STARTED || target == RideStatus.CANCELLED;
            case RIDE_STARTED -> target == RideStatus.RIDE_COMPLETED;
            case RIDE_COMPLETED, CANCELLED, FAILED -> false; // Terminal states
        };
    }
}
