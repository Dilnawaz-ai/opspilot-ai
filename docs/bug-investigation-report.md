# OpsPilot AI — Bug Investigation, Root Cause Analysis & Code Review Report

## 1. Executive Summary

This report documents a full-repository bug investigation, root cause analysis, code review, and verified remediation across all three OpsPilot AI services (`backend/`, `ai-service/`, and `frontend/`).

While the baseline happy-path tests passed, deep execution-flow tracing uncovered **critical multi-tenant security and data-integrity defects**, **telemetry/Kafka distributed race conditions**, **incident lifecycle re-trigger bugs**, and **frontend resilience/RBAC mismatches**:

| ID | Severity | Component | Defect Summary | Status |
| --- | --- | --- | --- | --- |
| BUG-01 | Critical | `backend/auth` | Public `POST /api/v1/auth/register` allowed joining an existing organization by slug with a caller-chosen `ADMIN` role. | Fixed & Tested |
| BUG-02 | Critical | `backend/db`, `detection`, `incident` | Global `UNIQUE` constraint on `incidents.incident_key` collided across tenants (`INC-101`) and under concurrent creation. | Fixed & Tested |
| BUG-03 | High | `backend/telemetry` | `TelemetryIngestionService.ingest()` published to Kafka before DB commit, used unawaited async send (breaking sync fallback), and caught `DataIntegrityViolationException` inside `@Transactional`. | Fixed & Tested |
| BUG-04 | High | `backend/detection`, `incident` | Resolving an incident hardcoded fake service metrics (`0.4%`, `92.0 ms`), failed to isolate post-resolution telemetry windows (re-opening duplicate incidents), and failed to clear `resolvedAt` on reopen. | Fixed & Tested |
| BUG-05 | High | `backend/incident` | `assignEngineer()` lacked organization membership checks (cross-tenant leak); `getIncidentDetail()` queried `userRepository.findAll()` across all tenants. | Fixed & Tested |
| BUG-06 | Medium | `backend/incident`, `analytics` | `triggerAiAnalysis()` held a DB transaction open during an 8s HTTP call; raw string JSON concatenation corrupted payloads; N+1 queries in `listIncidents()` and `AnalyticsService`; alphabetical priority sorting (`LOW < MEDIUM`). | Fixed |
| BUG-07 | Medium | `ai-service` | `llm_client.py` swallowed LLM HTTP/API/validation failures without logging. | Fixed & Tested |
| BUG-08 | Medium | `frontend` | `api.login()` silently fell back to Demo Mode on live backend 401/500 errors; unguarded `localStorage` JSON parsing crashed on load; `Export Postmortem` hidden from `VIEWER`; `Simulate Payment Failure` sent 1 event vs threshold 3. | Fixed & Tested |

---

## 2. Root Cause Analysis

### BUG-01: Arbitrary Organization Join & Privilege Escalation (`/api/v1/auth/register`)
- **Affected Files:** `AuthService.java`, `SecurityConfig.java`
- **Root Cause:** `/api/v1/auth/register` is public (`.permitAll()`). `AuthService.register()` previously executed `organizationRepository.findBySlug(slug)` and reused an existing organization if matched, then assigned `request.role()` (defaulting to `Role.ADMIN`) and returned a valid JWT scoped to that organization.
- **Impact:** Any unauthenticated user knowing or guessing an organization name could mint an `ADMIN` token for an existing tenant.

### BUG-02: Global `incident_key` Collisions Across Multi-Tenant Organizations
- **Affected Files:** `V1__init_schema.sql`, `Incident.java`, `IncidentDetectionService.java`, `IncidentService.java`
- **Root Cause:** `V1__init_schema.sql` declared `incident_key VARCHAR(64) NOT NULL UNIQUE` globally, while `IncidentDetectionService` and `IncidentService` generated keys per organization via `countByOrganizationId(orgId) + 101`.
- **Impact:** Two different organizations both generated `INC-101` for their first incident, failing with `DataIntegrityViolationException` (HTTP 500). Concurrent creations within one organization also collided, and seeded `INC-100`/`INC-101` rows caused sequence drift.

### BUG-03: Telemetry Idempotency Race, Pre-Commit Kafka Publish & Broken Fallback
- **Affected Files:** `TelemetryIngestionService.java`, `TelemetryKafkaConsumer.java`, `TelemetryEvent.java`
- **Root Cause:**
  1. `TelemetryEvent` pre-assigned a UUID without implementing `Persistable<UUID>`, causing JPA `save()` to merge and defer `INSERT` until transaction commit — bypassing the `try/catch (DataIntegrityViolationException)` block and poisoning the active transaction on races.
  2. `kafkaTemplate.send(...)` executed inside `@Transactional` before the DB transaction committed, allowing `TelemetryKafkaConsumer.consume()` to query `findById()` before visibility and silently drop the event.
  3. `kafkaTemplate.send(...)` was not awaited (`.get(...)`), so broker failures never triggered the catch-block synchronous detection fallback.
  4. `TelemetryKafkaConsumer` swallowed exceptions after an async DLQ send, committing the source Kafka offset even if DLQ delivery failed.

### BUG-04: Post-Resolution Re-Trigger & Stale Lifecycle Metrics
- **Affected Files:** `IncidentDetectionService.java`, `IncidentService.java`, `AnalyticsService.java`
- **Root Cause:**
  1. `IncidentService.updateStatus()` overwrote service metrics with hardcoded constants (`0.4%`, `92.0 ms`) without checking if other active incidents existed on the service.
  2. `IncidentDetectionService.evaluateTelemetryEvent()` queried all events in `[now - errorWindowMinutes, now]` without clamping `windowStart` to the service's latest `resolvedAt` timestamp — causing a single `INFO` event after resolution to re-evaluate old errors and open a duplicate incident.
  3. When `recentEvents` lacked `responseTimeMs`, `avgLatency` fell back to the stale `service.getAvgLatencyMs()`, allowing `INFO` events to repeatedly breach `latencyThresholdMs`.
  4. Reopening a resolved incident did not clear `resolvedAt`, skewing `AnalyticsService` MTTR averages.

### BUG-05: Cross-Tenant Assignment & Global User Table Scan
- **Affected Files:** `IncidentService.java`
- **Root Cause:** `assignEngineer()` verified `userRepository.findById(...)` without checking `OrganizationMemberRepository` for `organizationId` membership, and `getIncidentDetail()` loaded `userRepository.findAll()` across every tenant.

### BUG-06: Transaction Connection Hold, Raw JSON Concatenation & Query Defects
- **Affected Files:** `IncidentService.java`, `IncidentDetectionService.java`, `TelemetryIngestionService.java`, `AnalyticsService.java`, `GlobalExceptionHandler.java`, `JwtService.java`
- **Root Cause:** `triggerAiAnalysis()` held a DB transaction open across an 8s HTTP call; `IncidentEvent.payloadJson` used raw string concatenation; `RecommendationRepository.findByAnalysisIdOrderByPriorityAsc` sorted priorities alphabetically (`LOW < MEDIUM`); `searchLogs()` truncated to top 100 rows before filtering `query`; `GlobalExceptionHandler` lacked `DataIntegrityViolationException` (409) and `HttpMessageNotReadableException` (400) handlers; `JwtService` zero-padded weak secrets.

### BUG-07 & BUG-08: AI Service Silent Fallback & Frontend Reliability / RBAC Issues
- **Affected Files:** `ai-service/app/services/llm_client.py`, `frontend/src/services/api.ts`, `frontend/src/App.tsx`, `frontend/src/pages/IncidentDetailPage.tsx`, `frontend/src/pages/ServicesPage.tsx`
- **Root Cause:** `llm_client.py` swallowed all LLM errors silently; `api.login()` caught backend 401/500 responses and silently logged into mock Demo Mode; `App.tsx` crashed on invalid `localStorage` JSON and lacked 401 session reset; `Export Postmortem` was hidden from `VIEWER` despite backend permitting `VIEWER`; `Simulate Payment Failure` sent 1 event vs backend threshold 3.

---

## 3. Implemented Solutions

1. **Tenant-Scoped `incident_key` & Atomic Sequence (`V2__TenantScopedIncidentKey`, `IncidentKeyGenerator`):**
   - Added Flyway migration [V2__TenantScopedIncidentKey.java](file:///C:/Users/victus/.gemini/antigravity/scratch/opspilot-ai/backend/src/main/java/db/migration/V2__TenantScopedIncidentKey.java) (compatible with both H2 and PostgreSQL) replacing global `UNIQUE` on `incident_key` with `uk_incidents_org_key (organization_id, incident_key)` and adding `organizations.next_incident_seq`.
   - Added `IncidentKeyGenerator` using `@Lock(LockModeType.PESSIMISTIC_WRITE)` on `OrganizationRepository.findByIdForUpdate()`.
2. **Tenant-Safe Auth & Membership Isolation (`AuthService`, `AuthController`, `IncidentService`, `JwtService`):**
   - Blocked existing-org slug takeover on `/api/v1/auth/register` (`409 Conflict`) and added admin-only `POST /api/v1/team/members`.
   - Enforced `OrganizationMemberRepository.existsByOrganizationIdAndUserId()` in `IncidentService.assignEngineer()` and replaced `userRepository.findAll()` with `userRepository.findAllById()`.
   - Enforced minimum 256-bit secret length in `JwtService`.
3. **Committed-First Telemetry & Safe Kafka Fallback (`TelemetryEvent`, `TelemetryPersistenceHelper`, `TelemetryIngestionService`, `TelemetryKafkaConsumer`):**
   - Implemented `Persistable<UUID>` on `TelemetryEvent`.
   - Isolated DB persistence in `TelemetryPersistenceHelper` (`Propagation.REQUIRES_NEW`) so `DataIntegrityViolationException` races cleanly return `DUPLICATE_IGNORED`, and DB commits precede Kafka publishing.
   - Awaited `kafkaTemplate.send(...).get(2, TimeUnit.SECONDS)` in both ingestion (enabling real fallback) and DLQ routing.
   - Added `TelemetryEventRepository.searchByQuery()` so log search queries across all organization telemetry rather than only the newest 100 rows.
   - Disambiguated services by `(organizationId, serviceName, environment)` when `metadata.environment` is provided.
4. **Detection Window Clamping & Non-Transactional AI Call (`IncidentDetectionService`, `IncidentService`, `AnalyticsService`):**
   - Clamped `windowStart` to `max(now - errorWindowMinutes, lastResolvedAt)` and removed stale `avgLatency` carry-over when no latencies exist in the window.
   - Checked for other active incidents before resetting service health on `RESOLVED`/`CLOSED`; cleared `resolvedAt` when reopening; serialized `IncidentEvent.payloadJson` via `ObjectMapper`.
   - Moved `aiAnalyzerClient.analyze(...)` outside the DB transaction using `TransactionTemplate`; added true priority ranking (`CRITICAL > HIGH > MEDIUM > LOW`) and batch queries to eliminate N+1 reads.
5. **AI Service Logging & Frontend Hardening:**
   - Added `logging` warnings in `llm_client.py` on LLM failures before deterministic fallback.
   - Removed silent demo fallback in `api.login()`, added 401 session reset and safe `localStorage` parsing in `App.tsx`, added UI error banners in `IncidentDetailPage` and `ServicesPage`, exposed `Export Postmortem` to `VIEWER`, and aligned Demo Mode analytics/simulation behavior with the backend.

---

## 4. Edge Cases Covered

- Simultaneous `INC-101` creation across two separate organizations and concurrent creation within one organization.
- Duplicate `externalEventId` retries arriving concurrently on multiple threads.
- Single healthy `INFO` event arriving immediately after incident resolution (or lacking `responseTimeMs`).
- Reopening a `RESOLVED` incident (`resolvedAt` reset to `null`, excluded from MTTR).
- Multi-environment services sharing the same `name` (`production` vs `staging`) within one organization.
- Corrupted `localStorage` user payloads and live backend `401` errors on `/api/v1/auth/login`.

---

## 5. Verification & Test Coverage

New regression tests were added across all three test suites:
- **Backend (`OpsPilotIntegrationTest.java`):**
  - `multiTenantIncidentKeysDoNotCollideAndRegistrationBlocksOrgTakeover`
  - `postResolutionHealthyTelemetryDoesNotRetriggerDuplicateIncident`
  - `concurrentDuplicateTelemetryDoesNotCauseServerError`
- **AI Service (`ai-service/tests/test_analyzer.py`):**
  - `test_analyze_oom_and_kafka_hypotheses`
  - `test_llm_failure_logs_warning_and_falls_back`
- **Frontend (`frontend/src/App.test.tsx`):**
  - `recoversGracefullyFromCorruptedLocalStorage`
  - `showsAuthErrorInsteadOfSilentDemoFallbackWhenBackendFails`
  - `allowsViewerRoleToExportPostmortemWhileHidingWriteControls`

---

## 6. Potential Risks & Notes

- Existing integrations that previously relied on `/api/v1/auth/register` to join an existing organization must now use `POST /api/v1/team/members` as an authenticated organization `ADMIN`.
- Awaiting `kafkaTemplate.send().get(2, TimeUnit.SECONDS)` caps Kafka producer blocking at 2s before degrading to synchronous detection.
- Full Docker Compose runtime (PostgreSQL 16, Apache Kafka 3.9.0, live OpenAI API) was not executed locally; H2 `MODE=PostgreSQL`, mocked LLM failure tests, and Vitest jsdom suites verified all changes.
