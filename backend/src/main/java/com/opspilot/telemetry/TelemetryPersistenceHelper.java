package com.opspilot.telemetry;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persists a telemetry event in an isolated transaction so unique-constraint
 * races roll back cleanly and committed rows are immediately visible to Kafka consumers.
 */
@Component
public class TelemetryPersistenceHelper {

    private final TelemetryEventRepository telemetryRepository;

    public TelemetryPersistenceHelper(TelemetryEventRepository telemetryRepository) {
        this.telemetryRepository = telemetryRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public TelemetryEvent saveNewCommitted(TelemetryEvent event) {
        return telemetryRepository.saveAndFlush(event);
    }
}
