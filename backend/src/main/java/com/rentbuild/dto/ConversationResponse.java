package com.rentbuild.dto;

import java.time.OffsetDateTime;

public record ConversationResponse(
        Long id,
        VehicleRef vehicle,
        Person otherParty,
        String myRole,
        String lastMessage,
        OffsetDateTime lastMessageAt,
        long unreadCount) {

    public record VehicleRef(Long id, String model, String cityLabel, Long photoId) {
    }

    public record Person(Long id, String name) {
    }
}
