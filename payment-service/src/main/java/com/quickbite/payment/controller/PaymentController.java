// controller/PaymentController.java
package com.quickbite.payment.controller;

import com.quickbite.payment.dto.*;
import com.quickbite.payment.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * PaymentController — REST endpoints for QuickBite Payment & Wallet service.
 *
 * Base URL: /api/v1/payments
 *
 * Security: NO Spring Security here — API Gateway validates JWT
 *           and forwards X-User-Id, X-User-Role, X-User-Email as headers.
 *           All customerId values come from X-User-Id header, NOT request body.
 *
 * ─────────────────────────────────────────────────────────────────
 *  RAZORPAY (CARD / UPI) order payment flow:
 *    1. POST  /api/v1/payments/initiate
 *             → returns razorpayOrderId, amountInPaise, keyId
 *    2. Frontend opens Razorpay checkout.js with those values
 *    3. POST  /api/v1/payments/verify
 *             → signature verified, payment marked PAID
 *
 *  COD payment flow:
 *    1. POST  /api/v1/payments/initiate   (mode=COD)
 *             → PENDING record created
 *    2. PUT   /api/v1/payments/cod/{paymentId}/confirm
 *             → PAID after delivery agent confirms delivery
 *
 *  WALLET payment flow:
 *    POST  /api/v1/payments/wallet/pay
 *          → balance deducted, PAID record created
 *
 *  Wallet top-up flow:
 *    1. POST  /api/v1/payments/wallet/topup/initiate
 *             → returns razorpayOrderId + keyId
 *    2. Frontend opens Razorpay checkout.js
 *    3. POST  /api/v1/payments/wallet/topup/verify
 *             → signature verified, balance credited
 * ─────────────────────────────────────────────────────────────────
 */
@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    // =========================================================================
    // ORDER PAYMENT
    // =========================================================================

    /**
     * Step 1 — Initiate payment for an order.
     * customerId is read from X-User-Id header (injected by API Gateway).
     * mode = RAZORPAY → returns Razorpay order details for checkout.js
     * mode = COD      → returns a simple PENDING record
     */
    @PostMapping("/initiate")
    public ResponseEntity<Map<String, Object>> initiatePayment(
            @Valid @RequestBody PaymentRequest request,
            @RequestHeader("X-User-Id") Integer customerId) {

        // Set customerId from secure gateway header
        // — NOT from request body (which could be faked)
        request.setCustomerId(customerId);

        PaymentResponse response =
            paymentService.initiatePayment(request);

        return ok("Payment initiated successfully", response);
    }

    /**
     * Step 3 — Verify Razorpay signature sent by frontend after checkout.
     * Body must contain:
     *   razorpayOrderId, razorpayPaymentId, razorpaySignature
     *
     * X-User-Id not strictly needed here (we look up by razorpayOrderId)
     * but still accepted for audit/logging purposes.
     */
    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyPayment(
            @RequestBody Map<String, String> body,
            @RequestHeader("X-User-Id") Integer customerId) {

        String rzpOrderId   = body.get("razorpayOrderId");
        String rzpPaymentId = body.get("razorpayPaymentId");
        String rzpSignature = body.get("razorpaySignature");

        if (rzpOrderId == null
                || rzpPaymentId == null
                || rzpSignature == null) {
            throw new IllegalArgumentException(
                "razorpayOrderId, razorpayPaymentId " +
                "and razorpaySignature are all required");
        }

        PaymentResponse response =
            paymentService.verifyAndCapturePayment(
                rzpOrderId, rzpPaymentId, rzpSignature);

        return ok("Payment verified and captured", response);
    }

    /**
     * Confirm a COD payment as PAID.
     * Called by delivery-service (via Feign) or delivery agent
     * when the order is delivered.
     * No X-User-Id needed — this is an inter-service call.
     */
    @PutMapping("/cod/{paymentId}/confirm")
    public ResponseEntity<Map<String, Object>> confirmCod(
            @PathVariable Integer paymentId) {

        PaymentResponse response =
            paymentService.confirmCodPayment(paymentId);

        return ok("COD payment confirmed", response);
    }

    // =========================================================================
    // QUERIES
    // =========================================================================

    /**
     * Get payment details by QuickBite orderId.
     * Used by order-service or admin.
     */
    @GetMapping("/order/{orderId}")
    public ResponseEntity<Map<String, Object>> getByOrder(
            @PathVariable Integer orderId) {

        PaymentResponse response =
            paymentService.getByOrderId(orderId)
                .orElseThrow(() -> new IllegalArgumentException(
                    "Payment not found for order #" + orderId));

        return ok("Payment fetched", response);
    }

    /**
     * Get all payments made by the logged-in customer.
     * customerId comes from X-User-Id header — NOT from path.
     * Renamed from /customer/{customerId} → /my
     * Reason: /customer/{id} lets anyone query other users' payments.
     */
    @GetMapping("/my")
    public ResponseEntity<Map<String, Object>> getMyPayments(
            @RequestHeader("X-User-Id") Integer customerId) {

        List<PaymentResponse> payments =
            paymentService.getByCustomerId(customerId);

        return ok("Payments fetched", payments);
    }

    // =========================================================================
    // REFUND
    // =========================================================================

    /**
     * Refund a payment.
     * RAZORPAY → Razorpay refund API is called
     * WALLET / COD → amount credited back to customer wallet
     *
     * Body: { "paymentId": 1, "reason": "order cancelled" }
     *
     * Called by order-service (Feign) on order cancellation.
     * No X-User-Id needed — inter-service call.
     */
    @PostMapping("/refund")
    public ResponseEntity<Map<String, Object>> refund(
            @RequestBody Map<String, Object> body) {

        Integer paymentId = Integer.valueOf(
            body.get("paymentId").toString());

        String reason = body.containsKey("reason")
            ? body.get("reason").toString()
            : null;

        PaymentResponse response =
            paymentService.refundPayment(paymentId, reason);

        return ok("Refund processed successfully", response);
    }

    // =========================================================================
    // STATUS UPDATE  (admin / inter-service)
    // =========================================================================

    /**
     * Manually update a payment status.
     * Admin or inter-service use only.
     */
    @PutMapping("/{paymentId}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable Integer paymentId,
            @RequestParam String status) {

        PaymentResponse response =
            paymentService.updatePaymentStatus(
                paymentId, status);

        return ok("Payment status updated", response);
    }

    // =========================================================================
    // WALLET
    // =========================================================================

    /**
     * Get current wallet balance for the logged-in customer.
     *
     * Changed from: GET /wallet/{customerId}/balance
     * Changed to:   GET /wallet/balance
     *
     * Reason: Path-based customerId allows any user to query
     *         another user's balance. Header is secure.
     */
    @GetMapping("/wallet/balance")
    public ResponseEntity<Map<String, Object>> getBalance(
            @RequestHeader("X-User-Id") Integer customerId) {

        WalletResponse response =
            paymentService.getWalletBalance(customerId);

        return ok("Wallet balance fetched", response);
    }

    /**
     * Step 1 — Initiate wallet top-up via Razorpay.
     *
     * Body: { "amount": 500.0, "currency": "INR" }
     * Note: customerId removed from body — comes from header.
     */
    @PostMapping("/wallet/topup/initiate")
    public ResponseEntity<Map<String, Object>> initiateTopUp(
            @RequestBody Map<String, Object> body,
            @RequestHeader("X-User-Id") Integer customerId) {

        Double amount = Double.valueOf(
            body.get("amount").toString());

        String currency = body.containsKey("currency")
            ? body.get("currency").toString()
            : "INR";

        WalletResponse response =
            paymentService.initiateWalletTopUp(
                customerId, amount, currency);

        return ok(
            "Wallet top-up order created. " +
            "Complete payment via Razorpay.",
            response);
    }

    /**
     * Step 3 — Verify Razorpay signature for wallet top-up
     * and credit the balance.
     *
     * Body: {
     *   "amount": 500.0,
     *   "razorpayOrderId": "...",
     *   "razorpayPaymentId": "...",
     *   "razorpaySignature": "..."
     * }
     * Note: customerId removed from body — comes from header.
     */
    @PostMapping("/wallet/topup/verify")
    public ResponseEntity<Map<String, Object>> verifyTopUp(
            @RequestBody Map<String, Object> body,
            @RequestHeader("X-User-Id") Integer customerId) {

        Double amount = Double.valueOf(
            body.get("amount").toString());
        String rzpOrderId   = body.get(
            "razorpayOrderId").toString();
        String rzpPaymentId = body.get(
            "razorpayPaymentId").toString();
        String rzpSignature = body.get(
            "razorpaySignature").toString();

        WalletResponse response =
            paymentService.verifyWalletTopUp(
                customerId, amount,
                rzpOrderId, rzpPaymentId, rzpSignature);

        return ok("Wallet topped up successfully", response);
    }

    /**
     * Pay for an order directly from wallet balance.
     *
     * Body: { "orderId": 10, "amount": 350.0 }
     * Note: customerId removed from body — comes from header.
     * Throws 400 if balance is insufficient.
     */
    @PostMapping("/wallet/pay")
    public ResponseEntity<Map<String, Object>> payFromWallet(
            @RequestBody Map<String, Object> body,
            @RequestHeader("X-User-Id") Integer customerId) {

        Integer orderId = Integer.valueOf(
            body.get("orderId").toString());
        Double amount = Double.valueOf(
            body.get("amount").toString());

        PaymentResponse response =
            paymentService.payFromWallet(
                orderId, customerId, amount);

        return ok("Order paid from wallet successfully",
            response);
    }

    /**
     * Get wallet transaction history for the logged-in customer,
     * newest first.
     *
     * Changed from: GET /wallet/{customerId}/statements
     * Changed to:   GET /wallet/statements
     *
     * Reason: Same as balance — path exposes other users' data.
     */
    @GetMapping("/wallet/statements")
    public ResponseEntity<Map<String, Object>> getStatements(
            @RequestHeader("X-User-Id") Integer customerId) {

        List<WalletStatementResponse> statements =
            paymentService.getWalletStatements(customerId);

        return ok("Wallet statements fetched", statements);
    }

    // =========================================================================
    // HELPER
    // =========================================================================

    private ResponseEntity<Map<String, Object>> ok(
            String message, Object data) {
        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", message,
            "data",    data
        ));
    }
}