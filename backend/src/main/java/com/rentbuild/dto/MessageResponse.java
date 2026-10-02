package com.rentbuild.dto;

import java.time.OffsetDateTime;

import com.rentbuild.entity.Message;

public record MessageResponse(Long id, Long senderId, String senderName, String content, OffsetDateTime sentAt,
                              boolean mine) {

    public static MessageResponse from(Message message, Long currentUserId) {
        return new MessageResponse(message.getId(), message.getSender().getId(), message.getSender().getName(),
                message.getContent(), Times.riyadh(message.getSentAt()),
                message.getSender().getId().equals(currentUserId));
    }
}
