package com.quickbite.payment.service;

import com.quickbite.payment.config.RazorpayConfig;
import com.quickbite.payment.dto.*;
import com.quickbite.payment.entity.Payment;
import com.quickbite.payment.entity.Wallet;
import com.quickbite.payment.entity.WalletStatement;
import com.quickbite.payment.repository.PaymentRepository;
import com.quickbite.payment.repository.WalletRepository;
import com.quickbite.payment.repository.WalletStatementRepository;
import com.razorpay.Order;
import com.razorpay.Refund;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.json.JSONObject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

    private final PaymentRepository        paymentRepo;
    private final WalletRepository         walletRepo;
    private final WalletStatementRepository stmtRepo;
    private final RazorpayClient           razorpayClient;
    private final RazorpayConfig           razorpayConfig;

    // =========================================================================
    // ORDER PAYMENT
    // =========================================================================

    @Override
    @Transactional
    public PaymentResponse initiatePayment(PaymentRequest request) {
        // Guard: prevent double-initiation for the same order
        paymentRepo.findByOrderId(request.getOrderId()).ifPresent(p -> {
            throw new IllegalStateException(
                    "Payment already exists for order #" + request.getOrderId()
                    + " (status=" + p.getStatus() + ")");
        });

        String mode = request.getMode().toUpperCase();

        if ("COD".equals(mode)) {
            return handleCodInitiation(request);
        } else if ("RAZORPAY".equals(mode)) {
            return handleRazorpayInitiation(request);
        } else {
            throw new IllegalArgumentException(
                    "Unsupported payment mode '" + mode + "'. Use RAZORPAY or COD.");
        }
    }

    /** COD: just persist a PENDING record — no Razorpay call. */
    private PaymentResponse handleCodInitiation(PaymentRequest request) {
        Payment payment = Payment.builder()
                .orderId(request.getOrderId())
                .customerId(request.getCustomerId())
                .amount(request.getAmount())
                .mode("COD")
                .status("PENDING")
                .currency(request.getCurrency())
                .build();

        Payment saved = paymentRepo.save(payment);
        log.info("COD payment record created: paymentId={}, orderId={}", saved.getPaymentId(), saved.getOrderId());
        return toPaymentResponse(saved, null, null, null);
    }

    /** RAZORPAY: create a Razorpay order and persist a PENDING record. */
    private PaymentResponse handleRazorpayInitiation(PaymentRequest request) {
        try {
            long amountInPaise = Math.round(request.getAmount() * 100);

            JSONObject orderReq = new JSONObject();
            orderReq.put("amount", amountInPaise);
            orderReq.put("currency", request.getCurrency());
            orderReq.put("receipt", "order_" + request.getOrderId());
            orderReq.put("payment_capture", 1); // auto-capture on success

            Order rzpOrder = razorpayClient.orders.create(orderReq);
            String rzpOrderId = rzpOrder.get("id");
            log.info("Razorpay order created: {}", rzpOrderId);

            Payment payment = Payment.builder()
                    .orderId(request.getOrderId())
                    .customerId(request.getCustomerId())
                    .amount(request.getAmount())
                    .mode("RAZORPAY")
                    .status("PENDING")
                    .currency(request.getCurrency())
                    .razorpayOrderId(rzpOrderId)
                    .build();

            Payment saved = paymentRepo.save(payment);
            return toPaymentResponse(saved, rzpOrderId, amountInPaise, razorpayConfig.getKeyId());

        } catch (RazorpayException e) {
            log.error("Razorpay order creation failed: {}", e.getMessage());
            throw new RuntimeException("Failed to create Razorpay order: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public PaymentResponse verifyAndCapturePayment(String razorpayOrderId,
                                                   String razorpayPaymentId,
                                                   String razorpaySignature) {
        // 1. Find our Payment row by Razorpay order id
        Payment payment = paymentRepo.findByRazorpayOrderId(razorpayOrderId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No payment found for Razorpay order: " + razorpayOrderId));

        // 2. Verify HMAC-SHA256 signature
        verifyRazorpaySignature(razorpayOrderId, razorpayPaymentId, razorpaySignature);

        // 3. Mark as PAID
        payment.setTransactionId(razorpayPaymentId);
        payment.setRazorpaySignature(razorpaySignature);
        payment.setStatus("PAID");
        payment.setPaidAt(LocalDateTime.now());

        Payment saved = paymentRepo.save(payment);
        log.info("Payment captured: paymentId={}, razorpayPaymentId={}", saved.getPaymentId(), razorpayPaymentId);
        return toPaymentResponse(saved, null, null, null);
    }

    @Override
    @Transactional
    public PaymentResponse confirmCodPayment(Integer paymentId) {
        Payment payment = findPaymentOrThrow(paymentId);

        if (!"COD".equals(payment.getMode())) {
            throw new IllegalStateException("Payment #" + paymentId + " is not a COD payment");
        }
        if ("PAID".equals(payment.getStatus())) {
            throw new IllegalStateException("Payment #" + paymentId + " is already marked PAID");
        }

        payment.setStatus("PAID");
        payment.setPaidAt(LocalDateTime.now());
        Payment saved = paymentRepo.save(payment);
        log.info("COD payment confirmed: paymentId={}", paymentId);
        return toPaymentResponse(saved, null, null, null);
    }

    // =========================================================================
    // QUERIES
    // =========================================================================

    @Override
    public Optional<PaymentResponse> getByOrderId(Integer orderId) {
        return paymentRepo.findByOrderId(orderId)
                .map(p -> toPaymentResponse(p, null, null, null));
    }

    @Override
    public List<PaymentResponse> getByCustomerId(Integer customerId) {
        return paymentRepo.findByCustomerId(customerId)
                .stream()
                .map(p -> toPaymentResponse(p, null, null, null))
                .collect(Collectors.toList());
    }

    // =========================================================================
    // REFUND
    // =========================================================================

    @Override
    @Transactional
    public PaymentResponse refundPayment(Integer paymentId, String reason) {
        Payment payment = findPaymentOrThrow(paymentId);

        if ("REFUNDED".equals(payment.getStatus())) {
            throw new IllegalStateException("Payment #" + paymentId + " is already refunded");
        }
        if (!"PAID".equals(payment.getStatus())) {
            throw new IllegalStateException("Only PAID payments can be refunded (current: " + payment.getStatus() + ")");
        }

        if ("RAZORPAY".equals(payment.getMode())) {
            // Call Razorpay refund API
            initiateRazorpayRefund(payment);
        } else {
            // COD or WALLET → credit the refund back to the customer's wallet
            creditWallet(payment.getCustomerId(), payment.getAmount(),
                    "Refund for order #" + payment.getOrderId()
                            + (reason != null ? " - " + reason : ""));
            log.info("Refund credited to wallet: customerId={}, amount={}", payment.getCustomerId(), payment.getAmount());
        }

        payment.setStatus("REFUNDED");
        payment.setRefundedAt(LocalDateTime.now());
        Payment saved = paymentRepo.save(payment);
        return toPaymentResponse(saved, null, null, null);
    }

    private void initiateRazorpayRefund(Payment payment) {
        try {
            JSONObject refundReq = new JSONObject();
            refundReq.put("amount", Math.round(payment.getAmount() * 100)); // paise

            Refund refund = razorpayClient.payments.refund(payment.getTransactionId(), refundReq);
            log.info("Razorpay refund initiated: refundId={}, paymentId={}", refund.get("id"), payment.getPaymentId());
        } catch (RazorpayException e) {
            log.error("Razorpay refund failed: {}", e.getMessage());
            throw new RuntimeException("Razorpay refund failed: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public PaymentResponse updatePaymentStatus(Integer paymentId, String status) {
        Payment payment = findPaymentOrThrow(paymentId);
        payment.setStatus(status.toUpperCase());
        return toPaymentResponse(paymentRepo.save(payment), null, null, null);
    }

    // =========================================================================
    // WALLET
    // =========================================================================

    @Override
    public WalletResponse getWalletBalance(Integer customerId) {
        Wallet wallet = findOrCreateWallet(customerId);
        return toWalletResponse(wallet, null, null, null);
    }

    @Override
    @Transactional
    public WalletResponse initiateWalletTopUp(Integer customerId, Double amount, String currency) {
        try {
            long amountInPaise = Math.round(amount * 100);
            String receiptId  = "wallet_" + customerId + "_" + System.currentTimeMillis();

            JSONObject orderReq = new JSONObject();
            orderReq.put("amount", amountInPaise);
            orderReq.put("currency", currency != null ? currency : "INR");
            orderReq.put("receipt", receiptId);
            orderReq.put("payment_capture", 1);

            Order rzpOrder = razorpayClient.orders.create(orderReq);
            String rzpOrderId = rzpOrder.get("id");
            log.info("Razorpay wallet top-up order created: {} for customerId={}", rzpOrderId, customerId);

            // Wallet row is not touched yet — balance is credited only after signature verify
            Wallet wallet = findOrCreateWallet(customerId);
            return toWalletResponse(wallet, rzpOrderId, amountInPaise, razorpayConfig.getKeyId());

        } catch (RazorpayException e) {
            log.error("Razorpay wallet top-up order creation failed: {}", e.getMessage());
            throw new RuntimeException("Failed to create Razorpay order for wallet top-up: " + e.getMessage(), e);
        }
    }

    @Override
    @Transactional
    public WalletResponse verifyWalletTopUp(Integer customerId, Double amount,
                                            String razorpayOrderId,
                                            String razorpayPaymentId,
                                            String razorpaySignature) {
        // Verify signature before crediting
        verifyRazorpaySignature(razorpayOrderId, razorpayPaymentId, razorpaySignature);

        Wallet wallet = creditWallet(customerId, amount, "Wallet top-up via Razorpay");
        log.info("Wallet top-up successful: customerId={}, amount={}, newBalance={}", customerId, amount, wallet.getBalance());
        return toWalletResponse(wallet, null, null, null);
    }

    @Override
    @Transactional
    public PaymentResponse payFromWallet(Integer orderId, Integer customerId, Double amount) {
        // Guard: prevent duplicate wallet payments for the same order
        paymentRepo.findByOrderId(orderId).ifPresent(p -> {
            throw new IllegalStateException(
                    "Payment already exists for order #" + orderId
                    + " (status=" + p.getStatus() + ")");
        });

        Wallet wallet = walletRepo.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalStateException(
                        "Wallet not found for customer #" + customerId
                        + ". Please add money to your wallet first."));

        if (wallet.getBalance() < amount) {
            throw new IllegalStateException(
                    "Insufficient wallet balance. Available: ₹" + wallet.getBalance()
                    + ", Required: ₹" + amount);
        }

        // Debit wallet
        double newBalance = wallet.getBalance() - amount;
        wallet.setBalance(newBalance);

        WalletStatement stmt = WalletStatement.builder()
                .wallet(wallet)
                .type("DEBIT")
                .amount(amount)
                .description("Payment for order #" + orderId)
                .balanceAfter(newBalance)
                .build();
        wallet.getStatements().add(stmt);
        walletRepo.save(wallet);

        // Create PAID payment record
        Payment payment = Payment.builder()
                .orderId(orderId)
                .customerId(customerId)
                .amount(amount)
                .mode("WALLET")
                .status("PAID")
                .currency("INR")
                .paidAt(LocalDateTime.now())
                .build();

        Payment saved = paymentRepo.save(payment);
        log.info("Wallet payment successful: customerId={}, orderId={}, amount={}", customerId, orderId, amount);
        return toPaymentResponse(saved, null, null, null);
    }

    @Override
    public List<WalletStatementResponse> getWalletStatements(Integer customerId) {
        Wallet wallet = walletRepo.findByCustomerId(customerId)
                .orElseThrow(() -> new IllegalStateException(
                        "Wallet not found for customer #" + customerId));

        return stmtRepo.findByWallet_WalletIdOrderByCreatedAtDesc(wallet.getWalletId())
                .stream()
                .map(s -> WalletStatementResponse.builder()
                        .statementId(s.getStatementId())
                        .walletId(wallet.getWalletId())
                        .type(s.getType())
                        .amount(s.getAmount())
                        .description(s.getDescription())
                        .balanceAfter(s.getBalanceAfter())
                        .createdAt(s.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    // =========================================================================
    // PRIVATE HELPERS
    // =========================================================================

    /**
     * Finds or auto-creates a wallet for the customer.
     * A wallet is lazily created on first balance check / top-up.
     */
    private Wallet findOrCreateWallet(Integer customerId) {
        return walletRepo.findByCustomerId(customerId)
                .orElseGet(() -> {
                    Wallet w = Wallet.builder()
                            .customerId(customerId)
                            .balance(0.0)
                            .build();
                    Wallet saved = walletRepo.save(w);
                    log.info("New wallet created for customerId={}", customerId);
                    return saved;
                });
    }

    /**
     * Credits an amount to a customer's wallet and appends a CREDIT statement row.
     * Creates the wallet automatically if it doesn't exist yet.
     */
    private Wallet creditWallet(Integer customerId, Double amount, String description) {
        Wallet wallet    = findOrCreateWallet(customerId);
        double newBalance = wallet.getBalance() + amount;
        wallet.setBalance(newBalance);

        WalletStatement stmt = WalletStatement.builder()
                .wallet(wallet)
                .type("CREDIT")
                .amount(amount)
                .description(description)
                .balanceAfter(newBalance)
                .build();
        wallet.getStatements().add(stmt);
        return walletRepo.save(wallet);
    }

    private Payment findPaymentOrThrow(Integer paymentId) {
        return paymentRepo.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Payment not found: #" + paymentId));
    }

    /**
     * Verifies Razorpay HMAC-SHA256 signature.
     * payload = razorpayOrderId + "|" + razorpayPaymentId
     * Throws {@link SecurityException} on mismatch.
     */
    private void verifyRazorpaySignature(String orderId, String paymentId, String signature) {
        try {
            String payload = orderId + "|" + paymentId;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(
                    razorpayConfig.getKeySecret().getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"));
            byte[] hash     = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String computed = HexFormat.of().formatHex(hash);

            if (!computed.equals(signature)) {
                log.warn("Razorpay signature mismatch for orderId={}", orderId);
                throw new SecurityException("Invalid Razorpay payment signature");
            }
            log.info("Razorpay signature verified for orderId={}", orderId);
        } catch (SecurityException se) {
            throw se;
        } catch (Exception e) {
            throw new RuntimeException("Signature verification error: " + e.getMessage(), e);
        }
    }

    // =========================================================================
    // MAPPERS
    // =========================================================================

    private PaymentResponse toPaymentResponse(Payment p,
                                               String rzpOrderId,
                                               Long amountInPaise,
                                               String keyId) {
        return PaymentResponse.builder()
                .paymentId(p.getPaymentId())
                .orderId(p.getOrderId())
                .customerId(p.getCustomerId())
                .amount(p.getAmount())
                .status(p.getStatus())
                .mode(p.getMode())
                .currency(p.getCurrency())
                .razorpayOrderId(rzpOrderId != null ? rzpOrderId : p.getRazorpayOrderId())
                .amountInPaise(amountInPaise)
                .keyId(keyId)
                .transactionId(p.getTransactionId())
                .paidAt(p.getPaidAt())
                .createdAt(p.getCreatedAt())
                .build();
    }

    private WalletResponse toWalletResponse(Wallet w,
                                             String rzpOrderId,
                                             Long amountInPaise,
                                             String keyId) {
        return WalletResponse.builder()
                .walletId(w.getWalletId())
                .customerId(w.getCustomerId())
                .balance(w.getBalance())
                .createdAt(w.getCreatedAt())
                .razorpayOrderId(rzpOrderId)
                .amountInPaise(amountInPaise)
                .keyId(keyId)
                .build();
    }
}