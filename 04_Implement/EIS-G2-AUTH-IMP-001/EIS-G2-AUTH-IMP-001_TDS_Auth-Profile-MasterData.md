# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0
# Đặc tả Kỹ thuật — Module 1: Xác thực, Hồ sơ, Master Data & Quyền xóa dữ liệu

| Field | Value |
|-------|-------|
| **Document ID** | `EIS-G2-AUTH-IMP-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Draft` |
| **Document Owner** | `[Thành viên phụ trách Module 1]` |
| **Author** | `[Tên] — Backend Developer` |
| **Reviewed by** | `[Tech Lead]` |
| **DPO Sign-off** | `[ ] Pending` *(bắt buộc — module xử lý CCCD, consent, quyền xóa dữ liệu)* |
| **Approved by** | `[Giảng viên hướng dẫn]` |
| **Last Review** | `2026-09-30` |
| **Based on EDS** | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md) |
| **Tuân thủ** | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-AUTH-TDD-001](EIS-G2-AUTH-TDD-001_TestSpec_Auth-Profile-MasterData.md) |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên — Backend] | Tạo tài liệu, đối chiếu UC01–UC05 với code hiện tại |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code)
1. [Tổng quan Module](#1-tổng-quan-module)
2. [Ma trận Truy vết & Gap Analysis](#2-ma-trận-truy-vết-traceability-matrix)
3. [ADR](#3-architecture-decision-records-adr)
4. [NFR & SLA](#4-non-functional-requirements--sla)
5. [Static Modeling](#5-static-modeling-mô-hình-tĩnh)
6. [Dynamic Modeling](#6-dynamic-modeling-mô-hình-động)
7. [Domain Event Catalog](#7-domain-event-catalog)
8. [Interface Specification](#8-interface-specification-đặc-tả-giao-diện)
9. [API Specification](#9-api-specification)
10. [Bảng mã lỗi](#10-bảng-mã-lỗi-error-codes)
11. [Quy trình Triển khai](#11-quy-trình-triển-khai-step-by-step)
12. [Rollback](#12-rollback--incident-runbook)
13. [Kịch bản Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết)
14. [Phương pháp Xác minh](#14-phương-pháp-xác-minh)
15. [Mẫu thử API](#15-mẫu-thử-thực-tế-api-verification-samples)
16. [Bảng phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix)
17. [AI Prompt Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 1 là **cổng vào và phòng hồ sơ** của resort: đăng ký, đăng nhập, lưu CCCD của khách, quản lý tài khoản nhân viên, quản lý danh mục phòng/món/tour, và xử lý yêu cầu "xóa dữ liệu của tôi" theo Nghị định 356.

**Tình trạng tổng quát theo Use Case:**

| Use Case | Đã có | Còn thiếu quan trọng nhất |
|---|---|---|
| UC01 Đăng ký, đăng nhập | Đăng ký, đăng nhập, đăng xuất | Xác thực email, khóa tài khoản khi sai 5 lần, mật khẩu mạnh, token 15 phút |
| UC02 Hồ sơ & CCCD | Không có API | Toàn bộ: lưu CCCD mã hóa, consent, upload ảnh giấy tờ |
| UC03 Tài khoản nhân viên | Không có API | Toàn bộ: tạo nhân viên, đổi vai trò, khóa tài khoản |
| UC04 Master Data | Hạng phòng, tour đầy đủ | Menu món ăn chưa có API quản trị. Hạng phòng cho phép giá 0 và ẩn khi đang có khách |
| UC05 Quyền xóa dữ liệu | Gửi và duyệt yêu cầu | Không kiểm tra booking đang hoạt động, ẩn danh chưa đủ, không theo dõi hạn 72 giờ |

**Hai lỗ hổng bảo mật nghiêm trọng cần sửa trước tiên:**

1. API cập nhật người dùng tìm tài khoản theo email trong nội dung request. **Bất kỳ ai đã đăng nhập đều đổi được mật khẩu của người khác**, kể cả Admin.
2. API xem chi tiết người dùng cho phép **bất kỳ ai đã đăng nhập xem thông tin của mọi tài khoản** chỉ bằng cách đổi ID.

---

## 1. Tổng quan Module

| Field | Value |
|-------|-------|
| **Module Name** | `M1 — Auth, Profiles & Master Data` |
| **Bounded Context** | `Identity & Access`, `Customer Profile`, `Catalog`, `Data Subject Rights` |
| **Data Classification** | `Sensitive-PII` |
| **Compliance Scope** | NĐ 356/2025 Điều 4, 5, 6 · Luật BVDLCN 91/2025 · Luật Du lịch 2017 Ch.VI · Luật Kế toán 2015 |
| **Upstream Dependencies** | CORE (`EncryptionService`, `AuditLogService`, `CommonException`), Email provider qua bảng `nhat_ky_thong_bao` |
| **Downstream Consumers** | M2 (booking cần user ACTIVE), M3, M4 (catalog), M5 (báo cáo cần user ẩn danh vẫn giữ hóa đơn) |

### 1.1. Use Case trong phạm vi

| UC | Tên | Actor chính | Priority |
|---|---|---|---|
| UC01 | Đăng ký & Đăng nhập bảo mật | Guest, mọi Staff | 🔴 |
| UC02 | Quản lý Profile & Upload CCCD/Passport | Customer | 🔴 |
| UC03 | Quản lý Tài khoản & Phân quyền Staff | Admin | 🔴 |
| UC04 | Quản lý Master Data (Phòng, Menu, Tour) | Admin, Manager | 🟠 |
| UC05 | Thực thi Right to Deletion | Customer, Admin | 🔴 |

### 1.2. Thành phần code hiện có

| Tầng | File | UC |
|---|---|---|
| Controller | `AuthController` — `/api/auth/register`, `/login`, `/logout` | UC01 |
| Controller | `NguoiDungController` — `/api/user/user/{id}`, `/api/user/update` | UC02 (sai thiết kế, xem G9, G10) |
| Controller | `YeuCauDuLieuController` — `/api/yeu-cau-du-lieu/**` | UC05 |
| Controller | `HangPhongController` — `/api/hang-phong/**` | UC04 |
| Controller | `AdminTourController` — `/api/admin/tours/**`, `/tour-departures/**` | UC04 |
| Controller | `MonAnController` — chỉ `GET /api/mon-an/**` | UC04 (thiếu CRUD) |
| Service | `AuthServiceImpl`, `NguoiDungService`, `YeuCauDuLieuServiceImpl`, `HangPhongServiceImpl`, `AdminTourServiceImpl` | |
| Repository | `NguoiDungRepository`, `VaiTroRepository`, `YeuCauDuLieuRepository`, `DongYDuLieuRepository`, `HangPhongRepository` | |
| DB | `nguoi_dung`, `vai_tro`, `nguoi_dung_vai_tro`, `ho_so_khach`, `dong_y_du_lieu`, `yeu_cau_du_lieu`, `hang_phong`, `anh_hang_phong`, `mon_an`, `nhom_mon_an`, `tour`, `anh_tour` | |
| Stored procedure | `sp_an_danh_hoa_khach(p_nguoi_dung_id)` — **đã có nhưng code Java chưa gọi** | UC05 |
| Frontend | `authService.ts`, `nguoiDungService.ts`, `yeuCauDuLieuService.ts`, `hangPhongService.ts`, `adminTourService.ts`; trang `auth/Login.tsx`, `Profile.tsx`, `admin/TaiKhoanPage.tsx`, `admin/YeuCauDuLieuPage.tsx`, `admin/HangPhongPage.tsx`, `admin/TourPage.tsx` | |

---

## 2. Ma trận Truy vết (Traceability Matrix)

> **Policy:** Không viết code nếu không biết code đó phục vụ Rule nào.
> Cột **Gap** là mã khoảng trống, dùng xuyên suốt tài liệu và tài liệu TDD.

### 2.1. UC01 — Đăng ký & Đăng nhập

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-01 | Mật khẩu ≥ 8 ký tự, có hoa, thường, số; BCrypt cost ≥ 12 | `RegisterRequest.password` `@Pattern`; `SecurityConfig.passwordEncoder()` | ❌ `@Size(min = 6)`, không kiểm tra độ phức tạp; BCrypt cost 10 | G1 | TC-UC01-01 |
| BR-BIZ-02 | Sai 5 lần khóa 15 phút; sai 10 lần khóa hẳn | `AuthServiceImpl.login()` + cột mới `failed_login_count`, `locked_until` | ❌ Không đếm | G2 | TC-UC01-02 |
| BR-BIZ-03 | Access 15 phút, refresh 7 ngày trong HttpOnly cookie, thu hồi khi logout | `JwtTokenProvider`, `AuthController.refresh()` *(MỚI)* | ❌ Access 24 giờ; refresh trả trong body, FE lưu `localStorage`; không có endpoint refresh | G3 | TC-UC01-03 |
| BR-BIZ-04 | Chưa xác thực email thì không đặt phòng/tour/thanh toán | `AuthServiceImpl.register()` đặt `PENDING_VERIFICATION`; `verifyEmail()` *(MỚI)* | ❌ `register()` đặt thẳng `ACTIVE`. `TourServiceImpl.datTour()` đã chặn user khác `ACTIVE`, nhưng vô tác dụng vì ai cũng `ACTIVE` | G4 | TC-UC01-04, TC-UC01-10 |
| BR-DATA-05 | PK UUID v4 | `BaseEntity` `@UuidGenerator` | ✅ | — | TC-UC01-05 |
| BR-DATA-07 | Email UNIQUE | `uq_nguoi_dung_email`; `existsByEmail()` | ✅ DB và Service đều chặn. ❌ Thông báo lỗi bị mất (CORE L1) | G5 | TC-UC01-06, TC-UC01-09 |
| BR-LEGAL-07 | HTTPS/TLS 1.3 | Hạ tầng deploy | ❌ | — | TC-UC01-07 *(CORE)* |
| BR-TECH-01 | Rate limit login 100/phút/IP | `RateLimitFilter` | ❌ | — | TC-UC01-08 *(CORE TC-CORE-09)* |
| UC01 Main Flow | Login trả HTTP status đúng | `AuthController.login()` | ❌ Sai mật khẩu vẫn trả HTTP **200**, mã lỗi chỉ nằm trong body | G6 | TC-UC01-11 |

### 2.2. UC02 — Hồ sơ & CCCD

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-LEGAL-01 | Mã hóa CCCD AES-256-GCM | `HoSoKhachServiceImpl.capNhatHoSo()` *(MỚI)* → `EncryptionService` | ❌ Không có API; chưa có `HoSoKhachRepository` | G7 | TC-UC02-01 |
| BR-LEGAL-02 | Consent tường minh, log timestamp + IP | `DongYDuLieuService.ghiNhanDongY()` *(MỚI)* | ❌ Chỉ có ghi consent ké trong `DatPhongServiceImpl.taoDatPhong()`, IP cứng `"127.0.0.1"` | G8 | TC-UC02-02 |
| BR-LEGAL-05 | Audit CRUD dữ liệu định danh | `AuditLogService` (CORE) | ❌ | — | TC-UC02-03 |
| BR-LEGAL-06 | Chỉ chủ tài khoản đọc hồ sơ của mình; nhân viên thấy dạng che | `NguoiDungController` | ❌ **IDOR**: `GET /api/user/user/{id}` cho mọi user; `POST /api/user/update` tìm theo email trong body và **ghi đè mật khẩu** | G9, G10 | TC-UC02-04, TC-UC02-07, TC-UC02-08 |
| BR-TECH-07 | Ảnh giấy tờ: kiểm tra MIME thật, ≤ 5MB, JPG/PNG/WEBP/PDF | `HoSoKhachServiceImpl.taiAnhGiayTo()` *(MỚI)* | ❌ `spring.servlet.multipart.max-file-size = 10MB` | G11 | TC-UC02-06 |

### 2.3. UC03 — Tài khoản nhân viên

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-05 | Một tài khoản staff một vai trò | `QuanLyTaiKhoanServiceImpl.doiVaiTro()` *(MỚI)* | ❌ Không có API. Bảng `nguoi_dung_vai_tro` cho phép nhiều dòng | G12 | TC-UC03-01 |
| BR-BIZ-06 | Admin không tự khóa mình; luôn còn ≥ 2 Admin active trước khi khóa 1 Admin | `QuanLyTaiKhoanServiceImpl.doiTrangThai()` *(MỚI)* | ❌ | G12 | TC-UC03-02 |
| BR-LEGAL-05 | Audit tạo/đổi quyền/khóa | `AuditLogService` | ❌ | G12 | TC-UC03-03 |
| BR-LEGAL-06 | RBAC ở API | `@PreAuthorize("hasRole('ADMIN')")` | ❌ | G12 | TC-UC03-04 |
| BR-DATA-07 | Email staff duy nhất | `existsByEmail()` | ✅ repo có sẵn | — | TC-UC03-05 |
| BR-BIZ-01 | Mật khẩu tạm băm BCrypt | `PasswordEncoder` | ✅ bean có sẵn | — | TC-UC03-06 |

### 2.4. UC04 — Master Data

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-07 | Giá > 0 | `HangPhongRequest.basePrice`, `TourRequest.pricePerPerson`, `MonAnRequest.price` *(MỚI)* | 🟡 Tour đúng (`inclusive = false`). Hạng phòng `@DecimalMin("0")` **cho phép 0** | G13 | TC-UC04-01 |
| BR-BIZ-08 | Có ≥ 1 ảnh mới được mở bán | `HangPhongServiceImpl.setActive()`, `AdminTourServiceImpl` | 🟡 Tour đã chặn ("Tour phải có ít nhất 1 ảnh mới được mở bán"). Hạng phòng chưa | G14 | TC-UC04-02 |
| BR-BIZ-09 | Không xóa/ẩn khi đang có booking active | `HangPhongServiceImpl.setActive()`, `AdminTourServiceImpl.xoaTour()` | 🟡 Tour đã chặn. Hạng phòng `setActive(false)` không kiểm tra booking `CONFIRMED`/`CHECKED_IN` | G15 | TC-UC04-03 |
| BR-LEGAL-16 | Tour có đủ cảnh báo an toàn, bảo hiểm, chính sách hoàn tiền | `TourRequest` `@NotBlank` ×3; cột `NOT NULL` | ✅ | — | TC-UC04-04 |
| BR-TECH-07 | Kiểm MIME và resize ảnh ≤ 2048×1536 | — | ❌ Hệ thống nhận URL ảnh, không nhận file | G16 | TC-UC04-05 |
| UC04 Sub-flow Menu | CRUD món ăn, trạng thái còn/hết | `AdminMonAnController` *(MỚI)* | ❌ Chỉ có API đọc | G17 | TC-UC04-06 |

### 2.5. UC05 — Right to Deletion

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-10 | Chỉ gửi yêu cầu khi không còn booking `CONFIRMED`/`CHECKED_IN` | `YeuCauDuLieuServiceImpl.guiYeuCauXoa()` | ❌ Không kiểm tra | G18 | TC-UC05-05 |
| UC05 bước 3 | Nhập lại mật khẩu để xác nhận | `guiYeuCauXoa(username, matKhau, lyDo)` | ❌ | G19 | TC-UC05-07 |
| BR-LEGAL-03 | Thực thi trong 72 giờ kể từ khi duyệt; cảnh báo khi quá hạn (EF05-B) | `duyetYeuCau()`; job kiểm tra hạn *(MỚI)* | ❌ Không có hạn chót, không escalate | G20 | TC-UC05-01 |
| BR-LEGAL-04 | Ẩn danh: tên → `Anonymous_[ID]`, email → SHA-256, SĐT → NULL; giữ hóa đơn | `duyetYeuCau()` gọi `sp_an_danh_hoa_khach` | ❌ Chỉ sửa `dat_phong.contact_phone = "0000000000"` và email; **không** ẩn danh `nguoi_dung`, không xóa `ho_so_khach`; SĐT không phải NULL | G21 | TC-UC05-02 |
| BR-LEGAL-05 | Audit toàn vòng đời yêu cầu | `AuditLogService` | ❌ | — | TC-UC05-03 |
| BR-LEGAL-08 | Ảnh giấy tờ tự xóa sau 30 ngày kể từ check-out | Job định kỳ *(MỚI)* | ❌ | G22 | TC-UC05-04 |
| BR-DATA-04 | Soft delete | Trạng thái `ANONYMIZED` + `anonymized_at` | 🟡 Schema dùng trạng thái thay cho `deleted_at` (xem L7) | — | TC-UC05-06 |
| UC05 luồng từ chối | Admin từ chối kèm lý do | `tuChoiYeuCau()` *(MỚI)* | ❌ Enum có `REJECTED` nhưng không có API | G23 | TC-UC05-09 |
| — | Không gửi trùng khi đã có yêu cầu đang xử lý | `guiYeuCauXoa()` | ❌ | G24 | TC-UC05-08 |

### 2.6. Logic Issues — chốt cách hiểu khi tài liệu mâu thuẫn

| # | Nguồn A | Nguồn B | Quyết định trong tài liệu này |
|---|---|---|---|
| L1 | UC01: trạng thái `UNVERIFIED`/`VERIFIED` | Schema, enum `UserStatus`: `PENDING_VERIFICATION`, `ACTIVE`, `LOCKED`, `ANONYMIZED` | Dùng enum của schema |
| L2 | UC01 BR01-2: JWT RS256 | Code HS256; Business_Rules không yêu cầu | Giữ HS256. Muốn RS256 phải có ADR mới |
| L3 | UC03: vai trò `FB_STAFF` | Bảng `vai_tro`: `FNB_STAFF` | Dùng `FNB_STAFF` |
| L4 | BR-BIZ-05: "trừ MANAGER có thể là cả ADMIN" | Coding thống nhất 1 vai trò | Cho phép đúng một ngoại lệ: tài khoản có cả `MANAGER` và `ADMIN`. Mọi tổ hợp khác bị từ chối |
| L5 | BR-LEGAL-04: email → SHA-256 | `sp_an_danh_hoa_khach`: email → `anonymized+<id>@invalid.local`; tên → `Khach da an danh` | Theo BR-LEGAL-04. Sửa stored procedure: `email = SHA2(email, 256)`, `full_name = CONCAT('Anonymous_', id)`. Chuỗi hash 64 ký tự vẫn giữ tính duy nhất của cột email |
| L6 | UC05 Precondition: booking phải `CHECKED_OUT` hoặc `CANCELLED` | BR-BIZ-10: không còn `CONFIRMED`/`CHECKED_IN` | Dùng BR-BIZ-10. `PENDING` cũng bị chặn vì vẫn có thể thành `CONFIRMED` |
| L7 | BR-DATA-04: cột `deleted_at` | Schema không có `deleted_at`; dùng `is_active`, `status` | Chấp nhận thiết kế schema. Soft delete = đổi `is_active`/`status` |
| L8 | Business_Rules: 72 giờ tính từ khi Admin duyệt | Screen_Flow: Admin có 72 giờ để **xét duyệt** | Áp cả hai: SLA duyệt 72 giờ kể từ `requested_at`; SLA thực thi 72 giờ kể từ khi duyệt. Vì thực thi chạy ngay khi duyệt, SLA thứ hai luôn đạt |

---

## 3. Architecture Decision Records (ADR)

| ADR | Trạng thái | Áp dụng trong Module 1 |
|---|---|---|
| ADR-001 MVC phân tách | Proposed | Toàn bộ; đặc biệt IDOR: danh tính lấy từ `Authentication` |
| ADR-002 Mã hóa trường nhạy cảm | Proposed (CORE) | `ho_so_khach.id_number_encrypted`, `id_number_hash` |
| ADR-003 Chuẩn response | Chưa viết | Module mới (hồ sơ, tài khoản staff) dùng `BaseResponse<T>` |
| ADR-004 Audit Log | Proposed (CORE) | UC02, UC03, UC05 |

### ADR-006 — Lưu Refresh Token trong HttpOnly Cookie *(đề xuất)*

| Field | Value |
|-------|-------|
| **Status** | `Proposed` |
| **Date** | `2026-09-30` |

#### Bối cảnh
`BR-BIZ-03` yêu cầu refresh token nằm trong HttpOnly cookie. Hiện `authService.ts` lưu cả hai token trong `localStorage`, nên một đoạn script độc hại (XSS) đọc được và chiếm phiên 7 ngày.

#### Các phương án

| Phương án | Mô tả | Ưu điểm | Nhược điểm |
|---|---|---|---|
| A | Refresh token trong cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/auth`. Access token giữ trong bộ nhớ JS | Đúng BR-BIZ-03; JS không đọc được refresh token | Phải bật `credentials` cho CORS; cần endpoint `/api/auth/refresh` |
| B | Giữ `localStorage` | Không phải sửa | Vi phạm BR-BIZ-03 |

#### Quyết định
Chọn **A**. Hệ quả: `SecurityConfig` đang có `setAllowCredentials(true)` cùng `allowedOrigins: "*"`; khi dùng cookie phải khai báo origin cụ thể (`http://localhost:5173`), không để `*`.

#### Compliance Impact
Giảm rủi ro chiếm phiên, hỗ trợ NĐ 356 về bảo đảm an toàn dữ liệu cá nhân.

---

## 4. Non-Functional Requirements & SLA

### 4.1. Performance & Availability

| Category | Requirement | Target SLA | Measurement Method | Compliance Basis |
|---|---|---|---|---|
| Latency | `POST /api/auth/login` (p95) | `< 500ms` | Log `response_time_ms` | — |
| Latency | BCrypt cost 12 | ~250ms/lần băm là chấp nhận được | Unit test đo | BR-BIZ-01 |
| Throughput | Login | 100 req/phút/IP | TC-CORE-09 | BR-TECH-01 |

### 4.2. Data Integrity & Retention

| Category | Requirement | Target | Verification Method | Compliance Basis |
|---|---|---|---|---|
| SLA pháp lý | Duyệt yêu cầu xóa | ≤ 72 giờ kể từ `requested_at` | Truy vấn §14.1 | BR-LEGAL-03 |
| Retention | Hóa đơn, giao dịch folio của user đã ẩn danh | Giữ ≥ 5 năm | FK `ON DELETE RESTRICT`, không xóa `dat_phong` | BR-LEGAL-04, Luật Kế toán |
| Retention | Ảnh giấy tờ | Xóa sau 30 ngày kể từ check-out | Job hằng ngày | BR-LEGAL-08 |
| Consent | Bản ghi consent append-only; thu hồi bằng `revoked_at` | 100% | Không có lệnh DELETE trên `dong_y_du_lieu` | BR-LEGAL-02 |

### 4.3. Security

| Category | Requirement | Target | Verification Method | Compliance Basis |
|---|---|---|---|---|
| Access control | Người dùng chỉ đọc, sửa hồ sơ của mình | 0 endpoint nhận `id` người khác mà không kiểm tra | TC-UC02-07, 08 | BR-LEGAL-06 |
| Brute force | Khóa tài khoản | 5 lần sai → 15 phút | TC-UC01-02 | BR-BIZ-02 |
| Token | Access 15 phút, refresh HttpOnly | — | TC-UC01-03 | BR-BIZ-03 |
| Không lộ tồn tại email | Sai email và sai mật khẩu trả cùng thông báo | Đã đúng trong code | TC-UC01-11 | OWASP A07 |

### 4.4. Scalability & Capacity Planning

Dự kiến dưới 1.000 tài khoản trong phạm vi đồ án. Bộ đếm đăng nhập sai lưu trong DB, không cần cache.

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram

```plantuml
@startuml M1_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA
skinparam ClassHeaderBackgroundColor #D5E8F0

class NguoiDung <<Entity>> {
  + id: String
  + email: String
  + passwordHash: String
  + fullName: String
  + phone: String
  + status: UserStatus
  + emailVerifiedAt: LocalDateTime
  + verificationToken: String
  + lastLoginAt: LocalDateTime
  + anonymizedAt: LocalDateTime
  + failedLoginCount: Integer   ' MỚI
  + lockedUntil: LocalDateTime  ' MỚI
  + roles: Set<VaiTro>
}
class VaiTro <<Entity>> { + code: String }
class HoSoKhach <<Entity>> {
  + idType: IdType
  + idNumberEncrypted: byte[]
  + idNumberHash: String
  + dateOfBirth: LocalDate
  + gender: Gender
  + nationality: String
  + permanentAddress: String
  + idDocumentImageUrl: String
}
class DongYDuLieu <<Entity>> {
  + consentType: ConsentType
  + policyVersion: String
  + granted: Boolean
  + grantedAt: LocalDateTime
  + revokedAt: LocalDateTime
  + ipAddress: String
}
class YeuCauDuLieu <<Entity>> {
  + requestType: DataRequestType
  + status: DataRequestStatus
  + reason: String
  + requestedAt: LocalDateTime
  + processedAt: LocalDateTime
}

interface AuthService {
  + register(RegisterRequest): BaseResponse<AuthResponse>
  + login(LoginRequest): BaseResponse<LoginResponse>
  + logout(String token): BaseResponse<Void>
  + verifyEmail(String token): BaseResponse<Void>   ' MỚI
  + refresh(String refreshToken): BaseResponse<LoginResponse>  ' MỚI
}
interface HoSoKhachService <<MỚI>>
interface QuanLyTaiKhoanService <<MỚI>>
interface YeuCauDuLieuService

NguoiDung "1" -- "0..1" HoSoKhach
NguoiDung "1" -- "*" DongYDuLieu
NguoiDung "1" -- "*" YeuCauDuLieu
NguoiDung "*" -- "*" VaiTro
AuthService ..> NguoiDung
HoSoKhachService ..> HoSoKhach
HoSoKhachService ..> EncryptionService
YeuCauDuLieuService ..> AuditLogService
@enduml
```

### 5.2. Data Structure (MySQL DDL)

**Bảng hiện có** — trích `hotel_management.sql`: `nguoi_dung` (dòng 34), `ho_so_khach` (79), `dong_y_du_lieu` (107), `yeu_cau_du_lieu` (127).

**Thay đổi MỚI:**

```sql
-- [BR-BIZ-02] Đếm số lần đăng nhập sai và thời điểm mở khóa
ALTER TABLE nguoi_dung
    ADD COLUMN failed_login_count SMALLINT NOT NULL DEFAULT 0 AFTER last_login_at,
    ADD COLUMN locked_until       DATETIME     NULL          AFTER failed_login_count;

-- [BR-LEGAL-03] Hạn chót xử lý yêu cầu xóa, phục vụ cảnh báo quá hạn (EF05-B)
ALTER TABLE yeu_cau_du_lieu
    ADD COLUMN due_at DATETIME NULL AFTER requested_at;
-- due_at = requested_at + INTERVAL 72 HOUR, set ở tầng Service lúc tạo
```

**Sửa stored procedure** `sp_an_danh_hoa_khach` theo quyết định L5:

```sql
-- [BR-LEGAL-04] Tên -> Anonymous_<id>, email -> SHA-256, SĐT -> NULL
UPDATE nguoi_dung
SET email         = SHA2(email, 256),
    password_hash = '!',
    full_name     = CONCAT('Anonymous_', id),
    phone         = NULL,
    status        = 'ANONYMIZED',
    anonymized_at = NOW()
WHERE id = p_nguoi_dung_id;
-- Thêm: ẩn danh bản chụp thông tin liên hệ trên đơn đặt phòng, giữ nguyên số tiền
UPDATE dat_phong
SET contact_name  = CONCAT('Anonymous_', p_nguoi_dung_id),
    contact_email = NULL,
    contact_phone = NULL
WHERE nguoi_dung_id = p_nguoi_dung_id;
```

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence — UC01 Đăng ký + xác thực email (đích)

```plantuml
@startuml UC01_Register
actor Guest
participant AuthController as C
participant AuthServiceImpl as S
database MySQL as DB
participant "nhat_ky_thong_bao" as Q

Guest -> C : POST /api/auth/register {email, password, fullName, phone}
C -> C : @Valid (password >= 8, hoa+thường+số)
C -> S : register(request)
S -> DB : existsByEmail(email)
alt đã tồn tại
  S --> C : throw CommonException(409, "Email đã được sử dụng")
else chưa tồn tại
  S -> DB : INSERT nguoi_dung (status=PENDING_VERIFICATION, verification_token=UUID)
  S -> Q : INSERT (EMAIL, template=VERIFY_EMAIL, status=QUEUED)
  S --> C : 201 "Vui lòng kiểm tra email để kích hoạt"
end
Guest -> C : GET /api/auth/verify?token=...
C -> S : verifyEmail(token)
S -> DB : status=ACTIVE, email_verified_at=NOW(), verification_token=NULL
S --> C : 200
@enduml
```

> Theo UC01, token xác thực sống 24 giờ. Vì schema không có cột hạn token, dùng `created_at + 24 giờ` làm hạn cho tài khoản đang `PENDING_VERIFICATION`.

### 6.2. Sequence — UC01 Đăng nhập có khóa tài khoản (đích)

```plantuml
@startuml UC01_Login
actor User
participant AuthServiceImpl as S
database MySQL as DB
User -> S : login(email, password)
S -> DB : findByEmail
alt không tồn tại
  S --> User : 401 "Sai tên đăng nhập hoặc mật khẩu"
else locked_until > NOW()
  S --> User : 423 "Tài khoản đang tạm khóa đến HH:mm"
else sai mật khẩu
  S -> DB : failed_login_count += 1
  alt count == 5
    S -> DB : locked_until = NOW() + 15 phút ; queue email cảnh báo
  else count >= 10
    S -> DB : status = LOCKED
  end
  S --> User : 401 "Sai tên đăng nhập hoặc mật khẩu"
else status != ACTIVE
  S --> User : 403 "Tài khoản chưa kích hoạt hoặc đã bị khóa"
else đúng
  S -> DB : failed_login_count = 0, last_login_at = NOW()
  S --> User : 200 accessToken (15') + Set-Cookie refreshToken (HttpOnly, 7 ngày)
end
@enduml
```

### 6.3. Sequence — UC05 Xóa dữ liệu (đích)

```plantuml
@startuml UC05
actor Customer
actor Admin
participant YeuCauDuLieuServiceImpl as S
database MySQL as DB
Customer -> S : guiYeuCauXoa(username, matKhau, lyDo)
S -> S : kiểm mật khẩu (UC05 bước 3)
S -> DB : đếm dat_phong status IN (PENDING, CONFIRMED, CHECKED_IN)
alt còn booking
  S --> Customer : 409 "Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu"
else đã có yêu cầu RECEIVED/PROCESSING
  S --> Customer : 409 "Bạn đã có yêu cầu đang được xử lý"
else hợp lệ
  S -> DB : INSERT yeu_cau_du_lieu (RECEIVED, due_at = +72h)
  S -> DB : audit CREATE_ERASURE_REQUEST
end
Admin -> S : duyetYeuCau(id)
S -> DB : status = PROCESSING
S -> DB : CALL sp_an_danh_hoa_khach(nguoi_dung_id)
note right: SP tự chặn nếu folio còn nợ
S -> DB : status = COMPLETED, processed_at, processed_by
S -> DB : audit ANONYMIZE
S -> DB : queue email xác nhận (UC05 bước 8)
@enduml
```

### 6.4. State Machine

**Tài khoản (`nguoi_dung.status`):**

```plantuml
@startuml UserStatus
[*] --> PENDING_VERIFICATION : Đăng ký (UC01)
PENDING_VERIFICATION --> ACTIVE : Bấm link xác thực
[*] --> ACTIVE : Admin tạo staff (UC03)
ACTIVE --> LOCKED : Sai 10 lần / Admin khóa
LOCKED --> ACTIVE : Admin mở khóa
ACTIVE --> ANONYMIZED : Duyệt yêu cầu xóa (UC05)
ANONYMIZED --> [*]
note right of ANONYMIZED : Không có đường quay lại
@enduml
```

**Yêu cầu xóa (`yeu_cau_du_lieu.status`):**

```plantuml
@startuml DataRequestStatus
[*] --> RECEIVED
RECEIVED --> PROCESSING : Admin duyệt
PROCESSING --> COMPLETED : SP ẩn danh thành công
PROCESSING --> RECEIVED : SP báo còn nợ folio (rollback transaction)
RECEIVED --> REJECTED : Admin từ chối kèm lý do
COMPLETED --> [*]
REJECTED --> [*]
@enduml
```

> **⚠️ Invariant:**
> - `ANONYMIZED` là trạng thái cuối, không có chuyển tiếp ra.
> - Mỗi user tối đa **một** yêu cầu `ERASURE` ở trạng thái `RECEIVED` hoặc `PROCESSING`.
> - Bản ghi `dong_y_du_lieu` không bao giờ bị xóa.

---

## 7. Domain Event Catalog

> Hiện thực bằng bảng hàng đợi `nhat_ky_thong_bao` (status `QUEUED`), cùng cơ chế mà `TourServiceImpl` đang dùng cho vé QR.

### 7.1. Events Published

| Event Name | Trigger | Publisher | Subscriber | template_code | Async? |
|---|---|---|---|---|---|
| `UserRegistered` | Đăng ký thành công | `AuthServiceImpl.register` | Email provider | `VERIFY_EMAIL` | Yes (qua hàng đợi) |
| `AccountTemporarilyLocked` | Sai lần thứ 5 | `AuthServiceImpl.login` | Email provider | `LOGIN_LOCK_WARNING` | Yes |
| `StaffAccountCreated` | Admin tạo staff | `QuanLyTaiKhoanServiceImpl` | Email provider | `STAFF_WELCOME` | Yes |
| `ErasureRequested` | Khách gửi yêu cầu | `YeuCauDuLieuServiceImpl` | Admin (màn hình `/admin/yeu-cau-du-lieu`) | — | No |
| `PersonalDataAnonymized` | Duyệt xong | `YeuCauDuLieuServiceImpl` | Email provider | `ERASURE_DONE` | Yes |

### 7.2. Events Consumed

| Event Name | Source | Handler | Action |
|---|---|---|---|
| `GuestCheckedOut` | M2 | Job xóa ảnh giấy tờ | Hẹn xóa `id_document_image_url` sau 30 ngày (BR-LEGAL-08) |

---

## 8. Interface Specification (Đặc tả Giao diện)

> Chữ ký **hiện có** được chép đúng từ code. Dòng `MỚI` hoặc `ĐỔI` là thay đổi đề xuất.

### 8.1. `AuthService`

```java
// service/AuthService.java
// @version 1.1
/** @trace UC01 | EIS-G2-AUTH-IMP-001 */
public interface AuthService {
    /** @trace UC01 | BR-BIZ-01, BR-BIZ-04, BR-DATA-07 | TC-UC01-01, TC-UC01-06, TC-UC01-09
     *  @throws CommonException 409 khi email đã tồn tại */
    BaseResponse<AuthResponse> register(RegisterRequest request);          // hiện có — ĐỔI: không cấp token khi chưa xác thực

    /** @trace UC01 | BR-BIZ-02, BR-BIZ-03 | TC-UC01-02, TC-UC01-03, TC-UC01-11 */
    BaseResponse<LoginResponse> login(LoginRequest request);               // hiện có

    /** @trace UC01 | BR-BIZ-03 */
    BaseResponse<Void> logout(String token);                               // hiện có

    /** @trace UC01 | BR-BIZ-04 | TC-UC01-10 */
    BaseResponse<Void> verifyEmail(String token);                          // MỚI

    /** @trace UC01 | BR-BIZ-03 | TC-UC01-03 */
    BaseResponse<LoginResponse> refresh(String refreshToken);              // MỚI
}
```

### 8.2. `HoSoKhachService` — MỚI (thay thế `NguoiDungService.update`)

```java
// service/HoSoKhachService.java
// @version 1.0
/** @trace UC02 | BR-LEGAL-01, BR-LEGAL-02, BR-LEGAL-06 */
public interface HoSoKhachService {
    /** Chỉ trả hồ sơ của người đang đăng nhập. CCCD luôn ở dạng mask. */
    HoSoKhachResponse layHoSoCuaToi(String username);

    /** @throws CommonException 400 khi gửi CCCD mà chưa có consent IDENTITY_DOCUMENT (AF02-A) */
    HoSoKhachResponse capNhatHoSo(String username, HoSoKhachRequest request, String ipAddress);

    /** @throws CommonException 400 khi MIME thật không thuộc JPG/PNG/WEBP/PDF hoặc > 5MB */
    HoSoKhachResponse taiAnhGiayTo(String username, MultipartFile file);

    /** Đổi mật khẩu: bắt buộc mật khẩu cũ. Thay cho /api/user/update. */
    void doiMatKhau(String username, DoiMatKhauRequest request);
}
```

### 8.3. `QuanLyTaiKhoanService` — MỚI

```java
// service/QuanLyTaiKhoanService.java
// @version 1.0
/** @trace UC03 | BR-BIZ-05, BR-BIZ-06, BR-LEGAL-05 */
public interface QuanLyTaiKhoanService {
    BaseResponsePaging<NguoiDungResponse> danhSachNhanVien(String keyword, int page, int size);

    /** Sinh mật khẩu tạm 12 ký tự, gửi email, bắt đổi ở lần đăng nhập đầu. */
    NguoiDungResponse taoNhanVien(TaoNhanVienRequest request);

    /** @throws CommonException 400 khi tổ hợp vai trò vi phạm BR-BIZ-05 (xem L4) */
    NguoiDungResponse doiVaiTro(String nguoiDungId, String vaiTroCode);

    /** @throws CommonException 400 khi Admin tự khóa mình hoặc còn < 2 Admin active */
    NguoiDungResponse doiTrangThai(String nguoiDungId, UserStatus trangThai, String adminUsername);
}
```

### 8.4. `YeuCauDuLieuService`

```java
// service/YeuCauDuLieuService.java
// @version 2.0  @breaking-change: guiYeuCauXoa thêm tham số matKhau
/** @trace UC05 | BR-BIZ-10, BR-LEGAL-03, BR-LEGAL-04 */
public interface YeuCauDuLieuService {
    YeuCauDuLieuResponse guiYeuCauXoa(String username, String matKhau, String reason);   // ĐỔI
    List<YeuCauDuLieuResponse> layTatCaYeuCauAdmin();                                    // hiện có
    YeuCauDuLieuResponse duyetYeuCau(String id, String adminUsername);                    // hiện có — ĐỔI nội dung
    YeuCauDuLieuResponse tuChoiYeuCau(String id, String lyDo, String adminUsername);      // MỚI
}
```

### 8.5. `HangPhongService` — thay đổi nội dung, giữ chữ ký

```java
/** @trace UC04 | BR-BIZ-08, BR-BIZ-09 | TC-UC04-02, TC-UC04-03 */
BaseResponse<HangPhongResponse> setActive(String id, boolean active);   // hiện có
```

### 8.6. Repository — bổ sung

```java
// repository/HoSoKhachRepository.java — MỚI
public interface HoSoKhachRepository extends JpaRepository<HoSoKhach, String> {
    Optional<HoSoKhach> findByNguoiDung_Id(String nguoiDungId);
}

// repository/DatPhongRepository.java — thêm method
boolean existsByNguoiDung_IdAndStatusIn(String nguoiDungId, Collection<BookingStatus> statuses);
boolean existsByDetails_HangPhong_IdAndStatusIn(String hangPhongId, Collection<BookingStatus> statuses);

// repository/YeuCauDuLieuRepository.java — thêm method
boolean existsByNguoiDung_IdAndRequestTypeAndStatusIn(
        String nguoiDungId, DataRequestType type, Collection<DataRequestStatus> statuses);
```

> Các method thêm vào Repository là **derived query** của Spring Data JPA, suy ra từ tên field thật (`nguoiDung`, `status`, `details.hangPhong`, `requestType`). Không cần `@Query`.

---

## 9. API Specification

### 9.1. Endpoints Table

| Method | Path | Auth | Roles | Rate Limit | Idempotent? | Trạng thái |
|---|---|---|---|---|---|---|
| `POST` | `/api/auth/register` | Public | — | 100/phút/IP | No | Hiện có — ĐỔI |
| `GET` | `/api/auth/verify?token=` | Public | — | 100/phút/IP | Yes | MỚI |
| `POST` | `/api/auth/login` | Public | — | 100/phút/IP | No | Hiện có — ĐỔI |
| `POST` | `/api/auth/refresh` | Cookie | — | 100/phút/IP | No | MỚI |
| `POST` | `/api/auth/logout` | JWT | any | — | Yes | Hiện có |
| `GET` | `/api/user/user/{id}` | JWT | any | — | Yes | **XÓA** (IDOR, G9) |
| `POST` | `/api/user/update` | JWT | any | — | No | **XÓA** (IDOR, G10) |
| `GET` | `/api/ho-so` | JWT | GUEST | — | Yes | MỚI |
| `PUT` | `/api/ho-so` | JWT | GUEST | — | Yes | MỚI |
| `POST` | `/api/ho-so/anh-giay-to` | JWT | GUEST | — | No | MỚI (multipart) |
| `PUT` | `/api/ho-so/mat-khau` | JWT | any | 10/phút/user | No | MỚI |
| `POST` | `/api/dong-y` | JWT | GUEST | — | No | MỚI |
| `PATCH` | `/api/dong-y/{id}/thu-hoi` | JWT | GUEST (chủ bản ghi) | — | Yes | MỚI |
| `GET` | `/api/admin/nguoi-dung` | JWT | ADMIN | — | Yes | MỚI |
| `POST` | `/api/admin/nguoi-dung` | JWT | ADMIN | — | No | MỚI |
| `PATCH` | `/api/admin/nguoi-dung/{id}/vai-tro` | JWT | ADMIN | — | Yes | MỚI |
| `PATCH` | `/api/admin/nguoi-dung/{id}/trang-thai` | JWT | ADMIN | — | Yes | MỚI |
| `POST` | `/api/hang-phong`, `PUT /{id}`, `PATCH /{id}/active` | JWT | MANAGER, ADMIN | — | — | Hiện có |
| `POST` | `/api/admin/mon-an`, `PUT /{id}`, `PATCH /{id}/kha-dung` | JWT | MANAGER, ADMIN | — | — | MỚI |
| `POST` | `/api/yeu-cau-du-lieu/gui-yeu-cau-xoa` | JWT | GUEST | 10/phút/user | No | Hiện có — ĐỔI body |
| `GET` | `/api/yeu-cau-du-lieu/admin/all` | JWT | MANAGER, ADMIN | — | Yes | Hiện có |
| `POST` | `/api/yeu-cau-du-lieu/admin/{id}/duyet` | JWT | MANAGER, ADMIN | — | No | Hiện có — ĐỔI logic |
| `POST` | `/api/yeu-cau-du-lieu/admin/{id}/tu-choi` | JWT | MANAGER, ADMIN | — | No | MỚI |

### 9.2. Request / Response Schemas

#### `POST /api/auth/register`

**Request:**
```json
{ "email": "khach01@test.local", "password": "Abcdef12", "fullName": "Khách Test", "phone": "0900000001" }
```

**Response 201 (đích):**
```json
{ "code": 201, "msg": "Đăng ký thành công. Vui lòng kiểm tra email để kích hoạt tài khoản.",
  "data": { "email": "khach01@test.local", "status": "PENDING_VERIFICATION" } }
```

**Response 400 (mật khẩu yếu):**
```json
{ "timestamp": "...", "status": 400, "message": "Dữ liệu không hợp lệ",
  "errors": { "password": "Mật khẩu tối thiểu 8 ký tự, gồm chữ hoa, chữ thường và số" } }
```

**Response 409:**
```json
{ "code": 409, "msg": "Email đã được sử dụng" }
```

#### `POST /api/auth/login`

**Response 200 (đích):**
```http
HTTP/1.1 200 OK
Set-Cookie: refreshToken=<jwt>; HttpOnly; Secure; SameSite=Strict; Path=/api/auth; Max-Age=604800
```
```json
{ "code": 200, "msg": "Đăng nhập thành công",
  "data": { "accessToken": "<jwt 15'>", "email": "...", "fullName": "...", "vaiTro": ["GUEST"] } }
```

**Response 401:** `{ "code": 401, "msg": "Sai tên đăng nhập hoặc mật khẩu" }`
**Response 423:** `{ "code": 423, "msg": "Tài khoản đang tạm khóa đến 10:15 do đăng nhập sai nhiều lần" }`

#### `PUT /api/ho-so`

**Request:**
```json
{ "fullName": "Khách Test", "dateOfBirth": "1990-01-01", "gender": "MALE", "nationality": "Việt Nam",
  "idType": "CCCD", "idNumber": "000000000123", "permanentAddress": "Đà Nẵng", "consentAccepted": true }
```

**Response 200:**
```json
{ "code": 200, "msg": "Cập nhật hồ sơ thành công",
  "data": { "idType": "CCCD", "idNumberMasked": "********0123", "nationality": "Việt Nam" } }
```

**Response 400 (AF02-A):** `{ "code": 400, "msg": "Bạn cần đồng ý cho phép xử lý thông tin định danh trước khi lưu số giấy tờ" }`

#### `POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa`

**Request (ĐỔI):** `{ "matKhau": "Abcdef12", "reason": "Không còn sử dụng dịch vụ" }`
**Response 409:** `{ "code": 409, "msg": "Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu" }`

---

## 10. Bảng mã lỗi (Error Codes)

| Code | HTTP | Message (VI) | Trigger Condition |
|---|---|---|---|
| `AUTH-001` | 400 | Dữ liệu không hợp lệ | Validation DTO |
| `AUTH-002` | 409 | Email đã được sử dụng | `existsByEmail` = true |
| `AUTH-003` | 401 | Sai tên đăng nhập hoặc mật khẩu | Email không tồn tại hoặc sai mật khẩu (cùng thông báo) |
| `AUTH-004` | 423 | Tài khoản đang tạm khóa đến HH:mm | `locked_until > NOW()` |
| `AUTH-005` | 403 | Tài khoản chưa kích hoạt hoặc đã bị khóa | `status != ACTIVE` |
| `AUTH-006` | 400 | Link xác thực không hợp lệ hoặc đã hết hạn | Token sai hoặc quá 24 giờ |
| `AUTH-007` | 401 | Phiên đăng nhập đã hết hạn | Refresh token hết hạn hoặc đã thu hồi |
| `PROF-001` | 400 | Bạn cần đồng ý cho phép xử lý thông tin định danh | Gửi CCCD khi chưa có consent |
| `PROF-002` | 400 | File quá lớn, tối đa 5MB | EF02-A |
| `PROF-003` | 400 | Chỉ chấp nhận ảnh JPG, PNG, WEBP hoặc PDF | EF02-B |
| `PROF-004` | 400 | Mật khẩu hiện tại không đúng | Đổi mật khẩu |
| `STAFF-001` | 400 | Mỗi tài khoản chỉ được giữ một vai trò | BR-BIZ-05 |
| `STAFF-002` | 400 | Bạn không thể khóa tài khoản của chính mình | BR-BIZ-06 |
| `STAFF-003` | 400 | Hệ thống phải còn ít nhất 2 Admin đang hoạt động | BR-BIZ-06 |
| `MD-001` | 400 | Giá phải lớn hơn 0 | BR-BIZ-07 |
| `MD-002` | 400 | Phải có ít nhất 1 ảnh trước khi mở bán | BR-BIZ-08 |
| `MD-003` | 409 | Không thể ngừng bán vì đang có đặt phòng hiệu lực | BR-BIZ-09 |
| `DSR-001` | 409 | Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu | BR-BIZ-10 |
| `DSR-002` | 409 | Bạn đã có yêu cầu đang được xử lý | Trùng yêu cầu |
| `DSR-003` | 400 | Mật khẩu xác nhận không đúng | UC05 bước 3 |
| `DSR-004` | 409 | Không thể ẩn danh khi còn hóa đơn lưu trú chưa thanh toán | SP báo lỗi 45000 |

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] CORE Chặng 1 (sửa `CommonException`) đã merge
- [ ] CORE Chặng 2, 4 (`EncryptionService`, `AuditLogService`) đã merge trước Chặng M1-3
- [ ] ADR-006 `Accepted`
- [ ] DPO nhóm đã đọc §2.2, §2.5

### 11.2. Pre-Migration Checklist

- [ ] Backup DB
- [ ] Migration §5.2 chạy thử trên DB local

### 11.3. Implementation Steps

> Mỗi chặng một Pull Request. Thứ tự ưu tiên theo mức độ nghiêm trọng.

#### Chặng M1-1 — Vá IDOR (G9, G10) 🔴 làm ngay

1. Viết test TC-UC02-07, TC-UC02-08 (Security) → chạy thấy đỏ.
2. Xóa `GET /api/user/user/{id}` và `POST /api/user/update`.
3. Thêm `GET /api/ho-so` lấy danh tính từ `Authentication`.
4. Thêm `PUT /api/ho-so/mat-khau` yêu cầu mật khẩu cũ.
5. Sửa `nguoiDungService.ts` ở frontend trong cùng PR.

```
fix(UC02): chặn xem và sửa tài khoản người khác qua API user [BR-LEGAL-06]
```

#### Chặng M1-2 — Siết UC01 (G1–G6)

1. `RegisterRequest.password`: `@Pattern(regexp = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,64}$")`.
2. `register()`: status `PENDING_VERIFICATION`, sinh `verificationToken`, queue email, **không** trả token.
3. Thêm `verifyEmail()` và endpoint.
4. Migration `failed_login_count`, `locked_until`; logic khóa trong `login()`.
5. `AuthController.login()`: trả `ResponseEntity.status(response.getCode())`.
6. Refresh token qua cookie (ADR-006) + endpoint `/refresh`.

> ⚠️ **Chú ý:** Bước 2 làm tài khoản test cũ vẫn `ACTIVE`, không bị ảnh hưởng. Tài khoản mới phải bấm link. Trong môi trường demo không có SMTP thật, cung cấp link xác thực qua bảng `nhat_ky_thong_bao.payload` để người test tự mở.

#### Chặng M1-3 — UC02 Hồ sơ CCCD (G7, G8, G11)

1. Tạo `HoSoKhachRepository`, `HoSoKhachService`, `HoSoKhachController`.
2. `capNhatHoSo()`:
   ```java
   // [BR-LEGAL-02] Không có consent thì không lưu số giấy tờ (AF02-A)
   // [BR-LEGAL-01] Mã hóa trước khi lưu
   hoSo.setIdNumberEncrypted(encryptionService.encrypt(request.getIdNumber()));
   hoSo.setIdNumberHash(encryptionService.hashForLookup(request.getIdNumber()));
   // [BR-LEGAL-05]
   auditLogService.ghiNhan("UPDATE_ID_NUMBER", "ho_so_khach", hoSo.getId());
   ```
3. IP lấy từ `HttpServletRequest.getRemoteAddr()` ở Controller, truyền vào Service. Bỏ IP cứng `"127.0.0.1"` trong `DatPhongServiceImpl`.
4. `spring.servlet.multipart.max-file-size: 5MB`. Kiểm tra MIME thật bằng magic bytes đầu file, không tin `getContentType()`.

#### Chặng M1-4 — UC03 Tài khoản nhân viên (G12)

Tạo `QuanLyTaiKhoanService` + `AdminNguoiDungController` với `@PreAuthorize("hasRole('ADMIN')")`. Mật khẩu tạm sinh bằng `SecureRandom`.

#### Chặng M1-5 — UC04 Master Data (G13–G17)

1. `HangPhongRequest.basePrice`: `@DecimalMin(value = "0", inclusive = false)`.
2. `HangPhongServiceImpl.setActive(id, true)`: chặn nếu `images` rỗng.
3. `setActive(id, false)`: chặn nếu `existsByDetails_HangPhong_IdAndStatusIn(id, [CONFIRMED, CHECKED_IN])`.
4. Tạo CRUD món ăn cho Admin.

#### Chặng M1-6 — UC05 Quyền xóa dữ liệu (G18–G24)

1. `guiYeuCauXoa()`: kiểm mật khẩu, kiểm booking, kiểm trùng, set `due_at`.
2. `duyetYeuCau()`: gọi `sp_an_danh_hoa_khach` qua `@Procedure` hoặc `EntityManager.createStoredProcedureQuery(...)`; bắt lỗi SQLSTATE 45000 → `DSR-004`.
3. Sửa stored procedure theo §5.2.
4. Thêm `tuChoiYeuCau()`.
5. Job `@Scheduled` hằng giờ: yêu cầu `RECEIVED` có `due_at < NOW() + 12h` → queue email cảnh báo cho Admin (EF05-B).

> `@Scheduled` cần `@EnableScheduling` trên một lớp cấu hình. Hiện code chưa bật, phải thêm.

#### Chặng M1-7 — Verification sau deploy

```bash
curl -i http://localhost:8080/api/user/user/any-id -H "Authorization: Bearer <token>"
# Kỳ vọng: 404 (endpoint đã bị gỡ)
```

### 11.4. Deployment Checklist

- [ ] Toàn bộ test M1 xanh
- [ ] Frontend đăng nhập, refresh, đăng xuất chạy được với cookie
- [ ] Không còn `localStorage.setItem(REFRESH_TOKEN_KEY, ...)` trong frontend
- [ ] Bảng `ho_so_khach` không có số CCCD đọc được (§14.1)

---

## 12. Rollback & Incident Runbook

### 12.1. Điều kiện kích hoạt

| Điều kiện | Ngưỡng | Người quyết định |
|---|---|---|
| Không ai đăng nhập được sau Chặng M1-2 | Bất kỳ | Tech Lead |
| Ẩn danh nhầm tài khoản | Bất kỳ | Tech Lead + DPO |

### 12.2. Rollback Procedure

```bash
git revert <commit-hash>
mysql -u root -p hotel_management < backup_<ngay>.sql
```

> ⚠️ Ẩn danh là **không thể hoàn tác** bằng code. Chỉ khôi phục được từ backup. Vì vậy `duyetYeuCau()` phải có hộp thoại xác nhận ở frontend và audit log đầy đủ.

### 12.3. Notification Protocol

| Thời điểm | Người nhận | Kênh | Nội dung |
|---|---|---|---|
| Ngay khi phát hiện | Nhóm | Chat nhóm | "🚨 [M1] [mô tả]" |
| Nếu lộ dữ liệu thật | Cơ quan có thẩm quyền trong 72 giờ | Văn bản | BR-LEGAL-09 |

---

## 13. Kịch bản Kiểm thử Chi tiết

> Chi tiết, Red Gate và tracker: [EIS-G2-AUTH-TDD-001](EIS-G2-AUTH-TDD-001_TestSpec_Auth-Profile-MasterData.md). Test Data: `SYNTHETIC`.

```gherkin
Feature: UC01 Đăng nhập an toàn
  Background:
    Given test data classification: SYNTHETIC
    And tài khoản "khach01@test.local" ACTIVE, mật khẩu "Abcdef12"

  Scenario: TC-UC01-02 Khóa tạm sau 5 lần sai
    When đăng nhập sai mật khẩu 5 lần liên tiếp
    Then lần thứ 5 trả 401
    And locked_until = thời điểm hiện tại + 15 phút
    And lần đăng nhập thứ 6 với mật khẩu ĐÚNG vẫn trả 423

Feature: UC02 Chống IDOR
  Scenario: TC-UC02-08 Không đổi được mật khẩu người khác
    Given "khach01" đã đăng nhập
    When gọi API cập nhật với email của "admin@test.local" và mật khẩu mới
    Then không có endpoint nào chấp nhận yêu cầu (404 hoặc 403)
    And password_hash của admin không đổi

Feature: UC05 Quyền xóa dữ liệu
  Scenario: TC-UC05-05 Chặn khi còn booking
    Given "khach01" có 1 đơn đặt phòng CONFIRMED
    When gửi yêu cầu xóa dữ liệu
    Then trả 409 "Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu"
    And không có dòng mới trong yeu_cau_du_lieu
```

| Nhóm | Số TC | Mã |
|---|---|---|
| UC01 | 11 | TC-UC01-01 … 11 |
| UC02 | 8 | TC-UC02-01 … 08 |
| UC03 | 6 | TC-UC03-01 … 06 |
| UC04 | 6 | TC-UC04-01 … 06 |
| UC05 | 9 | TC-UC05-01 … 09 |

---

## 14. Phương pháp Xác minh

### 14.1. Database Inspection

```sql
-- UC02: không còn CCCD đọc được
SELECT nguoi_dung_id, id_type, LENGTH(id_number_encrypted) AS len, id_number_hash
FROM ho_so_khach LIMIT 5;
-- Kỳ vọng: len = 12 + độ dài số + 16; id_number_hash 64 ký tự hex

-- UC05: yêu cầu quá hạn 72 giờ
SELECT id, nguoi_dung_id, requested_at, due_at, status
FROM yeu_cau_du_lieu
WHERE status IN ('RECEIVED','PROCESSING') AND due_at < NOW();
-- Kỳ vọng: 0 dòng

-- UC05: user ẩn danh nhưng hóa đơn vẫn còn
SELECT nd.id, nd.full_name, nd.phone, COUNT(dp.id) AS so_don
FROM nguoi_dung nd LEFT JOIN dat_phong dp ON dp.nguoi_dung_id = nd.id
WHERE nd.status = 'ANONYMIZED' GROUP BY nd.id;
-- Kỳ vọng: full_name LIKE 'Anonymous_%', phone IS NULL, so_don giữ nguyên

-- UC03: không ai giữ 2 vai trò (trừ cặp MANAGER + ADMIN)
SELECT nguoi_dung_id, GROUP_CONCAT(v.code) AS roles
FROM nguoi_dung_vai_tro ndvt JOIN vai_tro v ON v.id = ndvt.vai_tro_id
GROUP BY nguoi_dung_id HAVING COUNT(*) > 1 AND roles NOT IN ('MANAGER,ADMIN','ADMIN,MANAGER');
-- Kỳ vọng: 0 dòng
```

### 14.2. Log / Audit Verification

```sql
SELECT action, target_table, target_id, nguoi_dung_id, created_at
FROM nhat_ky_kiem_toan WHERE target_table IN ('ho_so_khach','yeu_cau_du_lieu','nguoi_dung')
ORDER BY created_at DESC LIMIT 20;
```

### 14.3. Tool-based Verification

Kiểm tra cookie trong DevTools → Application → Cookies: `refreshToken` có cờ `HttpOnly`. Chạy `document.cookie` trong Console không thấy `refreshToken`.

---

## 15. Mẫu thử thực tế (API Verification Samples)

### 15.1. Happy Path

```bash
# Đăng ký
curl -i -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"email":"khach99@test.local","password":"Abcdef12","fullName":"Khách 99"}'

# Đăng nhập, lưu cookie
curl -i -c cookie.txt -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"khach99@test.local","password":"Abcdef12"}'

# Làm mới token bằng cookie
curl -i -b cookie.txt -X POST http://localhost:8080/api/auth/refresh
```

### 15.2. Error Paths

```bash
# Mật khẩu yếu → 400
curl -i -X POST http://localhost:8080/api/auth/register -H "Content-Type: application/json" \
  -d '{"email":"weak@test.local","password":"abc123","fullName":"Weak"}'

# Thử IDOR sau khi vá → 404
curl -i -X POST http://localhost:8080/api/user/update -H "Authorization: Bearer <token-khach>" \
  -H "Content-Type: application/json" -d '{"email":"admin@phucnguyen.vn","password":"hacked"}'
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint | Anonymous | GUEST | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
|---|---|---|---|---|---|---|---|
| `POST /api/auth/register`, `/login`, `GET /verify` | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `POST /api/auth/logout`, `/refresh` | ❌ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `GET/PUT /api/ho-so` | ❌ | ✅ Own | ✅ Own | ✅ Own | ✅ Own | ✅ Own | ✅ Own |
| `POST /api/ho-so/anh-giay-to` | ❌ | ✅ Own | ❌ | ❌ | ❌ | ❌ | ❌ |
| `/api/admin/nguoi-dung/**` | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| Ghi `/api/hang-phong/**`, `/api/admin/tours/**`, `/api/admin/mon-an/**` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |
| `POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa` | ❌ | ✅ Own | ❌ | ❌ | ❌ | ❌ | ❌ |
| `/api/yeu-cau-du-lieu/admin/**` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

**Chú thích:** ✅ được phép · ❌ bị từ chối (401 hoặc 403) · `Own` chỉ dữ liệu của chính mình, danh tính lấy từ JWT.

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| # | Constraint | Source | Last Verified |
|---|---|---|---|
| C1 | Mọi endpoint hồ sơ, mật khẩu, yêu cầu xóa lấy user từ `Authentication.getName()`. KHÔNG nhận `id` hay `email` của người dùng trong path/body | BR-LEGAL-06, ADR-001 C4 | 2026-09-30 |
| C2 | Số CCCD/Passport chỉ lưu qua `EncryptionService.encrypt()` vào cột `VARBINARY`; response chỉ chứa `idNumberMasked` | BR-LEGAL-01, BR-LEGAL-06 | 2026-09-30 |
| C3 | Không lưu CCCD khi chưa có dòng `dong_y_du_lieu` loại `IDENTITY_DOCUMENT`, `granted = 1`, `revoked_at IS NULL` | BR-LEGAL-02 | 2026-09-30 |
| C4 | Ẩn danh bằng `CALL sp_an_danh_hoa_khach(?)`, không tự viết UPDATE rải rác trong Java | BR-LEGAL-04, L5 | 2026-09-30 |
| C5 | Trạng thái user dùng enum `UserStatus` hiện có. Vai trò dùng mã trong bảng `vai_tro` (`FNB_STAFF`, không phải `FB_STAFF`) | L1, L3 | 2026-09-30 |
| C6 | Đăng nhập sai và email không tồn tại trả **cùng** thông báo, cùng mã 401 | OWASP A07 | 2026-09-30 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M1 AUTH]
Theo EIS-G2-AUTH-IMP-001, ADR-001, ADR-002, ADR-004, ADR-006:

1. Danh tính người dùng lấy từ Authentication.getName() (email). KHÔNG nhận userId/email trong body.
2. CCCD: encryptionService.encrypt() -> ho_so_khach.id_number_encrypted; hashForLookup() -> id_number_hash.
   Response chỉ có idNumberMasked = encryptionService.mask(...).
3. Kiểm consent IDENTITY_DOCUMENT còn hiệu lực trước khi lưu CCCD; thiếu -> CommonException(400, "Bạn cần đồng ý...").
4. Ẩn danh: gọi stored procedure sp_an_danh_hoa_khach. SQLSTATE 45000 -> CommonException(409, DSR-004).
5. UserStatus: PENDING_VERIFICATION, ACTIVE, LOCKED, ANONYMIZED. Vai trò: GUEST, RECEPTIONIST, FNB_STAFF, TOUR_GUIDE, MANAGER, ADMIN.
6. Mỗi thao tác đọc/ghi CCCD, đổi vai trò, khóa tài khoản, ẩn danh: auditLogService.ghiNhan(...).
7. Gắn "@trace UCxx | BR-xxx | TC-UCxx-yy" và "// [BR-xxx] lý do" theo Coding_Convention §3.

[CONTEXT BLOCK]
- Bounded Context: Identity & Access, Customer Profile, Catalog, Data Subject Rights
- Data Classification: Sensitive-PII
- Compliance: NĐ 356/2025 Điều 4, 5, 6
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16

[TASK BLOCK]
Implement {Chặng M1-x} thỏa mãn constraints trên. Tests phải cover TC tương ứng trong EIS-G2-AUTH-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [x] Mỗi constraint traceable về ADR/BR
- [x] Không có constraint generic
- [x] `Last Verified` ≤ 2 sprint
- [x] ≥ 3 constraint
- [x] Tham chiếu §8 và §16

### 17.4. Anti-Pattern Detection

| AP-ID | Anti-Pattern | Dấu hiệu | Hành động |
|---|---|---|---|
| AP-AI-001 | Unconstrained Gen | Endpoint mới nhận `userId` trong body | Reject — vi phạm C1 |
| AP-AI-003 | Implicit Decision | Tự đổi JWT sang RS256 | Reject — cần ADR (L2) |
| AP-AI-005 | Hallucinated Contract | Gọi `HoSoKhachRepository.findByEmail()` (entity không có field email) | Reject — dùng `findByNguoiDung_Id` |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
