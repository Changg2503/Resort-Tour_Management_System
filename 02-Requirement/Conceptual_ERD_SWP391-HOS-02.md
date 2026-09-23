# Conceptual ERD & Business Data Dictionary

**Project:** PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)  
**Document code:** Conceptual_ERD_SWP391-HOS-02  
**Source documents:** `SWP391-HOS-02.md`, `SWP391-HOS-02-UCS.md`  
**Level:** Conceptual ERD - entities, relationships, and business attributes only. No physical data types.

## 1. Conceptual ERD

PlantUML source: [Conceptual_ERD_SWP391-HOS-02.puml](Conceptual_ERD_SWP391-HOS-02.puml)

Render the linked `.puml` file with any PlantUML-compatible viewer to view the pink conceptual ERD with shadow styling.

## 2. Design Notes

- The ERD focuses on business concepts rather than physical database design.
- Attributes intentionally do not include data types.
- Payment Gateway, Email/SMS Service, and Weather/Map API are external systems, so they are represented through business records such as `Payment`, `Notification`, and tour location/weather-related attributes rather than as core persisted master entities.
- `Guest Folio` is modeled as the central operational ledger for charge-to-room and checkout consolidation.
- `Folio Charge` normalizes room, F&B, tour, and other charges before they become invoice line items.
- Concurrency rules are captured conceptually on `Room Booking` and `Table Reservation`.

## 3. Business Data Dictionary

### User Account

| Attribute | Business Meaning |
|---|---|
| Account ID | Unique business identifier for a login account. |
| Email | Email used for registration, login, verification, and notifications. |
| Password Credential | Secure credential used to authenticate the user. |
| Account Status | Lifecycle state such as pending verification, active, locked, inactive, or anonymized. |
| Verification Status | Indicates whether email or OTP verification has been completed. |
| Created Date | Date when the account was created. |
| Last Login | Most recent successful login time. |

### Role

| Attribute | Business Meaning |
|---|---|
| Role ID | Unique identifier for a system role. |
| Role Name | Named responsibility such as Guest, Receptionist, F&B Staff, Tour Guide, or Manager. |
| Role Description | Business explanation of the role. |
| Permission Scope | Functional areas and actions allowed for the role. |

### Guest Profile

| Attribute | Business Meaning |
|---|---|
| Guest ID | Unique identifier for a resort customer. |
| Full Name | Legal or preferred name of the guest. |
| Phone | Contact number for booking and service communication. |
| Address | Guest address used for profile and residency-related needs. |
| Date of Birth | Guest birth date required for profile and temporary residence declaration. |
| Nationality | Guest nationality required during check-in. |
| ID or Passport Number | Identity document number collected for check-in and legal compliance. |
| Encrypted Identity Document | Protected uploaded ID/passport image or file. |
| Profile Status | Current state of the guest profile, including active or anonymized. |

### Staff Profile

| Attribute | Business Meaning |
|---|---|
| Staff ID | Unique identifier for a resort employee. |
| Full Name | Staff member name. |
| Phone | Staff contact number. |
| Staff Role | Operational role assigned by an admin. |
| Employment Status | Whether the staff account is active, inactive, or deactivated. |

### Consent Record

| Attribute | Business Meaning |
|---|---|
| Consent ID | Unique identifier for a guest consent decision. |
| Consent Purpose | Business purpose such as account registration or sensitive ID/passport processing. |
| Consent Version | Version of the consent terms accepted or rejected. |
| Consent Decision | Guest decision, such as accepted or declined. |
| Consent Timestamp | Time when the consent decision was recorded. |

### Data Deletion Request

| Attribute | Business Meaning |
|---|---|
| Deletion Request ID | Unique identifier for a right-to-deletion request. |
| Request Status | Processing state such as requested, verified, rejected, or completed. |
| Requested Date | Date when the guest submitted the request. |
| Verified Date | Date when eligibility was verified. |
| Completion Date | Date when personal data was deleted or anonymized. |
| Retention Note | Explanation of transaction data retained in anonymized form for accounting/legal purposes. |

### Room Category

| Attribute | Business Meaning |
|---|---|
| Room Category ID | Unique identifier for a room type sold to guests. |
| Name | Commercial room category name. |
| Description | Guest-facing room category description. |
| Maximum Guests | Maximum number of guests allowed for the category. |
| Price per Night | Standard nightly rate used in room charge calculation. |
| Amenities | Facilities and features included in the category. |
| Images | Room category images for search and booking. |
| Active Status | Whether the category can currently be sold. |

### Room

| Attribute | Business Meaning |
|---|---|
| Room ID | Unique identifier for a physical room. |
| Room Number | Operational room number used by front desk and guests. |
| Floor | Physical floor or location in the resort. |
| Room Status | Current availability state such as available, occupied, needs cleaning, or maintenance. |
| Housekeeping State | Cleaning state following the guest cycle. |
| Maintenance Note | Operational note when the room is unavailable or under maintenance. |

### Room Booking

| Attribute | Business Meaning |
|---|---|
| Room Booking ID | Unique identifier for a guest room reservation. |
| Check-in Date | Planned arrival date. |
| Check-out Date | Planned departure date. |
| Guest Count | Number of guests covered by the booking. |
| Total Nights | Number of billable nights. |
| Deposit Amount | Deposit collected to confirm the reservation. |
| Booking Status | Reservation state such as pending payment, confirmed, checked-in, checked-out, or cancelled. |
| Cancellation Status | Whether cancellation has been requested, accepted, or denied. |
| Cancellation Reason | Business reason supplied for cancellation. |

### Room Assignment

| Attribute | Business Meaning |
|---|---|
| Room Assignment ID | Unique identifier for the assignment of a physical room to a booking. |
| Assigned At | Time when the receptionist assigned the room. |
| Check-in Time | Actual time the guest checked in. |
| Check-out Time | Actual time the guest checked out. |
| Assignment Status | Whether the assignment is active, completed, or changed. |

### Guest Folio

| Attribute | Business Meaning |
|---|---|
| Folio ID | Unique identifier for the guest stay ledger. |
| Folio Status | Whether the folio is open, under review, settled, or closed. |
| Opened At | Time when the folio is created at check-in. |
| Closed At | Time when the folio is closed after checkout settlement. |
| Balance Status | Indicates whether the folio has outstanding charges. |

### Temporary Residence Declaration

| Attribute | Business Meaning |
|---|---|
| Declaration ID | Unique identifier for temporary residence reporting. |
| Declaration Date | Business date of the declaration. |
| Full Name | Guest name used for reporting. |
| Date of Birth | Guest birth date used for reporting. |
| Nationality | Guest nationality used for reporting. |
| ID or Passport Number | Identity number used for legal declaration. |
| Submission Status | Status of preparation or submission to local authority process. |

### Restaurant Outlet

| Attribute | Business Meaning |
|---|---|
| Outlet ID | Unique identifier for a restaurant, bar, lounge, or room-service outlet. |
| Outlet Name | Business name of the outlet. |
| Service Area | Area served by the outlet. |
| Operating Hours | Time window when the outlet accepts reservations or orders. |
| Active Status | Whether the outlet is currently operating. |

### Menu Item

| Attribute | Business Meaning |
|---|---|
| Menu Item ID | Unique identifier for a sellable F&B item. |
| Name | Name displayed on the menu. |
| Category | Menu grouping such as appetizer, main, dessert, or drink. |
| Price | Selling price used in order totals. |
| Description | Guest-facing description. |
| Images | Menu item images. |
| Availability Status | Whether the item is available or out of stock. |

### Dining Table

| Attribute | Business Meaning |
|---|---|
| Table ID | Unique identifier for a physical dining table. |
| Table Number | Table number used by host and service staff. |
| Zone | Dining area such as indoor, terrace, poolside, or lounge. |
| Capacity | Number of guests the table can seat. |
| Table Status | Operational state such as available, occupied, reserved, cleaning, or unavailable. |

### Table Reservation

| Attribute | Business Meaning |
|---|---|
| Table Reservation ID | Unique identifier for a dining table reservation. |
| Reservation Date | Date of the dining reservation. |
| Slot Start | Start of the reserved dining time slot. |
| Slot End | End of the reserved dining time slot. |
| Party Size | Number of diners. |
| Contact Name | Name used to identify the party on arrival. |
| Contact Phone | Phone used to confirm or find the reservation. |
| Note | Guest or staff notes for the reservation. |
| Reservation Status | Lifecycle state such as confirmed, seated, completed, cancelled, or no-show. |
| Active Slot Flag | Business flag indicating whether the table slot is still held. |

### Food Order

| Attribute | Business Meaning |
|---|---|
| Food Order ID | Unique identifier for a food or room-service order. |
| Order Number | Human-readable number shown to kitchen and staff. |
| Order Time | Time when the guest placed the order. |
| Delivery Room Number | Room where the order should be delivered. |
| Special Notes | Guest instructions for preparation or delivery. |
| Order Status | Operational state such as pending, cooking, delivered, or cancelled. |
| Payment Method | How the order is paid, such as direct payment or charge to room. |
| Payment Status | Whether the order is unpaid, pending on folio, or paid. |
| Total Amount | Business total of the order. |

### Food Order Item

| Attribute | Business Meaning |
|---|---|
| Food Order Item ID | Unique identifier for one menu item within a food order. |
| Quantity | Number of portions ordered. |
| Unit Price | Price used for one portion at the time of ordering. |
| Line Amount | Business amount for the order line. |
| Item Note | Specific note for this menu item. |

### Kitchen Order Ticket

| Attribute | Business Meaning |
|---|---|
| KOT ID | Unique identifier for the kitchen workflow ticket. |
| KOT Status | Kitchen state such as pending, preparing, or served/delivered. |
| Created Time | Time when the ticket was created. |
| Cooking Start Time | Time when preparation started. |
| Delivered Time | Time when the order was delivered or served. |
| Completion Note | Staff note when the ticket is completed. |

### Tour Catalog

| Attribute | Business Meaning |
|---|---|
| Tour ID | Unique identifier for a tour or activity product. |
| Title | Guest-facing tour name. |
| Itinerary | Schedule and activity description. |
| Duration | Expected length of the tour. |
| Price per Person | Price used to calculate tour booking total. |
| Maximum Participants | Capacity limit for each schedule. |
| Safety Warnings | Mandatory guest safety information. |
| Insurance Info | Insurance inclusion details. |
| Refund Policy | Cancellation and refund policy shown to guests. |
| Location | Tour location used for maps and weather. |
| Images | Tour images. |
| Active Status | Whether the tour is currently bookable. |

### Tour Schedule

| Attribute | Business Meaning |
|---|---|
| Tour Schedule ID | Unique identifier for a tour occurrence on a specific date/time. |
| Tour Date | Date when the tour runs. |
| Start Time | Planned start time. |
| Meeting Point | Where attendees gather before the tour. |
| Available Slots | Remaining participant capacity. |
| Schedule Status | Whether the schedule is open, full, completed, or cancelled. |

### Tour Booking

| Attribute | Business Meaning |
|---|---|
| Tour Booking ID | Unique identifier for a guest tour reservation. |
| Booking Date | Date when the booking was made. |
| Number of Participants | Number of attendees covered by the booking. |
| Total Price | Total charge for the tour booking. |
| QR Ticket | Ticket token sent to the guest for attendance verification. |
| Attendance Status | Whether the guest has attended or been checked in by the guide. |
| Payment Method | Direct payment or charge-to-room. |
| Payment Status | Payment state for the tour booking. |
| Booking Status | Business state such as confirmed, completed, or cancelled. |

### Review

| Attribute | Business Meaning |
|---|---|
| Review ID | Unique identifier for a guest review. |
| Service Type | Service being reviewed, such as stay, tour, or other eligible service. |
| Star Rating | Guest rating from 1 to 5. |
| Written Review | Text feedback submitted by the guest. |
| Optional Photos | Guest-uploaded photos attached to the review. |
| Review Status | Moderation state such as visible or hidden. |
| Submitted Date | Date the review was submitted. |
| Moderated Date | Date the review was hidden or displayed by admin. |

### Folio Charge

| Attribute | Business Meaning |
|---|---|
| Charge ID | Unique identifier for a charge posted to a guest folio. |
| Charge Source | Origin of the charge, such as room, food order, tour booking, or other service. |
| Charge Description | Guest-readable description of the charge. |
| Revenue Department | USALI revenue classification such as Rooms, F&B, or Tours. |
| Charge Amount | Amount to be settled during checkout. |
| Charge Status | Whether the charge is pending, disputed, settled, or voided. |
| Posted At | Time when the charge was posted to the folio. |

### Consolidated Invoice

| Attribute | Business Meaning |
|---|---|
| Invoice ID | Unique identifier for the final checkout invoice. |
| Invoice Number | Human-readable invoice number. |
| Invoice Date | Date the invoice is generated. |
| Room Charges | Total room revenue included in the invoice. |
| Food Charges | Total F&B charges included in the invoice. |
| Tour Charges | Total tour/activity charges included in the invoice. |
| Other Charges | Additional stay charges such as late checkout or minibar. |
| Deposit Deduction | Deposit already paid and deducted from the final balance. |
| VAT Amount | Tax amount included in the invoice. |
| Grand Total | Final amount payable by the guest. |
| Invoice Status | State such as unpaid, paid, adjusted, or cancelled. |

### Invoice Line Item

| Attribute | Business Meaning |
|---|---|
| Invoice Line ID | Unique identifier for one line on the consolidated invoice. |
| Line Description | Description shown to guest and receptionist. |
| Revenue Department | Revenue category used for reporting. |
| Quantity | Business quantity represented by the line. |
| Unit Price | Price used for one unit on the line. |
| Line Amount | Total amount for the line item. |

### Payment

| Attribute | Business Meaning |
|---|---|
| Payment ID | Unique identifier for a payment or refund transaction. |
| Payment Purpose | Purpose such as room deposit, final checkout, direct tour payment, or refund. |
| Payment Method | Cash, credit card, e-wallet, VNPay, Stripe, or other supported method. |
| Payment Amount | Amount processed. |
| Payment Status | Transaction state such as pending, successful, failed, refunded, or timed out. |
| Gateway Reference | Reference returned by the payment gateway when applicable. |
| Paid At | Time when the payment was completed. |
| Refund Status | Refund state for cancellation or failed-service cases. |

### Daily Occupancy Snapshot

| Attribute | Business Meaning |
|---|---|
| Occupancy Snapshot ID | Unique identifier for a daily occupancy metric record. |
| Business Date | Night-audit date for the metric. |
| Rooms Sold | Number of occupied or sold rooms for the business date. |
| Rooms Available | Number of rooms available for sale. |
| Occupancy Rate | Rooms sold divided by rooms available. |
| Average Daily Rate | Average room revenue per sold room. |
| RevPAR | Revenue per available room. |

### Financial Report

| Attribute | Business Meaning |
|---|---|
| Report ID | Unique identifier for an exported report. |
| Reporting Period | Month or custom period covered by the report. |
| Report Format | Export format such as Excel or PDF. |
| Total Revenue | Total paid revenue for the reporting period. |
| Rooms Revenue | Revenue classified under Rooms. |
| Food and Beverage Revenue | Revenue classified under F&B. |
| Tours Revenue | Revenue classified under Tours/Activities. |
| Outstanding Charges | Unpaid or unsettled charges at reporting time. |
| Exported At | Time the manager exported the report. |

### Notification

| Attribute | Business Meaning |
|---|---|
| Notification ID | Unique identifier for a sent or attempted message. |
| Recipient | Guest or staff recipient. |
| Channel | Email, SMS, or other supported communication channel. |
| Template | Message template used. |
| Message Purpose | Verification, booking confirmation, QR ticket, invoice, or deletion confirmation. |
| Delivery Status | Whether the message was sent, failed, or retried. |
| Sent At | Time the notification was sent. |

### Audit Log

| Attribute | Business Meaning |
|---|---|
| Audit Log ID | Unique identifier for an audit event. |
| Actor | User account or system component that performed the action. |
| Business Action | Action performed, such as create booking, update room status, or process payment. |
| Target Entity | Business record affected by the action. |
| Action Time | Time when the action occurred. |
| Result | Outcome such as success, failure, or rejected. |
| Detail | Business context for traceability and compliance. |

## 4. Relationship Dictionary

| Relationship | Business Meaning |
|---|---|
| User Account - Role | Each account is assigned a role that controls access scope. |
| User Account - Guest Profile | A guest login may own one guest profile. |
| User Account - Staff Profile | A staff login may own one staff profile. |
| Guest Profile - Consent Record | Guests may grant or reject multiple consent purposes over time. |
| Guest Profile - Data Deletion Request | Guests may submit deletion/anonymization requests after settling obligations. |
| Room Category - Room | A room category groups many physical rooms. |
| Guest Profile - Room Booking | A guest may make many room bookings. |
| Room Category - Room Booking | A booking is made against a selected room category. |
| Room Booking - Room Assignment | A booking may receive one or more physical room assignments. |
| Room - Room Assignment | A physical room may be assigned over many stays across time. |
| Room Booking - Guest Folio | Check-in opens a folio for the room booking. |
| Room Booking - Temporary Residence Declaration | Check-in requires residence declaration data for the stay. |
| Restaurant Outlet - Menu Item | An outlet offers many menu items. |
| Restaurant Outlet - Dining Table | An outlet contains many dining tables. |
| Guest Profile - Table Reservation | A guest may create table reservations. |
| Dining Table - Table Reservation | A dining table may be reserved for many non-overlapping slots. |
| Room Booking - Table Reservation | A table reservation may be linked to an in-house stay. |
| Guest Profile - Food Order | A guest may place many food orders. |
| Room Booking - Food Order | A checked-in stay may receive room-service food orders. |
| Food Order - Food Order Item | A food order contains one or more ordered menu lines. |
| Menu Item - Food Order Item | A menu item may appear in many food order lines. |
| Food Order - Kitchen Order Ticket | Each food order creates a kitchen workflow ticket. |
| Tour Catalog - Tour Schedule | A tour product may have many scheduled occurrences. |
| Tour Schedule - Tour Booking | A tour schedule accepts multiple guest bookings up to capacity. |
| Guest Profile - Tour Booking | A guest may book many tours. |
| Staff Profile - Tour Schedule | A tour guide may be assigned to scheduled tours. |
| Room Booking - Tour Booking | A tour booking may be charged to an in-house room booking. |
| Guest Profile - Review | A guest may write reviews for eligible completed services. |
| Room Booking - Review | A completed stay may be reviewed. |
| Tour Booking - Review | A completed tour may be reviewed. |
| Guest Folio - Folio Charge | A folio collects charges during the stay. |
| Food Order - Folio Charge | A delivered charge-to-room food order posts a folio charge. |
| Tour Booking - Folio Charge | A charge-to-room tour booking posts a folio charge. |
| Room Booking - Folio Charge | Room stay charges are posted to the folio. |
| Guest Folio - Consolidated Invoice | Checkout settles the folio into a consolidated invoice. |
| Consolidated Invoice - Invoice Line Item | An invoice is made of detailed line items by revenue source. |
| Consolidated Invoice - Payment | An invoice may be settled through one or more payments. |
| Room Booking - Payment | A room booking has deposit payment and possibly refund transactions. |
| Room Category - Daily Occupancy Snapshot | Occupancy metrics may be summarized by room category. |
| Consolidated Invoice - Financial Report | Paid invoices feed revenue dashboards and exported reports. |
| Daily Occupancy Snapshot - Financial Report | Night-audit occupancy metrics feed financial reports. |
| User Account - Notification | Accounts receive email/SMS notifications. |
| Room Booking - Notification | Booking events trigger confirmations and invoice emails. |
| Tour Booking - Notification | Tour bookings trigger QR ticket notifications. |
| Consolidated Invoice - Notification | Final invoices trigger digital invoice delivery. |
| User Account - Audit Log | User actions are recorded for compliance and traceability. |

## 5. Key Business Rules Reflected in the ERD

| Rule | ERD Impact |
|---|---|
| Double-booking prevention for rooms | `Room Booking` and `Room Assignment` must prevent overlapping stays for the same physical room. |
| Strict table concurrency | `Table Reservation` must prevent duplicate active slots for the same dining table, date, and time slot. |
| Consolidated checkout billing | `Guest Folio`, `Folio Charge`, `Consolidated Invoice`, and `Payment` ensure room, F&B, tour, and other charges are settled before checkout. |
| Charge-to-room | `Food Order` and `Tour Booking` may post `Folio Charge` records linked to an in-house `Room Booking`. |
| KOT workflow | Every `Food Order` creates a `Kitchen Order Ticket` for pending, cooking/preparing, and delivered/served status tracking. |
| Data protection and deletion | `Consent Record` and `Data Deletion Request` support explicit consent and anonymization workflows. |
| Temporary residence compliance | `Temporary Residence Declaration` captures required check-in identity fields. |
| Tour compliance | `Tour Catalog` carries safety warnings, insurance information, and refund policy. |
| USALI revenue classification | `Folio Charge`, `Invoice Line Item`, and `Financial Report` classify revenue by Rooms, F&B, and Tours. |
| Night audit reporting | `Daily Occupancy Snapshot` supports occupancy rate, ADR, RevPAR, and monthly financial reports. |
