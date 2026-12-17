package com.opspilot;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.opspilot.incident.IncidentSeverity;
import com.opspilot.incident.IncidentStatus;
import com.opspilot.organization.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpsPilotIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerAndGetToken(String name, String email, String orgName, Role role) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", name,
                "email", email,
                "password", "SecretPass@123",
                "organizationName", orgName,
                "role", role.name()
        ));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    @Test
    void idempotentTelemetryAndAutomaticIncidentDetectionWithAiFallback() throws Exception {
        String token = registerAndGetToken("Alice Admin", "alice@alpha.io", "Alpha Pay", Role.ADMIN);

        // Register payment-service
        mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "payment-service",
                                "environment", "production",
                                "description", "Payment gateway API"
                        ))))
                .andExpect(status().isCreated());

        // Send exact same event 10 times -> idempotency must prevent duplicates
        for (int i = 0; i < 10; i++) {
            MvcResult res = mockMvc.perform(post("/api/v1/telemetry/events")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "eventId", "evt-dup-1",
                                    "serviceName", "payment-service",
                                    "eventType", "ERROR",
                                    "traceId", "trace-1",
                                    "message", "Database connection timeout",
                                    "metadata", Map.of("httpStatus", 503, "responseTimeMs", 5100)
                            ))))
                    .andReturn();
            JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
            assertThat(node.get("duplicate").asBoolean()).isEqualTo(i > 0);
        }

        // Send 2 more distinct errors -> reaches threshold (3) and triggers single CRITICAL incident
        for (int idx = 2; idx <= 3; idx++) {
            mockMvc.perform(post("/api/v1/telemetry/events")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "eventId", "evt-dup-" + idx,
                                    "serviceName", "payment-service",
                                    "eventType", "ERROR",
                                    "traceId", "trace-" + idx,
                                    "message", "Database connection pool exhausted",
                                    "metadata", Map.of("httpStatus", 503, "responseTimeMs", 5400)
                            ))))
                    .andExpect(status().isAccepted());
        }

        MvcResult listRes = mockMvc.perform(get("/api/v1/incidents")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode incidents = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertThat(incidents.size()).isEqualTo(1);
        UUID incidentId = UUID.fromString(incidents.get(0).get("id").asText());
        assertThat(incidents.get(0).get("severity").asText()).isEqualTo(IncidentSeverity.CRITICAL.name());

        // Trigger AI analysis while AI service is offline -> graceful fallback hypothesis
        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/analyze")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED_FALLBACK"))
                .andExpect(jsonPath("$.recommendations").isNotEmpty());

        // Resolve incident
        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", IncidentStatus.RESOLVED.name(),
                                "note", "Increased HikariCP max pool size"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        // Export postmortem report
        mockMvc.perform(get("/api/v1/incidents/" + incidentId + "/postmortem")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serviceName").value("payment-service"))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.markdownReport").value(org.hamcrest.Matchers.containsString("Incident Postmortem")));
    }

    @Test
    void enforcesRbacAndTenantIsolation() throws Exception {
        String orgAToken = registerAndGetToken("Org A Admin", "admin@orga.io", "Org Alpha", Role.ADMIN);
        String orgBViewerToken = registerAndGetToken("Org B Viewer", "viewer@orgb.io", "Org Beta", Role.VIEWER);

        MvcResult svcResult = mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + orgAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "order-service",
                                "environment", "production"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();

        String serviceId = objectMapper.readTree(svcResult.getResponse().getContentAsString()).get("id").asText();

        // Viewer in Org B cannot register a service (403 RBAC)
        mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + orgBViewerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "billing-service",
                                "environment", "production"
                        ))))
                .andExpect(status().isForbidden());

        // Org B user cannot read Org A's service health (tenant isolation -> 404)
        mockMvc.perform(get("/api/v1/services/" + serviceId + "/health")
                        .header("Authorization", "Bearer " + orgBViewerToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void multiTenantIncidentKeysDoNotCollideAndRegistrationBlocksOrgTakeover() throws Exception {
        String org1Token = registerAndGetToken("Org1 Admin", "admin1@tenant1.io", "Tenant One", Role.ADMIN);
        String org2Token = registerAndGetToken("Org2 Admin", "admin2@tenant2.io", "Tenant Two", Role.ADMIN);

        // Attempt to hijack existing organization via /register -> 409 Conflict
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Attacker",
                                "email", "attacker@evil.io",
                                "password", "SecretPass@123",
                                "organizationName", "Tenant One",
                                "role", "ADMIN"
                        ))))
                .andExpect(status().isConflict());

        // Org1 admin can invite a team member via authenticated endpoint
        mockMvc.perform(post("/api/v1/team/members")
                        .header("Authorization", "Bearer " + org1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Tenant1 Engineer",
                                "email", "eng1@tenant1.io",
                                "password", "SecretPass@123",
                                "role", "ENGINEER"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ENGINEER"));

        // Register services in both orgs and create incidents -> both get INC-101 without global key collision
        MvcResult svc1 = mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + org1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "checkout-api",
                                "environment", "production"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String svc1Id = objectMapper.readTree(svc1.getResponse().getContentAsString()).get("id").asText();

        MvcResult svc2 = mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + org2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "checkout-api",
                                "environment", "production"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String svc2Id = objectMapper.readTree(svc2.getResponse().getContentAsString()).get("id").asText();

        MvcResult inc1 = mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", "Bearer " + org1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "serviceId", svc1Id,
                                "title", "Tenant 1 latency spike",
                                "severity", "HIGH"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.incidentKey").value("INC-101"))
                .andReturn();
        String inc1Id = objectMapper.readTree(inc1.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/incidents")
                        .header("Authorization", "Bearer " + org2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "serviceId", svc2Id,
                                "title", "Tenant 2 latency spike",
                                "severity", "HIGH"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.incidentKey").value("INC-101"));

        // Cross-tenant engineer assignment is rejected
        String org2UserId = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + org2Token))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString()
        ).get("id").asText();

        mockMvc.perform(post("/api/v1/incidents/" + inc1Id + "/assign")
                        .header("Authorization", "Bearer " + org1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("assigneeUserId", org2UserId))))
                .andExpect(status().isNotFound());
    }

    @Test
    void postResolutionHealthyTelemetryDoesNotRetriggerDuplicateIncident() throws Exception {
        String token = registerAndGetToken("Ops Admin", "ops@gamma.io", "Gamma Cloud", Role.ADMIN);

        MvcResult svcRes = mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "gateway-service",
                                "environment", "production"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        String serviceId = objectMapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asText();

        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(post("/api/v1/telemetry/events")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "eventId", "evt-gamma-err-" + i,
                                    "serviceName", "gateway-service",
                                    "eventType", "ERROR",
                                    "message", "Upstream timeout 504",
                                    "metadata", Map.of("environment", "production", "httpStatus", 504, "responseTimeMs", 4200)
                            ))))
                    .andExpect(status().isAccepted());
        }

        JsonNode initialIncidents = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/incidents").header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        assertThat(initialIncidents.size()).isEqualTo(1);
        String incidentId = initialIncidents.get(0).get("id").asText();

        mockMvc.perform(patch("/api/v1/incidents/" + incidentId + "/status")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "RESOLVED", "note", "Fixed"))))
                .andExpect(status().isOk());

        // Single healthy INFO event immediately after resolution must NOT re-trigger from pre-resolution errors
        mockMvc.perform(post("/api/v1/telemetry/events")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "eventId", "evt-gamma-ok-1",
                                "serviceName", "gateway-service",
                                "eventType", "INFO",
                                "message", "Healthcheck passed",
                                "metadata", Map.of("environment", "production", "httpStatus", 200, "responseTimeMs", 45)
                        ))))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.detectedIncidentId").doesNotExist());

        JsonNode afterIncidents = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/incidents").header("Authorization", "Bearer " + token))
                        .andExpect(status().isOk())
                        .andReturn().getResponse().getContentAsString());
        assertThat(afterIncidents.size()).isEqualTo(1);

        mockMvc.perform(get("/api/v1/services/" + serviceId + "/health")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.healthStatus").value("HEALTHY"));
    }

    @Test
    void concurrentDuplicateTelemetryDoesNotCauseServerError() throws Exception {
        String token = registerAndGetToken("Race Admin", "race@delta.io", "Delta Systems", Role.ADMIN);
        mockMvc.perform(post("/api/v1/services")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "ledger-service",
                                "environment", "production"
                        ))))
                .andExpect(status().isCreated());

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        String payload = objectMapper.writeValueAsString(Map.of(
                "eventId", "evt-race-shared-1",
                "serviceName", "ledger-service",
                "eventType", "ERROR",
                "message", "Concurrent retry test"
        ));

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                start.await();
                MvcResult res = mockMvc.perform(post("/api/v1/telemetry/events")
                                .header("Authorization", "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                        .andReturn();
                return res.getResponse().getStatus();
            });
        }

        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> t : tasks) {
            futures.add(pool.submit(t));
        }
        ready.await();
        start.countDown();

        int acceptedCount = 0;
        int duplicateOkCount = 0;
        for (Future<Integer> f : futures) {
            int status = f.get();
            assertThat(status).isIn(200, 202);
            if (status == 202) acceptedCount++;
            if (status == 200) duplicateOkCount++;
        }
        pool.shutdown();

        assertThat(acceptedCount).isEqualTo(1);
        assertThat(duplicateOkCount).isEqualTo(threads - 1);
    }
}
