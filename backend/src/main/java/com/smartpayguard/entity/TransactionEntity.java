package com.smartpayguard.entity;
import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity @Table(name = "transactions") @Data
public class TransactionEntity {
    @Id private String txnId;
    private Long userId;
    private Long recipientId;
    private Double amount;
    private String ipAddress;
    private String status;
    private String rejectionReason;
    private Integer riskScore;
    private LocalDateTime timestamp;
}