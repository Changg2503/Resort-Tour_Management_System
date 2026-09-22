# UC-SPEC-M4: Module 4 — Tour Booking & Feedback System
**Document Code:** ISP392-FA26-GR2-UCSPEC-M4  
**Project:** PhucNguyen Resort & Tour Hub (SWP391-HOS-02)  
**Module Owner:** Student 4  
**Last Updated:** 2026-09-16  
**Status:** Baseline v1.0

> **Reference Standards:** Vietnam Law on Tourism 2017 (Chapter VI), Weather/Map API Integration (OpenWeather/Google Maps)

---

## UC15 — Browse Tours, View Itineraries & Weather/Map

| Field | Value |
|-------|-------|
| **Use Case ID** | UC15 |
| **Use Case Name** | Browse Tour/Activity Catalog with Weather & Map |
| **Module** | Module 4: Tour Booking & Feedback |
| **Actor(s)** | Guest (Primary), OpenWeather API (Secondary), Google Maps API (Secondary) |
| **Priority** | 🟡 High |
| **Trigger** | Guest navigates to `/tours` |
| **Pre-condition** | Admin has added tour data (UC04); Weather/Map APIs configured |
| **Post-condition (Success)** | Guest sees tour listings with live weather and interactive map |
| **Business Rules** | Law on Tourism 2017 Ch.VI: Tour pages MUST display `safety_warnings`, `insurance_included` status, and `refund_policy`. These are non-negotiable UI requirements. |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Navigates to `/tours` |
| 2 | System | Loads all `TOUR` records WHERE `is_active = true` |
| 3 | System | Calls `OpenWeather API` → fetches 7-day forecast for resort location |
| 4 | System | Displays tour cards: `image`, `name`, `price_per_person`, `duration`, `weather icon` |
| 5 | Guest | Clicks on a tour → sees Detail page |
| 6 | System | Renders full `itinerary`, `safety_warnings` ⚠, `insurance_included`, `refund_policy` |
| 7 | System | Embeds `Google Maps API` → shows tour route / meeting point |
| 8 | Guest | Sees **Book This Tour** button → continues to UC16 |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Weather API unavailable | Step 3: Show "Weather data unavailable" — tour still displayed |
| A2 | Maps API unavailable | Step 7: Show static map image fallback |
| A3 | No tours available | Step 2: "No tours available — check back soon" |

### `include` / `extend` Relationships
- `<<extend>>` → **UC16**: Guest may book from this page
- `<<extend>>` → **Weather API**: External call; graceful degradation required

---

## UC16 — Book Tour & Specify Participants

| Field | Value |
|-------|-------|
| **Use Case ID** | UC16 |
| **Use Case Name** | Book a Tour & Specify Number of Participants |
| **Module** | Module 4 |
| **Actor(s)** | Guest (Primary), Email/SMS API (Secondary) |
| **Priority** | 🔴 Critical |
| **Trigger** | Guest clicks **Book This Tour** on UC15 tour detail page |
| **Pre-condition** | Guest is authenticated; Tour has available capacity |
| **Post-condition (Success)** | `TOUR_BOOKING` created (`status = Confirmed`); QR ticket sent via email |
| **Business Rules** | Concurrency: `num_participants + existing_confirmed_bookings ≤ tour.max_participants`. Refund policy from `TOUR.refund_policy` applies. |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Guest | Views tour detail; clicks **Book This Tour** |
| 2 | Guest | Selects `tour_date` (from available dates); enters `num_participants` |
| 3 | System | Checks capacity: `SUM(num_participants WHERE tour_id = X AND tour_date = Y AND status IN (Pending, Confirmed)) + new_pax ≤ max_participants` |
| 4 | System | Calculates `total_amount = price_per_person × num_participants` |
| 5 | Guest | Reviews price; clicks **Confirm Booking** |
| 6 | System | Creates `TOUR_BOOKING` (`status = Confirmed`) |
| 7 | System | Links to `room_booking_id` if guest is checked-in (for folio integration) |
| 8 | System | Generates QR ticket (unique token for tour_booking_id) |
| 9 | System | Calls Email API → sends QR ticket + tour itinerary + safety notice |
| 10 | Guest | Sees confirmation page with QR code |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Tour full (capacity exceeded) | Step 3: "Tour full for this date — choose another date" |
| A2 | Guest not logged in | Step 1: Redirect to UC01 login; return to tour page |
| A3 | Guest cancels | Per `TOUR.refund_policy` — may or may not receive refund |

### `include` / `extend` Relationships
- `<<include>>` → **UC15**: Must view tour before booking
- `<<extend>>` → **UC17**: Tour Guide can view manifest of this booking
- `<<extend>>` → **UC20**: Tour cost added to Consolidated Invoice if checked-in guest

---

## UC17 — View Tour Manifest (Attendee List)

| Field | Value |
|-------|-------|
| **Use Case ID** | UC17 |
| **Use Case Name** | View Tour Manifest / Attendee List |
| **Module** | Module 4 |
| **Actor(s)** | Tour Guide (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | Tour Guide logs in and opens `/guide/tours/today` |
| **Pre-condition** | Tour Guide authenticated with `role = TourGuide`; assigned to tours |
| **Post-condition (Success)** | Guide sees list of confirmed participants for their assigned tours |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Tour Guide | Logs in; navigates to `/guide/tours/today` |
| 2 | System | Queries `TOUR` WHERE `guide_id = currentUser.id` AND `tour_date = TODAY` |
| 3 | System | For each tour, queries `TOUR_BOOKING` WHERE `status = Confirmed` |
| 4 | System | Renders manifest table: `guest_name`, `num_participants`, `special_requests`, `qr_ticket` |
| 5 | Tour Guide | Can mark individual attendees as "Present" upon QR scan |
| 6 | Tour Guide | Can view tomorrow's schedule via date navigator |

### `include` / `extend` Relationships
- `<<extend>>` ← **UC16**: Manifest populated from confirmed bookings

---

## UC18 — Submit Star Rating & Written Review

| Field | Value |
|-------|-------|
| **Use Case ID** | UC18 |
| **Use Case Name** | Submit 5-Star Rating & Written Review |
| **Module** | Module 4 |
| **Actor(s)** | Guest (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | After check-out OR after a tour is completed, system sends review invitation; Guest navigates to `/reviews/submit` |
| **Pre-condition** | Guest has completed a tour (`TOUR_BOOKING.status = Completed`) OR checked out (`ROOM_BOOKING.status = CheckedOut`) |
| **Post-condition (Success)** | `REVIEW` record created (`is_visible = false` pending moderation by UC19) |
| **Business Rules** | One review per booking/tour per guest. Review not publicly visible until Admin approves (UC19). |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | System | After checkout/tour completion, sends email "Share your experience!" |
| 2 | Guest | Clicks link → navigates to `/reviews/submit/{context}` |
| 3 | System | Validates: guest has completed booking/tour; not yet reviewed |
| 4 | Guest | Selects `rating` (1–5 stars); types `comment` |
| 5 | Guest | Clicks **Submit Review** |
| 6 | System | Creates `REVIEW` record: `is_visible = false`, `tour_id` or `booking_id` set |
| 7 | System | Notifies Admin for moderation (UC19) |
| 8 | Guest | Sees "Thank you! Your review is pending approval." |

### Alternative Flows

| ID | Condition | Steps |
|----|-----------|-------|
| A1 | Already reviewed | Step 3: "You have already reviewed this experience" |
| A2 | Review too short (<10 chars) | Step 5: Validation error |

### `include` / `extend` Relationships
- `<<extend>>` → **UC19**: All reviews go through admin moderation

---

## UC19 — Moderate Guest Reviews

| Field | Value |
|-------|-------|
| **Use Case ID** | UC19 |
| **Use Case Name** | Moderate Guest Reviews (Hide/Display) |
| **Module** | Module 4 |
| **Actor(s)** | Admin/Manager (Primary) |
| **Priority** | 🟡 High |
| **Trigger** | Admin navigates to `/admin/reviews`; notification received from UC18 |
| **Pre-condition** | Admin authenticated; pending reviews exist |
| **Post-condition (Success)** | Review `is_visible` updated; publicly visible or hidden from guest portal |

### Main Success Scenario

| Step | Actor | Action |
|------|-------|--------|
| 1 | Admin | Opens `/admin/reviews` |
| 2 | System | Displays all reviews grouped by status: **Pending** / **Approved** / **Hidden** |
| 3 | Admin | Reviews content: checks for inappropriate language, fake reviews |
| 4 | Admin | Clicks **Approve** → sets `is_visible = true` |
| 5 | System | Review appears on public tour/room detail pages |
| 6 | Admin (alt) | Clicks **Hide** → `is_visible = false` |
| 7 | System | Logs moderation action to `AUDIT_LOG` (who, what, when) |

### `include` / `extend` Relationships
- `<<extend>>` ← **UC18**: Reviews from guests pending here
- `<<include>>` → **UC-SYS-RBAC**: Must be Admin role
