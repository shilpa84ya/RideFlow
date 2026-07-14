package com.rideflow.api.admin;

import com.rideflow.api.common.exception.ResourceNotFoundException;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverProfileResponse;
import com.rideflow.api.driver.DriverStatus;
import com.rideflow.api.ride.Ride;
import com.rideflow.api.ride.RideRepository;
import com.rideflow.api.ride.RideStatus;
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
public class AdminServiceTest {

    @Mock
    private CustomerProfileRepository customerProfileRepository;
    @Mock
    private DriverProfileRepository driverProfileRepository;
    @Mock
    private RideRepository rideRepository;

    @InjectMocks
    private AdminService adminService;

    @Test
    void testSuspendDriver_Success() {
        UUID id = UUID.randomUUID();
        DriverProfile driver = DriverProfile.builder()
                .id(id)
                .name("John Driver")
                .status(DriverStatus.ONLINE)
                .user(com.rideflow.api.auth.User.builder().email("driver@test.com").phone("12345").build())
                .build();

        when(driverProfileRepository.findById(id)).thenReturn(Optional.of(driver));
        when(driverProfileRepository.save(any(DriverProfile.class))).thenAnswer(i -> i.getArguments()[0]);

        SuspendRequest request = new SuspendRequest();
        request.setReason("Violation of rules");

        DriverProfileResponse response = adminService.suspendDriver(id, request);

        assertNotNull(response);
        assertEquals("SUSPENDED", response.getStatus());
        verify(driverProfileRepository).save(driver);
    }

    @Test
    void testSuspendDriver_NotFound_ThrowsResourceNotFoundException() {
        UUID id = UUID.randomUUID();
        when(driverProfileRepository.findById(id)).thenReturn(Optional.empty());

        SuspendRequest request = new SuspendRequest();
        request.setReason("Violation of rules");

        assertThrows(ResourceNotFoundException.class, () -> adminService.suspendDriver(id, request));
    }

    @Test
    void testGetStatistics_Success() {
        when(rideRepository.count()).thenReturn(2L);
        when(customerProfileRepository.count()).thenReturn(5L);
        when(driverProfileRepository.count()).thenReturn(3L);

        Ride ride1 = Ride.builder().status(RideStatus.RIDE_COMPLETED).build();
        Ride ride2 = Ride.builder().status(RideStatus.CANCELLED).build();
        when(rideRepository.findAll()).thenReturn(java.util.List.of(ride1, ride2));

        PlatformStatisticsResponse stats = adminService.getStatistics();

        assertNotNull(stats);
        assertEquals(2, stats.getTotalRides());
        assertEquals(1, stats.getCompletedRides());
        assertEquals(1, stats.getCancelledRides());
        assertEquals(0.5, stats.getSuccessRate());
        assertEquals(0.5, stats.getCancellationRate());
    }
}
