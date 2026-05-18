package com.opspilot.telemetry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public final class TelemetryDtos {

    private TelemetryDtos() {
    }

    public record IngestEventRequest(
            @NotBlank String eventId,
            @NotBlank String serviceName,
            @NotNull TelemetryEventType eventType,
            Instant timestamp,
            String traceId,
            String requestId,
            @NotBlank String message,
            Map<String, Object> metadata
    ) {}

    public record IngestEventResponse(
            UUID id,
            String eventId,
            String status,
            boolean duplicate,
            UUID detectedIncidentId
    ) {}

    public record TelemetryLogView(
            UUID id,
            String eventId,
            UUID serviceId,
            String serviceName,
            TelemetryEventType eventType,
            String traceId,
            String requestId,
            String message,
            Integer httpStatus,
            Integer responseTimeMs,
            String metadataJson,
            Instant occurredAt,
            boolean processed
    ) {}

    public record KafkaTelemetryPayload(
            UUID telemetryRecordId,
            UUID organizationId,
            UUID serviceId
    ) {}
}
