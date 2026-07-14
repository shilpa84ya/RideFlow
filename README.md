# RideFlow

RideFlow is a production-ready ride booking backend built with **Java 21** and **Spring Boot 3.x**. The project is designed with clean architecture principles, featuring advanced concurrency controls, real-time nearest-driver calculations, caching optimization, and secure user authentication.

---

## 🚀 Key Features

*   **Clean Architecture**: Structured using a package-by-feature design pattern.
*   **Robust Security**: Built with Spring Security, JWT authentication, and Refresh Token rotation.
*   **Concurrency & Locking**: Pessimistic write locking on driver assignment to prevent double-booking.
*   **Real-time Matching**: Efficient coordinate-based native queries using the Haversine formula with dynamic search radius expansion.
*   **Optimized Performance**: Cache-Aside pattern implemented with Redis for profile caching and automatic eviction.
*   **State Machine Validation**: Entity-level validation for all ride state transitions.
*   **Containerized Deployment**: Pre-configured environment with Docker Compose for PostgreSQL, Redis, and the Application.

---

## 🛠️ Tech Stack

*   **Language**: Java 21
*   **Framework**: Spring Boot 3.x
*   **Security**: Spring Security & JWT (HMAC-SHA256)
*   **Database**: PostgreSQL
*   **ORM**: Spring Data JPA
*   **Caching**: Redis
*   **Build Tool**: Gradle
*   **Deployment**: Docker, Docker Compose
*   **Documentation**: Swagger/OpenAPI 3
*   **Testing**: JUnit 5, Mockito, Spring Boot Test

---

## 📦 Package Architecture (Package-by-Feature)

The application code is organized under `com.rideflow.api` using package-by-feature layout for high maintainability:

*   [`auth`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/auth): Controllers, services, and DTOs for registration, login, token refresh, and logout.
*   [`customer`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/customer): Profile management, booking requests, cancel ride, and history endpoints.
*   [`driver`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/driver): Profile management, vehicle registration, location updating, online/offline toggling, and ride handling.
*   [`vehicle`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/vehicle): Driver vehicle association entity.
*   [`ride`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/ride): Core ride lifecycle service, entity, state validations, and nearest-driver calculations.
*   [`payment`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/payment): Cash, UPI, and Card checkout generation and records.
*   [`notification`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/notification): Mock for in-app notification dispatcher.
*   [`admin`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/admin): Operations dashboard, driver suspension, and statistics queries.
*   [`common`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/common): Global configuration, generic error handler, response wrapper, and utilities.
*   [`config`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/config): Security, database, and Redis caching configurations.
*   [`security`](file:///Users/shilpa/RideFlow/src/main/java/com/rideflow/api/security): JWT filter, security entry points, and authentication handlers.

---

## 💾 Database Schema

The relational database schema is structured in Third Normal Form (3NF) containing the following main entities:
*   `users`: Base authentication details (email, phone, password_hash, role, is_active).
*   `customer_profiles`: Customer specific details.
*   `driver_profiles`: Driver specific details including latitude, longitude, and status.
*   `vehicles`: Vehicle information assigned to a driver.
*   `rides`: Ride information (fare, coordinates, driver/customer IDs, status, deadlines).
*   `payments`: Payment transactions linked to rides.
*   `refresh_tokens`: Tokens for refresh rotation flow.

---

## 🚦 Ride State Machine & Transitions

Ride states transition according to the following strict flow:
```
[REQUESTED] ----> [SEARCHING_DRIVER] ----> [DRIVER_ASSIGNED] ----> [DRIVER_ACCEPTED] ----> [DRIVER_ARRIVING] ----> [RIDE_STARTED] ----> [RIDE_COMPLETED]
     |                   |                        |                      |                        |
     v                   v                        v                      v                        v
[CANCELLED]         [CANCELLED] / [FAILED]   [SEARCHING_DRIVER]     [CANCELLED]              [CANCELLED]
                                              (on reject/timeout)
```

---

## ⚡ Concurrency & Dynamic Driver Assignment

1.  **Idempotent Ride Creation**: Restricts customers to a single active ride via database constraints (`unique_active_customer_ride`).
2.  **Pessimistic Write Locking**: Candidates are locked (`SELECT FOR UPDATE`) during driver matching to prevent race conditions where multiple customers attempt to book the same driver.
3.  **Radius Expansion Algorithm**:
    *   Finds online, unassigned drivers within **3 km**.
    *   If none are found, expands radius by **2 km** increments up to a maximum of **10 km** (3 km, 5 km, 7 km, 9 km, 10 km).
    *   If no drivers are found, transitions to `FAILED` and notifies the customer.
4.  **Timeout Scheduler**: A background task runs every 10 seconds to release driver locking and revert the state back to `SEARCHING_DRIVER` if a driver fails to respond within the 20-second deadline.

---

## 💰 Fare Calculation

$$\text{Total Fare} = \text{Base Fare} + (\text{Distance (km)} \times \text{Distance Rate}) + (\text{Duration (min)} \times \text{Time Rate})$$

*   Base Fare: **$5.00**
*   Distance Rate: **$1.50 per km**
*   Time Rate: **$0.20 per minute**
*   Minimum Fare: **$5.00**

---

## 🔌 API Endpoints Summary

### Authentication
*   `POST /api/v1/auth/register/customer` - Customer Registration
*   `POST /api/v1/auth/register/driver` - Driver Registration
*   `POST /api/v1/auth/login` - User Login
*   `POST /api/v1/auth/refresh` - Refresh Token rotation
*   `POST /api/v1/auth/logout` - User Logout

### Customer Endpoints
*   `GET /api/v1/customers/profile` - Get Profile
*   `PUT /api/v1/customers/profile` - Update Profile
*   `POST /api/v1/customers/rides` - Book a Ride
*   `POST /api/v1/customers/rides/{id}/cancel` - Cancel active ride
*   `GET /api/v1/customers/rides/current` - Get current active ride
*   `GET /api/v1/customers/rides/history` - Ride history

### Driver Endpoints
*   `GET /api/v1/drivers/profile` - Get Profile
*   `PUT /api/v1/drivers/profile` - Update Profile
*   `POST /api/v1/drivers/vehicle` - Register Vehicle
*   `POST /api/v1/drivers/online` - Set Online (Updates location)
*   `POST /api/v1/drivers/offline` - Set Offline
*   `POST /api/v1/drivers/rides/{id}/accept` - Accept assigned ride
*   `POST /api/v1/drivers/rides/{id}/reject` - Reject assigned ride
*   `POST /api/v1/drivers/rides/{id}/start` - Start the ride
*   `POST /api/v1/drivers/rides/{id}/complete` - Complete the ride
*   `GET /api/v1/drivers/rides/history` - Ride history

### Admin Endpoints
*   `GET /api/v1/admin/customers` - View all customers
*   `GET /api/v1/admin/drivers` - View all drivers
*   `POST /api/v1/admin/drivers/{id}/suspend` - Suspend a driver
*   `GET /api/v1/admin/rides` - View all rides
*   `GET /api/v1/admin/statistics` - Platform dashboard statistics

---

## 🐳 Running the Project locally

### Prerequisites
*   Java 21 installed.
*   Docker & Docker Compose installed.

### Setup and Build
1.  Spin up the PostgreSQL and Redis containers:
    ```bash
    docker-compose up -d
    ```
2.  Build the project with Gradle:
    ```bash
    ./gradlew build
    ```
3.  Run the application:
    ```bash
    ./gradlew bootRun
    ```
