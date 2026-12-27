"""Recommendation Agent — Budget Mode, dietary/spice filters, Surprise Me."""

from __future__ import annotations

import random
import re
import time
from typing import Any, Dict, List, Optional
from mcp.tools import CafeIqMcpTools


def _extract_budget(text: str, explicit_budget: Optional[float]) -> float:
    if explicit_budget is not None and explicit_budget > 0:
        return float(explicit_budget)
    match = re.search(r"(\d{2,4})", text)
    if match:
        val = float(match.group(1))
        if 40 <= val <= 5000:
            return val
    return 400.0


async def run_recommendation_agent(
    tools: CafeIqMcpTools,
    message: str,
    visit_id: Optional[int] = None,
    budget: Optional[float] = None,
    spicy: bool = False,
    vegan: bool = False,
    surprise: bool = False,
) -> Dict[str, Any]:
    start = time.time()
    msg_low = message.lower()
    target_budget = _extract_budget(msg_low, budget)
    want_spicy = spicy or any(k in msg_low for k in ("spicy", "hot", "fiery", "peri"))
    want_cold = any(k in msg_low for k in ("cold", "drink", "coffee", "cooler", "beverage"))
    want_vegan = vegan or "vegan" in msg_low
    want_surprise = surprise or "surprise" in msg_low

    available = await tools.menu_search_items()
    if want_vegan:
        available = [i for i in available if "vegan" in str(i.get("dietaryTags", "")).lower()]

    if want_surprise:
        random.shuffle(available)
    else:
        def score(item: Dict[str, Any]) -> int:
            s = 0
            tags = str(item.get("dietaryTags", "")).lower()
            if want_spicy and int(item.get("spicyLevel", 0)) >= 2:
                s += 5
            if want_cold and "cold" in tags:
                s += 4
            if "sandwich" in msg_low and "sandwich" in str(item.get("name", "")).lower():
                s += 3
            if "pasta" in msg_low and "pasta" in str(item.get("name", "")).lower():
                s += 3
            return s

        available.sort(key=score, reverse=True)

    picked: List[Dict[str, Any]] = []
    running_total = 0.0
    for item in available:
        price = float(item.get("price", 0))
        if running_total + price <= target_budget and len(picked) < 3:
            picked.append(item)
            running_total += price

    if not picked:
        reply = f"I couldn't find available items within ₹{target_budget:.0f}. Try increasing your budget slightly."
    else:
        names = " + ".join(f"{i['name']} (₹{i['price']})" for i in picked)
        label = "Surprise combo" if want_surprise else "Budget-friendly combo"
        reply = (
            f"{label} within ₹{target_budget:.0f}: {names}. "
            f"Estimated subtotal: ₹{running_total:.2f}. Add any item to your cart directly!"
        )

    latency = int((time.time() - start) * 1000)
    await tools.log_action(
        "RecommendationAgent",
        "menu.search_items",
        visit_id,
        {"budget": target_budget, "spicy": want_spicy, "vegan": want_vegan, "surprise": want_surprise},
        "SUCCESS",
        reply,
        latency,
    )
    return {
        "agent": "RecommendationAgent",
        "budget": target_budget,
        "total": round(running_total, 2),
        "toolCalls": ["menu.search_items"],
        "items": picked,
        "message": reply,
    }
