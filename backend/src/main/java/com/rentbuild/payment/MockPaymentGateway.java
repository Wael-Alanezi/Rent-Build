package com.rentbuild.payment;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "mock", matchIfMissing = true)
public class MockPaymentGateway implements PaymentGateway {

    private final Map<String, GatewayPayment> payments = new ConcurrentHashMap<>();

    @Override
    public String name() {
        return "MOCK";
    }

    @Override
    public String publishableKey() {
        return null;
    }

    public GatewayPayment createPaidPayment(Long bookingId, long amountHalalas) {
        String id = "mock_" + UUID.randomUUID();
        GatewayPayment payment = new GatewayPayment(id, "paid", amountHalalas, "SAR", String.valueOf(bookingId),
                PaymentDescriptions.forBooking(bookingId));
        payments.put(id, payment);
        return payment;
    }

    @Override
    public GatewayPayment fetchPayment(String paymentId) {
        GatewayPayment payment = payments.get(paymentId);
        if (payment == null) {
            throw new PaymentProviderException(HttpStatus.NOT_FOUND, "Payment not found at the payment provider");
        }
        return payment;
    }
}
