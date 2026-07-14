package com.rideflow.api.ride;

import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.driver.DriverProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RideRepository extends JpaRepository<Ride, UUID> {

    boolean existsByCustomerAndStatusIn(CustomerProfile customer, Collection<RideStatus> statuses);

    boolean existsByDriverAndStatusIn(DriverProfile driver, Collection<RideStatus> statuses);

    Optional<Ride> findFirstByCustomerAndStatusInOrderByCreatedAtDesc(CustomerProfile customer, Collection<RideStatus> statuses);

    Optional<Ride> findFirstByDriverAndStatusInOrderByCreatedAtDesc(DriverProfile driver, Collection<RideStatus> statuses);

    List<Ride> findByStatusAndDriverRespondDeadlineBefore(RideStatus status, LocalDateTime time);

    Page<Ride> findByCustomer(CustomerProfile customer, Pageable pageable);

    Page<Ride> findByDriver(DriverProfile driver, Pageable pageable);
}
