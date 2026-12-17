import json
import logging
import os
import httpx
from app.analyzer.evidence_correlator import deduplicate_errors, deterministic_analyze
from app.prompts.rca_prompt import SYSTEM_PROMPT, build_user_prompt
from app.schemas.analysis import AnalyzeIncidentRequest, AnalyzeIncidentResponse

logger = logging.getLogger(__name__)


async def analyze_with_llm_or_fallback(request: AnalyzeIncidentRequest) -> AnalyzeIncidentResponse:
    api_key = os.getenv("OPENAI_API_KEY", "").strip()
    if not api_key:
        return deterministic_analyze(request)

    base_url = os.getenv("OPENAI_BASE_URL", "https://api.openai.com/v1").rstrip("/")
    model = os.getenv("OPENAI_MODEL", "gpt-4o-mini")
    deduped = deduplicate_errors(request.errors)

    payload = {
        "model": model,
        "temperature": 0.1,
        "response_format": {"type": "json_object"},
        "messages": [
            {"role": "system", "content": SYSTEM_PROMPT},
            {
                "role": "user",
                "content": build_user_prompt(
                    request.incident_id,
                    request.service,
                    request.title,
                    deduped,
                    request.related_traces,
                    request.metrics,
                ),
            },
        ],
    }

    try:
        async with httpx.AsyncClient(timeout=8.0) as client:
            resp = await client.post(
                f"{base_url}/chat/completions",
                headers={"Authorization": f"Bearer {api_key}"},
                json=payload,
            )
            resp.raise_for_status()
            content = resp.json()["choices"][0]["message"]["content"]
            parsed = json.loads(content)
            parsed["model_used"] = model
            return AnalyzeIncidentResponse.model_validate(parsed)
    except Exception as exc:
        # Resilient fallback: never fail incident investigation when external LLM is unavailable
        logger.warning(
            "LLM analysis failed for incident %s (%s); falling back to deterministic analyzer",
            request.incident_id,
            exc,
        )
        return deterministic_analyze(request)
