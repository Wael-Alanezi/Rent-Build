package com.rentbuild.dto;

public record SummaryResponse(long unreadMessages, long pendingRequests, long awaitingPayment) {
}
