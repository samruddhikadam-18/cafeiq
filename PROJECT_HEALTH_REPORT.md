# CafeIQ — Project Health & Production Readiness Report

**Audit Date:** 2026-12-27  
**Project Path:** `D:\boostnet-donor\cafeiq`  
**Stack Audited:** Docker Compose (`postgres:16-alpine`, `redis:7-alpine`, Spring Boot 3.5.3 / Java 17 bytecode, Python 3.12 FastAPI, React 18 / Vite 6 / Nginx Alpine)

---

## 1. Executive Summary

CafeIQ runs end-to-end across all five Docker containers with real PostgreSQL persistence, live Redis guest sessions, real-time SSE streaming through Nginx, and live multi-agent AI/MCP tool calling.

**Production Readiness Verdict:** **Not yet ready for public production deployment (Demo / Staging Ready).**  
The core business workflows are working and verified, but **RBAC enforcement**, **staff login UI / logout / registration**, **AI role trust**, **webhook signature enforcement**, and **secret management** must be tightened before exposing the app to untrusted users.

---

## 2. Completed & Working Features (Verified Live)

| Area | Status | Evidence |
| :--- | :--- | :--- |
| **PostgreSQL 16.16** | Working (`healthy`) | `cafeiq-postgres-1` healthy; Flyway `V1__init.sql` applied (`version 1`, `success = t`); 18 tables; Hibernate `6.6.18.Final` `ddl-auto: validate` passed with 0 mismatches |
| **DB Persistence Across Restart** | Working | `docker compose restart postgres backend` preserved `visits` count (`5` before → `5` after); backend recovered to `UP` |
| **Redis 7.4.12** | Working (`healthy`) | `PONG`; live `SET`/`GET`/`DEL` passed; `prod` profile stores `cafeiq:guest_session:*` and `cafeiq:visit_sessions:*` keys on QR redemption |
| **Spring Boot Backend (`8081:8080`)** | Working (`healthy`) | `/actuator/health` reports `UP` (`db: UP PostgreSQL`, `redis: UP 7.4.12`). All **16 core GET endpoints** returned `200 OK` |
| **Error Handling Edge Cases** | Working | Missing visit → `404`; empty order items → `400`; negative qty / closed visit → `409`; double QR redemption → `409` |
| **RAM Self-Service Journey** | Working | Check-in → single-use QR token → Redis session → atomic table assignment → order → inventory reservation → payment/checkout → rating (`test_journeys.py` + `CafeIqApplicationTests`) |
| **SHAM Assisted Journey** | Working | Check-in → table assignment → waiter-assisted order → KOT queue → waiter auto-assignment → cash verification → assisted rating |
| **Real-Time SSE Events** | Working | `http://127.0.0.1:5173/api/events/stream` through Nginx (`proxy_buffering off`) streamed `connected`, `VisitCreated`, `TableAssigned`, `InventoryReserved`, `OrderConfirmed` |
| **Python FastAPI AI & MCP Service** | Working (`healthy`) | `GET /health` `UP`; `RecommendationAgent` called MCP `menu.search_items` live via frontend Nginx → backend → AI service and persisted 1 record in `agent_action_logs`; 4/4 agent evals passed |
| **React Frontend + Nginx** | Working | `npm run build` (`vite build` in `708ms`); `GET /` `HTTP 200` (`#root`); `/api/menu` proxy returned 10 items |
| **Staff Login (JWT Issuance)** | Working | `POST /api/auth/login` with valid demo credentials (`owner`) returned JWT + `OWNER` role |

---

## 3. Failed / Incomplete Checks & Remaining Bugs

1. **No Staff Registration or Logout Endpoints (Incomplete Auth)**
   - `POST /api/auth/register` and `POST /api/auth/logout` are not implemented.
   - Frontend has no staff login page/gate; clicking Reception, Waiter, Kitchen, Cashier, or Owner opens those portals directly without authenticating.
   - `POST /api/auth/login` with invalid credentials returns `400 Bad Request` instead of `401 Unauthorized` (because `AuthService` throws `IllegalArgumentException`, mapped to `400` by `GlobalExceptionHandler`).
2. **SSE Disconnect Error Log in Backend (Minor Bug)**
   - When an SSE client disconnects/times out (`curl --max-time 3`), `cafeiq-backend-1` logs:
     ```text
     WARN ... Failure in @ExceptionHandler GlobalExceptionHandler#handleGeneric(Exception)
     HttpMessageNotWritableException: No converter for [class java.util.ImmutableCollections$MapN] with preset Content-Type 'text/event-stream'
     ```
   - **Root cause:** `GlobalExceptionHandler.handleGeneric` tries to serialize a JSON `Map` onto an already-committed `text/event-stream` response.
3. **Host Port `8080` Conflict (Environment Note)**
   - Another Java process (`PID 8048`, returning `403` on `/actuator/health`) occupies host port `8080`. Compose was updated to `${BACKEND_PORT:-8080}:8080` and runs cleanly on `8081:8080` without touching that process.
4. **Harmless Startup Warnings in Logs**
   - Backend: `Using generated security password` warning from `UserDetailsServiceAutoConfiguration` (unused because auth is stateless JWT).
   - AI service: `WARNING: No supported WebSocket library detected` (harmless; CafeIQ uses SSE, not WebSockets).
   - Redis: `Warning: no config file specified, using the default config`.
5. **No Automated Frontend Unit/E2E Browser Tests**
   - Frontend build passes, and API/Nginx/SSE integration is verified, but there are no Vitest/React Testing Library or Playwright tests yet.
6. **Frontend Container Missing Docker Healthcheck**
   - `cafeiq-frontend-1` shows `Up` without `(healthy)` in `docker compose ps`.

---

## 4. Security Issues (Must Fix Before Production)

| Severity | Finding | Location |
| :--- | :--- | :--- |
| **CRITICAL** | **No RBAC / Authentication enforcement on `/api/**`.** `SecurityConfig.java` uses `.requestMatchers("/api/**", ...).permitAll()` and `.anyRequest().permitAll()`. Live check confirmed unauthenticated `GET /api/analytics/summary`, `GET /api/inventory`, and `GET /api/staff` all returned `200 OK`. | [SecurityConfig.java](file:///D:/boostnet-donor/cafeiq/backend/cafeiq-api/src/main/java/com/cafeiq/config/SecurityConfig.java#L68-L80) |
| **HIGH** | **AI endpoint trusts client-supplied `role`.** `AiProxyController` forwards the raw JSON body (`{"role": "OWNER"}`) to `ai-service` without deriving the role from the verified JWT/guest session. An unauthenticated user can spoof `OWNER` to query business analytics. | [AiProxyController.java](file:///D:/boostnet-donor/cafeiq/backend/cafeiq-api/src/main/java/com/cafeiq/controller/AiProxyController.java#L38-L54) |
| **HIGH** | **Hardcoded demo passwords seeded in `prod`.** `DataSeeder` unconditionally inserts 6 staff accounts with password `cafeiq123` whenever `users` is empty, including when `SPRING_PROFILES_ACTIVE=prod`. | [DataSeeder.java](file:///D:/boostnet-donor/cafeiq/backend/cafeiq-api/src/main/java/com/cafeiq/config/DataSeeder.java#L60-L73) |
| **HIGH** | **Weak default secrets in Compose / config.** `POSTGRES_PASSWORD`, `JWT_SECRET`, and `PAYMENT_WEBHOOK_SECRET` fall back to dev strings if no `.env` is provided. | [docker-compose.yml](file:///D:/boostnet-donor/cafeiq/docker-compose.yml#L7-L40), [application.yml](file:///D:/boostnet-donor/cafeiq/backend/cafeiq-api/src/main/resources/application.yml#L22-L31) |
| **MEDIUM** | **Payment webhook signature check is optional.** `PaymentService.verifyPayment` only validates HMAC-SHA256 when `gatewaySignature` is non-blank. Empty signatures bypass verification. | [PaymentService.java](file:///D:/boostnet-donor/cafeiq/backend/cafeiq-api/src/main/java/com/cafeiq/service/PaymentService.java) |
| **MEDIUM** | **No API rate limiting or HTTPS/TLS termination** in Nginx or Spring Boot. | [nginx.conf](file:///D:/boostnet-donor/cafeiq/frontend/nginx.conf) |
| **LOW** | **Guest cookie lacks `Secure` flag** (expected for local HTTP; must be enabled behind HTTPS in production). | [GuestSessionController.java](file:///D:/boostnet-donor/cafeiq/backend/cafeiq-api/src/main/java/com/cafeiq/controller/GuestSessionController.java) |
| **LOW** | `npm audit` reported `2` dependency vulnerabilities (`1 moderate, 1 high`) in `frontend` dev/build dependencies. | `frontend/package.json` |

---

## 5. Performance & Operational Issues

- **No connection pool / Redis config tuning**: Default HikariCP and Lettuce settings are used; no explicit Redis `appendonly yes` persistence or maxmemory policy.
- **Outbox polling at 750ms**: `EventService.publishPendingEvents()` polls PostgreSQL every 750ms; fine for single-instance demo, should use `FOR UPDATE SKIP LOCKED` or an event broker before scaling horizontally.
- **Unbounded list endpoints**: `GET /api/orders`, `GET /api/visits`, and `GET /api/payments` return full tables without pagination.
- **Menu images depend on external Unsplash URLs**: No local/object storage fallback if external internet is blocked.
- **No automated PostgreSQL backup script or Prometheus/Grafana stack running** (only config file exists at `infrastructure/monitoring/prometheus.yml`).

---

## 6. Production Deployment Readiness Checklist

- [x] Docker Compose multi-service orchestration working (5/5 containers up)
- [x] PostgreSQL 16 + Flyway `V1__init.sql` + Hibernate `validate` verified
- [x] Persistent volume (`cafeiq_pgdata`) verified across restarts
- [x] Redis 7 session store verified live
- [x] Nginx reverse proxy + unbuffered SSE verified
- [x] End-to-end RAM & SHAM journeys + live AI/MCP tool calling verified
- [ ] Enforce RBAC on `/api/**` + add staff login/logout UI in React
- [ ] Derive AI role strictly from authenticated server context (never client body)
- [ ] Restrict `DataSeeder` to `local`/`dev` profile (or require env-configured admin password in `prod`)
- [ ] Require mandatory secrets via `.env` (remove weak prod fallbacks) + enable HTTPS
- [ ] Enforce HMAC webhook verification on online payments
- [ ] Fix SSE disconnect exception handling in `GlobalExceptionHandler`
- [ ] Add pagination, Redis persistence config, and automated DB backups

---

## 7. Recommended Next Development Priorities

1. **P0 — Security & Auth Hardening**: Lock down `SecurityConfig` with real `hasRole(...)` rules per endpoint; add staff login/logout UI + `POST /api/auth/logout` (JWT blacklist/short TTL or token rotation) and `POST /api/auth/register` (Owner-only); fix invalid login to return `401`; derive AI `role` from server-side auth context.
2. **P0 — Prod Secrets & Seeding**: Gate `DataSeeder` with `@Profile("local")` (or create bootstrap owner from env vars in `prod`); fail startup in `prod` if `JWT_SECRET`, `POSTGRES_PASSWORD`, or `PAYMENT_WEBHOOK_SECRET` are unset/weak.
3. **P1 — Reliability Bug Fixes**: Ignore/short-circuit `text/event-stream` errors in `GlobalExceptionHandler`; enforce webhook HMAC verification on online payments; add a `healthcheck` for `frontend` in `docker-compose.yml`.
4. **P1 — Frontend & Test Coverage**: Add Playwright E2E browser tests covering the RAM QR flow, SHAM assisted flow, and staff login; add Vitest tests for key React components.
5. **P2 — Scale & Ops**: Add pagination on list APIs, configure `FOR UPDATE SKIP LOCKED` for outbox publishing, add automated `pg_dump` backup script, and wire Prometheus/Grafana monitoring.
