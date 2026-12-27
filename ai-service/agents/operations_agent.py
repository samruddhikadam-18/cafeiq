"""Operations Agent — order tracking, delay diagnosis, kitchen queue & waiter info."""

from __future__ import annotations

import time
from typing import Any, Dict, List, Optional
from mcp.tools import CafeIqMcpTools


async def run_operations_agent(
    tools: CafeIqMcpTools,
    message: str,
    visit_id: Optional[int] = None,
) -> Dict[str, Any]:
    start = time.time()
    tool_calls: List[str] = ["kitchen.get_queue"]
    queue = await tools.kitchen_get_queue(active_only=True)
    waiters = await tools.staff_get_available_waiters()
    tool_calls.append("staff.get_available_waiters")

    visit_orders: List[Dict[str, Any]] = []
    if visit_id is not None:
        try:
            visit_orders = await tools.orders_get_visit_orders(visit_id)
            tool_calls.append("orders.get_visit_orders")
        except Exception:
            pass

    if visit_orders:
        latest = visit_orders[-1]
        status = latest.get("status", "UNKNOWN")
        code = latest.get("orderCode", "")
        matching_ticket = next((t for t in queue if t.get("order", {}).get("id") == latest.get("id")), None)
        eta = matching_ticket.get("estimatedMinutes", 12) if matching_ticket else 0
        delayed = matching_ticket.get("delayed", False) if matching_ticket else False
        if delayed:
            reply = (
                f"Order {code} is currently {status} and flagged as slightly delayed in the kitchen. "
                f"{len(waiters)} waiter(s) are available on standby — I've logged a priority check note."
            )
        else:
            reply = (
                f"Order {code} is currently {status}. Active kitchen queue has {len(queue)} ticket(s). "
                + (f"Estimated remaining prep time: ~{eta} minutes." if eta else "Ready or already served!")
            )
    else:
        reply = (
            f"Live kitchen status: {len(queue)} active ticket(s) in queue, "
            f"{len(waiters)} waiter(s) available for delivery."
        )

    latency = int((time.time() - start) * 1000)
    await tools.log_action(
        "OperationsAgent",
        ",".join(tool_calls),
        visit_id,
        {"message": message},
        "SUCCESS",
        reply,
        latency,
    )
    return {
        "agent": "OperationsAgent",
        "toolCalls": tool_calls,
        "items": [],
        "message": reply,
    }
