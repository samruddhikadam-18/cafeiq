# CafeIQ — AI-Powered Autonomous Cafe Management Platform

A complete end-to-end monorepo implementing the **CafeIQ** system architecture and Sprints 0–11 SRS requirements:

- **Two Unified Customer Journeys**:
  - **RAM Family (Self-Service)**: Check-in → Visit ID & single-use QR token → Guest session → Vacant table selection → AI Budget Mode / Surprise Me / Digital Menu → Atomic inventory reservation → Live SSE tracking → Online payment & checkout → Rating.
  - **SHAM Family (Staff-Assisted)**: Phone check-in → Table assignment → Waiter-assisted ordering → Kitchen KOT preparation → Workload-based waiter auto-assignment → Offline cash verification → Staff-assisted rating.
- **Multi-Agent AI Layer (`ai-service/`)**:
  - `CafeOrchestratorAgent`, `RecommendationAgent`, `OperationsAgent`, `AnalyticsAgent`.
  - Standardized **MCP tool layer** calling authorized Spring Boot REST APIs (no direct DB access).
  - Full action audit logging (`agent_action_logs`).
  - Built-in deterministic fallback in the Spring Boot proxy when the Python AI service is offline.
- **Core Backend (`backend/cafeiq-api/`)**:
  - Java 21 bytecode / Spring Boot 3.5 / Spring Data JPA / Spring Security (JWT + guest sessions) / Flyway / Actuator / OpenAPI.
  - Transactional outbox + SSE real-time event stream (`/api/events/stream`).
  - Supports **PostgreSQL + Redis** (`prod` profile via Docker Compose) AND zero-config **embedded H2 + in-memory session store** (`local` profile).
- **Frontend (`frontend/`)**:
  - Single cohesive React 18 + Vite app with role-based routes for Customer, Reception, Waiter, Kitchen, Cashier, and Owner.

## Repository Structure
```text
cafeiq/
├── docs/                  # Sprint 0 HLD, LLD, ERD, journeys, OpenAPI contract
├── backend/cafeiq-api/    # Spring Boot REST API & transactional core services
├── ai-service/            # FastAPI Multi-Agent AI Orchestrator & MCP tool layer
├── frontend/              # React + Vite UI for Customer, Staff & Owner portals
├── infrastructure/        # Prometheus monitoring config
├── tests/e2e/             # End-to-end RAM & SHAM journey smoke test
├── docker-compose.yml     # Full stack (Postgres, Redis, Backend, AI, Frontend)
└── .github/workflows/     # CI pipeline
```

## Quick Start (Local — No Docker Needed)
1. **Backend**:
   ```powershell
   cd backend/cafeiq-api
   .\gradlew.bat bootRun
   ```
   API runs on `http://localhost:8080` · Swagger UI: `http://localhost:8080/swagger-ui.html`
2. **AI Service (optional — backend has built-in fallback)**:
   ```powershell
   cd ai-service
   pip install -r requirements.txt
   uvicorn main:app --port 8000
   ```
3. **Frontend**:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
   Open `http://localhost:5173`.

## Demo Staff Accounts
Password for all demo accounts: `cafeiq123`
- `owner` (Owner), `reception` (Receptionist), `waiter1` / `waiter2` (Waiter), `chef` (Chef), `cashier` (Cashier)
