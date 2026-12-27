# CafeIQ — Functional Requirements

## 1. Roles & Permissions
| Role | Primary Capabilities |
| :--- | :--- |
| **Customer (RAM - Self-Service)** | Redeem QR token, view/select vacant table, browse menu, use AI Budget Mode / Surprise Me / Chat, place orders, track live status, pay online or offline, submit rating/feedback, download receipt. |
| **Customer (SHAM - Assisted)** | Receive Visit ID & table at reception, share order with waiter, pay cash with staff verification, submit feedback with waiter assistance. |
| **Receptionist** | Check in guests by phone number, generate Visit ID + single-use QR token, view/assign vacant tables, manage waiting list, mark cleaned tables as available. |
| **Waiter** | View assigned tables & ready-for-pickup queue, place orders for SHAM and add-on orders for RAM, confirm order delivery, record staff-assisted customer feedback. |
| **Chef (Kitchen)** | View KOT queue, accept confirmed orders, transition `CONFIRMED -> PREPARING -> READY`, view prep durations and delayed alerts. |
| **Cashier** | View consolidated visit bills (subtotal + GST), verify offline cash payments, oversee online payment confirmations, close visits, issue receipts. |
| **Owner / Admin** | Manage menu categories/items/images/prices, ingredients/recipes/stock levels, low-stock alerts, staff roster, sales & operational analytics, feedback sentiment, AI Business Analytics Agent. |

## 2. Core Functional Modules
1. **Reception & Visit Management**: Phone check-in, unique Visit ID (`VIS-YYYYMMDD-XXXX`), short-lived single-use QR tokens, Redis-backed guest sessions with HTTP-only cookies, session invalidation on checkout.
2. **Table Management**: States `AVAILABLE -> OCCUPIED -> CLEANING -> AVAILABLE`, atomic table assignment preventing double-booking, waiting list queue.
3. **Menu, Ingredients & Recipes**: Categories, dietary tags (Veg/Non-Veg/Vegan/Spicy/Gluten-Free), allergens, ingredient units, recipe-to-ingredient mappings, dynamic dish availability calculation from stock.
4. **Ordering & Automated Inventory**: Multiple orders per visit, source tracking (`CUSTOMER_SELF_SERVICE`, `WAITER_ASSISTED`, `AI_RECOMMENDED`), idempotency keys, atomic ingredient reservation, stock deduction on confirmation, release on cancellation, low-stock threshold alerts.
5. **Kitchen & Waiter Coordination**: Automatic KOT creation on order confirmation, queue priority & delay detection, workload-based waiter assignment when orders reach `READY`, pickup & delivery confirmations.
6. **Real-Time Event & Notification Layer**: Transactional outbox pattern, WebSocket/STOMP or SSE push for live order status, kitchen queue, waiter pickups, and table changes.
7. **Billing, Payments & Checkout**: Consolidated visit bill, 5% GST calculation, online sandbox payment with webhook HMAC verification, offline cash payment requiring cashier verification, payment audit trail, receipt generation.
8. **Feedback & Ratings**: 1–5 star rating, comment, source (`CUSTOMER_APP` or `STAFF_ASSISTED`), sentiment classification (`POSITIVE`, `NEUTRAL`, `NEGATIVE`).
9. **Multi-Agent AI & MCP Tool Layer**:
   - **Cafe Orchestrator Agent**: Routes user intent, coordinates specialist agents, enforces visit/role authorization, logs actions.
   - **Recommendation Agent**: Budget Mode, dietary/mood filtering, Surprise Me, conversational cart building, deterministic fallback when LLM is unavailable.
   - **Operations Agent**: Delay diagnosis, kitchen queue status, unavailable-item alternatives, waiter escalation.
   - **Analytics Agent**: Sales summaries, popular items, low-stock insights, feedback sentiment, natural-language owner queries grounded in live API/DB data.
   - **MCP Server**: Standardized tools (`menu.*`, `inventory.*`, `orders.*`, `kitchen.*`, `staff.*`, `payments.*`, `analytics.*`).
