package com.opspilot.telemetry;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TelemetryEventRepository extends JpaRepository<TelemetryEvent, UUID> {
    boolean existsByOrganizationIdAndExternalEventId(UUID organizationId, String externalEventId);

    Optional<TelemetryEvent> findByOrganizationIdAndExternalEventId(UUID organizationId, String externalEventId);

    List<TelemetryEvent> findTop100ByOrganizationIdAndServiceIdOrderByOccurredAtDesc(UUID organizationId, UUID serviceId);

    List<TelemetryEvent> findTop100ByOrganizationIdOrderByOccurredAtDesc(UUID organizationId);

    List<TelemetryEvent> findByOrganizationIdAndServiceIdAndOccurredAtAfterOrderByOccurredAtDesc(
            UUID organizationId, UUID serviceId, Instant after);

    List<TelemetryEvent> findByOrganizationIdAndTraceIdOrderByOccurredAtAsc(UUID organizationId, String traceId);
}
