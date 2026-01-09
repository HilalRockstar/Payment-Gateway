package com.smartpayguard.controller;

import com.smartpayguard.entity.TransactionEntity;
import com.smartpayguard.model.TransactionRequest;
import com.smartpayguard.repository.TransactionRepository;
import com.smartpayguard.service.EmailService;
import com.smartpayguard.service.TransactionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payment")
public class PaymentController {

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private TransactionRepository txnRepo;

    @Autowired
    private EmailService emailService;

    // --- 1. PAYMENT PROCESSING ---
    // Consolidated logic: Delegates entirely to TransactionService
    @PostMapping("/process")
    public TransactionEntity processPayment(@RequestBody TransactionRequest request) {
        return transactionService.processTransaction(request);
    }

    // --- 2. HISTORY API (For Passbook Page) ---
    @GetMapping("/history/{userId}")
    public List<TransactionEntity> getHistory(@PathVariable Long userId) {
        return txnRepo.findAllHistory(userId);
    }

    // --- 3. STATEMENT API (Non-Blocking & Clean) ---
    @PostMapping("/statement")
    public ResponseEntity<String> sendStatement(@RequestBody Map<String, String> payload) {
        // Validation to prevent crashes
        if (!payload.containsKey("userId") || !payload.containsKey("email")) {
            return ResponseEntity.badRequest().body("Error: Missing userId or email");
        }

        try {
            Long userId = Long.valueOf(payload.get("userId"));
            String email = payload.get("email");

            // Calls the Async service method. Returns immediately to UI.
            emailService.generateAndSendStatement(userId, email);

            return ResponseEntity.ok("Statement request received. Sending email in background.");

        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body("Error: Invalid User ID format");
        }
    }
}