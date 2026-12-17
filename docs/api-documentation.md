# API Documentation (`/api/v1`)

Interactive OpenAPI / Swagger UI is served at `/swagger-ui.html` when the Spring Boot backend is running.

## Key Endpoints

| Method | Endpoint | Purpose | Roles |
| --- | --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Register new organization & initial user | Public |
| `POST` | `/api/v1/auth/login` | Authenticate & issue JWT | Public |
| `GET` | `/api/v1/team/members` | List organization members | ADMIN, ENGINEER, VIEWER |
| `POST` | `/api/v1/team/members` | Add member to organization | ADMIN |
| `GET` | `/api/v1/services` | List registered microservices | ADMIN, ENGINEER, VIEWER |
| `POST` | `/api/v1/services` | Register microservice | ADMIN, ENGINEER |
| `GET` | `/api/v1/services/{id}/health` | Fetch service health & metrics | ADMIN, ENGINEER, VIEWER |
| `POST` | `/api/v1/telemetry/events` | Idempotent telemetry ingestion | ADMIN, ENGINEER |
| `GET` | `/api/v1/telemetry/logs` | Search logs by service/trace/query | ADMIN, ENGINEER, VIEWER |
| `GET` | `/api/v1/incidents` | List incidents | ADMIN, ENGINEER, VIEWER |
| `GET` | `/api/v1/incidents/{id}` | Incident timeline, comments & AI RCA | ADMIN, ENGINEER, VIEWER |
| `PATCH` | `/api/v1/incidents/{id}/status` | Update incident lifecycle status | ADMIN, ENGINEER |
| `POST` | `/api/v1/incidents/{id}/assign` | Assign engineer | ADMIN, ENGINEER |
| `POST` | `/api/v1/incidents/{id}/comments` | Add investigation note | ADMIN, ENGINEER |
| `POST` | `/api/v1/incidents/{id}/analyze` | Trigger AI root cause analysis | ADMIN, ENGINEER |
| `GET` | `/api/v1/incidents/{id}/postmortem` | Export incident postmortem report | ADMIN, ENGINEER, VIEWER |
| `GET` | `/api/v1/analytics/overview` | MTTA, MTTR & service reliability KPIs | ADMIN, ENGINEER, VIEWER |
| `GET` | `/api/v1/audit` | Security & change audit trail | ADMIN, ENGINEER, VIEWER |
