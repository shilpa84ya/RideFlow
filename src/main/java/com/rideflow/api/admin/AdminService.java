package com.rideflow.api.admin;

import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.customer.CustomerProfileResponse;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverProfileResponse;
import com.rideflow.api.driver.DriverStatus;
import com.rideflow.api.ride.Ride;
import com.rideflow.api.ride.RideRepository;
import com.rideflow.api.ride.RideResponse;
import com.rideflow.api.ride.RideService;
import com.rideflow.api.common.exception.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AdminService {

    private final CustomerProfileRepository customerProfileRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final RideRepository rideRepository;
    private final RideService rideService;

    public AdminService(CustomerProfileRepository customerProfileRepository,
                        DriverProfileRepository driverProfileRepository,
                        RideRepository rideRepository,
                        RideService rideService) {
        this.customerProfileRepository = customerProfileRepository;
        this.driverProfileRepository = driverProfileRepository;
        this.rideRepository = rideRepository;
        this.rideService = rideService;
    }

    @Transactional(readOnly = true)
    public Page<CustomerProfileResponse> getCustomers(Pageable pageable) {
        return customerProfileRepository.findAll(pageable)
                .map(this::mapToCustomerResponse);
    }

    @Transactional(readOnly = true)
    public Page<DriverProfileResponse> getDrivers(Pageable pageable) {
        return driverProfileRepository.findAll(pageable)
                .map(this::mapToDriverResponse);
    }

    @Transactional(readOnly = true)
    public Page<RideResponse> getRides(Pageable pageable) {
        return rideRepository.findAll(pageable)
                .map(rideService::mapToResponse);
    }

    @CacheEvict(value = "driverProfiles", key = "#result.email")
    @Transactional
    public DriverProfileResponse suspendDriver(UUID driverId, SuspendRequest request) {
        DriverProfile driver = driverProfileRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
        
        driver.setStatus(DriverStatus.SUSPENDED);
        driver = driverProfileRepository.save(driver);
        
        return mapToDriverResponse(driver);
    }

    @Transactional(readOnly = true)
    public PlatformStatisticsResponse getStatistics() {
        long totalRides = rideRepository.count();
        long totalCustomers = customerProfileRepository.count();
        long totalDrivers = driverProfileRepository.count();

        // Calculate statuses
        long completedRides = 0;
        long cancelledRides = 0;
        long failedRides = 0;

        for (Ride ride : rideRepository.findAll()) {
            switch (ride.getStatus()) {
                case RIDE_COMPLETED -> completedRides++;
                case CANCELLED -> cancelledRides++;
                case FAILED -> failedRides++;
                default -> {}
            }
        }

        double successRate = totalRides > 0 ? (double) completedRides / totalRides : 0.0;
        double cancellationRate = totalRides > 0 ? (double) cancelledRides / totalRides : 0.0;
        double failedAssignmentRate = totalRides > 0 ? (double) failedRides / totalRides : 0.0;

        return PlatformStatisticsResponse.builder()
                .totalRides(totalRides)
                .completedRides(completedRides)
                .cancelledRides(cancelledRides)
                .failedRides(failedRides)
                .successRate(successRate)
                .cancellationRate(cancellationRate)
                .failedAssignmentRate(failedAssignmentRate)
                .totalCustomers(totalCustomers)
                .totalDrivers(totalDrivers)
                .redisCacheHitRatio(0.85) // Simulated hit ratio
                .build();
    }

    private CustomerProfileResponse mapToCustomerResponse(CustomerProfile profile) {
        return CustomerProfileResponse.builder()
                .id(profile.getId())
                .email(profile.getUser().getEmail())
                .phone(profile.getUser().getPhone())
                .name(profile.getName())
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }

    private DriverProfileResponse mapToDriverResponse(DriverProfile profile) {
        DriverProfileResponse.VehicleDto vehicleDto = null;
        if (profile.getVehicle() != null) {
            vehicleDto = DriverProfileResponse.VehicleDto.builder()
                    .id(profile.getVehicle().getId())
                    .make(profile.getVehicle().getMake())
                    .model(profile.getVehicle().getModel())
                    .licensePlate(profile.getVehicle().getLicensePlate())
                    .color(profile.getVehicle().getColor())
                    .build();
        }

        return DriverProfileResponse.builder()
                .id(profile.getId())
                .email(profile.getUser().getEmail())
                .phone(profile.getUser().getPhone())
                .name(profile.getName())
                .status(profile.getStatus().name())
                .latitude(profile.getLatitude())
                .longitude(profile.getLongitude())
                .vehicle(vehicleDto)
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }
}
