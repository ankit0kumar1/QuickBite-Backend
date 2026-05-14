package com.quickbite.notification.service;

import com.quickbite.notification.dto.*;
import com.quickbite.notification.entity.Notification;
import java.util.List;

public interface NotificationService {

	// Send single notification
	NotificationResponse send(NotificationRequest request);

	// Send to multiple recipients (admin broadcast)
	List<NotificationResponse> sendBulk(BulkNotificationRequest request);

	// Get all notifications for a user
	List<NotificationResponse> getByRecipient(Integer recipientId);

	// Get unread count (for badge)
	UnreadCountResponse getUnreadCount(Integer recipientId);

	// Mark single notification as read
	NotificationResponse markAsRead(Integer notificationId,Integer userId);

	// Mark ALL notifications as read for a user
	void markAllRead(Integer recipientId);

	// Delete a notification
	void deleteNotification(Integer notificationId,Integer userId);

	// Get all notifications (admin only)
	List<NotificationResponse> getAll();

	// Handle incoming RabbitMQ OrderEvent
	void handleOrderEvent(OrderEvent event);
	
	void handleDeliveryEvent(DeliveryEvent event);
	
	 void handlePaymentEvent(
	            Integer customerId,
	            Integer orderId,
	            Double amount,
	            String mode);

}