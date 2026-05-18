package com.opspilot.telemetry;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opspilot.common.ResourceNotFoundException;
import com.opspilot.detection.IncidentDetectionService;
import com.opspilot.service.MonitoredService;
import com.opspilot.service.MonitoredServiceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class TelemetryIngestionService {

    private static final Logger log = LoggerFactory.getLogger(TelemetryIngestionService.class);

    private final TelemetryEventRepository telemetryRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final IncidentDetectionService detectionService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final boolean kafkaEnabled;
    private final String telemetryTopic;

    public TelemetryIngestionService(
            TelemetryEventRepository telemetryRepository,
            MonitoredServiceRepository serviceRepository,
            IncidentDetectionService detectionService,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${opspilot.kafka.enabled:true}") boolean kafkaEnabled,
            @Value("${opspilot.kafka.topics.telemetry:opspilot.telemetry.events}") String telemetryTopic) {
        this.telemetryRepository = telemetryRepository;
        this.serviceRepository = serviceRepository;
        this.detectionService = detectionService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.kafkaEnabled = kafkaEnabled;
        this.telemetryTopic = telemetryTopic;
    }

    @Transactional
    public TelemetryDtos.IngestEventResponse ingest(UUID organizationId, TelemetryDtos.IngestEventRequest request) {
        Optional<TelemetryEvent> existing = telemetryRepository
                .findByOrganizationIdAndExternalEventId(organizationId, request.eventId().trim());
        if (existing.isPresent()) {
            return new TelemetryDtos.IngestEventResponse(
                    existing.get().getId(),
                    existing.get().getExternalEventId(),
                    "DUPLICATE_IGNORED",
                    true,
                    null
            );
        }

        MonitoredService service = serviceRepository
                .findFirstByOrganizationIdAndNameIgnoreCase(organizationId, request.serviceName().trim())
                .orElseThrow(() -> new ResourceNotFoundException("Service not registered: " + request.serviceName()));

        TelemetryEvent event = new TelemetryEvent();
        event.setId(UUID.randomUUID());
        event.setOrganizationId(organizationId);
        event.setServiceId(service.getId());
        event.setExternalEventId(request.eventId().trim());
        event.setEventType(request.eventType());
        event.setTraceId(request.traceId());
        event.setRequestId(request.requestId());
        event.setMessage(request.message());
        event.setOccurredAt(request.timestamp() != null ? request.timestamp() : Instant.now());
        event.setIngestedAt(Instant.now());
        event.setProcessed(false);

        if (request.metadata() != null) {
            event.setHttpStatus(extractInt(request.metadata().get("httpStatus")));
            event.setResponseTimeMs(extractInt(request.metadata().get("responseTimeMs")));
            try {
                event.setMetadataJson(objectMapper.writeValueAsString(request.metadata()));
            } catch (JsonProcessingException ignored) {
                event.setMetadataJson("{}");
            }
        }

        TelemetryEvent saved;
        try {
            saved = telemetryRepository.save(event);
        } catch (DataIntegrityViolationException duplicateRace) {
            return new TelemetryDtos.IngestEventResponse(
                    null, request.eventId().trim(), "DUPLICATE_IGNORED", true, null);
        }

        if (kafkaEnabled) {
            try {
                String payload = objectMapper.writeValueAsString(
                        new TelemetryDtos.KafkaTelemetryPayload(saved.getId(), organizationId, service.getId()));
                kafkaTemplate.send(telemetryTopic, service.getId().toString(), payload);
                return new TelemetryDtos.IngestEventResponse(
                        saved.getId(), saved.getExternalEventId(), "QUEUED_KAFKA", false, null);
            } catch (Exception ex) {
                log.warn("Kafka publish failed for event {}; falling back to synchronous evaluation: {}",
                        saved.getExternalEventId(), ex.getMessage());
            }
        }

        Optional<UUID> detectedIncidentId = detectionService.evaluateTelemetryEvent(saved);
        return new TelemetryDtos.IngestEventResponse(
                saved.getId(), saved.getExternalEventId(), "PROCESSED", false, detectedIncidentId.orElse(null));
    }

    @Transactional(readOnly = true)
    public List<TelemetryDtos.TelemetryLogView> searchLogs(
            UUID organizationId, UUID serviceId, String traceId, String query) {
        List<TelemetryEvent> events;
        if (traceId != null && !traceId.isBlank()) {
            events = telemetryRepository.findByOrganizationIdAndTraceIdOrderByOccurredAtAsc(organizationId, traceId.trim());
        } else if (serviceId != null) {
            events = telemetryRepository.findTop100ByOrganizationIdAndServiceIdOrderByOccurredAtDesc(organizationId, serviceId);
        } else {
            events = telemetryRepository.findTop100ByOrganizationIdOrderByOccurredAtDesc(organizationId);
        }

        Map<UUID, String> serviceNames = new HashMap<>();
        serviceRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .forEach(s -> serviceNames.put(s.getId(), s.getName()));

        String normalizedQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";

        return events.stream()
                .filter(e -> normalizedQuery.isEmpty()
                        || e.getMessage().toLowerCase(Locale.ROOT).contains(normalizedQuery)
                        || (e.getTraceId() != null && e.getTraceId().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                        || e.getExternalEventId().toLowerCase(Locale.ROOT).contains(normalizedQuery))
                .map(e -> new TelemetryDtos.TelemetryLogView(
                        e.getId(),
                        e.getExternalEventId(),
                        e.getServiceId(),
                        serviceNames.getOrDefault(e.getServiceId(), "unknown"),
                        e.getEventType(),
                        e.getTraceId(),
                        e.getRequestId(),
                        e.getMessage(),
                        e.getHttpStatus(),
                        e.getResponseTimeMs(),
                        e.getMetadataJson(),
                        e.getOccurredAt(),
                        e.isProcessed()
                ))
                .toList();
    }

    private Integer extractInt(Object value) {
        if (value instanceof Number n) {
            return n.intValue();
        }
        if (value instanceof String s) {
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
