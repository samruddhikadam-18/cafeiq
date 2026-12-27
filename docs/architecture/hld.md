# CafeIQ — High-Level Design (HLD)

```mermaid
flowchart TB
  subgraph UI["User Interfaces (React + Vite)"]
    Customer["Customer App (Self-Service)"]
    Staff["Staff Portal (Reception / Waiter / Kitchen / Cashier)"]
    Owner["Owner Dashboard (Menu / Inventory / Analytics)"]
  end

  subgraph AI["Multi-Agent AI Layer (Python / FastAPI / LangGraph)"]
    Orchestrator["Cafe Orchestrator Agent"]
    Rec["Recommendation Agent"]
    Ops["Operations Agent"]
    Ana["Analytics Agent"]
    MCP["MCP Server & Tool Layer"]
  end

  subgraph Core["Backend Services (Java Spring Boot)"]
    API["REST API + SSE/WebSocket"]
    Services["Visit · Table · Menu · Inventory · Order · Kitchen · Staff · Payment · Feedback · Analytics"]
    Outbox["Transactional Outbox Worker"]
  end

  subgraph Data["Data & Storage"]
    PG[("PostgreSQL (Operational DB)")]
    Redis[("Redis (Sessions, Cache, Queues)")]
    Files[("Local/Object Storage (Menu Images, Receipts)")]
  end

  Customer --> API
  Staff --> API
  Owner --> API
  Customer --> Orchestrator
  Owner --> Orchestrator
  Orchestrator --> Rec
  Orchestrator --> Ops
  Orchestrator --> Ana
  Rec --> MCP
  Ops --> MCP
  Ana --> MCP
  MCP --> API
  API --> Services
  Services --> PG
  Services --> Redis
  Services --> Files
  Services --> Outbox
  Outbox --> API
```

## Architectural Principles
- **Single Unified Workflow**: Both RAM (self-service) and SHAM (staff-assisted) share the same Visit, Table, Order, Inventory, Kitchen, Payment, and Feedback domain models.
- **No Direct DB Access by AI**: All AI agents invoke standardized MCP tools that call authorized Spring Boot REST endpoints.
- **Transactional Integrity**: Inventory reservation, table assignment, order creation, and payment verification execute inside ACID database transactions.
- **Real-Time First**: Domain events are written to the transactional outbox and broadcast to connected clients via Server-Sent Events (SSE) / WebSocket.
