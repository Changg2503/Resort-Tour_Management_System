# CẤU TRÚC PHÂN RÃ CÔNG VIỆC (WORK BREAKDOWN STRUCTURE - WBS)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

Tài liệu này phân tách dự án thành 5 phân hệ công việc chính (Level 1) và các hạng mục triển khai chi tiết (Level 2 & Level 3).

---

## 1. SƠ ĐỒ CÂY PHÂN RÃ WBS

```
1. PHUCNGUYEN RESORT & TOUR HUB
├── 1.1. CỔNG TRẢI NGHIỆM KHÁCH HÀNG (CUSTOMER PORTAL)
│   ├── 1.1.1. Trang chủ & Tìm kiếm (Home Page & SearchBar)
│   ├── 1.1.2. Phân hệ Lưu trú & Đặt phòng (Rooms, RoomDetail, BookingForm)
│   ├── 1.1.3. Phân hệ Ẩm thực & Đặt bàn (Restaurant, Menu, Reservation, Room Service)
│   ├── 1.1.4. Phân hệ Tour du lịch biển đảo (TourList, TourDetail, BookingTourForm)
│   ├── 1.1.5. Cổng thanh toán cọc SePay (VietQR Payment Modal & Webhook)
│   ├── 1.1.6. Khu vực cá nhân (Login, Register, Profile, My Bookings)
│   └── 1.1.7. Widget Thời tiết Đà Nẵng (Realtime OpenWeather & Adaptive Cache)
│
├── 1.2. CỔNG VẬN HÀNH TIẾP TÂN & KHÁCH SẠN (FRONT DESK PMS)
│   ├── 1.2.1. Quản lý danh mục hạng phòng & sơ đồ phòng vật lý
│   ├── 1.2.2. Bảng điều hành tiếp đón khách (Expected Arrivals / Departures)
│   ├── 1.2.3. Quy trình tiếp nhận Check-in & Gán phòng sạch (VACANT/CLEAN)
│   ├── 1.2.4. Khai báo tạm trú chuẩn Bộ Công An (Xuất file tạm trú)
│   └── 1.2.5. Trục điều phối Master Folio & Quyết toán Check-out
│
├── 1.3. CỔNG NHÀ HÀNG & BẾP ĐIỀU PHỐI (F&B POS & KDS)
│   ├── 1.3.1. Quản lý danh mục món ăn & trạng thái còn/hết
│   ├── 1.3.2. Quản lý sơ đồ bàn ăn theo khu vực (Trong nhà, View biển, VIP)
│   ├── 1.3.3. Bảng điều hành KDS bếp (Màn hình trạng thái: Chờ nấu -> Nấu -> Đã phục vụ)
│   └── 1.3.4. Ghi nợ hóa đơn ăn uống vào phòng lưu trú (Charge to Room Folio)
│
├── 1.4. CỔNG ĐIỀU HÀNH TOUR & HƯỚNG DẪN VIÊN (TOUR MANAGEMENT)
│   ├── 1.4.1. Quản lý lịch trình tour, số chỗ tối đa & giá vé
│   ├── 1.4.2. Cấu hình cảnh báo an toàn biển đảo (Luật Du lịch 2017)
│   ├── 1.4.3. Bảng điều hành hướng dẫn viên (Guide Tour Dashboard)
│   ├── 1.4.4. Xuất danh sách hành khách đoàn (Tour Manifest)
│   └── 1.4.5. Điểm danh hành khách bằng quét mã QR Code trên vé điện tử
│
└── 1.5. CỔNG QUẢN TRỊ DOANH NGHIỆP & BẢO MẬT (ADMIN & COMPLIANCE)
    ├── 1.5.1. Dashboard phân tích kinh doanh (Occupancy Rate %, ADR, RevPAR)
    ├── 1.5.2. Báo cáo tài chính khách sạn chuẩn USALI (Doanh thu Phòng, F&B, Tour)
    ├── 1.5.3. Quy trình Kiểm toán đêm (Night Audit 23:59 tự động chốt doanh thu ngày)
    ├── 1.5.4. Quản trị người dùng & Phân quyền truy cập theo vai trò (RBAC)
    └── 1.5.5. Phân hệ Tuân thủ Nghị định 356 (Mã hóa CCCD & Xử lý xóa dữ liệu trong 72h)
```

---

## 2. BẢNG MÔ TẢ PHÂN RÃ CÔNG VIỆC CHI TIẾT (WBS DICTIONARY)

| Mã WBS | Gói Công Việc | Đầu Ra Bàn Giao (Deliverable) | Tiêu Chí Nghiệm Thu (Acceptance Criteria) |
| :--- | :--- | :--- | :--- |
| **1.1.2** | Phân hệ Lưu trú & Đặt phòng | Giao diện `/rooms`, `/rooms/:id`, Modal Booking | Tìm kiếm phòng trống chính xác theo ngày, hiển thị ảnh, khóa giữ phòng tạm 10 phút khi đặt. |
| **1.1.5** | Tích hợp cổng SePay | Modal QR Code & Webhook Controller | Tự sinh mã VietQR đúng số tiền cọc 50%, nhận Webhook IPN xử lý trong < 2 giây. |
| **1.2.3** | Quy trình Check-in | Modal Check-in tại quầy lễ tân | Đối chiếu CCCD (mã hóa AES-256), gán đúng phòng trạng thái CLEAN, mở sổ Master Folio. |
| **1.2.5** | Trục Master Folio | Modal Master Folio & Checkout | Tự động cộng nợ tiền phòng + F&B + Tour, cấn trừ cọc, dứt điểm số dư nợ = 0 để in hóa đơn VAT. |
| **1.3.3** | Bảng KDS bếp | Giao diện `/admin/bep` | Realtime cập nhật đơn gọi món phòng và ăn tại bàn, chuyển trạng thái chế biến mượt mà. |
| **1.4.5** | Điểm danh Tour QR | Màn hình `/admin/guide-tours` | Hướng dẫn viên quét camera hoặc nhập mã vé, hệ thống ghi nhận thời gian điểm danh. |
| **1.5.5** | Quản lý quyền riêng tư | Giao diện `/admin/yeu-cau-du-lieu` | Tiếp nhận đơn xóa dữ liệu cá nhân, thực hiện ẩn danh hóa trong tối đa 72 giờ. |
