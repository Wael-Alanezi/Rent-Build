package com.rentbuild.entity;

import java.util.List;

public enum BookingStatus {
    PENDING,
    APPROVED,
    CONFIRMED,
    REJECTED,
    CANCELLED,
    EXPIRED;

    public static final List<BookingStatus> BLOCKING = List.of(APPROVED, CONFIRMED);
}
