package com.opspilot.service;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class ServiceDtos {

    private ServiceDtos() {
    }

    public record CreateServiceRequest(
            @NotBlank @Size(min = 2, max = 120) String name,
            @NotBlank @Size(min = 2, max = 60) String environment,
            @Size(max = 500) String description
    ) {}

    public record ServiceResponse(
            UUID id,
            String name,
            String environment,
            String description,
            ServiceHealthStatus healthStatus,
            double errorRate,
            double avgLatencyMs,
            double cpuUsage,
            double memoryUsage,
            Instant lastHeartbeatAt,
            Instant createdAt
    ) {
        public static ServiceResponse from(MonitoredService s) {
            return new ServiceResponse(
                    s.getId(),
                    s.getName(),
                    s.getEnvironment(),
                    s.getDescription(),
                    s.getHealthStatus(),
                    s.getErrorRate(),
                    s.getAvgLatencyMs(),
                    s.getCpuUsage(),
                    s.getMemoryUsage(),
                    s.getLastHeartbeatAt(),
                    s.getCreatedAt()
            );
        }
    }

    public record ServiceHealthResponse(
            UUID serviceId,
            String serviceName,
            String environment,
            ServiceHealthStatus healthStatus,
            double errorRate,
            double avgLatencyMs,
            double cpuUsage,
            double memoryUsage,
            Instant lastHeartbeatAt
    ) {}
}
