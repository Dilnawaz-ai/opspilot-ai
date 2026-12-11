package com.opspilot.incident;

import com.opspilot.security.AuthenticatedUser;
import com.opspilot.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class IncidentController {

    private final IncidentService incidentService;

    public IncidentController(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping("/incidents")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public List<IncidentDtos.IncidentSummaryView> listIncidents(
            @RequestParam(required = false) IncidentStatus status) {
        return incidentService.listIncidents(SecurityUtils.currentUser().getOrganizationId(), status);
    }

    @PostMapping("/incidents")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<IncidentDtos.IncidentSummaryView> createIncident(
            @Valid @RequestBody IncidentDtos.CreateIncidentRequest request) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(incidentService.createIncident(user.getOrganizationId(), user.getUserId(), request));
    }

    @GetMapping("/incidents/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public IncidentDtos.IncidentDetailView getIncident(@PathVariable UUID id) {
        return incidentService.getIncidentDetail(SecurityUtils.currentUser().getOrganizationId(), id);
    }

    @PatchMapping("/incidents/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public IncidentDtos.IncidentSummaryView updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody IncidentDtos.UpdateStatusRequest request) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return incidentService.updateStatus(user.getOrganizationId(), user.getUserId(), id, request);
    }

    @PostMapping("/incidents/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public IncidentDtos.IncidentSummaryView assignEngineer(
            @PathVariable UUID id,
            @Valid @RequestBody IncidentDtos.AssignRequest request) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return incidentService.assignEngineer(user.getOrganizationId(), user.getUserId(), id, request);
    }

    @PostMapping("/incidents/{id}/comments")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<IncidentDtos.CommentView> addComment(
            @PathVariable UUID id,
            @Valid @RequestBody IncidentDtos.CommentRequest request) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(incidentService.addComment(user.getOrganizationId(), user.getUserId(), id, request));
    }

    @PostMapping("/incidents/{id}/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public IncidentDtos.AiAnalysisView triggerAnalysis(@PathVariable UUID id) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return incidentService.triggerAiAnalysis(user.getOrganizationId(), user.getUserId(), id);
    }

    @GetMapping("/incidents/{id}/analysis")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public IncidentDtos.AiAnalysisView getAnalysis(@PathVariable UUID id) {
        return incidentService.getLatestAnalysis(SecurityUtils.currentUser().getOrganizationId(), id);
    }

    @GetMapping("/incidents/{id}/postmortem")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public IncidentDtos.PostmortemReportView getPostmortem(@PathVariable UUID id) {
        return incidentService.generatePostmortem(SecurityUtils.currentUser().getOrganizationId(), id);
    }

    @PatchMapping("/recommendations/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public IncidentDtos.RecommendationView updateRecommendation(
            @PathVariable UUID id,
            @Valid @RequestBody IncidentDtos.RecommendationFeedbackRequest request) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return incidentService.updateRecommendationStatus(user.getOrganizationId(), user.getUserId(), id, request);
    }
}
