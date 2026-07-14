package com.rideflow.api.customer;

import com.rideflow.api.auth.User;
import com.rideflow.api.auth.UserRepository;
import com.rideflow.api.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {

    private final UserRepository userRepository;
    private final CustomerProfileRepository customerProfileRepository;

    public CustomerService(UserRepository userRepository, CustomerProfileRepository customerProfileRepository) {
        this.userRepository = userRepository;
        this.customerProfileRepository = customerProfileRepository;
    }

    @org.springframework.cache.annotation.Cacheable(value = "customerProfiles", key = "#email")
    @Transactional(readOnly = true)
    public CustomerProfileResponse getProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CustomerProfile profile = customerProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        return mapToResponse(profile);
    }

    @org.springframework.cache.annotation.CacheEvict(value = "customerProfiles", key = "#email")
    @Transactional
    public CustomerProfileResponse updateProfile(String email, UpdateProfileRequest request) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        CustomerProfile profile = customerProfileRepository.findById(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer profile not found"));
        
        profile.setName(request.getName());
        profile = customerProfileRepository.save(profile);
        return mapToResponse(profile);
    }

    private CustomerProfileResponse mapToResponse(CustomerProfile profile) {
        return CustomerProfileResponse.builder()
                .id(profile.getId())
                .email(profile.getUser().getEmail())
                .phone(profile.getUser().getPhone())
                .name(profile.getName())
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }
}
