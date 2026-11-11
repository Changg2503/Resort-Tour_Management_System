# ĐẶC TẢ LUỒNG CHẠY MÀN HÌNH (SCREEN FLOW SPECIFICATION)

## HỆ THỐNG QUẢN LÝ NGHỈ DƯỠNG & ĐIỂM BÁN HÀNG TÍCH HỢP — PHUCNGUYEN RESORT & TOUR HUB

**Dự án:** PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)
**Mã dự án:** SWP391-HOS-02 / ISP392
**Căn cứ thiết kế:** Đồng bộ hóa 100% với sơ đồ kiến trúc [`ScreenFlow.drawio`](./ScreenFlow.drawio), tài liệu [`Context_Analysis.md`](./Context_Analysis.md), [`SWP391-HOS-02.md`](./SWP391-HOS-02.md) và 6 Business Flows (`BF01` — `BF06`).
**Tác giả:** Senior Solution Architect & Lead Business Analyst
**Ngày cập nhật:** 25/09/2026
**Trạng thái:** Production-Ready Architecture

---

## 1. TỔNG QUAN KIẾN TRÚC MÀN HÌNH (SCREEN FLOW ARCHITECTURE)

Hệ thống **PhucNguyen Resort & Tour Hub** được tổ chức thành **2 phân vùng màn hình độc lập nhưng tích hợp dữ liệu liền mạch thông qua Trục điều phối Master Folio**:

1. **Phân vùng Cổng Khách Hàng (Customer & Public Portal):**
   - Lấy `Home Page` làm trung tâm khởi tạo trải nghiệm nghỉ dưỡng 5 sao.
   - Cho phép khách vãng lai và thành viên: Xem thời tiết Đà Nẵng, tìm kiếm đặt phòng, đặt bàn nhà hàng, duyệt thực đơn, đặt tour biển đảo, thanh toán đặt cọc trực tuyến qua cổng SePay/VNPay, quản lý hồ sơ cá nhân và thực thi quyền xóa dữ liệu cá nhân theo Nghị định 356/2025/NĐ-CP.
2. **Phân vùng Quản Trị Hệ Thống (Manager System Page / Staff & PMS-POS Portal):**
   - Khởi nguồn từ `Login`, phân quyền theo vai trò (RBAC) cho Ban quản lý, Lễ tân, Bếp và Hướng dẫn viên.
   - Vận hành toàn bộ chu kỳ khách hàng (AHLEI Guest Cycle) thông qua **Trung tâm kết chuyển Master Folio**:
     - Tiền phòng sau khi `Checkin` được mở sổ Folio.
     - Tiền ăn uống từ `Restaurant Bookings & Order` được ghi nợ vào Folio (Charge to Room).
     - Tiền dịch vụ tour từ `Tour Bookings` được ghi nợ vào Folio.
     - Tại `Checkout`, toàn bộ chi phí phát sinh trong `Folio` được tự động hợp nhất vào **Hóa đơn tổng hợp (Consolidated Invoice)** để quyết toán dứt điểm.

---

### 2.1. Phân Loại Màu Sắc Kiến Trúc (Color Hierarchy từ ScreenFlow.drawio)

Sơ đồ được phân tách rõ ràng thành **4 khối màu nghiệp vụ** chuẩn hóa theo giao diện [`ScreenFlow.drawio`](./ScreenFlow.drawio):

- 🟢 **Khối Xanh Lá (`#D5E8D4` / `#82B366`):** **Hành Trình Khách Hàng & Cổng Công Cộng (Customer Journey & Public Portal)** — Bao gồm `Home Page`, `Register`, `Rooms Page`, `Tour Page`, `Restaurant Page`, `Room Detail Page`, `Tour Detail Page`, `Booking Room Form`, `Booking Tour Form`, `Reservation Page`, `Menu Page`, `About Page`, `Payment (Sepay)`, `Confirm`.
- 🟡 **Khối Vàng (`#FFF2CC` / `#D6B656`):** **Tích Hợp Dịch Vụ Ngoài (External Service Integration)** — Widget `Weather forecast` (Dự báo thời tiết Đà Nẵng, kết nối hai chiều `<-->` với `Home Page`).
- 🔴 **Khối Đỏ/Hồng (`#F8CECC` / `#B85450`):** **Xác Thực & Quản Lý Cá Nhân (Authentication & Account Management)** — `Login`, `Profile Page`, `My Booking Page`.
- 🔵 **Khối Xanh Dương (`#DAE8FC` / `#6C8EBF`):** **Hệ Thống Quản Trị Vận Hành Nội Bộ & Master Folio (Internal Manager System & Operations)** — `Manager System Page`, `Dashboard`, `Manage Room`, `Manage Restaurant & Menu`, `Manage Tour`, `Deletion request (NĐ 356)`, `Manage Account`, `Room Bookings`, `Restaurant Bookings & Order`, `Tour Bookings`, `Checkin`, `Folio`, `Checkout`.

---

### 2.2. Sơ Đồ Điều Hướng Cây Màn Hình

```mermaid
graph TD
    %% 4 Bảng màu đồng bộ 100% mã màu HEX với ScreenFlow.drawio
    classDef green fill:#D5E8D4,stroke:#82B366,stroke-width:1.5px,color:#274E13;
    classDef yellow fill:#FFF2CC,stroke:#D6B656,stroke-width:1.5px,color:#7F6000;
    classDef red fill:#F8CECC,stroke:#B85450,stroke-width:1.5px,color:#660000;
    classDef blue fill:#DAE8FC,stroke:#6C8EBF,stroke-width:1.5px,color:#1C4587;
    classDef blueCore fill:#DAE8FC,stroke:#1C4587,stroke-width:3px,color:#0B2F64;

    %% ------------------- TRỤC KHÁCH HÀNG (CUSTOMER JOURNEY - XANH LÁ) -------------------
    HOME["Home Page<br/>(Trang Chủ)"]:::green
    WEATHER["Weather forecast<br/>(Dự Báo Thời Tiết Đà Nẵng)"]:::yellow
    ABOUT["About Page<br/>(Về Chúng Tôi & Pháp Lý NĐ 356)"]:::green

    %% Nhánh Phòng
    ROOMS["Rooms Page<br/>(Danh Sách Phòng Trống)"]:::green
    ROOM_DETAIL["Room Detail Page<br/>(Chi Tiết Phòng & Tiện Nghi)"]:::green
    BOOKING_ROOM_FORM["Booking Room Form<br/>(Form Đặt Phòng & Nhập Thông Tin)"]:::green

    %% Nhánh Tour
    TOUR["Tour Page<br/>(Danh Mục Tour Trải Nghiệm)"]:::green
    TOUR_DETAIL["Tour Detail Page<br/>(Chi Tiết Tour & Cảnh Báo An Toàn)"]:::green
    BOOKING_TOUR_FORM["Booking Tour Form<br/>(Form Đặt Chỗ Tour)"]:::green

    %% Nhánh Nhà hàng & Đặt bàn
    RESTAURANT["Restaurant Page<br/>(Không Gian Ẩm Thực)"]:::green
    RESERVATION["Reservation Page<br/>(Đặt Bàn Nhà Hàng)"]:::green
    MENU["Menu Page<br/>(Thực Đơn & Room Service)"]:::green

    %% Cổng Thanh toán & Xác nhận
    PAYMENT["Payment (Sepay)<br/>(Cổng Thanh Toán Quét QR)"]:::green
    CONFIRM["Confirm<br/>(Xác Nhận Thành Công & Mã Đơn)"]:::green

    %% ------------------- TRỤC TÀI KHOẢN (AUTH & PROFILE - ĐỎ/HỒNG & XANH LÁ) -------------------
    REGISTER["Register<br/>(Đăng Ký Tài Khoản)"]:::green
    LOGIN["Login<br/>(Đăng Nhập Bảo Mật)"]:::red
    PROFILE["Profile Page<br/>(Hồ Sơ Cá Nhân & Mã Hóa CCCD)"]:::red
    MY_BOOKING["My Booking Page<br/>(Dịch Vụ Đã Đặt & Vé Tour QR)"]:::red

    %% ------------------- TRỤC QUẢN TRỊ (MANAGER SYSTEM - XANH DƯƠNG) -------------------
    MANAGER_SYS["Manager System Page<br/>(Cổng Quản Trị Hệ Thống /admin)"]:::blue
    DASHBOARD["Dashboard<br/>(Occupancy %, USALI & Night Audit)"]:::blue

    %% Quản lý phòng & Checkin
    MANAGE_ROOM["Manage Room<br/>(Quản Lý Hạng Phòng & Phòng Vật Lý)"]:::blue
    ROOM_BOOKINGS["Room Bookings<br/>(Danh Sách Đặt Phòng Lễ Tân)"]:::blue
    CHECKIN["Checkin<br/>(Xác Minh CCCD & Gán Phòng Sạch)"]:::blue

    %% Quản lý ẩm thực & Bếp
    MANAGE_RES["Manage Restaurant & Menu<br/>(Quản Lý Thực Đơn & Bàn Ăn)"]:::blue
    RES_BOOKINGS["Restaurant Bookings & Order<br/>(Đặt Bàn & Bảng KDS Bếp)"]:::blue

    %% Quản lý tour
    MANAGE_TOUR["Manage Tour<br/>(Quản Lý Danh Mục Tour)"]:::blue
    TOUR_BOOKINGS["Tour Bookings<br/>(Quản Lý Đặt Tour & Manifest HDV)"]:::blue

    %% TRÁI TIM HỆ THỐNG: FOLIO & CHECKOUT
    FOLIO["Folio<br/>(Master Folio - Sổ Ghi Nợ Tích Hợp)"]:::blueCore
    CHECKOUT["Checkout<br/>(Quyết Toán Folio & Hóa Đơn VAT)"]:::blueCore

    %% Quản trị bảo mật & Tài khoản
    DELETION_REQ["Deletion request (NĐ 356)<br/>(Xét Duyệt Xóa Dữ Liệu Trong 72h)"]:::blue
    MANAGE_ACC["Manage Account<br/>(Quản Lý Tài Khoản & Phân Quyền)"]:::blue

    %% ------------------- KẾT NỐI (EDGES) THEO DRAW.IO -------------------
    %% Từ Home Page
    HOME <-->|Tích hợp Widget Realtime| WEATHER
    HOME --> ROOMS
    HOME --> TOUR
    HOME --> RESTAURANT
    HOME --> RESERVATION
    HOME --> MENU
    HOME --> ABOUT
    HOME --> LOGIN

    %% Nhánh Đặt Phòng
    ROOMS --> ROOM_DETAIL
    ROOM_DETAIL --> BOOKING_ROOM_FORM
    BOOKING_ROOM_FORM --> PAYMENT

    %% Nhánh Đặt Tour
    TOUR --> TOUR_DETAIL
    TOUR_DETAIL --> BOOKING_TOUR_FORM
    BOOKING_TOUR_FORM --> PAYMENT

    %% Nhánh Nhà hàng
    RESTAURANT --> RESERVATION
    RESTAURANT --> MENU

    %% Thanh toán hoàn tất
    PAYMENT --> CONFIRM

    %% Nhánh Tài khoản
    REGISTER --> LOGIN
    LOGIN --> PROFILE
    PROFILE --> MY_BOOKING
    LOGIN --> MANAGER_SYS

    %% Từ Manager System Page
    MANAGER_SYS --> DASHBOARD
    MANAGER_SYS --> MANAGE_ROOM
    MANAGER_SYS --> MANAGE_RES
    MANAGER_SYS --> MANAGE_TOUR
    MANAGER_SYS --> DELETION_REQ
    MANAGER_SYS --> MANAGE_ACC

    %% Quy trình Vận hành Nội bộ
    MANAGE_ROOM --> ROOM_BOOKINGS
    ROOM_BOOKINGS --> CHECKIN

    MANAGE_RES --> RES_BOOKINGS
    MANAGE_TOUR --> TOUR_BOOKINGS

    %% LIÊN KẾT MASTER FOLIO (TÂM ĐIỂM NGHIỆP VỤ)
    CHECKIN -->|Mở Master Folio| FOLIO
    RES_BOOKINGS -->|Ghi nợ Room Service / F&B| FOLIO
    TOUR_BOOKINGS -->|Ghi nợ chi phí Tour| FOLIO
    FOLIO -->|Cấn trừ cọc & Quyết toán số dư = 0| CHECKOUT
```

---

## 3. DANH MỤC CHI TIẾT CÁC MÀN HÌNH TRONG HỆ THỐNG

### PHÂN VÙNG 1: CỔNG KHÁCH HÀNG (CUSTOMER & PUBLIC PORTAL)

|  STT   | Tên Màn Hình (Draw.io) | Tên Tiếng Việt Chuẩn           | URL / Thành Phần                 | Vai Trò & Chức Năng Chính                                                                                                                      |
| :----: | :--------------------- | :----------------------------- | :------------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------- |
| **1**  | **Home Page**          | Trang Chủ Resort               | `/`                              | Bộ mặt thương hiệu, thanh tìm kiếm đặt phòng nhanh (SearchBar), giới thiệu tiện ích 5 sao, điều hướng toàn trang.                              |
| **2**  | **Weather forecast**   | Dự Báo Thời Tiết Đà Nẵng       | Component trên Top Bar &`/tours` | Hiển thị thời tiết thời gian thực (nhiệt độ, gió, độ ẩm) và khuyến nghị tắm biển / du thuyền. Cơ chế Adaptive Cache TTL (20m, 30m, 60m, 120m). |
| **3**  | **Rooms Page**         | Danh Sách Phòng Trống          | `/rooms`                         | Hiển thị danh sách hạng phòng còn trống theo ngày tìm kiếm, bộ lọc giá, số khách, hướng nhìn.                                                  |
| **4**  | **Room Detail Page**   | Chi Tiết Phòng Nghỉ            | `/rooms/:id`                     | Thư viện ảnh chất lượng cao, diện tích m², danh mục tiện nghi, chính sách hoàn cọc (>48h).                                                     |
| **5**  | **Booking Room Form**  | Biểu Mẫu Đặt Phòng             | Modal Đặt Phòng                  | Nhập thông tin người đại diện, số đêm lưu trú, tự động tính tiền cọc 50%, kích hoạt khóa phòng (Lock 10 phút).                                 |
| **6**  | **Tour Page**          | Danh Mục Tour Trải Nghiệm      | `/tours`                         | Khám phá các tour biển đảo Sơn Trà, Cù Lao Chàm, lịch trình chi tiết và bảng giá niêm yết.                                                     |
| **7**  | **Tour Detail Page**   | Chi Tiết Tour & An Toàn        | `/tours/:id`                     | Xem chi tiết hành trình, cảnh báo an toàn bắt buộc (Luật Du lịch 2017), tình trạng chỗ trống còn lại.                                          |
| **8**  | **Booking Tour Form**  | Biểu Mẫu Đặt Tour              | Modal Đặt Tour                   | Chọn ngày khởi hành, số lượng khách tham gia, bảo hiểm du lịch đi kèm.                                                                         |
| **9**  | **Restaurant Page**    | Không Gian Ẩm Thực             | `/restaurant` (hoặc `/#dining`)  | Giới thiệu nhà hàng Ocean Restaurant, quầy bar, phong cách ẩm thực Á - Âu tiêu chuẩn 5 sao.                                                    |
| **10** | **Reservation Page**   | Đặt Bàn Nhà Hàng               | `/restaurant/reservation`        | Chọn ngày giờ (time slot), số lượng khách, khu vực bàn mong muốn (VIP, hướng biển, gia đình).                                                  |
| **11** | **Menu Page**          | Thực Đơn & Room Service        | `/restaurant/menu`               | Danh mục món ăn kèm giá niêm yết, hỗ trợ khách đang lưu trú gọi món giao tận phòng 24/7.                                                       |
| **12** | **Payment (Sepay)**    | Cổng Thanh Toán Cọc Trực Tuyến | Modal QR / Cổng SePay            | Hiển thị mã VietQR động với số tiền chính xác và mã đơn tự sinh, lắng nghe Webhook IPN xử lý tức thời.                                         |
| **13** | **Confirm**            | Xác Nhận Giao Dịch Thành Công  | `/booking-success` (Modal)       | Thông báo đặt phòng/tour thành công, hiển thị Mã Đặt Chỗ, hướng dẫn nhận phòng và gửi Email xác nhận.                                          |
| **14** | **About Page**         | Về Chúng Tôi & Pháp Lý         | `/about`                         | Giới thiệu khách sạn, 5 giá trị cốt lõi, tuyên bố tuân thủ Nghị định 356/2025/NĐ-CP và Luật Cư trú.                                            |
| **15** | **Register**           | Đăng Ký Tài Khoản              | `/register`                      | Biểu mẫu tạo tài khoản thành viên mới: Họ tên, Email, SĐT, Mật khẩu.                                                                           |
| **16** | **Login**              | Đăng Nhập Hệ Thống             | `/login`                         | Xác thực đăng nhập bằng JWT, điều hướng thông minh theo quyền (Khách$\rightarrow$ Trang chủ, Nhân viên $\rightarrow$ Admin).                   |
| **17** | **Profile Page**       | Hồ Sơ Cá Nhân & Quyền Riêng Tư | `/profile`                       | Quản lý thông tin cá nhân, cập nhật số CCCD/Hộ chiếu (mã hóa AES-256), xem lịch sử giao dịch.                                                  |
| **18** | **My Booking Page**    | Dịch Vụ Đã Đặt Của Tôi         | `/my-bookings`                   | Tra cứu các phòng và tour đã đặt, xuất trình vé điện tử mã QR Code cho hướng dẫn viên điểm danh.                                               |

---

### PHÂN VÙNG 2: CỔNG QUẢN TRỊ & VẬN HÀNH (MANAGER SYSTEM / PMS & POS)

|  STT   | Tên Màn Hình (Draw.io)          | Tên Tiếng Việt Chuẩn            | URL / Thành Phần                     | Vai Trò & Chức Năng Chính                                                                                                                                    |
| :----: | :------------------------------ | :------------------------------ | :----------------------------------- | :----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **19** | **Manager System Page**         | Khung Điều Hành Quản Trị        | `/admin`                             | Layout thanh điều hướng bên (Sidebar), phân quyền truy cập theo vai trò (RBAC) cho Lễ tân, Bếp, HDV, Admin.                                                  |
| **20** | **Dashboard**                   | Bảng Tổng Quan & Báo Cáo USALI  | `/admin/overview`                    | Thống kê Tỷ lệ lấp đầy phòng (`Occupancy Rate %`), doanh thu phân loại chuẩn USALI, tính toán ADR, RevPAR và chức năng Kiểm toán đêm (Night Audit 23:59).    |
| **21** | **Manage Room**                 | Quản Lý Danh Mục Phòng          | `/admin/hang-phong`                  | Cấu hình hạng phòng, giá bán, tiện ích, số lượng phòng vật lý và trạng thái buồng phòng (`VACANT/CLEAN`, `DIRTY`, `MAINTENANCE`).                            |
| **22** | **Room Bookings**               | Bảng Điều Hành Lễ Tân           | `/admin/dat-phong`                   | Quản lý danh sách khách đến hôm nay (Expected Arrivals), khách đi hôm nay (Expected Departures), tiếp nhận khách vãng lai (Walk-in).                         |
| **23** | **Checkin**                     | Màn Hình Tiếp Nhận Lưu Trú      | Modal Check-in (`/admin/dat-phong`)  | Đối chiếu CCCD/Passport, kích hoạt mã hóa bảo mật, chọn gán số phòng vật lý sạch (`VACANT/CLEAN`), xuất file khai báo tạm trú Công an (BCA).                 |
| **24** | **Manage Restaurant & Menu**    | Quản Lý Thực Đơn & Bàn Ăn       | `/admin/mon-an` & `/admin/ban-an`    | Thiết lập danh mục món ăn, cập nhật trạng thái còn/hết món, sơ đồ bàn ăn và khu vực phục vụ.                                                                 |
| **25** | **Restaurant Bookings & Order** | Điều Phối Bàn & Bảng Bếp KDS    | `/admin/bep` & `/admin/fnb-billing`  | Màn hình KDS bếp cập nhật chế biến (`Chờ nấu` $\rightarrow$ `Đang nấu` $\rightarrow$ `Đã phục vụ`), tiếp nhận order Room Service và quẹt thanh toán tại bàn. |
| **26** | **Manage Tour**                 | Quản Lý Danh Mục Tour           | `/admin/tours` (Master Data)         | Thiết lập lịch trình tour, số chỗ tối đa, giá vé, cảnh báo an toàn và chính sách bảo hiểm du lịch.                                                           |
| **27** | **Tour Bookings**               | Điều Phối Tour & Manifest HDV   | `/admin/guide-tours`                 | Hướng dẫn viên theo dõi lịch trình tour trong ngày, mở danh sách đoàn khách (Tour Manifest) và quét mã QR điểm danh (Take Attendance).                       |
| **28** | **Folio** _(Tâm điểm)_          | Quản Lý Master Folio Phòng      | Modal / Bảng Kê Folio                | **Trái tim kế toán PMS:** Tự động tập hợp mọi khoản ghi nợ phát sinh từ lưu trú, hóa đơn ăn uống (F&B) và vé tour du lịch vào từng phòng khách.              |
| **29** | **Checkout**                    | Quyết Toán Folio & Trả Phòng    | Modal Check-out (`/admin/dat-phong`) | Rà soát số dư nợ Folio, cấn trừ tiền cọc 50%, thanh toán số dư dứt điểm (`Folio Balance = 0`), in & gửi Hóa đơn điện tử VAT, đổi phòng sang `VACANT/DIRTY`.  |
| **30** | **Deletion request (NĐ 356)**   | Quản Lý Quyền Xóa Dữ Liệu       | `/admin/yeu-cau-du-lieu`             | Tiếp nhận và xét duyệt các yêu cầu xóa dữ liệu cá nhân của khách sau kỳ nghỉ, thực thi ẩn danh hóa (Anonymization) trong vòng 72 giờ theo Luật định.         |
| **31** | **Manage Account**              | Quản Lý Người Dùng & Phân Quyền | `/admin/tai-khoan`                   | Quản trị tài khoản nhân viên, cấp phát vai trò RBAC (`RECEPTIONIST`, `FNB_STAFF`, `TOUR_GUIDE`, `MANAGER`, `ADMIN`).                                         |

---

## 4. CHI TIẾT 6 BUSINESS FLOWS GẮN LIỀN VỚI SƠ ĐỒ MÀN HÌNH

---

### LUỒNG 1 (BF-01): ĐẶT PHÒNG NGHỈ DƯỠNG & THANH TOÁN CỌC TRỰC TUYẾN

_Hành trình trên sơ đồ:_ `Home Page` $\rightarrow$ `Rooms Page` $\rightarrow$ `Room Detail Page` $\rightarrow$ `Booking Room Form` $\rightarrow$ `Payment (Sepay)` $\rightarrow$ `Confirm`

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Khách Hàng
    participant UI_Home as Home Page (/)
    participant UI_Rooms as Rooms Page (/rooms)
    participant UI_Detail as Room Detail Page
    participant UI_Form as Booking Room Form
    participant UI_Pay as Payment (Sepay)
    participant UI_Confirm as Confirm

    Guest->>UI_Home: Chọn ngày Check-in/out, số lượng khách tại SearchBar
    UI_Home->>UI_Rooms: Chuyển hướng kèm bộ lọc tìm kiếm
    Guest->>UI_Rooms: Xem danh sách hạng phòng trống và so sánh giá
    Guest->>UI_Detail: Bấm xem chi tiết phòng, tiện ích và hình ảnh
    Guest->>UI_Detail: Nhấn nút "Đặt Phòng Ngay"
    UI_Detail->>UI_Form: Mở Form Đặt Phòng (Nhập thông tin người đặt)
    Guest->>UI_Form: Điền Họ tên, Email, SĐT, ghi chú phòng
    UI_Form->>UI_Form: Khóa phòng tạm thời (Lock 10 phút) & tính cọc 50%
    Guest->>UI_Form: Xác nhận thanh toán đặt cọc
    UI_Form->>UI_Pay: Hiển thị cổng thanh toán quét mã VietQR tự động
    Guest->>UI_Pay: Quét mã QR chuyển khoản qua ứng dụng ngân hàng
    UI_Pay-->>UI_Confirm: Webhook SePay ghi nhận giao dịch thành công (200 OK)
    UI_Confirm->>Guest: Hiển thị Mã Đơn Đặt Phòng (#BK-XXXX) & Gửi Email xác nhận
```

---

### LUỒNG 2 (BF-02): ĐÓN TIẾP KHÁCH, CHECK-IN & KHAI BÁO TẠM TRÚ

_Hành trình trên sơ đồ:_ `Manager System Page` $\rightarrow$ `Manage Room` $\rightarrow$ `Room Bookings` $\rightarrow$ `Checkin` $\rightarrow$ **`Folio`**

```mermaid
sequenceDiagram
    autonumber
    actor Receptionist as Lễ Tân Quầy
    participant UI_Mgr as Manager System Page (/admin)
    participant UI_Bookings as Room Bookings (/admin/dat-phong)
    participant UI_Checkin as Màn Hình Checkin
    participant Folio as Master Folio Engine
    participant Police as Xuất File Công An (BCA)

    Receptionist->>UI_Mgr: Đăng nhập quyền RECEPTIONIST
    UI_Mgr->>UI_Bookings: Mở danh sách khách đến hôm nay (Expected Arrivals)
    Receptionist->>UI_Bookings: Tìm kiếm khách theo Mã Đơn hoặc Tên
    Receptionist->>UI_Checkin: Bấm nút "Thực hiện Check-in"
    UI_Checkin->>Receptionist: Đối soát thông tin khách, nhập số CCCD/Passport
    Note over UI_Checkin: Mã hóa đối xứng AES-256-GCM theo NĐ 356/2025
    Receptionist->>UI_Checkin: Chọn số phòng vật lý khả dụng (Trạng thái VACANT/CLEAN)
    Receptionist->>UI_Checkin: Bấm "Xác nhận Check-in & Mở Folio"
    UI_Checkin->>Folio: Khởi tạo Master Folio phòng (Ghi nhận tiền cọc 50%)
    UI_Checkin-->>UI_Bookings: Cập nhật phòng sang OCCUPIED/CLEAN, Booking sang CHECKED_IN
    UI_Bookings->>Police: Xuất danh sách khai báo tạm trú điện tử (Luật Cư trú 2020)
```

---

### LUỒNG 3 (BF-03): GỌI MÓN ROOM SERVICE, BẾP KDS & GHI NỢ PHÒNG (CHARGE TO ROOM)

_Hành trình trên sơ đồ:_ `Restaurant Page` $\rightarrow$ `Menu Page` $\rightarrow$ `Restaurant Bookings & Order` $\rightarrow$ **`Folio`**

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Khách Phòng 302
    participant UI_Menu as Menu Page (/restaurant/menu)
    participant UI_KDS as Restaurant Bookings & Order (/admin/bep)
    actor Chef as Nhân Viên Bếp
    participant Folio as Master Folio Phòng 302

    Guest->>UI_Menu: Xem thực đơn nhà hàng, chọn món vào giỏ hàng
    Guest->>UI_Menu: Nhập số phòng (302) và ghi chú chế biến
    Guest->>UI_Menu: Bấm "Gửi Yêu Cầu Gọi Món"
    UI_Menu-->>UI_KDS: Đẩy phiếu KOT thời gian thực (Trạng thái: PENDING)
    Chef->>UI_KDS: Nhận đơn, bấm "Bắt Đầu Nấu" (Trạng thái: COOKING)
    Chef->>UI_KDS: Nấu xong, bấm "Hoàn Tất Chế Biến" (Trạng thái: DELIVERED)
    Chef->>Guest: Bàn giao món ăn tận phòng nghỉ 302
    Guest->>Chef: Ký hóa đơn Room Service "Ghi nợ vào phòng" (Charge to Room)
    UI_KDS->>Folio: Ghi nhận khoản nợ ăn uống vào Master Folio của phòng 302
```

---

### LUỒNG 4 (BF-04): ĐẶT TOUR DU LỊCH, MANIFEST & ĐIỂM DANH HÀNH KHÁCH

_Hành trình trên sơ đồ:_ `Tour Page` $\rightarrow$ `Tour Detail Page` $\rightarrow$ `Booking Tour Form` $\rightarrow$ `Payment (Sepay)` $\rightarrow$ `Tour Bookings` $\rightarrow$ **`Folio`**

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Khách Hàng
    participant UI_Tour as Tour Page & Detail (/tours)
    participant UI_Form as Booking Tour Form
    participant UI_Pay as Payment (Sepay) / Ghi Nợ Folio
    participant UI_Guide as Tour Bookings (/admin/guide-tours)
    actor Guide as Hướng Dẫn Viên

    Customer->>UI_Tour: Xem lịch trình tour Sơn Trà & dự báo thời tiết Đà Nẵng
    Customer->>UI_Tour: Nhấn "Đặt Tour Ngay"
    UI_Tour->>UI_Form: Chọn ngày đi tour, số lượng người tham gia
    Customer->>UI_Pay: Thanh toán trực tuyến (hoặc chọn Ghi nợ vào phòng Folio)
    UI_Pay-->>Customer: Cấp Vé Tour Điện Tử có chứa mã QR Code duy nhất
    Note over Guide, UI_Guide: Ngày khởi hành tour thực tế
    Guide->>UI_Guide: Mở Lịch trình tour hôm nay và xem Danh Sách Hành Khách (Manifest)
    Customer->>Guide: Xuất trình mã QR trên điện thoại
    Guide->>UI_Guide: Quét mã QR để điểm danh hành khách (Attended = True)
    Guide->>UI_Guide: Kết thúc hải trình, bấm "Xác Nhận Hoàn Tất Tour"
    UI_Guide-->>Customer: Tự động gửi Email/SMS mời đánh giá 5 sao
```

---

### LUỒNG 5 (BF-05): TỔNG HỢP FOLIO, XUẤT HÓA ĐƠN VAT & CHECK-OUT TRẢ PHÒNG

_Hành trình trên sơ đồ:_ `Room Bookings` $\rightarrow$ **`Folio`** $\rightarrow$ `Checkout`

```mermaid
sequenceDiagram
    autonumber
    actor Guest as Khách Trả Phòng
    actor Receptionist as Lễ Tân Quầy
    participant UI_Bookings as Room Bookings (/admin/dat-phong)
    participant Folio as Master Folio Engine
    participant UI_Checkout as Checkout Modal & Hóa Đơn VAT

    Guest->>Receptionist: Thông báo trả phòng tại quầy lễ tân
    Receptionist->>UI_Bookings: Mở danh sách khách trả hôm nay (Expected Departures)
    Receptionist->>UI_Checkout: Bấm nút "Thực hiện Check-Out"
    UI_Checkout->>Folio: Truy vấn toàn bộ danh mục chi phí trong kỳ lưu trú
    Folio-->>UI_Checkout: Tổng hợp: Tiền phòng + Chi phí F&B + Vé Tour - Tiền cọc 50%
    Note over UI_Checkout: Bắt buộc số dư nợ Folio = 0 mới được đóng phòng
    UI_Checkout->>Receptionist: Hiển thị Hóa Đơn Tổng Hợp (Consolidated Invoice)
    Receptionist->>Guest: Báo số dư thực tế cần thanh toán thêm
    Guest->>Receptionist: Thanh toán bằng Thẻ POS / Tiền mặt / Chuyển khoản
    Receptionist->>UI_Checkout: Xác nhận thanh toán thành công (Folio Balance = 0.00)
    Receptionist->>UI_Checkout: Bấm "Xác Nhận Trả Phòng & Xuất Hóa Đơn VAT"
    UI_Checkout-->>UI_Bookings: Đóng Folio, Booking sang CHECKED_OUT, Phòng sang VACANT/DIRTY
    UI_Checkout-->>Guest: In hóa đơn nhiệt tại quầy và gửi file PDF qua Email
```

---

### LUỒNG 6 (BF-06): ĐÓNG NGÀY KINH DOANH (NIGHT AUDIT) & BÁO CÁO DOANH THU USALI

_Hành trình trên sơ đồ:_ `Manager System Page` $\rightarrow$ `Dashboard` (USALI & Night Audit)

```mermaid
sequenceDiagram
    autonumber
    actor Auditor as Quản Trị / Night Auditor
    participant UI_Mgr as Manager System Page (/admin)
    participant UI_Dash as Dashboard (/admin/overview)
    participant AuditEngine as Night Audit Engine (23:59)
    participant Report as Xuất Báo Cáo Excel/PDF

    Auditor->>UI_Mgr: Đăng nhập quyền MANAGER / ADMIN
    UI_Mgr->>UI_Dash: Mở màn hình Thống kê Tổng quan
    Auditor->>UI_Dash: Rà soát các giao dịch treo và phòng chưa thanh toán
    Auditor->>UI_Dash: Bấm nút "Kích Hoạt Night Audit (Đóng Ngày Kinh Doanh)"
    UI_Dash->>AuditEngine: Tự động kết chuyển chi phí đêm phòng vào Folio
    AuditEngine->>AuditEngine: Khóa sổ ngày kinh doanh (Day Closing Lock)
    AuditEngine->>UI_Dash: Cập nhật chỉ số KPI: Occupancy Rate %, ADR, RevPAR
    UI_Dash->>UI_Dash: Hiển thị cơ cấu doanh thu theo chuẩn tài chính USALI:
    Note over UI_Dash: 1. Rooms Revenue | 2. F&B Revenue | 3. Minor Operated Dept (Tours)
    Auditor->>Report: Tải file Báo cáo tài chính định kỳ (Excel đa sheet / PDF có dấu)
```

---

## 5. CÁC QUY TẮC NGHIỆP VỤ & XỬ LÝ NGOẠI LỆ TRÊN GIAO DIỆN

1. **Quy tắc Kiểm soát Xung đột Phòng (Double-Booking Prevention):**
   - Khi khách truy cập `Booking Room Form` và bước vào màn hình `Payment (Sepay)`, hệ thống kích hoạt cơ chế khóa tạm thời (Pessimistic Lock) trong 10 phút.
   - Nếu có khách thứ hai cố gắng đặt cùng một phòng trong khoảng thời gian đó, giao diện sẽ hiển thị thông báo lỗi màu hổ phách: _“Phòng này đang được giữ chỗ thanh toán bởi một khách hàng khác. Vui lòng chọn hạng phòng tương đương hoặc quay lại sau ít phút.”_
2. **Quy tắc Chốt chặn Check-out Hợp nhất (Consolidated Invoice Lock):**
   - Tại màn hình `Checkout`, nếu `Folio Balance > 0.00` (khách còn nợ tiền ăn uống Room Service hoặc tiền vé Tour chưa thanh toán), nút _"Hoàn tất Check-Out"_ sẽ bị vô hiệu hóa kèm cảnh báo đỏ: _“Không thể đóng phòng! Số dư Master Folio chưa cân bằng (Còn nợ {Số_tiền} ₫). Vui lòng thanh toán dứt điểm.”_
3. **Quy tắc Quyền Xóa Dữ Liệu (Right to Deletion - Nghị định 356/2025/NĐ-CP):**
   - Khách chỉ có thể gửi yêu cầu xóa dữ liệu tại `Profile Page` khi không còn bất kỳ đặt phòng nào đang ở trạng thái `CONFIRMED` hoặc `CHECKED_IN`.
   - Tại màn hình `Deletion request (NĐ 356)`, Admin có đồng hồ đếm ngược 72 giờ để xét duyệt. Khi được duyệt, hệ thống ẩn danh hóa (Anonymize) họ tên, mã hóa hủy số CCCD, nhưng giữ lại chứng từ hóa đơn phục vụ kiểm toán tài chính 5 năm theo Luật Kế toán.
4. **Quy tắc Đồng bộ Giao diện Vinpearl Luxury (100% Tiếng Việt có dấu):**
   - Mọi tiêu đề trên màn hình công cộng tự động sử dụng font Serif `EB Garamond`.
   - Toàn bộ nhãn, thông báo, modal và nút bấm trên tất cả các màn hình bắt buộc hiển thị **100% tiếng Việt có dấu chuẩn xác**, tuyệt đối không dùng tiếng Việt không dấu.

---

## 6. KẾT LUẬN

Tài liệu này đã **chuẩn hóa và hợp nhất hoàn toàn** giữa:

- **Tư duy kiến trúc sơ đồ Draw.io của dự án:** Trực quan, mạch lạc, lấy Master Folio làm trung tâm thanh toán tích hợp.
- **Quy chuẩn phần mềm quốc tế:** Đáp ứng đầy đủ tiêu chuẩn khách sạn AHLEI Guest Cycle, quy trình KOT bếp, chuẩn kế toán USALI và các văn bản pháp luật hiện hành của Việt Nam (NĐ 356/2025, Luật Cư trú 2020, Luật Du lịch 2017).
