// notification-service/dto/DeliveryEvent.java
package com.quickbite.notification.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeliveryEvent {
    private Integer orderId;
    private Integer customerId;
    private Integer agentId;
    private String  agentName;
    private String  agentPhone;
    private String  deliveryStatus;
    private String  message;
}