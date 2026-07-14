package com.rideflow.api.ride;

import com.rideflow.api.auth.User;
import com.rideflow.api.auth.UserRepository;
import com.rideflow.api.common.exception.BadRequestException;
import com.rideflow.api.common.exception.ResourceNotFoundException;
import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverStatus;
import com.rideflow.api.payment.Payment;
import com.rideflow.api.payment.PaymentMethod;
import com.rideflow.api.payment.PaymentRepository;
import com.rideflow.api.payment.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class RideService {

    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final RideRepository rideRepository;
    private final RideRejectionRepository rideRejectionRepository;
    private final PaymentRepository paymentRepository;
    private final FareCalculator fareCalculator;
    private final DriverAssignmentService driverAssignmentService;

    public static final List<RideStatus> ACTIVE_STATUSES = List.of(
            RideStatus.REQUESTED,
            RideStatus.SEARCHING_DRIVER,
            RideStatus.DRIVER_ASSIGNED,
            RideStatus.DRIVER_ACCEPTED,
            RideStatus.DRIVER_ARRIVING,
            RideStatus.RIDE_STARTED
    );

    public RideService(UserRepository userRepository,
                       CustomerProfileRepository customerProfileRepository,
                       DriverProfileRepository driverProfileRepository,
                       RideRepository rideRepository,
                       RideRejectionRepository rideRejectionRepository,
                       PaymentRepository paymentRepository,
                       FareCalculator fareCalculator,
                       DriverAssignmentService driverAssignmentService) {
        this.userRepository = userRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.driverProfileRepository = driverProfileRepository;
        this.rideRepository = rideRepository;
        this.rideRejectionRepository = rideRejectionRepository;
        this.paymentRepository = paymentRepository;
        this.fareCalculator = fareCalculator;
        this.driverAssignmentService = driverAssignmentService;
    }

    @Transactional
    public RideResponse bookRide(String customerEmail, BookRideRequest request) {
        User user = userRepository.findByEmail(customerEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CustomerProfile customer = customerProfileRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        // Enforce: Customer cannot create multiple active rides
        boolean hasActiveRide = rideRepository.existsByCustomerAndStatusIn(customer, ACTIVE_STATUSES);
        if (hasActiveRide) {
            throw new BadRequestException("Customer already has an active ride");
        }

        double distance = fareCalculator.calculateHaversineDistance(
                request.getPickupLatitude(), request.getPickupLongitude(),
                request.getDestinationLatitude(), request.getDestinationLongitude()
        );

        BigDecimal distanceFare = fareCalculator.estimateDistanceFare(distance);
        BigDecimal timeFare = fareCalculator.estimateTimeFare(distance);
        BigDecimal totalFare = fareCalculator.calculateTotalFare(distanceFare, timeFare);

        Ride ride = Ride.builder()
                .customer(customer)
                .status(RideStatus.REQUESTED)
                .pickupLatitude(request.getPickupLatitude())
                .pickupLongitude(request.getPickupLongitude())
                .destinationLatitude(request.getDestinationLatitude())
                .destinationLongitude(request.getDestinationLongitude())
                .pickupAddress(request.getPickupAddress())
                .destinationAddress(request.getDestinationAddress())
                .baseFare(FareCalculator.BASE_FARE)
                .distanceFare(distanceFare)
                .timeFare(timeFare)
                .totalFare(totalFare)
                .build();

        ride = rideRepository.save(ride);
        ride.transitionTo(RideStatus.SEARCHING_DRIVER);
        ride = rideRepository.save(ride);

        driverAssignmentService.assignDriver(ride.getId());

        return mapToResponse(ride);
    }

    @Transactional
    public RideResponse acceptRide(String driverEmail, UUID rideId) {
        User user = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (ride.getDriver() == null || !ride.getDriver().getId().equals(driver.getId())) {
            throw new BadRequestException("Ride is not assigned to you");
        }

        if (ride.getStatus() != RideStatus.DRIVER_ASSIGNED) {
            throw new BadRequestException("Ride is not in ASSIGNED state");
        }

        if (ride.getDriverRespondDeadline() != null && ride.getDriverRespondDeadline().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Respond deadline has passed. Assignment expired.");
        }

        ride.transitionTo(RideStatus.DRIVER_ACCEPTED);
        ride.setDriverRespondDeadline(null);
        ride = rideRepository.save(ride);

        return mapToResponse(ride);
    }

    @Transactional
    public RideResponse rejectRide(String driverEmail, UUID rideId) {
        User user = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (ride.getDriver() == null || !ride.getDriver().getId().equals(driver.getId())) {
            throw new BadRequestException("Ride is not assigned to you");
        }

        if (ride.getStatus() != RideStatus.DRIVER_ASSIGNED) {
            throw new BadRequestException("Ride is not in ASSIGNED state");
        }

        // 1. Record rejection log
        RideRejection rejection = RideRejection.builder()
                .ride(ride)
                .driver(driver)
                .build();
        rideRejectionRepository.save(rejection);

        // 2. Invalidate assignment, transition back to SEARCHING_DRIVER
        ride.setDriver(null);
        ride.setDriverRespondDeadline(null);
        ride.transitionTo(RideStatus.SEARCHING_DRIVER);
        ride = rideRepository.save(ride);

        // 3. Trigger async search again
        driverAssignmentService.assignDriver(ride.getId());

        return mapToResponse(ride);
    }

    @Transactional
    public RideResponse arriveAtPickup(String driverEmail, UUID rideId) {
        User user = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (ride.getDriver() == null || !ride.getDriver().getId().equals(driver.getId())) {
            throw new BadRequestException("Ride is not assigned to you");
        }

        if (ride.getStatus() != RideStatus.DRIVER_ACCEPTED) {
            throw new BadRequestException("Ride must be ACCEPTED first");
        }

        ride.transitionTo(RideStatus.DRIVER_ARRIVING);
        ride = rideRepository.save(ride);

        return mapToResponse(ride);
    }

    @Transactional
    public RideResponse startRide(String driverEmail, UUID rideId) {
        User user = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (ride.getDriver() == null || !ride.getDriver().getId().equals(driver.getId())) {
            throw new BadRequestException("Ride is not assigned to you");
        }

        if (ride.getStatus() != RideStatus.DRIVER_ARRIVING) {
            throw new BadRequestException("Driver must arrive at pickup location first");
        }

        ride.transitionTo(RideStatus.RIDE_STARTED);
        ride = rideRepository.save(ride);

        return mapToResponse(ride);
    }

    @Transactional
    public RideResponse completeRide(String driverEmail, UUID rideId, PaymentMethod paymentMethod) {
        User user = userRepository.findByEmail(driverEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (ride.getDriver() == null || !ride.getDriver().getId().equals(driver.getId())) {
            throw new BadRequestException("Ride is not assigned to you");
        }

        if (ride.getStatus() != RideStatus.RIDE_STARTED) {
            throw new BadRequestException("Ride has not started yet");
        }

        ride.transitionTo(RideStatus.RIDE_COMPLETED);
        ride = rideRepository.save(ride);

        // Generate checkout payment
        Payment payment = Payment.builder()
                .ride(ride)
                .method(paymentMethod)
                .status(PaymentStatus.SUCCESS)
                .amount(ride.getTotalFare())
                .transactionId("TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .build();
        paymentRepository.save(payment);

        return mapToResponse(ride);
    }

    @Transactional
    public RideResponse cancelRide(String email, UUID rideId) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Ride ride = rideRepository.findById(rideId)
                .orElseThrow(() -> new ResourceNotFoundException("Ride not found"));

        if (user.getRole() == com.rideflow.api.auth.Role.CUSTOMER) {
            if (!ride.getCustomer().getId().equals(user.getId())) {
                throw new BadRequestException("Ride does not belong to you");
            }
            if (ride.getStatus() == RideStatus.RIDE_STARTED || ride.getStatus() == RideStatus.RIDE_COMPLETED) {
                throw new BadRequestException("Cannot cancel ride once it has started or completed");
            }
        } else if (user.getRole() == com.rideflow.api.auth.Role.DRIVER) {
            throw new BadRequestException("Drivers are not authorized to cancel rides after accepting");
        }

        ride.transitionTo(RideStatus.CANCELLED);
        ride.setDriverRespondDeadline(null);
        ride = rideRepository.save(ride);

        return mapToResponse(ride);
    }

    @Transactional(readOnly = true)
    public Page<RideResponse> getCustomerHistory(String email, Pageable pageable) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CustomerProfile customer = customerProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        return rideRepository.findByCustomer(customer, pageable).map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public Page<RideResponse> getDriverHistory(String email, Pageable pageable) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        return rideRepository.findByDriver(driver, pageable).map(this::mapToResponse);
    }

    @Transactional(readOnly = true)
    public RideResponse getCurrentCustomerRide(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CustomerProfile customer = customerProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));

        return rideRepository.findFirstByCustomerAndStatusInOrderByCreatedAtDesc(customer, ACTIVE_STATUSES)
                .map(this::mapToResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No active ride found for customer"));
    }

    @Transactional(readOnly = true)
    public RideResponse getCurrentDriverRide(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        DriverProfile driver = driverProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver profile not found"));

        return rideRepository.findFirstByDriverAndStatusInOrderByCreatedAtDesc(driver, ACTIVE_STATUSES)
                .map(this::mapToResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No active ride found for driver"));
    }

    public RideResponse mapToResponse(Ride ride) {
        UUID driverId = null;
        String driverName = null;
        if (ride.getDriver() != null) {
            driverId = ride.getDriver().getId();
            driverName = ride.getDriver().getName();
        }

        return RideResponse.builder()
                .id(ride.getId())
                .customerId(ride.getCustomer().getId())
                .customerName(ride.getCustomer().getName())
                .driverId(driverId)
                .driverName(driverName)
                .status(ride.getStatus().name())
                .pickupLatitude(ride.getPickupLatitude())
                .pickupLongitude(ride.getPickupLongitude())
                .destinationLatitude(ride.getDestinationLatitude())
                .destinationLongitude(ride.getDestinationLongitude())
                .pickupAddress(ride.getPickupAddress())
                .destinationAddress(ride.getDestinationAddress())
                .baseFare(ride.getBaseFare())
                .distanceFare(ride.getDistanceFare())
                .timeFare(ride.getTimeFare())
                .totalFare(ride.getTotalFare())
                .driverRespondDeadline(ride.getDriverRespondDeadline())
                .createdAt(ride.getCreatedAt())
                .updatedAt(ride.getUpdatedAt())
                .build();
    }
}
