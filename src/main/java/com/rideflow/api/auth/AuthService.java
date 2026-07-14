package com.rideflow.api.auth;

import com.rideflow.api.common.exception.BadRequestException;
import com.rideflow.api.common.exception.ConflictException;
import com.rideflow.api.common.exception.ResourceNotFoundException;
import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.security.JwtUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final DriverProfileRepository driverProfileRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuthenticationManager authenticationManager;

    @Value("${app.jwt.refresh-expiration-ms}")
    private long refreshExpirationMs;

    public AuthService(UserRepository userRepository,
                       CustomerProfileRepository customerProfileRepository,
                       DriverProfileRepository driverProfileRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils,
                       AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.driverProfileRepository = driverProfileRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.authenticationManager = authenticationManager;
    }

    @Transactional
    public AuthResponse registerCustomer(CustomerRegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email is already registered");
        }
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new ConflictException("Phone number is already registered");
        }

        User user = User.builder()
                .email(request.getEmail())
                .phone(request.getPhone())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.CUSTOMER)
                .build();
        user = userRepository.save(user);

        CustomerProfile customerProfile = CustomerProfile.builder()
                .user(user)
                .name(request.getName())
                .build();
        customerProfileRepository.save(customerProfile);

        String accessToken = jwtUtils.generateToken(user.getEmail(), user.getRole().name());
        RefreshToken refreshToken = createRefreshToken(user);

        return buildAuthResponse(accessToken, refreshToken.getToken(), user, request.getName());
    }

    @Transactional
    public AuthResponse registerDriver(DriverRegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new ConflictException("Email is already registered");
        }
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new ConflictException("Phone number is already registered");
        }

        User user = User.builder()
                .email(request.getEmail())
                .phone(request.getPhone())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(Role.DRIVER)
                .build();
        user = userRepository.save(user);

        DriverProfile driverProfile = DriverProfile.builder()
                .user(user)
                .name(request.getName())
                .build();
        driverProfileRepository.save(driverProfile);

        String accessToken = jwtUtils.generateToken(user.getEmail(), user.getRole().name());
        RefreshToken refreshToken = createRefreshToken(user);

        return buildAuthResponse(accessToken, refreshToken.getToken(), user, request.getName());
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword())
        );

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        String name = "";
        if (user.getRole() == Role.CUSTOMER) {
            name = customerProfileRepository.findById(user.getId())
                    .map(CustomerProfile::getName)
                    .orElse("");
        } else if (user.getRole() == Role.DRIVER) {
            name = driverProfileRepository.findById(user.getId())
                    .map(DriverProfile::getName)
                    .orElse("");
        } else {
            name = "Admin";
        }

        String accessToken = jwtUtils.generateToken(user.getEmail(), user.getRole().name());
        RefreshToken refreshToken = createRefreshToken(user);

        return buildAuthResponse(accessToken, refreshToken.getToken(), user, name);
    }

    @Transactional
    public TokenRefreshResponse refreshToken(String tokenStr) {
        RefreshToken oldToken = refreshTokenRepository.findByToken(tokenStr)
                .orElseThrow(() -> new BadRequestException("Invalid refresh token"));

        if (oldToken.getExpiryDate().isBefore(Instant.now())) {
            refreshTokenRepository.delete(oldToken);
            throw new BadRequestException("Refresh token has expired. Please log in again");
        }

        User user = oldToken.getUser();
        
        // Refresh Token Rotation (RTR)
        refreshTokenRepository.delete(oldToken);
        
        RefreshToken newToken = createRefreshToken(user);
        String accessToken = jwtUtils.generateToken(user.getEmail(), user.getRole().name());

        return TokenRefreshResponse.builder()
                .accessToken(accessToken)
                .refreshToken(newToken.getToken())
                .build();
    }

    @Transactional
    public void logout(String tokenStr) {
        refreshTokenRepository.deleteByToken(tokenStr);
    }

    private RefreshToken createRefreshToken(User user) {
        // Enforce single active session per user by deleting existing tokens
        refreshTokenRepository.deleteByUser(user);

        String token = UUID.randomUUID().toString();
        RefreshToken refreshToken = RefreshToken.builder()
                .user(user)
                .token(token)
                .expiryDate(Instant.now().plusMillis(refreshExpirationMs))
                .build();
        return refreshTokenRepository.save(refreshToken);
    }

    private AuthResponse buildAuthResponse(String accessToken, String refreshToken, User user, String name) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .user(AuthResponse.UserDetailsDto.builder()
                        .id(user.getId())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .role(user.getRole().name())
                        .name(name)
                        .build())
                .build();
    }
}
