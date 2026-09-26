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
