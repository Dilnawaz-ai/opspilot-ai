package com.opspilot.incident;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, UUID> {
    Optional<AiAnalysis> findFirstByIncidentIdOrderByCreatedAtDesc(UUID incidentId);
}
