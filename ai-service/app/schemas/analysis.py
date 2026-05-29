from typing import Any, Dict, List, Optional
from pydantic import BaseModel, Field


class AnalyzeIncidentRequest(BaseModel):
    incident_id: str = Field(..., min_length=1)
    service: str = Field(..., min_length=1)
    title: Optional[str] = None
    errors: List[str] = Field(default_factory=list)
    related_traces: List[str] = Field(default_factory=list)
    metrics: Dict[str, Any] = Field(default_factory=dict)


class RootCauseHypothesis(BaseModel):
    cause: str
    confidence: float = Field(..., ge=0.0, le=1.0)
    evidence: List[str] = Field(default_factory=list)


class RecommendationItem(BaseModel):
    title: str
    description: str
    category: str = "INVESTIGATION"
    priority: str = "HIGH"


class AnalyzeIncidentResponse(BaseModel):
    summary: str
    possible_root_causes: List[RootCauseHypothesis]
    recommendations: List[RecommendationItem]
    model_used: str
    disclaimer: str = (
        "AI-generated hypotheses and recommendations must be verified by an engineer "
        "before applying production changes."
    )
