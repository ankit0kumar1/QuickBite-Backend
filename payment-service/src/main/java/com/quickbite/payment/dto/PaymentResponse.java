package com.quickbite.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Returned after initiating a payment.
 *
 * For RAZORPAY mode:
 *   - razorpayOrderId, amountInPaise, currency, keyId are populated
 *   - Frontend uses these to open Razorpay checkout.js
 *
 * For COD mode:
 *   - only paymentId, orderId, status ("PENDING"), mode are populated
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PaymentResponse {

    private Integer paymentId;
    private Integer orderId;
    private Integer customerId;
    private Double  amount;
    private String  status;
    private String  mode;
    private String  currency;

    // ── Razorpay-specific fields (null for COD / WALLET) ──────────────────────
    /** Razorpay order id — pass to checkout.js as `order_id` */
    private String razorpayOrderId;

    /** Amount in paise — pass to checkout.js as `amount` */
    private Long   amountInPaise;

    /** Public API key — pass to checkout.js as `key` */
    private String keyId;

    /** Our internal payment row id */
    private String transactionId;

    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}