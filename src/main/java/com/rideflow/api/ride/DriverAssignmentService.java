package com.rideflow.api.ride;

import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
public class DriverAssignmentService {

    private final RideRepository rideRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final RideRejectionRepository rideRejectionRepository;

    private static final double[] SEARCH_RADII = {3.0, 5.0, 7.0, 9.0, 10.0};
    private static final UUID DUMMY_UUID = UUID.fromString("00000000-0000-0000-0000-000000000000");
    private static final List<RideStatus> ACTIVE_DRIVER_STATUSES = List.of(
            RideStatus.DRIVER_ASSIGNED,
            RideStatus.DRIVER_ACCEPTED,
            RideStatus.DRIVER_ARRIVING,
            RideStatus.RIDE_STARTED
    );

    public DriverAssignmentService(RideRepository rideRepository,
                                   DriverProfileRepository driverProfileRepository,
                                   RideRejectionRepository rideRejectionRepository) {
        this.rideRepository = rideRepository;
        this.driverProfileRepository = driverProfileRepository;
        this.rideRejectionRepository = rideRejectionRepository;
    }

    @Async
    public void assignDriver(UUID rideId) {
        log.info("Starting asynchronous driver assignment for ride {}", rideId);
        
        Optional<Ride> rideOpt = rideRepository.findById(rideId);
        if (rideOpt.isEmpty()) {
            log.error("Ride {} not found for assignment", rideId);
            return;
        }

        Ride ride = rideOpt.get();
        if (ride.getStatus() != RideStatus.SEARCHING_DRIVER) {
            log.warn("Ride {} is not in SEARCHING_DRIVER state (current status: {})", rideId, ride.getStatus());
            return;
        }

        // Get rejected driver IDs to exclude them
        List<UUID> excludedDriverIds = rideRejectionRepository.findRejectedDriverIdsByRideId(rideId);
        if (excludedDriverIds.isEmpty()) {
            excludedDriverIds = new ArrayList<>();
        }
        excludedDriverIds.add(DUMMY_UUID); // Ensure collection is never empty for SQL IN clause

        boolean assigned = false;
        for (double radius : SEARCH_RADII) {
            log.info("Searching for drivers within radius {} km for ride {}", radius, rideId);
            List<DriverProfile> candidates = driverProfileRepository.findNearestAvailableDrivers(
                    ride.getPickupLatitude(), ride.getPickupLongitude(), radius, excludedDriverIds
            );

            for (DriverProfile candidate : candidates) {
                assigned = tryAssignDriver(rideId, candidate.getId());
                if (assigned) {
                    log.info("Successfully assigned driver {} to ride {}", candidate.getId(), rideId);
                    break;
                }
            }

            if (assigned) {
                break;
            }
        }

        if (!assigned) {
            markAssignmentFailed(rideId);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean tryAssignDriver(UUID rideId, UUID driverId) {
        // 1. Lock driver profile via pessimistic write lock
        Optional<DriverProfile> driverOpt = driverProfileRepository.findByIdForUpdate(driverId);
        if (driverOpt.isEmpty()) {
            return false;
        }

        DriverProfile driver = driverOpt.get();
        // Double check status
        if (driver.getStatus() != DriverStatus.ONLINE) {
            return false;
        }

        // Verify driver doesn't already have an active ride
        boolean hasActiveRide = rideRepository.existsByDriverAndStatusIn(driver, ACTIVE_DRIVER_STATUSES);
        if (hasActiveRide) {
            return false;
        }

        // 2. Fetch ride
        Optional<Ride> rideOpt = rideRepository.findById(rideId);
        if (rideOpt.isEmpty()) {
            return false;
        }

        Ride ride = rideOpt.get();
        if (ride.getStatus() != RideStatus.SEARCHING_DRIVER) {
            return false;
        }

        // 3. Perform assignment
        ride.setDriver(driver);
        ride.setDriverRespondDeadline(LocalDateTime.now().plusSeconds(20));
        ride.transitionTo(RideStatus.DRIVER_ASSIGNED);
        
        rideRepository.save(ride);
        return true;
    }

    @Transactional
    public void markAssignmentFailed(UUID rideId) {
        Optional<Ride> rideOpt = rideRepository.findById(rideId);
        if (rideOpt.isPresent()) {
            Ride ride = rideOpt.get();
            if (ride.getStatus() == RideStatus.SEARCHING_DRIVER) {
                ride.transitionTo(RideStatus.FAILED);
                rideRepository.save(ride);
                log.info("No eligible drivers found within 10km radius. Ride {} set to FAILED", rideId);
            }
        }
    }
}
