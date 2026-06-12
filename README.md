# OpsPilot AI

**AI-Powered Incident Detection, Investigation & Resolution Platform**

[![CI](https://github.com/Dilnawaz-ai/opspilot-ai/actions/workflows/ci.yml/badge.svg)](https://github.com/Dilnawaz-ai/opspilot-ai/actions/workflows/ci.yml)
[![Live Demo](https://img.shields.io/badge/Live%20Demo-GitHub%20Pages-4f46e5?style=flat-square)](https://dilnawaz-ai.github.io/opspilot-ai/)

> **Live Interactive Demo:** [https://dilnawaz-ai.github.io/opspilot-ai/](https://dilnawaz-ai.github.io/opspilot-ai/)  
> Click **"Enter Interactive Demo Sandbox"** (or sign in with `admin@opspilot.ai` / `OpsPilot@123`) to explore microservice health, `INC-101` AI Root Cause Analysis, log/trace search, and MTTR/MTTA analytics directly in the browser.

OpsPilot AI is an enterprise-grade incident intelligence platform designed for distributed microservice architectures. It ingests application logs and latency/error telemetry idempotently via REST & Apache Kafka, automatically detects service degradation bursts, correlates traces, and invokes an AI Root Cause Analysis (RCA) service to generate verifiable troubleshooting hypotheses and recommendations.

---

## Key Capabilities

- **Multi-Tenant Authentication & RBAC**: JWT authentication with organization-scoped isolation (`ADMIN`, `ENGINEER`, `VIEWER`).
- **Service Health Monitoring**: Tracks service status (`HEALTHY`, `DEGRADED`, `CRITICAL`), error rates, latency, CPU, and memory across microservices (`user-service`, `payment-service`, `order-service`, `notification-service`, `inventory-service`).
- **Idempotent Telemetry Ingestion & Kafka Pipeline**: Deduplicates retried events via `(organization_id, external_event_id)` database constraints, publishes to Apache Kafka (`opspilot.telemetry.events`) with Dead Letter Queue (`opspilot.telemetry.events.dlq`) routing and graceful synchronous fallback.
- **Automated Incident Detection**: Triggers `CRITICAL` / `HIGH` incidents from error bursts and latency SLA breaches while preventing duplicate open incidents for the same service.
- **AI Root Cause Analysis & Recommendations**: FastAPI microservice (`ai-service`) deduplicates error evidence, queries OpenAI-compatible LLMs (or falls back deterministically if offline/unconfigured), and stores structured hypotheses + engineer-verified recommendations.
- **Enterprise React + TypeScript Dashboard**: Dark SRE observability workspace with live service matrix, incident timeline, engineer assignment, log/trace search, MTTA/MTTR analytics, and audit trail.

---

## Architecture & Repository Structure

```text
opspilot-ai/
├── backend/                  # Java 21 + Spring Boot 3.4 REST API, Flyway, Kafka, Security
├── ai-service/               # Python FastAPI AI Root Cause Analysis & Recommendation Engine
├── frontend/                 # React 18 + TypeScript + Tailwind CSS Enterprise Dashboard
├── infrastructure/           # Dockerfiles & Prometheus scrape configuration
├── docs/                     # Architecture, database design, API docs & ADRs
├── scripts/                  # End-to-end payment failure simulation script
├── docker-compose.yml        # Full stack (Postgres, Redis, Kafka, Backend, AI, Frontend, Prometheus, Grafana)
└── .github/workflows/ci.yml  # Automated CI pipeline
```

See [docs/architecture.md](docs/architecture.md), [docs/database-design.md](docs/database-design.md), and [docs/api-documentation.md](docs/api-documentation.md) for detailed design docs.

---

## Quick Start

### Option 1: Full Stack with Docker Compose
```bash
docker compose up --build
```
- **Dashboard**: `http://localhost:3000` (Demo credentials: `admin@opspilot.ai` / `OpsPilot@123`)
- **Backend Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **AI Service Health**: `http://localhost:8000/health`
- **Prometheus / Grafana**: `http://localhost:9090` / `http://localhost:3001`

### Option 2: Run Services & Tests Locally

#### Backend (Java 21 + Maven)
```bash
cd backend
mvn test
# Run locally without Docker/PostgreSQL using the in-memory H2 dev profile:
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

#### AI Service (Python + FastAPI)
```bash
cd ai-service
pip install -r requirements.txt
pytest -v
uvicorn app.main:app --reload --port 8000
```

#### Frontend (React + Vite + Vitest)
```bash
cd frontend
npm install
npm test
npm run dev
```

---

## Safety & Reliability Principles

- **Human-in-the-Loop AI**: AI outputs are structured hypotheses; OpsPilot AI never mutates production databases or infrastructure autonomously.
- **Optimistic Locking**: Incident updates use `@Version` to guard against concurrent overwrites.
- **Graceful Degradation**: If Kafka or the external LLM provider is unavailable, telemetry ingestion and incident creation continue uninterrupted with deterministic fallback analysis.
