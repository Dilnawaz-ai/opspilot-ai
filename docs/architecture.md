# OpsPilot AI Architecture

## High-Level Flow

```mermaid
flowchart LR
    Apps["Microservices (User, Payment, Order, Notification, Inventory)"] --> API["Spring Boot Ingestion API (/api/v1/telemetry/events)"]
    API --> DB[(PostgreSQL)]
    API --> Kafka["Apache Kafka (opspilot.telemetry.events)"]
    Kafka --> Consumer["Telemetry Consumer + DLQ"]
    Consumer --> Detector["Incident Detection Engine"]
    Detector --> IncidentSvc["Incident Management Service"]
    IncidentSvc --> AiSvc["Python FastAPI AI Service"]
    AiSvc --> LLM["OpenAI-compatible LLM / Deterministic Fallback"]
    IncidentSvc --> UI["React + TypeScript Dashboard"]
    BackendMetrics["Spring Actuator / Prometheus"] --> Prom["Prometheus + Grafana"]
```

## Core Architectural Principles

1. **Modular Monolith + Dedicated AI Microservice**: Keeps domain transactions atomic in Spring Boot while isolating LLM/Python runtime dependencies in FastAPI.
2. **Idempotent Event Ingestion**: Every telemetry event carries an organization-scoped `external_event_id` enforced by a database unique constraint (`uk_telemetry_org_event_id`).
3. **Kafka with DLQ & Graceful Sync Fallback**: Events publish to `opspilot.telemetry.events`. Malformed or unprocessable consumer payloads route to `opspilot.telemetry.events.dlq`.
4. **Human-in-the-Loop AI Safety**: The AI service returns structured hypotheses (`possible_root_causes` + `recommendations`), never executing autonomous writes against production databases.
