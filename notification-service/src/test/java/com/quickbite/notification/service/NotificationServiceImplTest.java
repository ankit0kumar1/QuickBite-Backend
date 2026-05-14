package com.quickbite.notification.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.notification.dto.BulkNotificationRequest;
import com.quickbite.notification.dto.DeliveryEvent;
import com.quickbite.notification.dto.NotificationRequest;
import com.quickbite.notification.dto.OrderEvent;
import com.quickbite.notification.entity.Notification;
import com.quickbite.notification.entity.Notification.NotificationChannel;
import com.quickbite.notification.entity.Notification.NotificationType;
import com.quickbite.notification.repository.NotificationRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private NotificationServiceImpl service;

    @Test
    void sendCreatesUnreadNotification() {
        NotificationRequest request = request(40);
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification notification = invocation.getArgument(0);
            notification.setNotificationId(1);
            return notification;
        });

        var response = service.send(request);

        assertEquals(1, response.getNotificationId());
        assertEquals(40, response.getRecipientId());
        assertEquals(false, response.getIsRead());
    }

    @Test
    void sendBulkCreatesOneNotificationPerRecipient() {
        BulkNotificationRequest request = BulkNotificationRequest.builder()
                .recipientIds(List.of(1, 2, 3))
                .type(NotificationType.PROMO)
                .title("Sale")
                .message("Save")
                .channel(NotificationChannel.APP)
                .relatedId(99)
                .relatedType("PROMO")
                .build();
        when(notificationRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var responses = service.sendBulk(request);

        assertEquals(3, responses.size());
        assertEquals(2, responses.get(1).getRecipientId());
    }

    @Test
    void getByRecipientUnreadCountAndGetAllMapRepositoryResults() {
        Notification notification = notification(5, 40, false);
        when(notificationRepository.findByRecipientIdOrderBySentAtDesc(40)).thenReturn(List.of(notification));
        when(notificationRepository.countByRecipientIdAndIsReadFalse(40)).thenReturn(7L);
        when(notificationRepository.findAll()).thenReturn(List.of(notification));

        assertEquals(1, service.getByRecipient(40).size());
        assertEquals(7L, service.getUnreadCount(40).getUnreadCount());
        assertEquals(1, service.getAll().size());
    }

    @Test
    void markAsReadRequiresOwnership() {
        Notification notification = notification(5, 40, false);
        when(notificationRepository.findById(5)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(notification)).thenReturn(notification);

        assertEquals(true, service.markAsRead(5, 40).getIsRead());

        Notification other = notification(6, 41, false);
        when(notificationRepository.findById(6)).thenReturn(Optional.of(other));
        assertThrows(RuntimeException.class, () -> service.markAsRead(6, 40));
    }

    @Test
    void markAllReadUpdatesUnreadNotifications() {
        Notification first = notification(1, 40, false);
        Notification second = notification(2, 40, false);
        when(notificationRepository.findByRecipientIdAndIsReadFalse(40)).thenReturn(List.of(first, second));

        service.markAllRead(40);

        assertEquals(true, first.getIsRead());
        assertEquals(true, second.getIsRead());
        verify(notificationRepository).saveAll(List.of(first, second));
    }

    @Test
    void deleteNotificationRequiresOwnership() {
        Notification notification = notification(5, 40, false);
        when(notificationRepository.findById(5)).thenReturn(Optional.of(notification));

        service.deleteNotification(5, 40);

        verify(notificationRepository).delete(notification);

        Notification other = notification(6, 41, false);
        when(notificationRepository.findById(6)).thenReturn(Optional.of(other));
        assertThrows(RuntimeException.class, () -> service.deleteNotification(6, 40));
    }

    @Test
    void missingNotificationThrows() {
        when(notificationRepository.findById(99)).thenReturn(Optional.empty());
        assertThrows(RuntimeException.class, () -> service.markAsRead(99, 40));
    }

    @Test
    void handlePlacedOrderEventNotifiesCustomerAndOwner() {
        OrderEvent event = OrderEvent.builder()
                .orderId(10)
                .customerId(40)
                .ownerId(70)
                .orderStatus("PLACED")
                .build();

        service.handleOrderEvent(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertEquals(40, captor.getAllValues().get(0).getRecipientId());
        assertEquals(70, captor.getAllValues().get(1).getRecipientId());
    }

    @Test
    void handleOrderEventUsesProvidedMessageAndDefaultTitle() {
        OrderEvent event = OrderEvent.builder()
                .orderId(10)
                .customerId(40)
                .orderStatus("UNKNOWN")
                .message("custom")
                .build();

        service.handleOrderEvent(event);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertEquals("Order Update", captor.getValue().getTitle());
        assertEquals("custom", captor.getValue().getMessage());
    }

    @Test
    void handlePaymentAndDeliveryEventsCreateNotifications() {
        service.handlePaymentEvent(40, 10, 500.0, "WALLET");
        service.handleDeliveryEvent(DeliveryEvent.builder()
                .orderId(10)
                .customerId(40)
                .deliveryStatus("DELIVERED")
                .message("Delivered")
                .build());

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertEquals(NotificationType.PAYMENT, captor.getAllValues().get(0).getType());
        assertEquals(NotificationType.DELIVERY, captor.getAllValues().get(1).getType());
    }

    private NotificationRequest request(Integer recipientId) {
        return NotificationRequest.builder()
                .recipientId(recipientId)
                .type(NotificationType.ORDER)
                .title("Title")
                .message("Message")
                .channel(NotificationChannel.APP)
                .relatedId(10)
                .relatedType("ORDER")
                .build();
    }

    private Notification notification(Integer id, Integer recipientId, boolean read) {
        return Notification.builder()
                .notificationId(id)
                .recipientId(recipientId)
                .type(NotificationType.ORDER)
                .title("Title")
                .message("Message")
                .channel(NotificationChannel.APP)
                .relatedId(10)
                .relatedType("ORDER")
                .isRead(read)
                .build();
    }
}
