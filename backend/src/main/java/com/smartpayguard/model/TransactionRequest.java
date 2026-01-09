package com.smartpayguard.model;
import lombok.Data;

@Data
public class TransactionRequest {
    private Long userId;
    private Long recipientId;
    private Double amount;
    private String ipAddress;


    // Existing OTP field (Used for Level 2 Security)
    private String otp;

    // --- NEW ADDITION: For Level 1 Security ---
    private String transactionPin; // Mandatory for all transactions
}