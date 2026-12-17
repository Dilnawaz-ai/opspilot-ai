package com.opspilot.incident;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentRepository extends JpaRepository<Incident, UUID> {
    List<Incident> findByOrganizationIdOrderByDetectedAtDesc(UUID organizationId);
    Optional<Incident> findByIdAndOrganizationId(UUID id, UUID organizationId);
    Optional<Incident> findFirstByOrganizationIdAndServiceIdAndStatusInOrderByDetectedAtDesc(
            UUID organizationId, UUID serviceId, List<IncidentStatus> statuses);
    Optional<Incident> findFirstByOrganizationIdAndServiceIdAndStatusInOrderByResolvedAtDesc(
            UUID organizationId, UUID serviceId, List<IncidentStatus> statuses);
    boolean existsByOrganizationIdAndServiceIdAndStatusInAndIdNot(
            UUID organizationId, UUID serviceId, List<IncidentStatus> statuses, UUID excludeIncidentId);
    long countByOrganizationId(UUID organizationId);
}
