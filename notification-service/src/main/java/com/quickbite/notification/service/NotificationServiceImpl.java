package com.quickbite.notification.service;

import com.quickbite.notification.dto.*;
import com.quickbite.notification.entity.Notification;
import com.quickbite.notification.entity.Notification.*;
import com.quickbite.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
@Slf4j
public class NotificationServiceImpl implements NotificationService {

	private final NotificationRepository notificationRepository;

	// ── Send single notification ───────────────────────
	@Override
	public NotificationResponse send(NotificationRequest request) {

		Notification notification = Notification.builder().recipientId(request.getRecipientId()).type(request.getType())
				.title(request.getTitle()).message(request.getMessage()).channel(request.getChannel())
				.relatedId(request.getRelatedId()).relatedType(request.getRelatedType()).isRead(false).build();

		Notification saved = notificationRepository.save(notification);

		log.info("Notification sent to recipientId={} | " + "type={} | title={}", request.getRecipientId(),
				request.getType(), request.getTitle());

		return toResponse(saved);
	}

	// ── Send bulk notifications ────────────────────────
	@Override
	public List<NotificationResponse> sendBulk(BulkNotificationRequest request) {

		List<Notification> notifications = request.getRecipientIds().stream()
				.map(recipientId -> Notification.builder().recipientId(recipientId).type(request.getType())
						.title(request.getTitle()).message(request.getMessage()).channel(request.getChannel())
						.relatedId(request.getRelatedId()).relatedType(request.getRelatedType()).isRead(false).build())
				.collect(Collectors.toList());

		List<Notification> saved = notificationRepository.saveAll(notifications);

		log.info("Bulk notification sent to {} recipients", request.getRecipientIds().size());

		return saved.stream().map(this::toResponse).collect(Collectors.toList());
	}

	// ── Get all notifications for a user ──────────────
	@Override
	@Transactional(readOnly = true)
	public List<NotificationResponse> getByRecipient(Integer recipientId) {

		return notificationRepository.findByRecipientIdOrderBySentAtDesc(recipientId).stream().map(this::toResponse)
				.collect(Collectors.toList());
	}

	// ── Get unread count ───────────────────────────────
	@Override
	@Transactional(readOnly = true)
	public UnreadCountResponse getUnreadCount(Integer recipientId) {

		long count = notificationRepository.countByRecipientIdAndIsReadFalse(recipientId);

		return UnreadCountResponse.builder().recipientId(recipientId).unreadCount(count).build();
	}

	// ── Mark single as read ────────────────────────────
	@Override
	public NotificationResponse markAsRead(
	        Integer notificationId,
	        Integer userId) {

	    Notification notification = findById(notificationId);

	    // Verify ownership
	    if (!notification.getRecipientId().equals(userId)) {
	        throw new RuntimeException(
	            "Unauthorized: notification does not " +
	            "belong to you");
	    }

	    notification.setIsRead(true);
	    return toResponse(
	        notificationRepository.save(notification));
	}

	// ── Mark ALL as read for a user ───────────────────
	@Override
	public void markAllRead(Integer recipientId) {

		List<Notification> unread = notificationRepository.findByRecipientIdAndIsReadFalse(recipientId);

		unread.forEach(n -> n.setIsRead(true));
		notificationRepository.saveAll(unread);

		log.info("Marked all notifications as read " + "for recipientId={}", recipientId);
	}

	// ── Delete notification ────────────────────────────
	@Override
	public void deleteNotification(
	        Integer notificationId,
	        Integer userId) {

	    Notification notification = findById(notificationId);

	    // Verify ownership
	    if (!notification.getRecipientId().equals(userId)) {
	        throw new RuntimeException(
	            "Unauthorized: notification does not " +
	            "belong to you");
	    }

	    notificationRepository.delete(notification);
	    log.info("Deleted notificationId={}", notificationId);
	}
	

	// ── Get all (admin) ───────────────────────────────
	@Override
	@Transactional(readOnly = true)
	public List<NotificationResponse> getAll() {
		return notificationRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
	}

	// ── Handle RabbitMQ OrderEvent ─────────────────────
	@Override
	public void handleOrderEvent(OrderEvent event) {

		// Build title + message based on order status
		String title = buildTitle(event.getOrderStatus());
		String message = event.getMessage() != null ? event.getMessage() : buildMessage(event);

		// Notify customer
		Notification notification = Notification.builder().recipientId(event.getCustomerId())
				.type(NotificationType.ORDER).title(title).message(message).channel(NotificationChannel.APP)
				.relatedId(event.getOrderId()).relatedType("ORDER").isRead(false).build();

		notificationRepository.save(notification);
		notifyOwnerForPlacedOrder(event);

		log.info("Order event processed → orderId={} | " + "status={} | customerId={}", event.getOrderId(),
				event.getOrderStatus(), event.getCustomerId());
	}

	// ─── Private Helpers ──────────────────────────────

	private Notification findById(Integer id) {
		return notificationRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Notification not found: " + id));
	}

	private void notifyOwnerForPlacedOrder(OrderEvent event) {
		if (!"PLACED".equals(event.getOrderStatus())
				|| event.getOwnerId() == null) {
			return;
		}

		Notification notification = Notification.builder()
				.recipientId(event.getOwnerId())
				.type(NotificationType.ORDER)
				.title("New Order Received")
				.message("Order #" + event.getOrderId()
						+ " has been placed for your restaurant.")
				.channel(NotificationChannel.APP)
				.relatedId(event.getOrderId())
				.relatedType("ORDER")
				.isRead(false)
				.build();

		notificationRepository.save(notification);
	}

	private String buildTitle(String status) {
		return switch (status) {
		case "PLACED" -> "Order Placed Successfully! 🎉";
		case "CONFIRMED" -> "Order Confirmed! ✅";
		case "PREPARING" -> "Your Food is Being Prepared! 👨‍🍳";
		case "PICKED_UP" -> "Order Picked Up! 🛵";
		case "DELIVERED" -> "Order Delivered! 🎊";
		case "CANCELLED" -> "Order Cancelled ❌";
		default -> "Order Update";
		};
	}

	// Add a new method for payment events
	public void handlePaymentEvent(Integer customerId, Integer orderId, Double amount, String mode) {
		Notification notification = Notification.builder().recipientId(customerId).type(NotificationType.PAYMENT)
				.title("Payment Successful 💳")
				.message("Payment of ₹" + amount + " via " + mode + " for Order #" + orderId + " was successful.")
				.channel(NotificationChannel.APP).relatedId(orderId).relatedType("ORDER").isRead(false).build();

		notificationRepository.save(notification);
	}

	private String buildMessage(OrderEvent event) {
		return switch (event.getOrderStatus()) {
		case "PLACED" -> "Your order #" + event.getOrderId() + " has been placed successfully.";
		case "CONFIRMED" -> "Your order #" + event.getOrderId() + " has been confirmed by the restaurant.";
		case "PREPARING" -> "The restaurant is preparing your food!";
		case "PICKED_UP" -> "Your order is on the way!";
		case "DELIVERED" -> "Your order #" + event.getOrderId() + " has been delivered. Enjoy! 😋";
		case "CANCELLED" -> "Your order #" + event.getOrderId() + " has been cancelled.";
		default -> "Your order status has been updated.";
		};
	}

	// ── Entity → Response DTO ─────────────────────────
	private NotificationResponse toResponse(Notification n) {
		return NotificationResponse.builder().notificationId(n.getNotificationId()).recipientId(n.getRecipientId())
				.type(n.getType()).title(n.getTitle()).message(n.getMessage()).channel(n.getChannel())
				.relatedId(n.getRelatedId()).relatedType(n.getRelatedType()).isRead(n.getIsRead()).sentAt(n.getSentAt())
				.build();
	}
	
	@Override
	public void handleDeliveryEvent(DeliveryEvent event) {

	    String title = switch (event.getDeliveryStatus()) {
	        case "ASSIGNED"  ->
	            "Delivery Agent Assigned! 🛵";
	        case "PICKED_UP" ->
	            "Order Picked Up! 🚀";
	        case "DELIVERED" ->
	            "Order Delivered! 🎊";
	        case "FAILED"    ->
	            "Delivery Failed ❌";
	        default          ->
	            "Delivery Update";
	    };

	    Notification notification = Notification.builder()
	        .recipientId(event.getCustomerId())
	        .type(NotificationType.DELIVERY)
	        .title(title)
	        .message(event.getMessage())
	        .channel(NotificationChannel.APP)
	        .relatedId(event.getOrderId())
	        .relatedType("ORDER")
	        .isRead(false)
	        .build();

	    notificationRepository.save(notification);

	    log.info("Delivery event processed → " +
	        "orderId={} | status={}",
	        event.getOrderId(),
	        event.getDeliveryStatus());
	}
}
