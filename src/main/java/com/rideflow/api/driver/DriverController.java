package com.rideflow.api.driver;

import com.rideflow.api.common.ApiResponse;
import com.rideflow.api.vehicle.RegisterVehicleRequest;
import com.rideflow.api.vehicle.VehicleResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/drivers")
public class DriverController {

    private final DriverService driverService;

    public DriverController(DriverService driverService) {
        this.driverService = driverService;
    }

    @GetMapping("/profile")
    public ResponseEntity<ApiResponse<DriverProfileResponse>> getProfile(Principal principal) {
        DriverProfileResponse response = driverService.getProfile(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(response, "Profile retrieved successfully"));
    }

    @PutMapping("/profile")
    public ResponseEntity<ApiResponse<DriverProfileResponse>> updateProfile(Principal principal, @Valid @RequestBody UpdateDriverProfileRequest request) {
        DriverProfileResponse response = driverService.updateProfile(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Profile updated successfully"));
    }

    @PostMapping("/vehicle")
    public ResponseEntity<ApiResponse<VehicleResponse>> registerVehicle(Principal principal, @Valid @RequestBody RegisterVehicleRequest request) {
        VehicleResponse response = driverService.registerVehicle(principal.getName(), request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Vehicle registered successfully", HttpStatus.CREATED.value()));
    }

    @PostMapping("/online")
    public ResponseEntity<ApiResponse<DriverProfileResponse>> goOnline(Principal principal, @Valid @RequestBody UpdateLocationRequest request) {
        DriverProfileResponse response = driverService.goOnline(principal.getName(), request);
        return ResponseEntity.ok(ApiResponse.success(response, "Driver is now online"));
    }

    @PostMapping("/offline")
    public ResponseEntity<ApiResponse<DriverProfileResponse>> goOffline(Principal principal) {
        DriverProfileResponse response = driverService.goOffline(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(response, "Driver is now offline"));
    }
}
