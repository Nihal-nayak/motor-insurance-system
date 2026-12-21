package com.motorinsurance.audit.repository;

import com.motorinsurance.audit.entity.AuditLog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Persists audit records for claim lifecycle actions.
 */
@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
