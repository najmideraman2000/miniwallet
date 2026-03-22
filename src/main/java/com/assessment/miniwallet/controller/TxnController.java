package com.assessment.miniwallet.controller;

import com.assessment.miniwallet.dto.*;
import com.assessment.miniwallet.service.TxnService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * REST controller handling all financial operations for the wallet system.
 * Exposes endpoints for balance inquiries, top-ups, payments, and peer-to-peer transfers.
 */
@Slf4j
@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class TxnController {

    private final TxnService txnService;

    /**
     * Retrieves the current available balance for a specific user.
     *
     * @param userId The unique identifier of the wallet owner.
     * @return The current wallet balance.
     */
    @GetMapping("/{userId}/balance")
    public ResponseEntity<BigDecimal> getBalance(@PathVariable String userId) {
        log.info("Received request to fetch balance for userId: {}", userId);
        return ResponseEntity.ok(txnService.getBalance(userId));
    }

    /**
     * Processes a top-up (credit) operation to add funds to a user's wallet.
     *
     * @param userId  The unique identifier of the wallet owner.
     * @param request Contains the top-up amount.
     * @return A transaction receipt detailing the credit operation.
     */
    @PostMapping("/{userId}/top-up")
    public ResponseEntity<TransactionResponse> credit(@PathVariable String userId, @RequestBody CreditRequest request) {
        log.info("Received top-up request for userId: {}, amount: {}", userId, request.amount());
        return ResponseEntity.ok(txnService.credit(userId, request.amount()));
    }

    /**
     * Processes a payment (debit) operation to deduct funds from a user's wallet.
     *
     * @param userId  The unique identifier of the wallet owner.
     * @param request Contains the payment amount.
     * @return A transaction receipt detailing the debit operation.
     */
    @PostMapping("/{userId}/pay")
    public ResponseEntity<TransactionResponse> debit(@PathVariable String userId, @RequestBody DebitRequest request) {
        log.info("Received payment request for userId: {}, amount: {}", userId, request.amount());
        return ResponseEntity.ok(txnService.debit(userId, request.amount()));
    }

    /**
     * Executes a peer-to-peer transfer between two users.
     *
     * @param request Contains the source user ID, destination user ID, and transfer amount.
     * @return A transaction receipt detailing the transfer operation.
     */
    @PostMapping("/transfer")
    public ResponseEntity<TransactionResponse> transfer(@RequestBody TransferRequest request) {
        // Logging the full payload here since transfers involve two parties
        log.info("Received transfer request from userId: {} to userId: {}, amount: {}",
                request.sourceUserId(), request.destinationUserId(), request.amount());
        return ResponseEntity.ok(txnService.transfer(
                request.sourceUserId(), request.destinationUserId(), request.amount()));
    }

    /**
     * Retrieves the consolidated transaction history for a user, combining both active and archived records.
     *
     * @param userId The unique identifier of the wallet owner.
     * @return A chronologically sorted list of the user's past transactions.
     */
    @GetMapping("/{userId}/transactions")
    public ResponseEntity<List<TransactionResponse>> getTransactionHistory(@PathVariable String userId) {
        log.info("Received request to fetch transaction history for userId: {}", userId);
        return ResponseEntity.ok(txnService.getTransactionHistory(userId));
    }
}