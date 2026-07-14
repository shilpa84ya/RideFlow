package com.rideflow.api.ride;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface RideRejectionRepository extends JpaRepository<RideRejection, UUID> {
    
    @Query("SELECT r.driver.id FROM RideRejection r WHERE r.ride.id = :rideId")
    List<UUID> findRejectedDriverIdsByRideId(@Param("rideId") UUID rideId);
}
