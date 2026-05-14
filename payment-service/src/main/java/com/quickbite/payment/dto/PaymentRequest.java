// dto/PaymentRequest.java
package com.quickbite.payment.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * Used to initiate a payment for an order.
 *
 * mode = RAZORPAY → creates a Razorpay order
 * mode = COD      → creates a PENDING record
 *
 * Note: customerId is NOT set by the client.
 *       It is injected by the controller from
 *       the X-User-Id header forwarded by API Gateway.
 */
@Data
public class PaymentRequest {

    @NotNull(message = "orderId is required")
    private Integer orderId;

    // Set by controller from X-User-Id header
    // NOT validated — client does not send this
    private Integer customerId;

    @NotNull(message = "amount is required")
    @Min(value = 1, message = "amount must be at least 1")
    private Double amount;

    /**
     * RAZORPAY | COD
     * (WALLET uses /wallet/pay endpoint instead)
     */
    @NotNull(message = "mode is required")
    private String mode;

    private String currency = "INR";
}