package com.quickbite.notification.repository;

import com.quickbite.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, Integer> {

    // Get all notifications for a user (newest first)
    List<Notification> findByRecipientIdOrderBySentAtDesc(
            Integer recipientId);

    // Get only unread notifications for a user
    List<Notification> findByRecipientIdAndIsReadFalse(
            Integer recipientId);

    // Count unread notifications (for badge)
    long countByRecipientIdAndIsReadFalse(
            Integer recipientId);

    // Get by type
    List<Notification> findByRecipientIdAndType(
            Integer recipientId,
            Notification.NotificationType type);

    // Get by relatedId (e.g. all notifs for orderId=5)
    List<Notification> findByRelatedId(Integer relatedId);
}