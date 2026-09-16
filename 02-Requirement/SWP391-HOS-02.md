**SOFTWARE DEVELOPMENT PROJECT SPECIFICATION**&nbsp;

**Course:** Software Development Project (SWP391) | **Group Size:** 5 Students | **Project Code: SWP391\-HOS\-02**| **Lecturer**: ManhNC5@fpt.edu.vn |&nbsp;

**Project Title: PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)**&nbsp;

**Domain Application:** Hospitality, Food & Beverage (F\&B), Tourism, E\-Commerce&nbsp;

**1\. Problem Statement**&nbsp;

Managing a modern luxury resort involves coordinating multiple disjointed services: Room Accommodations, On\-site Dining (Restaurants), and Local Tour/Activity Bookings. Traditionally, resorts use separate software for front\-desk operations, Point\-of\-Sale (POS) for restaurants, and manual spreadsheets for tour bookings. This&nbsp;

fragmentation leads to double\-bookings, lost revenue, poor customer experience (guests having to pay separately for every service), and data security vulnerabilities.&nbsp;

**PhucNguyen Resort & Tour Hub** is proposed to solve this by providing an "All\-in\-One" integrated web platform. It allows Guests to book rooms, order food to their&nbsp;

rooms, and schedule tours through a single portal, while providing Resort Staff with a centralized dashboard to manage operations and generate a consolidated final&nbsp;

invoice upon checkout.&nbsp;

**2\. Third\-Party Tool Interface**&nbsp;

To ensure industry standards, the system must integrate the following external APIs (simulated or real):&nbsp;

1\. **Payment Gateway API (Stripe / VNPay Sandbox)**:&nbsp;

**• Function:** To securely process online deposits for room bookings and handle final checkout payments.&nbsp;

2\. **Email/SMS Service API (SendGrid/ Twilio)**:&nbsp;

**• Function:** To automatically send booking confirmations, QR code tickets for tours, and digital invoices to guests.&nbsp;

3\. **Weather / Map API (OpenWeather / Google Maps)**:&nbsp;

**Function:** Display real\-time weather forecasts and interactive maps for outdoor Tour/Activity packages.&nbsp;

**3\. External Entity Specification (Actors)**&nbsp;

1\. **Guest (Customer):** The end\-user who creates an account, books rooms, reserves restaurant tables, books tours, and views their consolidated bill.&nbsp;

2\. **Receptionist (Front Desk):** Manages check\-in/check\-out processes, verifies guest identities, and processes final payments.&nbsp;

3\. **Service Staff (F\&B / Tour Guide):** Updates the status of food orders (Kitchen \-\> Served) or manages tour attendee lists.&nbsp;

4\. **System Manager (Admin):** Manages the master data (Rooms, Menu items, Tour catalogs, Staff accounts) and views financial/occupancy dashboards.&nbsp;

**4\. Use Cases / User Stories (Distributed into 5 Modules)**&nbsp;

*This project is architected into 5 independent but interconnected modules. Each student must take ownership of one module (Full\-stack: DB \-\> DAO* \-*\> Controller*&nbsp;

**Module 1: Auth**, **Profiles & Master Data (Assigned to Student 1\)**&nbsp;

**• UC01:** As a guest, I want to register, verify my email, and securely log in.&nbsp;

**• UC02:** As a Guest, I want to manage my profile and upload my ID/Passport information (Requires explicit consent per Decree 356/2025).&nbsp;

**• UC03:** As an Admin, I want to manage staff accounts and assign roles (Receptionist, F\&B Staff, Manager).&nbsp;

**• UC04:** As an Admin, I want to manage Room Categories, Restaurant Menus, and Tour Catalogs (CRUD operations with image uploads).&nbsp;

**• UC05:** As a Guest, I want to execute my "Right to Deletion" (Article 5, Decree 356/2025) to request the system to erase my personal data after my stay.&nbsp;

**Module 2: Room Reservation & Front Desk \- CORE 1 (Assigned to Student 2)**&nbsp;

**• UC06:** As a Guest, I want to search for available rooms by date range, guest count, and room type.&nbsp;

**• UC07:** As a Guest, I want to book a room and pay a deposit securely.&nbsp;

**• UC08:** As a Receptionist, I want to view a daily dashboard of expected arrivals and departures.&nbsp;

**• UC09:** As a Receptionist, I want to perform Check\-In for a guest (allocating a specific physical room number) and Check\-Out.&nbsp;

**• UC10:** As a Receptionist, I want to update physical room statuses (e.g., Available, Occupied, Needs Cleaning, Maintenance).&nbsp;

**Module 3: Restaurant POS & Room Service \- CORE 2 (Assigned to Student 3\)**&nbsp;

**• UC11:** As a Guest (checked\-in), I want to browse the restaurant menu and place a food order to be delivered to my room.&nbsp;

**• UC12:** As a Guest, I want to reserve a dining table for a specific date, time, and party size.&nbsp;

**• UC13:** As F\&B Staff, **I** want to view a real\-time list of incoming food orders and update their status (Pending \-\> Cooking \-\> Delivered).&nbsp;

**• UC14:** As F\&B Staff, I want to attach the cost of a restaurant meal directly to a checked\-in Guest's room bill (Charge to Room).&nbsp;

**Module 4: Tour Booking & Feedback System (Assigned to Student 4\)**&nbsp;

**• UC15:** As a Guest, I want to browse local tours/activities, view itineraries, and check weather forecasts.&nbsp;

**• UC16:** As a Guest, I want to book a tour for a specific date and specify the number of participants.&nbsp;

**• UC17:** As a Tour Guide, I want to view the manifest (attendee list) for my assigned tours today.&nbsp;

\-*\> UI)*.&nbsp;

**• UC18:** As a Guest, after checking out or completing a tour, I want to submit a 5\-star rating and written review.&nbsp;

**• UC19:** As an Admin, I want to moderate guest reviews (Hide/Display) on the public portal.&nbsp;

**Module 5: Consolidated Billing & Dashboards (Assigned to Student 5 \- The Integrator)**&nbsp;

• **UC20:** As a Receptionist, during Check\-Out, I want the system to automatically generate a **Consolidated Invoice** that sums up the Room Cost, unpaid Food Orders, and unpaid Tour Bookings.&nbsp;

**• UC21:** As a Receptionist, I want to process the final payment (Cash/Credit) and mark the Consolidated Invoice as "Paid".&nbsp;

**UC22:** As a Manager, I want to view a visual dashboard showing the "Room Occupancy Rate" (%) for the current month.&nbsp;

**• UC23:** As a Manager, I want to view a Revenue Dashboard breaking down income by source (Rooms vs. F\&B vs. Tours).&nbsp;

• **UC24:** As a Manager, **I** want to export the monthly financial report to an Excel/PDF file.&nbsp;

**5\. Business Rules (Strict Constraints)**&nbsp;

1\. **Strict Concurrency (Double\-Booking Prevention):** The system MUST guarantee that a specific room or a specific restaurant table cannot be booked by two&nbsp;

different guests for overlapping dates/times.&nbsp;

2\. **Consolidated Billing Constraint:** A guest **CANNOT** be checked out (UC09) if they have unpaid food orders (UC14) or tour bookings attached to their room. All&nbsp;

outstanding charges must be settled into the Final Invoice (UC20).&nbsp;

3\. **Cancellation Policy:** Room deposits are 100% refundable if canceled \> 48 hours before the check\-in date. No refund is issued if canceled within 48 hours.&nbsp;

**6\. References & Domain Knowledge (Mandatory Research for Students)**&nbsp;

*To build a realistic and industry\-standard Property Management System (PMS) and Point of Sale (POS) integrated platform, students must research the following*&nbsp;

*business domain operations and legal frameworks. Your Database and Workflow designs must reflect these standards*.&nbsp;

**A. Legal Compliance & Data Protection (Tuân thủ Pháp lý & Bảo mật)**&nbsp;

1\. **Vietnam Decree 356/2025/ND\-CP on Personal Data Protection (Effective Jan 1**, **2026\)**:&nbsp;

**• Focus Area:** Handling Guest IDs, Passports, and payment info.&nbsp;

•&nbsp;

**Application (Module 1):** Strict compliance with Article 4 (Sensitive Data), Article 5 (Right to Deletion), and Article 6 (Explicit Consent). Passports must be encrypted. Guests must have a UI button to request data anonymization after check\-out.&nbsp;

2\. **Law on Residence 2020 (Luật Cư trú 2020\) & Circular 55/2021/TT\-BCA**:&nbsp;

**• Focus Area:** Regulations on declaring temporary residence (Khai báo tạm trú) for domestic and foreign guests at lodging establishments.&nbsp;

•&nbsp;

**Application (Module 2):** The Check\-in process must enforce the collection of required fields (Full name, DOB, ID/Passport number, Nationality) so the Hotel&nbsp;

Manager can export a daily report to submit to the local police (Công an phường/xã).&nbsp;

3\. **Vietnam Law on Tourism 2017 (Luật Du lịch 2017\)**:&nbsp;

**• Focus Area**: Chapter VI \- Rights and obligations of tourism service providers.&nbsp;

•&nbsp;

**Application (Module 4):** Tour itineraries must display mandatory safety warnings, insurance inclusions, and clear refund policies.&nbsp;

**B. Hotel & Front Office Operations (Nghiệp vụ Tiền sảnh & Lưu trú)**&nbsp;

4\. **The Guest Cycle (AHLEI \- American Hotel & Lodging Educational Institute)**:&nbsp;

\*&nbsp;

\*&nbsp;

**Focus Area:** The 4 stages of a guest's stay: *Pre\-arrival → Arrival (Check\-in)* → *Occupancy → Departure (Check\-out)*.&nbsp;

**Application (Module 2 & 5):** Students must map their Use Cases strictly to this cycle. For example, a room's state machine must logically flow: Vacant/Clean →&nbsp;

Occupied/Clean → Occupied/Dirty → Vacant/Dirty → (Housekeeping) → Vacant/Clean.&nbsp;

5\. **Vietnam National Standard for Hotels (TCVN 4391:2015)**:&nbsp;

\* **Focus Area:** Classification and requirements for 4\-star and 5\-star resorts.&nbsp;

**\***&nbsp;

**Application (All Modules):** Guides the database seeding and master data. A 5\-star resort system must have functionalities to support Room Service (24/7), Spa,&nbsp;

multiple F\&B outlets, and Concierge tours.&nbsp;

**C. F\&B and Restaurant Operations (Nghiệp vụ Nhà hàng & POS)**&nbsp;

6\. **KOT (Kitchen Order Ticket) Workflow**:&nbsp;

**\***&nbsp;

\***Focus Area:** The universal operational flow of ordering food in a restaurant.&nbsp;

**Application (Module 3):** When a guest orders food, the database must instantly create a KOT record with status Pending. The Kitchen UI dashboard updates it to&nbsp;

Preparing, and Service Staff updates it to Served. Without this state\-tracking, the POS module is invalid.&nbsp;

7\. **Charge\-to\-Room (Folio Integration) Concept**:&nbsp;

\* **Focus Area:** The mechanism where a guest signs a bill at the restaurant, and the POS system pushes the debt to the PMS (Front Desk) system.&nbsp;

\*&nbsp;

**Application (Module 3 & 5):** The database must have a Guest\_Folio table linking the Food\_Order\_ID to the Room Booking\_ID.&nbsp;

**D. Hospitality Finance & Reporting (Nghiệp vụ Kế toán Khách sạn)**&nbsp;

8\. **USALI (Uniform System of Accounts for the Lodging Industry)**:&nbsp;

\* **Focus Area:** The global standard for hotel accounting and financial reporting.&nbsp;

**\***&nbsp;

**Application (Module 5):** The system's revenue dashboard must categorize income correctly into "Operating Departments": *Rooms Revenue, Food* & *Beverage*&nbsp;

*Revenue,* and *Minor Operated Departments* (Tours/Activities).&nbsp;

9\. **The Night Audit Process:**&nbsp;

\* **Focus Area:** The end\-of\-day accounting process that rolls over the business date and posts room charges to guest folios.&nbsp;

\*&nbsp;

**Application (Module 5):** Students should simulate a "Daily Closing" function that calculates total occupancy rates and finalizes unpaid bills for the day.&nbsp;

*(End of Project Specification)*&nbsp;