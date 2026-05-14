package com.quickbite.restaurant.client;

import com.quickbite.restaurant.dto.NotificationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

@FeignClient(name = "notification-service")
public interface NotificationServiceClient {

    @PostMapping("/api/v1/notifications/send")
    void send(
            @RequestBody NotificationRequest request,
            @RequestHeader("X-User-Role") String role);
}
