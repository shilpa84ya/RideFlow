package com.rideflow.api.admin;

import com.rideflow.api.common.ApiResponse;
import com.rideflow.api.customer.CustomerProfileResponse;
import com.rideflow.api.driver.DriverProfileResponse;
import com.rideflow.api.ride.RideResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/customers")
    public ResponseEntity<ApiResponse<Page<CustomerProfileResponse>>> getCustomers(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<CustomerProfileResponse> response = adminService.getCustomers(PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(response, "Customers list retrieved successfully"));
    }

    @GetMapping("/drivers")
    public ResponseEntity<ApiResponse<Page<DriverProfileResponse>>> getDrivers(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<DriverProfileResponse> response = adminService.getDrivers(PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(response, "Drivers list retrieved successfully"));
    }

    @GetMapping("/rides")
    public ResponseEntity<ApiResponse<Page<RideResponse>>> getRides(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<RideResponse> response = adminService.getRides(PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(response, "Rides list retrieved successfully"));
    }

    @PostMapping("/drivers/{id}/suspend")
    public ResponseEntity<ApiResponse<DriverProfileResponse>> suspendDriver(
            @PathVariable("id") UUID id,
            @Valid @RequestBody SuspendRequest request) {
        DriverProfileResponse response = adminService.suspendDriver(id, request);
        return ResponseEntity.ok(ApiResponse.success(response, "Driver suspended successfully"));
    }

    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<PlatformStatisticsResponse>> getStatistics() {
        PlatformStatisticsResponse response = adminService.getStatistics();
        return ResponseEntity.ok(ApiResponse.success(response, "Statistics retrieved successfully"));
    }
}
