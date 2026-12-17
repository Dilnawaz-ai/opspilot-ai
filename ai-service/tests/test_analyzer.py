import logging
import httpx
from fastapi.testclient import TestClient
from app.main import app
from app.analyzer.evidence_correlator import deduplicate_errors

client = TestClient(app)


def test_health_endpoint():
    res = client.get("/health")
    assert res.status_code == 200
    assert res.json()["status"] == "UP"


def test_deduplicate_errors():
    items = ["Database connection timeout", "  database   connection timeout ", "HTTP 503"]
    assert deduplicate_errors(items) == ["Database connection timeout", "HTTP 503"]


def test_analyze_payment_db_pool_incident():
    payload = {
        "incident_id": "INC-101",
        "service": "payment-service",
        "title": "High failure rate",
        "errors": ["HikariPool-1 - Connection is not available, database connection timeout"],
        "related_traces": ["trace-pay-8891"],
        "metrics": {"error_rate": 42.8, "avg_latency_ms": 5200, "connection_pool_usage": 98},
    }
    res = client.post("/api/v1/analyze", json=payload)
    assert res.status_code == 200
    body = res.json()
    assert "Database connection pool exhaustion" in body["possible_root_causes"][0]["cause"]
    assert body["possible_root_causes"][0]["confidence"] >= 0.9
    assert len(body["recommendations"]) >= 2


def test_analyze_oom_and_kafka_hypotheses():
    oom_res = client.post(
        "/api/v1/analyze",
        json={
            "incident_id": "INC-201",
            "service": "order-service",
            "title": "Container OOMKilled",
            "errors": ["java.lang.OutOfMemoryError: Java heap space"],
            "metrics": {"error_rate": 18.0, "avg_latency_ms": 950},
        },
    )
    assert oom_res.status_code == 200
    assert "memory pressure" in oom_res.json()["possible_root_causes"][0]["cause"].lower()

    kafka_res = client.post(
        "/api/v1/analyze",
        json={
            "incident_id": "INC-202",
            "service": "notification-service",
            "title": "Consumer lag spike",
            "errors": ["Kafka consumer group lag exceeded threshold, messages routed to DLQ"],
            "metrics": {"error_rate": 5.0, "avg_latency_ms": 400},
        },
    )
    assert kafka_res.status_code == 200
    assert "kafka" in kafka_res.json()["possible_root_causes"][0]["cause"].lower()


def test_llm_failure_logs_warning_and_falls_back(monkeypatch, caplog):
    monkeypatch.setenv("OPENAI_API_KEY", "sk-invalid-test-key")

    async def fail_post(self, *args, **kwargs):
        raise httpx.ConnectError("mocked network error")

    monkeypatch.setattr(httpx.AsyncClient, "post", fail_post)

    with caplog.at_level(logging.WARNING):
        res = client.post(
            "/api/v1/analyze",
            json={
                "incident_id": "INC-301",
                "service": "payment-service",
                "title": "DB pool failure",
                "errors": ["HikariPool-1 timeout"],
                "metrics": {"error_rate": 35.0, "avg_latency_ms": 4100},
            },
        )

    assert res.status_code == 200
    assert res.json()["model_used"] == "opspilot-deterministic-correlator-v1"
    assert any("LLM analysis failed for incident INC-301" in rec.message for rec in caplog.records)
