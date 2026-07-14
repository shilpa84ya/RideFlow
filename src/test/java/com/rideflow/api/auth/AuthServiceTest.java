package com.rideflow.api.auth;

import com.rideflow.api.common.exception.ConflictException;
import com.rideflow.api.customer.CustomerProfile;
import com.rideflow.api.customer.CustomerProfileRepository;
import com.rideflow.api.driver.DriverProfile;
import com.rideflow.api.driver.DriverProfileRepository;
import com.rideflow.api.security.JwtUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private CustomerProfileRepository customerProfileRepository;
    @Mock
    private DriverProfileRepository driverProfileRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtUtils jwtUtils;
    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(authService, "refreshExpirationMs", 604800000L);
    }

    @Test
    void testRegisterCustomer_Success() {
        CustomerRegisterRequest request = new CustomerRegisterRequest();
        request.setEmail("customer@test.com");
        request.setPhone("+1234567890");
        request.setPassword("Password123!");
        request.setName("John Customer");

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userRepository.existsByPhone(request.getPhone())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encodedPassword");

        User savedUser = User.builder()
                .id(UUID.randomUUID())
                .email(request.getEmail())
                .phone(request.getPhone())
                .passwordHash("encodedPassword")
                .role(Role.CUSTOMER)
                .build();
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        CustomerProfile savedProfile = CustomerProfile.builder()
                .user(savedUser)
                .name(request.getName())
                .build();
        when(customerProfileRepository.save(any(CustomerProfile.class))).thenReturn(savedProfile);

        when(jwtUtils.generateToken(savedUser.getEmail(), savedUser.getRole().name())).thenReturn("accessToken");
        
        RefreshToken savedRefreshToken = RefreshToken.builder()
                .user(savedUser)
                .token(UUID.randomUUID().toString())
                .expiryDate(Instant.now().plusSeconds(600))
                .build();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(savedRefreshToken);

        AuthResponse response = authService.registerCustomer(request);

        assertNotNull(response);
        assertEquals("accessToken", response.getAccessToken());
        assertEquals(savedRefreshToken.getToken(), response.getRefreshToken());
        assertEquals("John Customer", response.getUser().getName());
        assertEquals("CUSTOMER", response.getUser().getRole());
        
        verify(userRepository).save(any(User.class));
        verify(customerProfileRepository).save(any(CustomerProfile.class));
    }

    @Test
    void testRegisterCustomer_DuplicateEmail_ThrowsConflictException() {
        CustomerRegisterRequest request = new CustomerRegisterRequest();
        request.setEmail("customer@test.com");
        request.setPhone("+1234567890");

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.registerCustomer(request));
        
        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void testRegisterDriver_Success() {
        DriverRegisterRequest request = new DriverRegisterRequest();
        request.setEmail("driver@test.com");
        request.setPhone("+1234567890");
        request.setPassword("Password123!");
        request.setName("John Driver");

        when(userRepository.existsByEmail(request.getEmail())).thenReturn(false);
        when(userRepository.existsByPhone(request.getPhone())).thenReturn(false);
        when(passwordEncoder.encode(request.getPassword())).thenReturn("encodedPassword");

        User savedUser = User.builder()
                .id(UUID.randomUUID())
                .email(request.getEmail())
                .phone(request.getPhone())
                .passwordHash("encodedPassword")
                .role(Role.DRIVER)
                .build();
        when(userRepository.save(any(User.class))).thenReturn(savedUser);

        DriverProfile savedProfile = DriverProfile.builder()
                .user(savedUser)
                .name(request.getName())
                .build();
        when(driverProfileRepository.save(any(DriverProfile.class))).thenReturn(savedProfile);

        when(jwtUtils.generateToken(savedUser.getEmail(), savedUser.getRole().name())).thenReturn("accessToken");
        
        RefreshToken savedRefreshToken = RefreshToken.builder()
                .user(savedUser)
                .token(UUID.randomUUID().toString())
                .expiryDate(Instant.now().plusSeconds(600))
                .build();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(savedRefreshToken);

        AuthResponse response = authService.registerDriver(request);

        assertNotNull(response);
        assertEquals("accessToken", response.getAccessToken());
        assertEquals(savedRefreshToken.getToken(), response.getRefreshToken());
        assertEquals("John Driver", response.getUser().getName());
        assertEquals("DRIVER", response.getUser().getRole());
        
        verify(userRepository).save(any(User.class));
        verify(driverProfileRepository).save(any(DriverProfile.class));
    }

    @Test
    void testLogin_Success() {
        LoginRequest request = new LoginRequest();
        request.setEmail("customer@test.com");
        request.setPassword("Password123!");

        User user = User.builder()
                .id(UUID.randomUUID())
                .email(request.getEmail())
                .role(Role.CUSTOMER)
                .build();

        when(userRepository.findByEmail(request.getEmail())).thenReturn(Optional.of(user));
        when(customerProfileRepository.findById(user.getId())).thenReturn(Optional.of(
                CustomerProfile.builder().name("John Customer").build()
        ));
        when(jwtUtils.generateToken(user.getEmail(), user.getRole().name())).thenReturn("accessToken");

        RefreshToken savedRefreshToken = RefreshToken.builder()
                .user(user)
                .token(UUID.randomUUID().toString())
                .build();
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenReturn(savedRefreshToken);

        AuthResponse response = authService.login(request);

        assertNotNull(response);
        assertEquals("accessToken", response.getAccessToken());
        assertEquals("John Customer", response.getUser().getName());
        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
    }
}
