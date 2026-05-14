package com.quickbite.notification.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "notifications")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer notificationId;

    // Who receives this notification
    @Column(nullable = false)
    private Integer recipientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 500)
    private String message;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationChannel channel;

    // e.g. orderId, paymentId — what this notification is about
    private Integer relatedId;

    // e.g. "ORDER", "PAYMENT", "PROMO"
    private String relatedType;

    @Column(nullable = false)
    @Builder.Default
    private Boolean isRead = false;

    @Column(nullable = false)
    private LocalDateTime sentAt;

    @PrePersist
    protected void onCreate() {
        this.sentAt = LocalDateTime.now();
    }

    // ── Enums ─────────────────────────────────────────

    public enum NotificationType {
        ORDER,
        PAYMENT,
        PROMO,
        DELIVERY
    }

    public enum NotificationChannel {
        APP,
        EMAIL,
        SMS
    }
}