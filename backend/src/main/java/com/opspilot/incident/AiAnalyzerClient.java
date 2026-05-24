package com.opspilot.incident;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Component
public class AiAnalyzerClient {

    private static final Logger log = LoggerFactory.getLogger(AiAnalyzerClient.class);

    private final RestClient restClient;

    public AiAnalyzerClient(
            @Value("${opspilot.ai-service.base-url:http://localhost:8000}") String baseUrl,
            @Value("${opspilot.ai-service.timeout-ms:8000}") int timeoutMs) {
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(timeoutMs);
        rf.setReadTimeout(timeoutMs);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(rf)
                .build();
    }

    public record AiAnalyzeRequest(
            @JsonProperty("incident_id") String incidentId,
            String service,
            String title,
            List<String> errors,
            List<String> related_traces,
            Map<String, Object> metrics
    ) {}

    public record PossibleRootCause(
            String cause,
            double confidence,
            List<String> evidence
    ) {}

    public record AiRecommendationItem(
            String title,
            String description,
            String category,
            String priority
    ) {}

    public record AiAnalyzeResponse(
            String summary,
            @JsonProperty("possible_root_causes") List<PossibleRootCause> possibleRootCauses,
            List<AiRecommendationItem> recommendations,
            @JsonProperty("model_used") String modelUsed
    ) {}

    public AiAnalyzeResponse analyze(AiAnalyzeRequest request) {
        try {
            return restClient.post()
                    .uri("/api/v1/analyze")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(AiAnalyzeResponse.class);
        } catch (Exception ex) {
            log.warn("AI service unreachable ({}); returning deterministic fallback hypothesis", ex.getMessage());
            return null;
        }
    }
}
