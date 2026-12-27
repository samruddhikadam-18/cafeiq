# CafeIQ — Low-Level Design (LLD)

## State Machines

### Visit Lifecycle
`CHECKED_IN -> SEATED -> ACTIVE_ORDERING -> BILL_REQUESTED -> PAID -> CLOSED`

### Table States
`AVAILABLE -> OCCUPIED -> CLEANING -> AVAILABLE`
- Atomic assignment updates `status = AVAILABLE` -> `OCCUPIED` inside a transaction checking current state (and `@Version` optimistic lock).

### Order & Kitchen Ticket Lifecycle
`CONFIRMED -> PREPARING -> READY -> SERVED` (or `CANCELLED` from `CONFIRMED`)
- Waiter auto-assignment triggers when an order transitions to `READY`: chooses the available waiter with the fewest active delivery tasks.

### Payment States
`UNPAID -> PENDING -> PAID` (error/refund paths: `FAILED`, `REFUND_PENDING`, `REFUNDED`)

## Inventory Reservation & Consumption
1. For each `OrderItem(menuItemId, qty)`, load `RecipeItem(ingredientId, quantityRequired)`.
2. Aggregate total required quantity per `ingredientId`.
3. Lock ingredient rows (`PESSIMISTIC_WRITE` in Postgres / transactional lock in H2).
4. Verify `stockQuantity - reservedQuantity >= requiredQty` for every ingredient.
5. Increment `reservedQuantity` (and insert `StockReservation` rows) atomically.
6. On kitchen start (`PREPARING`), convert reservation to consumption (`stockQuantity -= qty`, `reservedQuantity -= qty`, mark reservation `CONSUMED`).
7. On order cancellation (`CANCELLED`), release reservation (`reservedQuantity -= qty`, mark reservation `RELEASED`).
8. If `stockQuantity <= lowStockThreshold`, publish `LowStockAlert` event.

## Guest Session Security
- `POST /api/visits/{visitId}/qr-token` creates a cryptographically random, single-use token expiring in 15 minutes.
- `POST /api/guest-sessions/redeem` validates the token (not expired, not redeemed), marks it redeemed, stores the session in Redis (or in-memory store in `local` profile), and sets an `HttpOnly; SameSite=Lax` cookie (`CAFEIQ_GUEST_SESSION`) while also returning the session token for SPA headers.
- Closing the visit invalidates all guest sessions linked to that `visitId`.

## MCP Authorization Rules
- Agents receive a caller context (`role`, `visitId`, `authToken`).
- Customer-scoped calls can only read/write orders belonging to the caller's own `visitId`.
- Owner-scoped analytics tools require `ROLE_OWNER` or `ROLE_MANAGER`.
- Every tool invocation logs `agentName`, `toolName`, `arguments`, `resultStatus`, `latencyMs`, and `timestamp` to `agent_action_logs`.
