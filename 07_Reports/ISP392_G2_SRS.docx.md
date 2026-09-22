![][image1]

**ISP392 PROJECT REPORT**

**Software Requirement Specification**

– Hanoi, Aug 2026 –

**Table of Contents**

[Change Log	4](#change-log)

[Definition and Acronyms	5](#definition-and-acronyms)

[I. Overall Requirements	5](#i.-overall-requirements)

[1\. Context Diagram	5](#1.-context-diagram)

[2\. Main Business Flow	6](#2.-main-business-flow)

[2.1 Online Room Booking (BF-01)	6](#2.1-online-room-booking-\(bf-01\))

[2.2 Check-In &amp; Residence Data (BF-02)	7](#2.2-check-in-&-residence-data-\(bf-02\))

[2.3 Food Order, KOT &amp; Charge-to-Room (BF-03)	8](#2.3-food-order,-kot-&-charge-to-room-\(bf-03\))

[2.4 Tour Booking, Manifest &amp; Attendance	9](#2.4-tour-booking,-manifest-&-attendance)

[2.5: Check-Out &amp; Consolidated Invoice	9](#2.5:-check-out-&-consolidated-invoice)

[2.6 Night Audit &amp; Reporting	11](#2.6-night-audit-&-reporting)

[3\. Conceptual Data Model	12](#3.-conceptual-data-model)

[3.1 Entity Relationship Diagram	12](#3.1-entity-relationship-diagram)

[3.2 Entity Descriptions	12](#3.2-entity-descriptions)

[3.3 Data Business Rules	21](#3.3-data-business-rules)

[4\. User Requirements	22](#4.-user-requirements)

[4.1 Actors	22](#4.1-actors)

[4.2 Use Cases (UC)	23](#4.2-use-cases-\(uc\))

[4.3 Use Case Diagrams	23](#4.3-use-case-diagrams)

[4.4 Permission Matrix	28](#4.4-permission-matrix)

[5\. System Functionalities	29](#5.-system-functionalities)

[5.1 Screen Inventory	29](#5.1-screen-inventory)

[5.2 External API Inventory	29](#5.2-external-api-inventory)

[5.3 Background Job Inventory	29](#5.3-background-job-inventory)

[II. Functional Requirements	30](#ii.-functional-requirements)

[1\. Feature Name1	30](#1.-feature-name1)

[1.1 SubFeature Name1.1	30](#1.1-subfeature-name1.1)

[1.2 SubFeature Name1.2	30](#1.2-subfeature-name1.2)

[2\. User Authentication	30](#2.-user-authentication)

[2.1 User Register	30](#2.1-user-register)

[2.2 User Login	30](#2.2-user-login)

[3\. System Administration	31](#3.-system-administration)

[3.1 System Settings	31](#3.1-system-settings)

[3.2 User Management	32](#3.2-user-management)

[4\. Feature NameN	32](#4.-feature-namen)

[5\. Background Job Inventory	32](#5.-background-job-inventory)

[5.1 Unlock Expired Locked Accounts (JOB-01)	32](#5.1-unlock-expired-locked-accounts-\(job-01\))

[5.2 Clean Up Old Audit Log Entries (JOB-02)	32](#5.2-clean-up-old-audit-log-entries-\(job-02\))

[6\. External API Inventory	33](#6.-external-api-inventory)

[6.1 HTTP Method: URL pattern (API-ID)	33](#6.1-http-method:-url-pattern-\(api-id\))

[6.2 VnPay Webhook (API-02)	33](#6.2-vnpay-webhook-\(api-02\))

[6.3 SePay Webhook (API-03)	33](#6.3-sepay-webhook-\(api-03\))

[III. Requirement Appendix	33](#iii.-requirement-appendix)

[1\. Business Rules	33](#1.-business-rules)

[2\. System Messages	34](#2.-system-messages)

[3\. Other Requirements	34](#3.-other-requirements)

# **Change Log**

| Date | A\*M, D | In charge | Change Description |
| ---- | -------- | --------- | ------------------ |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |
|      |          |           |                    |

\*A \- Added M \- Modified D \- Deleted

# **Definition and Acronyms**

*\[Fill all the definitions, acronyms,… used within the whole project in the table format as below\]*

| Acronym | Definition                |
| :-----: | ------------------------- |
|   COS   | Cafeteria Ordering System |
|   …   |                           |

# **I. Overall Requirements**

## **1\. Context Diagram**

**PhucNguyen Resort & Tour Hub** is an integrated hospitality management system that connects guests, resort staff, and external services on a centralized platform. The system supports room reservations, check-in/check-out, restaurant and room-service operations, tour booking, consolidated billing, and management reporting. It also integrates with external Payment Gateway, Email Service, and Weather API services to support online payments, notifications, and tour-related weather information.

![][image2]

## **2\. Main Business Flow**

### **2.1 Online Room Booking (BF-01)**

***Trigger***: A guest/customer searches for an available room for a specified stay period.

***End condition***: The room booking is successfully confirmed and the deposit payment is recorded, or the booking process ends without creating a confirmed reservation if availability or payment fails.

![][image3]

[BF-01](https://drive.google.com/file/d/179-Q1qKpy3ShQDpQxE65_bYBWuyheDwE/view?usp=sharing)

### **2.2 Check-In & Residence Data (BF-02)**

***Trigger***: A Receptionist selects an arriving guest with a valid room booking or creates a walk-in booking.

***End condition***:The guest's residence information is recorded, an eligible physical room is assigned, the booking status becomes CHECKED\_IN, the room status becomes OCCUPIED, and the guest receives the room key.

![][image4]

[BF-02](https://drive.google.com/file/d/1QjnZ8sToXc9s0hXarl__08qZ7Yd5x-n2/view?usp=sharing)

### **2.3 Food Order, KOT & Charge-to-Room (BF-03)**

***Trigger***: A customer places a food order for room service, dine-in, or takeaway.

***End condition***: The food order is served and either paid directly or successfully posted to the guest's open folio when Charge-to-Room is selected.

![][image5]

 [BF-03](https://drive.google.com/file/d/1gtoB4ytlri7frE03dZzx3eIATik5fJgh/view?usp=sharing)

### **2.4 Tour Booking, Manifest & Attendance**

***Trigger:*** A customer selects an available tour departure and requests to book one or more seats.

***End condition:*** The tour booking is confirmed and included in the tour manifest; after the tour, attendance and booking completion are recorded.

![][image6]

[MBF-04](https://drive.google.com/file/d/1gb19fkcW6u82UspKlqwO2S7Iy0myqMY4/view?usp=sharing)

### **2.5: Check-Out & Consolidated Invoice**

***Trigger:*** A Receptionist selects a checked-in booking whose guest requests to check out.

***End condition:*** All outstanding charges are settled, the consolidated invoice is paid, the folio is closed, the booking becomes CHECKED\_OUT, and the room is changed to VACANT\_DIRTY.

![][image7]

[MBF-05](https://drive.google.com/file/d/1bAHRA2_Z7Kg1XGlpWh9_9aiEAE8RrTsk/view?usp=sharing)

### **2.6 Night Audit & Reporting**

***Trigger:*** An authorized Manager/Administrator initiates the Night Audit for the current open business date.

***End condition:*** All eligible room-night charges are posted, the business date is closed, occupancy and revenue figures are finalized, and management reports become available.

![][image8]

[MBF-06](https://drive.google.com/file/d/1DzB5cXeFvJjsiRrZzWhhohaX1ejln3Du/view?usp=sharing)

## **3\. Conceptual Data Model**

### **3.1 Entity Relationship Diagram**

![][image9]

[ERD detail](https://dbdiagram.io/d/6aa567ee36f998256477e522)

### **3.2 Entity Descriptions**

**Entity 1: User Account**

| Attributes              | Value                                                                                                                                                                                                                      |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | Every person with a sign-in account in the system, regardless of role (Guest, Receptionist, F\&B Staff, Tour Guide, Manager, Administrator). Holds no sensitive identity data — that is kept separately in Guest Profile. |
| Key business attributes | Full name, email address, phone number, password (hashed), account status, email verification timestamp, last sign-in, anonymisation timestamp.                                                                            |
| Business identity       | Email address is unique across the entire system. One person holds one account.                                                                                                                                            |
| Status / lifecycle      | PENDING\_VERIFICATION → ACTIVE ⇄ LOCKED → ANONYMIZED (terminal, cannot be reverted).                                                                                                                                    |

**Entity 2: Role**

| Attributes              | Value                                                                                                                        |
| :---------------------- | :--------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | Master list of business roles used to authorise access to functions and data.                                                |
| Key business attributes | Role code (GUEST, RECEPTIONIST, FNB\_STAFF, TOUR\_GUIDE, MANAGER, ADMIN), display name, description of the permission scope. |
| Business identity       | Role code is unique.                                                                                                         |
| Status / lifecycle      | Master data — no status lifecycle; only the Administrator may change it.                                                    |

**Entity 3: User-Role Assignment**

| Attributes              | Value                                                                                                                                         |
| :---------------------- | :-------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | Grants a role to an account. One account may hold several roles at the same time (for example a Receptionist who also acts as shift Manager). |
| Key business attributes | Account, role, timestamp the role was granted.                                                                                                |
| Business identity       | The pair (account, role) is unique — the same role is never granted twice to one account.                                                    |
| Status / lifecycle      | No status: the record exists while the role is in effect; revoking the permission deletes the assignment.                                     |

**Entities 4: Guest Profile**

| Attributes              | Value                                                                                                                                                                                                      |
| :---------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A guest's sensitive personal data (identity documents), kept apart from the sign-in account to comply with the Personal Data Protection Law 91/2025/QH15 and Decree 356/2025/ND-CP.                        |
| Key business attributes | Document type (national ID / passport / other), document number stored encrypted together with a lookup hash, issue date and place, date of birth, gender, nationality, permanent address, document image. |
| Business identity       | One-to-one with the account: each account has at most one profile.                                                                                                                                         |
| Status / lifecycle      | Exists once the guest has supplied identity documents; deleted entirely when the account is anonymised, while all financial records are retained.                                                          |

**Entity 5: Data Consent Log**

| Attributes              | Value                                                                                                                                                             |
| :---------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | Records the guest's explicit consent for each data-processing purpose; serves as evidence of compliance during an audit.                                          |
| Key business attributes | Consent type (identity document, marketing, payment storage, police reporting), policy version, granted or not, granted timestamp, revoked timestamp, IP address. |
| Business identity       | No natural key. The most recent record for each (user, consent type) pair is the one currently in force.                                                          |
| Status / lifecycle      | Granted → Revoked (revocation timestamp recorded). The table is append-only — never edited, never deleted.                                                      |

**Entity 6: Data Subject Request**

| Attributes              | Value                                                                                                                               |
| :---------------------- | :---------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A request from a guest to exercise their data subject rights: erasure, access or rectification of personal data.                    |
| Key business attributes | Request type (ERASURE / ACCESS / RECTIFICATION), reason, submission timestamp, processing timestamp, staff member who processed it. |
| Business identity       | No natural key; looked up by requester and submission time.                                                                         |
| Status / lifecycle      | RECEIVED → PROCESSING → COMPLETED or REJECTED (both terminal).                                                                    |

**Entity 7: Room Type**

| Attributes              | Value                                                                                                                                        |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A commercial room category offered for sale. Guests book a room type, not a specific room number.                                            |
| Key business attributes | Type code, name, description, base rate per night (VND), maximum adults and children, bed type, floor area, list of amenities, on-sale flag. |
| Business identity       | Room type code is unique (for example DLX, STE, VIL).                                                                                        |
| Status / lifecycle      | Active (on sale) ⇄ Inactive (withdrawn). Never deleted, because historical bookings still reference it.                                     |

**Entity 8: Room Type Image**

| Attributes              | Value                                                                                  |
| :---------------------- | :------------------------------------------------------------------------------------- |
| Purpose                 | Gallery of illustrative images for a room type, shown on the availability search page. |
| Key business attributes | Image URL, caption, display order.                                                     |
| Business identity       | No natural key; an image exists only as part of one room type.                         |
| Status / lifecycle      | No status lifecycle; images are removed together with the room type.                   |

**Entity 9: Room**

| Attributes              | Value                                                                                                                                                                                                                                                                                            |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A physical room in the resort. Assigned to a guest only at check-in; also drives housekeeping and maintenance management.                                                                                                                                                                        |
| Key business attributes | Room number, floor, owning room type, three independent status axes (occupancy / housekeeping / service), note.                                                                                                                                                                                  |
| Business identity       | Room number is unique across the resort.                                                                                                                                                                                                                                                         |
| Status / lifecycle      | Three independent axes — Occupancy: VACANT ⇄ OCCUPIED; Housekeeping: CLEAN → DIRTY → INSPECTED → CLEAN; Service: IN\_SERVICE / OUT\_OF\_ORDER / OUT\_OF\_SERVICE. Standard AHLEI cycle: VACANT+CLEAN → OCCUPIED+CLEAN → OCCUPIED+DIRTY → VACANT+DIRTY → (housekeeping) → VACANT+CLEAN. |

**Entity 10: Daily Room Rate**

| Attributes              | Value                                                                                                                                        |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | The selling rate of a room type for one specific date (a minimal rate plan), supporting peak-season pricing and per-night revenue reporting. |
| Key business attributes | Room type, rate date, rate per night.                                                                                                        |
| Business identity       | The pair (room type, date) is unique. A date with no rate row falls back to the room type base rate.                                         |
| Status / lifecycle      | No status lifecycle. Rate must be greater than or equal to zero.                                                                             |

**Entity 11: Room Inventory**

| Attributes              | Value                                                                                                                   |
| :---------------------- | :---------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | Sellable and already-sold room counts for one room type on one date — the core mechanism that prevents double-booking. |
| Key business attributes | Room type, stay date, allotment (rooms available to sell), sold (rooms already sold).                                   |
| Business identity       | The pair (room type, stay date) is unique.                                                                              |
| Status / lifecycle      | No status; must always satisfy 0 ≤ sold ≤ allotment. The date is sold out when sold equals allotment.                 |

**Entity 12: User-Role Assigment**

| Attributes              | Value                                                                                                                                                                                                                                                        |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A room reservation — made online by the guest or created at the front desk by a Receptionist — for a room type over a stay period.                                                                                                                         |
| Key business attributes | Booking code, booking guest, contact details (a snapshot that survives profile anonymisation), check-in and check-out dates, number of adults and children, deposit, estimated total, special requests, refund amount, staff member who created the booking. |
| Business identity       | Booking code is unique and is what the guest uses to look the booking up.                                                                                                                                                                                    |
| Status / lifecycle      | PENDING → CONFIRMED → CHECKED\_IN → CHECKED\_OUT (terminal); CANCELLED and NO\_SHOW are also terminal.                                                                                                                                                    |

**Entity 13: Booking Line (Stay)**

| Attributes              | Value                                                                                                                                                                    |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | One line equals one room stay within a booking. It doubles as the actual check-in / check-out record.                                                                    |
| Key business attributes | Booked room type, physical room assigned at check-in, rate per night frozen at booking time, actual check-in and check-out timestamps, staff members who performed them. |
| Business identity       | No natural key. A booking covering several rooms has several lines.                                                                                                      |
| Status / lifecycle      | Booked (no room assigned) → Room assigned and checked in → Checked out. Night audit posts each night of room charge to the folio from this line.                       |

**Entity 14: Residence Declaration**

| Attributes              | Value                                                                                                                                                                                                                |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | The mandatory residence declaration for every guest actually staying, accompanying guests included, under the Residence Law 2020 and Circular 55/2021/TT-BCA; used to export the list submitted to the local police. |
| Key business attributes | Full name, date of birth, gender, document type and number (encrypted), nationality, permanent address, primary-guest flag, declaration timestamp, timestamp included in a report.                                   |
| Business identity       | No natural key; each stay must have exactly one primary guest and may have several accompanying guests.                                                                                                              |
| Status / lifecycle      | Declared → Exported (included in the report submitted to the police). Cannot be edited once exported.                                                                                                               |

**Entity 15: Menu Category**

| Attributes              | Value                                                                               |
| :---------------------- | :---------------------------------------------------------------------------------- |
| Purpose                 | Classification group for menu items (Starters, Main courses, Desserts, Drinks, …). |
| Key business attributes | Category name, display order, in-use flag.                                          |
| Business identity       | Category name is unique.                                                            |
| Status / lifecycle      | Active ⇄ Inactive. A category that still holds items cannot be deleted.            |

**Entity 16: Menu Item**

| Attributes              | Value                                                                                               |
| :---------------------- | :-------------------------------------------------------------------------------------------------- |
| Purpose                 | A dish or drink sold by the restaurant, used for both dine-in orders and room service.              |
| Key business attributes | Item code, name, category, description, price, image, expected preparation time, availability flag. |
| Business identity       | Item code is unique.                                                                                |
| Status / lifecycle      | Available ⇄ Unavailable (sold out). An item that has ever been ordered cannot be deleted.          |

**Entity 17: Dining Table**

| Attributes              | Value                                                                                 |
| :---------------------- | :------------------------------------------------------------------------------------ |
| Purpose                 | A physical restaurant table, used to accept reservations and to serve walk-in guests. |
| Key business attributes | Table number, seating capacity, zone (Indoor / Poolside / Terrace), in-use flag.      |
| Business identity       | Table number is unique.                                                               |
| Status / lifecycle      | Active ⇄ Inactive (temporarily withdrawn from service).                              |

**Entity 18: Table Reservation**

| Attributes              | Value                                                                                                                                   |
| :---------------------- | :-------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A table booking for a time slot — a different mechanism from room bookings, which run over a range of dates.                           |
| Key business attributes | Table, reservation date, slot start and end time, party size, contact details, link to a room booking when the guest is in house, note. |
| Business identity       | A table holds exactly one active reservation for the same (date, slot start). A cancelled or no-show reservation releases that slot.    |
| Status / lifecycle      | CONFIRMED → SEATED → COMPLETED (terminal); CANCELLED and NO\_SHOW are terminal.                                                       |

**Entity 19: Food Order**

| Attributes              | Value                                                                                                                                                             |
| :---------------------- | :---------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A food order — the Kitchen Order Ticket — covering three channels: room service, dine-in and takeaway.                                                          |
| Key business attributes | Order code, order type, related dining table or room booking, charge-to-room flag, total amount, note, ordered and served timestamps, staff member handling it.   |
| Business identity       | Order code is unique.                                                                                                                                             |
| Status / lifecycle      | PENDING → PREPARING → SERVED (terminal); CANCELLED is terminal. When the order reaches SERVED and is charged to room, the system posts the amount to the folio. |

**Entity 20: Food Order Line**

| Attributes              | Value                                                                                                                      |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | One item line within a food order.                                                                                         |
| Key business attributes | Menu item, quantity, unit price at the time of ordering (snapshot), preparation note, line total (computed by the system). |
| Business identity       | No natural key; a line belongs to exactly one order.                                                                       |
| Status / lifecycle      | No lifecycle of its own — it follows the order status. Quantity must be greater than zero.                                |

**Entity 21: Order Status History**

| Attributes              | Value                                                                                           |
| :---------------------- | :---------------------------------------------------------------------------------------------- |
| Purpose                 | Log of every status transition of a food order, used to trace service times and accountability. |
| Key business attributes | Previous status, new status, staff member who made the change, timestamp.                       |
| Business identity       | No natural key.                                                                                 |
| Status / lifecycle      | Append-only — never edited, never deleted.                                                     |

**Entity 22: Tour**

| Attributes              | Value                                                                                                                                                                                                                                      |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A tour product in the resort catalog, browsed and booked by guests.                                                                                                                                                                        |
| Key business attributes | Tour code, name, description, itinerary, duration, price per person, minimum participants, meeting point with coordinates, and the three fields required by the Tourism Law 2017: safety warning, insurance information and refund policy. |
| Business identity       | Tour code is unique.                                                                                                                                                                                                                       |
| Status / lifecycle      | Active ⇄ Inactive (withdrawn from sale). A tour that already has departures cannot be deleted.                                                                                                                                            |

**Entity 23: Order Status History**

| Attributes              | Value                                                           |
| :---------------------- | :-------------------------------------------------------------- |
| Purpose                 | Gallery of illustrative images for a tour.                      |
| Key business attributes | Image URL, caption, display order.                              |
| Business identity       | No natural key; an image exists only as part of one tour.       |
| Status / lifecycle      | No status lifecycle; images are removed together with the tour. |

**Entity 24: Order Status History**

| Attributes              | Value                                                                                         |
| :---------------------- | :-------------------------------------------------------------------------------------------- |
| Purpose                 | One specific departure of a tour; it is simultaneously the seat inventory for that departure. |
| Key business attributes | Tour, departure date and time, seat capacity, seats already booked, assigned tour guide.      |
| Business identity       | The triple (tour, departure date, departure time) is unique.                                  |
| Status / lifecycle      | SCHEDULED → FULL → DEPARTED → COMPLETED (terminal); CANCELLED is terminal.                 |

**Entity 25: Order Status History**

| Attributes              | Value                                                                                                                                            |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A guest's seat booking for one specific departure; payable immediately or charged to the room.                                                   |
| Key business attributes | Tour booking code, departure, number of participants, unit price, total amount (computed), charge-to-room flag, QR ticket code, contact details. |
| Business identity       | Tour booking code is unique; the QR ticket code is unique once issued.                                                                           |
| Status / lifecycle      | PENDING → CONFIRMED → COMPLETED (terminal); CANCELLED and NO\_SHOW are terminal.                                                               |

**Entity 26: Review**

| Attributes              | Value                                                                                                        |
| :---------------------- | :----------------------------------------------------------------------------------------------------------- |
| Purpose                 | A guest review of a room stay, a tour they joined, or a restaurant meal.                                     |
| Key business attributes | Review target (type\+ id), rating from 1 to 5, comment, visibility flag, moderator and moderation timestamp. |
| Business identity       | The triple (user, target type, target id) is unique — a guest reviews one experience only once.             |
| Status / lifecycle      | Visible (published) ⇄ Hidden (withheld by moderation). Reviews are never deleted, only hidden.              |

**Entity 27: Business Date**

| Attributes              | Value                                                                                                                                                                          |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | The resort business date, decoupled from the system date. Night audit closes the day and freezes its figures.                                                                  |
| Key business attributes | Business date, rooms available, rooms sold, occupancy rate (%), room / F\&B / tour revenue following the USALI classification, staff member and timestamp that closed the day. |
| Business identity       | The business date is the key — exactly one record per day.                                                                                                                    |
| Status / lifecycle      | OPEN → CLOSED. One-way: a closed day cannot be reopened and night audit cannot be re-run on it.                                                                               |

**Entity 28: Folio**

| Attributes              | Value                                                                                                                |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | The guest ledger for one stay — where every charge (room, food and beverage, tours) and every payment is collected. |
| Key business attributes | Folio number, corresponding room booking, status, opened and closed timestamps.                                      |
| Business identity       | Folio number is unique; each room booking has exactly one folio (one-to-one).                                        |
| Status / lifecycle      | OPEN → CLOSED. It may only be closed when the balance is zero.                                                      |

**Entity 29: Order Status History**

| Attributes              | Value                                                                                                                                                                                                                                |
| :---------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | A single debit or credit line on a folio. This is the central entity: every revenue event and every collection in the system is one row here.                                                                                        |
| Key business attributes | Transaction type (ROOM, FNB, TOUR, SERVICE\_CHARGE, VAT, PAYMENT, REFUND, ADJUSTMENT), direction, amount and signed amount (computed), description, source reference, business date, staff member who posted it, reversal reference. |
| Business identity       | No natural key. The triple (source type, source id, business date) prevents duplicate room-night postings.                                                                                                                           |
| Status / lifecycle      | Append-only. The database blocks UPDATE and DELETE with triggers; mistakes are corrected by posting an offsetting reversal line.                                                                                                     |

**Entity 30: Order Status History**

| Attributes              | Value                                                                                                                                                                                 |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Purpose                 | The consolidated invoice issued at check-out, merging room, food and beverage and tour charges into a single document.                                                                |
| Key business attributes | Invoice number, folio, subtotal per revenue group, service charge (default 5%), VAT (default 8%), deposit applied, total payable, issue and payment timestamps, issuing staff member. |
| Business identity       | Invoice number is unique and sequential, as required for accounting documents.                                                                                                        |
| Status / lifecycle      | DRAFT → ISSUED → PAID (terminal); VOID (cancelled, only while unpaid).                                                                                                              |

**Entity 31: Order Status History**

| Attributes              | Value                                                                                               |
| :---------------------- | :-------------------------------------------------------------------------------------------------- |
| Purpose                 | A detail line printed on the consolidated invoice, grouped by revenue source.                       |
| Key business attributes | Line group (ROOM / FNB / TOUR / OTHER), description, quantity, unit price, line total, print order. |
| Business identity       | No natural key; a line belongs to exactly one invoice.                                              |
| Status / lifecycle      | No lifecycle of its own — permanently fixed once the invoice is issued.                            |

**Entity 32: Payment**

| Attributes              | Value                                                                                                                                                                                                                                                   |
| :---------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Purpose                 | A collection or refund transaction: the deposit at booking time, the final invoice payment at check-out, or a direct payment for a tour or food order.                                                                                                  |
| Key business attributes | Payment code, scope (DEPOSIT / FINAL\_INVOICE / TOUR\_DIRECT / FNB\_DIRECT / REFUND), method (CASH, CARD, VNPAY, STRIPE, BANK\_TRANSFER), amount, currency, gateway transaction id, gateway response, reference to the original payment when refunding. |
| Business identity       | Payment code is unique; the gateway transaction id is used for reconciliation with the provider.                                                                                                                                                        |
| Status / lifecycle      | INITIATED → SUCCEEDED or FAILED; SUCCEEDED → REFUNDED when refunded.                                                                                                                                                                                  |

**Entity 33: Order Status History**

| Attributes              | Value                                                                                                                                     |
| :---------------------- | :---------------------------------------------------------------------------------------------------------------------------------------- |
| Purpose                 | Log of every email  the system sends (booking confirmations, tour QR tickets, invoices, …), used for tracing and for resending failures. |
| Key business attributes | Channel (EMAIL), template code, recipient, subject, template payload, provider reference id, error message.                               |
| Business identity       | No natural key.                                                                                                                           |
| Status / lifecycle      | QUEUED → SENT or FAILED. Records are retained for reconciliation and never deleted manually.                                             |

### **3.3 Data Business Rules**

| Rule                                                   | Description                                                                                                                                                                                                    | Enforced On                            |
| :----------------------------------------------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | :------------------------------------- |
| **1\. Unique account email**                     | No two accounts may share the same email address, regardless of role.                                                                                                                                          | Account registration, email change     |
| **2\. Unique business codes**                    | Room type codes, room numbers, menu item codes, table numbers, tour codes, booking codes, tour booking codes, order codes, folio numbers, invoice numbers and payment codes are each unique across the system. | Creation of the corresponding record   |
| **3\. Multi-role, no duplicate**                 | An account may hold several roles, but the same role is granted to an account only once.                                                                                                                       | Role assignment                        |
| **4\. Identity data separated and encrypted**    | National ID and passport numbers are stored only in encrypted form; exact lookup runs against a SHA-256 hash, with no bulk decryption.                                                                         | Guest profile, residence declaration   |
| **5\. Explicit consent required**                | Identity document images and numbers may be stored only while a valid consent record exists for that purpose.                                                                                                  | Identity document upload               |
| **6\. Consent log is append-only**               | Consent records are never edited or deleted; revocation is expressed by writing a revocation timestamp.                                                                                                        | Granting and revoking consent          |
| **7\. Anonymization instead of deletion**        | Accounts are never physically deleted. The system deletes the identity profile, sets the account to ANONYMIZED, and retains all financial records as required by accounting retention obligations.             | Handling an erasure request            |
| **8\. No anonymization with open balance**       | A guest cannot be anonymised while any folio remains unsettled.                                                                                                                                                | Account anonymisation                  |
| **9\. No double booking**                        | Rooms sold for a room type on a given date never exceed the allotment. Seats are held by a single atomic update on the room inventory.                                                                         | Booking and holding rooms              |
| **10\. Valid stay period**                       | The check-out date must be later than the check-in date — every booking covers at least one night.                                                                                                            | Creating and editing a room booking    |
| **11\. Room assigned at check-in only**          | Guests book a room type; the physical room is assigned only at check-in, and that room must be IN\_SERVICE, VACANT and CLEAN.                                                                                  | Check-in                               |
| **12\. Price frozen at transaction time**        | The nightly rate, menu item price and tour price are frozen at the moment of the transaction and do not change when price lists are updated later.                                                             | Room booking, food order, tour booking |
| **13\. Residence declaration mandatory**         | Every guest actually staying, accompanying guests included, must have a complete residence declaration before check-in can be finalised.                                                                       | Check-in                               |
| **14\. One active reservation per table slot**   | A table holds only one active reservation for the same time slot; a cancelled or no-show reservation releases the slot for rebooking.                                                                          | Table reservation                      |
| **15\. Charge-to-room requires an open folio**   | A food order or tour booking may be charged to a room only when it is linked to a room booking with an open folio.                                                                                             | Charge-to-room food and tour orders    |
| **16\. Tour seats limited by capacity**          | Booked seats never exceed the capacity of the departure; once full, the departure automatically moves to FULL.                                                                                                 | Tour booking                           |
| **17\. One review per experience**               | A guest may review each room stay, tour or meal only once, and only after actually experiencing it.                                                                                                            | Submitting a review                    |
| **18\. Folio is append-only**                    | Folio transactions cannot be edited or deleted — the database blocks this at trigger level. Errors are corrected only by an offsetting line that references the original.                                     | Any write to a folio transaction       |
| **19\. One folio per booking**                   | Each room booking has exactly one folio; every charge of the stay lands on that folio.                                                                                                                         | Booking confirmation / check-in        |
| **20\. Zero balance before check-out**           | Check-out and folio closure are blocked while the folio balance is not zero.                                                                                                                                   | Check-out                              |
| **21\. No duplicate room-night posting**         | Each stay is charged the room rate exactly once per business date.                                                                                                                                             | Night audit                            |
| **22\. Business date closes one-way**            | A closed business date cannot be reopened and night audit cannot be re-run on it.                                                                                                                              | Night audit                            |
| **23\. Invoice totals must reconcile**           | Invoice total\= room \+ food and beverage \+ tour \+ service charge \+ VAT − deposit applied, and must match the folio balance at the time of issue.                                                          | Issuing an invoice                     |
| **24\. Refund traceability**                     | Every refund transaction must reference the original payment; orphan refunds are not permitted.                                                                                                                | Cancellation, deposit refund           |
| **25\. Master data is deactivated, not deleted** | Room types, rooms, menu items, tables and tours that carry transactions cannot be deleted — they are only set to Inactive.                                                                                    | Deleting master data                   |
| **26\. Status changes are one-way**              | The status of a room booking, food order, tour booking, invoice or business date is never reverted to a previous value.                                                                                        | Every status change                    |
| **27\. Monetary and rating constraints**         | All monetary values are VND with two decimal places and are never negative; ratings fall between 1 and 5; quantities and party sizes must be greater than zero.                                                | Every data write                       |

## **4\. User Requirements**

### **4.1 Actors**

| \# | Actor           | Description                                                                                                                                                                     |
| -- | :-------------- | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 1  | Guest           | An unauthenticated visitor who can browse rooms, tours, restaurant information, public reviews, search availability, register an account, and look up a booking.                |
| 2  | Customer        | A registered guest who can manage personal information, book rooms, restaurant tables and tours, order room service, make payments, view bookings/invoices, and submit reviews. |
| 3  | Receptionist    | Front-desk staff responsible for room reservations, guest check-in/check-out, residence information, room assignment, room status and payment collection.                       |
| 4  | F\&B Staff      | Restaurant staff responsible for table reservations, food orders, KOT processing and updating food-order status.                                                                |
| 5  | Tour Guide      | Staff responsible for viewing assigned tour departures, participant manifests and recording tour attendance/completion.                                                         |
| 6  | Administrator   | System administrator responsible for accounts, roles, room/menu/tour master data, reviews and system configuration.                                                             |
| 7  | Payment Gateway | External payment service that processes deposits and other online payments and returns transaction results.                                                                     |
| 8  | Email Service   | External service used to send verification emails, booking confirmations, QR tickets and invoices.                                                                              |
| 9  | Weather API     | External service providing weather information for tours and activities.                                                                                                        |

### **4.2 Use Cases (UC)**

| ID | Use Case                       | Feature            | Use Case Description                                                                             |
| -- | :----------------------------- | :----------------- | :----------------------------------------------------------------------------------------------- |
| 1  | Register Account               | Authentication     | Allows a Guest to create and verify a customer account.                                          |
| 2  | Login                          | Authentication     | Allows a registered user to securely authenticate into the system.                               |
| 3  | Manage Profile & Documents     | Account Management | Allows a Customer to update profile and identity information with explicit consent.              |
| 4  | Request Personal Data Deletion | Privacy Management | Allows a Customer to request anonymization/deletion of eligible personal data.                   |
| 5  | Search Available Rooms         | Room Reservation   | Allows a Guest to search room availability by date, guest count and room type.                   |
| 6  | View Room Details              | Room Reservation   | Allows a Guest to view room type, price, amenities and availability information.                 |
| 7  | Book Room                      | Room Reservation   | Allows a Customer to reserve an available room type for a stay period.                           |
| 8  | Cancel Room Booking            | Room Reservation   | Allows an eligible Customer to cancel a booking and receive the applicable refund.               |
| 9  | Create Walk-In Booking         | Front Desk         | Allows a Receptionist to create a reservation for a walk-in guest.                               |
| 10 | Check In Guest                 | Front Desk         | Allows a Receptionist to verify guest information, assign a physical room and complete check-in. |
| 11 | Manage Room Status             | Front Desk         | Allows staff to update operational room status.                                                  |
| 12 | Check Out Guest                | Front Desk         | Allows a Receptionist to settle the guest folio and complete check-out.                          |
| 13 | Book Restaurant Table          | F\&B               | Allows a Customer to reserve an available restaurant table and time slot.                        |
| 14 | Order Room Service             | F\&B               | Allows an in-house Customer to order food and optionally charge it to the room.                  |
| 15 | Manage Food Order              | F\&B               | Allows F\&B Staff to view KOTs and update orders from Pending to Preparing and Served.           |
| 16 | Browse Tours                   | Tour               | Allows users to browse available tours, itinerary and weather information.                       |
| 17 | Book Tour                      | Tour               | Allows a Customer to reserve seats for an available tour departure.                              |
| 18 | View Tour Manifest             | Tour               | Allows a Tour Guide to view participants for an assigned departure.                              |
| 19 | Record Tour Attendance         | Tour               | Allows a Tour Guide to record participant attendance and completion.                             |
| 20 | Submit Review                  | Feedback           | Allows a Customer to submit a rating and review after completing an eligible experience.         |
| 21 | Generate Consolidated Invoice  | Billing            | Generates an invoice containing room, F\&B, tour and other outstanding charges.                  |
| 22 | Process Payment                | Billing            | Allows authorized payment processing for deposits and final invoices.                            |
| 23 | View Occupancy Dashboard       | Reporting          | Allows a Manager to monitor room occupancy information.                                          |
| 24 | View Revenue Dashboard         | Reporting          | Allows a Manager to analyze revenue from Rooms, F\&B and Tours.                                  |
| 25 | Export Financial Report        | Reporting          | Allows a Manager to export finalized financial information.                                      |
| 26 | Manage Master Data             | Administration     | Allows an Administrator to manage rooms, room types, menus, tours and other master data.         |
| 27 | Manage Staff Accounts          | Administration     | Allows an Administrator to manage staff accounts and roles.                                      |
| 28 | Moderate Reviews               | Administration     | Allows an Administrator to hide/display customer reviews.                                        |

### **4.3 Use Case Diagrams**

#### ***4.3.1 UCs for Guest***

![1790050924238](image/ISP392_G2_SRS.docx/1790050924238.png)

#### ***4.3.2 UCs for Customer***

![1790051012856](image/ISP392_G2_SRS.docx/1790051012856.png)

#### ***4.3.3 UCs for Receptionist***

![1790051186773](image/ISP392_G2_SRS.docx/1790051186773.png)

#### ***4.3.4 UCs for F\&B Staff***

![1790051247009](image/ISP392_G2_SRS.docx/1790051247009.png)

#### ***4.3.5 UCs for Tour Guide***

![1790051326429](image/ISP392_G2_SRS.docx/1790051326429.png)

#### ***4.3.6 UCs for Admin***

![1790051364200](image/ISP392_G2_SRS.docx/1790051364200.png)

**4.4 Permission Matrix**

Full \= unrestricted  ·  Restricted \= conditions apply (see footnotes)  ·  No \= denied

| Entity                      | Action                | Guest | Customer   | Receptionist | F\&B Staff | Tour Guide | Administrator |
| :-------------------------- | :-------------------- | :---- | :--------- | :----------- | :--------- | :--------- | :------------ |
| User Account                | Register              | Full  | No         | No           | No         | No         | No            |
| User Account                | Login                 | Full  | Full       | Full         | Full       | Full       | Full          |
| User Account                | View own account      | No    | Full       | Full         | Full       | Full       | Full          |
| User Account                | Update own account    | No    | Full       | Full         | Full       | Full       | Full          |
| User Account                | Manage staff accounts | No    | No         | No           | No         | No         | Full          |
| Guest Profile               | View                  | No    | Restricted | Full         | No         | No         | Full          |
| Guest Profile               | Update                | No    | Restricted | Restricted   | No         | No         | Full          |
| Guest Profile               | Request anonymization | No    | Restricted | No           | No         | No         | Full          |
| Room / Room Type            | View                  | Full  | Full       | Full         | No         | No         | Full          |
| Room / Room Type            | Create / Update       | No    | No         | No           | No         | No         | Full          |
| Room / Room Type            | Update room status    | No    | No         | Full         | No         | No         | Full          |
| Room Booking                | Search availability   | Full  | Full       | Full         | No         | No         | Full          |
| Room Booking                | Create                | No    | Full       | Full         | No         | No         | Full          |
| Room Booking                | View                  | No    | Restricted | Full         | No         | No         | Full          |
| Room Booking                | Cancel                | No    | Restricted | Full         | No         | No         | Full          |
| Room Booking                | Check in              | No    | No         | Full         | No         | No         | Full          |
| Room Booking                | Check out             | No    | No         | Restricted   | No         | No         | Full          |
| Table Reservation           | View                  | No    | Restricted | Full         | Full       | No         | Full          |
| Table Reservation           | Create                | No    | Full       | Full         | Full       | No         | Full          |
| Table Reservation           | Update / Cancel       | No    | Restricted | Full         | Full       | No         | Full          |
| Menu / Menu Item            | View                  | Full  | Full       | Full         | Full       | No         | Full          |
| Menu / Menu Item            | Create / Update       | No    | No         | No           | Restricted | No         | Full          |
| Menu / Menu Item            | Activate / Deactivate | No    | No         | No           | Restricted | No         | Full          |
| Food Order                  | Create                | No    | Restricted | Full         | Full       | No         | Full          |
| Food Order                  | View                  | No    | Restricted | Full         | Full       | No         | Full          |
| Food Order                  | Update status         | No    | No         | No           | Full       | No         | Full          |
| Food Order                  | Charge to room        | No    | Restricted | Full         | Full       | No         | Full          |
| Tour / Departure            | View                  | Full  | Full       | Full         | No         | Restricted | Full          |
| Tour / Departure            | Create / Update       | No    | No         | No           | No         | No         | Full          |
| Tour / Departure            | Activate / Deactivate | No    | No         | No           | No         | No         | Full          |
| Tour Booking                | Create                | No    | Full       | Full         | No         | No         | Full          |
| Tour Booking                | View                  | No    | Restricted | Full         | No         | Restricted | Full          |
| Tour Booking                | Cancel                | No    | Restricted | Full         | No         | No         | Full          |
| Tour Booking                | View manifest         | No    | No         | Full         | No         | Restricted | Full          |
| Tour Booking                | Record attendance     | No    | No         | No           | No         | Restricted | Full          |
| Folio                       | View                  | No    | Restricted | Full         | No         | No         | Full          |
| Folio                       | Add charge            | No    | No         | Full         | Restricted | No         | Full          |
| Folio                       | Adjust charge         | No    | No         | Restricted   | No         | No         | Full          |
| Folio                       | Close                 | No    | No         | Restricted   | No         | No         | Full          |
| Payment                     | Create / Process      | No    | Restricted | Full         | No         | No         | Full          |
| Payment                     | View                  | No    | Restricted | Full         | No         | No         | Full          |
| Payment                     | Refund                | No    | No         | Restricted   | No         | No         | Full          |
| Invoice                     | View                  | No    | Restricted | Full         | No         | No         | Full          |
| Invoice                     | Issue                 | No    | No         | Restricted   | No         | No         | Full          |
| Review                      | View                  | Full  | Full       | Full         | Full       | Full       | Full          |
| Review                      | Create                | No    | Restricted | No           | No         | No         | No            |
| Review                      | Moderate              | No    | No         | No           | No         | No         | Full          |
| Dashboard / Report          | View occupancy        | No    | No         | Restricted   | No         | No         | Full          |
| Dashboard / Report          | View revenue          | No    | No         | No           | No         | No         | Full          |
| Dashboard / Report          | Export report         | No    | No         | No           | No         | No         | Full          |
| Business Date / Night Audit | View                  | No    | No         | Restricted   | No         | No         | Full          |
| Business Date / Night Audit | Run night audit       | No    | No         | No           | No         | No         | Full          |
| Master Data                 | View                  | No    | No         | Restricted   | Restricted | Restricted | Full          |
| Master Data                 | Create / Update       | No    | No         | No           | Restricted | No         | Full          |
| Master Data                 | Activate / Deactivate | No    | No         | No           | Restricted | No         | Full          |

## **5\. System Functionalities**

*\[Provide functionality overview of software system\]*

### **5.1 Screen Inventory**

#### ***a. Screen Flow***

*\[This part shows the system screens and the relationship among screens – see sample below\]*

![][image16]

#### ***b. Screen List***

*\[Fill details of each screen into the table with the columns and sample data as below\]*

| \# | Screen Name   | Feature        | Description                                                                      |
| :-: | :------------ | :------------- | :------------------------------------------------------------------------------- |
| 1 | Sign In       | Authentication | Allows any user to authenticate and reach their role-specific area of the system |
| 2 | User Register | Authentication | Allows a new Candidate to create their own account                               |

### **5.2 External API Inventory**

*\[Fill details of each external API into the table with the columns and sample data as below\]*

| \# | API Name          | Calling Path              | Description                                                                                                    |
| :-: | :---------------- | :------------------------ | :------------------------------------------------------------------------------------------------------------- |
| 1 | Employee sync API | HRM System  → TalentHub  | allows an external HR management system to push employee records and automatically create Interviewer accounts |
| 2 | Outbound webhook  | TalentHub → External HRM | notifies an external system when a Candidate's status changes to HIRED                                         |

### **5.3 Background Job Inventory**

*\[Fill details of each background job into the table with the columns and sample data as below\]*

| \# | Job Name                       | Group     | Description      |
| :-: | :----------------------------- | :-------- | :--------------- |
| 1 | Unlock expired locked accounts | Scheduled | Every 15 minutes |
| 2 | Clean up old audit log entries | Scheduled | Daily at 2:00 AM |

# **II. Functional Requirements**

*\[Provide descriptions about the system’s functions/screens. The screens are grouped by the system features, and even sub-features if needed, and you need to provide the screen layouts (mock-up screens) and relevant specifications if needed. Other functions (background jobs, external APIs) are provided in the last two sections (Background Job Inventory, External API Inventory)\]*

## **1\. Feature Name1**

### **1.1 SubFeature Name1.1**

#### ***1.1.1 Screen/Function Name1***

*\[Content \#1: UI layout (Mockup screen prototype)\]*

*\[Content \#2: brief descriptions of the screen/function, mapped to the relevant use cases\]*

*\[Content \#3: provide further descriptions for the screen’s components/fields using table format below\]*

| Field Name                      | Description                                                              |
| :------------------------------ | :----------------------------------------------------------------------- |
| Field Name1                     | Field description: data type min/max length or value, initial data, etc. |
| Field Name2                     | …                                                                       |
| ***Field Group-Name1*** |                                                                          |
| Field Name3                     | …                                                                       |
| Field Name4                     | …                                                                       |
| ***Field Group-Name2*** |                                                                          |
| …                              | …                                                                       |

#### ***1.1.2 Screen/Function Name2***

…

### **1.2 SubFeature Name1.2**

…

## **2\. User Authentication**

### **2.1 User Register**

…

### **2.2 User Login**

…

## **3\. System Administration**

### **3.1 System Settings**

#### ***3.1.1 Setting List***

![][image17]

This screen allows the Administrator to:

* View Setting List: view list of current master data.
* Filter Setting List: filter master data by data types, statuses
* Search Settings: enter keyword(s) to search master data by their names or values
* Sort Setting List: sort mater data list (ascending, descending) by clicking column headers

On the screen, s/he can also

* Activate/Deactivate Setting: change status of a specific inactive/active master data
* Choose to go to the Setting Details screens for adding new or updating an existing master data by clicking the New Setting or Edit link.

**Field Description**

| Field Name | Description                                                                                                                                    |
| ---------- | :--------------------------------------------------------------------------------------------------------------------------------------------- |
| (1)        | Initial values: all the active setting names with null or blank type Hover the mouse to show the field name: “Setting Type”                  |
| (2)        | Initial values: All Statuses, Active, Inactive (default value “All Status”) Hover the mouse to show the field name: “Setting Status”       |
| (3)        | The change-status action is Activate or Deactivate depending on the current status of the relevant setting (Inactive or Active, respectively). |

#### ***3.1.2 Setting Details***

![][image18]

This screen allows the Administrator to:

* Add New Setting: add new master data.
* Update Setting Details: update details of a specific master data

**Field Description**

| Field Name  | Description                                                             |
| :---------- | :---------------------------------------------------------------------- |
| Name        | Data type: non-digit string, max length of 20 characters                |
| Type        | Initial data values: all active setting names (with null or blank type) |
| Value       | Data type: any string, max length of 100 characters                     |
| Priority    | Data type: a positive integer                                           |
| Description | Data type: any string, max length of 200 characters                     |

### **3.2 User Management**

#### ***3.2.1 User List***

…

#### ***3.2.2 User Details***

…

## **4\. Feature NameN**

…

## **5\. Background Job Inventory**

### **5.1 Unlock Expired Locked Accounts (JOB-01)**

***Trigger***: Scheduled — every 15 minutes

***Purpose***: Automatically unlocks accounts that were locked after failed sign-in attempts, once the lockout duration has elapsed

***Processing steps*****:**

1. Find all accounts with status \= Locked where the lockout timestamp is more than 10 minutes ago.
2. For each account found: reset the failed sign-in count to zero, set status back to Active.
3. Log the number of accounts unlocked in this run.

***Failure behavior*****:**

| Scenario                 | System behavior                                                                                                                                    |
| ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| Database unreachable     | Job retries up to 3 times with 30-second intervals. If still failing, logs a critical error. Accounts remain locked until the next successful run. |
| No locked accounts found | Job completes immediately with no action — this is normal and expected.                                                                           |

### **5.2 Clean Up Old Audit Log Entries (JOB-02)**

***Trigger***: Scheduled — daily at 2:00 AM

***Purpose***: Removes audit log entries older than the configured retention period to prevent unbounded database growth.

***Processing steps:***

1. Determine the configured log retention period (default: 90 days).
2. Find all audit log entries with a timestamp older than the retention threshold.
3. Delete the old entries in batches of up to 5,000 records per run — to avoid locking the database for an extended period.
4. If records remain after one batch, schedule the next batch to run 5 minutes later rather than deleting everything at once.
5. Log the total number of entries deleted and the number of batches processed.

**Failure behavior:**

| Scenario                        | System behavior                                                                                            |
| ------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| Database timeout during delete  | Current batch rolled back. Job logs a warning. Tries again at the next scheduled time. No data corruption. |
| Retention period not configured | Job uses default of 90 days and logs a warning that the setting was not found.                             |

## **6\. External API Inventory**

### **6.1 HTTP Method: URL pattern (API-ID)**

| *URL*               | HTTP method: URL pattern                   |
| :-------------------- | :----------------------------------------- |
| ***Purpose*** | Purpose in one plain-language sentence     |
| ***Caller***  | Who the caller is (which external system)  |
| ***Auth***    | Authentication requirement (yes/no\+ type) |

### **6.2 VnPay Webhook (API-02)**

| *URL*               | POST: /api/v1/commerce/payment/webhook/vnpay                                   |
| :-------------------- | :----------------------------------------------------------------------------- |
| ***Purpose*** | Receives payment confirmation (IPN) from VNPay; triggers access grant creation |
| ***Caller***  | VNPay payment gateway                                                          |
| ***Auth***    | HMAC-SHA512 signature validation                                               |

### **6.3 SePay Webhook (API-03)**

| *URL*               | POST: /api/v1/commerce/payment/webhook/sepay                             |
| :-------------------- | :----------------------------------------------------------------------- |
| ***Purpose*** | Receives payment confirmation from SePay; triggers access grant creation |
| ***Caller***  | SePay payment gateway                                                    |
| ***Auth***    | HMAC signature validation                                                |

# **III. Requirement Appendix**

*\[Provide business rules, common requirements, or other extra requirements information here\]*

## **1\. Business Rules**

*\[Provide common business rules that you must follow. The information can be provided in the table format as the sample below\]*

| GBR-ID | Rule Statement                                                                                                                | Applies To                                               | Rationale                                                     | Enforced By                                                  |
| :----- | :---------------------------------------------------------------------------------------------------------------------------- | :------------------------------------------------------- | :------------------------------------------------------------ | :----------------------------------------------------------- |
| GB-01  | Status changes are one-way and permanent. No status may be reverted to a previous value.                                      | Job posting status, Application status, Interview status | Prevents data integrity loss; maintains clear audit trail.    | The system automatically on every status change              |
| GB-02  | Internal Notes are never visible to Candidates, regardless of how they access the system.                                     | All views accessible to Candidates                       | Allows HR to write candid internal assessments.               | The system automatically on every page and data request      |
| GB-03  | CV files may only be accessed by staff with permission to view the associated Application. Access verified on every download. | All CV file access                                       | Protects Candidates' personal data from unauthorised access.  | The system automatically on every file access request        |
| GB-04  | When a sign-in fails, the message must not reveal whether the username exists or the password was wrong.                      | Sign-in                                                  | Prevents attackers from discovering valid usernames.          | The system automatically on every failed sign-in             |
| GB-05  | A deactivated account cannot sign in, regardless of password correctness.                                                     | Sign-in                                                  | Ensures departed staff lose access immediately.               | The system automatically on every sign-in attempt            |
| GB-06  | An Interviewer may only access Applications they have been explicitly assigned to.                                            | Application access                                       | Maintains pipeline confidentiality; prevents evaluation bias. | The system automatically on every Application access request |

## **2\. System Messages**

| \# | Message code | Message Type               | Context                                                   | Content                                                     |
| :-: | :----------- | :------------------------- | :-------------------------------------------------------- | :---------------------------------------------------------- |
| 1 | MSG01        | In line                    | There is not any search result                            | *No search results.*                                      |
| 2 | MSG02        | In red, under the text box | Input-required fields are empty                           | *The \* field is required.*                               |
| 3 | MSG03        | Toast message              | Updating asset(s) information successfully                | *Update asset(s) successfully.*                           |
| 4 | MSG04        | Toast message              | Adding new asset successfully                             | *Add asset successfully.*                                 |
| 5 | MSG05        | Toast message              | Confirming email of asset hand-over is sent successfully  | *A confirmation email has been sent to {email\_address}.* |
| 6 | MSG08        | In red, under the text box | Input value length\> max length                           | *Exceed max length of {max\_length}.*                     |
| 7 | MSG09        | In line                    | Username or password is not correct when clicking sign-in | *Incorrrect user name or password. Please check again.*   |
| 8 | ..           |                            |                                                           |                                                             |

## **3\. Other Requirements**

…
