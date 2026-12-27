# SHAM Family — Staff-Assisted Customer Journey (Without Smartphone)

1. **Check-in**: SHAM arrives at reception without a smartphone and gives his phone number.
2. **Visit & Table Assignment**: Receptionist generates a unique Visit ID and assigns an available table immediately.
3. **Assisted Ordering**: Waiter approaches SHAM's table, takes their verbal order, enters the Visit ID in the Waiter Portal, and submits the order (`WAITER_ASSISTED`).
4. **Kitchen & Delivery**: Backend reserves recipe ingredients, routes the KOT to the Kitchen Portal, Chef prepares the order, and when marked `READY`, the system assigns an available waiter based on workload to deliver it.
5. **Additional Orders**: SHAM can request more items at any time; the waiter appends new orders to the same Visit ID.
6. **Offline Cash Payment**: At checkout, SHAM pays cash. Cashier opens the consolidated visit bill in the Cashier Portal and verifies the offline payment with audit logging.
7. **Assisted Feedback & Closure**: Waiter or cashier records SHAM's star rating and comments (`STAFF_ASSISTED`). Visit closes and table enters `CLEANING`.
