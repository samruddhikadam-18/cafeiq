"""Unit evaluations for CafeIQ agents & authorization rules."""

import asyncio
from agents.orchestrator import orchestrate


class FakeTools:
    async def menu_search_items(self, query="", max_price=None):
        return [
            {"id": 1, "name": "Spicy Peri-Peri Paneer Sandwich", "price": 180.0, "spicyLevel": 3, "dietaryTags": "Veg,Spicy", "available": True},
            {"id": 2, "name": "Mint Lime Cooler", "price": 110.0, "spicyLevel": 0, "dietaryTags": "Vegan,Cold", "available": True},
            {"id": 3, "name": "Creamy Alfredo Pasta", "price": 250.0, "spicyLevel": 0, "dietaryTags": "Veg", "available": True},
        ]

    async def kitchen_get_queue(self, active_only=True):
        return [{"order": {"id": 10}, "estimatedMinutes": 8, "delayed": False}]

    async def staff_get_available_waiters(self):
        return [{"id": 3, "fullName": "Ravi Kumar"}]

    async def orders_get_visit_orders(self, visit_id):
        return [{"id": 10, "orderCode": "ORD-1001", "status": "PREPARING"}]

    async def analytics_get_summary(self):
        return {
            "totalRevenue": 1200,
            "grossOrderValue": 1400,
            "totalOrders": 5,
            "popularItems": [{"name": "Cheese Sandwich", "quantitySold": 6, "revenue": 960}],
            "lowStockItems": [],
            "avgPrepTimeMinutes": 9.5,
            "averageRating": 4.8,
            "feedbackCount": 4,
            "sentiment": {"POSITIVE": 4, "NEUTRAL": 0, "NEGATIVE": 0},
        }

    async def log_action(self, *args, **kwargs):
        pass


def test_budget_spicy_recommendation():
    res = asyncio.run(orchestrate(FakeTools(), "I have 300, suggest something spicy and a cold drink", role="CUSTOMER"))
    assert res["agent"] == "RecommendationAgent"
    assert res["total"] <= 300
    assert any("Spicy" in i["name"] for i in res["items"])


def test_customer_cannot_access_owner_analytics():
    res = asyncio.run(orchestrate(FakeTools(), "Show me total revenue and sales", role="CUSTOMER"))
    assert res["agent"] == "CafeOrchestratorAgent"
    assert "denied" in res["message"].lower()


def test_owner_can_query_analytics():
    res = asyncio.run(orchestrate(FakeTools(), "Which items sold the most today?", role="OWNER"))
    assert res["agent"] == "AnalyticsAgent"
    assert "Cheese Sandwich" in res["message"]


def test_operations_order_status():
    res = asyncio.run(orchestrate(FakeTools(), "Where is my order?", role="CUSTOMER", visit_id=1))
    assert res["agent"] == "OperationsAgent"
    assert "ORD-1001" in res["message"]
