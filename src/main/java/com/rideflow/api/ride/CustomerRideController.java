package com.rideflow.api.ride;

import com.rideflow.api.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers/rides")
public class CustomerRideController {

    private final RideService rideService;

    public CustomerRideController(RideService rideService) {
        this.rideService = rideService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RideResponse>> bookRide(Principal principal, @Valid @RequestBody BookRideRequest request) {
        RideResponse response = rideService.bookRide(principal.getName(), request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Ride booked successfully, searching for drivers", HttpStatus.CREATED.value()));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<RideResponse>> cancelRide(Principal principal, @PathVariable("id") UUID id) {
        RideResponse response = rideService.cancelRide(principal.getName(), id);
        return ResponseEntity.ok(ApiResponse.success(response, "Ride cancelled successfully"));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<Page<RideResponse>>> getHistory(
            Principal principal,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<RideResponse> history = rideService.getCustomerHistory(principal.getName(), PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(history, "Ride history retrieved successfully"));
    }

    @GetMapping("/current")
    public ResponseEntity<ApiResponse<RideResponse>> getCurrentRide(Principal principal) {
        RideResponse response = rideService.getCurrentCustomerRide(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(response, "Current active ride retrieved successfully"));
    }
}
