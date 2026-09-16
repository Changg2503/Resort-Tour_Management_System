# BÁO CÁO PHÂN TÍCH USE CASE MODELING & DIỄN GIẢI CONTEXT DIAGRAM (DFD LEVEL 0)

**Dự án:** PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)
**Mã dự án:** SWP391-HOS-02
**Tác giả:** Senior BA & Solution Architect
**Ngày lập:** 16/09/2026

---

## 1. TỔNG QUAN HỆ THỐNG & MỤC TIÊU SDLC

PhucNguyen Resort & Tour Hub là hệ thống tích hợp quản lý nghỉ dưỡng (Property Management System - PMS) và điểm bán hàng/dịch vụ (Point of Sale - POS). Hệ thống giải quyết triệt để tình trạng phân mảnh vận hành giữa **Lưu trú (Room Accommodations)**, **Ăn uống (F&B / Restaurant POS)** và **Du lịch/Hoạt động (Tour Bookings)**.

### Mục tiêu Kiến trúc & Vận hành:

- **Trải nghiệm khách hàng đồng nhất (Unified Guest Experience):** Khách hàng chỉ cần 1 tài khoản để đặt phòng, order đồ ăn tại phòng, đặt tour và thanh toán **Consolidated Bill (Hóa đơn gộp)** khi Check-out.
- **Tuân thủ Pháp lý Chặt chẽ (Legal Compliance):** Đáp ứng Nghị định 356/2025/NĐ-CP (Bảo vệ dữ liệu cá nhân, Quyền xóa dữ liệu - Right to Deletion, Mã hóa thông tin định danh/Passport) và Luật Cư trú 2020 (Khai báo tạm trú cho công an).
- **Quy trình chuẩn Quốc tế:** Áp dụng Chu kỳ Khách hàng (AHLEI Guest Cycle), Quy trình Phiếu bếp (KOT Workflow), Tích hợp Ghi nợ vào Phòng (Folio Integration), và Chuẩn Báo cáo Tài chính Khách sạn (USALI).

---

## 2. PHÂN TÍCH ACTOR (TÁC NHÂN NGOẠI CẢNH)

Trong Use Case Modeling và Context Diagram (DFD Level 0), các Tác nhân (Actors / External Entities) được chia làm 3 nhóm chính:

### A. Human Primary Actors (Người dùng trực tiếp)

1. **Guest (Khách hàng):** Khách nghỉ dưỡng. Thực hiện đăng ký, định danh (Upload ID/Passport), đặt phòng, đặt món ăn (Room Service), đặt bàn nhà hàng, đặt tour, xem hóa đơn gộp, và gửi review/rating 5 sao.
2. **Receptionist (Nhân viên Tiền sảnh / Front Desk):** Quản lý quá trình Check-in (gán số phòng thực tế), Check-out, cập nhật trạng thái phòng, tạo Hóa đơn tổng hợp (Consolidated Invoice) và xác nhận thanh toán.
3. **Service Staff (Nhân viên F&B / Bếp / Phục vụ):** Quản lý luồng đơn hàng KOT (Kitchen Order Ticket), cập nhật trạng thái chế biến (Pending -> Cooking -> Delivered) và thực hiện thao tác gộp tiền ăn vào hóa đơn phòng (Charge to Room).
4. **Tour Guide (Hướng dẫn viên du lịch):** Truy cập danh sách hành khách (Manifest / Attendee List) cho các tour được phân công trong ngày.
5. **System Manager (Admin / Ban Quản lý):** Quản lý tài khoản & phân quyền nhân viên, quản lý Master Data (Phòng, Menu, Tour), kiểm duyệt Review, theo dõi Dashboard công suất phòng & doanh thu, xuất báo cáo tài chính (Excel/PDF).

### B. Third-Party Systems / External APIs (Hệ thống bên thứ ba)

1. **Payment Gateway API (Stripe / VNPay Sandbox):** Xử lý đặt cọc phòng trực tuyến và thanh toán hóa đơn tổng hợp khi Check-out.
2. **Email / SMS Service API (SendGrid / Twilio):** Tự động gửi Email/SMS xác nhận đặt chỗ, mã QR vé tour, và hóa đơn điện tử.
3. **Weather / Map API (OpenWeather / Google Maps):** Cung cấp dữ liệu dự báo thời tiết thời gian thực và bản đồ tương tác cho các gói Tour outdoor.

### C. External Government Entity (Tác nhân Quản lý Nhà nước)

1. **Cơ Quan Công An (Hệ thống Khai báo Tạm trú):** Nhận báo cáo khai báo tạm trú theo quy định của Luật Cư trú 2020 & Thông tư 55/2021/TT-BCA đối với khách lưu trú trong nước và quốc tế.

---

## 3. BẢNG MA TRẬN USE CASE THEO MODULE (MODULE BREAKDOWN)

| Module                                                | Mã UC | Tên Use Case                              | Actor Chính       | Mô tả Nghiệp vụ & Rang buộc                                              |
| :---------------------------------------------------- | :----- | :----------------------------------------- | :----------------- | :---------------------------------------------------------------------------- |
| **Module 1: Auth, Profiles & Master Data**      | UC01   | Đăng ký & Đăng nhập bảo mật        | Guest              | Đăng ký tài khoản, xác thực Email                                      |
|                                                       | UC02   | Quản lý Profile & Upload ID/Passport     | Guest              | Tuân thủ Nghị định 356/2025 (Xin consent explicit, mã hóa Passport)    |
|                                                       | UC03   | Quản lý Tài khoản & Phân quyền Staff | Admin              | Cấp quyền Receptionist, F&B Staff, Tour Guide, Manager                      |
|                                                       | UC04   | Quản lý Master Data                      | Admin              | CRUD Loại phòng, Menu nhà hàng, Tour catalog                              |
|                                                       | UC05   | Thực thi "Right to Deletion"              | Guest              | Xóa/Anonymize dữ liệu cá nhân sau khi check-out (Điều 5, NĐ 356/2025) |
| **Module 2: Room Reservation & Front Desk**     | UC06   | Tìm kiếm phòng trống                   | Guest              | Lọc theo ngày, số lượng khách, loại phòng                             |
|                                                       | UC07   | Đặt phòng & Thanh toán cọc            | Guest              | Tích hợp Payment Gateway, khóa phòng chống double-booking                |
|                                                       | UC08   | Xem Dashboard Đến/Đi hàng ngày        | Receptionist       | Theo dõi danh sách chờ Check-in / Check-out trong ngày                    |
|                                                       | UC09   | Thực hiện Check-In & Check-Out           | Receptionist       | Gán số phòng vật lý (Check-in), kiểm tra công nợ (Check-out)          |
|                                                       | UC10   | Cập nhật Trạng thái Phòng             | Receptionist       | State Machine: Available -> Occupied -> Needs Cleaning -> Maintenance         |
| **Module 3: Restaurant POS & Room Service**     | UC11   | Đặt món ăn giao về phòng             | Guest (Checked-in) | Duyệt menu, order room service                                               |
|                                                       | UC12   | Đặt bàn nhà hàng                      | Guest              | Chọn ngày, giờ, số lượng người                                        |
|                                                       | UC13   | Quản lý KOT (Kitchen Order Ticket)       | Service Staff      | Theo dõi order real-time, cập nhật: Pending -> Cooking -> Delivered        |
|                                                       | UC14   | Ghi nợ tiền ăn vào hóa đơn phòng   | Service Staff      | Folio Integration: Đẩy nợ F&B vào Room Folio                              |
| **Module 4: Tour Booking & Feedback**           | UC15   | Duyệt Tour & Xem Thời tiết/Bản đồ    | Guest              | Tích hợp OpenWeather API & Google Maps API                                  |
|                                                       | UC16   | Đặt Tour du lịch                        | Guest              | Chọn ngày, số lượng hành khách                                         |
|                                                       | UC17   | Xem Danh sách Điểm danh Tour (Manifest) | Tour Guide         | Xem danh sách khách đặt tour trong ngày                                  |
|                                                       | UC18   | Gửi Đánh giá & Rating 5 sao            | Guest              | Gửi review sau khi Check-out hoặc kết thúc tour                           |
|                                                       | UC19   | Kiểm duyệt Đánh giá                   | Admin              | Ẩn/Hiện đánh giá của khách trên public portal                         |
| **Module 5: Consolidated Billing & Dashboards** | UC20   | Tạo Hóa đơn Tổng hợp (Consolidated)  | Receptionist       | Tự động tính gộp: Tiền phòng + F&B nợ + Tour nợ                      |
|                                                       | UC21   | Xử lý Thanh toán Hóa đơn tổng hợp  | Receptionist       | Thanh toán tiền mặt/Thẻ qua Payment Gateway, đổi trạng thái Paid      |
|                                                       | UC22   | Dashboard Tỷ lệ lấp đầy phòng (%)    | Admin/Manager      | Biểu đồ trực quan Occupancy Rate theo tháng                              |
|                                                       | UC23   | Dashboard Doanh thu theo Nguồn            | Admin/Manager      | Phân loại doanh thu chuẩn USALI (Rooms vs F&B vs Tours)                    |
|                                                       | UC24   | Xuất Báo cáo Tài chính                | Admin/Manager      | Export file báo cáo tháng dạng Excel/PDF                                  |

---

## 4. QUY TRÌNH & RÀNG BUỘC KIẾN TRÚC THEN CHỐT (STRICT BUSINESS RULES)

1. **Strict Concurrency Control (Chống Double-Booking):**Áp dụng Cơ chế Lock (Optimistic/Pessimistic Locking) trong Database nhằm đảm bảo 1 phòng hoặc 1 bàn ăn không thể bị đặt trùng bởi 2 khách trong cùng khoảng thời gian.
2. **Consolidated Billing Constraint (Ràng buộc Check-out):**Lễ tân **KHÔNG THỂ** Check-out cho khách (UC09) nếu còn đơn F&B (UC14) hoặc Tour chưa thanh toán. Tất cả nợ phải được gộp tự động vào Hóa đơn tổng hợp (UC20) để thanh toán dứt điểm (UC21).
3. **Chính sách Hủy phòng (Cancellation Policy):**Hoàn 100% cọc nếu hủy trước > 48 giờ so với thời điểm Check-in. Hủy trong vòng 48 giờ không được hoàn cọc.
4. **Folio State Machine & KOT Workflow:**
   - Luồng phòng: Vacant/Clean -> Occupied/Clean -> Occupied/Dirty -> Vacant/Dirty -> Housekeeping -> Vacant/Clean.
   - Luồng KOT: Pending -> Cooking -> Delivered.

---

## 5. SƠ ĐỒ CƠ CẤU NGHỆ SĨ MERMAID (CONTEXT DIAGRAM PREVIEW)

```JavaScript
graph TD
    classDef system fill:#0F172A,stroke:#2563EB,stroke-width:3px,color:#FFFFFF;
    classDef actor fill:#EFF6FF,stroke:#2563EB,stroke-width:2px,color:#1E3A8A;
    classDef admin fill:#FEF3C7,stroke:#D97706,stroke-width:2px,color:#78350F;
    classDef external fill:#F0FDF4,stroke:#16A34A,stroke-width:2px,color:#14532D;
    classDef police fill:#FAF5FF,stroke:#9333EA,stroke-width:2px,color:#581C87;

    SYS[PhucNguyen Resort & Tour Hub<br/>Core Integrated System - PMS & POS]:::system

    GUEST[👤 Guest / Khách hàng]:::actor
    RECEP[👨‍💼 Receptionist / Lễ tân]:::actor
    STAFF[🧑‍🍳 Service Staff / F&B & Bếp]:::actor
    GUIDE[🧭 Tour Guide / HDV]:::actor
    ADMIN[👑 System Manager / Admin]:::admin

    PAY[💳 Payment Gateway API<br/>Stripe / VNPay]:::external
    NOTIF[📧 Email/SMS API<br/>SendGrid / Twilio]:::external
    MAPS[🌤️ Weather & Map API<br/>OpenWeather / Google Maps]:::external
    POLICE[🏛️ Cơ quan Công an<br/>Khai báo tạm trú NĐ 356 & Luật Cư trú]:::police

    %% Flow Guest
    GUEST -->|Đăng ký, Đặt phòng, Order đồ ăn, Đặt tour, Review| SYS
    SYS -->|Xác nhận booking, Menu/Tour, Hóa đơn tổng hợp| GUEST

    %% Flow Receptionist
    RECEP -->|Check-in/out, Gán phòng, Xác nhận thanh toán| SYS
    SYS -->|Dashboard đến/đi, Hóa đơn gộp, Cảnh báo nợ| RECEP

    %% Flow Staff
    STAFF -->|Cập nhật trạng thái KOT, Charge to Room| SYS
    SYS -->|Danh sách order KOT real-time| STAFF

    %% Flow Tour Guide
    GUIDE -->|Yêu cầu danh sách tour| SYS
    SYS -->|Danh sách khách đi tour (Manifest)| GUIDE

    %% Flow Admin
    ADMIN -->|Master Data, Phân quyền, Moderation| SYS
    SYS -->|Dashboard Occupancy %, USALI Revenue, Report PDF/Excel| ADMIN

    %% External Systems Flow
    SYS -->|Xử lý cọc phòng & Checkout| PAY
    PAY -->|Kết quả giao dịch & Token Webhook| SYS

    SYS -->|Gửi Email/SMS confirm, Ticket QR, Digital Invoice| NOTIF
    NOTIF -->|Trạng thái gửi Email/SMS| SYS

    SYS -->|Truy vấn thời tiết & Tọa độ bản đồ| MAPS
    MAPS -->|Dữ liệu thời tiết real-time & Bản đồ| SYS

    SYS -->|Xuất báo cáo thông tin khách lưu trú| POLICE
```

---

## 6. THÔNG TIN FILE DRAW.IO

File Context Diagram hoàn chỉnh dưới dạng draw.io chuẩn XML đã được lưu tại:
📁 [`PhucNguyen_Resort_Context_Diagram.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/PhucNguyen_Resort_Context_Diagram.drawio)

Bạn có thể mở file này bằng ứng dụng **Draw.io (diagrams.net)** hoặc Extension Draw.io trong VS Code để xem, chỉnh sửa và xuất thành dạng PNG/SVG/PDF.

---

## 7. PHÂN TÍCH QUAN HỆ USE CASE (USE CASE RELATIONSHIPS — UML 2.5.1)

Trong Use Case Modeling theo chuẩn UML 2.5.1, ngoài việc liệt kê các Use Case và Actor, điều quan trọng là phân tích mối quan hệ giữa các Use Case: **«include»**, **«extend»**, và **Generalization (Kế thừa)**. Đây là phần quyết định độ sâu của bản thiết kế.

### 7.1 Quan hệ «include» — Bắt buộc gọi (Mandatory Sub-flow)

> Một Use Case A **«include»** B có nghĩa: khi A thực thi, **bắt buộc** phải gọi và thực thi B.

| Use Case Chính (Base UC)             | «include» | Use Case Con (Included UC)                                         | Lý do Nghiệp vụ                                               |
| :------------------------------------ | :---------: | :----------------------------------------------------------------- | :--------------------------------------------------------------- |
| UC07: Đặt phòng & Thanh toán cọc |     →     | UC01: Đăng nhập / Xác thực                                    | Khách phải đăng nhập trước khi đặt phòng               |
| UC07: Đặt phòng & Thanh toán cọc |     →     | UC06: Tìm kiếm phòng trống                                     | Phải tìm và xác nhận phòng khả dụng trước khi đặt    |
| UC07: Đặt phòng & Thanh toán cọc |     →     | **«PAYMENT»** Xử lý thanh toán cọc qua Payment Gateway | Bắt buộc gọi Stripe/VNPay để xử lý cọc                   |
| UC09: Check-In & Check-Out            |     →     | UC08: Xem Dashboard Đến/Đi                                      | Lễ tân phải xem danh sách trước khi thực hiện Check-in   |
| UC09: Check-Out                       |     →     | UC20: Tạo Hóa đơn Tổng hợp                                   | Khi Check-out bắt buộc phải tạo Consolidated Invoice         |
| UC20: Tạo Hóa đơn Tổng hợp      |     →     | **«CALC»** Tổng hợp nợ Phòng + F&B + Tour              | Tự động gộp tất cả các khoản chi từ Guest Folio         |
| UC21: Xử lý Thanh toán HĐ         |     →     | **«PAYMENT»** Xử lý thanh toán qua Payment Gateway      | Gọi API Gateway để charge thẻ/tiền mặt                     |
| UC21: Xử lý Thanh toán HĐ         |     →     | **«NOTIFY»** Gửi Digital Invoice qua Email/SMS            | Sau khi thanh toán, tự động gửi hóa đơn điện tử       |
| UC11: Đặt món ăn giao về phòng  |     →     | UC01: Xác thực là Guest đã Check-in                           | Chỉ khách đang ở tại phòng mới được dùng Room Service |
| UC16: Đặt Tour                      |     →     | UC01: Đăng nhập / Xác thực                                    | Phải đăng nhập trước khi đặt tour                        |
| UC16: Đặt Tour                      |     →     | UC15: Duyệt Tour & Xem Thời tiết                                | Bắt buộc xem thông tin tour trước khi đặt                 |
| UC03: Quản lý Tài khoản Staff     |     →     | UC01: Đăng nhập Admin                                           | Admin phải xác thực trước khi quản lý tài khoản         |

### 7.2 Quan hệ «extend» — Mở rộng có điều kiện (Conditional Extension)

> Một Use Case B **«extend»** A có nghĩa: B **có thể** được kích hoạt tại điểm mở rộng (Extension Point) của A, **chỉ khi điều kiện** thỏa mãn.

| Use Case Cơ sở (Base UC)            | Extension Point        | «extend» | Use Case Mở rộng (Extending UC)                  | Điều kiện Kích hoạt                                                         |
| :------------------------------------ | :--------------------- | :--------: | :------------------------------------------------- | :------------------------------------------------------------------------------- |
| UC07: Đặt phòng & Thanh toán cọc | `cancellation_point` |     ←     | UC07-EX1: Hủy đặt phòng & Hoàn cọc           | Khách hủy trước > 48 giờ → hoàn 100%                                      |
| UC07: Đặt phòng & Thanh toán cọc | `cancellation_point` |     ←     | UC07-EX2: Hủy đặt phòng Không hoàn cọc      | Khách hủy trong vòng 48 giờ → mất cọc                                     |
| UC09: Check-Out                       | `debt_validation`    |     ←     | UC09-EX1: Chặn Check-out do còn Nợ              | Nếu tồn tại F&B orders chưa thanh toán trong Folio                          |
| UC09: Check-In                        | `id_collection`      |     ←     | UC09-EX2: Thu thập thông tin Khai báo Tạm trú | Bắt buộc nếu là lần đầu check-in (Luật Cư trú 2020)                    |
| UC18: Gửi Đánh giá & Rating       | `trigger_point`      |     ←     | UC18-EX1: Kích hoạt sau Check-out                | Gửi thông báo mời review qua Email/SMS sau khi check-out                     |
| UC18: Gửi Đánh giá & Rating       | `trigger_point`      |     ←     | UC18-EX2: Kích hoạt sau kết thúc Tour          | Tự động trigger sau khi tour guide đóng manifest tour                       |
| UC02: Quản lý Profile               | `data_deletion`      |     ←     | UC05: Thực thi Right to Deletion                  | Chỉ kích hoạt khi khách chủ động yêu cầu xóa dữ liệu                 |
| UC13: Quản lý KOT                   | `delivery_complete`  |     ←     | UC14: Ghi nợ vào Phòng (Charge to Room)         | Chỉ áp dụng khi Guest yêu cầu charge to room thay vì thanh toán tại chỗ |
| UC22: Dashboard Occupancy             | `export_request`     |     ←     | UC24: Xuất Báo cáo Tài chính                  | Manager chủ động yêu cầu xuất file                                         |

### 7.3 Quan hệ Generalization (Kế thừa Actor)

> Actor con **kế thừa** tất cả quyền hạn của Actor cha và có thêm một số quyền đặc biệt.

```
Người dùng (Authenticated User)
    ├── Guest                     [Đặt phòng, Order F&B, Đặt Tour, Review]
    ├── Staff (Resort Employee)
    │     ├── Receptionist        [+ Check-in/out, Dashboard, Billing]
    │     ├── Service Staff       [+ Quản lý KOT, Charge to Room]
    │     └── Tour Guide          [+ Xem Manifest Tour]
    └── Admin / System Manager    [+ Master Data CRUD, Phân quyền, Dashboard tổng]
```

---

## 8. SƠ ĐỒ QUAN HỆ MODULE — PHÂN TÍCH TÍCH HỢP LIÊN MODULE

Hệ thống gồm 5 Module nhưng **không hoạt động độc lập** — có sự phụ thuộc và tích hợp chặt chẽ qua **Guest Folio** làm trục trung tâm:

```mermaid
graph LR
    classDef m1 fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef m2 fill:#D1FAE5,stroke:#059669,color:#065F46;
    classDef m3 fill:#FEF9C3,stroke:#CA8A04,color:#713F12;
    classDef m4 fill:#FCE7F3,stroke:#DB2777,color:#831843;
    classDef m5 fill:#F3E8FF,stroke:#9333EA,color:#581C87;
    classDef folio fill:#0F172A,stroke:#F59E0B,color:#FEF3C7,stroke-width:3px;

    FOLIO[(🗂️ GUEST FOLIO\nRoom + F&B + Tour\nDebts)]:::folio

    M1[Module 1\nAuth & Master Data]:::m1
    M2[Module 2\nRoom Reservation\n& Front Desk]:::m2
    M3[Module 3\nRestaurant POS\n& Room Service]:::m3
    M4[Module 4\nTour Booking\n& Feedback]:::m4
    M5[Module 5\nConsolidated Billing\n& Dashboards]:::m5

    M1 -->|Xác thực Token / Session| M2
    M1 -->|Xác thực Token / Session| M3
    M1 -->|Xác thực Token / Session| M4
    M1 -->|Xác thực Token / Session| M5

    M2 -->|Room Booking ID → Tạo Folio khi Check-in| FOLIO
    M3 -->|F&B Order Cost → Charge to Room Folio| FOLIO
    M4 -->|Tour Booking Cost → Charge to Room Folio| FOLIO

    FOLIO -->|Tổng hợp tất cả khoản nợ| M5
    M2 -->|Trạng thái Check-in/out| M5
    M5 -->|Xác nhận Paid → Mở khóa Check-out| M2
```

### Điểm tích hợp then chốt:

| Interface                     | Module Gửi | Module Nhận     | Dữ liệu Trao đổi                                  | Quan trọng |
| :---------------------------- | :---------- | :--------------- | :---------------------------------------------------- | :---------: |
| **Auth Token / JWT**    | Module 1    | Tất cả Modules | User ID, Role, Session Token                          | 🔴 Critical |
| **Room Folio Creation** | Module 2    | Module 5         | `Booking_ID`, `Room_Charge`, `Guest_ID`         | 🔴 Critical |
| **F&B Folio Push**      | Module 3    | Module 5         | `FoodOrder_ID`, `Amount`, linked `Booking_ID`   | 🔴 Critical |
| **Tour Folio Push**     | Module 4    | Module 5         | `TourBooking_ID`, `Amount`, linked `Booking_ID` | 🔴 Critical |
| **Check-out Gate**      | Module 5    | Module 2         | `Invoice_Status = PAID` → unlock checkout          |   🟠 High   |
| **Master Data**         | Module 1    | Modules 2,3,4    | Room Catalog, Menu, Tour Catalog                      |  🟡 Medium  |

---

## 9. LIÊN KẾT ĐẾN CÁC TÀI NGUYÊN PHÂN TÍCH

| Tài nguyên | Đường dẫn | Mô tả |
| :--- | :--- | :--- |
| 📋 **Tài liệu Yêu cầu Gốc** | [`SWP391-HOS-02.md`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/SWP391-HOS-02.md) | Project Specification từ Giảng viên |
| 🗺️ **Context Diagram (Draw.io)** | [`PhucNguyen_Resort_Context_Diagram.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/PhucNguyen_Resort_Context_Diagram.drawio) | DFD Level 0 — System Context Diagram |
| 📐 **Use Case Diagram (Draw.io)** | [`PhucNguyen_UseCase_Diagram.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/PhucNguyen_UseCase_Diagram.drawio) | UML 2.5.1 Use Case Diagram — 24 UCs + 9 Actors |
| 📖 **UseCase Specifications** | [`SWP391-HOS-02_UseCase_Specifications.md`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/SWP391-HOS-02_UseCase_Specifications.md) | Mô tả chi tiết UC01–UC24 theo chuẩn UML |
| 📏 **Business Rules Register** | [`SWP391-HOS-02_Business_Rules.md`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/SWP391-HOS-02_Business_Rules.md) | BA Agent Output — Toàn bộ Business Rules |

---

## 10. USE CASE DIAGRAM — UML 2.5.1 (PHUCNGUYEN RESORT & TOUR HUB)

> **Phương pháp:** Use Case Modeling theo chuẩn UML 2.5.1  
> **Ký hiệu:**
> - `(( ))` = Use Case (hình Ellipse)
> - `[Actor]` = Tác nhân (hình người que / hình chữ nhật cho hệ thống ngoài)
> - `──«include»──>` = Quan hệ include bắt buộc
> - `- -«extend»- ->` = Quan hệ extend có điều kiện
> - `───────|>` = Quan hệ Generalization (kế thừa)

### 10.1 Sơ đồ Mermaid — Use Case Diagram (Tổng thể)

```mermaid
graph TB
    %% ===== ACTOR STYLES =====
    classDef humanActor fill:#DBEAFE,stroke:#2563EB,stroke-width:2px,color:#1E3A8A,font-weight:bold;
    classDef extSystem fill:#D1FAE5,stroke:#059669,stroke-width:2px,color:#065F46,font-weight:bold;
    classDef govEntity fill:#F3E8FF,stroke:#9333EA,stroke-width:2px,color:#581C87,font-weight:bold;
    classDef ucStyle fill:#FFFBEB,stroke:#D97706,stroke-width:1.5px,color:#451A03,border-radius:50px;
    classDef boundaryStyle fill:#F8FAFC,stroke:#475569,stroke-width:2px,stroke-dasharray:8 4,color:#0F172A;
    classDef criticalUC fill:#FEF2F2,stroke:#DC2626,stroke-width:2px,color:#450A0A;
    classDef highUC fill:#FFF7ED,stroke:#EA580C,stroke-width:1.5px,color:#431407;

    %% ===== ACTORS =====
    GUEST(["👤\nGuest\n(Khách hàng)"]):::humanActor
    RECEP(["👨‍💼\nReceptionist\n(Lễ tân)"]):::humanActor
    STAFF(["🧑‍🍳\nService Staff\n(F&B / Bếp)"]):::humanActor
    GUIDE(["🧭\nTour Guide\n(HDV Du lịch)"]):::humanActor
    ADMIN(["👑\nSystem Manager\n(Admin)"]):::humanActor

    PAY(["💳 Payment\nGateway API\n(Stripe/VNPay)"]):::extSystem
    NOTIF(["📧 Email/SMS\nService API\n(SendGrid/Twilio)"]):::extSystem
    MAPS(["🌤️ Weather &\nMap API\n(OpenWeather/GMaps)"]):::extSystem
    POLICE(["🏛️ Cơ Quan\nCông An\n(Khai báo TT)"]):::govEntity

    %% ===== SYSTEM BOUNDARY =====
    subgraph SYS["⬛ PHUCNGUYEN RESORT & TOUR HUB — SYSTEM BOUNDARY"]
        direction TB

        subgraph M1["📦 MODULE 1: Auth, Profiles & Master Data"]
            UC01(["UC01\nĐăng ký & Đăng nhập\nbảo mật"]):::criticalUC
            UC02(["UC02\nQuản lý Profile &\nUpload ID/Passport"]):::criticalUC
            UC03(["UC03\nQuản lý Tài khoản\n& Phân quyền Staff"]):::criticalUC
            UC04(["UC04\nQuản lý Master Data\n(Phòng/Menu/Tour)"]):::highUC
            UC05(["UC05\nRight to Deletion\n(NĐ356/2025, Đ.5)"]):::criticalUC
        end

        subgraph M2["📦 MODULE 2: Room Reservation & Front Desk"]
            UC06(["UC06\nTìm kiếm\nPhòng Trống"]):::highUC
            UC07(["UC07\nĐặt Phòng &\nThanh Toán Cọc"]):::criticalUC
            UC08(["UC08\nXem Dashboard\nĐến/Đi Hàng Ngày"]):::highUC
            UC09(["UC09\nCheck-In &\nCheck-Out"]):::criticalUC
            UC10(["UC10\nCập nhật Trạng thái\nPhòng Vật lý"]):::ucStyle
        end

        subgraph M3["📦 MODULE 3: Restaurant POS & Room Service"]
            UC11(["UC11\nĐặt Món Ăn\nRoom Service"]):::highUC
            UC12(["UC12\nĐặt Bàn\nNhà Hàng"]):::ucStyle
            UC13(["UC13\nQuản lý KOT\n(Kitchen Order Ticket)"]):::criticalUC
            UC14(["UC14\nGhi Nợ vào Phòng\n(Charge to Room)"]):::criticalUC
        end

        subgraph M4["📦 MODULE 4: Tour Booking & Feedback"]
            UC15(["UC15\nDuyệt Tour &\nXem Thời tiết/Bản đồ"]):::ucStyle
            UC16(["UC16\nĐặt Tour\nDu Lịch"]):::highUC
            UC17(["UC17\nXem Manifest\n(Danh sách Tour)"]):::ucStyle
            UC18(["UC18\nGửi Đánh giá\n& Rating 5 Sao"]):::ucStyle
            UC19(["UC19\nKiểm duyệt\nĐánh giá"]):::ucStyle
        end

        subgraph M5["📦 MODULE 5: Consolidated Billing & Dashboards"]
            UC20(["UC20\nTạo Hóa đơn\nTổng hợp"]):::criticalUC
            UC21(["UC21\nXử lý Thanh toán\nHóa đơn Tổng hợp"]):::criticalUC
            UC22(["UC22\nDashboard Tỷ lệ\nLấp đầy Phòng"]):::ucStyle
            UC23(["UC23\nDashboard Doanh thu\ntheo Nguồn (USALI)"]):::ucStyle
            UC24(["UC24\nXuất Báo cáo\nTài chính Excel/PDF"]):::ucStyle
        end
    end

    %% ===== ACTOR → USE CASE ASSOCIATIONS =====
    GUEST --- UC01
    GUEST --- UC02
    GUEST --- UC05
    GUEST --- UC06
    GUEST --- UC07
    GUEST --- UC11
    GUEST --- UC12
    GUEST --- UC15
    GUEST --- UC16
    GUEST --- UC18

    RECEP --- UC08
    RECEP --- UC09
    RECEP --- UC10
    RECEP --- UC20
    RECEP --- UC21

    STAFF --- UC13
    STAFF --- UC14

    GUIDE --- UC17

    ADMIN --- UC03
    ADMIN --- UC04
    ADMIN --- UC19
    ADMIN --- UC22
    ADMIN --- UC23
    ADMIN --- UC24

    %% ===== EXTERNAL SYSTEM ASSOCIATIONS =====
    PAY -.- UC07
    PAY -.- UC21

    NOTIF -.- UC01
    NOTIF -.- UC07
    NOTIF -.- UC12
    NOTIF -.- UC16
    NOTIF -.- UC18
    NOTIF -.- UC21

    MAPS -.- UC15

    POLICE -.- UC09

    %% ===== «include» RELATIONSHIPS =====
    UC07 -->|"«include»"| UC01
    UC07 -->|"«include»"| UC06
    UC09 -->|"«include»"| UC08
    UC09 -->|"«include»"| UC20
    UC11 -->|"«include»"| UC01
    UC16 -->|"«include»"| UC01
    UC16 -->|"«include»"| UC15
    UC20 -->|"«include»"| UC21
    UC03 -->|"«include»"| UC01

    %% ===== «extend» RELATIONSHIPS =====
    UC05 -.->|"«extend»"| UC02
    UC14 -.->|"«extend»"| UC13
    UC24 -.->|"«extend»"| UC22
    UC24 -.->|"«extend»"| UC23
```

### 10.2 Use Case Diagram — MODULE VIEW (Chi tiết từng Module)

#### MODULE 1 — Auth, Profiles & Master Data

```mermaid
graph LR
    classDef actor fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef uc fill:#FFFBEB,stroke:#D97706,color:#451A03;
    classDef ext fill:#D1FAE5,stroke:#059669,color:#065F46;
    classDef crit fill:#FEF2F2,stroke:#DC2626,color:#450A0A;

    G(["👤 Guest"]):::actor
    A(["👑 Admin"]):::actor
    ES(["📧 Email API\nSendGrid"]):::ext

    subgraph M1["MODULE 1 — Auth, Profiles & Master Data"]
        UC01(["UC01\nĐăng ký &\nĐăng nhập"]):::crit
        UC02(["UC02\nQuản lý Profile\n& Upload ID"]):::crit
        UC03(["UC03\nQuản lý Tài khoản\n& Phân quyền"]):::crit
        UC04(["UC04\nQuản lý\nMaster Data"]):::uc
        UC05(["UC05\nRight to\nDeletion"]):::crit
    end

    G --- UC01
    G --- UC02
    G --- UC05
    A --- UC03
    A --- UC04
    ES -.- UC01

    UC02 -.->|"«extend»\n[khi Guest yêu cầu\nxóa dữ liệu]"| UC05
    UC03 -->|"«include»"| UC01
```

#### MODULE 2 — Room Reservation & Front Desk

```mermaid
graph LR
    classDef actor fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef uc fill:#FFFBEB,stroke:#D97706,color:#451A03;
    classDef ext fill:#D1FAE5,stroke:#059669,color:#065F46;
    classDef crit fill:#FEF2F2,stroke:#DC2626,color:#450A0A;
    classDef gov fill:#F3E8FF,stroke:#9333EA,color:#581C87;

    G(["👤 Guest"]):::actor
    R(["👨‍💼 Receptionist"]):::actor
    PAY(["💳 Payment\nGateway API"]):::ext
    NOTIF(["📧 Email/SMS API"]):::ext
    POLICE(["🏛️ Cơ Quan Công An"]):::gov

    subgraph M2["MODULE 2 — Room Reservation & Front Desk"]
        UC06(["UC06\nTìm kiếm\nPhòng Trống"]):::uc
        UC07(["UC07\nĐặt Phòng &\nThanh Toán Cọc"]):::crit
        UC08(["UC08\nDashboard\nĐến/Đi"]):::uc
        UC09(["UC09\nCheck-In &\nCheck-Out"]):::crit
        UC10(["UC10\nCập nhật\nTrạng thái Phòng"]):::uc
        CANCEL_A(["UC07-EX1\nHủy & Hoàn Cọc\n> 48h"]):::uc
        CANCEL_B(["UC07-EX2\nHủy Không Hoàn Cọc\n≤ 48h"]):::uc
        BLOCKCO(["UC09-EX1\nChặn Check-out\n(còn nợ)"]):::crit
        TAMTRU(["UC09-EX2\nKhai báo\nTạm trú"]):::uc
    end

    G --- UC06
    G --- UC07
    R --- UC08
    R --- UC09
    R --- UC10
    PAY -.- UC07
    NOTIF -.- UC07
    POLICE -.- TAMTRU

    UC07 -->|"«include»"| UC06
    UC07 -->|"«include»"| UC01_ref["(UC01)"]
    UC09 -->|"«include»"| UC08
    CANCEL_A -.->|"«extend»\n[> 48h trước check-in]"| UC07
    CANCEL_B -.->|"«extend»\n[≤ 48h trước check-in]"| UC07
    BLOCKCO -.->|"«extend»\n[còn khoản nợ chưa TT]"| UC09
    TAMTRU -.->|"«extend»\n[chưa có dữ liệu TT]"| UC09
```

#### MODULE 3 — Restaurant POS & Room Service

```mermaid
graph LR
    classDef actor fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef uc fill:#FFFBEB,stroke:#D97706,color:#451A03;
    classDef crit fill:#FEF2F2,stroke:#DC2626,color:#450A0A;

    G(["👤 Guest\n(Checked-in)"]):::actor
    S(["🧑‍🍳 Service Staff\n(F&B / Bếp)"]):::actor

    subgraph M3["MODULE 3 — Restaurant POS & Room Service"]
        UC11(["UC11\nĐặt Món Ăn\nRoom Service"]):::uc
        UC12(["UC12\nĐặt Bàn\nNhà Hàng"]):::uc
        UC13(["UC13\nQuản lý KOT\nKitchen Order Ticket"]):::crit
        UC14(["UC14\nCharge to Room\nFolio Integration"]):::crit
    end

    G --- UC11
    G --- UC12
    S --- UC13

    UC11 -->|"«include»\n[xác thực checked-in]"| UC01_ref["(UC01)"]
    UC14 -.->|"«extend»\n[khi Guest yêu cầu\ncharge to room]"| UC13
```

#### MODULE 4 — Tour Booking & Feedback

```mermaid
graph LR
    classDef actor fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef uc fill:#FFFBEB,stroke:#D97706,color:#451A03;
    classDef ext fill:#D1FAE5,stroke:#059669,color:#065F46;
    classDef admin fill:#FEF3C7,stroke:#D97706,color:#78350F;

    G(["👤 Guest"]):::actor
    TG(["🧭 Tour Guide"]):::actor
    ADM(["👑 Admin"]):::admin
    MAPS(["🌤️ Weather &\nMap API"]):::ext
    NOTIF(["📧 Email/SMS API"]):::ext

    subgraph M4["MODULE 4 — Tour Booking & Feedback"]
        UC15(["UC15\nDuyệt Tour &\nXem Thời tiết"]):::uc
        UC16(["UC16\nĐặt Tour\nDu Lịch"]):::uc
        UC17(["UC17\nXem Manifest\n(Danh sách Tour)"]):::uc
        UC18(["UC18\nGửi Đánh giá\n& Rating"]):::uc
        UC19(["UC19\nKiểm duyệt\nĐánh giá"]):::uc
        REV_CO(["UC18-EX1\nTrigger sau\nCheck-out"]):::uc
        REV_TOUR(["UC18-EX2\nTrigger sau\nkết thúc Tour"]):::uc
    end

    G --- UC15
    G --- UC16
    G --- UC18
    TG --- UC17
    ADM --- UC19
    MAPS -.- UC15
    NOTIF -.- UC16
    NOTIF -.- UC18

    UC16 -->|"«include»"| UC15
    UC16 -->|"«include»"| UC01_ref["(UC01)"]
    REV_CO -.->|"«extend»"| UC18
    REV_TOUR -.->|"«extend»"| UC18
```

#### MODULE 5 — Consolidated Billing & Dashboards

```mermaid
graph LR
    classDef actor fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef uc fill:#FFFBEB,stroke:#D97706,color:#451A03;
    classDef ext fill:#D1FAE5,stroke:#059669,color:#065F46;
    classDef crit fill:#FEF2F2,stroke:#DC2626,color:#450A0A;
    classDef admin fill:#FEF3C7,stroke:#D97706,color:#78350F;

    R(["👨‍💼 Receptionist"]):::actor
    ADM(["👑 Admin / Manager"]):::admin
    PAY(["💳 Payment\nGateway API"]):::ext
    NOTIF(["📧 Email/SMS API"]):::ext

    subgraph M5["MODULE 5 — Consolidated Billing & Dashboards"]
        UC20(["UC20\nTạo Hóa đơn\nTổng hợp"]):::crit
        UC21(["UC21\nXử lý Thanh toán\nHóa đơn"]):::crit
        UC22(["UC22\nDashboard Tỷ lệ\nLấp đầy Phòng"]):::uc
        UC23(["UC23\nDashboard Doanh thu\nUSALI"]):::uc
        UC24(["UC24\nXuất Báo cáo\nExcel / PDF"]):::uc
    end

    R --- UC20
    R --- UC21
    ADM --- UC22
    ADM --- UC23
    ADM --- UC24
    PAY -.- UC21
    NOTIF -.- UC21

    UC20 -->|"«include»"| UC21
    UC24 -.->|"«extend»\n[Manager yêu cầu xuất]"| UC22
    UC24 -.->|"«extend»\n[Manager yêu cầu xuất]"| UC23
```

### 10.3 Actor Generalization Diagram

```mermaid
graph TD
    classDef base fill:#E0F2FE,stroke:#0284C7,color:#0C4A6E,font-weight:bold;
    classDef child fill:#DBEAFE,stroke:#2563EB,color:#1E3A8A;
    classDef staff fill:#D1FAE5,stroke:#059669,color:#065F46;
    classDef admin fill:#FEF3C7,stroke:#D97706,color:#78350F;

    BASE(["🧑 Người Dùng\n(Authenticated User)\n─────────────────\nUC01: Đăng nhập\nUC02: Quản lý Profile"]):::base

    GUEST(["👤 Guest\n─────────────────\n+ UC06: Tìm kiếm phòng\n+ UC07: Đặt phòng\n+ UC11: Room Service\n+ UC15: Xem Tour\n+ UC16: Đặt Tour\n+ UC18: Đánh giá"]):::child

    STAFF_BASE(["🏢 Staff\n(Resort Employee)\n─────────────────\nTruy cập hệ thống nội bộ"]):::staff

    RECEP(["👨‍💼 Receptionist\n─────────────────\n+ UC08: Dashboard\n+ UC09: Check-in/out\n+ UC10: Trạng thái Phòng\n+ UC20: Consolidated Invoice\n+ UC21: Xử lý Thanh toán"]):::child

    FB_STAFF(["🧑‍🍳 Service Staff\n─────────────────\n+ UC13: Quản lý KOT\n+ UC14: Charge to Room"]):::child

    TOUR_G(["🧭 Tour Guide\n─────────────────\n+ UC17: Xem Manifest"]):::child

    ADMIN_A(["👑 Admin / Manager\n─────────────────\n+ UC03: Quản lý Staff\n+ UC04: Master Data\n+ UC05: Right to Deletion\n+ UC19: Kiểm duyệt Review\n+ UC22: Occupancy Dashboard\n+ UC23: Revenue Dashboard\n+ UC24: Xuất Báo cáo"]):::admin

    BASE -->|"generalization"| GUEST
    BASE -->|"generalization"| STAFF_BASE
    BASE -->|"generalization"| ADMIN_A
    STAFF_BASE -->|"generalization"| RECEP
    STAFF_BASE -->|"generalization"| FB_STAFF
    STAFF_BASE -->|"generalization"| TOUR_G
```

---

> 📐 **File Draw.io** của Use Case Diagram (XML chuẩn UML) được lưu tại:  
> [`PhucNguyen_UseCase_Diagram.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/PhucNguyen_UseCase_Diagram.drawio)
>
> 📏 **Business Rules Register** (output từ BA Agent) được lưu tại:  
> [`SWP391-HOS-02_Business_Rules.md`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/SWP391-HOS-02_Business_Rules.md)

