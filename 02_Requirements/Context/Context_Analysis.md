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

## 2. PHÂN TÍCH ACTORS (TÁC NHÂN NGOẠI CẢNH) & QUAN HỆ KẾ THỪA

Theo chuẩn UML 2.5.1 và sơ đồ `Context_Diagram.drawio`, các Tác nhân (Actors / External Entities) của hệ thống được chuẩn hóa thành **6 Human Actors** và **3 Third-Party External Systems**:

### A. Human Actors (Người dùng hệ thống)

1. **Guest (Khách vãng lai - Unauthenticated Visitor):**
   - Người dùng truy cập hệ thống chưa đăng nhập.
   - Hành vi: Xem trang chủ, tìm kiếm phòng trống theo ngày/loại phòng, xem chi tiết phòng, xem danh mục tour & thời tiết, xem thực đơn nhà hàng, xem đánh giá công khai, đăng ký tài khoản mới, tra cứu đặt phòng qua mã đặt chỗ (booking code).
2. **Customer (Khách hàng đã đăng nhập - Registered Customer):**
   - Là Actor kế thừa từ `Guest` (`Customer <|- Guest`), có toàn bộ quyền của Guest cộng thêm các tính năng của người dùng đã xác thực.
   - Hành vi: Đăng nhập/quên mật khẩu, quản lý hồ sơ cá nhân & CCCD/Passport (tuân thủ NĐ 356/2025 Điều 6 về Consent rõ ràng), yêu cầu xóa dữ liệu cá nhân (Right to Deletion - NĐ 356 Điều 5), đặt phòng & thanh toán đặt cọc trực tuyến (Deposit), đặt bàn nhà hàng, đặt tour du lịch, đặt món Room Service tại phòng, thanh toán trực tiếp hoặc ghi nợ vào phòng (Charge to Room), xem lịch sử đặt chỗ/hóa đơn, hủy phòng & nhận hoàn cọc (theo chính sách 48h), gửi đánh giá rating 5 sao sau kỳ nghỉ/tour.
3. **Receptionist (Nhân viên Tiền sảnh / Lễ tân thu ngân):**
   - Quản lý vòng đời lưu trú của khách tại quầy resort.
   - Hành vi: Theo dõi Dashboard khách đến/khách đi hàng ngày (Expected Arrivals/Departures), tạo đặt phòng trực tiếp cho khách vãng lai (Walk-in), thực hiện Check-In (đối soát CCCD/Passport, mã hóa lưu trữ AES-256 theo Luật Cư trú 2020, kiểm tra phòng sạch `VACANT_CLEAN`, gán số phòng vật lý, kích hoạt Master Folio), tiếp nhận order Room Service qua điện thoại, quản lý trạng thái buồng phòng, thực hiện Check-Out (kiểm tra Folio Zero-Balance, cấn trừ tiền cọc, xuất Hóa đơn điện tử tổng hợp Consolidated Invoice), thu tiền/quẹt thẻ qua POS quầy.
4. **F&B Staff (Nhân viên Nhà hàng & Bếp / Bar):**
   - Quản lý vận hành dịch vụ ẩm thực tại resort.
   - Hành vi: Theo dõi hàng đợi đơn gọi món (Order Queue / KOT real-time), tiếp nhận/từ chối đơn (kèm lý do), cập nhật trạng thái chế biến một chiều (`PENDING` -> `COOKING` -> `DELIVERED`), thực hiện ghi nợ tiền ăn vào hóa đơn phòng (Charge to Room Folio Integration với kiểm soát Room Credit Limit), quản lý danh sách đặt bàn nhà hàng.
5. **Tour Guide (Hướng dẫn viên du lịch):**
   - Điều phối và thực thi các gói tour trải nghiệm địa phương.
   - Hành vi: Xem lịch trình các tour được phân công trong ngày, truy cập danh sách hành khách đi tour (Tour Manifest), quét mã QR/điểm danh khách tham gia (Take Attendance), đánh dấu tour hoàn thành (`COMPLETED`) để kích hoạt quyền đánh giá cho khách.
6. **Administrator / System Manager (Quản trị viên & Ban Quản lý Resort):**
   - Quản lý toàn bộ cấu hình, dữ liệu tổng thể và kiểm soát tài chính.
   - Hành vi: Quản lý tài khoản nhân viên & phân quyền vai trò (RBAC), quản lý Master Data (danh mục phòng, thực đơn món ăn, danh mục tour), phê duyệt yêu cầu xóa dữ liệu cá nhân (NĐ 356/2025 trong vòng 72h), kiểm duyệt đánh giá khách hàng (Ẩn/Hiện review), xem Executive Dashboard (Tỷ lệ lấp đầy Occupancy %, Doanh thu theo nguồn chuẩn USALI), thực hiện Đóng ngày kinh doanh (Night Audit / Daily Closing), xuất báo cáo tài chính & thống kê dạng Excel/PDF.

### B. Third-Party Systems / External APIs (Hệ thống bên thứ ba)

1. **Payment Gateway API (Sepay / VNPay Sandbox):**
   - Xử lý giao dịch thanh toán đặt cọc phòng trực tuyến (Deposit), thanh toán tour, và quyết toán hóa đơn tổng hợp tại quầy; phản hồi kết quả giao dịch và webhook xác thực tức thời.
2. **Email Service API (Gmail SMTP / SendGrid):**
   - Tự động gửi email kích hoạt tài khoản, email xác nhận đặt phòng kèm mã booking, vé tour đính kèm mã QR Code, và hóa đơn điện tử (Digital E-Invoice).
3. **Weather API (OpenWeather):**
   - Cung cấp dữ liệu dự báo thời tiết theo thời gian thực (nhiệt độ, lượng mưa, tọa độ) cho các tour du lịch ngoài trời.

### C. External Government Entity (Tác nhân Quản lý Nhà nước)

1. **Cơ Quan Công An (Hệ thống Khai báo Tạm trú - QLHC / VNeID):**
   - Nhận báo cáo dữ liệu định danh khách lưu trú được xuất định kỳ theo Luật Cư trú 2020 & Thông tư 55/2021/TT-BCA.

---

## 3. BẢNG MA TRẬN USE CASE & 6 MAIN BUSINESS FLOWS

Hệ thống được vận hành xuyên suốt bởi **6 Main Business Flows (BF-01 đến BF-06)**, tương ứng với toàn bộ vòng đời phục vụ khách (AHLEI Guest Cycle):

| Mã Luồng | Tên Luồng Nghiệp Vụ Cốt Lõi | Actors Tham Gia | File Diagram Tương Ứng |
| :---: | :--- | :--- | :--- |
| **BF-01** | **Online Room Booking** (Đặt phòng & Cọc bảo đảm) | Guest, Customer, System, Payment Gateway, Email Service | `BF01_Booking.drawio` |
| **BF-02** | **Check-In & Statutory Stay Declaration** (Đón tiếp & Khai báo tạm trú) | Receptionist, Customer, System, Cơ quan Công an | `BF02_Checkin.drawio` |
| **BF-03** | **Food Order, KOT & Charge-to-Room** (Gọi món Room Service & Ghi nợ phòng) | In-House Customer, F&B Staff, Kitchen KDS, Folio Engine | `BF03_Food_Order_KOT_ChargeToRoom.drawio` |
| **BF-04** | **Tour Booking, Manifest & Attendance** (Đặt tour, Manifest & Điểm danh) | Customer, Tour Guide, Tour Manager, External APIs | `BF4_Booking tour, Manifest & Attendance.drawio` |
| **BF-05** | **Check-Out & Consolidated Invoice** (Quyết toán Folio, Hóa đơn VAT) | Receptionist, Customer, Housekeeping, Billing Engine | `BF5_Check-Out & Consolidated Invoice.drawio` |
| **BF-06** | **Night Audit & Reporting** (Đóng ngày kinh doanh & Báo cáo USALI) | Administrator / Manager, Night Audit Engine, Ledger | `BF6_ Night Audit & Reporting.drawio` |

---

## 4. QUY TRÌNH & RÀNG BUỘC KIẾN TRÚC THEN CHỐT (STRICT BUSINESS RULES)

1. **Strict Concurrency Control (Chống Double-Booking):** Áp dụng Cơ chế Lock (Transaction / Optimistic & Pessimistic Locking) trong Database nhằm đảm bảo 1 phòng hoặc 1 bàn ăn, 1 chỗ ngồi tour không thể bị đặt trùng bởi 2 khách trong cùng khoảng thời gian.
2. **Consolidated Billing Constraint (Ràng buộc Check-out):** Lễ tân **KHÔNG THỂ** Check-out cho khách nếu số dư Master Folio khác 0 (`Folio Balance != 0.00`). Tất cả khoản phát sinh (Phòng, KOT, Tour, Minibar) phải được gom tự động vào Consolidated Invoice để cấn trừ với tiền cọc và thanh toán dứt điểm.
3. **Chính sách Hủy phòng (Cancellation Policy):** Hoàn 100% cọc nếu hủy trước > 48 giờ so với thời điểm Check-in. Hủy trong vòng 48 giờ không được hoàn cọc.
4. **Bảo vệ Dữ liệu Cá nhân & Tuân thủ Pháp lý:**
   - **Nghị định 356/2025/NĐ-CP:** Số CCCD/Passport mã hóa đối xứng AES-256-GCM. Khách hàng có nút yêu cầu xóa dữ liệu (Right to Deletion - Điều 5), hệ thống anonymize trong vòng 72 giờ nhưng lưu giữ chứng từ tài chính tối thiểu 5 năm theo Luật Kế toán.
   - **Luật Cư trú 2020:** Thu thập đủ thông tin định danh khi check-in để xuất báo cáo tạm trú công an.
   - **Luật Du lịch 2017:** Tour bắt buộc hiển thị cảnh báo an toàn, bảo hiểm du lịch và chính sách hoàn hủy.
   - **Chuẩn kế toán USALI:** Phân loại doanh thu thành Rooms Revenue, F&B Revenue, Minor Operating Departments (Tours).

---

## 5. SƠ ĐỒ NGỮ CẢNH HỆ THỐNG (CONTEXT DIAGRAM PREVIEW)

```mermaid
graph TD
    classDef system fill:#0F172A,stroke:#2563EB,stroke-width:3px,color:#FFFFFF;
    classDef actor fill:#EFF6FF,stroke:#2563EB,stroke-width:2px,color:#1E3A8A;
    classDef staff fill:#FFFBEB,stroke:#D97706,stroke-width:2px,color:#78350F;
    classDef admin fill:#FEF2F2,stroke:#DC2626,stroke-width:2px,color:#7F1D1D;
    classDef external fill:#F0FDF4,stroke:#16A34A,stroke-width:2px,color:#14532D;
    classDef police fill:#FAF5FF,stroke:#9333EA,stroke-width:2px,color:#581C87;

    SYS[PhucNguyen Resort & Tour Hub<br/>Central PMS & POS System]:::system

    GUEST[👤 Guest<br/>Khách vãng lai]:::actor
    CUST[👤 Customer<br/>Khách đã đăng ký / đăng nhập]:::actor
    RECEP[👨‍💼 Receptionist<br/>Lễ tân / Tiền sảnh]:::staff
    FNB[🧑‍🍳 F&B Staff<br/>Nhân viên Bếp & Nhà hàng]:::staff
    GUIDE[🧭 Tour Guide<br/>Hướng dẫn viên]:::staff
    ADMIN[👑 Administrator / Manager<br/>Ban Quản lý & Admin]:::admin

    PAY[💳 Payment Gateway<br/>Sepay / VNPay]:::external
    MAIL[📧 Email Service<br/>Gmail SMTP / SendGrid]:::external
    WEATHER[🌤️ Weather API<br/>OpenWeather]:::external
    POLICE[🏛️ Cơ quan Công an<br/>Khai báo tạm trú]:::police

    %% Quan hệ Kế thừa
    CUST -.->|Kế thừa quyền| GUEST

    %% Flow Guest
    GUEST -->|Đăng ký tài khoản, Tra cứu phòng, Xem Menu/Tour| SYS
    SYS -->|Thông tin phòng/tour/menu, Xác nhận đăng ký| GUEST

    %% Flow Customer
    CUST -->|Đặt phòng, Đặt món, Đặt bàn, Đặt tour, Thanh toán, Yêu cầu xóa dữ liệu| SYS
    SYS -->|Xác nhận booking, Vé QR, Hóa đơn điện tử| CUST

    %% Flow Receptionist
    RECEP -->|Check-in, Gán phòng, Quản lý trạng thái phòng, Check-out, Thu tiền| SYS
    SYS -->|Dashboard Đến/Đi, Hóa đơn tổng hợp, Cảnh báo công nợ| RECEP

    %% Flow F&B Staff
    FNB -->|Tiếp nhận order, Cập nhật trạng thái KOT, Ghi nợ vào phòng| SYS
    SYS -->|Danh sách hàng đợi KOT real-time, Lịch đặt bàn| FNB

    %% Flow Tour Guide
    GUIDE -->|Điểm danh khách, Cập nhật hoàn thành tour| SYS
    SYS -->|Lịch trình tour, Danh sách Manifest hành khách| GUIDE

    %% Flow Admin
    ADMIN -->|Quản lý Staff, Quản lý Master Data, Duyệt xóa dữ liệu, Night Audit| SYS
    SYS -->|Dashboard Occupancy %, Báo cáo doanh thu USALI, File Excel/PDF| ADMIN

    %% External Systems
    SYS -->|Yêu cầu giao dịch cọc & Thanh toán| PAY
    PAY -->|Kết quả giao dịch & Webhook IPN| SYS

    SYS -->|Lệnh gửi email xác nhận, QR vé, Hóa đơn| MAIL

    SYS -->|Truy vấn tọa độ & ngày| WEATHER
    WEATHER -->|Dữ liệu dự báo thời tiết| SYS

    SYS -->|Xuất báo cáo lưu trú pháp định| POLICE
```

---

## 6. THÔNG TIN FILE DRAW.IO LIÊN QUAN

Tất cả các sơ đồ kiến trúc chuẩn Draw.io XML đã được phân loại lưu trữ tại:
1. **Context Diagram:** [`Context_Diagram.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Context/Context_Diagram.drawio)
2. **6 Use Case Diagrams (theo từng Actor):**
   - [`UC_Guest.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/UseCase/UC_Guest.drawio)
   - [`UC_Customer.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/UseCase/UC_Customer.drawio)
   - [`UC_Receptionist.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/UseCase/UC_Receptionist.drawio)
   - [`UC_F&B.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/UseCase/UC_F&B.drawio)
   - [`UC_TourGuide.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/UseCase/UC_TourGuide.drawio)
   - [`UC_Admin.drawio`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/UseCase/UC_Admin.drawio)
3. **6 Main Business Flow Diagrams:** Thư mục [`Business_Flow/`](file:///e:/Semester_8/ISP392/FA26_ISP392_IS2005-EIS_G2/02_Requirements/Business_Flow/) (BF01 đến BF06)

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

