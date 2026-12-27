"""CafeIQ Agentic AI & MCP FastAPI Service."""

from __future__ import annotations

from typing import Any, Dict, Optional
from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

from agents.orchestrator import orchestrate
from agents.recommendation_agent import run_recommendation_agent
from mcp.tools import CafeIqMcpTools

app = FastAPI(title="CafeIQ AI & MCP Service", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

tools = CafeIqMcpTools()


class ChatRequest(BaseModel):
    message: str
    role: str = "CUSTOMER"
    visitId: Optional[int] = None
    budget: Optional[float] = None
    spicy: bool = False
    vegan: bool = False
    surprise: bool = False


class RecommendRequest(BaseModel):
    message: str = ""
    visitId: Optional[int] = None
    budget: Optional[float] = 350.0
    spicy: bool = False
    vegan: bool = False
    surprise: bool = False


@app.get("/health")
async def health() -> Dict[str, str]:
    return {"status": "UP", "service": "cafeiq-ai-service"}


@app.get("/mcp/tools")
async def list_mcp_tools() -> Dict[str, Any]:
    return {"protocol": "MCP-1.0", "tools": tools.tool_manifest()}


@app.post("/ai/chat")
async def ai_chat(req: ChatRequest) -> Dict[str, Any]:
    return await orchestrate(
        tools,
        message=req.message,
        role=req.role,
        visit_id=req.visitId,
        budget=req.budget,
        spicy=req.spicy,
        vegan=req.vegan,
        surprise=req.surprise,
    )


@app.post("/ai/recommend")
async def ai_recommend(req: RecommendRequest) -> Dict[str, Any]:
    return await run_recommendation_agent(
        tools,
        message=req.message,
        visit_id=req.visitId,
        budget=req.budget,
        spicy=req.spicy,
        vegan=req.vegan,
        surprise=req.surprise,
    )
