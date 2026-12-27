"""Standardized MCP-compatible tool wrappers calling the CafeIQ Spring Boot REST API."""

from __future__ import annotations

import os
import time
from typing import Any, Dict, List, Optional
import httpx

BACKEND_URL = os.getenv("BACKEND_API_URL", "http://localhost:8080")


class CafeIqMcpTools:
    """Controlled tool layer ensuring agents never access the database directly."""

    def __init__(self, backend_url: str = BACKEND_URL):
        self.backend_url = backend_url.rstrip("/")

    async def _get(self, path: str) -> Any:
        async with httpx.AsyncClient(timeout=8.0) as client:
            r = await client.get(f"{self.backend_url}{path}")
            r.raise_for_status()
            return r.json()

    async def _post(self, path: str, payload: Dict[str, Any]) -> Any:
        async with httpx.AsyncClient(timeout=8.0) as client:
            r = await client.post(f"{self.backend_url}{path}", json=payload)
            r.raise_for_status()
            return r.json()

    async def log_action(
        self,
        agent_name: str,
        tool_name: str,
        visit_id: Optional[int],
        arguments: Dict[str, Any],
        result_status: str,
        result_summary: str,
        latency_ms: int,
    ) -> None:
        try:
            await self._post(
                "/api/agent-logs",
                {
                    "agentName": agent_name,
                    "toolName": tool_name,
                    "visitId": visit_id,
                    "argumentsJson": str(arguments)[:1900],
                    "resultStatus": result_status,
                    "resultSummary": result_summary[:1900],
                    "latencyMs": latency_ms,
                },
            )
        except Exception:
            pass

    # Menu MCP Tools
    async def menu_search_items(self, query: str = "", max_price: Optional[float] = None) -> List[Dict[str, Any]]:
        items: List[Dict[str, Any]] = await self._get("/api/menu")
        q = query.strip().lower()
        filtered = []
        for item in items:
            if not item.get("available", False):
                continue
            if max_price is not None and float(item.get("price", 0)) > max_price:
                continue
            if q:
                haystack = f"{item.get('name','')} {item.get('description','')} {item.get('dietaryTags','')} {item.get('category','')}".lower()
                if q not in haystack:
                    continue
            filtered.append(item)
        return filtered

    # Inventory MCP Tools
    async def inventory_get_low_stock(self) -> List[Dict[str, Any]]:
        return await self._get("/api/inventory/low-stock")

    async def inventory_check_all(self) -> List[Dict[str, Any]]:
        return await self._get("/api/inventory")

    # Order MCP Tools
    async def orders_get_visit_orders(self, visit_id: int) -> List[Dict[str, Any]]:
        return await self._get(f"/api/visits/{visit_id}/orders")

    async def orders_create_order(self, visit_id: int, items: List[Dict[str, Any]], source: str = "AI_RECOMMENDED") -> Dict[str, Any]:
        return await self._post(
            "/api/orders",
            {
                "visitId": visit_id,
                "source": source,
                "items": items,
                "idempotencyKey": f"ai-{visit_id}-{int(time.time()*1000)}",
            },
        )

    # Kitchen MCP Read Tools
    async def kitchen_get_queue(self, active_only: bool = True) -> List[Dict[str, Any]]:
        return await self._get(f"/api/kitchen/queue?activeOnly={'true' if active_only else 'false'}")

    # Staff MCP Tools
    async def staff_get_available_waiters(self) -> List[Dict[str, Any]]:
        return await self._get("/api/staff/waiters/available")

    # Analytics MCP Read Tools
    async def analytics_get_summary(self) -> Dict[str, Any]:
        return await self._get("/api/analytics/summary")

    @staticmethod
    def tool_manifest() -> List[Dict[str, str]]:
        return [
            {"name": "menu.search_items", "scope": "CUSTOMER,STAFF,OWNER", "description": "Search available menu items with optional price filter"},
            {"name": "inventory.get_low_stock", "scope": "STAFF,OWNER", "description": "List ingredients below low-stock threshold"},
            {"name": "inventory.check_all", "scope": "STAFF,OWNER", "description": "Inspect live stock and reserved quantities"},
            {"name": "orders.get_visit_orders", "scope": "CUSTOMER_OWN_VISIT,STAFF,OWNER", "description": "Fetch orders for an authorized visit"},
            {"name": "orders.create_order", "scope": "CUSTOMER_OWN_VISIT,STAFF", "description": "Place a validated order with inventory reservation"},
            {"name": "kitchen.get_queue", "scope": "CUSTOMER_SAFE,STAFF,OWNER", "description": "Inspect active kitchen order tickets and prep status"},
            {"name": "staff.get_available_waiters", "scope": "STAFF,OWNER", "description": "Fetch available waiters ordered by workload"},
            {"name": "analytics.get_summary", "scope": "OWNER", "description": "Fetch aggregated sales, popular items, prep times, and sentiment"},
        ]
