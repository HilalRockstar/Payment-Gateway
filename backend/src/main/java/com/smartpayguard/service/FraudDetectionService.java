package com.smartpayguard.service;

import com.smartpayguard.entity.TransactionEntity;
import com.smartpayguard.entity.UserEntity;
import com.smartpayguard.repository.TransactionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

@Service
public class FraudDetectionService {

    @Autowired private TransactionRepository txnRepo;

    // --- 1. DEFINE SEPARATE LIMITS HERE ---
    private static final double P2P_LIMIT_DAILY = 50000.0;   // Friends (Stricter)
    private static final double MERCHANT_LIMIT_DAILY = 100000.0; // Merchants (Higher)

    // Security Constants
    private static final double HIGH_VALUE_LIMIT = 50000.0;
    private static final int COOLDOWN_MINUTES = 15;

    public boolean isCardExpired(String expiry) {
        try {
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM/yy");
            return YearMonth.parse(expiry, fmt).isBefore(YearMonth.now());
        } catch (Exception e) { return true; }
    }

    public String checkHardRules(UserEntity user, Double amount, String ip, Long recipientId) {

        // 1. Expiry Check
        if (isCardExpired(user.getCardExpiry())) return "CARD_EXPIRED";

        // 2. Balance Check
        if (user.getWalletBalance() < amount) return "INSUFFICIENT_FUNDS";

        // 3. IP Blacklist Check
        if ("192.168.1.50".equals(ip)) return "BLACKLISTED_IP";

        // 4. SEPARATE DAILY LIMIT CHECKS
        LocalDate today = LocalDate.now();

        // LOGIC: If recipientId is 0 or null, it's a Merchant Payment. Otherwise, it's P2P.
        if (recipientId == null || recipientId == 0) {

            // --- MERCHANT (P2B) CHECK ---
            Double currentMerchantTotal = txnRepo.getMerchantDailyTotal(user.getUserId(), today.atStartOfDay());
            // Handle null (first transaction of the day)
            if (currentMerchantTotal == null) currentMerchantTotal = 0.0;

            if ((currentMerchantTotal + amount) > MERCHANT_LIMIT_DAILY) {
                return "DAILY_MERCHANT_LIMIT_EXCEEDED (Max: " + MERCHANT_LIMIT_DAILY + ")";
            }

        } else {

            // --- FRIENDS (P2P) CHECK ---
            Double currentP2PTotal = txnRepo.getP2PDailyTotal(user.getUserId(), today.atStartOfDay());
            // Handle null
            if (currentP2PTotal == null) currentP2PTotal = 0.0;

            if ((currentP2PTotal + amount) > P2P_LIMIT_DAILY) {
                return "DAILY_P2P_LIMIT_EXCEEDED (Max: " + P2P_LIMIT_DAILY + ")";
            }
        }

        // 5. VELOCITY CHECK
        int recentCount = txnRepo.countRecentTransactions(user.getUserId(), LocalDateTime.now().minusMinutes(5));
        if (recentCount >= 3) return "VELOCITY_LIMIT_EXCEEDED";

        // 6. HIGH-VALUE COOL-DOWN
        if (amount >= HIGH_VALUE_LIMIT) {
            TransactionEntity lastBigTxn = txnRepo.findTopByUserIdAndAmountGreaterThanOrderByTimestampDesc(user.getUserId(), HIGH_VALUE_LIMIT - 1);

            if (lastBigTxn != null) {
                long minutesSinceLast = Duration.between(lastBigTxn.getTimestamp(), LocalDateTime.now()).toMinutes();

                if (minutesSinceLast < COOLDOWN_MINUTES) {
                    long waitTime = COOLDOWN_MINUTES - minutesSinceLast;
                    return "COOL_DOWN_ACTIVE_WAIT_" + waitTime + "_MINUTES";
                }
            }
        }

        return "PASS";
    }
}