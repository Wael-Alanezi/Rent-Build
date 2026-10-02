package com.rentbuild.payment;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PaymentDescriptions {

    private static final Pattern BOOKING_ID = Pattern.compile("booking #(\\d+)$");

    private PaymentDescriptions() {
    }

    public static String forBooking(Long bookingId) {
        return "Rent & Build booking #" + bookingId;
    }

    public static String bookingIdFrom(String description) {
        if (description == null) {
            return null;
        }
        Matcher matcher = BOOKING_ID.matcher(description);
        return matcher.find() ? matcher.group(1) : null;
    }
}
