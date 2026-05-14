package com.quickbite.notification.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.notification.dto.BulkNotificationRequest;
import com.quickbite.notification.dto.NotificationRequest;
import com.quickbite.notification.dto.NotificationResponse;
import com.quickbite.notification.dto.UnreadCountResponse;
import com.quickbite.notification.entity.Notification.NotificationChannel;
import com.quickbite.notification.entity.Notification.NotificationType;
import com.quickbite.notification.service.NotificationService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class NotificationControllerTest {

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private NotificationController controller;

    @Test
    void sendAndBulkRequireAdminRole() {
        NotificationRequest request = request();
        BulkNotificationRequest bulk = BulkNotificationRequest.builder()
                .recipientIds(List.of(1, 2))
                .type(NotificationType.PROMO)
                .title("Sale")
                .message("Save")
                .channel(NotificationChannel.APP)
                .build();
        NotificationResponse response = NotificationResponse.builder().notificationId(1).build();

        when(notificationService.send(request)).thenReturn(response);
        when(notificationService.sendBulk(bulk)).thenReturn(List.of(response));

        assertEquals(HttpStatus.CREATED, controller.send(request, "ADMIN").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, controller.send(request, "CUSTOMER").getStatusCode());
        assertEquals(HttpStatus.CREATED, controller.sendBulk(bulk, "ADMIN").getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, controller.sendBulk(bulk, "OWNER").getStatusCode());
    }

    @Test
    void userNotificationEndpointsDelegateWithHeaderUserId() {
        NotificationResponse response = NotificationResponse.builder().notificationId(1).recipientId(40).build();
        UnreadCountResponse count = UnreadCountResponse.builder().recipientId(40).unreadCount(3L).build();
        when(notificationService.getByRecipient(40)).thenReturn(List.of(response));
        when(notificationService.getUnreadCount(40)).thenReturn(count);
        when(notificationService.markAsRead(1, 40)).thenReturn(response);

        assertEquals(List.of(response), controller.getMyNotifications(40).getBody());
        assertEquals(count, controller.getUnreadCount(40).getBody());
        assertEquals(response, controller.markAsRead(1, 40).getBody());

        assertEquals(HttpStatus.OK, controller.markAllRead(40).getStatusCode());
        verify(notificationService).markAllRead(40);

        assertEquals(HttpStatus.NO_CONTENT, controller.deleteNotification(1, 40).getStatusCode());
        verify(notificationService).deleteNotification(1, 40);
    }

    @Test
    void getAllRequiresAdmin() {
        NotificationResponse response = NotificationResponse.builder().notificationId(1).build();
        when(notificationService.getAll()).thenReturn(List.of(response));

        assertEquals(List.of(response), controller.getAll("ADMIN").getBody());
        assertEquals(HttpStatus.FORBIDDEN, controller.getAll("CUSTOMER").getStatusCode());
    }

    private NotificationRequest request() {
        return NotificationRequest.builder()
                .recipientId(40)
                .type(NotificationType.ORDER)
                .title("Title")
                .message("Message")
                .channel(NotificationChannel.APP)
                .build();
    }
}
