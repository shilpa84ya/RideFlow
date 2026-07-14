package com.rideflow.api.vehicle;

import com.rideflow.api.driver.DriverProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {
    boolean existsByLicensePlate(String licensePlate);
    Optional<Vehicle> findByDriverProfile(DriverProfile driverProfile);
}
