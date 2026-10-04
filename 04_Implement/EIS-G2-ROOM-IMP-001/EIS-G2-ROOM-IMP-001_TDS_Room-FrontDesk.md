# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0
# Đặc tả Kỹ thuật — Module 2: Đặt phòng & Lễ tân (Room Reservation & Front Desk)

| Field | Value |
|-------|-------|
| **Document ID** | `EIS-G2-ROOM-IMP-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Draft` |
| **Document Owner** | `[Thành viên phụ trách Module 2]` |
| **Author** | `[Tên] — Backend Developer` |
| **Reviewed by** | `[Tech Lead]` |
| **DPO Sign-off** | `[ ] Pending` *(bắt buộc — check-in thu CCCD, khai báo tạm trú)* |
| **Approved by** | `[Giảng viên hướng dẫn]` |
| **Last Review** | `2026-09-30` |
| **Based on EDS** | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md) |
| **Tuân thủ** | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-ROOM-TDD-001](EIS-G2-ROOM-TDD-001_TestSpec_Room-FrontDesk.md) |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên — Backend] | Tạo tài liệu, đối chiếu UC06–UC10 với code hiện tại |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code)
1. [Tổng quan](#1-tổng-quan-module)
2. [Truy vết & Gap](#2-ma-trận-truy-vết-traceability-matrix)
3. [ADR](#3-architecture-decision-records-adr)
4. [NFR](#4-non-functional-requirements--sla)
5. [Static Modeling](#5-static-modeling-mô-hình-tĩnh)
6. [Dynamic Modeling](#6-dynamic-modeling-mô-hình-động)
7. [Domain Events](#7-domain-event-catalog)
8. [Interface](#8-interface-specification-đặc-tả-giao-diện)
9. [API](#9-api-specification)
10. [Mã lỗi](#10-bảng-mã-lỗi-error-codes)
11. [Triển khai](#11-quy-trình-triển-khai-step-by-step)
12. [Rollback](#12-rollback--incident-runbook)
13. [Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết)
14. [Xác minh](#14-phương-pháp-xác-minh)
15. [Mẫu API](#15-mẫu-thử-thực-tế-api-verification-samples)
16. [Phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix)
17. [AI Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 2 là **quầy lễ tân và sổ đặt phòng**: khách tìm phòng trống, đặt phòng, trả cọc; lễ tân nhận khách, gán số phòng, trả phòng; buồng phòng cập nhật phòng sạch hay bẩn.

| Use Case | Đã có | Còn thiếu quan trọng nhất |
|---|---|---|
| UC06 Tìm phòng trống | Xem danh mục hạng phòng | Chưa tìm được theo ngày. Bảng tồn kho phòng có trong DB nhưng code chưa dùng |
| UC07 Đặt phòng & cọc | Tạo đơn, tính cọc 30%, hủy đơn | **Không chống đặt trùng phòng**. API "thanh toán cọc" xác nhận đơn **mà không cần trả tiền**. Hủy đơn chưa áp chính sách hoàn cọc 48 giờ |
| UC08 Bảng khách đến/đi | Danh sách tất cả đơn | Chưa lọc sẵn khách đến hôm nay, đi hôm nay, đang ở |
| UC09 Check-in, Check-out | Gán phòng, lưu khai báo lưu trú | Không kiểm tra trạng thái đơn, không mở Folio, CCCD chưa mã hóa, **check-out không kiểm tra nợ** |
| UC10 Trạng thái buồng phòng | Đổi trạng thái sạch/bẩn/bảo trì | Không ép theo đúng vòng đời phòng |

**Ba lỗi nghiêm trọng nhất:**

1. **Đặt trùng phòng (`BR-BIZ-12`).** Hai khách có thể cùng đặt phòng cuối cùng của một hạng trong cùng ngày.
2. **Xác nhận đơn không cần tiền.** API `POST /api/dat-phong/{id}/thanh-toan-coc` không yêu cầu đăng nhập và chỉ đổi trạng thái đơn sang `CONFIRMED`.
3. **Check-out không chặn nợ (`BR-BIZ-19`).** Khách còn nợ tiền ăn, tiền tour vẫn trả phòng được.

---

## 1. Tổng quan Module

| Field | Value |
|-------|-------|
| **Module Name** | `M2 — Room Reservation & Front Desk` |
| **Bounded Context** | `Reservation`, `Front Office`, `Housekeeping` |
| **Data Classification** | `Sensitive-PII` (CCCD, khai báo tạm trú) + `Financial` (tiền cọc) |
| **Compliance Scope** | NĐ 356/2025 · Luật Cư trú 2020 + TT 55/2021/TT-BCA · Luật Kế toán |
| **Upstream Dependencies** | M1 (user `ACTIVE`, catalog hạng phòng), CORE (`EncryptionService`, `AuditLogService`), SePay webhook |
| **Downstream Consumers** | M3 và M4 cần booking `CHECKED_IN` + Folio `OPEN`; M5 cần Folio để lập hóa đơn và Night Audit |

### 1.1. Use Case trong phạm vi

| UC | Tên | Actor chính | Priority |
|---|---|---|---|
| UC06 | Tìm kiếm phòng trống | Guest, Customer | 🟠 |
| UC07 | Đặt phòng & thanh toán cọc (+ EX1, EX2 hủy) | Customer, Payment Gateway | 🔴 |
| UC08 | Dashboard khách đến/đi | Receptionist | 🟠 |
| UC09 | Check-in & Check-out (+ EX1 chặn nợ, EX2 tạm trú, EX3 walk-in) | Receptionist | 🔴 |
| UC10 | Cập nhật trạng thái phòng vật lý | Receptionist, Housekeeping | 🟡 |

### 1.2. Thành phần code hiện có

| Tầng | File | Ghi chú |
|---|---|---|
| Controller | `DatPhongController` — `/api/dat-phong/**` (13 endpoint) | Trả DTO trực tiếp, không bọc `BaseResponse` |
| Controller | `PhongController` — `/api/phong/**` | Trả `BaseResponse`, nhưng luôn HTTP 200 |
| Controller | `HangPhongController` — `/api/hang-phong/filter`, `/{id}` | Dùng cho catalog UC06 |
| Service | `DatPhongServiceImpl`, `PhongServiceImpl`, `HangPhongServiceImpl` | |
| Repository | `DatPhongRepository`, `ChiTietDatPhongRepository`, `PhongRepository`, `KhaiBaoLuuTruRepository`, `DongYDuLieuRepository`, `SoKhachRepository` | Chưa có repository cho `TonKhoPhong`, `ThanhToan` |
| Entity chưa dùng | `TonKhoPhong`, `GiaPhongTheoNgay`, `ThanhToan` | Đã ánh xạ bảng, chưa có logic |
| DB | `dat_phong`, `chi_tiet_dat_phong`, `khai_bao_luu_tru`, `phong`, `ton_kho_phong`, `gia_phong_theo_ngay`, `so_khach`, `thanh_toan` | |
| DB chưa dùng | View `v_phong_trong`, `v_so_du_folio`; procedure `sp_khoi_tao_ton_kho`, `sp_giu_cho_phong` | |
| Frontend | `datPhongService.ts`, `phongService.ts`, `hangPhongService.ts`; trang `Rooms.tsx`, `RoomDetail.tsx`, `MyBookings.tsx`, `admin/DatPhongPage.tsx`, `admin/PhongPage.tsx`, `admin/ReservationBoard.tsx` | |

---

## 2. Ma trận Truy vết (Traceability Matrix)

### 2.1. UC06 — Tìm phòng trống

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| UC06 Main Flow | Tìm hạng phòng còn trống theo khoảng ngày, số khách | `HangPhongService.timPhongTrong()` *(MỚI)* dựa trên `ton_kho_phong` | ❌ Chỉ có lọc catalog, không theo ngày | G1 | TC-UC06-04 |
| BR-BIZ-11 | Check-in ≥ hôm nay; check-out > check-in; 1–30 đêm | `DatPhongServiceImpl.taoDatPhong()` và `timPhongTrong()` | 🟡 Có kiểm tra ngày, **thiếu giới hạn 30 đêm** | G2 | TC-UC06-01 |
| BR-BIZ-21 | Phòng bảo trì không tính vào tồn | `sp_khoi_tao_ton_kho` chỉ đếm `IN_SERVICE` | 🟡 DB đúng; Java chưa gọi procedure | G1 | TC-UC06-02 |
| UC06 BR06-3 | Số khách ≤ sức chứa hạng phòng | `taoDatPhong()` so với `maxAdults`, `maxChildren` | ❌ Không kiểm tra | G3 | TC-UC06-05 |
| BR-TECH-01 | Rate limit | CORE | ❌ | — | TC-UC06-03 → TC-CORE-09 |

### 2.2. UC07 — Đặt phòng & cọc

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-BIZ-12** | Không double-booking | `TonKhoPhongRepository.giuCho()` *(MỚI)*, UPDATE nguyên tử | ❌ Không trừ tồn kho | G4 | TC-UC07-01 |
| BR-BIZ-13 | Giữ chỗ 10 phút, hết hạn tự nhả | Job `@Scheduled` hủy đơn `PENDING` quá 10 phút và trả tồn | ❌ | G5 | TC-UC07-02 |
| BR-BIZ-14 | Cọc 30%; chỉ `CONFIRMED` sau khi cọc thành công | `taoDatPhong()`; webhook | 🟡 Tính 30% đúng nhưng không làm tròn 2 chữ số. ❌ `thanhToanCoc()` xác nhận mà không có giao dịch | G6, G7 | TC-UC07-03, TC-UC07-14 |
| BR-BIZ-15 | Hủy > 48 giờ trước check-in → hoàn 100% cọc | `huyDatPhong()` | ❌ Không tính, không ghi `refund_amount` | G8 | TC-UC07-04 |
| BR-BIZ-16 | Hủy ≤ 48 giờ → không hoàn | `huyDatPhong()` | ❌ | G8 | TC-UC07-05 |
| BR-DATA-02 | Tiền DECIMAL(15,2) | Entity `BigDecimal` | ✅ | — | TC-UC07-06 |
| BR-DATA-05 | UUID | `BaseEntity` | ✅ | — | TC-UC07-07 |
| BR-DATA-08 | Chuyển trạng thái hợp lệ | Bảng chuyển trạng thái trong `DatPhongServiceImpl` | ❌ `xacNhanDatPhong`, `thanhToanCoc`, `huyDatPhong` không kiểm tra trạng thái nguồn | G9 | TC-UC07-08 |
| BR-TECH-02 | Idempotency thanh toán | `thanh_toan.payment_code` UNIQUE + header `Idempotency-Key` | ❌ | G7 | TC-UC07-09 |
| BR-TECH-03 | Xác thực chữ ký webhook | `SePayWebhookController` *(MỚI)* | ❌ | G7 | TC-UC07-10 |
| BR-TECH-05 | Timeout gateway 30 giây | Cấu hình HTTP client | ❌ | — | TC-UC07-11 |
| BR-LEGAL-06 | Khách chỉ xem, sửa, hủy đơn của mình | Service nhận `username`, so chủ đơn | ❌ **IDOR**: `GET /{id}`, `PUT /{id}/cancel`, `PUT /{id}/sua-pending` không kiểm tra chủ đơn | G10 | TC-UC07-12, TC-UC07-13 |
| BR-BIZ-04 | User chưa xác thực không được đặt | `taoDatPhong()` | ❌ Cho đặt cả khi không đăng nhập (xem L6) | G11 | TC-UC07-15 |
| BR-LEGAL-02 | Consent ghi IP thật | `taoDatPhong()` | ❌ IP cứng `"127.0.0.1"` | G12 | TC-UC02-02 (M1) |

### 2.3. UC08 — Dashboard

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| UC08 Main Flow | 3 danh sách: đến hôm nay, đi hôm nay, đang ở | `DatPhongService.layBangDieuKhien(LocalDate)` *(MỚI)* | ❌ Chỉ có `admin/all`, không phân trang | G13 | TC-UC08-03 |
| BR-LEGAL-06 | Chỉ lễ tân, quản lý được xem | `@PreAuthorize` | ✅ `admin/all` đã giới hạn `RECEPTIONIST, MANAGER, ADMIN` | — | TC-UC08-01 |

### 2.4. UC09 — Check-in & Check-out

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-LEGAL-11** | Đủ 6 trường khai báo, thiếu thì không check-in | `checkInLuuTru()` | ❌ Danh sách khách rỗng vẫn check-in; `@Valid` không lan xuống danh sách | G14 | TC-UC09-01, TC-UC09-15 |
| BR-LEGAL-01 | CCCD khai báo mã hóa | `EncryptionService` | ❌ `getBytes(UTF_8)` | G15 | TC-UC09-16 |
| BR-LEGAL-13 | Lưu khai báo ≥ 2 năm | Không có job xóa `khai_bao_luu_tru` | ✅ | — | TC-UC09-03 |
| BR-LEGAL-14 | Khách nước ngoài bắt buộc Passport | `checkInLuuTru()` | ❌ | G16 | TC-UC09-04 |
| BR-BIZ-17, 18 | Giờ check-in 14:00, check-out 12:00 (cấu hình) | Hiển thị ở UI; cấu hình `app.front-desk.*` | ❌ | G17 | TC-UC09-06, 07 |
| **BR-BIZ-19** | Chặn check-out khi Folio ≠ 0 | `checkOutLuuTru()` đọc `v_so_du_folio` | ❌ | G18 | TC-UC09-08 |
| BR-BIZ-22 | Bắt buộc gán phòng vật lý | `CheckInRequest.phongId` `@NotBlank` | ✅ | — | TC-UC09-09 |
| BR-DATA-08 | `CONFIRMED → CHECKED_IN → CHECKED_OUT` | `checkInLuuTru()`, `checkOutLuuTru()` | 🟡 Check-out có kiểm `CHECKED_IN`. ❌ Check-in không kiểm `CONFIRMED` | G19 | TC-UC09-10 |
| UC09 bước 5, BR10-1, BR-BIZ-21 | Chỉ gán phòng `VACANT` + sạch + `IN_SERVICE` | `checkInLuuTru()`, `doiPhongLuuTru()` | ❌ Chỉ kiểm cùng hạng phòng | G20 | TC-UC10-02, TC-UC09-14 |
| UC09 bước 6 | Mở Master Folio khi check-in | `soKhachRepository.save(...)` | ❌ **Không mở Folio**, làm M3 Charge to Room và M4 ghi nợ tour luôn thất bại | G21 | TC-UC09-12 |
| UC09 bước 8 | Ghi `actual_check_in`, `checked_in_by` | `checkInLuuTru()` | ❌ | G21 | TC-UC09-12 |
| — | `chiTietDatPhongId` phải thuộc đúng đơn | `checkInLuuTru()` | ❌ Không kiểm tra | G22 | TC-UC09-11 |
| UC09 check-out bước 6 | Đóng Folio, phòng `VACANT` + `DIRTY`, ghi `actual_check_out` | `checkOutLuuTru()` | 🟡 Chỉ đổi `VACANT`, không đổi `DIRTY`, không đóng Folio | G23 | TC-UC09-17 |
| BR-LEGAL-06 | Khách tự check-out chỉ đơn của mình | `checkOutGuest()` | ❌ | G24 | TC-UC09-13 |
| BR-LEGAL-12, 15 | Xuất danh sách tạm trú, đẩy Bộ Công An | M5 UC24 | Xem EIS-G2-BILL-IMP-001 | — | TC-UC09-02, 05 |

### 2.5. UC10 — Trạng thái phòng

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-20 | Vòng đời phòng không được nhảy cóc | `PhongServiceImpl.updateTrangThai()` + bảng chuyển trạng thái | ❌ Đổi `housekeepingStatus` tùy ý | G25 | TC-UC10-01 |
| BR-BIZ-21 | Phòng bảo trì không gán cho khách | `checkInLuuTru()` | ❌ | G20 | TC-UC10-02 |
| — | Không đưa phòng có khách vào bảo trì | `updateTrangThai()` | ✅ Đã chặn | — | TC-UC10-03 |
| Coding Convention §3 | Lỗi trả đúng HTTP status | `PhongController`, `HangPhongController` | ❌ Luôn `ResponseEntity.ok(...)` | G26 | TC-UC10-04 |

### 2.6. Logic Issues

| # | Nguồn A | Nguồn B | Quyết định |
|---|---|---|---|
| L1 | Business_Rules BR-BIZ-14, UC07 BR07-2, code: **cọc 30%** | UC09 bước 2, Screen_Flow, RTM TC-UC07-03, `02_Third_Party_Integrations.md`: **50%** | Dùng **30%** vì Business_Rules là nguồn chuẩn cho quy tắc và code đang chạy 30%. Đưa tỷ lệ ra cấu hình `app.booking.deposit-rate: 0.30`. **BA cần xác nhận.** |
| L2 | BR-BIZ-13, UC07: giữ chỗ **10 phút** | RTM TC-UC07-02: 15 phút | Dùng **10 phút** |
| L3 | BR-DATA-08: `PENDING_PAYMENT`; RTM TC-UC09-10: check-out → `COMPLETED` | Enum `BookingStatus` và schema: `PENDING`, `CHECKED_OUT` | Dùng enum thật. `COMPLETED` chỉ dành cho tour |
| L4 | BR-BIZ-20: một enum `VACANT_CLEAN`…; RTM thêm `CLEANING` | Schema tách 3 trục: `occupancy_status`, `housekeeping_status`, `service_status` | Ánh xạ ở §6.4. Không thêm trạng thái `CLEANING` |
| L5 | UC06 BR06-1: check-in ≥ ngày mai | BR-BIZ-11: ≥ hôm nay | Dùng BR-BIZ-11 |
| L6 | UC07 precondition: Customer đã đăng nhập; BR-BIZ-04 | `SecurityConfig` cho phép `POST /api/dat-phong` không đăng nhập | Đặt online **bắt buộc đăng nhập** với user `ACTIVE`. Khách không tài khoản đặt qua lễ tân (UC09-EX3 walk-in). **BA cần xác nhận** vì Screen_Flow BF-01 không có bước đăng nhập |
| L7 | BR-LEGAL-06: Admin và Lễ tân chỉ xem CCCD dạng che | `canViewFullIdNumber()`: ADMIN, MANAGER, chủ đơn xem đầy đủ | Mọi màn hình trả bản che. Số đầy đủ chỉ được giải mã khi xuất báo cáo công an (UC24), có audit |
| L8 | RTM TC-UC09-06/07: phụ thu check-in sớm, trả muộn | Business_Rules BR-BIZ-17/18 chỉ nêu "có thể cấu hình" | Phạm vi đồ án: chỉ hiển thị và cấu hình giờ chuẩn. Phụ thu để sau |
| L9 | `sp_giu_cho_phong` tự `START TRANSACTION` và `COMMIT` | Spring `@Transactional` của `taoDatPhong()` | **Không** gọi procedure này từ Java. MySQL tự commit giao dịch ngoài khi gặp `START TRANSACTION`, phá tính nguyên tử. Viết lại cùng câu UPDATE dưới dạng `@Modifying` query |
| L10 | Webhook `02_Third_Party_Integrations.md`: xác thực "Signature/API Key" | BR-TECH-03: HMAC-SHA256 | Theo BR-TECH-03 nếu cổng hỗ trợ. Nếu SePay chỉ cấp API Key, ghi nhận sai khác và BA cập nhật BR-TECH-03 |

---

## 3. Architecture Decision Records (ADR)

### ADR-005 — Chống double-booking bằng UPDATE nguyên tử trên `ton_kho_phong`

| Field | Value |
|-------|-------|
| **Status** | `Proposed` *(ADR-001 đã liệt kê là quyết định kế tiếp)* |
| **Deciders** | `[Tech Lead]`, `[Backend M2]` |
| **Date** | `2026-09-30` |

#### Bối cảnh
`BR-BIZ-12` là quy tắc quan trọng nhất của M2. Schema đã có bảng `ton_kho_phong (hang_phong_id, stay_date, allotment, sold)` với `CHECK (sold <= allotment)`, và procedure mẫu `sp_giu_cho_phong`. Code Java chưa dùng.

#### Các phương án

| Phương án | Mô tả | Ưu điểm | Nhược điểm |
|---|---|---|---|
| A | `SELECT ... FOR UPDATE` trên từng dòng tồn kho, kiểm tra rồi UPDATE | Dễ hiểu | Hai câu lệnh; khóa nhiều dòng lâu hơn |
| B | Một câu `UPDATE ton_kho_phong SET sold = sold + 1 WHERE hang_phong_id = ? AND stay_date >= ? AND stay_date < ? AND sold + 1 <= allotment`, so số dòng bị ảnh hưởng với số đêm | Nguyên tử, không cần khóa tường minh, khớp thiết kế DB | Phải xử lý trường hợp chưa khởi tạo tồn kho cho ngày đó |
| C | Gọi `sp_giu_cho_phong` | Có sẵn | Procedure tự commit, phá transaction của Spring (L9) |
| D | Khóa lạc quan `@Version` | Chuẩn JPA | Bảng không có cột version; nhiều retry khi đông khách |

#### Quyết định
Chọn **B**, thực hiện trong cùng transaction với việc tạo `dat_phong`. Nếu số dòng cập nhật khác số đêm, ném `CommonException(CONFLICT)` để rollback toàn bộ. Nếu thiếu dòng tồn kho cho ngày nào, coi như hết phòng. Admin phải khởi tạo tồn kho định kỳ bằng `sp_khoi_tao_ton_kho` (procedure này không tự mở transaction nên gọi được).

#### Hệ quả
**Tích cực:** Đạt `BR-BIZ-12`; tận dụng `CHECK` constraint làm lưới an toàn cuối.
**Tiêu cực:** Phải có job hoặc thao tác Admin khởi tạo tồn kho cho 365 ngày tới.
**Compliance Impact:** Không liên quan dữ liệu cá nhân.

### ADR-007 — Xác nhận cọc chỉ qua webhook hoặc lễ tân thu tại quầy

| Field | Value |
|-------|-------|
| **Status** | `Proposed` |
| **Date** | `2026-09-30` |

#### Bối cảnh
`POST /api/dat-phong/{id}/thanh-toan-coc` đang công khai và đổi đơn sang `CONFIRMED` mà không có giao dịch. Bất kỳ ai biết ID đơn đều xác nhận được.

#### Quyết định
1. Endpoint của khách **chỉ khởi tạo** thanh toán: tạo `thanh_toan` trạng thái `INITIATED`, trả nội dung VietQR. Không đổi trạng thái đơn.
2. Đơn chỉ chuyển `CONFIRMED` khi: (a) webhook `POST /api/webhooks/sepay` hợp lệ báo đủ tiền; hoặc (b) lễ tân xác nhận đã thu tiền mặt qua `POST /api/dat-phong/admin/{id}/xac-nhan`, có audit.
3. `payment_code` là khóa idempotent: webhook gửi lại cùng mã không tạo giao dịch thứ hai.

---

## 4. Non-Functional Requirements & SLA

### 4.1. Performance & Availability

| Category | Requirement | Target SLA | Measurement | Basis |
|---|---|---|---|---|
| Latency | Tìm phòng trống 30 đêm (p95) | `< 300ms` | Log thời gian | UC06 |
| Concurrency | 20 request đặt cùng phòng cuối cùng đồng thời | Đúng 1 thành công | TC-UC07-01 | BR-BIZ-12 |
| Timeout | Gọi cổng thanh toán | ≤ 30 giây | Cấu hình client | BR-TECH-05 |
| Hold | Nhả chỗ đơn chưa cọc | ≤ 10 phút + 1 phút trễ job | TC-UC07-02 | BR-BIZ-13 |

### 4.2. Data Integrity & Retention

| Category | Requirement | Target | Verification | Basis |
|---|---|---|---|---|
| Tồn kho | `sold ≤ allotment` mọi lúc | 100% | `CHECK ck_tkp_sold` + §14.1 | BR-BIZ-12 |
| Tiền | Cọc làm tròn 2 chữ số | 100% | TC-UC07-03 | BR-DATA-02 |
| Folio | Mọi đơn `CHECKED_IN` có đúng 1 Folio `OPEN` | 100% | §14.1 | BR-DATA-06 |
| Tạm trú | Lưu ≥ 2 năm | Không xóa | Review code | BR-LEGAL-13 |

### 4.3. Security

| Category | Requirement | Target | Verification | Basis |
|---|---|---|---|---|
| IDOR | Khách chỉ thao tác đơn của mình | 0 endpoint lọt | TC-UC07-12, 13; TC-UC09-13 | BR-LEGAL-06 |
| Webhook | Chữ ký hợp lệ mới xử lý | 100% | TC-UC07-10 | BR-TECH-03 |
| CCCD | Mã hóa và che | 100% | TC-UC09-16 | BR-LEGAL-01, 06 |

### 4.4. Scalability

Khoảng 30–50 phòng vật lý, 365 dòng tồn kho mỗi hạng mỗi năm. Không cần phân mảnh.

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram

```plantuml
@startuml M2_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA
skinparam ClassHeaderBackgroundColor #D5E8F0

class DatPhong <<Entity>> {
  bookingCode, contactName, contactEmail, contactPhone
  idNumberRaw  ' → thay bằng idNumberEncrypted (CORE Chặng 3)
  checkInDate, checkOutDate, numAdults, numChildren
  status: BookingStatus
  depositAmount, estimatedTotal, refundAmount: BigDecimal
  cancelledAt
}
class ChiTietDatPhong <<Entity>> {
  ratePerNight: BigDecimal
  actualCheckIn, actualCheckOut: LocalDateTime
  checkedInBy, checkedOutBy: NguoiDung
}
class KhaiBaoLuuTru <<Entity>> {
  fullName, dateOfBirth, gender, idType
  idNumberEncrypted: byte[]
  nationality, permanentAddress, isPrimaryGuest
}
class Phong <<Entity>> {
  roomNumber, floorNo
  occupancyStatus: OccupancyStatus
  housekeepingStatus: HousekeepingStatus
  serviceStatus: ServiceStatus
}
class TonKhoPhong <<Entity, chưa dùng>> { allotment, sold }
class SoKhach <<Entity>> { folioNumber, status: OpenClosedStatus }
class ThanhToan <<Entity, chưa dùng>> { paymentCode, paymentScope, method, amount, status, gatewayTxnId }

interface DatPhongService
class DatPhongServiceImpl
interface TonKhoPhongRepository <<MỚI>>
interface ThanhToanRepository <<MỚI>>

DatPhong "1" *-- "1..*" ChiTietDatPhong
ChiTietDatPhong "*" --> "0..1" Phong : gán lúc check-in
ChiTietDatPhong "1" *-- "*" KhaiBaoLuuTru
DatPhong "1" -- "0..1" SoKhach
DatPhong "1" -- "*" ThanhToan
DatPhongServiceImpl ..|> DatPhongService
DatPhongServiceImpl --> TonKhoPhongRepository
DatPhongServiceImpl --> ThanhToanRepository
DatPhongServiceImpl --> EncryptionService
@enduml
```

### 5.2. Data Structure

Bảng hiện có (trích `hotel_management.sql`): `phong` (dòng 186), `ton_kho_phong` (227), `dat_phong` (244), `chi_tiet_dat_phong` (284), `khai_bao_luu_tru` (314), `so_khach` (634), `thanh_toan` (731), view `v_so_du_folio` (820), `v_phong_trong` (833).

Không cần bảng mới cho M2. Thay đổi cột duy nhất là thay `dat_phong.id_number_raw` bằng cột mã hóa (CORE Chặng 3).

**Truy vấn nguyên tử giữ chỗ (ADR-005):**

```java
// repository/TonKhoPhongRepository.java — MỚI
public interface TonKhoPhongRepository extends JpaRepository<TonKhoPhong, HangPhongNgayId> {

    /** @trace UC07 | BR-BIZ-12 — trả số đêm giữ được; khác số đêm yêu cầu nghĩa là hết phòng */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE ton_kho_phong
               SET sold = sold + :soPhong
             WHERE hang_phong_id = :hangPhongId
               AND stay_date >= :checkIn AND stay_date < :checkOut
               AND sold + :soPhong <= allotment
            """, nativeQuery = true)
    int giuCho(@Param("hangPhongId") String hangPhongId, @Param("checkIn") LocalDate checkIn,
               @Param("checkOut") LocalDate checkOut, @Param("soPhong") int soPhong);

    /** @trace UC07 | BR-BIZ-13, BR-BIZ-15 — trả chỗ khi hủy hoặc hết hạn giữ */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE ton_kho_phong SET sold = sold - :soPhong
             WHERE hang_phong_id = :hangPhongId
               AND stay_date >= :checkIn AND stay_date < :checkOut AND sold >= :soPhong
            """, nativeQuery = true)
    int traCho(@Param("hangPhongId") String hangPhongId, @Param("checkIn") LocalDate checkIn,
               @Param("checkOut") LocalDate checkOut, @Param("soPhong") int soPhong);
}
```

> `HangPhongNgayId` là lớp khóa ghép đã có sẵn trong `entity/`. Cách viết `@Modifying` + native query giống `LichKhoiHanhTourRepository.reserveSeats()` đang chạy ở M4.

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence — UC07 Đặt phòng (đích)

```plantuml
@startuml UC07_Booking
actor Customer
participant DatPhongController as C
participant DatPhongServiceImpl as S
participant TonKhoPhongRepository as T
database MySQL as DB
participant "SePay" as G

Customer -> C : POST /api/dat-phong (JWT)
C -> S : taoDatPhong(request, username)
S -> S : kiểm user ACTIVE (BR-BIZ-04)\nkiểm ngày, 1..30 đêm (BR-BIZ-11)\nkiểm sức chứa (BR06-3)
S -> T : giuCho(hangPhong, in, out, 1)
alt số dòng != số đêm
  T --> S : n < nights
  S --> C : throw 409 "Hạng phòng vừa hết chỗ" (rollback)
else đủ
  S -> DB : INSERT dat_phong (PENDING, deposit = 30% làm tròn)
  S -> DB : INSERT chi_tiet_dat_phong
  S --> C : 201 bookingCode, depositAmount, holdExpiresAt = now + 10'
end
Customer -> C : POST /api/dat-phong/{id}/thanh-toan-coc (Idempotency-Key)
C -> S : khoiTaoThanhToanCoc(id, username, key)
S -> DB : INSERT thanh_toan (DEPOSIT, INITIATED, payment_code = key)
S --> C : nội dung VietQR (số tiền, mã đơn)
G -> C : POST /api/webhooks/sepay (payload + chữ ký)
C -> S : xuLyWebhook(payload, chuKy)
S -> S : xác thực chữ ký (BR-TECH-03)
S -> DB : thanh_toan SUCCEEDED ; dat_phong CONFIRMED
@enduml
```

### 6.2. Sequence — UC09 Check-in (đích)

```plantuml
@startuml UC09_CheckIn
actor "Lễ tân" as R
participant DatPhongServiceImpl as S
participant EncryptionService as E
participant AuditLogService as A
database MySQL as DB

R -> S : checkInLuuTru(datPhongId, request, receptionistUsername)
S -> S : đơn CONFIRMED? (BR-DATA-08)
S -> S : chiTiet thuộc đơn? (G22)
S -> S : phòng cùng hạng, VACANT, CLEAN/INSPECTED, IN_SERVICE? (BR-BIZ-21, BR10-1)
S -> S : danhSachKhach >= 1, đủ 6 trường (BR-LEGAL-11)\nkhách nước ngoài dùng PASSPORT (BR-LEGAL-14)
loop mỗi khách
  S -> E : encrypt(idNumber)
  S -> DB : INSERT khai_bao_luu_tru
  S -> A : ghiNhan("CREATE_RESIDENCE_DECLARATION", ...)
end
S -> DB : chi_tiet: phong, actual_check_in, checked_in_by
S -> DB : phong: OCCUPIED
S -> DB : INSERT so_khach (OPEN, folio_number)  <- mở Folio (UC09 bước 6)
S -> DB : INSERT giao_dich_so_khach (PAYMENT, CREDIT, tiền cọc đã thu)  <- BR-BIZ-41
S -> DB : dat_phong: CHECKED_IN
S --> R : 200
@enduml
```

### 6.3. Sequence — UC09 Check-out có chốt chặn nợ (đích)

```plantuml
@startuml UC09_CheckOut
actor "Lễ tân" as R
participant DatPhongServiceImpl as S
database MySQL as DB
R -> S : checkOutLuuTru(datPhongId, receptionistUsername)
S -> S : đơn CHECKED_IN?
S -> DB : SELECT balance FROM v_so_du_folio WHERE dat_phong_id = ?
alt balance != 0
  S --> R : 409 "Không thể đóng phòng! Số dư Master Folio chưa cân bằng (Còn nợ X ₫)"
else balance == 0
  S -> DB : so_khach CLOSED, closed_at
  S -> DB : chi_tiet: actual_check_out, checked_out_by
  S -> DB : phong: VACANT + DIRTY
  S -> DB : dat_phong: CHECKED_OUT
  S -> DB : queue email hóa đơn + mời đánh giá (UC18)
  S --> R : 200
end
@enduml
```

> Thông báo lỗi lấy nguyên văn từ Screen_Flow §5 mục 2. Số dư khác 0 bao gồm cả trường hợp **âm** (khách trả thừa) — khi đó lễ tân phải ghi dòng hoàn tiền trước.

### 6.4. State Machine

**Đơn đặt phòng (`dat_phong.status`):**

```plantuml
@startuml BookingStatus
[*] --> PENDING : taoDatPhong (đã giữ tồn kho)
PENDING --> CONFIRMED : webhook cọc hợp lệ / lễ tân thu cọc
PENDING --> CANCELLED : khách hủy / hết 10 phút giữ chỗ (trả tồn)
CONFIRMED --> CHECKED_IN : check-in (mở Folio)
CONFIRMED --> CANCELLED : khách hủy (áp chính sách 48 giờ, trả tồn)
CONFIRMED --> NO_SHOW : lễ tân đánh dấu
PENDING --> NO_SHOW : lễ tân đánh dấu
CHECKED_IN --> CHECKED_OUT : Folio balance = 0 (đóng Folio)
CHECKED_OUT --> [*]
CANCELLED --> [*]
NO_SHOW --> [*]
@enduml
```

**Phòng vật lý — ánh xạ BR-BIZ-20 sang 3 trục của schema (L4):**

| Trạng thái BR-BIZ-20 | `occupancy_status` | `housekeeping_status` | `service_status` |
|---|---|---|---|
| `VACANT_CLEAN` | `VACANT` | `CLEAN` hoặc `INSPECTED` | `IN_SERVICE` |
| `OCCUPIED_CLEAN` | `OCCUPIED` | `CLEAN` | `IN_SERVICE` |
| `OCCUPIED_DIRTY` | `OCCUPIED` | `DIRTY` | `IN_SERVICE` |
| `VACANT_DIRTY` | `VACANT` | `DIRTY` | `IN_SERVICE` |
| `MAINTENANCE` | `VACANT` | bất kỳ | `OUT_OF_ORDER` hoặc `OUT_OF_SERVICE` |

**Chuyển trạng thái `housekeeping_status` được phép (qua `PATCH /api/phong/{id}/trang-thai`):**

| Từ | Sang | Điều kiện |
|---|---|---|
| `CLEAN` | `DIRTY` | Luôn được (khách ở qua đêm, phòng có sự cố) |
| `DIRTY` | `CLEAN` | Housekeeping dọn xong |
| `CLEAN` | `INSPECTED` | Giám sát kiểm tra |
| `INSPECTED` | `DIRTY` | Luôn được |
| `DIRTY` | `INSPECTED` | ❌ Không được — phải dọn trước |

> **⚠️ Invariant:**
> - `occupancy_status` **chỉ** đổi qua check-in, check-out, đổi phòng. API trạng thái phòng không được sửa trục này.
> - Một phòng vật lý không thuộc hai `chi_tiet_dat_phong` đang có `actual_check_in IS NOT NULL AND actual_check_out IS NULL`.
> - Tổng `sold` trên mọi ngày không vượt `allotment`.

---

## 7. Domain Event Catalog

### 7.1. Events Published

| Event Name | Trigger | Publisher | Subscriber | Cơ chế | Async? |
|---|---|---|---|---|---|
| `BookingCreated` | Tạo đơn `PENDING` | `DatPhongServiceImpl` | Job hết hạn giữ chỗ | Đọc `dat_phong.created_at` | Yes |
| `DepositConfirmed` | Webhook hợp lệ | `ThanhToanServiceImpl` *(MỚI)* | Email (`BOOKING_CONFIRM`) | `nhat_ky_thong_bao` | Yes |
| `BookingCancelled` | Hủy đơn | `DatPhongServiceImpl` | Email (`BOOKING_CANCEL` kèm số tiền hoàn) | `nhat_ky_thong_bao` | Yes |
| `GuestCheckedIn` | Check-in | `DatPhongServiceImpl` | M3, M4 (Folio mở), M5 Night Audit | Bản ghi `so_khach` OPEN | No |
| `GuestCheckedOut` | Check-out | `DatPhongServiceImpl` | M1 job xóa ảnh giấy tờ; M4 mời đánh giá | `nhat_ky_thong_bao` (`REVIEW_INVITE`) | Yes |

### 7.2. Events Consumed

| Event Name | Source | Handler | Action |
|---|---|---|---|
| Webhook SePay | Cổng thanh toán | `SePayWebhookController` | Khớp `content` chứa `bookingCode`, số tiền ≥ `depositAmount` |
| `InvoicePaid` | M5 UC21 | `checkOutLuuTru` | Sau khi M5 ghi dòng `PAYMENT` vào Folio, balance về 0, cho phép check-out |

---

## 8. Interface Specification (Đặc tả Giao diện)

### 8.1. `DatPhongService`

```java
// service/DatPhongService.java
// @version 2.0  @breaking-change: thêm tham số username cho các thao tác của khách (G10)
/** @trace UC07, UC08, UC09 | EIS-G2-ROOM-IMP-001 */
public interface DatPhongService {
    /** @trace UC07 | BR-BIZ-04, BR-BIZ-11, BR-BIZ-12, BR-BIZ-14 | TC-UC06-01, TC-UC07-01, TC-UC07-03 */
    DatPhongResponse taoDatPhong(DatPhongCreateRequest request, String username);            // hiện có

    /** @trace UC07 | BR-TECH-02 | TC-UC07-09, TC-UC07-14 — CHỈ khởi tạo thanh toán */
    ThanhToanResponse khoiTaoThanhToanCoc(String datPhongId, String username, String idempotencyKey); // MỚI, thay thanhToanCoc()

    /** Lễ tân xác nhận đã thu cọc tại quầy. @trace UC07 | BR-DATA-08 | TC-UC07-08 */
    DatPhongResponse xacNhanDatPhong(String datPhongId, String receptionistUsername);        // ĐỔI chữ ký

    List<DatPhongResponse> layDanhSachDatPhongCuaToi(String username);                       // hiện có
    List<DatPhongResponse> layTatCaDatPhongAdmin();                                          // hiện có — nên phân trang

    /** @trace UC07 | BR-LEGAL-06 | TC-UC07-12 — khách chỉ xem đơn của mình; staff xem mọi đơn */
    DatPhongResponse layChiTietDatPhong(String id, String username, boolean isStaff);        // ĐỔI chữ ký

    /** @trace UC08 | TC-UC08-03 */
    BangDieuKhienLeTanResponse layBangDieuKhien(LocalDate ngay);                             // MỚI

    /** @trace UC09 | BR-LEGAL-11, BR-LEGAL-14, BR-BIZ-21, BR-BIZ-22 | TC-UC09-01, 04, 09..12 */
    DatPhongResponse checkInLuuTru(String datPhongId, CheckInRequest request, String receptionistUsername); // ĐỔI chữ ký

    /** @trace UC09 | BR-BIZ-21 | TC-UC09-14 */
    DatPhongResponse doiPhongLuuTru(String datPhongId, String phongMoiId);                   // hiện có

    /** @trace UC09 | BR-BIZ-19 | TC-UC09-08, TC-UC09-17
     *  @throws CommonException 409 khi v_so_du_folio.balance != 0 */
    DatPhongResponse checkOutLuuTru(String datPhongId, String actorUsername, boolean isStaff); // ĐỔI chữ ký

    DatPhongResponse danhDauNoShow(String datPhongId);                                        // hiện có — ĐỔI: trả tồn kho

    /** @trace UC07 | BR-LEGAL-06 | TC-UC07-13 */
    DatPhongResponse suaDatPhongPending(String datPhongId, DatPhongCreateRequest request, String username); // ĐỔI

    /** @trace UC07-EX1, EX2 | BR-BIZ-15, BR-BIZ-16 | TC-UC07-04, 05, 13 */
    DatPhongResponse huyDatPhongWithPolicy(String datPhongId, String username, boolean isStaff);  // ĐỔI

    /** Nội bộ, dùng bởi job hết hạn giữ chỗ. @trace UC07 | BR-BIZ-13 | TC-UC07-02 */
    int huyDonQuaHanGiuCho(LocalDateTime moc);                                                // MỚI
}
```

> Method `thanhToanCoc(String)` và `huyDatPhong(String)` hiện có sẽ bị xóa. `huyDatPhong` gộp vào `huyDatPhongWithPolicy`.

### 8.2. `PhongService` — thay đổi nội dung

```java
/** @trace UC10 | BR-BIZ-20 | TC-UC10-01 — kiểm bảng chuyển housekeeping ở TDS §6.4 */
BaseResponse<PhongResponse> updateTrangThai(String id, PhongTrangThaiRequest request);   // hiện có
```

### 8.3. `HangPhongService` — bổ sung

```java
/** @trace UC06 | BR-BIZ-11, BR-BIZ-21 | TC-UC06-01, 02, 04, 05 */
BaseResponse<List<HangPhongTrongResponse>> timPhongTrong(LocalDate checkIn, LocalDate checkOut,
                                                         int soNguoiLon, int soTreEm);   // MỚI
```

### 8.4. Repository — bổ sung

```java
// ChiTietDatPhongRepository — MỚI method
boolean existsByPhong_IdAndActualCheckInIsNotNullAndActualCheckOutIsNull(String phongId);

// SoKhachRepository — đã có findByDatPhong_IdAndStatus(String, OpenClosedStatus)

// Đọc số dư Folio từ view — MỚI (trong SoKhachRepository)
@Query(value = "SELECT balance FROM v_so_du_folio WHERE dat_phong_id = :datPhongId", nativeQuery = true)
Optional<BigDecimal> laySoDuFolio(@Param("datPhongId") String datPhongId);

// ThanhToanRepository — MỚI
public interface ThanhToanRepository extends JpaRepository<ThanhToan, String> {
    Optional<ThanhToan> findByPaymentCode(String paymentCode);
}
```

---

## 9. API Specification

### 9.1. Endpoints Table

| Method | Path | Auth | Roles | Rate Limit | Idempotent? | Trạng thái |
|---|---|---|---|---|---|---|
| `GET` | `/api/hang-phong/con-trong?checkIn&checkOut&nguoiLon&treEm` | Public | — | 100/phút/IP | Yes | MỚI |
| `POST` | `/api/dat-phong` | JWT | GUEST (ACTIVE) | 10/phút/user | No | Hiện có — ĐỔI: bắt đăng nhập (L6) |
| `POST` | `/api/dat-phong/{id}/thanh-toan-coc` | JWT | Chủ đơn | 10/phút/user | Yes (theo `Idempotency-Key`) | Hiện có — ĐỔI: chỉ khởi tạo |
| `POST` | `/api/webhooks/sepay` | Chữ ký | Cổng thanh toán | — | Yes (theo mã giao dịch) | MỚI |
| `GET` | `/api/dat-phong/my-bookings` | JWT | any | — | Yes | Hiện có |
| `GET` | `/api/dat-phong/{id}` | JWT | Chủ đơn / staff | — | Yes | Hiện có — ĐỔI: kiểm chủ đơn |
| `PUT` | `/api/dat-phong/{id}/sua-pending` | JWT | Chủ đơn | — | Yes | Hiện có — ĐỔI |
| `PUT` | `/api/dat-phong/{id}/cancel` | JWT | Chủ đơn / RECEPTIONIST+ | — | Yes | Hiện có — ĐỔI |
| `POST` | `/api/dat-phong/{id}/check-out-guest` | JWT | Chủ đơn | — | No | Hiện có — ĐỔI |
| `GET` | `/api/dat-phong/admin/all` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | Yes | Hiện có |
| `GET` | `/api/dat-phong/admin/dashboard?ngay=` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | Yes | MỚI |
| `POST` | `/api/dat-phong/admin/{id}/xac-nhan` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | Yes | Hiện có — ĐỔI: kiểm `PENDING`, ghi `thanh_toan` CASH |
| `POST` | `/api/dat-phong/admin/{id}/check-in` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | No | Hiện có — ĐỔI |
| `POST` | `/api/dat-phong/admin/{id}/doi-phong?phongMoiId=` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | No | Hiện có |
| `POST` | `/api/dat-phong/admin/{id}/check-out` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | No | Hiện có — ĐỔI |
| `POST` | `/api/dat-phong/admin/{id}/no-show` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | Yes | Hiện có |
| `PATCH` | `/api/phong/{id}/trang-thai` | JWT | RECEPTIONIST, MANAGER, ADMIN | — | Yes | Hiện có — ĐỔI |

### 9.2. Request / Response Schemas

#### `GET /api/hang-phong/con-trong?checkIn=2026-10-10&checkOut=2026-10-12&nguoiLon=2&treEm=0`

```json
{ "code": 200, "msg": "Thành công", "data": [
  { "hangPhongId": "...", "code": "DLX", "name": "Deluxe Ocean View", "soPhongCon": 3,
    "giaTungDem": [ { "ngay": "2026-10-10", "gia": 2800000.00 }, { "ngay": "2026-10-11", "gia": 3200000.00 } ],
    "tongTamTinh": 6000000.00, "tienCocDuKien": 1800000.00 } ] }
```

> `soPhongCon` = MIN(`allotment - sold`) trên các đêm. Giá lấy từ `gia_phong_theo_ngay`, không có thì `hang_phong.base_price` (giống view `v_phong_trong`).

#### `POST /api/dat-phong` → 201

```json
{ "id": "…", "bookingCode": "BK12345678", "status": "PENDING",
  "estimatedTotal": 6000000.00, "depositAmount": 1800000.00, "holdExpiresAt": "2026-09-30T10:10:00" }
```

**409:** `{ "code": 409, "msg": "Hạng phòng vừa hết chỗ cho một hoặc nhiều đêm đã chọn" }`

#### `POST /api/dat-phong/{id}/thanh-toan-coc` → 200

```http
Idempotency-Key: 6f1c2e8a-...
```
```json
{ "paymentCode": "PAY-6f1c2e8a", "amount": 1800000.00, "status": "INITIATED",
  "noiDungChuyenKhoan": "BK12345678 COC PHONG", "hetHanLuc": "2026-09-30T10:10:00" }
```

#### `POST /api/dat-phong/admin/{id}/check-in`

```json
{ "chiTietDatPhongId": "…", "phongId": "…",
  "danhSachKhach": [ { "fullName": "Nguyễn Văn Test", "dateOfBirth": "1990-01-01", "gender": "MALE",
                       "idType": "CCCD", "idNumber": "000000000123", "nationality": "Việt Nam",
                       "permanentAddress": "Đà Nẵng", "isPrimaryGuest": true } ] }
```

**400 (thiếu khai báo):** `{ "code": 400, "msg": "Phải khai báo lưu trú đủ thông tin cho ít nhất 1 khách trước khi check-in" }`
**409 (phòng không sẵn sàng):** `{ "code": 409, "msg": "Phòng 302 chưa sẵn sàng (DIRTY). Chỉ gán phòng trống, sạch, đang hoạt động" }`

#### `POST /api/dat-phong/admin/{id}/check-out`

**409:** `{ "code": 409, "msg": "Không thể đóng phòng! Số dư Master Folio chưa cân bằng (Còn nợ 1.200.000 ₫). Vui lòng thanh toán dứt điểm." }`

#### `PUT /api/dat-phong/{id}/cancel` → 200

```json
{ "status": "CANCELLED", "cancelledAt": "2026-10-05T09:00:00", "refundAmount": 1800000.00 }
```

---

## 10. Bảng mã lỗi (Error Codes)

| Code | HTTP | Message (VI) | Trigger |
|---|---|---|---|
| `ROOM-001` | 400 | Ngày nhận phòng không được trước hôm nay | BR-BIZ-11 |
| `ROOM-002` | 400 | Ngày trả phòng phải sau ngày nhận phòng | BR-BIZ-11 |
| `ROOM-003` | 400 | Thời gian lưu trú tối đa 30 đêm | BR-BIZ-11 |
| `ROOM-004` | 400 | Số khách vượt sức chứa của hạng phòng | UC06 BR06-3 |
| `ROOM-005` | 409 | Hạng phòng vừa hết chỗ cho một hoặc nhiều đêm đã chọn | BR-BIZ-12 |
| `ROOM-006` | 403 | Tài khoản cần xác thực email trước khi đặt phòng | BR-BIZ-04 |
| `ROOM-007` | 409 | Không thể chuyển đơn từ {A} sang {B} | BR-DATA-08 |
| `ROOM-008` | 403 | Bạn không có quyền thao tác trên đơn này | BR-LEGAL-06 |
| `ROOM-009` | 401 | Chữ ký webhook không hợp lệ | BR-TECH-03 |
| `ROOM-010` | 400 | Phải khai báo lưu trú đủ thông tin cho ít nhất 1 khách | BR-LEGAL-11 |
| `ROOM-011` | 400 | Khách quốc tịch nước ngoài phải dùng Hộ chiếu | BR-LEGAL-14 |
| `ROOM-012` | 409 | Phòng chưa sẵn sàng. Chỉ gán phòng trống, sạch, đang hoạt động | BR-BIZ-21, BR10-1 |
| `ROOM-013` | 409 | Không thể đóng phòng! Số dư Master Folio chưa cân bằng | BR-BIZ-19 |
| `ROOM-014` | 400 | Chi tiết đặt phòng không thuộc đơn này | G22 |
| `ROOM-015` | 422 | Không thể chuyển trạng thái vệ sinh từ {A} sang {B} | BR-BIZ-20 |
| `ROOM-404` | 404 | Không tìm thấy đơn đặt phòng / phòng | Tìm theo ID thất bại (cần CORE Chặng 1) |

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] CORE Chặng 1, 2 đã merge (`CommonException`, `EncryptionService`)
- [ ] ADR-005, ADR-007 `Accepted`
- [ ] BA xác nhận L1 (30% hay 50%) và L6 (có bắt đăng nhập không)
- [ ] Tồn kho đã khởi tạo: `CALL sp_khoi_tao_ton_kho(CURDATE(), CURDATE() + INTERVAL 365 DAY);`

### 11.2. Pre-Migration Checklist

- [ ] Backup DB
- [ ] Kiểm tra đơn `PENDING`, `CONFIRMED` hiện có đã được trừ tồn kho chưa (dữ liệu cũ tạo trước khi có ADR-005 thì **chưa**). Chạy script đồng bộ `sold` một lần (§14.1)

### 11.3. Implementation Steps

#### Chặng M2-1 — Vá IDOR và API xác nhận miễn phí 🔴

1. Test TC-UC07-12, 13, 14; TC-UC09-13 → đỏ.
2. Truyền `username`, `isStaff` từ `Authentication` xuống Service; so `datPhong.getNguoiDung().getEmail()`.
3. Gỡ `/api/dat-phong/*/thanh-toan-coc` khỏi danh sách `permitAll` trong `SecurityConfig`.
4. `thanhToanCoc()` không còn đổi trạng thái đơn.

```
fix(UC07): chặn xác nhận cọc không qua thanh toán và truy cập đơn người khác [BR-LEGAL-06]
```

#### Chặng M2-2 — Chống double-booking (ADR-005)

1. Test TC-UC07-01 (integration, 20 luồng) → đỏ.
2. Tạo `TonKhoPhongRepository` §5.2; gọi `giuCho()` trong `taoDatPhong()`:
   ```java
   // [BR-BIZ-12] Trừ tồn kho nguyên tử; thiếu bất kỳ đêm nào thì rollback cả đơn
   int soDemGiuDuoc = tonKhoPhongRepository.giuCho(hangPhongId, checkIn, checkOut, 1);
   if (soDemGiuDuoc != nights) {
       throw new CommonException(HttpStatus.CONFLICT, "Hạng phòng vừa hết chỗ cho một hoặc nhiều đêm đã chọn");
   }
   ```
3. `traCho()` khi hủy, no-show, hết hạn giữ chỗ.

#### Chặng M2-3 — Chính sách đặt, cọc, hủy

1. Giới hạn 30 đêm, sức chứa, user `ACTIVE`.
2. Cọc: `estimatedTotal.multiply(depositRate).setScale(2, RoundingMode.HALF_UP)`.
3. `huyDatPhongWithPolicy()`:
   ```java
   // [BR-BIZ-15][BR-BIZ-16] Mốc 48 giờ tính theo giờ Việt Nam (UTC+7) đến 00:00 ngày check-in
   LocalDateTime mocCheckIn = datPhong.getCheckInDate().atStartOfDay();
   boolean hoanToanBo = Duration.between(LocalDateTime.now(clock), mocCheckIn).toHours() > 48;
   datPhong.setRefundAmount(hoanToanBo ? datPhong.getDepositAmount() : BigDecimal.ZERO);
   ```
   > Business_Rules không nói mốc tính là 00:00 hay 14:00 ngày check-in. Tài liệu chọn **00:00** (có lợi cho khách hơn là 14:00). BA cần xác nhận.
4. Job `@Scheduled(fixedDelay = 60_000)` gọi `huyDonQuaHanGiuCho(now - 10 phút)`.

#### Chặng M2-4 — Thanh toán cọc & webhook (ADR-007)

`ThanhToanRepository`, `SePayWebhookController` (`permitAll` riêng đường dẫn này, xác thực chữ ký trong Service). Khớp đơn bằng `bookingCode` trong trường `content` của payload (theo `02_Third_Party_Integrations.md` §1.2).

#### Chặng M2-5 — Check-in đúng quy trình

Kiểm tra theo §6.2; thêm `@Valid` trước `List<GuestDeclarationDto> danhSachKhach` trong `CheckInRequest`; mở `SoKhach`:

```java
// [BR-DATA-06] Mở Master Folio gắn với đơn (UC09 bước 6)
soKhachRepository.save(SoKhach.builder()
        .folioNumber("FO" + datPhong.getBookingCode())
        .datPhong(datPhong)
        .build());          // status mặc định OPEN nhờ @Builder.Default
```

> `folio_number` là `VARCHAR(20)`. `"FO"` + `bookingCode` (tối đa 20) có thể vượt độ dài. Nên sinh mã riêng tối đa 20 ký tự.

Ngay sau khi mở Folio, ghi tiền cọc đã thu thành một dòng `CREDIT` để số dư Folio phản ánh đúng (Screen_Flow BF-02: "Khởi tạo Master Folio phòng, ghi nhận tiền cọc"). M5 dùng dòng này để cấn trừ cọc trên hóa đơn (`BR-BIZ-41`):

```java
// [BR-BIZ-41] Ghi cọc đã thu vào Folio để hóa đơn tổng hợp cấn trừ tự động
giaoDichSoKhachRepository.insertFolioTransaction(soKhach.getId(), "PAYMENT", "CREDIT",
        tongCocDaThu, "Tiền cọc đặt phòng " + datPhong.getBookingCode(),
        "PAYMENT", thanhToanCoc.getId(), ngayLamViec, receptionistId);
```

> `tongCocDaThu` = tổng `thanh_toan.amount` có `payment_scope = DEPOSIT`, `status = SUCCEEDED` của đơn. Không lấy `dat_phong.deposit_amount` (là số **phải** cọc, chưa chắc đã thu).

#### Chặng M2-6 — Check-out có chốt chặn

Đọc `laySoDuFolio()`; khác 0 thì ném `ROOM-013`. Đóng Folio, `DIRTY`, `actual_check_out`.

#### Chặng M2-7 — UC06 tìm phòng trống, UC08 dashboard, UC10 vòng đời phòng

### 11.4. Deployment Checklist

- [ ] Test M2 xanh, đặc biệt TC-UC07-01 chạy 3 lần liên tiếp đều xanh
- [ ] §14.1 truy vấn đối soát tồn kho trả 0 dòng lệch
- [ ] Frontend: nút check-out bị mờ khi còn nợ (Coding Convention §3.3)

---

## 12. Rollback & Incident Runbook

### 12.1. Điều kiện kích hoạt

| Điều kiện | Ngưỡng | Người quyết định |
|---|---|---|
| Không ai đặt được phòng (tồn kho chưa khởi tạo) | Bất kỳ | Tech Lead — chạy `sp_khoi_tao_ton_kho` trước khi rollback |
| Phát hiện double-booking thật | 1 trường hợp | Tech Lead |
| Webhook xác nhận nhầm đơn | 1 trường hợp | Tech Lead |

### 12.2. Rollback Procedure

```bash
git revert <commit-hash>
mysql -u root -p hotel_management < backup_<ngay>.sql
```

### 12.3. Xử lý sự cố double-booking

1. Tìm đơn trùng bằng §14.1.
2. Lễ tân liên hệ khách đặt sau, đề xuất hạng tương đương.
3. Ghi biên bản vào `07_Reports/`.

---

## 13. Kịch bản Kiểm thử Chi tiết

> Chi tiết: [EIS-G2-ROOM-TDD-001](EIS-G2-ROOM-TDD-001_TestSpec_Room-FrontDesk.md). Test Data: `SYNTHETIC`.

```gherkin
Feature: UC07 Chống double-booking
  Scenario: TC-UC07-01 Hai mươi khách tranh phòng cuối cùng
    Given test data classification: SYNTHETIC
    And hạng "DLX" có allotment = 1, sold = 0 cho ngày 2026-10-10
    When 20 khách ACTIVE đồng thời đặt "DLX" 2026-10-10 → 2026-10-11
    Then đúng 1 request trả 201
    And 19 request trả 409 "Hạng phòng vừa hết chỗ..."
    And ton_kho_phong.sold = 1

Feature: UC09 Chốt chặn check-out
  Scenario: TC-UC09-08 Còn nợ Folio
    Given đơn "BK1" CHECKED_IN, Folio OPEN có dòng FNB DEBIT 1.200.000
    When lễ tân check-out "BK1"
    Then trả 409 "Không thể đóng phòng!..."
    And dat_phong.status vẫn CHECKED_IN
    And phong.occupancy_status vẫn OCCUPIED
```

| Nhóm | Số TC | Mã |
|---|---|---|
| UC06 | 5 | TC-UC06-01 … 05 |
| UC07 | 15 | TC-UC07-01 … 15 |
| UC08 | 3 | TC-UC08-01 … 03 |
| UC09 | 17 | TC-UC09-01 … 17 |
| UC10 | 4 | TC-UC10-01 … 04 |

---

## 14. Phương pháp Xác minh

### 14.1. Database Inspection

```sql
-- BR-BIZ-12: đối soát tồn kho với đơn thực tế (kỳ vọng 0 dòng)
SELECT t.hang_phong_id, t.stay_date, t.sold,
       (SELECT COUNT(*) FROM dat_phong dp JOIN chi_tiet_dat_phong ct ON ct.dat_phong_id = dp.id
         WHERE ct.hang_phong_id = t.hang_phong_id
           AND dp.status IN ('PENDING','CONFIRMED','CHECKED_IN')
           AND t.stay_date >= dp.check_in_date AND t.stay_date < dp.check_out_date) AS don_thuc_te
FROM ton_kho_phong t
HAVING t.sold <> don_thuc_te;

-- BR-DATA-06: mọi đơn CHECKED_IN có đúng 1 Folio OPEN (kỳ vọng 0 dòng)
SELECT dp.booking_code FROM dat_phong dp
LEFT JOIN so_khach sk ON sk.dat_phong_id = dp.id AND sk.status = 'OPEN'
WHERE dp.status = 'CHECKED_IN' AND sk.id IS NULL;

-- Một phòng vật lý không có 2 khách đang ở (kỳ vọng 0 dòng)
SELECT phong_id, COUNT(*) FROM chi_tiet_dat_phong
WHERE actual_check_in IS NOT NULL AND actual_check_out IS NULL
GROUP BY phong_id HAVING COUNT(*) > 1;

-- BR-LEGAL-11: check-in không có khai báo (kỳ vọng 0 dòng)
SELECT dp.booking_code FROM dat_phong dp JOIN chi_tiet_dat_phong ct ON ct.dat_phong_id = dp.id
LEFT JOIN khai_bao_luu_tru kb ON kb.chi_tiet_dat_phong_id = ct.id
WHERE dp.status IN ('CHECKED_IN','CHECKED_OUT') AND kb.id IS NULL;
```

### 14.2. Log Verification

Log không chứa số CCCD (xem CORE §14.2).

---

## 15. Mẫu thử thực tế (API Verification Samples)

```bash
# UC06 tìm phòng trống
curl "http://localhost:8080/api/hang-phong/con-trong?checkIn=2026-10-10&checkOut=2026-10-12&nguoiLon=2&treEm=0"

# UC07 đặt phòng
curl -i -X POST http://localhost:8080/api/dat-phong -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"hangPhongId":"<id>","contactName":"Khách Test","contactPhone":"0900000001",
       "checkInDate":"2026-10-10","checkOutDate":"2026-10-12","numAdults":2,"numChildren":0,"consentAccepted":true}'

# Thử xác nhận cọc không đăng nhập (sau Chặng M2-1) → 401
curl -i -X POST http://localhost:8080/api/dat-phong/<id>/thanh-toan-coc

# UC09 check-out khi còn nợ → 409
curl -i -X POST http://localhost:8080/api/dat-phong/admin/<id>/check-out -H "Authorization: Bearer <token-le-tan>"
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint | Anonymous | GUEST | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
|---|---|---|---|---|---|---|---|
| `GET /api/hang-phong/con-trong` | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `POST /api/dat-phong` | ❌ (L6) | ✅ ACTIVE | ✅ (walk-in) | ❌ | ❌ | ✅ | ✅ |
| `POST /api/dat-phong/{id}/thanh-toan-coc` | ❌ | ✅ Own | ❌ | ❌ | ❌ | ❌ | ❌ |
| `POST /api/webhooks/sepay` | ✅ chữ ký hợp lệ | — | — | — | — | — | — |
| `GET /api/dat-phong/{id}` | ❌ | ✅ Own | ✅ All | ❌ | ❌ | ✅ All | ✅ All |
| `PUT /api/dat-phong/{id}/cancel` | ❌ | ✅ Own | ✅ All | ❌ | ❌ | ✅ All | ✅ All |
| `POST /api/dat-phong/{id}/check-out-guest` | ❌ | ✅ Own | ❌ | ❌ | ❌ | ❌ | ❌ |
| `/api/dat-phong/admin/**` | ❌ | ❌ | ✅ | ❌ | ❌ | ✅ | ✅ |
| `PATCH /api/phong/{id}/trang-thai` | ❌ | ❌ | ✅ | ❌ | ❌ | ✅ | ✅ |
| `POST/PUT/DELETE /api/phong/**` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

> Số CCCD trong mọi response: **dạng che** cho tất cả vai trò (L7).

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| # | Constraint | Source | Last Verified |
|---|---|---|---|
| C1 | Giữ chỗ bằng `TonKhoPhongRepository.giuCho()` trong cùng transaction; so số dòng với số đêm. KHÔNG `CALL sp_giu_cho_phong` | BR-BIZ-12, ADR-005, L9 | 2026-09-30 |
| C2 | Đơn chỉ sang `CONFIRMED` qua webhook hợp lệ hoặc lễ tân xác nhận. Endpoint của khách chỉ tạo `thanh_toan` INITIATED | ADR-007 | 2026-09-30 |
| C3 | Check-out đọc `v_so_du_folio.balance`; khác 0 → `CommonException(CONFLICT, ...)` | BR-BIZ-19 | 2026-09-30 |
| C4 | Check-in: đơn `CONFIRMED`; phòng `VACANT` + `CLEAN/INSPECTED` + `IN_SERVICE`; ≥ 1 khai báo đủ 6 trường; CCCD qua `EncryptionService`; mở `SoKhach` | BR-LEGAL-11, BR-BIZ-21, BR-LEGAL-01, UC09 bước 6 | 2026-09-30 |
| C5 | Thao tác của khách truyền `username` từ `Authentication`; so với `datPhong.nguoiDung.email` | BR-LEGAL-06 | 2026-09-30 |
| C6 | Trạng thái đơn và phòng dùng enum hiện có (`BookingStatus`, `OccupancyStatus`, `HousekeepingStatus`, `ServiceStatus`). Không tạo enum `VACANT_CLEAN` | L3, L4 | 2026-09-30 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M2 ROOM]
Theo EIS-G2-ROOM-IMP-001, ADR-001, ADR-005, ADR-007:

1. Chống double-booking: tonKhoPhongRepository.giuCho(hangPhongId, checkIn, checkOut, 1) trong @Transactional
   của taoDatPhong(); kết quả != số đêm -> throw new CommonException(HttpStatus.CONFLICT, "Hạng phòng vừa hết chỗ...").
   KHÔNG gọi stored procedure sp_giu_cho_phong (nó tự COMMIT).
2. Không đổi status sang CONFIRMED trong endpoint của khách. Chỉ webhook đã xác thực chữ ký hoặc lễ tân.
3. Check-out: soKhachRepository.laySoDuFolio(datPhongId); khác 0 -> 409 kèm số tiền còn nợ.
4. Check-in: kiểm CONFIRMED, chiTiet thuộc đơn, phòng sẵn sàng, danh sách khách >= 1; mã hóa CCCD qua EncryptionService;
   tạo SoKhach status OPEN; set actualCheckIn, checkedInBy.
5. Hủy đơn: hoàn 100% cọc nếu còn > 48 giờ đến 00:00 ngày check-in (giờ VN), ngược lại 0; trả tồn kho.
6. Username lấy từ Authentication, không từ body. Staff kiểm bằng vai trò trong SecurityContext.
7. Gắn "@trace UCxx | BR-xxx | TC-UCxx-yy" và "// [BR-xxx] lý do".

[CONTEXT BLOCK]
- Bounded Context: Reservation, Front Office, Housekeeping
- Data Classification: Sensitive-PII + Financial
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16 | State machine: §6.4

[TASK BLOCK]
Implement {Chặng M2-x}. Tests phải cover TC tương ứng trong EIS-G2-ROOM-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [x] Traceable về ADR/BR · [x] Không generic · [x] ≥ 3 constraint · [x] Tham chiếu §8, §16

### 17.4. Anti-Pattern Detection

| AP-ID | Anti-Pattern | Dấu hiệu | Hành động |
|---|---|---|---|
| AP-AI-001 | Unconstrained Gen | `CALL sp_giu_cho_phong` trong Service | Reject — vi phạm C1 |
| AP-AI-003 | Implicit Decision | Tự dùng `@Version` optimistic lock | Reject — trái ADR-005 |
| AP-AI-005 | Hallucinated Contract | Dùng enum `RoomStatus.VACANT_CLEAN` | Reject — không tồn tại (C6) |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
