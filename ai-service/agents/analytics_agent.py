"""Analytics Agent — grounded owner business intelligence & natural-language queries."""

from __future__ import annotations

import time
from typing import Any, Dict, List
from mcp.tools import CafeIqMcpTools


async def run_analytics_agent(
    tools: CafeIqMcpTools,
    message: str,
) -> Dict[str, Any]:
    start = time.time()
    msg_low = message.lower()
    tool_calls: List[str] = ["analytics.get_summary"]
    summary = await tools.analytics_get_summary()

    popular = summary.get("popularItems", [])
    low_stock = summary.get("lowStockItems", [])
    sentiment = summary.get("sentiment", {})

    if "stock" in msg_low or "inventory" in msg_low:
        tool_calls.append("inventory.get_low_stock")
        if low_stock:
            names = ", ".join(
                f"{i['name']} ({i.get('availableQuantity', i.get('stockQuantity'))} {i['unit']})"
                for i in low_stock
            )
            reply = f"Low-stock alert for {len(low_stock)} ingredient(s): {names}. Recommend immediate reorder."
        else:
            reply = "All ingredients are comfortably above their low-stock thresholds."
    elif "popular" in msg_low or "most" in msg_low or "best" in msg_low or "top" in msg_low:
        if popular:
            top = ", ".join(f"{p['name']} ({p['quantitySold']} sold, ₹{p['revenue']})" for p in popular[:3])
            reply = f"Top selling items today: {top}."
        else:
            reply = "No completed item sales recorded yet."
    elif "feedback" in msg_low or "rating" in msg_low or "sentiment" in msg_low:
        reply = (
            f"Average customer rating: {summary.get('averageRating', 0)}/5 across {summary.get('feedbackCount', 0)} reviews. "
            f"Sentiment — Positive: {sentiment.get('POSITIVE', 0)}, Neutral: {sentiment.get('NEUTRAL', 0)}, "
            f"Negative: {sentiment.get('NEGATIVE', 0)}."
        )
    else:
        top_name = popular[0]["name"] if popular else "N/A"
        reply = (
            f"Business Summary: Paid Revenue ₹{summary.get('totalRevenue', 0)} | "
            f"Gross Orders ₹{summary.get('grossOrderValue', 0)} ({summary.get('totalOrders', 0)} orders). "
            f"Top Seller: {top_name}. Avg Prep Time: {summary.get('avgPrepTimeMinutes', 0)} min. "
            f"Avg Rating: {summary.get('averageRating', 0)}/5. Low-stock alerts: {len(low_stock)}."
        )

    latency = int((time.time() - start) * 1000)
    await tools.log_action(
        "AnalyticsAgent",
        ",".join(tool_calls),
        None,
        {"message": message},
        "SUCCESS",
        reply,
        latency,
    )
    return {
        "agent": "AnalyticsAgent",
        "toolCalls": tool_calls,
        "items": [],
        "summary": summary,
        "message": reply,
    }
