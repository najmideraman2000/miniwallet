package com.assessment.miniwallet.service;

import com.assessment.miniwallet.dto.TransactionResponse;
import com.assessment.miniwallet.dto.UserResponse;
import com.assessment.miniwallet.entity.TxnHistory;
import com.assessment.miniwallet.entity.User;
import com.assessment.miniwallet.entity.TxnMaster;
import com.assessment.miniwallet.enums.TransactionCategory;
import com.assessment.miniwallet.enums.TransactionStatus;
import com.assessment.miniwallet.enums.TransactionType;
import com.assessment.miniwallet.exception.InsufficientFundsException;
import com.assessment.miniwallet.repository.TxnHistoryRepository;
import com.assessment.miniwallet.repository.TxnMasterRepository;
import com.assessment.miniwallet.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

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
}