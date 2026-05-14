package com.quickbite.payment.service;

import com.quickbite.payment.dto.*;
import com.quickbite.payment.entity.Payment;

import java.util.List;
import java.util.Optional;

public interface PaymentService {

    // ── Order payment ─────────────────────────────────────────────────────────

    /**
     * Initiate payment for an order.
     * <ul>
     *   <li>RAZORPAY → creates a Razorpay order; returns razorpayOrderId + keyId for checkout.js</li>
     *   <li>COD      → persists a PENDING record; no Razorpay call</li>
     * </ul>
     */
    PaymentResponse initiatePayment(PaymentRequest request);

    /**
     * Verify Razorpay HMAC-SHA256 signature sent by frontend after checkout success.
     * Marks the payment PAID on success.
     *
     * @param razorpayOrderId   from Razorpay handler
     * @param razorpayPaymentId from Razorpay handler
     * @param razorpaySignature from Razorpay handler
     */
    PaymentResponse verifyAndCapturePayment(String razorpayOrderId,
                                            String razorpayPaymentId,
                                            String razorpaySignature);

    /**
     * Confirm a COD payment as PAID — called when the delivery agent
     * marks the order as delivered.
     */
    PaymentResponse confirmCodPayment(Integer paymentId);

    // ── Queries ───────────────────────────────────────────────────────────────

    Optional<PaymentResponse> getByOrderId(Integer orderId);

    List<PaymentResponse> getByCustomerId(Integer customerId);

    // ── Refund ────────────────────────────────────────────────────────────────

    /**
     * Refund a payment.
     * <ul>
     *   <li>RAZORPAY → calls Razorpay refund API</li>
     *   <li>WALLET / COD → credits the refund amount back to customer wallet</li>
     * </ul>
     */
    PaymentResponse refundPayment(Integer paymentId, String reason);

    /** Update payment status (admin / internal use). */
    PaymentResponse updatePaymentStatus(Integer paymentId, String status);

    // ── Wallet ────────────────────────────────────────────────────────────────

    /** Get current wallet balance for a customer. */
    WalletResponse getWalletBalance(Integer customerId);

    /**
     * Initiate a Razorpay order for wallet top-up.
     * Returns razorpayOrderId + keyId so the frontend can open checkout.
     */
    WalletResponse initiateWalletTopUp(Integer customerId, Double amount, String currency);

    /**
     * Verify Razorpay callback for wallet top-up and credit the balance.
     */
    WalletResponse verifyWalletTopUp(Integer customerId, Double amount,
                                     String razorpayOrderId,
                                     String razorpayPaymentId,
                                     String razorpaySignature);

    /**
     * Debit wallet balance and create a PAID payment record for the order.
     * Throws {@link IllegalStateException} if balance is insufficient.
     */
    PaymentResponse payFromWallet(Integer orderId, Integer customerId, Double amount);

    /** Full wallet transaction history for a customer, newest first. */
    List<WalletStatementResponse> getWalletStatements(Integer customerId);
}