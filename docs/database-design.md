# Database Design

OpsPilot AI uses PostgreSQL with Flyway-managed migrations (`V1__init_schema.sql` and `V2__TenantScopedIncidentKey.java`).

## Core Design Decisions
- **UUID Primary Keys** across all multi-tenant tables.
- **Strict Tenant Isolation**: `organizations`, `services`, `telemetry_events`, `incidents`, and `audit_logs` carry `organization_id` indexed for fast scoped queries, and `incidents` enforces `(organization_id, incident_key)` uniqueness (`uk_incidents_org_key`) backed by `organizations.next_incident_seq`.
- **UTC Timestamps**: All `TIMESTAMP WITH TIME ZONE` columns store UTC instants.
- **Optimistic Locking**: `incidents.version` prevents concurrent incident state overwrites.
- **Idempotency Constraint**: `uk_telemetry_org_event_id` guarantees at-most-once telemetry persistence per organization.
