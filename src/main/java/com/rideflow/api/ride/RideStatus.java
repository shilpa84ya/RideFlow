package com.rideflow.api.ride;

public enum RideStatus {
    REQUESTED,
    SEARCHING_DRIVER,
    DRIVER_ASSIGNED,
    DRIVER_ACCEPTED,
    DRIVER_ARRIVING,
    RIDE_STARTED,
    RIDE_COMPLETED,
    CANCELLED,
    FAILED
}
