package com.opspilot.service;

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
@RequestMapping("/api/v1/services")
public class ServiceController {

    private final ServiceRegistryService registryService;

    public ServiceController(ServiceRegistryService registryService) {
        this.registryService = registryService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public List<ServiceDtos.ServiceResponse> listServices() {
        return registryService.listServices(SecurityUtils.currentUser().getOrganizationId());
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER')")
    public ResponseEntity<ServiceDtos.ServiceResponse> registerService(
            @Valid @RequestBody ServiceDtos.CreateServiceRequest request) {
        AuthenticatedUser user = SecurityUtils.currentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(registryService.registerService(user.getOrganizationId(), user.getUserId(), request));
    }

    @GetMapping("/{id}/health")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public ServiceDtos.ServiceHealthResponse serviceHealth(@PathVariable UUID id) {
        return registryService.getServiceHealth(SecurityUtils.currentUser().getOrganizationId(), id);
    }
}
