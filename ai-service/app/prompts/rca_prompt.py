from typing import Any, Dict, List


SYSTEM_PROMPT = """You are OpsPilot AI, an enterprise SRE incident investigation assistant.
Given correlated errors, trace IDs, and service metrics, produce a strict JSON object with:
- summary: concise 1-2 sentence explanation of the incident
- possible_root_causes: list of {cause, confidence (0.0-1.0), evidence (list of strings)}
- recommendations: list of {title, description, category, priority (CRITICAL|HIGH|MEDIUM|LOW)}
Never suggest blind automated production database edits; always frame actions as verifiable engineer steps.
"""


def build_user_prompt(
    incident_id: str,
    service: str,
    title: str | None,
    deduped_errors: List[str],
    traces: List[str],
    metrics: Dict[str, Any],
) -> str:
    return (
        f"Incident ID: {incident_id}\n"
        f"Service: {service}\n"
        f"Title: {title or 'N/A'}\n"
        f"Deduplicated Errors:\n- " + ("\n- ".join(deduped_errors) if deduped_errors else "None") + "\n"
        f"Correlated Trace IDs: {', '.join(traces) if traces else 'None'}\n"
        f"Metrics: {metrics}\n"
        "Return strict JSON matching the schema."
    )
