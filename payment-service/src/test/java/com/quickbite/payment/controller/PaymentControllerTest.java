package com.quickbite.payment.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.quickbite.payment.dto.PaymentRequest;
import com.quickbite.payment.dto.PaymentResponse;
import com.quickbite.payment.dto.WalletResponse;
import com.quickbite.payment.dto.WalletStatementResponse;
import com.quickbite.payment.service.PaymentService;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentControllerTest {

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private PaymentController controller;

    @Test
    void initiatePaymentUsesCustomerHeader() {
        PaymentRequest request = new PaymentRequest();
        request.setOrderId(10);
        PaymentResponse response = PaymentResponse.builder().paymentId(1).customerId(40).build();
        when(paymentService.initiatePayment(request)).thenReturn(response);

        var entity = controller.initiatePayment(request, 40);

        assertEquals(40, request.getCustomerId());
        assertEquals(response, entity.getBody().get("data"));
    }

    @Test
    void verifyPaymentValidatesRequiredFields() {
        PaymentResponse response = PaymentResponse.builder().status("PAID").build();
        when(paymentService.verifyAndCapturePayment("order_1", "pay_1", "sig")).thenReturn(response);

        assertEquals(response, controller.verifyPayment(Map.of(
                "razorpayOrderId", "order_1",
                "razorpayPaymentId", "pay_1",
                "razorpaySignature", "sig"), 40).getBody().get("data"));

        assertThrows(IllegalArgumentException.class,
                () -> controller.verifyPayment(Map.of("razorpayOrderId", "order_1"), 40));
    }

    @Test
    void paymentQueryAndMutationEndpointsDelegate() {
        PaymentResponse response = PaymentResponse.builder().paymentId(1).build();
        when(paymentService.confirmCodPayment(1)).thenReturn(response);
        when(paymentService.getByOrderId(10)).thenReturn(Optional.of(response));
        when(paymentService.getByCustomerId(40)).thenReturn(List.of(response));
        when(paymentService.refundPayment(1, "cancelled")).thenReturn(response);
        when(paymentService.updatePaymentStatus(1, "FAILED")).thenReturn(response);

        assertEquals(response, controller.confirmCod(1).getBody().get("data"));
        assertEquals(response, controller.getByOrder(10).getBody().get("data"));
        assertEquals(List.of(response), controller.getMyPayments(40).getBody().get("data"));
        assertEquals(response, controller.refund(Map.of("paymentId", 1, "reason", "cancelled")).getBody().get("data"));
        assertEquals(response, controller.updateStatus(1, "FAILED").getBody().get("data"));
    }

    @Test
    void getByOrderThrowsWhenMissing() {
        when(paymentService.getByOrderId(404)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> controller.getByOrder(404));
    }

    @Test
    void walletEndpointsUseCustomerHeader() {
        WalletResponse wallet = WalletResponse.builder().customerId(40).balance(100.0).build();
        PaymentResponse payment = PaymentResponse.builder().mode("WALLET").build();
        WalletStatementResponse statement = WalletStatementResponse.builder().type("CREDIT").build();

        when(paymentService.getWalletBalance(40)).thenReturn(wallet);
        when(paymentService.initiateWalletTopUp(40, 100.0, "INR")).thenReturn(wallet);
        when(paymentService.verifyWalletTopUp(40, 100.0, "order_1", "pay_1", "sig")).thenReturn(wallet);
        when(paymentService.payFromWallet(10, 40, 50.0)).thenReturn(payment);
        when(paymentService.getWalletStatements(40)).thenReturn(List.of(statement));

        assertEquals(wallet, controller.getBalance(40).getBody().get("data"));
        assertEquals(wallet, controller.initiateTopUp(Map.of("amount", 100.0), 40).getBody().get("data"));
        assertEquals(wallet, controller.verifyTopUp(Map.of(
                "amount", 100.0,
                "razorpayOrderId", "order_1",
                "razorpayPaymentId", "pay_1",
                "razorpaySignature", "sig"), 40).getBody().get("data"));
        assertEquals(payment, controller.payFromWallet(Map.of("orderId", 10, "amount", 50.0), 40).getBody().get("data"));
        assertEquals(List.of(statement), controller.getStatements(40).getBody().get("data"));

        verify(paymentService).initiateWalletTopUp(40, 100.0, "INR");
    }
}
