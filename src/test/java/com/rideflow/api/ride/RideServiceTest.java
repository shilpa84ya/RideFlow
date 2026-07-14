package com.rideflow.api.ride;

import com.rideflow.api.auth.User;
import com.rideflow.api.auth.UserRepository;
import com.rideflow.api.common.exception.BadRequestException;
import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverStatus;
import com.rideflow.api.payment.Payment;
import com.rideflow.api.payment.PaymentMethod;
import com.rideflow.api.payment.PaymentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class RideServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CustomerProfileRepository customerProfileRepository;
    @Mock
    private DriverProfileRepository driverProfileRepository;
    @Mock
    private RideRepository rideRepository;
    @Mock
    private RideRejectionRepository rideRejectionRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private DriverAssignmentService driverAssignmentService;
    
    @Spy
    private FareCalculator fareCalculator = new FareCalculator();

    @InjectMocks
    private RideService rideService;

    @Test
    void testBookRide_ActiveRideExists_ThrowsBadRequestException() {
        String email = "customer@test.com";
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).email(email).build();
        CustomerProfile customer = CustomerProfile.builder().id(id).user(user).build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(customerProfileRepository.findByIdForUpdate(id)).thenReturn(Optional.of(customer));
        when(rideRepository.existsByCustomerAndStatusIn(eq(customer), anyCollection())).thenReturn(true);

        BookRideRequest request = new BookRideRequest();
        request.setPickupLatitude(12.9716);
        request.setPickupLongitude(77.5946);
        request.setDestinationLatitude(12.9250);
        request.setDestinationLongitude(77.5896);
        request.setPickupAddress("Pickup St");
        request.setDestinationAddress("Dest St");

        assertThrows(BadRequestException.class, () -> rideService.bookRide(email, request));
    }

    @Test
    void testBookRide_Success() {
        String email = "customer@test.com";
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).email(email).build();
        CustomerProfile customer = CustomerProfile.builder().id(id).name("John Customer").user(user).build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(customerProfileRepository.findByIdForUpdate(id)).thenReturn(Optional.of(customer));
        when(rideRepository.existsByCustomerAndStatusIn(eq(customer), anyCollection())).thenReturn(false);
        when(rideRepository.save(any(Ride.class))).thenAnswer(i -> {
            Ride r = (Ride) i.getArguments()[0];
            if (r.getId() == null) {
                r.setId(UUID.randomUUID());
            }
            return r;
        });

        BookRideRequest request = new BookRideRequest();
        request.setPickupLatitude(12.9716);
        request.setPickupLongitude(77.5946);
        request.setDestinationLatitude(12.9250);
        request.setDestinationLongitude(77.5896);
        request.setPickupAddress("Pickup St");
        request.setDestinationAddress("Dest St");

        RideResponse response = rideService.bookRide(email, request);

        assertNotNull(response);
        assertEquals("SEARCHING_DRIVER", response.getStatus());
        assertEquals("John Customer", response.getCustomerName());
        assertTrue(response.getTotalFare().compareTo(BigDecimal.ZERO) > 0);
        
        verify(rideRepository, times(2)).save(any(Ride.class));
        verify(driverAssignmentService).assignDriver(any(UUID.class));
    }

    @Test
    void testAcceptRide_Success() {
        String email = "driver@test.com";
        UUID driverId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();

        User user = User.builder().id(driverId).email(email).build();
        DriverProfile driver = DriverProfile.builder().id(driverId).name("John Driver").user(user).build();
        Ride ride = Ride.builder()
                .id(rideId)
                .customer(CustomerProfile.builder().name("John Customer").build())
                .status(RideStatus.DRIVER_ASSIGNED)
                .driver(driver)
                .driverRespondDeadline(LocalDateTime.now().plusSeconds(10))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(driverProfileRepository.findById(driverId)).thenReturn(Optional.of(driver));
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));
        when(rideRepository.save(any(Ride.class))).thenAnswer(i -> i.getArguments()[0]);

        RideResponse response = rideService.acceptRide(email, rideId);

        assertNotNull(response);
        assertEquals("DRIVER_ACCEPTED", response.getStatus());
        assertNull(response.getDriverRespondDeadline());
        verify(rideRepository).save(ride);
    }

    @Test
    void testAcceptRide_DeadlineExpired_ThrowsBadRequestException() {
        String email = "driver@test.com";
        UUID driverId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();

        User user = User.builder().id(driverId).email(email).build();
        DriverProfile driver = DriverProfile.builder().id(driverId).user(user).build();
        Ride ride = Ride.builder()
                .id(rideId)
                .status(RideStatus.DRIVER_ASSIGNED)
                .driver(driver)
                .driverRespondDeadline(LocalDateTime.now().minusSeconds(1))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(driverProfileRepository.findById(driverId)).thenReturn(Optional.of(driver));
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));

        assertThrows(BadRequestException.class, () -> rideService.acceptRide(email, rideId));
    }

    @Test
    void testCompleteRide_Success() {
        String email = "driver@test.com";
        UUID driverId = UUID.randomUUID();
        UUID rideId = UUID.randomUUID();

        User user = User.builder().id(driverId).email(email).build();
        DriverProfile driver = DriverProfile.builder().id(driverId).user(user).build();
        Ride ride = Ride.builder()
                .id(rideId)
                .customer(CustomerProfile.builder().name("John Customer").build())
                .status(RideStatus.RIDE_STARTED)
                .driver(driver)
                .totalFare(new BigDecimal("15.00"))
                .build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(driverProfileRepository.findById(driverId)).thenReturn(Optional.of(driver));
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));
        when(rideRepository.save(any(Ride.class))).thenAnswer(i -> i.getArguments()[0]);

        RideResponse response = rideService.completeRide(email, rideId, PaymentMethod.CARD);

        assertNotNull(response);
        assertEquals("RIDE_COMPLETED", response.getStatus());
        verify(paymentRepository).save(any(Payment.class));
        verify(rideRepository).save(ride);
    }
}
