package com.opspilot.incident;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opspilot.audit.AuditService;
import com.opspilot.common.ResourceNotFoundException;
import com.opspilot.notification.NotificationService;
import com.opspilot.organization.OrganizationMemberRepository;
import com.opspilot.service.MonitoredService;
import com.opspilot.service.MonitoredServiceRepository;
import com.opspilot.service.ServiceHealthStatus;
import com.opspilot.telemetry.TelemetryEvent;
import com.opspilot.telemetry.TelemetryEventRepository;
import com.opspilot.telemetry.TelemetryEventType;
import com.opspilot.user.User;
import com.opspilot.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.*;

@Service
public class IncidentService {

    private static final List<IncidentStatus> ACTIVE_STATUSES =
            List.of(IncidentStatus.OPEN, IncidentStatus.INVESTIGATING, IncidentStatus.MITIGATED);
    private static final Map<String, Integer> PRIORITY_RANK = Map.of(
            "CRITICAL", 0,
            "HIGH", 1,
            "MEDIUM", 2,
            "LOW", 3
    );

    private final IncidentRepository incidentRepository;
    private final IncidentEventRepository eventRepository;
    private final IncidentAssignmentRepository assignmentRepository;
    private final IncidentCommentRepository commentRepository;
    private final AiAnalysisRepository analysisRepository;
    private final RecommendationRepository recommendationRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final TelemetryEventRepository telemetryRepository;
    private final UserRepository userRepository;
    private final OrganizationMemberRepository memberRepository;
    private final IncidentKeyGenerator incidentKeyGenerator;
    private final AiAnalyzerClient aiAnalyzerClient;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    public IncidentService(
            IncidentRepository incidentRepository,
            IncidentEventRepository eventRepository,
            IncidentAssignmentRepository assignmentRepository,
            IncidentCommentRepository commentRepository,
            AiAnalysisRepository analysisRepository,
            RecommendationRepository recommendationRepository,
            MonitoredServiceRepository serviceRepository,
            TelemetryEventRepository telemetryRepository,
            UserRepository userRepository,
            OrganizationMemberRepository memberRepository,
            IncidentKeyGenerator incidentKeyGenerator,
            AiAnalyzerClient aiAnalyzerClient,
            NotificationService notificationService,
            AuditService auditService,
            ObjectMapper objectMapper,
            TransactionTemplate transactionTemplate) {
        this.incidentRepository = incidentRepository;
        this.eventRepository = eventRepository;
        this.assignmentRepository = assignmentRepository;
        this.commentRepository = commentRepository;
        this.analysisRepository = analysisRepository;
        this.recommendationRepository = recommendationRepository;
        this.serviceRepository = serviceRepository;
        this.telemetryRepository = telemetryRepository;
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
        this.incidentKeyGenerator = incidentKeyGenerator;
        this.aiAnalyzerClient = aiAnalyzerClient;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public List<IncidentDtos.IncidentSummaryView> listIncidents(UUID organizationId, IncidentStatus statusFilter) {
        Map<UUID, String> serviceNames = new HashMap<>();
        serviceRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .forEach(s -> serviceNames.put(s.getId(), s.getName()));

        List<Incident> incidents = incidentRepository.findByOrganizationIdOrderByDetectedAtDesc(organizationId).stream()
                .filter(i -> statusFilter == null || i.getStatus() == statusFilter)
                .toList();
        if (incidents.isEmpty()) {
            return List.of();
        }

        List<UUID> incidentIds = incidents.stream().map(Incident::getId).toList();
        Map<UUID, IncidentAssignment> activeAssignByIncident = new HashMap<>();
        Set<UUID> assigneeIds = new HashSet<>();
        for (IncidentAssignment a : assignmentRepository.findByIncidentIdInAndActiveTrue(incidentIds)) {
            activeAssignByIncident.merge(a.getIncidentId(), a,
                    (a1, a2) -> a1.getAssignedAt().isAfter(a2.getAssignedAt()) ? a1 : a2);
            assigneeIds.add(a.getAssignedTo());
        }

        Map<UUID, String> userNames = new HashMap<>();
        if (!assigneeIds.isEmpty()) {
            userRepository.findAllById(assigneeIds).forEach(u -> userNames.put(u.getId(), u.getName()));
        }

        return incidents.stream()
                .map(i -> {
                    IncidentAssignment assign = activeAssignByIncident.get(i.getId());
                    UUID assignedId = assign != null ? assign.getAssignedTo() : null;
                    String assignedName = assignedId != null ? userNames.get(assignedId) : null;
                    return toSummaryWithAssignee(i, serviceNames.getOrDefault(i.getServiceId(), "unknown"), assignedId, assignedName);
                })
                .toList();
    }

    @Transactional
    public IncidentDtos.IncidentSummaryView createIncident(
            UUID organizationId, UUID actorUserId, IncidentDtos.CreateIncidentRequest request) {
        MonitoredService service = serviceRepository.findByIdAndOrganizationId(request.serviceId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found: " + request.serviceId()));

        Instant now = Instant.now();
        String incidentKey = incidentKeyGenerator.nextKey(organizationId);

        Incident incident = new Incident();
        incident.setId(UUID.randomUUID());
        incident.setOrganizationId(organizationId);
        incident.setServiceId(service.getId());
        incident.setIncidentKey(incidentKey);
        incident.setTitle(request.title().trim());
        incident.setDescription(request.description());
        incident.setSeverity(request.severity());
        incident.setStatus(IncidentStatus.OPEN);
        incident.setTriggerMetric("MANUAL");
        incident.setErrorRate(service.getErrorRate());
        incident.setAvgLatencyMs(service.getAvgLatencyMs());
        incident.setDetectedAt(now);
        incident.setUpdatedAt(now);

        Incident saved = incidentRepository.save(incident);
        eventRepository.save(new IncidentEvent(
                UUID.randomUUID(), saved.getId(), "INCIDENT_CREATED", actorUserId,
                serializeJson(Map.of("severity", saved.getSeverity().name())), now));
        auditService.record(organizationId, actorUserId, "INCIDENT_CREATED", "INCIDENT",
                saved.getIncidentKey(), saved.getTitle());
        notificationService.notifyIncidentOpened(saved, service.getName());

        return toSummary(saved, service.getName());
    }

    @Transactional(readOnly = true)
    public IncidentDtos.IncidentDetailView getIncidentDetail(UUID organizationId, UUID incidentId) {
        Incident incident = requireIncident(organizationId, incidentId);
        MonitoredService service = serviceRepository.findById(incident.getServiceId()).orElse(null);
        String serviceName = service != null ? service.getName() : "unknown";

        List<IncidentEvent> rawEvents = eventRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId);
        List<IncidentComment> rawComments = commentRepository.findByIncidentIdOrderByCreatedAtAsc(incidentId);

        Set<UUID> referencedUserIds = new HashSet<>();
        rawEvents.stream().map(IncidentEvent::getActorUserId).filter(Objects::nonNull).forEach(referencedUserIds::add);
        rawComments.stream().map(IncidentComment::getUserId).filter(Objects::nonNull).forEach(referencedUserIds::add);
        assignmentRepository.findFirstByIncidentIdAndActiveTrueOrderByAssignedAtDesc(incidentId)
                .map(IncidentAssignment::getAssignedTo)
                .ifPresent(referencedUserIds::add);

        Map<UUID, String> userNames = new HashMap<>();
        if (!referencedUserIds.isEmpty()) {
            userRepository.findAllById(referencedUserIds).forEach(u -> userNames.put(u.getId(), u.getName()));
        }

        List<IncidentDtos.TimelineEventView> timeline = rawEvents.stream()
                .map(ev -> new IncidentDtos.TimelineEventView(
                        ev.getId(),
                        ev.getEventType(),
                        ev.getActorUserId() != null ? userNames.getOrDefault(ev.getActorUserId(), "Engineer") : "OpsPilot Engine",
                        ev.getPayloadJson(),
                        ev.getCreatedAt()
                ))
                .toList();

        List<IncidentDtos.CommentView> comments = rawComments.stream()
                .map(c -> new IncidentDtos.CommentView(
                        c.getId(),
                        c.getUserId(),
                        userNames.getOrDefault(c.getUserId(), "Engineer"),
                        c.getComment(),
                        c.getCreatedAt()
                ))
                .toList();

        IncidentDtos.AiAnalysisView latestAnalysis = analysisRepository
                .findFirstByIncidentIdOrderByCreatedAtDesc(incidentId)
                .map(this::toAnalysisView)
                .orElse(null);

        return new IncidentDtos.IncidentDetailView(
                toSummary(incident, serviceName),
                timeline,
                comments,
                latestAnalysis
        );
    }

    @Transactional
    public IncidentDtos.IncidentSummaryView updateStatus(
            UUID organizationId, UUID actorUserId, UUID incidentId, IncidentDtos.UpdateStatusRequest request) {
        Incident incident = requireIncident(organizationId, incidentId);
        IncidentStatus oldStatus = incident.getStatus();
        Instant now = Instant.now();

        incident.setStatus(request.status());
        incident.setUpdatedAt(now);
        if (request.status() == IncidentStatus.INVESTIGATING && incident.getAcknowledgedAt() == null) {
            incident.setAcknowledgedAt(now);
        }
        if (request.status() == IncidentStatus.RESOLVED || request.status() == IncidentStatus.CLOSED) {
            if (incident.getResolvedAt() == null) {
                incident.setResolvedAt(now);
            }
        } else {
            incident.setResolvedAt(null);
        }

        Incident saved = incidentRepository.save(incident);

        MonitoredService service = serviceRepository.findById(saved.getServiceId()).orElse(null);
        if (service != null && (request.status() == IncidentStatus.RESOLVED || request.status() == IncidentStatus.CLOSED)) {
            boolean otherActive = incidentRepository.existsByOrganizationIdAndServiceIdAndStatusInAndIdNot(
                    organizationId, service.getId(), ACTIVE_STATUSES, saved.getId());
            if (!otherActive) {
                service.setHealthStatus(ServiceHealthStatus.HEALTHY);
                service.setErrorRate(0.0);
                service.setAvgLatencyMs(0.0);
                serviceRepository.save(service);
            }
        }

        Map<String, Object> statusPayload = new LinkedHashMap<>();
        statusPayload.put("from", oldStatus.name());
        statusPayload.put("to", request.status().name());
        statusPayload.put("note", request.note() != null ? request.note() : "");
        eventRepository.save(new IncidentEvent(
                UUID.randomUUID(), saved.getId(), "STATUS_CHANGED", actorUserId,
                serializeJson(statusPayload),
                now));
        auditService.record(organizationId, actorUserId, "INCIDENT_STATUS_UPDATED", "INCIDENT",
                saved.getIncidentKey(), oldStatus + " -> " + request.status());

        return toSummary(saved, service != null ? service.getName() : "unknown");
    }

    @Transactional
    public IncidentDtos.IncidentSummaryView assignEngineer(
            UUID organizationId, UUID actorUserId, UUID incidentId, IncidentDtos.AssignRequest request) {
        Incident incident = requireIncident(organizationId, incidentId);
        if (!memberRepository.existsByOrganizationIdAndUserId(organizationId, request.assigneeUserId())) {
            throw new ResourceNotFoundException("Assignee user not found in organization: " + request.assigneeUserId());
        }
        User assignee = userRepository.findById(request.assigneeUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Assignee user not found: " + request.assigneeUserId()));

        Instant now = Instant.now();
        assignmentRepository.findByIncidentIdAndActiveTrue(incidentId).forEach(existing -> {
            existing.setActive(false);
            assignmentRepository.save(existing);
        });

        assignmentRepository.save(new IncidentAssignment(
                UUID.randomUUID(), incidentId, assignee.getId(), actorUserId, now, true));

        if (incident.getStatus() == IncidentStatus.OPEN) {
            incident.setStatus(IncidentStatus.INVESTIGATING);
            if (incident.getAcknowledgedAt() == null) {
                incident.setAcknowledgedAt(now);
            }
            incident.setUpdatedAt(now);
            incidentRepository.save(incident);
        }

        Map<String, Object> assignPayload = new LinkedHashMap<>();
        assignPayload.put("assigneeId", assignee.getId().toString());
        assignPayload.put("assigneeName", assignee.getName());
        eventRepository.save(new IncidentEvent(
                UUID.randomUUID(), incidentId, "ENGINEER_ASSIGNED", actorUserId,
                serializeJson(assignPayload),
                now));
        auditService.record(organizationId, actorUserId, "INCIDENT_ASSIGNED", "INCIDENT",
                incident.getIncidentKey(), "Assigned to " + assignee.getEmail());

        String serviceName = serviceRepository.findById(incident.getServiceId())
                .map(MonitoredService::getName).orElse("unknown");
        return toSummary(incident, serviceName);
    }

    @Transactional
    public IncidentDtos.CommentView addComment(
            UUID organizationId, UUID actorUserId, UUID incidentId, IncidentDtos.CommentRequest request) {
        Incident incident = requireIncident(organizationId, incidentId);
        Instant now = Instant.now();
        IncidentComment saved = commentRepository.save(
                new IncidentComment(UUID.randomUUID(), incidentId, actorUserId, request.comment().trim(), now));

        String authorName = userRepository.findById(actorUserId).map(User::getName).orElse("Engineer");
        eventRepository.save(new IncidentEvent(
                UUID.randomUUID(), incidentId, "COMMENT_ADDED", actorUserId,
                serializeJson(Map.of("commentId", saved.getId().toString())), now));
        auditService.record(organizationId, actorUserId, "INCIDENT_COMMENT_ADDED", "INCIDENT",
                incident.getIncidentKey(), "Added investigation comment");

        return new IncidentDtos.CommentView(saved.getId(), saved.getUserId(), authorName, saved.getComment(), saved.getCreatedAt());
    }

    private record AnalysisInputContext(
            String incidentKey,
            String serviceName,
            AiAnalyzerClient.AiAnalyzeRequest request,
            List<String> errorMessages,
            List<String> traceIds,
            Map<String, Object> metrics
    ) {}

    public IncidentDtos.AiAnalysisView triggerAiAnalysis(UUID organizationId, UUID actorUserId, UUID incidentId) {
        AnalysisInputContext ctx = transactionTemplate.execute(status -> {
            Incident incident = requireIncident(organizationId, incidentId);
            MonitoredService service = serviceRepository.findById(incident.getServiceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Service not found for incident"));

            List<TelemetryEvent> logs = telemetryRepository
                    .findTop100ByOrganizationIdAndServiceIdOrderByOccurredAtDesc(organizationId, service.getId());

            List<String> errorMessages = logs.stream()
                    .filter(e -> e.getEventType() == TelemetryEventType.ERROR || e.getEventType() == TelemetryEventType.WARN)
                    .map(TelemetryEvent::getMessage)
                    .distinct()
                    .limit(10)
                    .toList();

            if (errorMessages.isEmpty()) {
                errorMessages = List.of(incident.getDescription() != null ? incident.getDescription() : incident.getTitle());
            }

            List<String> traceIds = logs.stream()
                    .map(TelemetryEvent::getTraceId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .limit(5)
                    .toList();

            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("error_rate", incident.getErrorRate() != null ? incident.getErrorRate() : service.getErrorRate());
            metrics.put("avg_latency_ms", incident.getAvgLatencyMs() != null ? incident.getAvgLatencyMs() : service.getAvgLatencyMs());
            metrics.put("cpu_usage", service.getCpuUsage());
            metrics.put("memory_usage", service.getMemoryUsage());

            AiAnalyzerClient.AiAnalyzeRequest req = new AiAnalyzerClient.AiAnalyzeRequest(
                    incident.getIncidentKey(),
                    service.getName(),
                    incident.getTitle(),
                    errorMessages,
                    traceIds,
                    metrics
            );
            return new AnalysisInputContext(incident.getIncidentKey(), service.getName(), req, errorMessages, traceIds, metrics);
        });

        if (ctx == null) {
            throw new ResourceNotFoundException("Incident not found: " + incidentId);
        }

        // Execute external AI HTTP call outside any database transaction/connection
        AiAnalyzerClient.AiAnalyzeResponse remote = aiAnalyzerClient.analyze(ctx.request());

        return transactionTemplate.execute(status -> {
            Incident incident = requireIncident(organizationId, incidentId);
            Instant now = Instant.now();
            AiAnalysis analysis = new AiAnalysis();
            analysis.setId(UUID.randomUUID());
            analysis.setIncidentId(incidentId);
            analysis.setCreatedAt(now);

            List<AiAnalyzerClient.AiRecommendationItem> recItems;
            List<String> evidenceList;

            if (remote != null && remote.possibleRootCauses() != null && !remote.possibleRootCauses().isEmpty()) {
                AiAnalyzerClient.PossibleRootCause top = remote.possibleRootCauses().get(0);
                analysis.setStatus(AnalysisStatus.COMPLETED);
                analysis.setSummary(remote.summary());
                analysis.setRootCause(top.cause());
                analysis.setConfidence(top.confidence());
                analysis.setModelUsed(remote.modelUsed() != null ? remote.modelUsed() : "opspilot-ai-service");
                evidenceList = top.evidence() != null ? top.evidence() : ctx.errorMessages();
                recItems = remote.recommendations() != null ? remote.recommendations() : List.of();
            } else {
                analysis.setStatus(AnalysisStatus.FAILED_FALLBACK);
                analysis.setSummary("Fallback heuristic investigation for " + ctx.serviceName());
                analysis.setRootCause(inferFallbackCause(ctx.errorMessages(), ctx.metrics()));
                analysis.setConfidence(0.72);
                analysis.setModelUsed("backend-heuristic-fallback");
                evidenceList = ctx.errorMessages();
                recItems = List.of(
                        new AiAnalyzerClient.AiRecommendationItem(
                                "Inspect recent errors and dependency saturation",
                                "Review connection pools, downstream timeouts, and thread pool metrics for " + ctx.serviceName(),
                                "INFRASTRUCTURE",
                                "HIGH"),
                        new AiAnalyzerClient.AiRecommendationItem(
                                "Correlate distributed traces",
                                "Check trace IDs " + String.join(", ", ctx.traceIds()) + " across upstream and downstream services.",
                                "OBSERVABILITY",
                                "MEDIUM")
                );
            }

            try {
                analysis.setEvidenceJson(objectMapper.writeValueAsString(evidenceList));
                analysis.setRawResponseJson(remote != null ? objectMapper.writeValueAsString(remote) : "{}");
            } catch (JsonProcessingException ignored) {
                analysis.setEvidenceJson("[]");
                analysis.setRawResponseJson("{}");
            }

            AiAnalysis savedAnalysis = analysisRepository.save(analysis);

            for (AiAnalyzerClient.AiRecommendationItem item : recItems) {
                Recommendation rec = new Recommendation();
                rec.setId(UUID.randomUUID());
                rec.setAnalysisId(savedAnalysis.getId());
                rec.setTitle(item.title());
                rec.setDescription(item.description());
                rec.setCategory(item.category() != null ? item.category() : "INVESTIGATION");
                rec.setPriority(item.priority() != null ? item.priority() : "HIGH");
                rec.setStatus(RecommendationStatus.SUGGESTED);
                rec.setUpdatedAt(now);
                recommendationRepository.save(rec);
            }

            Map<String, Object> aiPayload = new LinkedHashMap<>();
            aiPayload.put("status", savedAnalysis.getStatus().name());
            aiPayload.put("confidence", savedAnalysis.getConfidence());
            eventRepository.save(new IncidentEvent(
                    UUID.randomUUID(), incidentId, "AI_ANALYSIS_COMPLETED", actorUserId,
                    serializeJson(aiPayload),
                    now));
            auditService.record(organizationId, actorUserId, "AI_ANALYSIS_TRIGGERED", "INCIDENT",
                    incident.getIncidentKey(), "Status=" + savedAnalysis.getStatus());

            return toAnalysisView(savedAnalysis);
        });
    }

    @Transactional(readOnly = true)
    public IncidentDtos.AiAnalysisView getLatestAnalysis(UUID organizationId, UUID incidentId) {
        requireIncident(organizationId, incidentId);
        return analysisRepository.findFirstByIncidentIdOrderByCreatedAtDesc(incidentId)
                .map(this::toAnalysisView)
                .orElseThrow(() -> new ResourceNotFoundException("No AI analysis generated yet for incident: " + incidentId));
    }

    @Transactional
    public IncidentDtos.RecommendationView updateRecommendationStatus(
            UUID organizationId, UUID actorUserId, UUID recommendationId, IncidentDtos.RecommendationFeedbackRequest request) {
        Recommendation rec = recommendationRepository.findById(recommendationId)
                .orElseThrow(() -> new ResourceNotFoundException("Recommendation not found: " + recommendationId));
        AiAnalysis analysis = analysisRepository.findById(rec.getAnalysisId())
                .orElseThrow(() -> new ResourceNotFoundException("Analysis not found"));
        Incident incident = requireIncident(organizationId, analysis.getIncidentId());

        rec.setStatus(request.status());
        rec.setFeedbackNote(request.feedbackNote());
        rec.setUpdatedAt(Instant.now());
        Recommendation saved = recommendationRepository.save(rec);

        auditService.record(organizationId, actorUserId, "RECOMMENDATION_UPDATED", "INCIDENT",
                incident.getIncidentKey(), saved.getTitle() + " -> " + saved.getStatus());

        return new IncidentDtos.RecommendationView(
                saved.getId(), saved.getTitle(), saved.getDescription(), saved.getCategory(),
                saved.getPriority(), saved.getStatus(), saved.getFeedbackNote(), saved.getUpdatedAt());
    }

    @Transactional(readOnly = true)
    public IncidentDtos.PostmortemReportView generatePostmortem(UUID organizationId, UUID incidentId) {
        IncidentDtos.IncidentDetailView detail = getIncidentDetail(organizationId, incidentId);
        IncidentDtos.IncidentSummaryView inc = detail.incident();

        Long ttaSeconds = inc.acknowledgedAt() != null
                ? java.time.Duration.between(inc.detectedAt(), inc.acknowledgedAt()).getSeconds()
                : null;
        Long ttrSeconds = inc.resolvedAt() != null
                ? java.time.Duration.between(inc.detectedAt(), inc.resolvedAt()).getSeconds()
                : null;

        IncidentDtos.AiAnalysisView ai = detail.latestAnalysis();
        String rootCause = ai != null && ai.rootCause() != null ? ai.rootCause() : "Pending investigation";
        Double confidence = ai != null ? ai.confidence() : null;
        List<String> recTitles = ai != null
                ? ai.recommendations().stream().map(r -> "[" + r.status() + "] " + r.title()).toList()
                : List.of();

        StringBuilder md = new StringBuilder();
        md.append("# Incident Postmortem: ").append(inc.incidentKey()).append('\n');
        md.append("- **Service:** ").append(inc.serviceName()).append('\n');
        md.append("- **Title:** ").append(inc.title()).append('\n');
        md.append("- **Severity / Status:** ").append(inc.severity()).append(" / ").append(inc.status()).append('\n');
        md.append("- **Detected At (UTC):** ").append(inc.detectedAt()).append('\n');
        md.append("- **Time to Acknowledge:** ").append(ttaSeconds != null ? ttaSeconds + "s" : "N/A").append('\n');
        md.append("- **Time to Resolve:** ").append(ttrSeconds != null ? ttrSeconds + "s" : "Open").append('\n');
        md.append("\n## Suspected Root Cause\n").append(rootCause);
        if (confidence != null) {
            md.append(" (confidence: ").append(Math.round(confidence * 100)).append("%)");
        }
        md.append("\n\n## Action Items\n");
        if (recTitles.isEmpty()) {
            md.append("- No recommendations recorded.\n");
        } else {
            recTitles.forEach(t -> md.append("- ").append(t).append('\n'));
        }

        return new IncidentDtos.PostmortemReportView(
                inc.incidentKey(),
                inc.serviceName(),
                inc.title(),
                inc.severity(),
                inc.status(),
                ttaSeconds,
                ttrSeconds,
                rootCause,
                confidence,
                recTitles,
                md.toString(),
                Instant.now()
        );
    }

    private Incident requireIncident(UUID organizationId, UUID incidentId) {
        return incidentRepository.findByIdAndOrganizationId(incidentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));
    }

    private IncidentDtos.IncidentSummaryView toSummary(Incident i, String serviceName) {
        Optional<IncidentAssignment> activeAssign = assignmentRepository
                .findFirstByIncidentIdAndActiveTrueOrderByAssignedAtDesc(i.getId());
        UUID assignedId = activeAssign.map(IncidentAssignment::getAssignedTo).orElse(null);
        String assignedName = assignedId != null
                ? userRepository.findById(assignedId).map(User::getName).orElse(null)
                : null;
        return toSummaryWithAssignee(i, serviceName, assignedId, assignedName);
    }

    private IncidentDtos.IncidentSummaryView toSummaryWithAssignee(
            Incident i, String serviceName, UUID assignedId, String assignedName) {
        return new IncidentDtos.IncidentSummaryView(
                i.getId(),
                i.getIncidentKey(),
                i.getServiceId(),
                serviceName,
                i.getTitle(),
                i.getDescription(),
                i.getSeverity(),
                i.getStatus(),
                i.getTriggerMetric(),
                i.getErrorRate(),
                i.getAvgLatencyMs(),
                assignedName,
                assignedId,
                i.getDetectedAt(),
                i.getAcknowledgedAt(),
                i.getResolvedAt(),
                i.getUpdatedAt()
        );
    }

    private IncidentDtos.AiAnalysisView toAnalysisView(AiAnalysis a) {
        List<String> evidence = Collections.emptyList();
        if (a.getEvidenceJson() != null) {
            try {
                evidence = objectMapper.readValue(a.getEvidenceJson(), new TypeReference<>() {});
            } catch (JsonProcessingException ignored) {
                evidence = List.of(a.getEvidenceJson());
            }
        }
        List<IncidentDtos.RecommendationView> recs = recommendationRepository
                .findByAnalysisIdOrderByPriorityAsc(a.getId()).stream()
                .sorted(Comparator.comparingInt(r -> PRIORITY_RANK.getOrDefault(
                        r.getPriority() != null ? r.getPriority().toUpperCase(Locale.ROOT) : "", 99)))
                .map(r -> new IncidentDtos.RecommendationView(
                        r.getId(), r.getTitle(), r.getDescription(), r.getCategory(),
                        r.getPriority(), r.getStatus(), r.getFeedbackNote(), r.getUpdatedAt()))
                .toList();

        return new IncidentDtos.AiAnalysisView(
                a.getId(), a.getIncidentId(), a.getStatus(), a.getSummary(), a.getRootCause(),
                a.getConfidence(), a.getModelUsed(), evidence, recs, a.getCreatedAt()
        );
    }

    private String serializeJson(Map<String, Object> payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ignored) {
            return "{}";
        }
    }

    private String inferFallbackCause(List<String> errors, Map<String, Object> metrics) {
        String combined = String.join(" ", errors).toLowerCase(Locale.ROOT);
        if (combined.contains("connection") || combined.contains("pool") || combined.contains("timeout")) {
            return "Database connection pool exhaustion or downstream query timeout";
        }
        if (combined.contains("memory") || combined.contains("oom")) {
            return "Memory pressure or heap saturation in service workers";
        }
        return "Service error burst detected (error_rate=" + metrics.get("error_rate") + "%)";
    }
}
