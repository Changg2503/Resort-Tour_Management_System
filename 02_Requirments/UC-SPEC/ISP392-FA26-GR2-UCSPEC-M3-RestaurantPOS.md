# UC-SPEC-M3: Module 3 — Restaurant POS & Room Service
**Document Code:** ISP392-FA26-GR2-UCSPEC-M3  
**Project:** PhucNguyen Resort & Tour Hub (SWP391-HOS-02)  
**Module Owner:** Student 3  
**Last Updated:** 2026-09-16  
**Status:** Baseline v1.0

> **Reference Standards:** KOT (Kitchen Order Ticket) Workflow, Charge-to-Room / Folio Integration Concept, TCVN 4391:2015 (24/7 Room Service requirement for 5-star)

---

## UC11 — Browse Menu & Place Room Service Order

| Field | Value |
|-------|-------|
| **Use Case ID** | UC11 |
| **Use Case Name** | Browse Restaurant Menu & Place Room Service Order |
| **Module** | Module 3: Restaurant POS & Room Service |
| **Actor(s)** | Guest (Primary), F&B Staff (Secondary — receives KOT) |
| **Priority** | 🔴 Critical |
| **Trigger** | Checked-in Guest navigates to `/room-service` from their guest portal |
| **Pre-condition** | Guest is authenticated AND `ROOM_BOOKING.status = CheckedIn`; Menu items exist (UC04) |
| **Post-condition (Success)** | `FOOD_ORDER` record created (`status = Pending`); KOT visible on kitchen dashboard |
| **Post-condition (Failure)** | Order not created; guest sees error |
| **Business Rules** | KOT Workflow: Order must immediately create a KOT record with `status = Pending`. Without status-tracking, the POS module is invalid (per project spec). |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Opens `/room-service`; sees menu categorized by type (Food / Drink) |
| 2 | System | Loads `MENU_ITEM` WHERE `is_available = true` |
| 3 | Guest | Browses items; adds items to cart (quantity, special instructions) |
| 4 | Guest | Clicks **View Cart** → reviews order summary with subtotal |
| 5 | Guest | Clicks **Place Order** |
| 6 | System | Validates: Guest is checked-in; items still available |
| 7 | System | Creates `FOOD_ORDER` record: `order_type = RoomService`, `status = Pending`, `charged_to_room = true` (by default) |
| 8 | System | Creates `ORDER_ITEM` records for each menu item |
| 9 | System | Pushes KOT notification to Kitchen Staff dashboard (WebSocket / polling) |
| 10 | Guest | Sees confirmation: "Order #XYZ placed! Est. delivery: 30 min" |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Item out of stock (is_available = false) | Step 6: Remove from cart; notify guest |
| A2 | Guest not checked-in | Step 6: Block; "Room service only available for checked-in guests" |
| A3 | Guest wants to dine in (not room service) | Guest uses UC12 instead |

### `include` / `extend` Relationships
- `<<include>>` → **UC-SYS-AUTH** (must be checked-in guest)
- `<<extend>>` → **UC13**: F&B Staff processes this order
- `<<extend>>` → **UC14**: Charges are pushed to room folio

---

## UC12 — Reserve Dining Table

| Field | Value |
|-------|-------|
| **Use Case ID** | UC12 |
| **Use Case Name** | Reserve a Dining Table |
| **Module** | Module 3 |
| **Actor(s)** | Guest (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | Guest navigates to `/restaurant/reserve` |
| **Pre-condition** | Guest is authenticated (check-in not required); Restaurant tables configured |
| **Post-condition (Success)** | `TABLE_RESERVATION` record created (`status = Confirmed`); confirmation email/SMS sent |
| **Business Rules** | BR1 (Concurrency): A specific table CANNOT be reserved by two guests for the same date+time slot. DB-level unique constraint on (`table_number`, `reservation_datetime`). |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Navigates to `/restaurant/reserve` |
| 2 | Guest | Selects `reservation_date`, `time_slot`, `party_size` |
| 3 | System | Queries available tables: `TABLE` WHERE `table_number NOT IN` (conflicting `TABLE_RESERVATION`) AND `capacity ≥ party_size` |
| 4 | System | Displays available table options |
| 5 | Guest | Selects a table; adds special requests (e.g., "Birthday decoration") |
| 6 | Guest | Clicks **Confirm Reservation** |
| 7 | System | BEGIN TRANSACTION — inserts `TABLE_RESERVATION` with UNIQUE constraint check |
| 8 | System | COMMIT; sends confirmation email via Email API |
| 9 | Guest | Sees confirmation page with reservation QR code |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | No tables available | Step 3: "All tables booked for this slot — choose another time" |
| A2 | Concurrent reservation (race condition) | Step 7: UNIQUE constraint fails → ROLLBACK; retry message |
| A3 | Cancellation | Guest can cancel up to 2 hours before via `/reservations/my` |

---

## UC13 — Manage KOT Order Status (Kitchen Dashboard)

| Field | Value |
|-------|-------|
| **Use Case ID** | UC13 |
| **Use Case Name** | View & Update Food Order Status (KOT Workflow) |
| **Module** | Module 3 |
| **Actor(s)** | F&B Staff (Primary) |
| **Priority** | 🔴 Critical |
| **Trigger** | F&B Staff opens `/kitchen/dashboard` or `/fnb/orders` |
| **Pre-condition** | F&B Staff authenticated with `role = FBStaff`; at least one `FOOD_ORDER` with `status = Pending` |
| **Post-condition (Success)** | Order status updated; Guest portal reflects real-time status change |
| **Business Rules** | KOT Workflow: Status MUST flow sequentially: `Pending → Cooking → Ready → Delivered`. Cannot skip stages. |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | F&B Staff | Opens Kitchen Dashboard `/kitchen/dashboard` |
| 2 | System | Displays all `FOOD_ORDER` sorted by `created_at` ASC; grouped by status |
| 3 | F&B Staff | Sees new `Pending` order notification (real-time via WebSocket) |
| 4 | F&B Staff | Clicks **Accept Order** → status updates to `Cooking` |
| 5 | System | Records `cooking_started_at = NOW()` |
| 6 | F&B Staff | Food prepared; clicks **Ready for Delivery** |
| 7 | System | Status → `Ready`; notifies room service staff |
| 8 | F&B Staff (Service) | Delivers food to room; clicks **Delivered** |
| 9 | System | Status → `Delivered`; records `delivered_at = NOW()` |
| 10 | System | Guest portal updates: "Your order has been delivered!" |

### Status Flow Diagram (Embedded)
```
[Pending] ──Accept──► [Cooking] ──Ready──► [Ready] ──Deliver──► [Delivered]
    │
    └──Cancel (before Cooking)──► [Cancelled]
```

### `include` / `extend` Relationships
- `<<extend>>` ← **UC11**: Triggered when guest places order
- `<<extend>>` → **UC14**: After Delivered, staff may charge to room

---

## UC14 — Charge Meal to Guest Room Folio

| Field | Value |
|-------|-------|
| **Use Case ID** | UC14 |
| **Use Case Name** | Attach F&B Cost to Guest Room Bill (Charge to Room) |
| **Module** | Module 3 |
| **Actor(s)** | F&B Staff (Primary), Billing Module (Secondary) |
| **Priority** | 🔴 Critical (Core integration point between Module 3 and Module 5) |
| **Trigger** | F&B Staff clicks **Charge to Room** on a `Delivered` food order |
| **Pre-condition** | `FOOD_ORDER.status = Delivered`; `ROOM_BOOKING.status = CheckedIn` with matching guest |
| **Post-condition (Success)** | `GUEST_FOLIO` record created linking `food_order_id` ↔ `room_booking_id`; `FOOD_ORDER.charged_to_room = true` |
| **Business Rules** | Folio Integration: The F&B charge is "pushed" to the PMS (Module 5), adding to the guest's running bill. This prevents the guest from checking out without settling F&B charges (BR2). |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | F&B Staff | On kitchen dashboard, selects `Delivered` order |
| 2 | F&B Staff | Clicks **Charge to Room** |
| 3 | System | Looks up guest's active `ROOM_BOOKING` via `guest_id` |
| 4 | System | Creates `GUEST_FOLIO` record: `charge_type = Food`, `amount = food_order.total_amount`, `booking_id = active_booking_id`, `food_order_id = order_id` |
| 5 | System | Sets `FOOD_ORDER.charged_to_room = true` |
| 6 | System | Updates guest's running bill total (visible in `/reception/folio/{bookingId}`) |
| 7 | F&B Staff | Sees "Charged successfully to Room {X}" |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Guest has already checked out | Step 3: Error — "Cannot charge to a closed booking" |
| A2 | Guest pays cash at restaurant | Staff marks `charged_to_room = false`; records payment separately |

### `include` / `extend` Relationships
- `<<include>>` → **UC13**: Order must be `Delivered` first
- `<<extend>>` → **UC20**: Folio charges aggregated into Consolidated Invoice at checkout
- This UC is the **integration bridge** between Module 3 (F&B) and Module 5 (Billing)
