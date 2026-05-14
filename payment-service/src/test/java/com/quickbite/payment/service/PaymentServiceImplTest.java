package com.quickbite.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.payment.config.RazorpayConfig;
import com.quickbite.payment.dto.PaymentRequest;
import com.quickbite.payment.entity.Payment;
import com.quickbite.payment.entity.Wallet;
import com.quickbite.payment.entity.WalletStatement;
import com.quickbite.payment.repository.PaymentRepository;
import com.quickbite.payment.repository.WalletRepository;
import com.quickbite.payment.repository.WalletStatementRepository;
import com.razorpay.RazorpayClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private PaymentRepository paymentRepo;

    @Mock
    private WalletRepository walletRepo;

    @Mock
    private WalletStatementRepository stmtRepo;

    @Mock
    private RazorpayClient razorpayClient;

    @Mock
    private RazorpayConfig razorpayConfig;

    @InjectMocks
    private PaymentServiceImpl service;

    @Test
    void initiateCodPaymentCreatesPendingPayment() {
        PaymentRequest request = paymentRequest("COD");
        when(paymentRepo.findByOrderId(101)).thenReturn(Optional.empty());
        when(paymentRepo.save(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setPaymentId(1);
            return payment;
        });

        var response = service.initiatePayment(request);

        assertEquals(1, response.getPaymentId());
        assertEquals("COD", response.getMode());
        assertEquals("PENDING", response.getStatus());
    }

    @Test
    void initiatePaymentRejectsDuplicateAndUnsupportedMode() {
        PaymentRequest request = paymentRequest("COD");
        when(paymentRepo.findByOrderId(101)).thenReturn(Optional.of(payment("PAID", "COD")));
        assertThrows(IllegalStateException.class, () -> service.initiatePayment(request));

        PaymentRequest badMode = paymentRequest("CHEQUE");
        when(paymentRepo.findByOrderId(101)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.initiatePayment(badMode));
    }

    @Test
    void verifyAndCapturePaymentValidatesSignatureAndMarksPaid() throws Exception {
        Payment payment = payment("PENDING", "RAZORPAY");
        payment.setRazorpayOrderId("order_1");
        when(paymentRepo.findByRazorpayOrderId("order_1")).thenReturn(Optional.of(payment));
        when(razorpayConfig.getKeySecret()).thenReturn("secret");
        when(paymentRepo.save(payment)).thenReturn(payment);

        var response = service.verifyAndCapturePayment("order_1", "pay_1", signature("order_1", "pay_1", "secret"));

        assertEquals("PAID", response.getStatus());
        assertEquals("pay_1", response.getTransactionId());
    }

    @Test
    void verifyAndCapturePaymentRejectsInvalidSignature() {
        Payment payment = payment("PENDING", "RAZORPAY");
        payment.setRazorpayOrderId("order_1");
        when(paymentRepo.findByRazorpayOrderId("order_1")).thenReturn(Optional.of(payment));
        when(razorpayConfig.getKeySecret()).thenReturn("secret");

        assertThrows(SecurityException.class,
                () -> service.verifyAndCapturePayment("order_1", "pay_1", "bad-signature"));
    }

    @Test
    void confirmCodPaymentMarksPendingCodPaid() {
        Payment payment = payment("PENDING", "COD");
        when(paymentRepo.findById(1)).thenReturn(Optional.of(payment));
        when(paymentRepo.save(payment)).thenReturn(payment);

        var response = service.confirmCodPayment(1);

        assertEquals("PAID", response.getStatus());
    }

    @Test
    void confirmCodPaymentRejectsNonCodOrAlreadyPaid() {
        when(paymentRepo.findById(1)).thenReturn(Optional.of(payment("PENDING", "RAZORPAY")));
        assertThrows(IllegalStateException.class, () -> service.confirmCodPayment(1));

        when(paymentRepo.findById(2)).thenReturn(Optional.of(payment("PAID", "COD")));
        assertThrows(IllegalStateException.class, () -> service.confirmCodPayment(2));
    }

    @Test
    void queryMethodsMapPayments() {
        Payment payment = payment("PAID", "COD");
        when(paymentRepo.findByOrderId(101)).thenReturn(Optional.of(payment));
        when(paymentRepo.findByCustomerId(40)).thenReturn(List.of(payment));

        assertEquals(101, service.getByOrderId(101).orElseThrow().getOrderId());
        assertEquals(1, service.getByCustomerId(40).size());
    }

    @Test
    void refundCodCreditsWalletAndMarksRefunded() {
        Payment payment = payment("PAID", "COD");
        Wallet wallet = wallet(40, 100.0);
        when(paymentRepo.findById(1)).thenReturn(Optional.of(payment));
        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.of(wallet));
        when(walletRepo.save(wallet)).thenReturn(wallet);
        when(paymentRepo.save(payment)).thenReturn(payment);

        var response = service.refundPayment(1, "cancelled");

        assertEquals("REFUNDED", response.getStatus());
        assertEquals(350.0, wallet.getBalance());
        assertEquals(1, wallet.getStatements().size());
    }

    @Test
    void refundRejectsInvalidStatuses() {
        when(paymentRepo.findById(1)).thenReturn(Optional.of(payment("REFUNDED", "COD")));
        assertThrows(IllegalStateException.class, () -> service.refundPayment(1, null));

        when(paymentRepo.findById(2)).thenReturn(Optional.of(payment("PENDING", "COD")));
        assertThrows(IllegalStateException.class, () -> service.refundPayment(2, null));
    }

    @Test
    void updatePaymentStatusUppercasesStatus() {
        Payment payment = payment("PENDING", "COD");
        when(paymentRepo.findById(1)).thenReturn(Optional.of(payment));
        when(paymentRepo.save(payment)).thenReturn(payment);

        assertEquals("FAILED", service.updatePaymentStatus(1, "failed").getStatus());
    }

    @Test
    void walletBalanceCreatesWalletWhenMissing() {
        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.empty());
        when(walletRepo.save(any(Wallet.class))).thenAnswer(invocation -> {
            Wallet wallet = invocation.getArgument(0);
            wallet.setWalletId(8);
            return wallet;
        });

        var response = service.getWalletBalance(40);

        assertEquals(8, response.getWalletId());
        assertEquals(0.0, response.getBalance());
    }

    @Test
    void verifyWalletTopUpCreditsWalletAfterSignature() throws Exception {
        Wallet wallet = wallet(40, 10.0);
        when(razorpayConfig.getKeySecret()).thenReturn("secret");
        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.of(wallet));
        when(walletRepo.save(wallet)).thenReturn(wallet);

        var response = service.verifyWalletTopUp(40, 90.0, "order_wallet", "pay_wallet",
                signature("order_wallet", "pay_wallet", "secret"));

        assertEquals(100.0, response.getBalance());
        assertEquals(1, wallet.getStatements().size());
    }

    @Test
    void payFromWalletDebitsBalanceAndCreatesPaidPayment() {
        Wallet wallet = wallet(40, 500.0);
        when(paymentRepo.findByOrderId(101)).thenReturn(Optional.empty());
        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.of(wallet));
        when(walletRepo.save(wallet)).thenReturn(wallet);
        when(paymentRepo.save(any(Payment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.payFromWallet(101, 40, 250.0);

        assertEquals("WALLET", response.getMode());
        assertEquals("PAID", response.getStatus());
        assertEquals(250.0, wallet.getBalance());
    }

    @Test
    void payFromWalletRejectsDuplicateMissingWalletAndInsufficientBalance() {
        when(paymentRepo.findByOrderId(101)).thenReturn(Optional.of(payment("PAID", "WALLET")));
        assertThrows(IllegalStateException.class, () -> service.payFromWallet(101, 40, 250.0));

        when(paymentRepo.findByOrderId(102)).thenReturn(Optional.empty());
        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class, () -> service.payFromWallet(102, 40, 250.0));

        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.of(wallet(40, 10.0)));
        assertThrows(IllegalStateException.class, () -> service.payFromWallet(102, 40, 250.0));
    }

    @Test
    void getWalletStatementsMapsNewestStatements() {
        Wallet wallet = wallet(40, 100.0);
        wallet.setWalletId(2);
        WalletStatement statement = WalletStatement.builder()
                .statementId(9)
                .wallet(wallet)
                .type("CREDIT")
                .amount(100.0)
                .description("topup")
                .balanceAfter(100.0)
                .build();
        when(walletRepo.findByCustomerId(40)).thenReturn(Optional.of(wallet));
        when(stmtRepo.findByWallet_WalletIdOrderByCreatedAtDesc(2)).thenReturn(List.of(statement));

        var response = service.getWalletStatements(40);

        assertEquals(1, response.size());
        assertEquals("CREDIT", response.get(0).getType());
    }

    @Test
    void missingPaymentAndWalletThrowHelpfulErrors() {
        when(paymentRepo.findById(99)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.confirmCodPayment(99));

        when(walletRepo.findByCustomerId(99)).thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class, () -> service.getWalletStatements(99));
    }

    private PaymentRequest paymentRequest(String mode) {
        PaymentRequest request = new PaymentRequest();
        request.setOrderId(101);
        request.setCustomerId(40);
        request.setAmount(250.0);
        request.setMode(mode);
        request.setCurrency("INR");
        return request;
    }

    private Payment payment(String status, String mode) {
        return Payment.builder()
                .paymentId(1)
                .orderId(101)
                .customerId(40)
                .amount(250.0)
                .mode(mode)
                .status(status)
                .currency("INR")
                .transactionId("txn_1")
                .build();
    }

    private Wallet wallet(Integer customerId, Double balance) {
        return Wallet.builder()
                .walletId(1)
                .customerId(customerId)
                .balance(balance)
                .statements(new ArrayList<>())
                .build();
    }

    private String signature(String orderId, String paymentId, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal((orderId + "|" + paymentId).getBytes(StandardCharsets.UTF_8)));
    }
}
