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

/**
 * Service responsible for managing user profiles.
 * Handles the creation, validation, and modification of user accounts.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    /**
     * Creates a new user profile and initializes a zero-balance wallet.
     *
     * @param id    The requested unique identifier for the user.
     * @param name  The user's full name.
     * @param email The user's email address (must be unique).
     * @return The newly created user record.
     * @throws IllegalArgumentException if the ID or email is already in use.
     */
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

        // Initialize with zero balance to prevent null pointer exceptions later
        User newUser = User.builder()
                .id(id)
                .name(name)
                .email(email)
                .balance(BigDecimal.ZERO)
                .build();

        User savedUser = userRepository.save(newUser);

        return new UserResponse(savedUser.getId(), savedUser.getName(), savedUser.getEmail(), savedUser.getBalance());
    }

    /**
     * Modifies an existing user's profile details. Only provided fields are updated.
     *
     * @param id    The ID of the user to update.
     * @param name  The new name (optional, will be ignored if null or blank).
     * @param email The new email (optional, will be verified for uniqueness if provided).
     * @return The updated user record.
     * @throws EntityNotFoundException if the user does not exist.
     * @throws IllegalArgumentException if the requested new email belongs to another user.
     */
    @Transactional
    public UserResponse updateUser(String id, String name, String email) {
        log.info("Attempting to update user with ID: {}", id);

        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Update failed: User ID {} not found", id);
                    return new EntityNotFoundException("User not found.");
                });

        // Only update email if it was actually provided in the payload and is different
        if (email != null && !email.isBlank() && !email.equals(existingUser.getEmail())) {
            // Make sure the new email isn't already taken by someone else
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