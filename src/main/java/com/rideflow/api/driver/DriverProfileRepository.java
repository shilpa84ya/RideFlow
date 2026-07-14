package com.rideflow.api.driver;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DriverProfileRepository extends JpaRepository<DriverProfile, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM DriverProfile d WHERE d.id = :id")
    Optional<DriverProfile> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = "SELECT d.*, " +
            "(6371 * acos(cos(radians(:pickupLat)) * cos(radians(d.latitude)) * " +
            "cos(radians(d.longitude) - radians(:pickupLng)) + " +
            "sin(radians(:pickupLat)) * sin(radians(d.latitude)))) AS distance " +
            "FROM driver_profiles d " +
            "JOIN users u ON d.id = u.id " +
            "WHERE d.status = 'ONLINE' " +
            "AND u.is_active = true " +
            "AND d.id NOT IN (SELECT r.driver_id FROM rides r WHERE r.driver_id IS NOT NULL AND r.status NOT IN ('RIDE_COMPLETED', 'CANCELLED', 'FAILED')) " +
            "AND d.id NOT IN (:excludedDriverIds) " +
            "AND (6371 * acos(cos(radians(:pickupLat)) * cos(radians(d.latitude)) * " +
            "cos(radians(d.longitude) - radians(:pickupLng)) + " +
            "sin(radians(:pickupLat)) * sin(radians(d.latitude)))) <= :radius " +
            "ORDER BY distance ASC", nativeQuery = true)
    List<DriverProfile> findNearestAvailableDrivers(
            @Param("pickupLat") double pickupLat,
            @Param("pickupLng") double pickupLng,
            @Param("radius") double radius,
            @Param("excludedDriverIds") java.util.Collection<UUID> excludedDriverIds);
}
