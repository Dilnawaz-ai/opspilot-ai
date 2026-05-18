package com.opspilot.service;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MonitoredServiceRepository extends JpaRepository<MonitoredService, UUID> {
    List<MonitoredService> findByOrganizationIdOrderByNameAsc(UUID organizationId);
    Optional<MonitoredService> findByIdAndOrganizationId(UUID id, UUID organizationId);
    Optional<MonitoredService> findByOrganizationIdAndNameIgnoreCaseAndEnvironmentIgnoreCase(
            UUID organizationId, String name, String environment);
    Optional<MonitoredService> findFirstByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);
}
