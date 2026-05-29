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
