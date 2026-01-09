package com.smartpayguard.service;

import com.smartpayguard.entity.NotificationEntity;
import com.smartpayguard.entity.TransactionEntity;
import com.smartpayguard.entity.UserEntity;
import com.smartpayguard.model.TransactionRequest;
import com.smartpayguard.repository.NotificationRepository;
import com.smartpayguard.repository.TransactionRepository;
import com.smartpayguard.repository.UserRepository;
import com.smartpayguard.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class TransactionService {

    @Autowired private UserRepository userRepo;
    @Autowired private TransactionRepository txnRepo;
    @Autowired private NotificationRepository notifRepo;
    @Autowired private FraudDetectionService fraudService;
    @Autowired private RiskAnalysisService riskService;
    @Autowired private EmailService emailService;

    @Transactional
    public TransactionEntity processTransaction(TransactionRequest request) {

        // 1. Fetch Sender
        UserEntity sender = userRepo.findById(request.getUserId()).orElse(null);
        if (sender == null) return createError("SENDER_NOT_FOUND");

        // 2. Fraud & Rules Check
        String hardCheck = fraudService.checkHardRules(sender, request.getAmount(), request.getIpAddress(), request.getRecipientId());
        if (!hardCheck.equals("PASS")) return createError(hardCheck);

        // 3. Risk Score & OTP Logic
        int riskScore = riskService.calculateRiskScore(sender, request);

        // If High Risk OR High Amount -> Require OTP
        if (request.getAmount() > 20000 || riskScore > 60) {
            if (request.getOtp() == null) {
                // Generate OTP if not provided
                String email = SecurityUtils.decrypt(sender.getEmail());
                String otp = emailService.generateOtp(email);
                emailService.sendOtpEmail(email, otp);

                TransactionEntity otpReq = new TransactionEntity();
                otpReq.setStatus("OTP_REQUIRED");
                otpReq.setRejectionReason("Risk Score: " + riskScore);
                return otpReq;
            }
            // Validate OTP if provided
            String email = SecurityUtils.decrypt(sender.getEmail());
            if (!emailService.validateOtp(email, request.getOtp())) {
                return createError("INVALID_OTP");
            }
        }

        // 4. Money Transfer Logic (Debit Sender)
        sender.setWalletBalance(sender.getWalletBalance() - request.getAmount());
        userRepo.save(sender);

        String notifMsg = "🛍️ Paid $" + request.getAmount() + " to Merchant";
        String otherParty = "Merchant Gateway";

        // Handle P2P (Send to another User)
        if (request.getRecipientId() != null && request.getRecipientId() > 0) {
            if (request.getRecipientId().equals(sender.getUserId())) return createError("CANNOT_SEND_TO_SELF");

            UserEntity receiver = userRepo.findById(request.getRecipientId()).orElse(null);
            if (receiver == null) return createError("RECIPIENT_NOT_FOUND");

            // Credit Receiver
            receiver.setWalletBalance(receiver.getWalletBalance() + request.getAmount());
            userRepo.save(receiver);

            // Notify Receiver
            notifRepo.save(new NotificationEntity(receiver.getUserId(), "💰 Received $" + request.getAmount() + " from " + sender.getName()));
            emailService.sendTransactionAlert(SecurityUtils.decrypt(receiver.getEmail()), "CREDIT", request.getAmount(), sender.getName(), receiver.getWalletBalance());

            notifMsg = "💸 Sent $" + request.getAmount() + " to User " + request.getRecipientId();
            otherParty = "User " + request.getRecipientId();
        }

        // 5. Notify Sender & Save Transaction
        notifRepo.save(new NotificationEntity(sender.getUserId(), notifMsg));
        emailService.sendTransactionAlert(SecurityUtils.decrypt(sender.getEmail()), "DEBIT", request.getAmount(), otherParty, sender.getWalletBalance());

        TransactionEntity txn = new TransactionEntity();
        txn.setTxnId(UUID.randomUUID().toString());
        txn.setUserId(sender.getUserId());
        txn.setRecipientId(request.getRecipientId());
        txn.setAmount(request.getAmount());
        txn.setStatus("APPROVED");
        txn.setRiskScore(riskScore);
        txn.setTimestamp(LocalDateTime.now());

        return txnRepo.save(txn);
    }

    // Helper method to generate error objects
    private TransactionEntity createError(String reason) {
        TransactionEntity e = new TransactionEntity();
        e.setStatus("REJECTED");
        e.setRejectionReason(reason);
        return e;
    }
}