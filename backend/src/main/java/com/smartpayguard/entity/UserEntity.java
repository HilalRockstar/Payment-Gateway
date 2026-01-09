package com.smartpayguard.entity;
import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "users")
@Data
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userId;

    private String name;
    private String email;
    private String encryptedCardNo;
    private String cardExpiry;
    private Double walletBalance;
    private String status;

    // NEW (Fixed)
    @Column(length = 255) // Allow space for the long encrypted hash
    private String transactionPin;
}