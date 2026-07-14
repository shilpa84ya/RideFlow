package com.rideflow.api.ride;

import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class DriverAssignmentServiceTest {

    @Mock
    private RideRepository rideRepository;
    @Mock
    private DriverProfileRepository driverProfileRepository;
    @Mock
    private RideRejectionRepository rideRejectionRepository;

    @InjectMocks
    private DriverAssignmentService driverAssignmentService;

    @Test
    void testTryAssignDriver_DriverNotOnline_ReturnsFalse() {
        UUID rideId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        DriverProfile driver = DriverProfile.builder().id(driverId).status(DriverStatus.OFFLINE).build();

        when(driverProfileRepository.findByIdForUpdate(driverId)).thenReturn(Optional.of(driver));

        boolean result = driverAssignmentService.tryAssignDriver(rideId, driverId);

        assertFalse(result);
        verify(rideRepository, never()).save(any(Ride.class));
    }

    @Test
    void testTryAssignDriver_Success() {
        UUID rideId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        DriverProfile driver = DriverProfile.builder().id(driverId).status(DriverStatus.ONLINE).build();
        Ride ride = Ride.builder().id(rideId).status(RideStatus.SEARCHING_DRIVER).build();

        when(driverProfileRepository.findByIdForUpdate(driverId)).thenReturn(Optional.of(driver));
        when(rideRepository.findById(rideId)).thenReturn(Optional.of(ride));

        boolean result = driverAssignmentService.tryAssignDriver(rideId, driverId);

        assertTrue(result);
        assertEquals(RideStatus.DRIVER_ASSIGNED, ride.getStatus());
        assertEquals(driver, ride.getDriver());
        assertNotNull(ride.getDriverRespondDeadline());
        verify(rideRepository).save(ride);
    }
}
