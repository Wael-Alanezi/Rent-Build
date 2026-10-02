package com.rentbuild.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AuditLog;
import com.rentbuild.entity.User;
import com.rentbuild.repository.AuditLogRepository;
import com.rentbuild.repository.UserRepository;

@Service
public class AuditService {

    public static final String BOOKING = "BOOKING";
    public static final String VEHICLE = "VEHICLE";
    public static final String USER = "USER";

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Long actorId, AuditAction action, String entityType, Long entityId, String details) {
        User actor = actorId == null ? null : userRepository.getReferenceById(actorId);
        auditLogRepository.save(new AuditLog(actor, action, entityType, entityId, details));
    }
}
