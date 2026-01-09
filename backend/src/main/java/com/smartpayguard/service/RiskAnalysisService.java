package com.smartpayguard.service;

import com.smartpayguard.model.TransactionRequest;
import com.smartpayguard.entity.UserEntity;
import org.springframework.stereotype.Service;
import java.time.LocalTime;

@Service
public class RiskAnalysisService {

    public int calculateRiskScore(UserEntity user, TransactionRequest request) {
        int score = 0;

        // 1. TIME-BASED RISK (Your existing logic)
        // Late night transactions are statistically riskier
        int hour = LocalTime.now().getHour();
        if (hour >= 1 && hour <= 5) {
            score += 30;
            System.out.println("Risk Factor: Unusual Time (+30)");
        }

        // 2. BALANCE DRAIN LOGIC (Your existing logic)
        // Checking if the user is trying to empty their wallet (Spending > 80% of balance)
        if (request.getAmount() > (user.getWalletBalance() * 0.8)) {
            score += 40;
            System.out.println("Risk Factor: Major Balance Drain (+40)");
        }

        // 3. IP / LOCATION LOGIC (Updated for PPT Matrix)
        // If request comes from outside the local network (Hacker Mode simulation)
        if (request.getIpAddress() != null && !request.getIpAddress().startsWith("192.168")) {
            score += 50;
            System.out.println("Risk Factor: External/Unknown IP (+50)");
        }

        // 4. AMOUNT-BASED RISK (Added for PPT Matrix)
        if (request.getAmount() > 20000) {
            score += 40;
            System.out.println("Risk Factor: Critical Amount (+40)");
        } else if (request.getAmount() > 5000) {
            score += 20;
            System.out.println("Risk Factor: High Amount (+20)");
        }

        System.out.println("Final Calculated Risk Score: " + score);
        return score;
    }
}