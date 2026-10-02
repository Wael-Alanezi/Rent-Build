package com.rentbuild.payment;

public record GatewayPayment(String id, String status, long amount, String currency, String bookingId,
                             String description) {

    public boolean isPaid() {
        return "paid".equals(status);
    }

    public boolean isFinal() {
        return !"initiated".equals(status) && !"authorized".equals(status);
    }
}
