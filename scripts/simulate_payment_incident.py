"""End-to-end simulation script for the payment-service database timeout incident."""
import json
import time
import urllib.request

BASE_URL = "http://localhost:8080/api/v1"


def request(path: str, method: str = "GET", body: dict | None = None, token: str | None = None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    data = json.dumps(body).encode("utf-8") if body is not None else None
    req = urllib.request.Request(f"{BASE_URL}{path}", data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=10) as resp:
        return json.loads(resp.read().decode("utf-8"))


def main():
    auth = request("/auth/login", "POST", {"email": "admin@opspilot.ai", "password": "OpsPilot@123"})
    token = auth["token"]
    print("Authenticated as:", auth["user"]["email"])

    ts = int(time.time())
    for i in range(1, 4):
        res = request(
            "/telemetry/events",
            "POST",
            {
                "eventId": f"evt-demo-{ts}-{i}",
                "serviceName": "payment-service",
                "eventType": "ERROR",
                "traceId": f"trace-demo-{ts}",
                "requestId": f"req-demo-{i}",
                "message": "HikariPool-1 - Connection is not available, request timed out after 5000ms",
                "metadata": {"environment": "production", "httpStatus": 503, "responseTimeMs": 5250},
            },
            token=token,
        )
        print("Ingested event:", res)

    incidents = request("/incidents", "GET", token=token)
    target = incidents[0]
    print("Active incident:", target["incidentKey"], target["title"])

    analysis = request(f"/incidents/{target['id']}/analyze", "POST", {}, token=token)
    print("AI Root Cause:", analysis["rootCause"], "Confidence:", analysis["confidence"])


if __name__ == "__main__":
    main()
