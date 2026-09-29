# KẾ HOẠCH SPRINT & CỘT MỐC TIẾN ĐỘ (SPRINT PLAN & TIMELINE)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

---

## 1. CÁC CỘT MỐC QUAN TRỌNG (MILESTONES)

| Cột Mốc | Tên Milestone | Ngày Dự Kiến | Mục Tiêu Bàn Giao |
| :---: | :--- | :---: | :--- |
| **M1** | **Project Kickoff & Requirements Freeze** | 10/09/2026 | Hoàn thiện Use Case, Context Diagram, 6 Business Flows, RTM và DB Schema 33 bảng. |
| **M2** | **Core Booking & Authentication Demo** | 25/09/2026 | Khách hàng đặt phòng cọc SePay thành công, Admin quản lý phòng, Đăng nhập phân quyền. |
| **M3** | **Integrated Folio & Operations** | 10/10/2026 | Hoàn tất POS Bếp, Tour Manifest, Master Folio kết chuyển tự động và Checkout dứt điểm. |
| **M4** | **Final Release & Compliance Audit** | 25/10/2026 | Báo cáo USALI, Night Audit, Xóa dữ liệu NĐ 356, Test E2E và đóng gói tài liệu nghiệm thu. |

---

## 2. CHI TIẾT 4 SPRINT PHÁT TRIỂN

### 🏃 SPRINT 1: NỀN TẢNG KIẾN TRÚC & PHÂN HỆ PHÒNG CƠ BẢN
- **Thời gian:** 01/09/2026 — 14/09/2026 (2 tuần)
- **Mục tiêu:** Dựng bộ khung Frontend (React Vite + Tailwind CSS v4) và Backend (Spring Boot 4 + MySQL); khởi tạo 33 bảng CSDL.
- **Hạng mục bàn giao:**
  - [x] Thiết lập Repo Git, cấu trúc thư mục chuẩn.
  - [x] Script MySQL DDL 33 bảng và dữ liệu mẫu khởi tạo.
  - [x] Cơ chế xác thực Stateless JWT (`/api/auth/login`, `/api/auth/register`).
  - [x] Giao diện Trang chủ, Khung Header/Footer, Trang danh sách phòng và chi tiết phòng.
- **Definition of Done (DoD):** Chạy được backend và frontend ở local không lỗi, đăng ký/đăng nhập sinh token chuẩn.

---

### 🏃 SPRINT 2: THANH TOÁN SEPAY, NHÀ HÀNG POS & TOUR BIỂN ĐẢO
- **Thời gian:** 15/09/2026 — 28/09/2026 (2 tuần)
- **Mục tiêu:** Hoàn thiện luồng đặt phòng và tích hợp thanh toán cọc SePay, mở rộng sang phân hệ F&B và Tour.
- **Hạng mục bàn giao:**
  - [x] Form đặt phòng kèm tính năng khóa phòng tạm thời 10 phút.
  - [x] Modal thanh toán quét mã VietQR tự động qua SePay Webhook.
  - [x] Quản lý menu món ăn, sơ đồ bàn và gọi món Room Service (MenuOrderPanel, FloatingCart).
  - [x] Bảng điều phối bếp KDS chuyển trạng thái chế biến.
  - [x] Danh mục tour biển đảo và đặt tour du lịch.
- **Definition of Done (DoD):** Quét mã QR cọc tiền thật/giả lập webhook chuyển trạng thái booking sang `CONFIRMED`.

---

### 🏃 SPRINT 3: TRÁI TIM HỆ THỐNG — TRỤC MASTER FOLIO & CHECKOUT
- **Thời gian:** 29/09/2026 — 12/10/2026 (2 tuần)
- **Mục tiêu:** Liên kết toàn bộ dòng tiền tiêu dùng của khách vào phòng lưu trú và thực hiện quyết toán Checkout.
- **Hạng mục bàn giao:**
  - [ ] Tiếp nhận Check-in tại quầy: gán phòng sạch, kích hoạt mã hóa CCCD AES-256.
  - [ ] Trục Master Folio: Tự động ghi nợ tiền phòng + F&B đơn gọi phòng + Vé tour.
  - [ ] Quy trình Checkout: Cấn trừ tiền cọc 50%, thanh toán nốt số dư dứt điểm (`Balance = 0`).
  - [ ] In và gửi Hóa đơn điện tử VAT tổng hợp cho khách qua email.
  - [ ] Widget thời tiết Đà Nẵng với cơ chế Adaptive Cache (OpenWeatherMap).
- **Definition of Done (DoD):** Một chu kỳ khách hàng (AHLEI Guest Cycle) từ Book $\rightarrow$ Checkin $\rightarrow$ Tiêu dùng $\rightarrow$ Checkout chạy trơn tru không lỗi.

---

### 🏃 SPRINT 4: KIỂM TOÁN ĐÊM, BÁO CÁO USALI & PHÁP LÝ NĐ 356
- **Thời gian:** 13/10/2026 — 26/10/2026 (2 tuần)
- **Mục tiêu:** Hoàn thiện các nghiệp vụ cao cấp của khách sạn và kiểm thử bàn giao nghiệm thu.
- **Hạng mục bàn giao:**
  - [ ] Dashboard phân tích tỷ lệ lấp đầy (`Occupancy Rate %`), tính toán ADR và RevPAR.
  - [ ] Báo cáo phân loại doanh thu chuẩn quốc tế USALI (Phòng, F&B, Dịch vụ khác).
  - [ ] Tác vụ tự động Kiểm toán đêm (Night Audit lúc 23:59).
  - [ ] Màn hình tiếp nhận và thực thi xóa dữ liệu cá nhân trong 72 giờ theo NĐ 356/2025/NĐ-CP.
  - [ ] Kiểm thử tự động (Unit Test, Integration Test) và hoàn thiện User Manual Guide.
- **Definition of Done (DoD):** Hệ thống đạt 100% test pass, sẵn sàng demo bảo vệ trước hội đồng đồ án.
