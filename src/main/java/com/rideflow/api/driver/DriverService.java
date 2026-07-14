package com.rideflow.api.driver;

import com.rideflow.api.auth.User;
import com.rideflow.api.auth.UserRepository;
import com.rideflow.api.common.exception.BadRequestException;
import com.rideflow.api.common.exception.ConflictException;
import com.rideflow.api.common.exception.ResourceNotFoundException;
import com.rideflow.api.vehicle.RegisterVehicleRequest;
import com.rideflow.api.vehicle.Vehicle;
import com.rideflow.api.vehicle.VehicleRepository;
import com.rideflow.api.vehicle.VehicleResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DriverService {

    private final UserRepository userRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final VehicleRepository vehicleRepository;

    public DriverService(UserRepository userRepository,
                         DriverProfileRepository driverProfileRepository,
                         VehicleRepository vehicleRepository) {
        this.userRepository = userRepository;
        this.driverProfileRepository = driverProfileRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @org.springframework.cache.annotation.Cacheable(value = "driverProfiles", key = "#email")
    @Transactional(readOnly = true)
    public DriverProfileResponse getProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile profile = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));
        return mapToResponse(profile);
    }

    @org.springframework.cache.annotation.CacheEvict(value = "driverProfiles", key = "#email")
    @Transactional
    public DriverProfileResponse updateProfile(String email, UpdateDriverProfileRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile profile = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        profile.setName(request.getName());
        profile = driverProfileRepository.save(profile);
        return mapToResponse(profile);
    }

    @org.springframework.cache.annotation.CacheEvict(value = "driverProfiles", key = "#email")
    @Transactional
    public VehicleResponse registerVehicle(String email, RegisterVehicleRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile profile = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        if (vehicleRepository.existsByLicensePlate(request.getLicensePlate())) {
            throw new ConflictException("License plate is already registered by another vehicle");
        }

        // Delete existing vehicle if any, to maintain 1-to-1 relationship
        Vehicle existingVehicle = profile.getVehicle();
        if (existingVehicle != null) {
            vehicleRepository.delete(existingVehicle);
        }

        Vehicle vehicle = Vehicle.builder()
                .driverProfile(profile)
                .make(request.getMake())
                .model(request.getModel())
                .licensePlate(request.getLicensePlate())
                .color(request.getColor())
                .build();

        vehicle = vehicleRepository.save(vehicle);
        profile.setVehicle(vehicle); // Update association in memory

        return VehicleResponse.builder()
                .id(vehicle.getId())
                .driverId(profile.getId())
                .make(vehicle.getMake())
                .model(vehicle.getModel())
                .licensePlate(vehicle.getLicensePlate())
                .color(vehicle.getColor())
                .build();
    }

    @org.springframework.cache.annotation.CacheEvict(value = "driverProfiles", key = "#email")
    @Transactional
    public DriverProfileResponse goOnline(String email, UpdateLocationRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile profile = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        if (profile.getStatus() == DriverStatus.SUSPENDED) {
            throw new BadRequestException("Suspended driver cannot go online");
        }

        if (profile.getVehicle() == null) {
            throw new BadRequestException("Driver cannot go ONLINE without registered vehicle");
        }

        profile.setStatus(DriverStatus.ONLINE);
        profile.setLatitude(request.getLatitude());
        profile.setLongitude(request.getLongitude());
        profile = driverProfileRepository.save(profile);

        return mapToResponse(profile);
    }

    @org.springframework.cache.annotation.CacheEvict(value = "driverProfiles", key = "#email")
    @Transactional
    public DriverProfileResponse goOffline(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile profile = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        if (profile.getStatus() == DriverStatus.SUSPENDED) {
            throw new BadRequestException("Suspended driver is offline and cannot change state");
        }

        profile.setStatus(DriverStatus.OFFLINE);
        profile = driverProfileRepository.save(profile);

        return mapToResponse(profile);
    }

    private DriverProfileResponse mapToResponse(DriverProfile profile) {
        DriverProfileResponse.VehicleDto vehicleDto = null;
        if (profile.getVehicle() != null) {
            Vehicle vehicle = profile.getVehicle();
            vehicleDto = DriverProfileResponse.VehicleDto.builder()
                    .id(vehicle.getId())
                    .make(vehicle.getMake())
                    .model(vehicle.getModel())
                    .licensePlate(vehicle.getLicensePlate())
                    .color(vehicle.getColor())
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
