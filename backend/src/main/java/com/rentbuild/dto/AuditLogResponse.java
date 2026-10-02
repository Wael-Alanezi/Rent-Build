package com.rentbuild.dto;

import java.time.OffsetDateTime;

import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AuditLog;

public record AuditLogResponse(Long id, Long actorId, String actorName, AuditAction action, String entityType,
                               Long entityId, String details, OffsetDateTime createdAt) {

    public static AuditLogResponse from(AuditLog log) {
        return new AuditLogResponse(log.getId(),
                log.getActor() == null ? null : log.getActor().getId(),
                log.getActor() == null ? "System" : log.getActor().getName(),
                log.getAction(), log.getEntityType(), log.getEntityId(), log.getDetails(),
                Times.riyadh(log.getCreatedAt()));
    }
}
