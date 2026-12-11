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

import java.util.Map;
import java.util.UUID;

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
}
