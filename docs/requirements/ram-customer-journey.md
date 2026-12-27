# RAM Family — Self-Service Customer Journey (With Smartphone)

1. **Check-in**: RAM arrives at reception and gives his phone number (`+91-9876543210`).
2. **Visit & QR**: Receptionist creates a visit (`VIS-...`) and generates a short-lived, single-use QR onboarding token.
3. **QR Redemption**: RAM scans the QR code on his smartphone -> opens CafeIQ Customer App with an authenticated guest session cookie (stored in Redis).
4. **Table Selection**: RAM views available tables and selects a vacant table (e.g., `T2`), atomically marking it `OCCUPIED`.
5. **AI/Menu Ordering**: RAM browses the digital menu or uses the AI Recommendation Agent (e.g., *"I have ₹300, suggest something spicy and a cold drink"* or *Surprise Me*). He places Order #1 (`CUSTOMER_SELF_SERVICE`).
6. **Inventory Reservation**: Backend checks recipe ingredients, atomically reserves stock, confirms order, and creates a Kitchen Order Ticket (KOT).
7. **Live Tracking**: RAM watches real-time order status transitions (`CONFIRMED -> PREPARING -> READY -> SERVED`) via SSE/WebSocket.
8. **Additional Order**: Later, a waiter adds water/extra items to RAM's same active Visit ID (`WAITER_ASSISTED`).
9. **Payment**: RAM pays the consolidated bill online (sandbox gateway with verification) or offline.
10. **Feedback & Checkout**: RAM rates his visit (1–5 stars + comment), downloads his receipt, guest session is invalidated, and table moves to `CLEANING` until staff release it back to `AVAILABLE`.
