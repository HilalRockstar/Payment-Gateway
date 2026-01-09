package com.smartpayguard.repository;

import com.smartpayguard.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<TransactionEntity, String> {

    // --- 1. EXISTING FRAUD CHECKS (Do not remove) ---

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionEntity t WHERE t.userId = :uid AND t.timestamp > :start AND t.recipientId IS NULL AND t.status = 'APPROVED'")
    Double getMerchantDailyTotal(Long uid, LocalDateTime start);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM TransactionEntity t WHERE t.userId = :uid AND t.timestamp > :start AND t.recipientId IS NOT NULL AND t.status = 'APPROVED'")
    Double getP2PDailyTotal(Long uid, LocalDateTime start);

    @Query("SELECT COUNT(t) FROM TransactionEntity t WHERE t.userId = :uid AND t.timestamp > :start")
    int countRecentTransactions(Long uid, LocalDateTime start);

    // --- 2. NEW FEATURE: COOL-DOWN CHECK ---
    // Finds the last successful high-value transaction for this user
    TransactionEntity findTopByUserIdAndAmountGreaterThanOrderByTimestampDesc(Long userId, Double amount);

    // --- 3. NEW FEATURE: PASSBOOK HISTORY ---
    // Fetches transactions where the user is the SENDER (userId) OR the RECEIVER (recipientId)
    // Ordered by newest first
    @Query("SELECT t FROM TransactionEntity t WHERE t.userId = :uid OR t.recipientId = :uid ORDER BY t.timestamp DESC")
    List<TransactionEntity> findAllHistory(Long uid);
}