package com.assessment.miniwallet.service;

import com.assessment.miniwallet.dto.TransactionResponse;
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

/**
 * Core financial engine responsible for processing wallet transactions.
 * Manages balance updates, peer-to-peer transfers, and ledger maintenance.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TxnService {

    private final UserRepository userRepository;
    private final TxnMasterRepository txnMasterRepository;
    private final TxnHistoryRepository txnHistoryRepository;

    /**
     * Retrieves the current balance for a validated user.
     *
     * @param userId The ID of the user.
     * @return The user's current wallet balance.
     * @throws EntityNotFoundException if the user does not exist.
     */
    public BigDecimal getBalance(String userId) {
        return getUser(userId).getBalance();
    }

    /**
     * Adds funds to a user's wallet and records a top-up transaction.
     *
     * @param userId The ID of the account receiving the funds.
     * @param amount The value to be added.
     * @return A transaction receipt.
     */
    @Transactional
    public TransactionResponse credit(String userId, BigDecimal amount) {
        log.info("Initiating CREDIT for userId: {}, amount: {}", userId, amount);
        User user = getUser(userId);

        TxnMaster transaction = saveTransaction(
                TransactionType.CREDIT,
                TransactionCategory.TOPUP,
                TransactionStatus.PENDING,
                amount,
                null,
                user
        );

        log.info("Transaction created with PENDING status. Reference: {}", transaction.getReferenceNumber());

        try {
            processCredit(user, amount);
            transaction.setStatus(TransactionStatus.SUCCESS);
            log.info("Successfully processed CREDIT for userId: {}. Reference: {}", userId, transaction.getReferenceNumber());
        } catch (Exception e) {
            transaction.setStatus(TransactionStatus.FAILED);
            txnMasterRepository.save(transaction);
            log.error("Failed to process CREDIT for userId: {}. Reason: {}", userId, e.getMessage());
            throw e;
        }

        TxnMaster savedTxn = txnMasterRepository.save(transaction);
        return mapToResponseDto(savedTxn);
    }

    /**
     * Deducts funds from a user's wallet for a payment, verifying sufficient balance first.
     *
     * @param userId The ID of the account being debited.
     * @param amount The value to be deducted.
     * @return A transaction receipt.
     * @throws InsufficientFundsException if the user's balance is lower than the requested amount.
     */
    // Adding noRollbackFor so we still save the FAILED transaction record to the DB
    @Transactional(noRollbackFor = InsufficientFundsException.class)
    public TransactionResponse debit(String userId, BigDecimal amount) {
        log.info("Initiating DEBIT for userId: {}, amount: {}", userId, amount);
        User user = getUser(userId);

        TxnMaster transaction = saveTransaction(
                TransactionType.DEBIT,
                TransactionCategory.PAYMENT,
                TransactionStatus.PENDING,
                amount,
                user,
                null
        );

        log.info("Transaction created with PENDING status. Reference: {}", transaction.getReferenceNumber());

        try {
            processDebit(user, amount);
            transaction.setStatus(TransactionStatus.SUCCESS);
            log.info("Successfully processed DEBIT for userId: {}. Reference: {}", userId, transaction.getReferenceNumber());
        } catch (InsufficientFundsException e) {
            transaction.setStatus(TransactionStatus.FAILED);
            txnMasterRepository.save(transaction);
            log.warn("Debit FAILED due to insufficient funds for userId: {}", userId);
            throw e;
        } catch (Exception e) {
            transaction.setStatus(TransactionStatus.FAILED);
            txnMasterRepository.save(transaction);
            log.error("Failed to process DEBIT for userId: {}. Reason: {}", userId, e.getMessage());
            throw e;
        }

        TxnMaster savedTxn = txnMasterRepository.save(transaction);
        return mapToResponseDto(savedTxn);
    }

    /**
     * Safely moves funds between two users, ensuring atomicity of the debit and credit operations.
     *
     * @param sourceUserId      The ID of the user sending the funds.
     * @param destinationUserId The ID of the user receiving the funds.
     * @param amount            The transfer amount.
     * @return A transaction receipt.
     * @throws InsufficientFundsException if the source user lacks the required balance.
     */
    @Transactional(noRollbackFor = InsufficientFundsException.class)
    public TransactionResponse transfer(String sourceUserId, String destinationUserId, BigDecimal amount) {
        log.info("Initiating TRANSFER from userId: {} to userId: {}, amount: {}", sourceUserId, destinationUserId, amount);

        User source = getUser(sourceUserId);
        User destination = getUser(destinationUserId);

        TxnMaster transaction = saveTransaction(
                TransactionType.DEBIT,
                TransactionCategory.TRANSFER,
                TransactionStatus.PENDING,
                amount,
                source,
                destination
        );

        log.info("Transaction created with PENDING status. Reference: {}", transaction.getReferenceNumber());

        try {
            processDebit(source, amount);
            processCredit(destination, amount);
            transaction.setStatus(TransactionStatus.SUCCESS);
            log.info("Successfully processed TRANSFER. Reference: {}", transaction.getReferenceNumber());
        } catch (InsufficientFundsException e) {
            transaction.setStatus(TransactionStatus.FAILED);
            txnMasterRepository.save(transaction);
            log.warn("Transfer FAILED due to insufficient funds for userId: {}", sourceUserId);
            throw e;
        } catch (Exception e) {
            transaction.setStatus(TransactionStatus.FAILED);
            txnMasterRepository.save(transaction);
            log.error("Unexpected error during TRANSFER: {}", e.getMessage());
            throw e;
        }

        TxnMaster savedTxn = txnMasterRepository.save(transaction);
        return mapToResponseDto(savedTxn);
    }

    /**
     * Batch job method to move finalized transactions from the active master table
     * to the history table for performance optimization.
     */
    @Transactional
    public void archiveCompletedTransactions() {
        log.info("Starting batch archive of completed transactions...");
        List<TxnMaster> completedTransactions = txnMasterRepository.findByStatusNot(TransactionStatus.PENDING);

        if (completedTransactions.isEmpty()) {
            log.info("No completed transactions found to archive.");
            return;
        }

        List<TxnHistory> historyRecords = completedTransactions.stream()
                .map(this::mapToHistoryRecord)
                .toList();

        // Move to history table and delete from active table to keep queries fast
        txnHistoryRepository.saveAll(historyRecords);
        txnMasterRepository.deleteAllInBatch(completedTransactions);
        log.info("Successfully archived {} transactions.", historyRecords.size());
    }

    /**
     * Builds a complete chronological history of a user's transactions by
     * merging active records with archived records.
     *
     * @param userId The ID of the user requesting their ledger.
     * @return A list of transaction responses, sorted from newest to oldest.
     */
    public List<TransactionResponse> getTransactionHistory(String userId) {
        log.debug("Fetching combined transaction history for userId: {}", userId);

        // Fetching from both active and archived tables
        List<TxnMaster> activeTxns = txnMasterRepository.findByUserIdOrderByTimestampDesc(userId);
        List<TxnHistory> archivedTxns = txnHistoryRepository.findByUserIdOrderByTimestampDesc(userId);

        List<TransactionResponse> combinedHistory = new java.util.ArrayList<>();

        activeTxns.forEach(txn -> combinedHistory.add(mapToResponseDto(txn)));
        archivedTxns.forEach(txn -> combinedHistory.add(mapToResponseDto(txn)));

        // Re-sort here since combined two separate lists
        combinedHistory.sort(java.util.Comparator.comparing(TransactionResponse::timestamp).reversed());

        return combinedHistory;
    }

    private void processDebit(User user, BigDecimal amount) {
        validateBalance(user, amount);
        user.setBalance(user.getBalance().subtract(amount));
        userRepository.save(user);
    }

    private void processCredit(User user, BigDecimal amount) {
        user.setBalance(user.getBalance().add(amount));
        userRepository.save(user);
    }

    private User getUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + userId));
    }

    private void validateBalance(User user, BigDecimal amount) {
        if (user.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds for user: " + user.getId());
        }
    }

    private TxnMaster saveTransaction(
            TransactionType type,
            TransactionCategory category,
            TransactionStatus status,
            BigDecimal amount,
            User source,
            User destination) {

        Long sequenceValue = txnMasterRepository.getNextReferenceSequence();

        // Generating reference number format: YYMMDDHHMM + 8 digit sequence
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmm");
        String datePrefix = LocalDateTime.now().format(formatter);
        String referenceNumber = datePrefix + String.format("%08d", sequenceValue);

        TxnMaster transaction = TxnMaster.builder()
                .referenceNumber(referenceNumber)
                .type(type)
                .category(category)
                .status(status)
                .amount(amount)
                .sourceUser(source)
                .destinationUser(destination)
                .timestamp(LocalDateTime.now())
                .build();

        return txnMasterRepository.save(transaction);
    }

    private TxnHistory mapToHistoryRecord(TxnMaster master) {
        return TxnHistory.builder()
                .id(master.getId())
                .referenceNumber(master.getReferenceNumber())
                .type(master.getType())
                .category(master.getCategory())
                .status(master.getStatus())
                .amount(master.getAmount())
                .sourceUser(master.getSourceUser())
                .destinationUser(master.getDestinationUser())
                .timestamp(master.getTimestamp())
                .build();
    }

    private TransactionResponse mapToResponseDto(com.assessment.miniwallet.entity.BaseTxn txn) {
        return new TransactionResponse(
                txn.getReferenceNumber(),
                txn.getType().name(),
                txn.getCategory().name(),
                txn.getStatus().name(),
                txn.getAmount(),
                txn.getSourceUser() != null ? txn.getSourceUser().getId() : null,
                txn.getDestinationUser() != null ? txn.getDestinationUser().getId() : null,
                txn.getTimestamp()
        );
    }
}