package com.rideflow.api.ride;

import com.rideflow.api.driver.DriverProfile;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "ride_rejections")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RideRejection {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ride_id", nullable = false)
    private Ride ride;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "driver_id", nullable = false)
    private DriverProfile driver;

    @CreationTimestamp
    @Column(name = "rejected_at", nullable = false, updatable = false)
    private LocalDateTime rejectedAt;
}
