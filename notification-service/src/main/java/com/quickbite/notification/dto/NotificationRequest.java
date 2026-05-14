package com.quickbite.notification.dto;

import com.quickbite.notification.entity.Notification.NotificationChannel;
import com.quickbite.notification.entity.Notification.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationRequest {

    @NotNull(message = "Recipient ID is required")
    private Integer recipientId;

    @NotNull(message = "Notification type is required")
    private NotificationType type;

    @NotBlank(message = "Title is required")
    private String title;

    @NotBlank(message = "Message is required")
    private String message;

    @NotNull(message = "Channel is required")
    private NotificationChannel channel;

    // Optional — which order/payment triggered this
    private Integer relatedId;
    private String relatedType;
}