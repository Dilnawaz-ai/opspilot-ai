package com.opspilot.audit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(UUID organizationId, UUID userId, String action, String resourceType, String resourceId, String details) {
        auditLogRepository.save(new AuditLog(
                UUID.randomUUID(),
                organizationId,
                userId,
                action,
                resourceType,
                resourceId,
                details,
                Instant.now()
        ));
    }

    @Transactional(readOnly = true)
    public List<AuditLog> listRecent(UUID organizationId) {
        return auditLogRepository.findTop100ByOrganizationIdOrderByCreatedAtDesc(organizationId);
    }
}
