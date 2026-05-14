package com.quickbite.restaurant.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class NotificationRequest {
    private Integer recipientId;
    private String type;
    private String title;
    private String message;
    private String channel;
    private Integer relatedId;
    private String relatedType;
}
