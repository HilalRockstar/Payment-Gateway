package com.smartpayguard.controller;

import com.smartpayguard.entity.UserEntity;
import com.smartpayguard.repository.UserRepository;
import com.smartpayguard.service.EmailService;
import com.smartpayguard.service.FraudDetectionService;
import com.smartpayguard.util.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder; // IMPORT THIS
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@CrossOrigin(origins = "*")
public class UserController {

    @Autowired private UserRepository userRepo;
    @Autowired private EmailService emailService;
    @Autowired private FraudDetectionService fraudService;

    // --- NEW: Inject the Encryption Tool ---
    @Autowired private PasswordEncoder passwordEncoder;

    // 1. REGISTER (Now with PIN Encryption)
    @PostMapping("/register")
    public String register(@RequestBody UserEntity reqUser) {

        // A. Check Card Expiry First
        if (fraudService.isCardExpired(reqUser.getCardExpiry())) {
            return "ERROR: CARD_EXPIRED";
        }

        // --- NEW: Validate & Encrypt PIN ---
        if (reqUser.getTransactionPin() == null || reqUser.getTransactionPin().length() != 4) {
            return "ERROR: PIN_MUST_BE_4_DIGITS";
        }

        // Encrypt the "1234" into "$2a$10$Xy..." before doing anything else
        String rawPin = reqUser.getTransactionPin();
        String encryptedPin = passwordEncoder.encode(rawPin);

        // Set the encrypted PIN back into the object so it gets saved correctly
        reqUser.setTransactionPin(encryptedPin);

        // B. Handle User Logic
        String encryptedEmail = SecurityUtils.encrypt(reqUser.getEmail());
        UserEntity existingUser = userRepo.findByEmail(encryptedEmail);

        if (existingUser != null) {
            if ("ACTIVE".equals(existingUser.getStatus())) {
                return "ERROR: EMAIL_ALREADY_EXISTS";
            }
            // UPDATE EXISTING PENDING USER
            existingUser.setName(reqUser.getName());
            existingUser.setEncryptedCardNo(SecurityUtils.encrypt(reqUser.getEncryptedCardNo()));
            existingUser.setCardExpiry(reqUser.getCardExpiry());
            existingUser.setWalletBalance(reqUser.getWalletBalance());

            // Update the PIN too (in case they changed it)
            existingUser.setTransactionPin(encryptedPin);

            userRepo.save(existingUser);
        } else {
            // CREATE NEW USER
            reqUser.setEmail(encryptedEmail);
            reqUser.setEncryptedCardNo(SecurityUtils.encrypt(reqUser.getEncryptedCardNo()));
            reqUser.setStatus("PENDING");
            // reqUser already has the Encrypted PIN set above
            userRepo.save(reqUser);
        }

        emailService.sendOtp(reqUser.getEmail());
        return "OTP_SENT";
    }

    // 2. RESEND OTP
    @PostMapping("/resend-otp")
    public String resendOtp(@RequestBody Map<String, String> payload) {
        emailService.sendOtp(payload.get("email"));
        return "OTP_RESENT";
    }

    // 3. VERIFY ACCOUNT
    @PostMapping("/verify-account")
    public String verify(@RequestBody Map<String, String> payload) {
        String email = payload.get("email");
        String otp = payload.get("otp");

        if (emailService.validateOtp(email, otp)) {
            UserEntity user = userRepo.findByEmail(SecurityUtils.encrypt(email));
            if (user != null) {
                user.setStatus("ACTIVE");
                userRepo.save(user);

                // Send Welcome Email
                emailService.sendWelcomeEmail(email, user.getName(), user.getUserId(), user.getWalletBalance());

                return "SUCCESS_ID:" + user.getUserId();
            }
        }
        return "INVALID_OTP";
    }
}