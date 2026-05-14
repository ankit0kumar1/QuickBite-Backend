package com.quickbite.payment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Returned for wallet balance queries and top-up operations.
 *
 * For wallet top-up initiation (Razorpay):
 *   - razorpayOrderId, amountInPaise, keyId are populated
 *   - Frontend uses these to open Razorpay checkout.js
 *
 * For balance queries:
 *   - only walletId, customerId, balance, createdAt are populated
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WalletResponse {

    private Integer walletId;
    private Integer customerId;
    private Double  balance;
    private LocalDateTime createdAt;

    // ── Razorpay top-up fields (null for balance queries) ─────────────────────
    /** Razorpay order id — pass to checkout.js as `order_id` */
    private String razorpayOrderId;

    /** Amount in paise — pass to checkout.js as `amount` */
    private Long   amountInPaise;

    /** Public API key — pass to checkout.js as `key` */
    private String keyId;
}