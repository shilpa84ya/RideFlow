package com.rideflow.api.driver;

import com.rideflow.api.auth.User;
import com.rideflow.api.auth.UserRepository;
import com.rideflow.api.common.exception.BadRequestException;
import com.rideflow.api.common.exception.ConflictException;
import com.rideflow.api.vehicle.RegisterVehicleRequest;
import com.rideflow.api.vehicle.Vehicle;
import com.rideflow.api.vehicle.VehicleRepository;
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
public class DriverServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private DriverProfileRepository driverProfileRepository;
    @Mock
    private VehicleRepository vehicleRepository;

    @InjectMocks
    private DriverService driverService;

    @Test
    void testGoOnline_NoVehicle_ThrowsBadRequestException() {
        String email = "driver@test.com";
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).email(email).build();
        DriverProfile profile = DriverProfile.builder().id(id).user(user).build(); // No vehicle

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(driverProfileRepository.findById(id)).thenReturn(Optional.of(profile));

        UpdateLocationRequest request = new UpdateLocationRequest();
        request.setLatitude(12.9716);
        request.setLongitude(77.5946);

        assertThrows(BadRequestException.class, () -> driverService.goOnline(email, request));
    }

    @Test
    void testGoOnline_Success() {
        String email = "driver@test.com";
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).email(email).build();
        DriverProfile profile = DriverProfile.builder().id(id).user(user).build();
        Vehicle vehicle = Vehicle.builder().id(UUID.randomUUID()).driverProfile(profile).build();
        profile.setVehicle(vehicle);

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(driverProfileRepository.findById(id)).thenReturn(Optional.of(profile));
        when(driverProfileRepository.save(any(DriverProfile.class))).thenAnswer(i -> i.getArguments()[0]);

        UpdateLocationRequest request = new UpdateLocationRequest();
        request.setLatitude(12.9716);
        request.setLongitude(77.5946);

        DriverProfileResponse response = driverService.goOnline(email, request);

        assertNotNull(response);
        assertEquals("ONLINE", response.getStatus());
        assertEquals(12.9716, response.getLatitude());
        assertEquals(77.5946, response.getLongitude());
    }

    @Test
    void testRegisterVehicle_DuplicateLicensePlate_ThrowsConflictException() {
        String email = "driver@test.com";
        UUID id = UUID.randomUUID();
        User user = User.builder().id(id).email(email).build();
        DriverProfile profile = DriverProfile.builder().id(id).user(user).build();

        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        when(driverProfileRepository.findById(id)).thenReturn(Optional.of(profile));
        when(vehicleRepository.existsByLicensePlate("KA-01-AB-1234")).thenReturn(true);

        RegisterVehicleRequest request = new RegisterVehicleRequest();
        request.setMake("Toyota");
        request.setModel("Prius");
        request.setLicensePlate("KA-01-AB-1234");
        request.setColor("White");

        assertThrows(ConflictException.class, () -> driverService.registerVehicle(email, request));
    }
}
