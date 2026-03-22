package com.assessment.miniwallet.service;

import com.assessment.miniwallet.dto.UserResponse;
import com.assessment.miniwallet.entity.User;
import com.assessment.miniwallet.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public UserResponse createUser(String id, String name, String email) {
        log.info("Creating new user with email: {}", email);

        if (userRepository.existsById(id)) {
            log.warn("Attempted to create user with duplicate ID: {}", id);
            throw new IllegalArgumentException("User ID already exists.");
        }

        if (userRepository.existsByEmail(email)) {
            log.warn("Attempted to create user with duplicate email: {}", email);
            throw new IllegalArgumentException("Email is already registered.");
        }

        User newUser = User.builder()
                .id(id)
                .name(name)
                .email(email)
                .balance(BigDecimal.ZERO)
                .build();

        User savedUser = userRepository.save(newUser);

        return new UserResponse(savedUser.getId(), savedUser.getName(), savedUser.getEmail(), savedUser.getBalance());
    }

    @Transactional
    public UserResponse updateUser(String id, String name, String email) {
        log.info("Attempting to update user with ID: {}", id);

        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Update failed: User ID {} not found", id);
                    return new EntityNotFoundException("User not found.");
                });

        if (email != null && !email.isBlank() && !email.equals(existingUser.getEmail())) {
            if (userRepository.existsByEmail(email)) {
                log.warn("Update failed: Attempted to change to a duplicate email: {}", email);
                throw new IllegalArgumentException("Email is already registered to another account.");
            }
            existingUser.setEmail(email);
        }

        if (name != null && !name.isBlank()) {
            existingUser.setName(name);
        }

        User updatedUser = userRepository.save(existingUser);

        log.info("Successfully updated user: {}", id);
        return new UserResponse(updatedUser.getId(), updatedUser.getName(), updatedUser.getEmail(), updatedUser.getBalance());
    }
}