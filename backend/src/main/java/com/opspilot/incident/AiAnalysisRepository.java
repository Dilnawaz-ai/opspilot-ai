package com.opspilot.incident;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiAnalysisRepository extends JpaRepository<AiAnalysis, UUID> {
    Optional<AiAnalysis> findFirstByIncidentIdOrderByCreatedAtDesc(UUID incidentId);

    @Query("SELECT DISTINCT a.incidentId FROM AiAnalysis a WHERE a.incidentId IN :incidentIds")
    List<UUID> findAnalyzedIncidentIds(@Param("incidentIds") Collection<UUID> incidentIds);
}
