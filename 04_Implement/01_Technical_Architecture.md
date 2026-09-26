# ĐẶC TẢ KIẾN TRÚC KỸ THUẬT HỆ THỐNG (TECHNICAL ARCHITECTURE)

## DỰ ÁN: PHUCNGUYEN RESORT & TOUR HUB

---

## 1. TECH STACK LỰA CHỌN & LÝ DO

| Tầng Kiến Trúc | Công Nghệ Lựa Chọn | Phiên Bản | Lý Do Kỹ Thuật |
| :--- | :--- | :---: | :--- |
| **Frontend** | **React + Vite + TypeScript** | React 19 / TS 5.x | Tốc độ bundle nhanh gấp 20 lần Webpack, Type-safe 100% giúp giảm 90% lỗi runtime. |
| **Styling** | **Tailwind CSS v4** | v4.x (CSS-first) | Sử dụng CSS variables native hiện đại, thiết lập token `--radius: 0` tạo cảm giác luxury resort sắc nét. |
| **Icons & UI** | **Lucide React + Sonner** | Latest | Bộ icon tối giản, Sonner toast notification mượt mà cho trải nghiệm người dùng cao cấp. |
| **Backend** | **Spring Boot** | 4.0.6 (Java 21) | Virtual Threads (Project Loom) xử lý hàng ngàn request đồng thời, mô hình Enterprise chuẩn mực. |
| **Bảo Mật** | **Spring Security + jjwt** | 0.12.x | Stateless JWT Authentication, phân quyền khai báo tường minh qua `@PreAuthorize("hasRole(...)")`. |
| **ORM / Data** | **Spring Data JPA / Hibernate** | 6.x | Tối ưu hóa truy vấn qua Specification, xử lý Transactional ACID cho các giao dịch Folio phức tạp. |
| **Database** | **MySQL** | 8.0+ | Hỗ trợ JSON datatype, chuẩn quan hệ vững chắc cho 33 bảng dữ liệu. |

---

## 2. KIẾN TRÚC PHÂN TẦNG BACKEND (SPRING BOOT 4 LAYERED ARCHITECTURE)

Hệ thống tuân thủ nghiêm ngặt mô hình **Layered Architecture** nhằm đảm bảo nguyên lý Single Responsibility (SOLID):

```
backend/src/main/java/vn/phucnguyen/hotel/
├── config/              # Cấu hình Spring Security, CORS, OpenAPI Swagger, WebClient
├── controller/          # RESTful Endpoints (Nhận request DTO, validate, trả về ResponseDTO)
├── service/             # Business Logic Layer (Xử lý nghiệp vụ chính, @Transactional)
│   └── impl/            # Implementation cụ thể của các Interface
├── repository/          # Data Access Layer (Spring Data JPA Repositories)
├── entity/              # Database Mapping Entities (JPA @Entity, quan hệ 1-N, N-N)
├── dto/                 # Data Transfer Objects (RequestDTO, ResponseDTO tách biệt)
├── security/            # JWT Token Provider, UserDetailsService, JwtAuthenticationFilter
└── exception/           # GlobalExceptionHandler (@RestControllerAdvice xử lý lỗi tập trung)
```

---

## 3. TRỤC KẾT CHUYỂN DÒNG TIỀN MASTER FOLIO (CORE BUSINESS ENGINE)

Trái tim của hệ thống quản lý resort là **Master Folio**. Khác với các hệ thống bán hàng đơn lẻ, Master Folio đóng vai trò là "Sổ ghi nợ trung tâm":

```mermaid
sequenceDiagram
    autonumber
    participant Khach as Khách Hàng / Phòng 302
    participant FandB as POS Nhà Hàng (F&B)
    participant Tour as Phân Hệ Tour
    participant Folio as Master Folio (DatPhong)
    participant LeTan as Quầy Lễ Tân (Checkout)

    Note over Khach,Folio: 1. KHÁCH CHECK-IN & MỞ SỔ PHÒNG
    Khach->>Folio: Check-in nhận phòng -> Mở Master Folio (Ghi nợ tiền phòng: 5.000.000đ)
    
    Note over Khach,FandB: 2. SỬ DỤNG DỊCH VỤ F&B TẠI RESORT
    Khach->>FandB: Gọi món Room Service tại phòng (Tổng: 1.200.000đ)
    FandB->>Folio: Ghi nợ hóa đơn F&B vào phòng 302 (Charge to Room)
    
    Note over Khach,Tour: 3. ĐẶT TOUR BIỂN ĐẢO PHÁT SINH
    Khach->>Tour: Đặt thêm 2 vé Tour Cù Lao Chàm (Tổng: 1.600.000đ)
    Tour->>Folio: Ghi nợ hóa đơn Tour vào phòng 302
    
    Note over Folio,LeTan: 4. QUYẾT TOÁN CHECKOUT TỔNG HỢP
    LeTan->>Folio: Mở sổ Folio kiểm tra tổng nợ: 7.800.000đ
    Folio-->>LeTan: Cấn trừ tiền cọc đã trả lúc đặt phòng (50% = 2.500.000đ)
    LeTan->>Khach: Thu số dư dứt điểm còn lại: 5.300.000đ
    Khach->>LeTan: Quét mã QR thanh toán số dư dứt điểm
    Folio->>Folio: Cập nhật Folio Balance = 0 -> Đổi trạng thái phòng VACANT/DIRTY
    LeTan->>Khach: Xuất Hóa đơn điện tử VAT tổng hợp (Consolidated Invoice)
```
