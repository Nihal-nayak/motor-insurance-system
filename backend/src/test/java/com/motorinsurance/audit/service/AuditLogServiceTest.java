package com.motorinsurance.audit.service;

import com.motorinsurance.audit.entity.AuditLog;
import com.motorinsurance.audit.repository.AuditLogRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for AuditLogService.
 */
@ExtendWith(MockitoExtension.class)
class AuditLogServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @InjectMocks
    private AuditLogService auditLogService;

    @Test
    void recordsAuditLogEntryWithCorrectDetails() {
        Long actorId = 101L;
        Long claimId = 5L;
        String action = "SETTLEMENT_CREATED";
        String detailsJson = "{\"claimNumber\":\"CLM-1001\",\"approvedAmount\":23000.00}";

        auditLogService.record(actorId, claimId, action, detailsJson);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogRepository).save(captor.capture());

        AuditLog saved = captor.getValue();
        assertEquals(actorId, saved.getActorId());
        assertEquals(claimId, saved.getClaimId());
        assertEquals(action, saved.getAction());
        assertEquals(detailsJson, saved.getDetailsJson());
    }
}
