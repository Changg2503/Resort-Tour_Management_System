# Requirements Traceability Matrix (RTM)

**Document Code:** RTM-SWP391-HOS-02  
**Project:** PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)  
**Version:** 1.0  
**Date:** 2026-09-16  

---

## 1. Document References

| Doc Code | Document Name | Location |
|---|---|---|
| SWP391-HOS-02 | Software Development Project Specification | `02-Requirement/SWP391-HOS-02.md` |
| UCS-SWP391-HOS-02 | Use Case Specification | `02-Requirement/UCS-SWP391-HOS-02.md` |
| BR-SWP391-HOS-02 | Business Rules Specification | `02-Requirement/BR-SWP391-HOS-02.md` |
| CD-SWP391-HOS-02 | Context Diagram | `02-Requirement/Context_Diagram.drawio` |
| UCD-SWP391-HOS-02 | Use Case Diagram | `02-Requirement/UseCase_Diagram.drawio` |

---

## 2. Forward Traceability Matrix (Requirements → Use Cases → Business Rules → Test Cases)

### Module 1: Auth, Profiles & Master Data (Student 1)

| Req ID | Requirement Description | Use Case | Business Rules | External API | Priority | Planned Test Cases |
|---|---|---|---|---|---|---|
| REQ-01 | Guest registration with email verification and secure login | UC01 | — | Email/SMS API | High | TC-01: Register with valid email → verify → login successfully |
| | | | | | | TC-02: Register with duplicate email → error message |
| | | | | | | TC-03: Login with wrong password → access denied |
| REQ-02 | Guest profile management with ID/Passport upload (explicit consent required) | UC02 | BR-14, BR-15 | — | Critical | TC-04: Upload passport with consent checkbox checked → success |
| | | | | | | TC-05: Upload passport without consent → blocked |
| | | | | | | TC-06: Verify passport data is encrypted in DB |
| REQ-03 | Admin manages staff accounts and role assignment | UC03 | — | — | High | TC-07: Admin creates staff account with role → success |
| | | | | | | TC-08: Non-admin attempts staff management → access denied |
| REQ-04 | Admin manages Room Categories, Menus, Tour Catalogs (CRUD + images) | UC04 | BR-19 | — | High | TC-09: Admin creates room category with image → success |
| | | | | | | TC-10: Admin updates menu item → reflected on guest view |
| | | | | | | TC-11: Admin deletes tour → removed from catalog |
| REQ-05 | Guest exercises Right to Deletion (data erasure after stay) | UC05 | BR-16 | — | Critical | TC-12: Guest requests data deletion after checkout → PII anonymized |
| | | | | | | TC-13: Guest requests deletion during active stay → blocked |
| | | | | | | TC-14: Verify transaction data retained after anonymization |

---

### Module 2: Room Reservation & Front Desk – CORE 1 (Student 2)

| Req ID | Requirement Description | Use Case | Business Rules | External API | Priority | Planned Test Cases |
|---|---|---|---|---|---|---|
| REQ-06 | Guest searches available rooms by date range, guest count, room type | UC06 | BR-01, BR-09 | — | High | TC-15: Search rooms with valid date range → available rooms shown |
| | | | | | | TC-16: Search with no availability → empty result with message |
| REQ-07 | Guest books a room and pays deposit securely | UC07 | BR-01, BR-03, BR-06, BR-09 | Payment Gateway | Critical | TC-17: Book room → pay deposit → booking confirmed |
| | | | | | | TC-18: Attempt to book already-booked room (same dates) → rejected |
| | | | | | | TC-19: Cancel booking > 48h before check-in → 100% refund |
| | | | | | | TC-20: Cancel booking ≤ 48h before check-in → no refund |
| | | | | | | TC-21: Payment failure → booking not confirmed |
| REQ-08 | Receptionist views daily dashboard of arrivals and departures | UC08 | BR-09 | — | High | TC-22: Dashboard shows today's expected arrivals correctly |
| | | | | | | TC-23: Dashboard shows today's expected departures correctly |
| REQ-09 | Receptionist performs Check-In (allocate physical room) and Check-Out | UC09 | BR-01, BR-04, BR-08, BR-09, BR-10 | — | Critical | TC-24: Check-in with all mandatory fields → room allocated, status = Occupied |
| | | | | | | TC-25: Check-in missing required field (e.g., Nationality) → blocked |
| | | | | | | TC-26: Check-out with unpaid food orders → blocked (BR-04) |
| | | | | | | TC-27: Check-out with all charges settled → room status = Vacant/Dirty |
| REQ-10 | Receptionist updates physical room statuses | UC10 | BR-08 | — | High | TC-28: Update room Vacant/Dirty → Vacant/Clean (after housekeeping) → success |
| | | | | | | TC-29: Invalid transition Occupied → Vacant/Clean → rejected |

---

### Module 3: Restaurant POS & Room Service – CORE 2 (Student 3)

| Req ID | Requirement Description | Use Case | Business Rules | External API | Priority | Planned Test Cases |
|---|---|---|---|---|---|---|
| REQ-11 | Checked-in Guest orders food delivered to their room | UC11 | BR-11, BR-12 | — | High | TC-30: Checked-in guest orders food → KOT created with status Pending |
| | | | | | | TC-31: Non-checked-in guest attempts room service → blocked (BR-12) |
| REQ-12 | Guest reserves a dining table for specific date, time, party size | UC12 | BR-02 | — | High | TC-32: Reserve table with no conflict → success |
| | | | | | | TC-33: Reserve table overlapping existing reservation → rejected (BR-02) |
| REQ-13 | F&B Staff views real-time food orders and updates status | UC13 | BR-11 | — | High | TC-34: Kitchen dashboard shows new order as Pending |
| | | | | | | TC-35: Staff updates Pending → Cooking → Delivered → status reflected |
| REQ-14 | F&B Staff charges restaurant meal to Guest's room bill | UC14 | BR-04, BR-05, BR-06 | — | High | TC-36: Charge to occupied room → linked in Guest_Folio |
| | | | | | | TC-37: Charge to non-occupied room → rejected |

---

### Module 4: Tour Booking & Feedback System (Student 4)

| Req ID | Requirement Description | Use Case | Business Rules | External API | Priority | Planned Test Cases |
|---|---|---|---|---|---|---|
| REQ-15 | Guest browses tours/activities with itineraries and weather forecasts | UC15 | BR-13 | Weather/Map API | High | TC-38: Tour listing shows safety warnings and insurance info |
| | | | | | | TC-39: Weather forecast displayed for outdoor tours |
| | | | | | | TC-40: Map displayed for tour location |
| REQ-16 | Guest books a tour for specific date with number of participants | UC16 | BR-04, BR-06, BR-13 | — | High | TC-41: Book tour with available slots → booking confirmed |
| | | | | | | TC-42: Book tour exceeding max capacity → rejected |
| REQ-17 | Tour Guide views the attendee manifest for assigned tours today | UC17 | — | — | Medium | TC-43: Tour Guide sees correct attendee list for today's tours |
| | | | | | | TC-44: Tour Guide cannot see other guides' manifests |
| REQ-18 | Guest submits 5-star rating and review after checkout or tour completion | UC18 | BR-20 | — | Medium | TC-45: Guest submits review after checkout → success |
| | | | | | | TC-46: Guest submits review before checkout → blocked (BR-20) |
| REQ-19 | Admin moderates guest reviews (Hide/Display) on public portal | UC19 | BR-21 | — | Medium | TC-47: Admin hides review → not visible on public portal |
| | | | | | | TC-48: Admin displays hidden review → visible again |

---

### Module 5: Consolidated Billing & Dashboards (Student 5 – Integrator)

| Req ID | Requirement Description | Use Case | Business Rules | External API | Priority | Planned Test Cases |
|---|---|---|---|---|---|---|
| REQ-20 | System generates Consolidated Invoice at Check-Out (Room + F&B + Tours) | UC20 | BR-04, BR-05, BR-06 | — | Critical | TC-49: Invoice = Room Cost + Food Orders + Tour Bookings − Deposit |
| | | | | | | TC-50: Invoice correctly aggregates charges from all modules |
| REQ-21 | Receptionist processes final payment (Cash/Credit) and marks as Paid | UC21 | BR-06, BR-07 | Payment Gateway | Critical | TC-51: Process cash payment → Invoice status = Paid |
| | | | | | | TC-52: Process credit payment via gateway → success |
| | | | | | | TC-53: Attempt checkout without payment → blocked |
| REQ-22 | Manager views Room Occupancy Rate dashboard (%) for current month | UC22 | BR-17, BR-18 | — | High | TC-54: Dashboard shows correct occupancy % for current month |
| | | | | | | TC-55: Occupancy data consistent with actual room bookings |
| REQ-23 | Manager views Revenue Dashboard (Rooms vs. F&B vs. Tours breakdown) | UC23 | BR-17 | — | High | TC-56: Revenue categorized per USALI standard |
| | | | | | | TC-57: Revenue totals match sum of individual transactions |
| REQ-24 | Manager exports monthly financial report to Excel/PDF | UC24 | BR-17, BR-18 | — | High | TC-58: Export to Excel → valid file downloaded |
| | | | | | | TC-59: Export to PDF → valid file downloaded |
| | | | | | | TC-60: Report data matches dashboard figures |

---

## 3. Backward Traceability Matrix (Test Cases → Requirements)

| Test Case ID | Requirement | Use Case | Module |
|---|---|---|---|
| TC-01 ~ TC-03 | REQ-01 | UC01 | M1 |
| TC-04 ~ TC-06 | REQ-02 | UC02 | M1 |
| TC-07 ~ TC-08 | REQ-03 | UC03 | M1 |
| TC-09 ~ TC-11 | REQ-04 | UC04 | M1 |
| TC-12 ~ TC-14 | REQ-05 | UC05 | M1 |
| TC-15 ~ TC-16 | REQ-06 | UC06 | M2 |
| TC-17 ~ TC-21 | REQ-07 | UC07 | M2 |
| TC-22 ~ TC-23 | REQ-08 | UC08 | M2 |
| TC-24 ~ TC-27 | REQ-09 | UC09 | M2 |
| TC-28 ~ TC-29 | REQ-10 | UC10 | M2 |
| TC-30 ~ TC-31 | REQ-11 | UC11 | M3 |
| TC-32 ~ TC-33 | REQ-12 | UC12 | M3 |
| TC-34 ~ TC-35 | REQ-13 | UC13 | M3 |
| TC-36 ~ TC-37 | REQ-14 | UC14 | M3 |
| TC-38 ~ TC-40 | REQ-15 | UC15 | M4 |
| TC-41 ~ TC-42 | REQ-16 | UC16 | M4 |
| TC-43 ~ TC-44 | REQ-17 | UC17 | M4 |
| TC-45 ~ TC-46 | REQ-18 | UC18 | M4 |
| TC-47 ~ TC-48 | REQ-19 | UC19 | M4 |
| TC-49 ~ TC-50 | REQ-20 | UC20 | M5 |
| TC-51 ~ TC-53 | REQ-21 | UC21 | M5 |
| TC-54 ~ TC-55 | REQ-22 | UC22 | M5 |
| TC-56 ~ TC-57 | REQ-23 | UC23 | M5 |
| TC-58 ~ TC-60 | REQ-24 | UC24 | M5 |

---

## 4. External API Traceability

| API | Function | Related Requirements | Related Use Cases |
|---|---|---|---|
| **Payment Gateway (Stripe / VNPay)** | Process deposits and final checkout payments | REQ-07, REQ-21 | UC07, UC21 |
| **Email/SMS Service (SendGrid / Twilio)** | Send booking confirmations, QR codes, digital invoices | REQ-01, REQ-07, REQ-20 | UC01, UC07, UC20 |
| **Weather / Map API (OpenWeather / Google Maps)** | Display weather forecasts and maps for tours | REQ-15 | UC15 |

---

## 5. Legal Compliance Traceability

| Legal Reference | Articles/Clauses | Related Business Rules | Related Requirements | Related Use Cases |
|---|---|---|---|---|
| **Decree 356/2025/ND-CP** (Personal Data Protection) | Art. 4 (Sensitive Data) | BR-14 | REQ-02 | UC02 |
| | Art. 5 (Right to Deletion) | BR-16 | REQ-05 | UC05 |
| | Art. 6 (Explicit Consent) | BR-15 | REQ-02 | UC02 |
| **Law on Residence 2020** & Circular 55/2021/TT-BCA | Temporary Residence Declaration | BR-10 | REQ-09 | UC09 |
| **Law on Tourism 2017** | Chapter VI – Tourism Service Providers | BR-13 | REQ-15, REQ-16 | UC15, UC16 |
| **TCVN 4391:2015** | 4-star / 5-star Resort Classification | BR-19 | REQ-04 | UC04 |

---

## 6. Coverage Summary

### Requirements Coverage

| Module | Total Requirements | Covered by UC | Covered by BR | Covered by TC | Coverage |
|---|---|---|---|---|---|
| M1 – Auth & Master Data | 5 (REQ-01 ~ REQ-05) | 5/5 | 4/5 | 14 TCs | ✅ 100% |
| M2 – Room & Front Desk | 5 (REQ-06 ~ REQ-10) | 5/5 | 5/5 | 15 TCs | ✅ 100% |
| M3 – Restaurant POS | 4 (REQ-11 ~ REQ-14) | 4/4 | 4/4 | 8 TCs | ✅ 100% |
| M4 – Tour & Feedback | 5 (REQ-15 ~ REQ-19) | 5/5 | 4/5 | 11 TCs | ✅ 100% |
| M5 – Billing & Dashboard | 5 (REQ-20 ~ REQ-24) | 5/5 | 5/5 | 12 TCs | ✅ 100% |
| **Total** | **24** | **24/24** | **22/24** | **60 TCs** | **✅ 100%** |

### Business Rules Coverage

| Priority | Count | Covered by Test Cases |
|---|---|---|
| Critical | 7 (BR-01, BR-02, BR-04, BR-10, BR-14, BR-15, BR-16) | ✅ All covered |
| High | 10 (BR-03, BR-05 ~ BR-09, BR-11 ~ BR-13, BR-17) | ✅ All covered |
| Medium | 4 (BR-18 ~ BR-21) | ✅ All covered |

---

## 7. Status Tracking

| Status | Definition |
|---|---|
| 🔴 Not Started | Requirement has not been implemented yet |
| 🟡 In Progress | Implementation is underway |
| 🟢 Completed | Implementation done, awaiting testing |
| ✅ Verified | Tested and verified successfully |

| Req ID | Design | Implementation | Testing | Status |
|---|---|---|---|---|
| REQ-01 ~ REQ-05 | 🔴 | 🔴 | 🔴 | Not Started |
| REQ-06 ~ REQ-10 | 🔴 | 🔴 | 🔴 | Not Started |
| REQ-11 ~ REQ-14 | 🔴 | 🔴 | 🔴 | Not Started |
| REQ-15 ~ REQ-19 | 🔴 | 🔴 | 🔴 | Not Started |
| REQ-20 ~ REQ-24 | 🔴 | 🔴 | 🔴 | Not Started |
