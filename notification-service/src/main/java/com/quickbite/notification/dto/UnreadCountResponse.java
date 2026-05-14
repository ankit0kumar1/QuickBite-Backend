package com.quickbite.notification.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UnreadCountResponse {

    private Integer recipientId;
    private Long unreadCount;
}