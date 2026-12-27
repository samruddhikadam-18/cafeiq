# CafeIQ — Non-Functional Requirements

- **Security & Auth**: Staff endpoints protected with JWT / Spring Security RBAC (`ROLE_RECEPTIONIST`, `ROLE_WAITER`, `ROLE_CHEF`, `ROLE_CASHIER`, `ROLE_OWNER`). Guest endpoints require a valid session token issued from single-use QR redemption (HTTP-only cookie or `X-Guest-Session` header). Payment webhooks verified with HMAC-SHA256.
- **Data Integrity & Concurrency**: Optimistic locking / pessimistic row locking for atomic table assignment and ingredient inventory reservation. Idempotency keys prevent duplicate order creation and duplicate payment capture.
- **Reliability & Graceful Degradation**: Transactional outbox guarantees events are persisted atomically with business state. AI service falls back to deterministic recommendation/analytics logic when no external LLM API key is configured or the LLM provider times out.
- **Observability**: Structured logging, request correlation IDs, Spring Actuator `/actuator/health` & `/actuator/metrics`, FastAPI `/health`, agent action audit log table.
- **Performance Targets**: P95 API latency < 250ms for core CRUD/order operations; real-time event fan-out < 1s; supports concurrent check-ins and orders without double-allocation.
- **Portability**: Docker Compose runs PostgreSQL, Redis, Spring Boot API, Python AI/MCP service, and React frontend. Local dev profile supports embedded H2 (PostgreSQL mode) and in-memory session/event broker so the system runs even without Docker.
