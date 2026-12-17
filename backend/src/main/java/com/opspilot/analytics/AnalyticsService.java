package com.opspilot.analytics;

import com.opspilot.incident.*;
import com.opspilot.service.MonitoredService;
import com.opspilot.service.MonitoredServiceRepository;
import com.opspilot.service.ServiceHealthStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AnalyticsService {

    private final IncidentRepository incidentRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final AiAnalysisRepository analysisRepository;

    public AnalyticsService(
            IncidentRepository incidentRepository,
            MonitoredServiceRepository serviceRepository,
            AiAnalysisRepository analysisRepository) {
        this.incidentRepository = incidentRepository;
        this.serviceRepository = serviceRepository;
        this.analysisRepository = analysisRepository;
    }

    @Transactional(readOnly = true)
    public AnalyticsDtos.AnalyticsOverview getOverview(UUID organizationId) {
        List<Incident> incidents = incidentRepository.findByOrganizationIdOrderByDetectedAtDesc(organizationId);
        List<MonitoredService> services = serviceRepository.findByOrganizationIdOrderByNameAsc(organizationId);

        long total = incidents.size();
        long active = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.OPEN
                        || i.getStatus() == IncidentStatus.INVESTIGATING
                        || i.getStatus() == IncidentStatus.MITIGATED)
                .count();
        long critical = incidents.stream()
                .filter(i -> i.getSeverity() == IncidentSeverity.CRITICAL
                        && i.getStatus() != IncidentStatus.RESOLVED
                        && i.getStatus() != IncidentStatus.CLOSED)
                .count();
        long resolved = incidents.stream()
                .filter(i -> i.getStatus() == IncidentStatus.RESOLVED || i.getStatus() == IncidentStatus.CLOSED)
                .count();

        double mtta = incidents.stream()
                .filter(i -> i.getAcknowledgedAt() != null)
                .mapToDouble(i -> Duration.between(i.getDetectedAt(), i.getAcknowledgedAt()).toSeconds() / 60.0)
                .average()
                .orElse(0.0);

        double mttr = incidents.stream()
                .filter(i -> (i.getStatus() == IncidentStatus.RESOLVED || i.getStatus() == IncidentStatus.CLOSED)
                        && i.getResolvedAt() != null)
                .mapToDouble(i -> Duration.between(i.getDetectedAt(), i.getResolvedAt()).toSeconds() / 60.0)
                .average()
                .orElse(0.0);

        long healthyServices = services.stream()
                .filter(s -> s.getHealthStatus() == ServiceHealthStatus.HEALTHY)
                .count();
        double availability = services.isEmpty()
                ? 100.0
                : Math.round(((healthyServices * 100.0) / services.size()) * 10.0) / 10.0;

        long analyzedCount = incidents.isEmpty()
                ? 0
                : analysisRepository.findAnalyzedIncidentIds(
                        incidents.stream().map(Incident::getId).toList()).size();
        double aiCompletion = total == 0 ? 100.0 : Math.round(((analyzedCount * 100.0) / total) * 10.0) / 10.0;

        Map<UUID, Long> countsByService = new HashMap<>();
        incidents.forEach(i -> countsByService.merge(i.getServiceId(), 1L, Long::sum));

        List<AnalyticsDtos.ServiceIncidentCount> problematic = services.stream()
                .map(s -> new AnalyticsDtos.ServiceIncidentCount(
                        s.getName(),
                        countsByService.getOrDefault(s.getId(), 0L),
                        s.getErrorRate()))
                .sorted(Comparator.comparingLong(AnalyticsDtos.ServiceIncidentCount::incidentCount).reversed())
                .toList();

        DateTimeFormatter fmt = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);
        Map<String, long[]> trendMap = new TreeMap<>();
        for (Incident inc : incidents) {
            String day = fmt.format(inc.getDetectedAt());
            long[] bucket = trendMap.computeIfAbsent(day, k -> new long[2]);
            bucket[0]++;
            if (inc.getStatus() == IncidentStatus.RESOLVED || inc.getStatus() == IncidentStatus.CLOSED) {
                bucket[1]++;
            }
        }
        List<AnalyticsDtos.TrendPoint> trends = trendMap.entrySet().stream()
                .map(e -> new AnalyticsDtos.TrendPoint(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .toList();

        return new AnalyticsDtos.AnalyticsOverview(
                total,
                active,
                critical,
                resolved,
                Math.round(mtta * 10.0) / 10.0,
                Math.round(mttr * 10.0) / 10.0,
                availability,
                aiCompletion,
                problematic,
                trends
        );
    }
}
