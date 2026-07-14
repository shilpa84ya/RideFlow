package com.rideflow.api.ride;

import com.rideflow.api.auth.User;
import com.rideflow.api.auth.UserRepository;
import com.rideflow.api.auth.Role;
import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.driver.DriverStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
public class ConcurrencyIntegrationTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CustomerProfileRepository customerProfileRepository;
    @Autowired
    private DriverProfileRepository driverProfileRepository;
    @Autowired
    private RideRepository rideRepository;
    @Autowired
    private DriverAssignmentService driverAssignmentService;
    @Autowired
    private RideService rideService;
    @Autowired
    private TransactionTemplate transactionTemplate;

    @AfterEach
    void cleanUp() {
        rideRepository.deleteAll();
        customerProfileRepository.deleteAll();
        driverProfileRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void testConcurrentBookingsForSameCustomer() throws InterruptedException, ExecutionException {
        // Setup a customer in a single transaction
        final String email = "concurrent.customer@test.com";
        transactionTemplate.execute(status -> {
            User user = User.builder()
                    .email(email)
                    .phone("+9999999999")
                    .passwordHash("password")
                    .role(Role.CUSTOMER)
                    .build();
            user = userRepository.save(user);

            CustomerProfile customer = CustomerProfile.builder()
                    .user(user)
                    .name("Concurrent Customer")
                    .build();
            customerProfileRepository.save(customer);
            return null;
        });

        BookRideRequest request = new BookRideRequest();
        request.setPickupLatitude(12.9716);
        request.setPickupLongitude(77.5946);
        request.setDestinationLatitude(12.9250);
        request.setDestinationLongitude(77.5896);
        request.setPickupAddress("Pickup St");
        request.setDestinationAddress("Dest St");

        int threadCount = 5;
        ExecutorService executorService = Executors.newFixedThreadPool(threadCount);
        List<Callable<Boolean>> tasks = new ArrayList<>();
        
        for (int i = 0; i < threadCount; i++) {
            tasks.add(() -> {
                try {
                    rideService.bookRide(email, request);
                    return true;
                } catch (Exception e) {
                    return false;
                }
            });
        }

        List<Future<Boolean>> futures = executorService.invokeAll(tasks);
        int successCount = 0;
        int failureCount = 0;

        for (Future<Boolean> future : futures) {
            if (future.get()) {
                successCount++;
            } else {
                failureCount++;
            }
        }

        executorService.shutdown();

        // Only exactly 1 booking should succeed, other 4 must fail because customer cannot have multiple active rides
        assertEquals(1, successCount);
        assertEquals(4, failureCount);
    }

    @Test
    void testConcurrentDriverAssignmentToMultipleRides() throws InterruptedException, ExecutionException {
        // Setup driver and rides in a single transaction
        final List<UUID> ids = transactionTemplate.execute(status -> {
            // 1. Create a driver
            User driverUser = User.builder()
                    .email("concurrent.driver@test.com")
                    .phone("+888888888")
                    .passwordHash("password")
                    .role(Role.DRIVER)
                    .build();
            driverUser = userRepository.save(driverUser);

            DriverProfile driver = DriverProfile.builder()
                    .user(driverUser)
                    .name("Concurrent Driver")
                    .status(DriverStatus.ONLINE)
                    .build();
            driver = driverProfileRepository.save(driver);

            // 2. Create customers
            User custUser1 = userRepository.save(User.builder().email("cust1@test.com").phone("111").passwordHash("p").role(Role.CUSTOMER).build());
            CustomerProfile cust1 = customerProfileRepository.save(CustomerProfile.builder().user(custUser1).name("Cust 1").build());
            
            User custUser2 = userRepository.save(User.builder().email("cust2@test.com").phone("222").passwordHash("p").role(Role.CUSTOMER).build());
            CustomerProfile cust2 = customerProfileRepository.save(CustomerProfile.builder().user(custUser2).name("Cust 2").build());

            // 3. Create rides
            Ride ride1 = rideRepository.save(Ride.builder()
                    .customer(cust1)
                    .status(RideStatus.SEARCHING_DRIVER)
                    .pickupLatitude(12.9716)
                    .pickupLongitude(77.5946)
                    .destinationLatitude(12.9250)
                    .destinationLongitude(77.5896)
                    .pickupAddress("A")
                    .destinationAddress("B")
                    .baseFare(BigDecimal.TEN)
                    .distanceFare(BigDecimal.ZERO)
                    .timeFare(BigDecimal.ZERO)
                    .totalFare(BigDecimal.TEN)
                    .build());

            Ride ride2 = rideRepository.save(Ride.builder()
                    .customer(cust2)
                    .status(RideStatus.SEARCHING_DRIVER)
                    .pickupLatitude(12.9716)
                    .pickupLongitude(77.5946)
                    .destinationLatitude(12.9250)
                    .destinationLongitude(77.5896)
                    .pickupAddress("A")
                    .destinationAddress("B")
                    .baseFare(BigDecimal.TEN)
                    .distanceFare(BigDecimal.ZERO)
                    .timeFare(BigDecimal.ZERO)
                    .totalFare(BigDecimal.TEN)
                    .build());

            return List.of(ride1.getId(), ride2.getId(), driver.getId());
        });

        assertNotNull(ids);
        UUID r1Id = ids.get(0);
        UUID r2Id = ids.get(1);
        UUID dId = ids.get(2);

        int threadCount = 2;
        ExecutorService executorService = Executors.newFixedThreadPool(threadCount);

        // Launch concurrent threads attempting to assign the same driver to both rides
        Callable<Boolean> task1 = () -> driverAssignmentService.tryAssignDriver(r1Id, dId);
        Callable<Boolean> task2 = () -> driverAssignmentService.tryAssignDriver(r2Id, dId);

        List<Future<Boolean>> futures = executorService.invokeAll(List.of(task1, task2));
        
        boolean r1Success = futures.get(0).get();
        boolean r2Success = futures.get(1).get();

        executorService.shutdown();

        // Exactly one assignment should return true, and the other should return false
        assertTrue(r1Success || r2Success);
        assertNotEquals(r1Success, r2Success);
    }
}
