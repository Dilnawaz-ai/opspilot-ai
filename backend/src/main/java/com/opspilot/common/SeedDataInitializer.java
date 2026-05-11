package com.opspilot.common;

import com.opspilot.audit.AuditLog;
import com.opspilot.audit.AuditLogRepository;
import com.opspilot.incident.*;
import com.opspilot.organization.*;
import com.opspilot.service.MonitoredService;
import com.opspilot.service.MonitoredServiceRepository;
import com.opspilot.service.ServiceHealthStatus;
import com.opspilot.telemetry.TelemetryEvent;
import com.opspilot.telemetry.TelemetryEventRepository;
import com.opspilot.telemetry.TelemetryEventType;
import com.opspilot.user.User;
import com.opspilot.user.UserRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "opspilot.seed.enabled", havingValue = "true", matchIfMissing = true)
public class SeedDataInitializer implements CommandLineRunner {

    private final OrganizationRepository organizationRepository;
    private final UserRepository userRepository;
    private final OrganizationMemberRepository memberRepository;
    private final MonitoredServiceRepository serviceRepository;
    private final TelemetryEventRepository telemetryRepository;
    private final IncidentRepository incidentRepository;
    private final IncidentEventRepository incidentEventRepository;
    private final IncidentAssignmentRepository assignmentRepository;
    private final IncidentCommentRepository commentRepository;
    private final AiAnalysisRepository analysisRepository;
    private final RecommendationRepository recommendationRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;

    public SeedDataInitializer(
            OrganizationRepository organizationRepository,
            UserRepository userRepository,
            OrganizationMemberRepository memberRepository,
            MonitoredServiceRepository serviceRepository,
            TelemetryEventRepository telemetryRepository,
            IncidentRepository incidentRepository,
            IncidentEventRepository incidentEventRepository,
            IncidentAssignmentRepository assignmentRepository,
            IncidentCommentRepository commentRepository,
            AiAnalysisRepository analysisRepository,
            RecommendationRepository recommendationRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder) {
        this.organizationRepository = organizationRepository;
        this.userRepository = userRepository;
        this.memberRepository = memberRepository;
        this.serviceRepository = serviceRepository;
        this.telemetryRepository = telemetryRepository;
        this.incidentRepository = incidentRepository;
        this.incidentEventRepository = incidentEventRepository;
        this.assignmentRepository = assignmentRepository;
        this.commentRepository = commentRepository;
        this.analysisRepository = analysisRepository;
        this.recommendationRepository = recommendationRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (organizationRepository.count() > 0) {
            return;
        }

        Instant now = Instant.now();
        Organization org = organizationRepository.save(new Organization(
                UUID.randomUUID(), "OpsPilot FinTech Prod", "opspilot-fintech", now.minus(30, ChronoUnit.DAYS)));

        User admin = userRepository.save(new User(
                UUID.randomUUID(), "Aarav Sharma", "admin@opspilot.ai",
                passwordEncoder.encode("OpsPilot@123"), now.minus(30, ChronoUnit.DAYS)));
        User engineer = userRepository.save(new User(
                UUID.randomUUID(), "Priya Nair", "engineer@opspilot.ai",
                passwordEncoder.encode("OpsPilot@123"), now.minus(25, ChronoUnit.DAYS)));
        User viewer = userRepository.save(new User(
                UUID.randomUUID(), "Rohan Mehta", "viewer@opspilot.ai",
                passwordEncoder.encode("OpsPilot@123"), now.minus(20, ChronoUnit.DAYS)));

        memberRepository.save(new OrganizationMember(UUID.randomUUID(), org.getId(), admin.getId(), Role.ADMIN, now));
        memberRepository.save(new OrganizationMember(UUID.randomUUID(), org.getId(), engineer.getId(), Role.ENGINEER, now));
        memberRepository.save(new OrganizationMember(UUID.randomUUID(), org.getId(), viewer.getId(), Role.VIEWER, now));

        MonitoredService userSvc = createService(org.getId(), "user-service", "production",
                "Identity and customer profile microservice", ServiceHealthStatus.HEALTHY, 0.2, 64.0, 22.0, 41.0, now);
        MonitoredService paymentSvc = createService(org.getId(), "payment-service", "production",
                "Card & UPI checkout orchestration microservice", ServiceHealthStatus.CRITICAL, 42.8, 5200.0, 78.4, 84.2, now);
        MonitoredService orderSvc = createService(org.getId(), "order-service", "production",
                "Order lifecycle and fulfillment state machine", ServiceHealthStatus.DEGRADED, 8.4, 1420.0, 51.0, 63.0, now);
        MonitoredService notifSvc = createService(org.getId(), "notification-service", "production",
                "Async email, SMS, and webhook dispatch worker", ServiceHealthStatus.HEALTHY, 0.1, 48.0, 14.0, 29.0, now);
        MonitoredService invSvc = createService(org.getId(), "inventory-service", "production",
                "Stock reservation and warehouse lock API", ServiceHealthStatus.HEALTHY, 0.3, 95.0, 26.0, 46.0, now);

        seedTelemetry(org.getId(), paymentSvc.getId(), "evt-pay-1001", TelemetryEventType.ERROR, "trace-pay-8891",
                "req-4101", "HikariPool-1 - Connection is not available, request timed out after 5000ms", 503, 5210, now.minus(12, ChronoUnit.MINUTES));
        seedTelemetry(org.getId(), paymentSvc.getId(), "evt-pay-1002", TelemetryEventType.ERROR, "trace-pay-8892",
                "req-4102", "Database connection timeout while acquiring JDBC connection (pool usage 98%)", 503, 5180, now.minus(9, ChronoUnit.MINUTES));
        seedTelemetry(org.getId(), orderSvc.getId(), "evt-ord-2001", TelemetryEventType.WARN, "trace-pay-8891",
                "req-4105", "Upstream call to payment-service exceeded 3000ms SLA", 504, 3420, now.minus(8, ChronoUnit.MINUTES));
        seedTelemetry(org.getId(), userSvc.getId(), "evt-usr-3001", TelemetryEventType.INFO, "trace-usr-104",
                "req-2011", "JWT session validated cleanly", 200, 52, now.minus(5, ChronoUnit.MINUTES));
        seedTelemetry(org.getId(), invSvc.getId(), "evt-inv-4001", TelemetryEventType.INFO, "trace-inv-209",
                "req-3012", "Inventory reservation committed for SKU-991", 200, 88, now.minus(4, ChronoUnit.MINUTES));
        seedTelemetry(org.getId(), notifSvc.getId(), "evt-ntf-5001", TelemetryEventType.INFO, "trace-ntf-511",
                "req-5018", "Webhook receipt delivered", 200, 44, now.minus(2, ChronoUnit.MINUTES));

        // Active critical incident
        Incident inc101 = new Incident();
        inc101.setId(UUID.randomUUID());
        inc101.setOrganizationId(org.getId());
        inc101.setServiceId(paymentSvc.getId());
        inc101.setIncidentKey("INC-101");
        inc101.setTitle("payment-service: Elevated API failure burst (42.8% error rate)");
        inc101.setDescription("Payment checkout APIs returning HTTP 503 due to database connection timeout.");
        inc101.setSeverity(IncidentSeverity.CRITICAL);
        inc101.setStatus(IncidentStatus.INVESTIGATING);
        inc101.setTriggerMetric("ERROR_RATE");
        inc101.setErrorRate(42.8);
        inc101.setAvgLatencyMs(5200.0);
        inc101.setDetectedAt(now.minus(12, ChronoUnit.MINUTES));
        inc101.setAcknowledgedAt(now.minus(9, ChronoUnit.MINUTES));
        inc101.setUpdatedAt(now.minus(3, ChronoUnit.MINUTES));
        incidentRepository.save(inc101);

        assignmentRepository.save(new IncidentAssignment(
                UUID.randomUUID(), inc101.getId(), engineer.getId(), admin.getId(), now.minus(9, ChronoUnit.MINUTES), true));
        incidentEventRepository.save(new IncidentEvent(
                UUID.randomUUID(), inc101.getId(), "INCIDENT_DETECTED", null,
                "{\"triggerMetric\":\"ERROR_RATE\",\"errorRate\":42.8}", now.minus(12, ChronoUnit.MINUTES)));
        incidentEventRepository.save(new IncidentEvent(
                UUID.randomUUID(), inc101.getId(), "ENGINEER_ASSIGNED", admin.getId(),
                "{\"assigneeName\":\"Priya Nair\"}", now.minus(9, ChronoUnit.MINUTES)));
        commentRepository.save(new IncidentComment(
                UUID.randomUUID(), inc101.getId(), engineer.getId(),
                "Observed active PostgreSQL connections pinned at max_pool_size=20 during flash sale traffic.",
                now.minus(6, ChronoUnit.MINUTES)));

        AiAnalysis analysis = new AiAnalysis();
        analysis.setId(UUID.randomUUID());
        analysis.setIncidentId(inc101.getId());
        analysis.setStatus(AnalysisStatus.COMPLETED);
        analysis.setSummary("Payment service degradation driven by database connection pool exhaustion and cascading latency to order-service.");
        analysis.setRootCause("Database connection pool exhaustion");
        analysis.setConfidence(0.91);
        analysis.setModelUsed("opspilot-correlation-v1");
        analysis.setEvidenceJson("[\"HikariPool-1 connection acquisition timeout (5000ms)\",\"Error rate spiked to 42.8% with avg latency 5200ms\",\"Correlated trace-pay-8891 delay in order-service\"]");
        analysis.setRawResponseJson("{}");
        analysis.setCreatedAt(now.minus(7, ChronoUnit.MINUTES));
        analysisRepository.save(analysis);

        saveRec(analysis.getId(), "Inspect active database locks & slow queries",
                "Run pg_stat_activity to identify long-running transactions holding payment connections.",
                "DATABASE", "CRITICAL", RecommendationStatus.SUGGESTED, now);
        saveRec(analysis.getId(), "Tune HikariCP pool bounds & statement timeout",
                "Verify maximum-pool-size and add leak-detection-threshold=2000ms before scaling replicas.",
                "CONFIGURATION", "HIGH", RecommendationStatus.APPLIED, now);

        // Historical resolved incident for MTTR/MTTA
        Incident inc100 = new Incident();
        inc100.setId(UUID.randomUUID());
        inc100.setOrganizationId(org.getId());
        inc100.setServiceId(orderSvc.getId());
        inc100.setIncidentKey("INC-100");
        inc100.setTitle("order-service: Elevated downstream retry queue depth");
        inc100.setDescription("Kafka consumer lag spike after transient broker restart.");
        inc100.setSeverity(IncidentSeverity.HIGH);
        inc100.setStatus(IncidentStatus.RESOLVED);
        inc100.setTriggerMetric("LATENCY_MS");
        inc100.setErrorRate(9.1);
        inc100.setAvgLatencyMs(1850.0);
        inc100.setDetectedAt(now.minus(2, ChronoUnit.DAYS));
        inc100.setAcknowledgedAt(now.minus(2, ChronoUnit.DAYS).plus(4, ChronoUnit.MINUTES));
        inc100.setResolvedAt(now.minus(2, ChronoUnit.DAYS).plus(24, ChronoUnit.MINUTES));
        inc100.setUpdatedAt(now.minus(2, ChronoUnit.DAYS).plus(24, ChronoUnit.MINUTES));
        incidentRepository.save(inc100);

        auditLogRepository.save(new AuditLog(
                UUID.randomUUID(), org.getId(), admin.getId(), "PLATFORM_SEEDED",
                "ORGANIZATION", org.getSlug(), "Initialized OpsPilot AI enterprise workspace", now));
    }

    private MonitoredService createService(
            UUID orgId, String name, String env, String desc, ServiceHealthStatus status,
            double errorRate, double latency, double cpu, double mem, Instant now) {
        MonitoredService s = new MonitoredService();
        s.setId(UUID.randomUUID());
        s.setOrganizationId(orgId);
        s.setName(name);
        s.setEnvironment(env);
        s.setDescription(desc);
        s.setHealthStatus(status);
        s.setErrorRate(errorRate);
        s.setAvgLatencyMs(latency);
        s.setCpuUsage(cpu);
        s.setMemoryUsage(mem);
        s.setLastHeartbeatAt(now);
        s.setCreatedAt(now.minus(14, ChronoUnit.DAYS));
        return serviceRepository.save(s);
    }

    private void seedTelemetry(
            UUID orgId, UUID serviceId, String extId, TelemetryEventType type, String traceId,
            String reqId, String message, int httpStatus, int latency, Instant at) {
        TelemetryEvent e = new TelemetryEvent();
        e.setId(UUID.randomUUID());
        e.setOrganizationId(orgId);
        e.setServiceId(serviceId);
        e.setExternalEventId(extId);
        e.setEventType(type);
        e.setTraceId(traceId);
        e.setRequestId(reqId);
        e.setMessage(message);
        e.setHttpStatus(httpStatus);
        e.setResponseTimeMs(latency);
        e.setMetadataJson("{\"environment\":\"production\",\"httpStatus\":" + httpStatus + ",\"responseTimeMs\":" + latency + "}");
        e.setOccurredAt(at);
        e.setIngestedAt(at);
        e.setProcessed(true);
        telemetryRepository.save(e);
    }

    private void saveRec(UUID analysisId, String title, String desc, String category, String priority,
                         RecommendationStatus status, Instant now) {
        Recommendation r = new Recommendation();
        r.setId(UUID.randomUUID());
        r.setAnalysisId(analysisId);
        r.setTitle(title);
        r.setDescription(desc);
        r.setCategory(category);
        r.setPriority(priority);
        r.setStatus(status);
        r.setUpdatedAt(now);
        recommendationRepository.save(r);
    }
}
