package com.assessment.miniwallet.controller;

import com.assessment.miniwallet.dto.*;
import com.assessment.miniwallet.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for managing user profiles and onboarding.
 */
@Slf4j
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * Registers a new user in the system and initializes their wallet.
     *
     * @param request Contains the user's ID, name, and email.
     * @return The created user profile with an initial balance of zero.
     */
    @PostMapping("/user")
    public ResponseEntity<UserResponse> createUser(@RequestBody UserRequest request) {
        log.info("Received request to create user: {}", request.email());
        return ResponseEntity.ok(userService.createUser(request.id(), request.name(), request.email()));
    }

    /**
     * Updates an existing user's profile information.
     *
     * @param request Contains the user's ID and the updated name and/or email.
     * @return The updated user profile.
     */
    @PutMapping("/update-user")
    public ResponseEntity<UserResponse> updateUser(@RequestBody UserRequest request) {
        log.info("Received request to update user: {}", request.email());
        return ResponseEntity.ok(userService.updateUser(request.id(), request.name(), request.email()));
    }
}