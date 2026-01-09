package com.smartpayguard.entity;
import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Entity @Table(name = "notifications") @Data
public class NotificationEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private String message;
    private LocalDateTime timestamp = LocalDateTime.now();


    public NotificationEntity(Long userId, String message) {
        this.userId = userId;
        this.message = message;
    }
}