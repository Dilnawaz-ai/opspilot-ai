from typing import Any, Dict, List, Tuple
from app.schemas.analysis import (
    AnalyzeIncidentRequest,
    AnalyzeIncidentResponse,
    RecommendationItem,
    RootCauseHypothesis,
)


def deduplicate_errors(errors: List[str]) -> List[str]:
    seen: set[str] = set()
    cleaned: List[str] = []
    for err in errors:
        norm = " ".join(err.strip().split())
        key = norm.lower()
        if norm and key not in seen:
            seen.add(key)
            cleaned.append(norm)
    return cleaned


def _extract_numeric(metrics: Dict[str, Any], key: str, default: float = 0.0) -> float:
    val = metrics.get(key, default)
    try:
        return float(val)
    except (TypeError, ValueError):
        return default


def deterministic_analyze(request: AnalyzeIncidentRequest) -> AnalyzeIncidentResponse:
    deduped = deduplicate_errors(request.errors)
    combined = " ".join(deduped).lower() + " " + (request.title or "").lower()
    error_rate = _extract_numeric(request.metrics, "error_rate")
    latency = _extract_numeric(request.metrics, "avg_latency_ms")
    pool_usage = _extract_numeric(request.metrics, "connection_pool_usage")

    evidence: List[str] = []
    if deduped:
        evidence.extend(deduped[:3])
    if error_rate > 0:
        evidence.append(f"Observed error rate at {error_rate:.1f}%")
    if latency > 0:
        evidence.append(f"Average response latency measured at {latency:.0f} ms")
    if pool_usage > 0:
        evidence.append(f"Database connection pool utilization at {pool_usage:.0f}%")
    if request.related_traces:
        evidence.append(f"Correlated distributed traces: {', '.join(request.related_traces[:3])}")

    hypotheses: List[RootCauseHypothesis] = []
    recommendations: List[RecommendationItem] = []

    if any(tok in combined for tok in ("pool", "hikari", "jdbc", "database", "sql", "timeout")):
        conf = 0.91 if pool_usage >= 85 or "pool" in combined else 0.84
        hypotheses.append(
            RootCauseHypothesis(
                cause="Database connection pool exhaustion",
                confidence=conf,
                evidence=evidence,
            )
        )
        recommendations.extend(
            [
                RecommendationItem(
                    title="Inspect active database connections and slow queries",
                    description="Check pg_stat_activity for blocked transactions, lock waits, or queries exceeding statement timeout.",
                    category="DATABASE",
                    priority="CRITICAL",
                ),
                RecommendationItem(
                    title="Review HikariCP pool configuration",
                    description="Audit maximum-pool-size, connection-timeout, and leak-detection-threshold settings.",
                    category="CONFIGURATION",
                    priority="HIGH",
                ),
                RecommendationItem(
                    title="Verify downstream dependency timeouts and circuit breakers",
                    description="Ensure upstream callers enforce bounded retries so stalled DB threads do not cascade.",
                    category="RESILIENCE",
                    priority="HIGH",
                ),
            ]
        )
    elif any(tok in combined for tok in ("oom", "memory", "heap", "gc", "killed")):
        hypotheses.append(
            RootCauseHypothesis(
                cause="JVM or worker memory pressure / heap exhaustion",
                confidence=0.86,
                evidence=evidence,
            )
        )
        recommendations.extend(
            [
                RecommendationItem(
                    title="Capture heap summary and GC pause telemetry",
                    description="Inspect allocation spikes and long-lived caches around the incident start time.",
                    category="RUNTIME",
                    priority="CRITICAL",
                ),
                RecommendationItem(
                    title="Audit container memory limits vs heap flags",
                    description="Verify -XX:MaxRAMPercentage and bounded payload sizes in ingestion endpoints.",
                    category="CONFIGURATION",
                    priority="HIGH",
                ),
            ]
        )
    elif any(tok in combined for tok in ("kafka", "broker", "consumer", "lag", "dlq")):
        hypotheses.append(
            RootCauseHypothesis(
                cause="Kafka consumer lag or broker connectivity disruption",
                confidence=0.83,
                evidence=evidence,
            )
        )
        recommendations.extend(
            [
                RecommendationItem(
                    title="Inspect consumer group lag and DLQ volume",
                    description="Verify partition assignment stability and inspect failed payloads routed to the DLQ.",
                    category="MESSAGING",
                    priority="HIGH",
                ),
                RecommendationItem(
                    title="Check broker health and ISR count",
                    description="Confirm all Kafka brokers are reachable and in-sync replicas are healthy.",
                    category="INFRASTRUCTURE",
                    priority="HIGH",
                ),
            ]
        )
    else:
        hypotheses.append(
            RootCauseHypothesis(
                cause=f"Elevated runtime failures in {request.service}",
                confidence=0.75,
                evidence=evidence or [f"Service {request.service} reported elevated error signals"],
            )
        )
        recommendations.extend(
            [
                RecommendationItem(
                    title="Correlate recent deployments and config changes",
                    description=f"Compare recent releases on {request.service} against the incident onset timestamp.",
                    category="CHANGE_MANAGEMENT",
                    priority="HIGH",
                ),
                RecommendationItem(
                    title="Trace failed requests end-to-end",
                    description="Use correlated trace IDs to isolate which microservice hop introduced the fault.",
                    category="OBSERVABILITY",
                    priority="MEDIUM",
                ),
            ]
        )

    summary = (
        f"{request.service} is experiencing service degradation "
        f"(error rate {error_rate:.1f}%, avg latency {latency:.0f} ms). "
        f"Primary hypothesis: {hypotheses[0].cause}."
    )

    return AnalyzeIncidentResponse(
        summary=summary,
        possible_root_causes=hypotheses,
        recommendations=recommendations,
        model_used="opspilot-deterministic-correlator-v1",
    )
