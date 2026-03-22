package com.assessment.miniwallet.controller;

import com.assessment.miniwallet.dto.*;
import com.assessment.miniwallet.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @PostMapping("/user")
    public ResponseEntity<UserResponse> createUser(@RequestBody UserRequest request) {
        log.info("Received request to create user: {}", request.email());
        return ResponseEntity.ok(userService.createUser(request.id(), request.name(), request.email()));
    }

    @PutMapping("/update-user")
    public ResponseEntity<UserResponse> updateUser(@RequestBody UserRequest request) {
        log.info("Received request to update user: {}", request.email());
        return ResponseEntity.ok(userService.updateUser(request.id(), request.name(), request.email()));
    }
}