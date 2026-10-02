package com.rentbuild.payment;

public interface PaymentGateway {

    String name();

    String publishableKey();

    GatewayPayment fetchPayment(String paymentId);
}
