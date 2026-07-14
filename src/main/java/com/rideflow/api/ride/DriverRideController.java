package com.rideflow.api.ride;

import com.rideflow.api.common.ApiResponse;
import com.rideflow.api.payment.CompleteRideRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/drivers/rides")
public class DriverRideController {

    private final RideService rideService;

    public DriverRideController(RideService rideService) {
        this.rideService = rideService;
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ApiResponse<RideResponse>> acceptRide(Principal principal, @PathVariable("id") UUID id) {
        RideResponse response = rideService.acceptRide(principal.getName(), id);
        return ResponseEntity.ok(ApiResponse.success(response, "Ride accepted successfully"));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<RideResponse>> rejectRide(Principal principal, @PathVariable("id") UUID id) {
        RideResponse response = rideService.rejectRide(principal.getName(), id);
        return ResponseEntity.ok(ApiResponse.success(response, "Ride rejected successfully"));
    }

    @PostMapping("/{id}/arrive")
    public ResponseEntity<ApiResponse<RideResponse>> arriveAtPickup(Principal principal, @PathVariable("id") UUID id) {
        RideResponse response = rideService.arriveAtPickup(principal.getName(), id);
        return ResponseEntity.ok(ApiResponse.success(response, "Arrived at pickup location"));
    }

    @PostMapping("/{id}/start")
    public ResponseEntity<ApiResponse<RideResponse>> startRide(Principal principal, @PathVariable("id") UUID id) {
        RideResponse response = rideService.startRide(principal.getName(), id);
        return ResponseEntity.ok(ApiResponse.success(response, "Ride started successfully"));
    }

    @PostMapping("/{id}/complete")
    public ResponseEntity<ApiResponse<RideResponse>> completeRide(
            Principal principal,
            @PathVariable("id") UUID id,
            @Valid @RequestBody CompleteRideRequest request) {
        RideResponse response = rideService.completeRide(principal.getName(), id, request.getPaymentMethod());
        return ResponseEntity.ok(ApiResponse.success(response, "Ride completed successfully"));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<Page<RideResponse>>> getHistory(
            Principal principal,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size) {
        Page<RideResponse> history = rideService.getDriverHistory(principal.getName(), PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.success(history, "Driver ride history retrieved successfully"));
    }

    @GetMapping("/current")
    public ResponseEntity<ApiResponse<RideResponse>> getCurrentRide(Principal principal) {
        RideResponse response = rideService.getCurrentDriverRide(principal.getName());
        return ResponseEntity.ok(ApiResponse.success(response, "Current active driver ride retrieved successfully"));
    }
}
