package com.motorinsurance.audit.service;

import com.motorinsurance.audit.entity.AuditLog;
import com.motorinsurance.audit.repository.AuditLogRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes a small audit record for a claim action.
 *
 * Callers must pass the authenticated user id. This service does
 * not accept passwords, tokens, or other credentials.
 */
@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    /**
     * Stores one audit row in the current transaction.
     *
     * @param actorId authenticated user id
     * @param claimId affected claim id
     * @param action short action name
     * @param detailsJson JSON description of the outcome
     */
    @Transactional
    public void record(Long actorId, Long claimId, String action, String detailsJson) {
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .claimId(claimId)
                .action(action)
                .detailsJson(detailsJson)
                .build());
    }
}
