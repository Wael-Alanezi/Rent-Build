package com.rentbuild.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.rentbuild.entity.AuditAction;
import com.rentbuild.entity.AuditLog;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByEntityTypeAndEntityIdOrderByIdAsc(String entityType, Long entityId);

    long countByAction(AuditAction action);

    @EntityGraph(attributePaths = "actor")
    Page<AuditLog> findAllByOrderByIdDesc(Pageable pageable);
}
