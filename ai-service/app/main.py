from fastapi import FastAPI
from app.api.routes import router

app = FastAPI(
    title="OpsPilot AI Analysis Service",
    description="Root Cause Analysis & Recommendation Engine for OpsPilot AI",
    version="1.0.0",
)
app.include_router(router)
