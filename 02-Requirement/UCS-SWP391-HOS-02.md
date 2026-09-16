# Use Case Specification (UCS)

**Project Title**: PhucNguyen Resort & Tour Hub
**Document Code**: UCS-SWP391-HOS-02

## 1. Actors Description
1. **Guest (Customer)**: The end-user who creates an account, books rooms, reserves restaurant tables, books tours, and views their consolidated bill.
2. **Receptionist**: Manages check-in/check-out processes, verifies guest identities, and processes final payments.
3. **F&B Staff (Service Staff)**: Service staff in the restaurant who manages food orders and table reservations.
4. **Tour Guide (Service Staff)**: Service staff who manages tour attendee lists.
5. **System Manager (Admin)**: Manages master data, staff accounts, system configurations, and views financial/occupancy dashboards.

## 2. Use Case List
| Module | ID | Use Case Name | Primary Actor |
|---|---|---|---|
| M1 | UC01 | Register & Login | Guest |
| M1 | UC02 | Manage Profile | Guest |
| M1 | UC03 | Manage Staff Accounts | Admin |
| M1 | UC04 | Manage Master Data | Admin |
| M1 | UC05 | Request Data Deletion | Guest |
| M2 | UC06 | Search Rooms | Guest |
| M2 | UC07 | Book Room & Pay Deposit | Guest |
| M2 | UC08 | View Front Desk Dashboard | Receptionist |
| M2 | UC09 | Check-In / Check-Out | Receptionist |
| M2 | UC10 | Update Room Status | Receptionist |
| M3 | UC11 | Order Food to Room | Guest |
| M3 | UC12 | Reserve Table | Guest |
| M3 | UC13 | Manage Food Orders | F&B Staff |
| M3 | UC14 | Charge to Room | F&B Staff |
| M4 | UC15 | Browse Tours | Guest |
| M4 | UC16 | Book Tour | Guest |
| M4 | UC17 | View Tour Manifest | Tour Guide |
| M4 | UC18 | Submit Review | Guest |
| M4 | UC19 | Moderate Reviews | Admin |
| M5 | UC20 | Generate Consolidated Invoice | Receptionist |
| M5 | UC21 | Process Final Payment | Receptionist |
| M5 | UC22 | View Occupancy Dashboard | Admin |
| M5 | UC23 | View Revenue Dashboard | Admin |
| M5 | UC24 | Export Financial Report | Admin |

## 3. Use Case Specifications
*(Below is the detailed specification for key core use cases based on business constraints)*

### UC07: Book Room & Pay Deposit
- **Actor**: Guest
- **Pre-condition**: Guest has logged in and searched for a room (UC06).
- **Main Flow**:
  1. Guest selects a specific room type and date range.
  2. System checks strict concurrency to prevent double-booking.
  3. System calculates the total amount and deposit required.
  4. Guest confirms and pays the deposit via Payment Gateway API (Stripe/VNPay).
  5. System records the transaction and sends a booking confirmation via Email API.
- **Post-condition**: Booking is confirmed, and room availability is updated.

### UC09: Check-In / Check-Out
- **Actor**: Receptionist
- **Pre-condition**: Guest arrives at the property or is ready to leave.
- **Main Flow (Check-in)**:
  1. Receptionist finds the booking in the system.
  2. Receptionist verifies ID/Passport and inputs mandatory details per Law on Residence.
  3. System allocates a physical room and updates status to "Occupied".
- **Main Flow (Check-out)**:
  1. Receptionist initiates the check-out process.
  2. System checks the Consolidated Billing Constraint (verifies no unpaid food or tours).
  3. Receptionist triggers UC20 (Generate Invoice).
  4. System updates room status to "Vacant/Dirty".
- **Post-condition**: Guest is checked in or checked out successfully.

### UC14: Charge to Room
- **Actor**: F&B Staff
- **Pre-condition**: Guest is actively checked-in (Occupied).
- **Main Flow**:
  1. Guest orders food at the restaurant.
  2. F&B Staff selects "Charge to Room" and enters the Guest's room number.
  3. System validates that the room is currently occupied by the Guest.
  4. System links the `Food_Order_ID` to the `Room_Booking_ID` (Guest_Folio).
- **Post-condition**: The meal cost is added to the Guest's consolidated bill.

### UC20: Generate Consolidated Invoice
- **Actor**: Receptionist
- **Pre-condition**: Guest is checking out.
- **Main Flow**:
  1. Receptionist requests final check-out.
  2. System automatically aggregates all charges: Room Cost + Unpaid Food Orders (UC14) + Unpaid Tour Bookings.
  3. System deducts the previously paid deposit.
  4. System generates the final Consolidated Invoice.
- **Post-condition**: A final invoice is ready for the Receptionist to collect payment (UC21).
