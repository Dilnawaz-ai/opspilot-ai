package com.opspilot.telemetry;

import com.opspilot.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/telemetry")
public class TelemetryController {

    private final TelemetryIngestionService ingestionService;

    public TelemetryController(TelemetryIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @PostMapping("/events")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<TelemetryDtos.IngestEventResponse> ingestEvent(
            @Valid @RequestBody TelemetryDtos.IngestEventRequest request) {
        TelemetryDtos.IngestEventResponse response =
                ingestionService.ingest(SecurityUtils.currentUser().getOrganizationId(), request);
        HttpStatus status = response.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED;
        return ResponseEntity.status(status).body(response);
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public List<TelemetryDtos.TelemetryLogView> searchLogs(
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String traceId,
            @RequestParam(required = false) String query) {
        return ingestionService.searchLogs(
                SecurityUtils.currentUser().getOrganizationId(), serviceId, traceId, query);
    }
}
