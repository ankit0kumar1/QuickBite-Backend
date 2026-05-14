package com.quickbite.payment.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "payments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer paymentId;

    @Column(nullable = false, unique = true)
    private Integer orderId;

    @Column(nullable = false)
    private Integer customerId;

    @Column(nullable = false)
    private Double amount;

    /**
     * PENDING → PAID → REFUNDED
     * PENDING → FAILED
     */
    @Column(nullable = false)
    private String status;           // PENDING | PAID | REFUNDED | FAILED

    /**
     * RAZORPAY | COD | WALLET
     */
    @Column(nullable = false)
    private String mode;

    /** Razorpay order id — e.g. order_Abc123 (null for COD / WALLET) */
    private String razorpayOrderId;

    /** Razorpay payment id — e.g. pay_Abc123 (filled after capture) */
    private String transactionId;

    /** Razorpay HMAC-SHA256 signature (filled after capture) */
    private String razorpaySignature;

    @Column(nullable = false)
    private String currency;

    private LocalDateTime paidAt;

    private LocalDateTime refundedAt;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        if (status == null)  status   = "PENDING";
        if (currency == null) currency = "INR";
    }
}