# Resort-Tour_Management_System

# PhucNguyen Resort & Tour Hub — ISP392 FA26 (IS2005 EIS G2)

> **Hệ thống Quản lý Khách sạn, Nghỉ dưỡng & Tour Du lịch Sinh thái**
> Đồ án môn học ISP392 — Học kỳ Fall 2026 — Nhóm IS2005 EIS G2.

---

## 📌 Tổng quan nhanh

Hệ thống được thiết kế và xây dựng nhằm số hóa toàn diện quy trình vận hành của khu nghỉ dưỡng & du lịch sinh thái cao cấp PhucNguyen Resort, đồng thời tích hợp chặt chẽ việc tuân thủ pháp lý theo **Luật Bảo vệ Dữ liệu Cá nhân**, **Luật Cư trú** và **Luật Du lịch** Việt Nam.

### 📚 Tài liệu quan trọng

- **Hướng dẫn Commit & Push code**: [GUIDE_COMMIT.md](file:///GUIDE_COMMIT.md)
- **Bối cảnh & Kiến trúc chi tiết**: [.agents/rule/project-context.md](file:///.agents/rule/project-context.md)
- **Quy tắc lập trình Backend & Frontend**: [.agents/rule/coding-rule.md](file:///.agents/rule/coding-rule.md)
- **Thiết kế giao diện UI & Design Tokens (EN)**: [DESIGN.md](file:///DESIGN.md) hoặc [03_Design/DESIGN.md](file:///03_Design/DESIGN.md)
- **Đặc tả mẫu giao diện gốc (VI)**: [03_Design/front-end-template.md](file:///03_Design/front-end-template.md)
- **Đặc tả yêu cầu & Mô hình dữ liệu**: [02_Requirements/](file:///02_Requirements/)
- **Cơ sở pháp lý & Chính sách**: [00_Policy/](file:///00_Policy/)

---

## 🏗️ Cấu trúc thư mục dự án

```
FA26_ISP392_IS2005-EIS_G2/
├── .agents/                               # Cấu hình & context cho AI coding assistant
├── 00_Policy/                             # Văn bản pháp lý (Bảo vệ dữ liệu, Cư trú, Du lịch)
├── 01_Planning/                           # Kế hoạch phát triển dự án, Sprint Planning, WBS
├── 02_Requirements/                       # Yêu cầu hệ thống: Business Flow, Data Model, Use Case, RTM
├── 03_Design/                             # Tài liệu thiết kế giao diện & Design Spec
├── 04_Implement/                          # Kế hoạch tích hợp, triển khai & kiểm thử
├── 05_Development/                        # Mã nguồn thực tế của hệ thống
│   ├── backend/                           # Spring Boot 4.0.6 (Java 21) RESTful API
│   ├── frontend/                          # React 19 + TypeScript + Vite + Tailwind CSS v4
│   └── database/                          # Script MySQL DDL & Initial Data (33 bảng)
├── 06_Manual-Guide/                       # Tài liệu hướng dẫn sử dụng & vận hành
├── 07_Reports/                            # Báo cáo tiến độ, Meeting Minutes
├── 08_Documents-References/               # Tài liệu tham khảo, Slide thuyết trình
├── DESIGN.md                              # Bản sao Design Spec tiếng Anh tại root
└── README.md                              # Tổng quan dự án (file này)
```

---

## 🚀 Hướng dẫn chạy nhanh

### 1. Database

- Bật MySQL Server (port `3306`).
- Tạo database `hotel_management` với charset `utf8mb4`.
- Import file: `05_Development/database/hotel_management.sql`.

### 2. Backend (Spring Boot)

```bash
cd 05_Development/backend
./mvnw spring-boot:run
# Server chạy tại port 8080. Swagger UI: http://localhost:8080/swagger-ui.html
```

### 3. Frontend (React Vite)

```bash
cd 05_Development/frontend
npm install
npm run dev
# Web app chạy tại http://localhost:5173
```
