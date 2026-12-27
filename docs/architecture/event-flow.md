# CafeIQ — Event & Queue Flow

## Transactional Outbox Events
1. `VisitCreated` — Reception checked in a guest family.
2. `TableAssigned` — Atomic table assignment succeeded.
3. `OrderConfirmed` — Order validated and persisted.
4. `InventoryReserved` — Ingredients reserved for the order.
5. `PreparationStarted` — Chef accepted KOT; ingredients consumed.
6. `OrderReady` — Kitchen finished order; ready for pickup.
7. `WaiterAssigned` — Least-busy available waiter assigned to deliver.
8. `OrderServed` — Waiter confirmed delivery to table.
9. `PaymentVerified` — Online webhook or cashier cash verification succeeded.
10. `VisitClosed` — Visit settled, guest session invalidated, table moved to `CLEANING`.
11. `LowStockAlert` — Ingredient dropped below reorder threshold.

## Delivery Pipeline
- Domain services persist an `OutboxEvent` row inside the **same DB transaction** as the entity update.
- `OutboxPublisher` polls `PENDING` events every second, marks them `PUBLISHED` (with retry count & backoff on failure), and pushes them to:
  - In-process SSE broadcaster (`/api/events/stream`)
  - WebSocket topic/clients (optional)
  - Event history log (`GET /api/events`)
- Clients reconnect automatically with exponential backoff and can fetch missed events using `?sinceId=`.
