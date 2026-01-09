package com.smartpayguard.service;

import com.smartpayguard.entity.TransactionEntity;
import com.smartpayguard.repository.TransactionRepository;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private TransactionRepository txnRepo;

    @Value("${spring.mail.username}")
    private String senderEmail;

    // --- 1. CORE EMAIL SENDER (ASYNC & HTML SUPPORT) ---

    @Async // This runs in a background thread
    public void sendHtmlEmail(String to, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(senderEmail);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true); // true = allow HTML

            mailSender.send(message);
            System.out.println("✅ HTML Email sent successfully to " + to);

        } catch (MessagingException | org.springframework.mail.MailException e) {
            // Logs error but doesn't crash the app
            System.err.println("⚠️ Error sending email to " + to + ": " + e.getMessage());
        }
    }

    // --- 2. STATEMENT GENERATOR ---

    @Async
    public void generateAndSendStatement(Long userId, String email) {
        List<TransactionEntity> history = txnRepo.findAllHistory(userId);

        if (history.isEmpty()) return;

        StringBuilder html = new StringBuilder();
        html.append("<html><body style='font-family: Arial, sans-serif;'>");
        html.append("<div style='border:1px solid #ddd; padding:20px; border-radius:10px; max-width:600px;'>");
        html.append("<h2 style='color:#2c3e50;'>SmartPayGuard Statement</h2>");
        html.append("<p>Here is your recent transaction history.</p>");
        html.append("<table style='width:100%; border-collapse: collapse; margin-top:10px;'>");
        html.append("<tr style='background:#f8f9fa; text-align:left;'>");
        html.append("<th style='padding:10px; border-bottom:2px solid #ddd;'>Date</th>");
        html.append("<th style='padding:10px; border-bottom:2px solid #ddd;'>Description</th>");
        html.append("<th style='padding:10px; border-bottom:2px solid #ddd;'>Amount</th>");
        html.append("</tr>");

        for (TransactionEntity t : history) {
            boolean isDebit = t.getUserId().equals(userId);
            String color = isDebit ? "#dc3545" : "#28a745"; // Red for Debit, Green for Credit
            String sign = isDebit ? "-" : "+";

            // Logic to determine description
            String desc;
            if (isDebit) {
                desc = (t.getRecipientId() == null || t.getRecipientId() == 0) ? "Merchant Payment" : "Sent to User " + t.getRecipientId();
            } else {
                desc = "Received from User " + t.getUserId();
            }

            html.append("<tr>");
            html.append("<td style='padding:10px; border-bottom:1px solid #eee;'>").append(t.getTimestamp().toLocalDate()).append("</td>");
            html.append("<td style='padding:10px; border-bottom:1px solid #eee;'>").append(desc).append("</td>");
            html.append("<td style='padding:10px; border-bottom:1px solid #eee; font-weight:bold; color:").append(color).append(";'>")
                    .append(sign).append("$").append(t.getAmount()).append("</td>");
            html.append("</tr>");
        }
        html.append("</table>");
        html.append("<p style='font-size:12px; color:#777; margin-top:20px;'>Generated automatically by SmartPayGuard.</p>");
        html.append("</div></body></html>");

        sendHtmlEmail(email, "Your Monthly Statement", html.toString());
    }

    // --- 3. OTP LOGIC ---

    private static class OtpData {
        String code;
        LocalDateTime timestamp;
        OtpData(String code) { this.code = code; this.timestamp = LocalDateTime.now(); }
    }
    private Map<String, OtpData> otpStorage = new HashMap<>();

    // Called by Controller when user clicks "Resend" or during Register
    public String generateOtp(String recipientEmail) {
        String otp = String.valueOf(new Random().nextInt(900000) + 100000);
        otpStorage.put(recipientEmail, new OtpData(otp));
        return otp;
    }

    // Sends the OTP via Email
    @Async
    public void sendOtpEmail(String to, String otpCode) {
        String subject = "🔐 Verification Code";
        String htmlBody = "<html><body>"
                + "<div style='font-family: sans-serif; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;'>"
                + "<h2 style='color: #333;'>SmartPayGuard Verification</h2>"
                + "<p>Use the code below to verify your identity:</p>"
                + "<h1 style='letter-spacing: 5px; color: #007bff; background: #f0f8ff; padding: 10px; display: inline-block;'>" + otpCode + "</h1>"
                + "<p style='color: #666; font-size: 0.9em;'>This code is valid for 5 minutes.</p>"
                + "</div></body></html>";
        sendHtmlEmail(to, subject, htmlBody);
    }

    // Wrapper for legacy calls (generates AND sends)
    public void sendOtp(String recipientEmail) {
        String otp = generateOtp(recipientEmail);
        sendOtpEmail(recipientEmail, otp);
    }

    public boolean validateOtp(String email, String inputOtp) {
        if (!otpStorage.containsKey(email)) return false;
        OtpData data = otpStorage.get(email);

        if (!data.code.equals(inputOtp)) return false;

        if (data.timestamp.plusMinutes(5).isBefore(LocalDateTime.now())) {
            otpStorage.remove(email);
            return false;
        }

        otpStorage.remove(email);
        return true;
    }
    @Async
    public void sendWelcomeEmail(String recipientEmail, String name, Long userId, Double balance) {
        String subject = "🎉 Welcome to SmartPayGuard!";

        String htmlBody = "<html><body style='font-family: Arial, sans-serif;'>"
                + "<div style='padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;'>"
                + "<h2 style='color: #2c3e50;'>Welcome, " + name + "!</h2>"
                + "<p>Thank you for registering with <b>SmartPayGuard</b>. Your account is now active.</p>"
                + "<table style='width: 100%; max-width: 400px; margin-top: 10px;'>"
                + "<tr><td style='padding: 8px; font-weight: bold;'>User ID:</td><td>" + userId + "</td></tr>"
                + "<tr><td style='padding: 8px; font-weight: bold;'>Wallet Balance:</td><td style='color: green;'>$" + balance + "</td></tr>"
                + "</table>"
                + "<p style='margin-top: 20px;'>You can now log in and start making secure payments.</p>"
                + "</div></body></html>";

        // Reuse our existing HTML sender
        sendHtmlEmail(recipientEmail, subject, htmlBody);
    }

    // --- 4. TRANSACTION ALERTS ---

    @Async
    public void sendTransactionAlert(String to, String type, Double amt, String party, Double bal) {
        String color = type.equals("DEBIT") ? "#dc3545" : "#28a745";
        String action = type.equals("DEBIT") ? "Sent to" : "Received from";
        String title = type.equals("DEBIT") ? "💸 Money Sent" : "💰 Money Received";

        String htmlBody = "<html><body style='font-family: sans-serif;'>"
                + "<div style='padding: 15px; border-left: 5px solid " + color + "; background-color: #fcfcfc;'>"
                + "<h3>Transaction Alert 🔔</h3>"
                + "<p>You " + action + " <b>" + party + "</b></p>"
                + "<h2 style='color:" + color + "'>$" + amt + "</h2>"
                + "<p>New Balance: <b>$" + bal + "</b></p>"
                + "</div></body></html>";

        sendHtmlEmail(to, title, htmlBody);

    }
}