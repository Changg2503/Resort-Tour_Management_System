# CẨM NANG TRIỂN KHAI KỸ THUẬT & KIỂM THỬ (IMPLEMENTATION SPECIFICATION)

## HỆ THỐNG QUẢN LÝ NGHỈ DƯỠNG & TOUR DU LỊCH SINH THÁI — PHUCNGUYEN RESORT & TOUR HUB

- **Môn học:** ISP392 / IS2005 — Khóa Fall 2026
- **Nhóm thực hiện:** IS2005-EIS_G2
- **Vị trí source code thực tế:** [`05_Development/`](../05_Development/)
  - Backend: [`05_Development/backend/`](../05_Development/backend/) (Spring Boot 4 / Java 21)
  - Frontend: [`05_Development/frontend/`](../05_Development/frontend/) (React 19 + TypeScript + Vite + Tailwind CSS v4)
  - Database: [`05_Development/database/`](../05_Development/database/) (MySQL Schema DDL 33 bảng)

---

## 📌 1. MỤC TIÊU CỦA THƯ MỤC `04_Implement`

Thư mục này đóng vai trò là **"Cẩm nang kỹ thuật thực thi"** của toàn bộ dự án, tập trung giải thích:
1. **Hệ thống được ráp nối như thế nào?** (Kiến trúc phân tầng 3-tier, luồng dữ liệu, Master Folio Hub).
2. **Tích hợp bên thứ ba ra sao?** (SePay VietQR, OpenWeatherMap Adaptive Cache, Mailgun SMTP).
3. **Chiến lược dữ liệu & migration:** Thứ tự thực thi DDL và dữ liệu mẫu khởi tạo.
4. **Kế hoạch kiểm thử chất lượng:** Kịch bản kiểm thử (Test Cases) cho 6 Business Flows cốt lõi.
5. **Đóng gói & Triển khai:** Hướng dẫn cấu hình môi trường `.env`, build production và chạy Docker.

---

## 🏗️ 2. CẤU TRÚC TÀI LIỆU KỸ THUẬT TRONG FOLDER `04_Implement`

| STT | Tài Liệu | Tên File | Vai Trò & Nội Dung Chính |
| :---: | :--- | :--- | :--- |
| **01** | **Kiến trúc kỹ thuật hệ thống** | [`01_Technical_Architecture.md`](./01_Technical_Architecture.md) | Mô hình 3-tier, bảo mật Stateless JWT, phân quyền RBAC và kiến trúc trục Master Folio. |
| **02** | **Tài liệu tích hợp bên thứ ba** | [`02_Third_Party_Integrations.md`](./02_Third_Party_Integrations.md) | Đặc tả Webhook SePay VietQR, thuật toán Adaptive Cache OpenWeatherMap Đà Nẵng. |
| **03** | **Chiến lược Migration & Seed Data** | [`03_Database_Seeding_Strategy.md`](./03_Database_Seeding_Strategy.md) | Thứ tự nạp dữ liệu 33 bảng, dữ liệu mẫu demo cho Lễ tân, Bếp, HDV và Khách hàng. |
| **04** | **Kế hoạch & Kịch bản kiểm thử** | [`04_Test_Plan_&_Test_Cases.md`](./04_Test_Plan_&_Test_Cases.md) | Kịch bản kiểm thử hộp đen (Black-box Test), kiểm thử biên (Boundary), Test Case 6 Business Flows. |
| **05** | **Hướng dẫn triển khai & Môi trường** | [`05_Deployment_&_Environment_Setup.md`](./05_Deployment_&_Environment_Setup.md) | Hướng dẫn cài đặt JDK 21, Node.js 20, MySQL 8, biến môi trường `.env` và lệnh build production. |

---

## 🧭 2.1. BỘ ĐẶC TẢ SPEC-DRIVEN & TEST-DRIVEN THEO MODULE

Mỗi thư mục mang **mã tài liệu** làm tên, chứa 2 file:

- **TDS** (`*-IMP-*`) — đặc tả kỹ thuật theo mẫu [`00_Policy/PHASE-3_TDS.md`](../00_Policy/PHASE-3_TDS.md): truy vết UC/BR → code, gap hiện trạng, ADR, API, phân quyền, ràng buộc cho AI.
- **TDD** (`*-TDD-*`) — đặc tả kiểm thử theo mẫu [`00_Policy/PHASE-4_Test-Spec.md`](../00_Policy/PHASE-4_Test-Spec.md): test case viết trước code, Red Gate, tracker.

Tất cả tuân thủ [`03_Design/ADR-001_MVC_Architecture.md`](../03_Design/ADR-001_MVC_Architecture.md) và [`03_Design/Coding_Convention.md`](../03_Design/Coding_Convention.md).

| Thư mục | Phạm vi | TDS | TDD |
|---|---|---|---|
| [`EIS-G2-CORE-IMP-000/`](./EIS-G2-CORE-IMP-000/) | Hạ tầng dùng chung: bảo mật, xử lý lỗi, mã hóa CCCD, audit log, rate limit, **khung kiểm thử** | [TDS](./EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) | [TDD](./EIS-G2-CORE-IMP-000/EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) |
| [`EIS-G2-AUTH-IMP-001/`](./EIS-G2-AUTH-IMP-001/) | M1 — UC01–UC05: Đăng nhập, hồ sơ CCCD, tài khoản nhân viên, Master Data, quyền xóa dữ liệu | [TDS](./EIS-G2-AUTH-IMP-001/EIS-G2-AUTH-IMP-001_TDS_Auth-Profile-MasterData.md) | [TDD](./EIS-G2-AUTH-IMP-001/EIS-G2-AUTH-TDD-001_TestSpec_Auth-Profile-MasterData.md) |
| [`EIS-G2-ROOM-IMP-001/`](./EIS-G2-ROOM-IMP-001/) | M2 — UC06–UC10: Tìm phòng, đặt phòng & cọc, dashboard lễ tân, check-in/out, buồng phòng | [TDS](./EIS-G2-ROOM-IMP-001/EIS-G2-ROOM-IMP-001_TDS_Room-FrontDesk.md) | [TDD](./EIS-G2-ROOM-IMP-001/EIS-G2-ROOM-TDD-001_TestSpec_Room-FrontDesk.md) |
| [`EIS-G2-POS-IMP-001/`](./EIS-G2-POS-IMP-001/) | M3 — UC11–UC14: Room Service, đặt bàn, bếp KOT, Charge to Room | [TDS](./EIS-G2-POS-IMP-001/EIS-G2-POS-IMP-001_TDS_Restaurant-POS.md) | [TDD](./EIS-G2-POS-IMP-001/EIS-G2-POS-TDD-001_TestSpec_Restaurant-POS.md) |
| [`EIS-G2-TOUR-IMP-001/`](./EIS-G2-TOUR-IMP-001/) | M4 — UC15–UC19: Tour, đặt tour, manifest HDV, đánh giá | [TDS](./EIS-G2-TOUR-IMP-001/EIS-G2-TOUR-IMP-001_TDS_Tour-Feedback.md) | [TDD](./EIS-G2-TOUR-IMP-001/EIS-G2-TOUR-TDD-001_TestSpec_Tour-Feedback.md) |
| [`EIS-G2-BILL-IMP-001/`](./EIS-G2-BILL-IMP-001/) | M5 — UC20–UC24: Hóa đơn tổng hợp, thanh toán, Night Audit, báo cáo | [TDS](./EIS-G2-BILL-IMP-001/EIS-G2-BILL-IMP-001_TDS_Billing-Dashboard.md) | [TDD](./EIS-G2-BILL-IMP-001/EIS-G2-BILL-TDD-001_TestSpec_Billing-Dashboard.md) |

**Thứ tự thực hiện khuyến nghị:** CORE → M1 (vá IDOR) → M2 (mở Folio, chống đặt trùng) → M3, M4 → M5. Module 3 và 5 phụ thuộc việc M2 mở Folio khi check-in.

---

## ⚡ 3. SƠ ĐỒ KIẾN TRÚC TỔNG THỂ (SYSTEM ARCHITECTURE OVERVIEW)

```mermaid
graph TB
    subgraph CLIENT_TIER["CLIENT TIER (Giao Diện Trải Nghiệm)"]
        UI_Guest["Cổng Khách Hàng<br/>React 19 + Tailwind v4"]
        UI_Staff["Cổng Quản Trị & Vận Hành<br/>Lễ Tân, Bếp KDS, HDV, Admin"]
    end

    subgraph API_GATEWAY["SECURITY & ROUTING LAYER"]
        CORS["CORS Filter"]
        JWT_Filter["JWT Authentication Filter<br/>Stateless Bearer Token"]
        RBAC["Role-Based Access Control<br/>Phân Quyền Theo Vai Trò"]
    end

    subgraph BACKEND_TIER["BACKEND SERVICE TIER (Spring Boot 4 - Java 21)"]
        Booking_Service["Booking & Room Service<br/>Lock 10 phút, Gán phòng sạch"]
        Folio_Service["Master Folio Hub<br/>Sổ ghi nợ hợp nhất F&B + Tour"]
        FnB_Service["Restaurant & KDS Service<br/>Gọi món, Bếp realtime"]
        Tour_Service["Tour & Manifest Service<br/>Điểm danh QR"]
        Compliance_Service["Compliance Service<br/>Mã hóa CCCD AES-256, NĐ 356"]
        Weather_Service["Weather Service<br/>Adaptive Cache Đà Nẵng"]
    end

    subgraph DATA_TIER["DATA TIER"]
        MySQL[("MySQL 8.0 Database<br/>33 Bảng Dữ Liệu")]
    end

    subgraph EXTERNAL_TIER["EXTERNAL SERVICES"]
        SePay["Cổng Thanh Toán SePay<br/>VietQR Webhook IPN"]
        OpenWeather["OpenWeatherMap API<br/>Dự báo thời tiết"]
    end

    UI_Guest --> CORS
    UI_Staff --> CORS
    CORS --> JWT_Filter
    JWT_Filter --> RBAC
    RBAC --> Booking_Service
    RBAC --> Folio_Service
    RBAC --> FnB_Service
    RBAC --> Tour_Service
    RBAC --> Compliance_Service
    RBAC --> Weather_Service

    Booking_Service --> MySQL
    Folio_Service --> MySQL
    FnB_Service --> MySQL
    Tour_Service --> MySQL
    Compliance_Service --> MySQL

    SePay -. "Webhook Gạch Nợ Cọc" .-> Booking_Service
    Weather_Service -. "Scheduled Pull" .-> OpenWeather
```
