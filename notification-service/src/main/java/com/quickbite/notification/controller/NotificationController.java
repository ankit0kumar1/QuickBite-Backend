package com.quickbite.notification.controller;

import com.quickbite.notification.dto.*;
import com.quickbite.notification.service.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Slf4j
public class NotificationController {

	private final NotificationService notificationService;

	// ── Send single notification ───────────────────────
	// Called by other services directly (internal use)
	// restrict to internal/admin use only
	@PostMapping("/send")
	public ResponseEntity<NotificationResponse> send(@Valid @RequestBody NotificationRequest request,
			@RequestHeader("X-User-Role") String role) {

		// Only ADMIN or internal services should send directly
		if (!"ADMIN".equals(role)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		}

		log.info("POST /send → recipientId={}", request.getRecipientId());

		return ResponseEntity.status(HttpStatus.CREATED).body(notificationService.send(request));
	}

	// ── Bulk notification (Admin broadcast) ───────────
	@PostMapping("/bulk")
	public ResponseEntity<List<NotificationResponse>> sendBulk(@Valid @RequestBody BulkNotificationRequest request,
			@RequestHeader("X-User-Role") String role) {

		// Only ADMIN can broadcast
		if (!"ADMIN".equals(role)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		}

		log.info("POST /bulk → {} recipients | title={}", request.getRecipientIds().size(), request.getTitle());

		return ResponseEntity.status(HttpStatus.CREATED).body(notificationService.sendBulk(request));
	}

	// ── Get MY notifications ───────────────────────────
	// X-User-Id is injected by API Gateway from JWT
	@GetMapping("/my")
	public ResponseEntity<List<NotificationResponse>> getMyNotifications(@RequestHeader("X-User-Id") Integer userId) {

		log.info("GET /my → userId={}", userId);

		return ResponseEntity.ok(notificationService.getByRecipient(userId));
	}

	// ── Get unread count (for badge) ───────────────────
	@GetMapping("/unread-count")
	public ResponseEntity<UnreadCountResponse> getUnreadCount(@RequestHeader("X-User-Id") Integer userId) {

		log.info("GET /unread-count → userId={}", userId);

		return ResponseEntity.ok(notificationService.getUnreadCount(userId));
	}

	// ── Mark single notification as read ──────────────
	// Pass userId to service and verify ownership
	@PutMapping("/{id}/read")
	public ResponseEntity<NotificationResponse> markAsRead(
	        @PathVariable Integer id,
	        @RequestHeader("X-User-Id") Integer userId) {

	    log.info("PUT /{}/read → userId={}", id, userId);

	    return ResponseEntity.ok(
	        notificationService.markAsRead(id, userId));
	}

	// ── Mark ALL as read ───────────────────────────────
	@PutMapping("/read-all")
	public ResponseEntity<Void> markAllRead(@RequestHeader("X-User-Id") Integer userId) {

		log.info("PUT /read-all → userId={}", userId);

		notificationService.markAllRead(userId);
		return ResponseEntity.ok().build();
	}

	// ── Delete a notification ──────────────────────────
	// DELETE /{id} — pass userId to service
	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteNotification(
	        @PathVariable Integer id,
	        @RequestHeader("X-User-Id") Integer userId) {

	    log.info("DELETE /{} → userId={}", id, userId);
	    notificationService.deleteNotification(id, userId);
	    return ResponseEntity.noContent().build();
	}

	// ── Get ALL notifications (Admin only) ────────────
	@GetMapping("/all")
	public ResponseEntity<List<NotificationResponse>> getAll(@RequestHeader("X-User-Role") String role) {

		if (!"ADMIN".equals(role)) {
			return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
		}

		log.info("GET /all → ADMIN request");

		return ResponseEntity.ok(notificationService.getAll());
	}
}