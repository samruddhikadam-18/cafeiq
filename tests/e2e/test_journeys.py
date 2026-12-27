"""End-to-end smoke test verifying RAM & SHAM journeys against a live CafeIQ API."""

import sys
import httpx

BASE = sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080"


def run():
    with httpx.Client(base_url=BASE, timeout=10.0) as client:
        assert client.get("/actuator/health").status_code == 200
        menu = client.get("/api/menu").json()
        assert len(menu) >= 5
        sandwich = next(m for m in menu if "Cheese Sandwich" in m["name"])

        # RAM self-service check-in + QR redeem
        ram = client.post("/api/visits", json={
            "guestName": "RAM Family E2E",
            "phoneNumber": "+91-9876543210",
            "partySize": 4,
            "journeyType": "SELF_SERVICE",
        }).json()
        vid = ram["visit"]["id"]
        token = ram["qrToken"]["token"]
        sess = client.post("/api/guest-sessions/redeem", json={"token": token}).json()
        assert sess["sessionToken"].startswith("gs_")

        tables = client.get("/api/tables/available").json()
        client.post(f"/api/visits/{vid}/table", json={"tableId": tables[0]["id"]}).raise_for_status()

        order = client.post("/api/orders", json={
            "visitId": vid,
            "source": "CUSTOMER_SELF_SERVICE",
            "items": [{"menuItemId": sandwich["id"], "quantity": 1}],
            "idempotencyKey": f"e2e-ram-{vid}",
        }).json()
        assert order["status"] == "CONFIRMED"

        # SHAM assisted check-in + waiter order
        sham = client.post("/api/visits", json={
            "guestName": "SHAM Family E2E",
            "phoneNumber": "+91-9123456789",
            "partySize": 3,
            "journeyType": "ASSISTED",
            "tableId": tables[1]["id"],
        }).json()
        svid = sham["visit"]["id"]
        client.post("/api/orders", json={
            "visitId": svid,
            "source": "WAITER_ASSISTED",
            "items": [{"menuItemId": sandwich["id"], "quantity": 2}],
            "idempotencyKey": f"e2e-sham-{svid}",
        }).raise_for_status()

        # AI fallback / orchestration check
        ai = client.post("/api/ai/chat", json={
            "message": "I have 300, suggest something spicy",
            "role": "CUSTOMER",
            "visitId": vid,
        }).json()
        assert ai["agent"] in ("RecommendationAgent", "CafeOrchestratorAgent")
        print("E2E PASS: RAM & SHAM journeys + AI chat verified.")


if __name__ == "__main__":
    run()
