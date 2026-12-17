package com.opspilot.telemetry;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.opspilot.detection.IncidentDetectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "opspilot.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class TelemetryKafkaConsumer {

    private static final Logger log = LoggerFactory.getLogger(TelemetryKafkaConsumer.class);

    private final TelemetryEventRepository telemetryRepository;
    private final IncidentDetectionService detectionService;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String dlqTopic;

    public TelemetryKafkaConsumer(
            TelemetryEventRepository telemetryRepository,
            IncidentDetectionService detectionService,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${opspilot.kafka.topics.telemetry-dlq:opspilot.telemetry.events.dlq}") String dlqTopic) {
        this.telemetryRepository = telemetryRepository;
        this.detectionService = detectionService;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.dlqTopic = dlqTopic;
    }

    @KafkaListener(topics = "${opspilot.kafka.topics.telemetry:opspilot.telemetry.events}",
            groupId = "${spring.kafka.consumer.group-id:opspilot-telemetry-consumers}")
    public void consume(String message) {
        try {
            TelemetryDtos.KafkaTelemetryPayload payload =
                    objectMapper.readValue(message, TelemetryDtos.KafkaTelemetryPayload.class);
            telemetryRepository.findById(payload.telemetryRecordId())
                    .filter(event -> !event.isProcessed())
                    .ifPresent(detectionService::evaluateTelemetryEvent);
        } catch (Exception ex) {
            log.error("Failed processing telemetry Kafka message, routing to DLQ {}: {}", dlqTopic, ex.getMessage());
            try {
                kafkaTemplate.send(dlqTopic, message).get(2, TimeUnit.SECONDS);
            } catch (Exception dlqEx) {
                log.error("Failed publishing message to DLQ {}: {}", dlqTopic, dlqEx.getMessage());
                throw new IllegalStateException("Kafka DLQ routing failed", dlqEx);
            }
        }
    }
}
