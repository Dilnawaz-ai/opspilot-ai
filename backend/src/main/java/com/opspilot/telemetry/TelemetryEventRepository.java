package com.opspilot.telemetry;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TelemetryEventRepository extends JpaRepository<TelemetryEvent, UUID> {
    boolean existsByOrganizationIdAndExternalEventId(UUID organizationId, String externalEventId);

    Optional<TelemetryEvent> findByOrganizationIdAndExternalEventId(UUID organizationId, String externalEventId);

    List<TelemetryEvent> findTop100ByOrganizationIdAndServiceIdOrderByOccurredAtDesc(UUID organizationId, UUID serviceId);

    List<TelemetryEvent> findTop100ByOrganizationIdOrderByOccurredAtDesc(UUID organizationId);

    @Query("""
            SELECT e FROM TelemetryEvent e
            WHERE e.organizationId = :orgId
              AND (:serviceId IS NULL OR e.serviceId = :serviceId)
              AND (
                   LOWER(e.message) LIKE LOWER(CONCAT('%', :q, '%'))
                OR (e.traceId IS NOT NULL AND LOWER(e.traceId) LIKE LOWER(CONCAT('%', :q, '%')))
                OR LOWER(e.externalEventId) LIKE LOWER(CONCAT('%', :q, '%'))
              )
            ORDER BY e.occurredAt DESC
            """)
    List<TelemetryEvent> searchByQuery(
            @Param("orgId") UUID organizationId,
            @Param("serviceId") UUID serviceId,
            @Param("q") String query,
            Pageable pageable);

    List<TelemetryEvent> findByOrganizationIdAndServiceIdAndOccurredAtAfterOrderByOccurredAtDesc(
            UUID organizationId, UUID serviceId, Instant after);

    List<TelemetryEvent> findByOrganizationIdAndTraceIdOrderByOccurredAtAsc(UUID organizationId, String traceId);
}
