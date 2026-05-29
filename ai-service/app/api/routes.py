from fastapi import APIRouter
from app.schemas.analysis import AnalyzeIncidentRequest, AnalyzeIncidentResponse
from app.services.llm_client import analyze_with_llm_or_fallback

router = APIRouter()


@router.get("/health")
async def health() -> dict[str, str]:
    return {"status": "UP", "service": "opspilot-ai-service"}


@router.post("/api/v1/analyze", response_model=AnalyzeIncidentResponse)
async def analyze_incident(request: AnalyzeIncidentRequest) -> AnalyzeIncidentResponse:
    return await analyze_with_llm_or_fallback(request)
