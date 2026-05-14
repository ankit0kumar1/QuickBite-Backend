package com.quickbite.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;

import com.quickbite.auth.entity.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PasswordResetEmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    @Test
    void disabledMailThrowsConfigurationError() {
        PasswordResetEmailService service = new PasswordResetEmailService(mailSender);
        ReflectionTestUtils.setField(service, "passwordResetMailEnabled", false);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.sendPasswordResetEmail(user("Ankit"), "http://reset"));

        assertEquals("Email service is not configured. Please set SMTP credentials.",
                error.getMessage());
    }

    @Test
    void enabledMailBuildsAndSendsMessage() {
        PasswordResetEmailService service = new PasswordResetEmailService(mailSender);
        ReflectionTestUtils.setField(service, "passwordResetMailEnabled", true);
        ReflectionTestUtils.setField(service, "mailFrom", "noreply@quickbite.test");

        service.sendPasswordResetEmail(user("Ankit"), "http://reset-link");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage message = captor.getValue();
        assertEquals("noreply@quickbite.test", message.getFrom());
        assertEquals("reset@example.com", message.getTo()[0]);
        assertEquals("Reset your QuickBite password", message.getSubject());
        org.assertj.core.api.Assertions.assertThat(message.getText())
                .contains("Hi Ankit")
                .contains("http://reset-link");
    }

    @Test
    void blankNameFallsBackAndMailFailureIsWrapped() {
        PasswordResetEmailService service = new PasswordResetEmailService(mailSender);
        ReflectionTestUtils.setField(service, "passwordResetMailEnabled", true);
        ReflectionTestUtils.setField(service, "mailFrom", "");
        org.mockito.Mockito.doThrow(new MailSendException("smtp down"))
                .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> service.sendPasswordResetEmail(user(" "), "http://reset-link"));

        assertEquals("Could not send reset email. Please check SMTP configuration.",
                error.getMessage());
    }

    private User user(String name) {
        return User.builder()
                .fullName(name)
                .email("reset@example.com")
                .build();
    }
}
