"""Cafe Orchestrator Agent — routes requests to specialist agents with role checks."""

from __future__ import annotations

from typing import Any, Dict, Optional
from agents.analytics_agent import run_analytics_agent
from agents.operations_agent import run_operations_agent
from agents.recommendation_agent import run_recommendation_agent
from mcp.tools import CafeIqMcpTools


async def orchestrate(
    tools: CafeIqMcpTools,
    message: str,
    role: str = "CUSTOMER",
    visit_id: Optional[int] = None,
    budget: Optional[float] = None,
    spicy: bool = False,
    vegan: bool = False,
    surprise: bool = False,
) -> Dict[str, Any]:
    msg_low = message.lower()
    role_upper = role.upper()

    is_analytics = role_upper == "OWNER" or any(
        k in msg_low for k in ("sold", "revenue", "sales", "analytics", "popular", "low stock", "inventory", "sentiment")
    )
    is_operations = any(
        k in msg_low for k in ("delay", "status", "where is", "my order", "kitchen", "waiter", "eta", "queue")
    )

    if is_analytics:
        if role_upper not in ("OWNER", "MANAGER", "ADMIN"):
            return {
                "agent": "CafeOrchestratorAgent",
                "toolCalls": [],
                "items": [],
                "message": "Authorization denied: Business analytics tools are restricted to the Owner role.",
            }
        return await run_analytics_agent(tools, message)

    if is_operations:
        return await run_operations_agent(tools, message, visit_id=visit_id)

    return await run_recommendation_agent(
        tools,
        message,
        visit_id=visit_id,
        budget=budget,
        spicy=spicy,
        vegan=vegan,
        surprise=surprise,
    )
