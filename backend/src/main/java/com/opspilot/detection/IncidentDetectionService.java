package com.opspilot.detection;

import com.opspilot.audit.AuditService;
import com.opspilot.incident.*;
import com.opspilot.service.MonitoredService;
import com.opspilot.service.MonitoredServiceRepository;
import com.opspilot.service.ServiceHealthStatus;
import com.opspilot.telemetry.TelemetryEvent;
import com.opspilot.telemetry.TelemetryEventRepository;
import com.opspilot.telemetry.TelemetryEventType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class IncidentDetectionService {

    private final TelemetryEventRepository telemetryRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final IncidentRepository incidentRepository;
    private final IncidentEventRepository incidentEventRepository;
    private final AuditService auditService;
    private final int errorBurstThreshold;
    private final int errorWindowMinutes;
    private final int latencyThresholdMs;

    public IncidentDetectionService(
            TelemetryEventRepository telemetryRepository,
            MonitoredServiceRepository serviceRepository,
            IncidentRepository incidentRepository,
            IncidentEventRepository incidentEventRepository,
            AuditService auditService,
            @Value("${opspilot.detection.error-burst-threshold:3}") int errorBurstThreshold,
            @Value("${opspilot.detection.error-window-minutes:10}") int errorWindowMinutes,
            @Value("${opspilot.detection.latency-threshold-ms:3000}") int latencyThresholdMs) {
        this.telemetryRepository = telemetryRepository;
        this.serviceRepository = serviceRepository;
        this.incidentRepository = incidentRepository;
        this.incidentEventRepository = incidentEventRepository;
        this.auditService = auditService;
        this.errorBurstThreshold = errorBurstThreshold;
        this.errorWindowMinutes = errorWindowMinutes;
        this.latencyThresholdMs = latencyThresholdMs;
    }

    @Transactional
    public Optional<UUID> evaluateTelemetryEvent(TelemetryEvent event) {
        MonitoredService service = serviceRepository.findById(event.getServiceId()).orElse(null);
        if (service == null) {
            return Optional.empty();
        }

        Instant windowStart = Instant.now().minus(errorWindowMinutes, ChronoUnit.MINUTES);
        List<TelemetryEvent> recentEvents = telemetryRepository
                .findByOrganizationIdAndServiceIdAndOccurredAtAfterOrderByOccurredAtDesc(
                        event.getOrganizationId(), service.getId(), windowStart);

        long total = Math.max(1, recentEvents.size());
        long errors = recentEvents.stream().filter(e -> e.getEventType() == TelemetryEventType.ERROR).count();
        double errorRate = Math.round(((errors * 100.0) / total) * 10.0) / 10.0;
        double avgLatency = recentEvents.stream()
                .filter(e -> e.getResponseTimeMs() != null)
                .mapToInt(TelemetryEvent::getResponseTimeMs)
                .average()
                .orElse(service.getAvgLatencyMs());

        service.setErrorRate(errorRate);
        service.setAvgLatencyMs(Math.round(avgLatency * 10.0) / 10.0);
        service.setLastHeartbeatAt(Instant.now());

        boolean errorBurst = errors >= errorBurstThreshold;
        boolean highLatency = avgLatency >= latencyThresholdMs;

        if (errorBurst || errorRate >= 30.0) {
            service.setHealthStatus(ServiceHealthStatus.CRITICAL);
        } else if (highLatency || errorRate >= 10.0) {
            service.setHealthStatus(ServiceHealthStatus.DEGRADED);
        } else {
            service.setHealthStatus(ServiceHealthStatus.HEALTHY);
        }
        serviceRepository.save(service);

        event.setProcessed(true);
        telemetryRepository.save(event);

        if (!errorBurst && !highLatency) {
            return Optional.empty();
        }

        List<IncidentStatus> activeStatuses = List.of(IncidentStatus.OPEN, IncidentStatus.INVESTIGATING, IncidentStatus.MITIGATED);
        Optional<Incident> existingOpen = incidentRepository
                .findFirstByOrganizationIdAndServiceIdAndStatusInOrderByDetectedAtDesc(
                        event.getOrganizationId(), service.getId(), activeStatuses);

        if (existingOpen.isPresent()) {
            Incident active = existingOpen.get();
            active.setErrorRate(errorRate);
            active.setAvgLatencyMs(avgLatency);
            active.setUpdatedAt(Instant.now());
            if (errorBurst && active.getSeverity() != IncidentSeverity.CRITICAL) {
                active.setSeverity(IncidentSeverity.CRITICAL);
            }
            incidentRepository.save(active);
            return Optional.of(active.getId());
        }

        Instant now = Instant.now();
        long count = incidentRepository.countByOrganizationId(event.getOrganizationId()) + 101;
        Incident incident = new Incident();
        incident.setId(UUID.randomUUID());
        incident.setOrganizationId(event.getOrganizationId());
        incident.setServiceId(service.getId());
        incident.setIncidentKey("INC-" + count);
        incident.setTitle(errorBurst
                ? service.getName() + ": Elevated API failure burst (" + errorRate + "% error rate)"
                : service.getName() + ": High response latency (" + Math.round(avgLatency) + " ms)");
        incident.setDescription("Automated detection triggered by " + event.getMessage());
        incident.setSeverity(errorBurst ? IncidentSeverity.CRITICAL : IncidentSeverity.HIGH);
        incident.setStatus(IncidentStatus.OPEN);
        incident.setTriggerMetric(errorBurst ? "ERROR_RATE" : "LATENCY_MS");
        incident.setErrorRate(errorRate);
        incident.setAvgLatencyMs(Math.round(avgLatency * 10.0) / 10.0);
        incident.setDetectedAt(now);
        incident.setUpdatedAt(now);

        Incident saved = incidentRepository.save(incident);
        incidentEventRepository.save(new IncidentEvent(
                UUID.randomUUID(),
                saved.getId(),
                "INCIDENT_DETECTED",
                null,
                "{\"triggerMetric\":\"" + saved.getTriggerMetric() + "\",\"errorRate\":" + errorRate + ",\"avgLatencyMs\":" + avgLatency + "}",
                now
        ));
        auditService.record(event.getOrganizationId(), null, "INCIDENT_AUTO_CREATED", "INCIDENT",
                saved.getIncidentKey(), saved.getTitle());

        return Optional.of(saved.getId());
    }
}
