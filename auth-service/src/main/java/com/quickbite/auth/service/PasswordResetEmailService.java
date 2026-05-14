package com.quickbite.auth.service;

import com.quickbite.auth.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PasswordResetEmailService {

    private final JavaMailSender mailSender;

    @Value("${quickbite.mail.password-reset.enabled:false}")
    private boolean passwordResetMailEnabled;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    public void sendPasswordResetEmail(User user, String resetLink) {
        if (!passwordResetMailEnabled) {
            throw new IllegalStateException("Email service is not configured. Please set SMTP credentials.");
        }

        SimpleMailMessage message = new SimpleMailMessage();
        if (mailFrom != null && !mailFrom.isBlank()) {
            message.setFrom(mailFrom);
        }
        message.setTo(user.getEmail());
        message.setSubject("Reset your QuickBite password");
        message.setText(buildMessage(user, resetLink));

        try {
            mailSender.send(message);
        } catch (MailException ex) {
            throw new IllegalStateException("Could not send reset email. Please check SMTP configuration.", ex);
        }
    }

    private String buildMessage(User user, String resetLink) {
        String name = user.getFullName() == null || user.getFullName().isBlank()
                ? "there"
                : user.getFullName();

        return "Hi " + name + ",\n\n"
                + "We received a request to reset your QuickBite password.\n\n"
                + "Use this secure link within 15 minutes:\n"
                + resetLink + "\n\n"
                + "If you did not request this, you can ignore this email.\n\n"
                + "QuickBite";
    }
}
