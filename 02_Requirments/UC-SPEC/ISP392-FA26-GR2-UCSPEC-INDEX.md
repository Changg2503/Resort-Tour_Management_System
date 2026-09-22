# Use Case Modeling Summary & Relationship Matrix
**Document Code:** ISP392-FA26-GR2-UCSPEC-INDEX  
**Project:** PhucNguyen Resort & Tour Hub (SWP391-HOS-02)  
**Version:** 1.0 | **Date:** 2026-09-16  
**Methodology:** Use Case Modeling (Alistair Cockburn — Goal-Level specification)

---

## 1. Document Index

| File | Document Code | Module | UCs Covered |
|------|--------------|--------|------------|
| [ISP392-FA26-GR2-UCSPEC-M1-Auth.md](./ISP392-FA26-GR2-UCSPEC-M1-Auth.md) | UCSPEC-M1 | Auth & Master Data | UC01–UC05 |
| [ISP392-FA26-GR2-UCSPEC-M2-RoomReservation.md](./ISP392-FA26-GR2-UCSPEC-M2-RoomReservation.md) | UCSPEC-M2 | Room Reservation | UC06–UC10 |
| [ISP392-FA26-GR2-UCSPEC-M3-RestaurantPOS.md](./ISP392-FA26-GR2-UCSPEC-M3-RestaurantPOS.md) | UCSPEC-M3 | Restaurant POS | UC11–UC14 |
| [ISP392-FA26-GR2-UCSPEC-M4-TourBooking.md](./ISP392-FA26-GR2-UCSPEC-M4-TourBooking.md) | UCSPEC-M4 | Tour Booking | UC15–UC19 |
| [ISP392-FA26-GR2-UCSPEC-M5-Billing.md](./ISP392-FA26-GR2-UCSPEC-M5-Billing.md) | UCSPEC-M5 | Billing & Dashboards | UC20–UC24 |

---

## 2. Complete Use Case Inventory

| UC ID | Use Case Name | Primary Actor | Module | Priority | AHLEI Stage |
|-------|--------------|---------------|--------|----------|-------------|
| UC01 | Register, Email Verify & Login | Guest | M1 | 🔴 Critical | Pre-Arrival |
| UC02 | Manage Profile & Upload ID/Passport | Guest | M1 | 🟡 High | Pre-Arrival |
| UC03 | Manage Staff Accounts & Roles | Admin | M1 | 🟡 High | — |
| UC04 | Manage Master Data (Rooms/Menu/Tours) | Admin | M1 | 🔴 Critical | — |
| UC05 | Right to Data Deletion (PDPA Art.5) | Guest | M1 | 🔴 Legal | Post-Departure |
| UC06 | Search Available Rooms | Guest | M2 | 🔴 Critical | Pre-Arrival |
| UC07 | Book Room & Pay Deposit | Guest | M2 | 🔴 Critical | Pre-Arrival |
| UC08 | Daily Arrivals/Departures Dashboard | Receptionist | M2 | 🟡 High | Arrival |
| UC09 | Check-In & Check-Out | Receptionist | M2 | 🔴 Critical | Arrival/Departure |
| UC10 | Update Room Physical Status | Receptionist | M2 | 🟡 High | Occupancy |
| UC11 | Browse Menu & Place Room Service Order | Guest | M3 | 🔴 Critical | Occupancy |
| UC12 | Reserve Dining Table | Guest | M3 | 🟡 High | Occupancy |
| UC13 | Manage KOT Order Status | F&B Staff | M3 | 🔴 Critical | Occupancy |
| UC14 | Charge Meal to Guest Room Folio | F&B Staff | M3 | 🔴 Critical | Occupancy |
| UC15 | Browse Tours & View Weather/Map | Guest | M4 | 🟡 High | Occupancy |
| UC16 | Book Tour & Set Participants | Guest | M4 | 🔴 Critical | Occupancy |
| UC17 | View Tour Manifest (Attendees) | Tour Guide | M4 | 🟡 High | Occupancy |
| UC18 | Submit 5-Star Rating & Review | Guest | M4 | 🟡 High | Post-Departure |
| UC19 | Moderate Guest Reviews | Admin | M4 | 🟡 High | — |
| UC20 | Generate Consolidated Invoice | Receptionist | M5 | 🔴 Critical | Departure |
| UC21 | Process Final Payment | Receptionist | M5 | 🔴 Critical | Departure |
| UC22 | View Occupancy Rate Dashboard | Manager | M5 | 🟡 High | — |
| UC23 | View Revenue Dashboard | Manager | M5 | 🟡 High | — |
| UC24 | Export Monthly Financial Report | Manager | M5 | 🟡 High | — |

---

## 3. Actor × Use Case Matrix

| Actor | UC01 | UC02 | UC03 | UC04 | UC05 | UC06 | UC07 | UC08 | UC09 | UC10 | UC11 | UC12 | UC13 | UC14 | UC15 | UC16 | UC17 | UC18 | UC19 | UC20 | UC21 | UC22 | UC23 | UC24 |
|-------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|------|
| **Guest** | ✅ | ✅ | | | ✅ | ✅ | ✅ | | | | ✅ | ✅ | | | ✅ | ✅ | | ✅ | | | | | | |
| **Receptionist** | | | | | | | | ✅ | ✅ | ✅ | | | | | | | | | | ✅ | ✅ | | | |
| **F&B Staff** | | | | | | | | | | | | | ✅ | ✅ | | | | | | | | | | |
| **Tour Guide** | | | | | | | | | | | | | | | | | ✅ | | | | | | | |
| **Admin/Manager** | | | ✅ | ✅ | | | | | | | | | | | | | | | ✅ | | | ✅ | ✅ | ✅ |
| **Payment API** | | | | | | | ✅ | | | | | | | | | | | | | | ✅ | | | |
| **Email/SMS API** | ✅ | | ✅ | | ✅ | | ✅ | | ✅ | | | ✅ | | | | ✅ | | ✅ | | | ✅ | | | |
| **Weather API** | | | | | | | | | | | | | | | ✅ | | | | | | | | | |
| **Maps API** | | | | | | | | | | | | | | | ✅ | | | | | | | | | |

---

## 4. Use Case Relationship Map (include / extend)

```
UC01 ──<<include>>──► UC-SYS-AUTH
UC01 ──<<extend>>──── UC05 (guest may request deletion after checkout)

UC06 ──<<extend>>───► UC07 (search leads to booking)
UC07 ──<<include>>──► UC-SYS-PAYMENT
UC07 ──<<include>>──► UC-SYS-NOTIFY
UC07 ──<<extend>>───► UC20 (booking is anchor for invoice)

UC09 ──<<include>>──► UC20 (checkout triggers invoice)
UC09 ──<<include>>──► UC21 (checkout triggers payment)
UC09 ──<<extend>>───► UC10 (room status updated)

UC11 ──<<extend>>───► UC13 (order placed → KOT created)
UC13 ──<<extend>>───► UC14 (delivered order → charge to room)
UC14 ──<<extend>>───► UC20 (folio charges → invoice)

UC15 ──<<extend>>───► UC16 (browse → book tour)
UC16 ──<<extend>>───► UC17 (booking → manifest)
UC16 ──<<extend>>───► UC20 (tour cost → invoice)

UC18 ──<<extend>>───► UC19 (review submitted → pending moderation)

UC20 ──<<extend>>───► UC21 (invoice → payment)
UC21 ──<<extend>>───► UC22 (payment → occupancy data)
UC21 ──<<extend>>───► UC23 (payment → revenue data)
UC23 ──<<extend>>───► UC24 (dashboard → export report)

UC03 ──<<include>>──► UC-SYS-RBAC
UC04 ──<<include>>──► UC-SYS-RBAC
UC19 ──<<include>>──► UC-SYS-RBAC
UC22 ──<<include>>──► UC-SYS-RBAC
```

---

## 5. Business Rules Impact Analysis

| Business Rule | ID | Affected UCs | Implementation Point |
|--------------|-----|-------------|---------------------|
| Double-Booking Prevention | BR1 | UC07, UC12 | DB Transaction + UNIQUE constraint + Pessimistic Lock |
| Consolidated Billing Constraint | BR2 | UC09, UC20 | Check before checkout — block if `GUEST_FOLIO` has unpaid items |
| 48h Cancellation Policy | BR3 | UC07 | `cancellation_deadline = check_in_date - 48h` stored at booking |
| PDPA Consent | BR-PDPA1 | UC01, UC02 | Consent checkbox + `consent_given` flag in DB |
| PDPA Right to Deletion | BR-PDPA2 | UC05 | Anonymize PII; retain transaction records |
| PDPA Sensitive Data Encrypt | BR-PDPA3 | UC02 | AES-256 encryption of `id_passport` |
| Temporary Residence Declaration | BR-CIRTM1 | UC09 | Collect + store guest ID fields; export for police |
| Tour Safety Warning Mandatory | BR-TOULAW1 | UC15, UC04 | `safety_warnings` field mandatory; always displayed |
| KOT Sequential Status | BR-KOT1 | UC13 | Status machine: Pending→Cooking→Ready→Delivered only |
| USALI Revenue Categorization | BR-USALI1 | UC20, UC23 | 3 revenue buckets: Room / F&B / Tours |

---

## 6. External System Integration Points

| External System | API | UCs Integrated | Fallback |
|----------------|-----|---------------|---------|
| Stripe / VNPay | Payment Gateway | UC07, UC21 | Cash fallback (UC21) |
| SendGrid / Twilio | Email/SMS | UC01, UC07, UC09, UC12, UC16, UC18, UC21 | Retry queue; log failure |
| OpenWeather | Weather REST API | UC15 | Show "Data unavailable" |
| Google Maps | Maps JS API | UC15 | Static image fallback |

---

## 7. AHLEI Guest Cycle Mapping

```
PRE-ARRIVAL          ARRIVAL              OCCUPANCY               DEPARTURE
──────────────────  ─────────────────── ─────────────────────  ──────────────────
UC01 Register        UC08 Dashboard       UC11 Room Service       UC20 Invoice
UC02 Profile         UC09 Check-In        UC12 Table Reserve      UC21 Payment
UC06 Search          UC10 Room Status     UC13 KOT Update         UC09 Check-Out
UC07 Book + Deposit                       UC14 Charge to Room     
                                          UC15 Browse Tours        POST-DEPARTURE:
                                          UC16 Book Tour           UC05 PDPA Delete
                                          UC17 Tour Manifest       UC18 Review
                                          UC19 Moderate Reviews
```
