# Workflow Modeling - SWP391-HOS-02

**Project:** PhucNguyen Resort & Tour Hub  
**Source documents:** `SWP391-HOS-02.md`, `SWP391-HOS-02-UCS.md`  
**Modeling method:** IBM-style workflow chart in draw.io and UML activity diagram in PlantUML  
**Analysis level:** Requirement analysis - actors, system responsibilities, external systems, decisions, and business rules. No UI, database, or implementation design details.

## 1. Recommended Workflow Set

| No. | Workflow | Covered UC | Main Actors | Business Coverage |
|---|---|---|---|---|
| WF01 | Guest Onboarding & Data Privacy | UC01, UC02, UC05 | Guest, System, Email/SMS Service | Account registration, verification, profile, consent, sensitive document handling, deletion/anonymization. |
| WF02 | Room Reservation, Deposit, Check-in & Check-out | UC06, UC07, UC08, UC09, UC10 | Guest, Receptionist, System, Payment Gateway, Email/SMS Service | Guest cycle from pre-arrival to departure, double-booking prevention, deposit, physical room assignment, residence declaration. |
| WF03 | Restaurant POS, Room Service & Table Reservation | UC11, UC12, UC13, UC14, UC25 | Guest, F&B Staff, System | Room service ordering, KOT workflow, charge-to-room, dining table reservation and seating lifecycle. |
| WF04 | Tour Booking, Manifest & Feedback | UC15, UC16, UC17, UC18, UC19 | Guest, Tour Guide, Admin, System, Weather/Map API, Email/SMS Service | Tour browsing, weather/map, legal tour information, booking capacity, QR ticket, manifest, reviews. |
| WF05 | Consolidated Billing & Final Payment | UC20, UC21 | Receptionist, Guest, System, Payment Gateway, Email/SMS Service | Folio consolidation, invoice generation, final payment, digital invoice, checkout settlement. |
| WF06 | Night Audit, Dashboards & Monthly Report | UC22, UC23, UC24 | Manager, System | Night audit, occupancy dashboard, revenue dashboard, USALI revenue classification, monthly export. |

## 2. Model Files

- IBM-style workflow chart: [Workflow_Modeling_SWP391-HOS-02.drawio](Workflow_Modeling_SWP391-HOS-02.drawio)
- PlantUML activity diagrams: [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml)

All diagrams use a blue visual theme.

## 3. WF01 - Guest Onboarding & Data Privacy

**Goal:** Ensure a guest can register, verify identity/contact information, manage profile data, give explicit consent for sensitive documents, and request deletion/anonymization after all obligations are settled.

**Actors:** Guest, System, Email/SMS Service.

**Numbered activity steps:**

| Step | Actor | Activity |
|---|---|---|
| 1 | Guest | Selects Register. |
| 2 | Guest | Enters full name, email, password, and phone. |
| 3 | System | Validates email format, password strength, uniqueness, and registration consent. |
| 4 | System | Creates account with Pending Verification status. |
| 5 | Email/SMS Service | Sends verification link or OTP. |
| 6 | Guest | Confirms email by link or OTP. |
| 7 | System | Activates account if the token is valid, or allows resend if expired. |
| 8 | Guest | Logs in and opens profile. |
| 9 | Guest | Updates personal information and uploads ID/passport. |
| 10 | Guest | Gives explicit consent for processing sensitive identity data. |
| 11 | System | Encrypts and stores the identity document. |
| 12 | Guest | Optionally requests personal data deletion after checkout. |
| 13 | System | Verifies no outstanding booking or charge remains. |
| 14 | System | Anonymizes personal data and retains accounting transactions in anonymized form. |

**Business rules:** BR-04 Data Protection, NFR-03 Security, NFR-07 Audit Trail.

Diagram source: see `@startuml WF01_Guest_Onboarding_Data_Privacy` in [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml).

## 4. WF02 - Room Reservation, Deposit, Check-in & Check-out

**Goal:** Cover the hotel guest cycle from search and booking to arrival, occupancy, and departure while preventing room double-booking.

**Actors:** Guest, Receptionist, System, Payment Gateway, Email/SMS Service.

**Numbered activity steps:**

| Step | Actor | Activity |
|---|---|---|
| 1 | Guest | Enters stay dates, guest count, and optional room type. |
| 2 | System | Validates search criteria and excludes unavailable rooms. |
| 3 | System | Displays available room categories, prices, amenities, and availability count. |
| 4 | Guest | Selects a room category and confirms booking details. |
| 5 | System | Re-validates availability immediately before booking creation. |
| 6 | System | Creates Pending Payment booking if inventory is still available. |
| 7 | Payment Gateway | Processes room deposit. |
| 8 | System | Updates booking to Confirmed after successful payment. |
| 9 | Email/SMS Service | Sends booking confirmation and QR booking reference. |
| 10 | Receptionist | Uses arrival dashboard to find the guest booking. |
| 11 | Receptionist | Verifies identity and required check-in information. |
| 12 | System | Records temporary residence declaration fields. |
| 13 | System | Lists available physical rooms in the booked category. |
| 14 | Receptionist | Assigns a physical room and performs check-in. |
| 15 | System | Marks booking Checked-In, room Occupied, and opens Guest Folio. |
| 16 | Receptionist | Starts check-out when the guest departs. |
| 17 | System | Triggers consolidated billing workflow. |
| 18 | System | Marks booking Checked-Out and room Needs Cleaning after settlement. |

**Business rules:** BR-01 Double-Booking Prevention, BR-03 Cancellation Policy, BR-05 Residence Law, BR-07 Guest Cycle, NFR-02 Concurrency.

Diagram source: see `@startuml WF02_Room_Reservation_Front_Desk` in [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml).

## 5. WF03 - Restaurant POS, Room Service & Table Reservation

**Goal:** Integrate restaurant ordering, kitchen workflow, table reservation lifecycle, and charge-to-room posting.

**Actors:** Guest, F&B Staff, System.

**Numbered activity steps:**

| Step | Actor | Activity |
|---|---|---|
| 1 | Guest | Browses menu or starts dining table reservation. |
| 2 | System | If table reservation, checks table/date/time/capacity availability. |
| 3 | System | Creates Confirmed table reservation or suggests another slot. |
| 4 | Guest | Confirms food order or table reservation details. |
| 5 | System | Creates Food Order and Kitchen Order Ticket with Pending status. |
| 6 | System | Pushes real-time notification to Kitchen Dashboard. |
| 7 | F&B Staff | Updates KOT from Pending to Cooking. |
| 8 | F&B Staff | Updates KOT and food order to Delivered. |
| 9 | System | Calculates final order total. |
| 10 | System | If charge-to-room is selected, verifies the guest is currently checked in. |
| 11 | System | Posts valid food order charge to Guest Folio. |
| 12 | System | Marks the food order payment status as Pending for checkout settlement. |
| 13 | F&B Staff | Manages dining table status: Seated, Completed, Cancelled, or No-Show. |

**Business rules:** BR-01 Strict Table Concurrency, BR-08 KOT Workflow, BR-09 Charge-to-Room, NFR-05 Real-time.

Diagram source: see `@startuml WF03_Restaurant_POS_Room_Service` in [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml).

## 6. WF04 - Tour Booking, Manifest & Feedback

**Goal:** Let guests discover compliant tour information, book available schedules, receive QR tickets, allow tour guides to manage attendance, and capture moderated feedback.

**Actors:** Guest, Tour Guide, Admin, System, Weather/Map API, Email/SMS Service.

**Numbered activity steps:**

| Step | Actor | Activity |
|---|---|---|
| 1 | Guest | Browses tour/activity catalog. |
| 2 | System | Shows itinerary, safety warnings, insurance details, refund policy, and images. |
| 3 | Weather/Map API | Provides weather forecast and location map. |
| 4 | Guest | Selects tour date and participant count. |
| 5 | System | Checks remaining participant slots. |
| 6 | System | Creates Tour Booking if capacity is available. |
| 7 | System | Charges to Guest Folio if guest is checked in, otherwise requests direct payment. |
| 8 | System | Generates QR ticket. |
| 9 | Email/SMS Service | Sends QR ticket and booking confirmation. |
| 10 | Tour Guide | Opens daily tour manifest. |
| 11 | Tour Guide | Checks in attendees using QR ticket status. |
| 12 | Guest | Submits rating and written review after completion. |
| 13 | Admin | Moderates review visibility when needed. |

**Business rules:** BR-06 Tourism Law, BR-09 Charge-to-Room, NFR-04 Payment Availability, NFR-07 Audit Trail.

Diagram source: see `@startuml WF04_Tour_Booking_Manifest_Feedback` in [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml).

## 7. WF05 - Consolidated Billing & Final Payment

**Goal:** Ensure check-out cannot complete until all room, F&B, tour, and other charges are consolidated and settled.

**Actors:** Receptionist, Guest, System, Payment Gateway, Email/SMS Service.

**Numbered activity steps:**

| Step | Actor | Activity |
|---|---|---|
| 1 | Receptionist | Selects a Checked-In booking for check-out. |
| 2 | System | Retrieves Guest Folio by Room Booking. |
| 3 | System | Collects room, food, tour, and other charges. |
| 4 | System | Deducts deposit already paid. |
| 5 | System | Calculates VAT and grand total. |
| 6 | System | Creates Consolidated Invoice with Unpaid status. |
| 7 | Receptionist | Reviews invoice with guest. |
| 8 | Receptionist | Adjusts disputed charges or selects payment method. |
| 9 | System | Updates invoice if any adjustment is approved. |
| 10 | Payment Gateway / Cash | Processes final payment. |
| 11 | System | Marks invoice Paid after payment success. |
| 12 | System | Updates linked food orders and tour bookings to Paid. |
| 13 | System | Closes Guest Folio. |
| 14 | Email/SMS Service | Sends digital invoice to guest. |

**Business rules:** BR-02 Consolidated Billing Constraint, BR-09 Folio Integration, BR-10 USALI Revenue Classification, NFR-04 Payment Availability.

Diagram source: see `@startuml WF05_Consolidated_Billing_Final_Payment` in [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml).

## 8. WF06 - Night Audit, Dashboards & Monthly Report

**Goal:** Support management reporting through night audit, occupancy metrics, revenue classification, dashboards, and monthly export.

**Actors:** Manager, System.

**Numbered activity steps:**

| Step | Actor | Activity |
|---|---|---|
| 1 | System | Starts daily closing for the business date. |
| 2 | System | Locks or finalizes daily transaction data for summary. |
| 3 | System | Calculates rooms sold, rooms available, and occupancy rate. |
| 4 | System | Aggregates paid invoice revenue by Rooms, F&B, and Tours. |
| 5 | System | Calculates ADR and RevPAR. |
| 6 | System | Stores daily occupancy snapshot and revenue summary. |
| 7 | Manager | Opens occupancy or revenue dashboard. |
| 8 | System | Displays KPIs and charts by day, month, category, and department. |
| 9 | Manager | Selects reporting period and export format. |
| 10 | System | Verifies that data has passed night audit. |
| 11 | System | Generates monthly financial report following USALI classification. |
| 12 | System | Allows Excel/PDF download and records audit trail. |

**Business rules:** BR-10 USALI Revenue Classification, BR-11 Night Audit Process, BR-12 Resort Standards, NFR-07 Audit Trail.

Diagram source: see `@startuml WF06_Night_Audit_Dashboard_Report` in [Workflow_Modeling_SWP391-HOS-02.puml](Workflow_Modeling_SWP391-HOS-02.puml).

## 9. Coverage Check

| Requirement Area | Covered By |
|---|---|
| Authentication, profile, consent, deletion | WF01 |
| Room search, booking, deposit, front desk, room status | WF02 |
| F&B POS, room service, KOT, table lifecycle | WF03 |
| Tour catalog, booking, manifest, review moderation | WF04 |
| Folio, consolidated invoice, final payment | WF05 |
| Occupancy, revenue dashboard, financial export | WF06 |
| External integrations | WF01, WF02, WF04, WF05 |
| Strict business constraints | WF02, WF03, WF05, WF06 |

