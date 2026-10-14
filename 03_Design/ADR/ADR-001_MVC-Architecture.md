# ADR-001 — Lựa chọn kiến trúc MVC Pattern cho hệ thống Hotel Management

**Status:** `Accepted`
**Date:** 2026-09-30
**Deciders:** Nhóm G2 — ISP392-SU26 (Backend Team, Frontend Team, Project Lead)
**Context tags:** #architecture #mvc #layered #spring-boot #react #backend #frontend
**US References:** `US-AUTH-001`, `US-BOOK-001`, `US-MENU-001` ⭐ *CASE 2.0*
**BR References:** `BR-ARCH-001` ⭐ *CASE 2.0*

---

## Context — Bối cảnh

### Vấn đề cần giải quyết

Hệ thống **Hotel Management** (ISP392-SU26) cần quản lý nhiều nghiệp vụ phức tạp:
- Đặt phòng (DatPhong), quản lý phòng (Phong/HangPhong)
- Đặt bàn nhà hàng (DatBan), quản lý món ăn (MonAn)
- Khai báo lưu trú (KhaiBaoLuuTru) theo Luật Cư trú
- Xác thực & phân quyền người dùng (Auth, JWT)

Nhóm cần **thống nhất một kiến trúc** để:
1. Mọi thành viên (kể cả người ít kinh nghiệm code) đều hiểu và làm đúng
2. Dễ tìm lỗi — biết lỗi nằm ở layer nào
3. Không bị nhầm lẫn giữa phần nhận request và phần xử lý nghiệp vụ

### Ràng buộc kỹ thuật hiện tại

| Ràng buộc | Chi tiết |
|-----------|----------|
| Backend | Spring Boot 3.x + Spring Security + JPA/Hibernate |
| Frontend | React + Vite (SPA) |
| Database | MySQL 8 |
| Auth | JWT Token (stateless) |
| Team size | ~6 người, kỹ năng khác nhau |

### Ràng buộc pháp lý

- **Nghị định 356/2025/NĐ-CP** — Bảo vệ dữ liệu cá nhân: CCCD phải được che/mã hoá đúng layer
- **Luật Cư trú** — Khai báo lưu trú: dữ liệu khách phải được lưu đúng cấu trúc

---

## Options Considered — Các lựa chọn đã xem xét

| Option | Mô tả | Pros | Cons |
|--------|-------|------|------|
| **A — MVC Layered** (chọn) | Chia code thành 3 lớp rõ ràng: Controller → Service → Repository. Frontend React gọi API. | Dễ hiểu, chuẩn Spring Boot, dễ debug, team quen | Phải tuân thủ kỷ luật chia layer |
| **B — Monolith (JSP/Thymeleaf)** | Backend Spring MVC render HTML trực tiếp, không có frontend riêng | Ít setup hơn | Khó bảo trì, không phù hợp SPA, không reuse API |
| **C — Microservices** | Tách thành nhiều service độc lập (booking-service, menu-service, auth-service) | Scale tốt, độc lập deploy | Quá phức tạp cho team sinh viên, overhead lớn |
| **D — Event-Driven (CQRS)** | Tách luồng đọc và ghi, dùng event bus | Performance cao | Độ phức tạp rất cao, không phù hợp scope dự án |

---

## Decision — Quyết định

> **Chúng ta chọn Option A: MVC Layered Architecture** với cấu trúc:
> - **Backend:** Spring Boot theo mô hình Controller → Service Interface → ServiceImpl → Repository → Entity
> - **Frontend:** React SPA gọi REST API từ backend
> - **Dữ liệu trung gian:** DTO (Request/Response) để tách biệt Entity khỏi API

### Cấu trúc package đã áp dụng (thực tế trong dự án)

```
com.dev.backend/
├── controller/          ← Nhận HTTP Request, trả HTTP Response
│   ├── DatPhongController.java
│   ├── AuthController.java
│   └── MonAnController.java
├── service/             ← Interface định nghĩa nghiệp vụ
│   └── impl/            ← Logic nghiệp vụ thực sự
│       ├── DatPhongServiceImpl.java
│       └── AuthServiceImpl.java
├── repository/          ← Giao tiếp với Database
├── entity/              ← Bảng trong Database (JPA Entity)
├── dto/
│   ├── request/         ← Dữ liệu nhận từ client
│   └── response/        ← Dữ liệu trả về client
├── mapper/              ← Chuyển đổi Entity <-> DTO
├── exception/           ← Xử lý lỗi toàn hệ thống
├── security/            ← JWT, Spring Security
└── config/              ← Cấu hình (CORS, Swagger, Bean)
```

---

## Rationale — Lý do chọn MVC

### Lý do 1: Team dễ hiểu và thực hiện đúng

MVC tách code thành 3 vai trò rõ ràng. Khi làm tính năng mới (ví dụ: Đặt phòng), mỗi người biết mình cần làm gì:

```
[Luồng tạo đặt phòng — Code truy vết thực tế]

POST /api/dat-phong
    │
    ▼
DatPhongController.java (line 23-29)
    │  Nhận request từ client
    │  Lấy username từ JWT token
    │  Gọi datPhongService.taoDatPhong(request, username)
    │
    ▼
DatPhongServiceImpl.java (line 40-129)
    │  Validate ngày check-in, check-out
    │  Validate số điện thoại
    │  Validate CCCD (nếu có)
    │  Tính toán tiền phòng, tiền cọc
    │  Tạo mã booking (BK + timestamp)
    │  Lưu DongYDuLieu (Consent theo NĐ356)
    │
    ▼
DatPhongRepository.java
    │  Lưu vào bảng dat_phong (MySQL)
    │
    ▼
DatPhongResponse <- trả về cho Controller -> Client
```

### Lý do 2: Dễ tìm lỗi (Debug) theo layer

Khi có bug, nhìn vào **loại lỗi** → biết **tìm ở đâu**:

| Loại lỗi | Tìm ở Layer | Ví dụ cụ thể |
|----------|-------------|--------------|
| Lỗi 403 Forbidden | `controller/` (Security annotation) | `@PreAuthorize("hasAnyRole('ADMIN')")` |
| Lỗi logic tính tiền sai | `service/impl/` | `DatPhongServiceImpl.java` line 83 |
| Lỗi không tìm thấy dữ liệu | `repository/` | Query JPA sai |
| Lỗi cấu trúc JSON trả về | `dto/response/` | Thiếu field trong `DatPhongResponse` |
| Lỗi validate request | `dto/request/` + `service/impl/` | Regex kiểm tra SĐT/CCCD |

### Lý do 3: Chuẩn công nghiệp, Spring Boot tự nhiên theo MVC

Spring Boot được thiết kế theo MVC. Các annotation đã phân tầng rõ ràng:
- `@RestController` → tầng Controller
- `@Service` → tầng Service
- `@Repository` → tầng Repository
- `@Entity` → Model (bảng Database)

---

## Consequences — Hệ quả

**Positive:**
- Mỗi thành viên biết rõ mình cần tạo file ở package nào
- Code review dễ hơn: reviewer biết từng file làm gì
- Bảo trì dễ: thêm tính năng không sợ làm vỡ tính năng khác
- Tuân thủ pháp lý rõ ràng: logic che CCCD nằm hẳn ở `ServiceImpl`, không rải rác

**Negative (trade-offs accepted):**
- Phải tạo thêm file DTO cho mỗi tính năng (Request + Response)
- Cần tạo Interface Service trước khi viết ServiceImpl
- Nếu không kỷ luật, dễ bị viết logic nghiệp vụ vào Controller (vi phạm MVC)

**Risks:**
- **Risk cao:** Controller chứa logic nghiệp vụ — kiểm tra khi review, đảm bảo Controller chỉ gọi Service
- **Risk trung bình:** ServiceImpl quá to (God Service) — nên tách nhỏ theo nhóm tính năng
- **Risk thấp:** Dùng Entity trực tiếp trong API response — phải dùng DTO, không trả Entity ra ngoài

**Compliance Impact:** ⭐ *CASE 2.0*
- **NĐ 356/2025:** Logic che CCCD (`maskIdNumber`) PHẢI nằm trong `ServiceImpl`, không được nằm ở Controller hay Repository
- **Luật Cư trú:** `KhaiBaoLuuTru` phải được tạo trong `checkInLuuTru()` của ServiceImpl, không được bỏ qua
- **GDPR-lite:** `DongYDuLieu` (Consent) phải được lưu khi khách tích ô đồng ý — logic này nằm trong `taoDatPhong()` ServiceImpl

**Decisions unlocked (ADR tiếp theo có thể viết):**
- ADR-002: Chiến lược xử lý Exception toàn hệ thống (GlobalExceptionHandler)
- ADR-003: Quy tắc đặt tên DTO Request/Response
- ADR-004: Quy tắc phân quyền theo Role (RBAC với Spring Security)
- ADR-005: Chiến lược logging và audit trail

---

## §AI Prompt Constraint ⭐ CASE 2.0 — BẮT BUỘC

> **Đóng góp cốt lõi của CASE 2.0.** Đoạn text dưới đây sẽ được **inject trực tiếp** vào AI prompt khi implement tại Phase 5.
> Mỗi constraint phải **specific** và **actionable** — không generic.
> ADR thiếu section này = ADR chưa hoàn chỉnh theo CASE 2.0.

```
Theo ADR-001 (MVC Architecture):

1. PHẢI tạo đúng 3 layer: Controller nhan request -> Service xu ly nghiep vu -> Repository truy cap DB.
   Khong duoc viet SQL hay JPA query truc tiep trong Controller hoac Service.

2. KHONG duoc tra Entity (JPA @Entity) ra ngoai API response.
   Phai chuyen doi sang DTO (dto/response/) truoc khi return tu Controller.
   Sai vi du: return ResponseEntity<DatPhong>(...) — KHONG duoc phep.
   Dung: return ResponseEntity<DatPhongResponse>(...).

3. Validation du lieu dau vao PHAI thuc hien o ServiceImpl, KHONG phai Controller.
   Controller chi duoc dung @Valid cho bean validation co ban.
   Logic kiem tra ngay thang, regex SDT, CCCD -> dat trong ServiceImpl.

4. Identity/Auth lay tu Spring SecurityContextHolder hoac tham so Authentication authentication.
   KHONG duoc hardcode userId hay username trong Service.
   Username truyen tu Controller xuong Service qua tham so method.

5. Layer nao chiu trach nhiem che du lieu ca nhan (CCCD):
   ServiceImpl chiu trach nhiem — method maskIdNumber() va canViewFullIdNumber().
   Repository KHONG duoc loc theo role.
   Controller KHONG duoc tu quyet dinh che hay hien thi.
```

---

## Phu luc: So do luong MVC toan he thong

```
+-----------------------------------------------------------------+
|                     CLIENT (React SPA)                          |
|              Gui HTTP Request (JSON body + JWT token)           |
+---------------------------+-------------------------------------+
                            | HTTPS
                            v
+-----------------------------------------------------------------+
|              SPRING SECURITY FILTER CHAIN                       |
|    Kiem tra JWT -> Xac dinh user -> Set SecurityContext         |
+---------------------------+-------------------------------------+
                            |
                            v
+-----------------------------------------------------------------+
|                   CONTROLLER LAYER                              |
|  @RestController, @RequestMapping, @PreAuthorize               |
|  - Nhan request, lay Authentication                             |
|  - Goi Service method                                           |
|  - Wrap ket qua vao ResponseEntity                              |
|  - KHONG chua logic nghiep vu                                   |
+---------------------------+-------------------------------------+
                            | goi method
                            v
+-----------------------------------------------------------------+
|                   SERVICE LAYER                                  |
|  Interface (service/) + Implementation (service/impl/)          |
|  - Validate du lieu dau vao                                     |
|  - Xu ly nghiep vu (tinh tien, doi trang thai)                  |
|  - Goi Repository de doc/ghi DB                                 |
|  - Ap dung quy tac bao ve du lieu (che CCCD)                    |
|  - Chuyen Entity -> DTO Response                                |
+---------------------------+-------------------------------------+
                            | goi method
                            v
+-----------------------------------------------------------------+
|                  REPOSITORY LAYER                               |
|  JpaRepository<Entity, ID>                                      |
|  - Truy van DB bang Spring Data JPA                             |
|  - Tu dong sinh SQL tu method name                              |
|  - KHONG chua logic nghiep vu                                   |
+---------------------------+-------------------------------------+
                            | JDBC
                            v
+-----------------------------------------------------------------+
|                    MySQL Database                               |
|  hotel_management schema                                        |
+-----------------------------------------------------------------+
```

---
*Template version 2.0 — PrivacyOps Architecture Team — Tich hop CASE 2.0*
*ADR-001 duoc tao ngay 2026-09-30 boi nhom ISP392-SU26 G2*
*Section danh dau ⭐ la bo sung moi tu CASE 2.0 methodology.*
