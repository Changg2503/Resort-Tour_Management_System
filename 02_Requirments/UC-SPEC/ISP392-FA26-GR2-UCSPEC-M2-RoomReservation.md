# UC-SPEC-M2: Module 2 — Room Reservation & Front Desk
**Document Code:** ISP392-FA26-GR2-UCSPEC-M2  
**Project:** PhucNguyen Resort & Tour Hub (SWP391-HOS-02)  
**Module Owner:** Student 2  
**Last Updated:** 2026-09-16  
**Status:** Baseline v1.0

> **Reference Standards:** AHLEI Guest Cycle (Pre-arrival → Arrival → Occupancy → Departure), Law on Residence 2020, Circular 55/2021/TT-BCA

---

## UC06 — Search Available Rooms

| Field | Value |
|-------|-------|
| **Use Case ID** | UC06 |
| **Use Case Name** | Search Available Rooms |
| **Module** | Module 2: Room Reservation & Front Desk |
| **Actor(s)** | Guest (Primary) |
| **Priority** | 🔴 Critical |
| **AHLEI Stage** | Pre-Arrival |
| **Trigger** | Guest navigates to `/rooms/search` and submits search criteria |
| **Pre-condition** | Admin has completed UC04 (rooms exist in DB) |
| **Post-condition (Success)** | System displays list of available room categories matching criteria |
| **Post-condition (Failure)** | "No rooms available for selected dates" message shown |
| **Business Rules** | BR1 — Double-Booking Prevention: search must exclude rooms with overlapping active bookings using DB-level date range check (`check_in_date < :dateOut AND check_out_date > :dateIn`) |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Enters `check_in_date`, `check_out_date`, `num_guests`, `room_type` (optional) |
| 2 | System | Validates: check_in ≥ today; check_out > check_in; num_guests > 0 |
| 3 | System | Queries `ROOM_CATEGORY` joined with `ROOM` WHERE rooms not in active `ROOM_BOOKING` overlap |
| 4 | System | Applies filter: `capacity ≥ num_guests` |
| 5 | System | Displays result cards: `image`, `name`, `amenities`, `price_per_night`, `total_estimate` |
| 6 | Guest | Clicks **View Details** on a room category |
| 7 | System | Shows room detail page with photo gallery, description, available floor views |
| 8 | Guest | Clicks **Book Now** → continues to UC07 |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | No rooms available | Step 3: Show "No rooms available — Try different dates or type" |
| A2 | Guest not logged in | Step 8: Redirect to Login (UC01), then return to booking |
| A3 | Date range > 30 days | Step 2: Warn "Long stay — contact front desk directly" |

### `include` / `extend` Relationships
- `<<extend>>` → **UC07**: Guest proceeds to booking after search
- `<<include>>` → **DB-LOCK**: Optimistic concurrency check on room availability

---

## UC07 — Book Room & Pay Deposit

| Field | Value |
|-------|-------|
| **Use Case ID** | UC07 |
| **Use Case Name** | Book Room & Pay Deposit |
| **Module** | Module 2 |
| **Actor(s)** | Guest (Primary), Payment Gateway API — Stripe/VNPay (Secondary), Email/SMS API (Secondary) |
| **Priority** | 🔴 Critical |
| **AHLEI Stage** | Pre-Arrival |
| **Trigger** | Guest clicks **Book Now** from UC06 result page |
| **Pre-condition** | UC06 completed; room category available; Guest is authenticated |
| **Post-condition (Success)** | `ROOM_BOOKING` record created (`status = Confirmed`); deposit charged; confirmation email sent |
| **Post-condition (Failure)** | Booking not created; no charge made |
| **Business Rules** | BR1: Double-booking prevention via DB transaction lock. BR3: `cancellation_deadline = check_in_date - 48 hours` stored at booking creation. |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Confirms booking details (dates, guests, room category) |
| 2 | Guest | Enters special requests (optional) |
| 3 | System | Reserves room slot with **pessimistic lock** (BEGIN TRANSACTION) |
| 4 | System | Calculates `total_room_cost = price_per_night × num_nights`; `deposit = 30% of total` |
| 5 | Guest | Reviews total and clicks **Proceed to Payment** |
| 6 | System | Redirects to Payment Gateway (Stripe Checkout / VNPay) |
| 7 | Payment API | Processes deposit charge |
| 8 | Payment API | Returns `payment_intent_id`, `status = succeeded` |
| 9 | System | Creates `ROOM_BOOKING` record (`status = Confirmed`; `deposit_amount` stored) |
| 10 | System | Sets `cancellation_deadline = check_in_date - 48h` |
| 11 | System | Calls Email API → sends booking confirmation email with booking reference |
| 12 | System | COMMIT transaction |
| 13 | Guest | Sees `/booking/confirmation/{bookingId}` page |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Payment failed | Step 8: ROLLBACK; show "Payment failed — try again" |
| A2 | Room taken during payment (race condition) | Step 3: Lock fails → ROLLBACK; "Room just booked — choose another" |
| A3 | Guest cancels before payment | Step 5: ROLLBACK; return to search |

### Exception Flows

| ID | Condition | System Response |
|----|-----------|----------------|
| E1 | Payment API timeout | Retry up to 3×; if all fail: ROLLBACK + notify admin |
| E2 | Email API failure | Continue booking (log error); schedule retry email |

### `include` / `extend` Relationships
- `<<include>>` → **UC06**: Search must precede booking
- `<<include>>` → **Payment Gateway API**: External system call
- `<<extend>>` ← **UC20**: Booking is the anchor for consolidated invoice
- `<<extend>>` → **Cancellation UC (implicit)**: BR3 triggered if guest cancels

---

## UC08 — Daily Arrivals & Departures Dashboard

| Field | Value |
|-------|-------|
| **Use Case ID** | UC08 |
| **Use Case Name** | View Daily Arrivals/Departures Dashboard |
| **Module** | Module 2 |
| **Actor(s)** | Receptionist (Primary) |
| **Priority** | 🟡 High |
| **AHLEI Stage** | Arrival |
| **Trigger** | Receptionist logs in and navigates to `/reception/dashboard` |
| **Pre-condition** | Receptionist is authenticated with `role = Receptionist`; bookings exist |
| **Post-condition (Success)** | Dashboard displays today's arrivals, current occupancy, and departures |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Receptionist | Logs in; navigates to `/reception/dashboard` |
| 2 | System | Queries `ROOM_BOOKING` WHERE `check_in_date = TODAY` (Arrivals) |
| 3 | System | Queries `ROOM_BOOKING` WHERE `check_out_date = TODAY` (Departures) |
| 4 | System | Queries `ROOM` WHERE `status = Occupied` (Current occupancy) |
| 5 | System | Renders dashboard with 3 panels: **Today's Arrivals** | **Today's Departures** | **Occupancy Summary** |
| 6 | Receptionist | Clicks on any booking → sees guest details and actions (Check-In / Check-Out button) |
| 7 | System | Refreshes dashboard every 60 seconds (polling / WebSocket) |

### `include` / `extend` Relationships
- `<<extend>>` → **UC09**: Clicking Check-In/Check-Out button triggers UC09

---

## UC09 — Check-In & Check-Out

| Field | Value |
|-------|-------|
| **Use Case ID** | UC09 |
| **Use Case Name** | Perform Check-In / Check-Out |
| **Module** | Module 2 |
| **Actor(s)** | Receptionist (Primary), Guest (Secondary) |
| **Priority** | 🔴 Critical |
| **AHLEI Stage** | Arrival (Check-In) / Departure (Check-Out) |
| **Trigger — Check-In** | Receptionist selects a booking from UC08 dashboard and clicks **Check-In** |
| **Trigger — Check-Out** | Receptionist selects a checked-in booking and clicks **Check-Out** |
| **Pre-condition — Check-In** | Booking `status = Confirmed`; `check_in_date = TODAY`; Guest physically present with ID |
| **Pre-condition — Check-Out** | Booking `status = CheckedIn`; All charges paid (BR2) |
| **Post-condition — Check-In Success** | `ROOM_BOOKING.status = CheckedIn`; `actual_checkin_time` set; `ROOM.status = Occupied` |
| **Post-condition — Check-Out Success** | `ROOM_BOOKING.status = CheckedOut`; `ROOM.status = Vacant/Dirty`; Consolidated Invoice generated |
| **Business Rules** | Circular 55/2021/TT-BCA: Must collect Full Name, DOB, ID/Passport No., Nationality at check-in. BR2: Check-Out blocked if unpaid food orders or tour bookings. |

### Check-In Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Receptionist | Opens booking from UC08 dashboard; clicks **Check-In** |
| 2 | System | Displays guest information form with pre-filled data from UC02 |
| 3 | Receptionist | Verifies physical ID against `id_passport_encrypted`; confirms identity |
| 4 | Receptionist | Confirms/updates: `full_name`, `date_of_birth`, `id_passport_number`, `nationality` |
| 5 | System | Saves declaration data to `TEMP_RESIDENCE_LOG` (Circular 55 compliance) |
| 6 | Receptionist | Assigns physical `room_number` from available rooms of the booked category |
| 7 | Receptionist | Clicks **Confirm Check-In** |
| 8 | System | Sets `ROOM_BOOKING.status = CheckedIn`, `actual_checkin_time = NOW()` |
| 9 | System | Sets `ROOM.status = Occupied` |
| 10 | System | Sends SMS/email to guest: "Welcome! Room {X}, Check-out: {date}" |

### Check-Out Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Receptionist | Selects booking; clicks **Check-Out** |
| 2 | System | **BR2 Check**: Queries all `FOOD_ORDER` and `TOUR_BOOKING` linked to `booking_id` WHERE `charged_to_room = true` AND `is_paid = false` |
| 3 | System | If unpaid charges exist → **BLOCK**: "Settle all charges before checkout" |
| 4 | System | If all clear → triggers **UC20** (Generate Consolidated Invoice) |
| 5 | Receptionist | Reviews invoice; guest confirms |
| 6 | Receptionist | Triggers **UC21** (Process Final Payment) |
| 7 | System | Sets `ROOM_BOOKING.status = CheckedOut`, `actual_checkout_time = NOW()` |
| 8 | System | Sets `ROOM.status = Vacant/Dirty` |
| 9 | System | Triggers Email API → sends digital invoice |

### Alternative Flows (Check-Out)

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Unpaid food orders (BR2) | Step 3: Block; list pending charges; require settlement |
| A2 | Guest requests late check-out | System records `late_checkout_fee`; adds to folio |
| A3 | Early check-out | `total_room_cost` recalculated per actual nights |

### `include` / `extend` Relationships
- `<<include>>` → **UC20**: Check-Out includes invoice generation
- `<<include>>` → **UC21**: Check-Out includes payment processing
- `<<extend>>` → **UC10**: Room status updated as side effect of check-in/out

---

## UC10 — Update Physical Room Status

| Field | Value |
|-------|-------|
| **Use Case ID** | UC10 |
| **Use Case Name** | Update Physical Room Status |
| **Module** | Module 2 |
| **Actor(s)** | Receptionist (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | Receptionist navigates to `/reception/rooms` housekeeping panel |
| **Pre-condition** | Receptionist is authenticated |
| **Post-condition (Success)** | `ROOM.status` updated; change logged to `ROOM_STATUS_LOG` |
| **Business Rules** | Room status machine (AHLEI): Vacant/Clean → Occupied → Vacant/Dirty → Needs Inspection → Vacant/Clean; or → Maintenance |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Receptionist | Opens room grid at `/reception/rooms` |
| 2 | System | Displays all rooms with current status color-coded |
| 3 | Receptionist | Selects a room; opens status dropdown |
| 4 | Receptionist | Changes status (e.g., Vacant/Dirty → Needs Inspection) |
| 5 | System | Validates transition is legal per state machine |
| 6 | System | Updates `ROOM.status`; logs change to `ROOM_STATUS_LOG` with `changed_by`, `timestamp` |
| 7 | System | Updates housekeeping dashboard in real-time |

### Valid Status Transitions

| From | To | Triggered By |
|------|----|-------------|
| Vacant/Clean | Occupied/Clean | UC09 Check-In |
| Occupied/Clean | Occupied/Dirty | Night Audit |
| Occupied/Dirty | Vacant/Dirty | UC09 Check-Out |
| Vacant/Dirty | Needs Inspection | Housekeeping clean complete |
| Needs Inspection | Vacant/Clean | Inspection pass |
| Any | Maintenance | Receptionist manual |
| Maintenance | Vacant/Dirty | Repair complete |

### `include` / `extend` Relationships
- `<<extend>>` ← **UC09**: Automatically triggered at check-in and check-out
