package com.quickbite.notification.dto;

import com.quickbite.notification.entity.Notification.NotificationChannel;
import com.quickbite.notification.entity.Notification.NotificationType;
import lombok.*;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NotificationResponse {

    private Integer notificationId;
    private Integer recipientId;
    private NotificationType type;
    private String title;
    private String message;
    private NotificationChannel channel;
    private Integer relatedId;
    private String relatedType;
    private Boolean isRead;
    private LocalDateTime sentAt;
}