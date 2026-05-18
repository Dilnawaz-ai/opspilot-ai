package com.opspilot.service;

import com.opspilot.audit.AuditService;
import com.opspilot.common.BusinessConflictException;
import com.opspilot.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ServiceRegistryService {

    private final MonitoredServiceRepository serviceRepository;
    private final AuditService auditService;

    public ServiceRegistryService(MonitoredServiceRepository serviceRepository, AuditService auditService) {
        this.serviceRepository = serviceRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<ServiceDtos.ServiceResponse> listServices(UUID organizationId) {
        return serviceRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream()
                .map(ServiceDtos.ServiceResponse::from)
                .toList();
    }

    @Transactional
    public ServiceDtos.ServiceResponse registerService(
            UUID organizationId, UUID actorUserId, ServiceDtos.CreateServiceRequest request) {
        String name = request.name().trim().toLowerCase(Locale.ROOT);
        String env = request.environment().trim().toLowerCase(Locale.ROOT);

        serviceRepository.findByOrganizationIdAndNameIgnoreCaseAndEnvironmentIgnoreCase(organizationId, name, env)
                .ifPresent(existing -> {
                    throw new BusinessConflictException("Service '" + name + "' already exists in environment '" + env + "'");
                });

        Instant now = Instant.now();
        MonitoredService service = new MonitoredService();
        service.setId(UUID.randomUUID());
        service.setOrganizationId(organizationId);
        service.setName(name);
        service.setEnvironment(env);
        service.setDescription(request.description());
        service.setHealthStatus(ServiceHealthStatus.HEALTHY);
        service.setErrorRate(0.0);
        service.setAvgLatencyMs(85.0);
        service.setCpuUsage(18.0);
        service.setMemoryUsage(34.0);
        service.setLastHeartbeatAt(now);
        service.setCreatedAt(now);

        MonitoredService saved = serviceRepository.save(service);
        auditService.record(organizationId, actorUserId, "SERVICE_REGISTERED", "SERVICE", saved.getId().toString(),
                "Registered service " + name + " (" + env + ")");
        return ServiceDtos.ServiceResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public MonitoredService requireService(UUID organizationId, UUID serviceId) {
        return serviceRepository.findByIdAndOrganizationId(serviceId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found: " + serviceId));
    }

    @Transactional(readOnly = true)
    public ServiceDtos.ServiceHealthResponse getServiceHealth(UUID organizationId, UUID serviceId) {
        MonitoredService s = requireService(organizationId, serviceId);
        return new ServiceDtos.ServiceHealthResponse(
                s.getId(), s.getName(), s.getEnvironment(), s.getHealthStatus(),
                s.getErrorRate(), s.getAvgLatencyMs(), s.getCpuUsage(), s.getMemoryUsage(), s.getLastHeartbeatAt()
        );
    }
}
