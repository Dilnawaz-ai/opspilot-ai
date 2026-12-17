package com.opspilot.incident;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IncidentAssignmentRepository extends JpaRepository<IncidentAssignment, UUID> {
    List<IncidentAssignment> findByIncidentIdAndActiveTrue(UUID incidentId);
    List<IncidentAssignment> findByIncidentIdInAndActiveTrue(Collection<UUID> incidentIds);
    Optional<IncidentAssignment> findFirstByIncidentIdAndActiveTrueOrderByAssignedAtDesc(UUID incidentId);
}
