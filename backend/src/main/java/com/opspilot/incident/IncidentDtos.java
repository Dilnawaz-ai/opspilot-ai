package com.opspilot.incident;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class IncidentDtos {

    private IncidentDtos() {
    }

    public record CreateIncidentRequest(
            @NotNull UUID serviceId,
            @NotBlank @Size(max = 255) String title,
            String description,
            @NotNull IncidentSeverity severity
    ) {}

    public record UpdateStatusRequest(
            @NotNull IncidentStatus status,
            String note
    ) {}

    public record AssignRequest(
            @NotNull UUID assigneeUserId
    ) {}

    public record CommentRequest(
            @NotBlank String comment
    ) {}

    public record RecommendationFeedbackRequest(
            @NotNull RecommendationStatus status,
            String feedbackNote
    ) {}

    public record IncidentSummaryView(
            UUID id,
            String incidentKey,
            UUID serviceId,
            String serviceName,
            String title,
            String description,
            IncidentSeverity severity,
            IncidentStatus status,
            String triggerMetric,
            Double errorRate,
            Double avgLatencyMs,
            String assignedToName,
            UUID assignedToId,
            Instant detectedAt,
            Instant acknowledgedAt,
            Instant resolvedAt,
            Instant updatedAt
    ) {}

    public record TimelineEventView(
            UUID id,
            String eventType,
            String actorName,
            String payloadJson,
            Instant createdAt
    ) {}

    public record CommentView(
            UUID id,
            UUID userId,
            String authorName,
            String comment,
            Instant createdAt
    ) {}

    public record RecommendationView(
            UUID id,
            String title,
            String description,
            String category,
            String priority,
            RecommendationStatus status,
            String feedbackNote,
            Instant updatedAt
    ) {}

    public record AiAnalysisView(
            UUID id,
            UUID incidentId,
            AnalysisStatus status,
            String summary,
            String rootCause,
            Double confidence,
            String modelUsed,
            List<String> evidence,
            List<RecommendationView> recommendations,
            Instant createdAt
    ) {}

    public record IncidentDetailView(
            IncidentSummaryView incident,
            List<TimelineEventView> timeline,
            List<CommentView> comments,
            AiAnalysisView latestAnalysis
    ) {}

    public record PostmortemReportView(
            String incidentKey,
            String serviceName,
            String title,
            IncidentSeverity severity,
            IncidentStatus status,
            Long timeToAcknowledgeSeconds,
            Long timeToResolveSeconds,
            String rootCause,
            Double confidence,
            List<String> recommendations,
            String markdownReport,
            Instant generatedAt
    ) {}
}
