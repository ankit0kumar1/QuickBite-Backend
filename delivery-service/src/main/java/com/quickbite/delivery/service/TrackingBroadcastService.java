package com.quickbite.delivery.service;

import com.quickbite.delivery.dto.AssignmentResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class TrackingBroadcastService {

    private final SimpMessagingTemplate messagingTemplate;

    public void publishOrderTracking(AssignmentResponse response) {
        if (response == null || response.getOrderId() == null) {
            return;
        }

        messagingTemplate.convertAndSend(
            "/topic/orders/" + response.getOrderId() + "/tracking",
            response
        );
    }
}
