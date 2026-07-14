package com.rideflow.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableCaching
@org.springframework.scheduling.annotation.EnableAsync
public class RideFlowApplication {
    public static void main(String[] args) {
        SpringApplication.run(RideFlowApplication.class, args);
    }
}
