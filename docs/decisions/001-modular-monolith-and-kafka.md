# ADR-001: Modular Monolith Backend + Dedicated Python AI Service

## Context
We need strong transactional consistency across incident lifecycles, RBAC, and telemetry deduplication, alongside rapid iteration on LLM prompts and log correlation heuristics.

## Decision
Start with a Spring Boot modular monolith (`auth`, `service`, `telemetry`, `detection`, `incident`, `analytics`, `audit`) paired with a stateless Python FastAPI `ai-service` communicating over HTTP with circuit-breaker-style timeout fallback.

## Consequences
- Single transactional database eliminates distributed 2PC complexity in MVP.
- AI prompts and model providers can evolve independently without redeploying the Java core.
- Modules are package-isolated and can be extracted into separate services behind Kafka topics later.
