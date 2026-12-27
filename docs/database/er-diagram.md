# CafeIQ — Database ER Diagram

```mermaid
erDiagram
    USERS ||--o{ ORDERS : "waiter_places"
    USERS ||--o{ PAYMENTS : "cashier_verifies"
    VISITS ||--o{ QR_TOKENS : "issues"
    VISITS }o--|| CAFE_TABLES : "assigned_to"
    VISITS ||--o{ ORDERS : "contains"
    VISITS ||--o{ PAYMENTS : "settled_by"
    VISITS ||--o{ FEEDBACK : "receives"
    MENU_CATEGORIES ||--o{ MENU_ITEMS : "groups"
    MENU_ITEMS ||--o{ RECIPE_ITEMS : "requires"
    INGREDIENTS ||--o{ RECIPE_ITEMS : "used_in"
    ORDERS ||--o{ ORDER_ITEMS : "has"
    MENU_ITEMS ||--o{ ORDER_ITEMS : "ordered_as"
    ORDERS ||--|| KITCHEN_TICKETS : "generates"
    ORDERS ||--o{ STOCK_RESERVATIONS : "reserves"
    INGREDIENTS ||--o{ STOCK_RESERVATIONS : "allocated_from"
    USERS ||--o{ KITCHEN_TICKETS : "assigned_waiter"
    VISITS ||--o{ AGENT_ACTION_LOGS : "context"
    WAITING_LIST }o--|| VISITS : "optional"
```

## Key Tables
- `users`: Staff accounts (`RECEPTIONIST`, `WAITER`, `CHEF`, `CASHIER`, `OWNER`), availability flag, password hash.
- `cafe_tables`: Table code (`T1`–`T10`), capacity, zone, status (`AVAILABLE`, `OCCUPIED`, `CLEANING`), `@Version`.
- `visits`: Unique `visit_code`, guest name, phone number, party size, journey type (`SELF_SERVICE`, `ASSISTED`), status, table FK, timestamps.
- `qr_tokens`: Single-use onboarding tokens with expiration and redemption timestamp.
- `guest_sessions`: Active guest session metadata (mirrored in Redis for fast lookup).
- `menu_categories`, `menu_items`, `ingredients`, `recipe_items`: Catalog and recipe-driven stock tracking.
- `orders`, `order_items`, `stock_reservations`: Multi-order visits with idempotency keys and atomic reservations.
- `kitchen_tickets`: Prep queue state, assigned chef, assigned waiter, prep/ready/served timestamps, delay flag.
- `payments`: Online/cash payments, GST breakdown, idempotency key, webhook verification, cashier audit fields.
- `feedback`: Rating (1–5), comment, source (`CUSTOMER_APP`, `STAFF_ASSISTED`), sentiment.
- `outbox_events`: Transactional outbox for reliable event delivery.
- `agent_action_logs`: Full audit trail of multi-agent AI decisions and MCP tool calls.
