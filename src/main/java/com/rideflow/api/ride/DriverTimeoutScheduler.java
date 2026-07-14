package com.rideflow.api.ride;

import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Component
public class DriverTimeoutScheduler {

    private final RideRepository rideRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final RideRejectionRepository rideRejectionRepository;
    private final DriverAssignmentService driverAssignmentService;

    public DriverTimeoutScheduler(RideRepository rideRepository,
                                  DriverProfileRepository driverProfileRepository,
                                  RideRejectionRepository rideRejectionRepository,
                                  DriverAssignmentService driverAssignmentService) {
        this.rideRepository = rideRepository;
        this.driverProfileRepository = driverProfileRepository;
        this.rideRejectionRepository = rideRejectionRepository;
        this.driverAssignmentService = driverAssignmentService;
    }

    @Scheduled(fixedRate = 10000) // Runs every 10 seconds
    public void checkExpiredAssignments() {
        LocalDateTime now = LocalDateTime.now();
        List<Ride> expiredRides = rideRepository.findByStatusAndDriverRespondDeadlineBefore(
                RideStatus.DRIVER_ASSIGNED, now
        );

        if (!expiredRides.isEmpty()) {
            log.info("Found {} expired driver assignments", expiredRides.size());
            for (Ride ride : expiredRides) {
                try {
                    handleTimeout(ride.getId());
                } catch (Exception e) {
                    log.error("Failed to handle timeout for ride {}", ride.getId(), e);
                }
            }
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void handleTimeout(UUID rideId) {
        Optional<Ride> rideOpt = rideRepository.findById(rideId);
        if (rideOpt.isEmpty()) {
            return;
        }

        Ride ride = rideOpt.get();
        if (ride.getStatus() != RideStatus.DRIVER_ASSIGNED || ride.getDriver() == null) {
            return;
        }

        DriverProfile driver = ride.getDriver();
        log.info("Ride {} assignment timed out for driver {}", rideId, driver.getId());

        // 1. Record the timeout as a rejection
        RideRejection rejection = RideRejection.builder()
                .ride(ride)
                .driver(driver)
                .build();
        rideRejectionRepository.save(rejection);

        // 2. Reset the ride to SEARCHING_DRIVER
        ride.setDriver(null);
        ride.setDriverRespondDeadline(null);
        ride.transitionTo(RideStatus.SEARCHING_DRIVER);
        rideRepository.save(ride);

        // 3. Trigger next driver assignment search asynchronously
        driverAssignmentService.assignDriver(rideId);
    }
}
