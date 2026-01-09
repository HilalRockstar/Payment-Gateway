package com.smartpayguard.service;

import com.smartpayguard.entity.UserEntity;
import com.smartpayguard.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private PasswordEncoder passwordEncoder; // The encryption tool

    // This method creates a NEW user with an ENCRYPTED PIN
    public UserEntity registerUser(String name, String email, String rawPin) {
        UserEntity newUser = new UserEntity();

        newUser.setName(name);
        newUser.setEmail(email);
        newUser.setWalletBalance(5000.0); // Give them a starting balance
        newUser.setStatus("ACTIVE");

        // Dummy Data for Card (since we are focusing on PIN right now)
        newUser.setEncryptedCardNo("XXXX-XXXX-XXXX-1234");
        newUser.setCardExpiry("12/30");

        // --- SECURITY STEP: ENCRYPT THE PIN ---
        String encryptedPin = passwordEncoder.encode(rawPin);
        newUser.setTransactionPin(encryptedPin); // Save the Hash, not "1234"

        return userRepo.save(newUser);
    }
}