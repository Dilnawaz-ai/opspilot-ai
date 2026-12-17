package com.opspilot.incident;

import com.opspilot.organization.Organization;
import com.opspilot.organization.OrganizationRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Allocates monotonically increasing, tenant-scoped incident keys (e.g., INC-101)
 * using a row-level pessimistic lock on the owning organization.
 */
@Component
public class IncidentKeyGenerator {

    private final OrganizationRepository organizationRepository;

    public IncidentKeyGenerator(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    @Transactional
    public String nextKey(UUID organizationId) {
        Organization org = organizationRepository.findByIdForUpdate(organizationId)
                .orElseThrow(() -> new IllegalStateException("Organization not found: " + organizationId));
        long seq = org.getNextIncidentSeq();
        org.setNextIncidentSeq(seq + 1L);
        organizationRepository.save(org);
        return "INC-" + seq;
    }
}
