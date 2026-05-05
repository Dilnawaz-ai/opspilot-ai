# ADR-002: Idempotent Telemetry Ingestion & AI Safety Guardrails

## Context
At-least-once Kafka delivery and client retries can replay identical failure events. Furthermore, automated LLM analyses can produce false positives if allowed to mutate production infrastructure directly.

## Decision
1. Enforce `(organization_id, external_event_id)` uniqueness at both application lookup and PostgreSQL constraint level so duplicate deliveries never create duplicate incidents.
2. Restrict AI analysis outputs to structured JSON hypotheses and verifiable engineer recommendations, with human confirmation (`VERIFIED`) tracked separately.
