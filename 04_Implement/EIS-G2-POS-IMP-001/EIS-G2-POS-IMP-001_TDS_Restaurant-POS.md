# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0

# Đặc tả Kỹ thuật — Module 3: Nhà hàng, Room Service, Bếp KOT & Charge to Room

| Field                             | Value                                                                                                                                                                                                     |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Document ID**             | `EIS-G2-POS-IMP-001`                                                                                                                                                                                    |
| **Version**                 | `1.0`                                                                                                                                                                                                   |
| **Date**                    | `2026-09-30`                                                                                                                                                                                            |
| **Status**                  | `Draft`                                                                                                                                                                                                 |
| **Document Owner**          | `[Thành viên phụ trách Module 3]`                                                                                                                                                                   |
| **Author**                  | `[Tên] — Backend Developer`                                                                                                                                                                           |
| **Reviewed by**             | `[Tech Lead]`                                                                                                                                                                                           |
| **DPO Sign-off**            | `[ ] Not required` *(module không xử lý CCCD; chỉ tên, SĐT liên hệ đặt bàn)*                                                                                                               |
| **Approved by**             | `[Giảng viên hướng dẫn]`                                                                                                                                                                           |
| **Last Review**             | `2026-09-30`                                                                                                                                                                                            |
| **Based on EDS**            | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md)                                                                                                                                               |
| **Tuân thủ**              | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-POS-TDD-001](EIS-G2-POS-TDD-001_TestSpec_Restaurant-POS.md)                                                                                                                                        |

---

## CHANGELOG

| Ngày      | Người thực hiện | Nội dung thay đổi                                          |
| ---------- | ------------------- | ------------------------------------------------------------- |
| 2026-09-30 | [Tên — Backend]   | Tạo tài liệu, đối chiếu UC11–UC14 với code hiện tại |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code) · 1. [Tổng quan](#1-tổng-quan-module) · 2. [Truy vết](#2-ma-trận-truy-vết-traceability-matrix) · 3. [ADR](#3-architecture-decision-records-adr) · 4. [NFR](#4-non-functional-requirements--sla) · 5. [Static](#5-static-modeling-mô-hình-tĩnh) · 6. [Dynamic](#6-dynamic-modeling-mô-hình-động) · 7. [Events](#7-domain-event-catalog) · 8. [Interface](#8-interface-specification-đặc-tả-giao-diện) · 9. [API](#9-api-specification) · 10. [Mã lỗi](#10-bảng-mã-lỗi-error-codes) · 11. [Triển khai](#11-quy-trình-triển-khai-step-by-step) · 12. [Rollback](#12-rollback--incident-runbook) · 13. [Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết) · 14. [Xác minh](#14-phương-pháp-xác-minh) · 15. [Mẫu API](#15-mẫu-thử-thực-tế-api-verification-samples) · 16. [Phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix) · 17. [AI Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 3 là **nhà hàng và bếp**: khách đang ở gọi món về phòng, khách đặt bàn, bếp nhận phiếu món (KOT) theo thời gian thực, và tiền ăn được "ghi nợ vào phòng" để trả một lần khi check-out.

**Module này được code tốt nhất trong dự án.** Luồng trạng thái phiếu bếp đã đúng một chiều, bếp nhận thông báo tức thì qua SSE, món hết hàng tự ẩn, room service chỉ cho khách đang ở.

| Use Case                  | Đã có                         | Còn thiếu quan trọng nhất                                                                                                              |
| ------------------------- | -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| UC11 Gọi món về phòng | Gần đủ                        | Chưa có hạn mức ghi nợ 5.000.000 ₫                                                                                                   |
| UC12 Đặt bàn           | Kiểm tra khung giờ chồng lấn | Cho đặt bàn**trong quá khứ**; vẫn có kẽ hở khi hai người đặt cùng lúc; khách chưa đăng nhập không đặt được |
| UC13 Bếp KOT             | Đủ, luồng trạng thái đúng | Khách chưa tự hủy được món trước khi bếp nấu                                                                                   |
| UC14 Ghi nợ vào phòng  | Code đúng, chống ghi trùng   | **Luôn thất bại trên dữ liệu mới** vì Module 2 không mở Folio khi check-in                                                 |

---

## 1. Tổng quan Module

| Field                           | Value                                                                               |
| ------------------------------- | ----------------------------------------------------------------------------------- |
| **Module Name**           | `M3 — Restaurant POS & Room Service`                                             |
| **Bounded Context**       | `Food & Beverage`, `Kitchen Display`, `Folio Posting (F&B)`                   |
| **Data Classification**   | `Internal` + `PII nhẹ` (tên, SĐT đặt bàn) + `Financial` (ghi nợ Folio) |
| **Compliance Scope**      | TCVN 4391:2015 (Room Service 24/7) · Luật Kế toán (Folio append-only)           |
| **Upstream Dependencies** | M2: booking`CHECKED_IN` và Folio `OPEN` · M1: catalog món ăn · CORE        |
| **Downstream Consumers**  | M5: dòng`FNB` trong `giao_dich_so_khach` → hóa đơn, doanh thu USALI F&B    |

### 1.1. Use Case trong phạm vi

| UC   | Tên                    | Actor chính               | Priority |
| ---- | ----------------------- | -------------------------- | -------- |
| UC11 | Đặt món Room Service | Customer (CHECKED_IN)      | 🟠       |
| UC12 | Đặt bàn nhà hàng   | Customer, Guest, F&B Staff | 🟡       |
| UC13 | Quản lý KOT           | F&B Staff                  | 🔴       |
| UC14 | Charge to Room Folio    | F&B Staff                  | 🔴       |

### 1.2. Thành phần code hiện có

| Tầng          | File                                                                                                                                                                                                                | Ghi chú                                                                                                                                                                                                                                                                                   |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Controller     | `DonMonController` — `/api/don-mon`, `/kitchen`, `/kitchen/stream`, `/{id}/status`, `/{id}/charge-to-room`                                                                                             | Trả`ResponseEntity.status(response.getCode())` — **đúng chuẩn**                                                                                                                                                                                                               |
| Controller     | `DatBanController` — `/api/dat-ban/**`                                                                                                                                                                         | Đúng chuẩn HTTP status                                                                                                                                                                                                                                                                  |
| Controller     | `BanAnController`, `MonAnController`                                                                                                                                                                            | Chỉ đọc                                                                                                                                                                                                                                                                                 |
| Service        | `DonMonServiceImpl` (bảng `ALLOWED_TRANSITIONS`), `DatBanServiceImpl`, `BanAnServiceImpl`, `MonAnServiceImpl`, `KotRealtimeServiceImpl` (SSE)                                                          |                                                                                                                                                                                                                                                                                            |
| Repository     | `DonMonRepository`, `DatBanRepository` (`findOccupiedTableIds` kiểm chồng giờ), `MonAnRepository`, `BanAnRepository`, `SoKhachRepository`, `GiaoDichSoKhachRepository.insertFolioTransaction(...)` |                                                                                                                                                                                                                                                                                            |
| DB             | `don_mon`, `chi_tiet_don_mon` (`line_total` GENERATED), `lich_su_trang_thai_don`, `dat_ban` (`active_slot` GENERATED + UNIQUE), `ban_an`, `mon_an`, `nhom_mon_an`                                 |                                                                                                                                                                                                                                                                                            |
| DB ràng buộc | `ck_dm_charge_to_room`: `charge_to_room = 0 OR dat_phong_id IS NOT NULL`                                                                                                                                        |                                                                                                                                                                                                                                                                                            |
| DB chưa dùng | `sp_post_don_mon_vao_folio` — Java viết lại bằng `insertFolioTransaction`                                                                                                                                   |                                                                                                                                                                                                                                                                                            |
| Frontend       | `restaurantService.ts`; trang `RestaurantMenuPage.tsx`, `RestaurantReservationPage.tsx`, `admin/KitchenDashboard.tsx`, `admin/RestaurantBillingPage.tsx`                                                  | `restaurantService.ts` dùng `request()` chung cho REST. Riêng luồng SSE dùng `fetch` và tự đọc token từ `localStorage` (dòng 144) vì axios không đọc stream. Đây là ngoại lệ hợp lý, nhưng phải sửa theo khi ADR-006 bỏ lưu token trong `localStorage` |

---

## 2. Ma trận Truy vết (Traceability Matrix)

### 2.1. UC11 — Room Service

| Requirement ID      | Mô tả                                                   | Thành phần Code                                    | Hiện trạng                                            | Gap | TC         |
| ------------------- | --------------------------------------------------------- | ---------------------------------------------------- | ------------------------------------------------------- | --- | ---------- |
| **BR-BIZ-23** | Chỉ khách`CHECKED_IN` gọi room service, kiểm ở API | `DonMonServiceImpl.resolveCheckedInBooking()`      | ✅ Truy vấn theo cả`status` và `nguoiDungId`     | —  | TC-UC11-01 |
| BR-BIZ-24           | Room service 24/7                                         | `placeOrder()` không giới hạn giờ              | ✅                                                      | —  | TC-UC11-02 |
| BR-BIZ-28           | KOT ≥ 1 món                                             | `validateBaseRequest()`                            | ✅                                                      | —  | TC-UC11-03 |
| BR-BIZ-30           | Món`SOLD_OUT` tự ẩn                                  | `MonAnRepository.findByIsAvailableTrue...`         | ✅ Dùng`is_available = 0` thay cho `SOLD_OUT` (L3) | —  | TC-UC11-04 |
| BR-TECH-04          | Bếp nhận KOT < 3 giây                                  | `KotRealtimeService.publishOrderCreated()` qua SSE | ✅ Gửi ngay trong request                              | —  | TC-UC11-05 |
| —                  | Món không khả dụng bị từ chối lúc đặt           | `placeOrder()`                                     | ✅                                                      | —  | TC-UC11-06 |
| BR-LEGAL-06         | Không gọi món vào phòng của người khác           | `findModule3BookingByIdAndStatusAndUser`           | ✅                                                      | —  | TC-UC11-07 |
| UC11 bước 8       | Hiển thị thời gian dự kiến phục vụ                 | `mon_an.prep_minutes`                              | ❌ Response chưa có                                   | G1  | TC-UC11-08 |

### 2.2. UC12 — Đặt bàn

| Requirement ID      | Mô tả                                  | Thành phần Code                                                | Hiện trạng                                                                                                          | Gap | TC                     |
| ------------------- | ---------------------------------------- | ---------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- | --- | ---------------------- |
| **BR-BIZ-26** | Không double-booking bàn               | `BanAnService.isTableAvailable()` + UNIQUE `uq_dat_ban_slot` | 🟡 Kiểm chồng giờ ở tầng ứng dụng nhưng**không khóa**; UNIQUE chỉ chặn trùng đúng `slot_start` | G2  | TC-UC12-01, TC-UC12-04 |
| BR-DATA-05          | UUID                                     | `BaseEntity`                                                   | ✅                                                                                                                    | —  | TC-UC12-02             |
| UC12 BR12-1         | Không đặt bàn cho quá khứ          | `validateRequest()`                                            | ❌ Không kiểm tra                                                                                                   | G3  | TC-UC12-03             |
| BR-LEGAL-06         | Chỉ chủ đơn hủy được             | `cancelReservation()`                                          | 🟡 Đơn của khách không đăng nhập (`nguoiDung = null`) **ai cũng hủy được**                       | G4  | TC-UC12-05             |
| UC12 Actor          | Guest (chưa đăng nhập) đặt được | `SecurityConfig`                                               | ❌`POST /api/dat-ban` chưa `permitAll` (L4)                                                                      | G5  | TC-UC12-06             |
| CORE §10           | Trùng UNIQUE trả 409, không 500       | `GlobalExceptionHandler`                                       | ❌                                                                                                                    | —  | TC-CORE-03             |

### 2.3. UC13 — KOT

| Requirement ID | Mô tả                                       | Thành phần Code                                 | Hiện trạng                                                  | Gap | TC         |
| -------------- | --------------------------------------------- | ------------------------------------------------- | ------------------------------------------------------------- | --- | ---------- |
| BR-BIZ-25      | KOT một chiều, không quay lại             | `ALLOWED_TRANSITIONS`                           | ✅`PENDING → PREPARING/CANCELLED`, `PREPARING → SERVED` | —  | TC-UC13-01 |
| BR-BIZ-28      | ≥ 1 món cả FE và BE                       | `validateBaseRequest()`; `validations/` ở FE | ✅ BE                                                         | —  | TC-UC13-02 |
| BR-BIZ-29      | Ghi mốc thời gian mỗi chuyển trạng thái | `lich_su_trang_thai_don` + `served_at`        | ✅ Lịch sử lưu`changed_at` cho mọi chuyển tiếp (L5)   | —  | TC-UC13-03 |
| BR-TECH-04     | Cập nhật realtime                           | `publishOrderUpdated()`                         | ✅                                                            | —  | TC-UC13-04 |
| UC13 KOT Flow  | Khách hủy được khi còn`PENDING`       | Endpoint cho khách*(MỚI)*                       | ❌ Chỉ staff đổi trạng thái                              | G6  | TC-UC13-05 |
| BR-BIZ-25      | KOT`SERVED` chỉ Admin void kèm lý do     | `voidDonMon()` *(MỚI)*                       | ❌                                                            | G7  | TC-UC13-06 |

### 2.4. UC14 — Charge to Room

| Requirement ID      | Mô tả                                                             | Thành phần Code                                  | Hiện trạng                                                               | Gap | TC         |
| ------------------- | ------------------------------------------------------------------- | -------------------------------------------------- | -------------------------------------------------------------------------- | --- | ---------- |
| **BR-BIZ-27** | Chỉ booking`CHECKED_IN` được ghi nợ                          | `chargeToRoom()`                                 | ✅                                                                         | —  | TC-UC14-01 |
| BR-BIZ-27 (RTM)     | Hạn mức ghi nợ mặc định 5.000.000 ₫                          | `chargeToRoom()` + cấu hình                    | ❌                                                                         | G8  | TC-UC14-07 |
| BR-DATA-06          | Mọi dòng Folio gắn booking hợp lệ                              | FK`so_khach_id` → `so_khach.dat_phong_id`     | ✅                                                                         | —  | TC-UC14-02 |
| BR-DATA-02          | DECIMAL(15,2)                                                       | `total_amount`, `amount`                       | ✅                                                                         | —  | TC-UC14-03 |
| UC14                | Không ghi nợ 2 lần cùng một đơn                              | `existsBySourceRefTypeAndSourceRefId`            | ✅                                                                         | —  | TC-UC14-04 |
| UC09 bước 6       | Folio phải đang mở                                               | Phụ thuộc M2 G21                                 | ❌**Chặn toàn bộ UC14 trên dữ liệu mới**                      | G9  | TC-UC14-05 |
| BR-BIZ-27           | Khách đang ở ăn tại nhà hàng (DINE_IN) cũng được ghi nợ | `chargeToRoom()`                                 | ❌ Chỉ chấp nhận`ROOM_SERVICE` (L6)                                   | G10 | TC-UC14-06 |
| UC14 bước 1       | Quyết định ghi nợ**sau** khi phục vụ                    | `chargeToRoom()`                                 | ❌ Chỉ ghi được nếu đã chọn`chargeToRoom = true` lúc đặt (L7) | G11 | TC-UC14-08 |
| M5 Night Audit      | `business_date` theo ngày làm việc đang mở                   | `insertFolioTransaction(..., businessDate, ...)` | 🟡 Dùng`LocalDate.now()`                                                | G12 | TC-UC14-09 |
| Screen_Flow#25      | Thanh toán trực tiếp tại bàn (không ghi nợ)                  | `thanh_toan` scope `FNB_DIRECT`                | ❌ Không có API                                                          | G13 | TC-UC14-10 |

### 2.5. Logic Issues

| #  | Nguồn A                                                                 | Nguồn B                                                                       | Quyết định                                                                                                                                                         |
| -- | ------------------------------------------------------------------------ | ------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| L1 | UC13:`PENDING → COOKING → DELIVERED`                                 | Schema, enum`OrderStatus`: `PENDING → PREPARING → SERVED`, `CANCELLED` | Dùng enum thật. Giao diện hiển thị "Chờ nấu / Đang nấu / Đã phục vụ"                                                                                     |
| L2 | RTM TC-UC13-01:`RECEIVED → PREPARING → READY → DELIVERED → BILLED` | Như trên                                                                     | Như trên.`BILLED` thể hiện bằng việc có dòng Folio (`folioCharged = true`)                                                                                |
| L3 | UC04, BR-BIZ-30: trạng thái`AVAILABLE/SOLD_OUT/HIDDEN`               | `mon_an.is_available`; nhóm món `is_active`                              | `SOLD_OUT` = `is_available = 0`. `HIDDEN` = nhóm `is_active = 0`                                                                                             |
| L4 | UC12 Actor: Guest đặt bàn không cần đăng nhập                    | `SecurityConfig` bắt đăng nhập                                           | Theo UC12: mở`permitAll` cho `POST /api/dat-ban`. Đơn của khách vãng lai **chỉ hủy được qua nhân viên** hoặc bằng mã tra cứu gửi SMS (G4) |
| L5 | BR-BIZ-29: cột`cooking_started_at`, `delivered_at`                  | Schema dùng bảng`lich_su_trang_thai_don`                                   | Chấp nhận thiết kế schema, lấy mốc từ lịch sử                                                                                                                |
| L6 | Code: chỉ`ROOM_SERVICE` ghi nợ                                       | BR-BIZ-27: chỉ loại trừ khách**không ở phòng**                    | Cho phép`DINE_IN` ghi nợ khi nhân viên gắn đơn với booking `CHECKED_IN`                                                                                   |
| L7 | Code: cờ`chargeToRoom` chọn lúc đặt                               | UC14 bước 1: khách yêu cầu sau khi được phục vụ                      | Endpoint charge-to-room tự đặt cờ nếu đơn gắn được với booking`CHECKED_IN`; ràng buộc `ck_dm_charge_to_room` vẫn thỏa                             |
| L8 | UC09, RTM: hạn mức 5.000.000 ₫                                        | Business_Rules BR-BIZ-27 không nêu                                           | Hiện thực dạng cấu hình`app.folio.credit-limit: 5000000`. BA xác nhận con số                                                                                |

---

## 3. Architecture Decision Records (ADR)

| ADR                   | Áp dụng                                                                                                             |
| --------------------- | --------------------------------------------------------------------------------------------------------------------- |
| ADR-001               | Toàn bộ. Module đã tuân thủ tốt: Controller mỏng, BR trong Service                                            |
| ADR-003 (chưa viết) | M3 đang dùng`BaseResponse` + `ResponseEntity.status(code)` — **đề xuất làm mẫu chuẩn cho ADR-003** |

### ADR-008 — Khóa hàng `ban_an` khi đặt bàn

| Field            | Value          |
| ---------------- | -------------- |
| **Status** | `Proposed`   |
| **Date**   | `2026-09-30` |

#### Bối cảnh

`createReservation()` đọc danh sách bàn bận rồi mới INSERT. Hai request đồng thời cho cùng bàn, giờ chồng nhau nhưng `slot_start` khác nhau (ví dụ 18:00–20:00 và 18:30–20:30) đều qua được bước đọc. UNIQUE `uq_dat_ban_slot` không chặn vì `slot_start` khác.

#### Các phương án

| Phương án                                                             | Ưu                                                 | Nhược                                         |
| ------------------------------------------------------------------------ | --------------------------------------------------- | ----------------------------------------------- |
| A.`SELECT ... FOR UPDATE` trên dòng `ban_an` trước khi kiểm tra | Tuần tự hóa theo từng bàn; không đổi schema | Giữ khóa trong transaction đặt bàn (ngắn) |
| B. Chia khung giờ cố định 30 phút, UNIQUE theo từng ô             | Chặn ở DB                                         | Đổi schema lớn; UI phải đổi               |

#### Quyết định

Chọn **A**. Thêm `BanAnRepository.findByIdForUpdate(id)` với `@Lock(LockModeType.PESSIMISTIC_WRITE)`, cùng cách `LichKhoiHanhTourRepository.findByIdForUpdate` đang dùng ở M4.

---

## 4. Non-Functional Requirements & SLA

| Category     | Requirement                                             | Target                               | Measurement                                                                 | Basis           |
| ------------ | ------------------------------------------------------- | ------------------------------------ | --------------------------------------------------------------------------- | --------------- |
| Latency      | KOT mới xuất hiện trên màn hình bếp              | `< 3 giây`                        | Ghi thời điểm`publishOrderCreated` và thời điểm client nhận event | BR-TECH-04      |
| Availability | Kênh SSE                                               | 99.5%                                | Log số lần`SseEmitter` lỗi                                             | BR-TECH-04      |
| Concurrency  | 10 request đặt cùng bàn, giờ chồng nhau           | Đúng 1 thành công                | TC-UC12-04                                                                  | BR-BIZ-26       |
| Integrity    | Folio append-only                                       | Trigger`trg_gdsk_no_update/delete` | TC-UC14-04                                                                  | Luật Kế toán |
| Credit       | Tổng ghi nợ F&B + Tour chưa thanh toán ≤ hạn mức | 5.000.000 ₫ (cấu hình)            | TC-UC14-07                                                                  | BR-BIZ-27, L8   |

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram

```plantuml
@startuml M3_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA

class DonMon <<Entity>> {
  orderCode: String
  orderType: OrderType
  status: OrderStatus
  chargeToRoom: Boolean
  totalAmount: BigDecimal
  orderedAt: LocalDateTime
  servedAt: LocalDateTime
}

class ChiTietDonMon <<Entity>> {
  quantity: Integer
  unitPrice: BigDecimal
  note: String
}

class LichSuTrangThaiDon <<Entity>> {
  fromStatus: OrderStatus
  toStatus: OrderStatus
  changedAt: LocalDateTime
}

class DatBan <<Entity>> {
  reservationDate: LocalDate
  slotStart: LocalTime
  slotEnd: LocalTime
  partySize: Integer
  status: TableReservationStatus
}

class BanAn <<Entity>> {
  tableNumber: String
  capacity: Integer
  zone: String
  isActive: Boolean
}

class MonAn <<Entity>> {
  price: BigDecimal
  prepMinutes: Integer
  isAvailable: Boolean
}

class DatPhong <<Entity>>

class GiaoDichSoKhach <<Entity, @Immutable>>

interface DonMonService {
  placeOrder(DonMonRequest, String nguoiDungId, boolean staffOrder)
  getKitchenOrders(OrderStatus)
  updateStatus(String id, OrderStatus, String nguoiDungId)
  chargeToRoom(String id, String nguoiDungId)
  huyDonCuaKhach(String id, String nguoiDungId)
  voidDonMon(String id, String lyDo, String adminId)
}

interface KotRealtimeService {
  subscribe()
  publishOrderCreated()
  publishOrderUpdated()
}

DonMon "1" *-- "1..*" ChiTietDonMon
ChiTietDonMon "*" --> "1" MonAn
DonMon "1" *-- "*" LichSuTrangThaiDon
DonMon "*" --> "0..1" DatPhong
DonMon "*" --> "0..1" BanAn
DatBan "*" --> "1" BanAn
DonMonService ..> KotRealtimeService
DonMonService ..> GiaoDichSoKhach : insertFolioTransaction
@enduml
```

### 5.2. Data Structure

Bảng hiện có: `nhom_mon_an` (339), `mon_an` (348), `ban_an` (368), `dat_ban` (384), `don_mon` (419), `chi_tiet_don_mon` (450), `lich_su_trang_thai_don` (466), `giao_dich_so_khach` (654).

**Không cần thay đổi schema.** Mọi gap của M3 xử lý ở tầng Service.

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence — UC11 + UC13 + UC14 (Happy Path đích)

```plantuml
@startuml M3_Flow
actor "Khách phòng 302" as G
actor "Bếp" as K
participant DonMonServiceImpl as S
participant KotRealtimeService as RT
database MySQL as DB

G -> S : placeOrder(ROOM_SERVICE, items)
S -> DB : booking CHECKED_IN của chính khách? (BR-BIZ-23)
S -> DB : món is_available? (BR-BIZ-30)
S -> DB : INSERT don_mon PENDING + chi_tiet
S -> RT : publishOrderCreated  (< 3s, BR-TECH-04)
RT --> K : SSE event
K -> S : updateStatus(PREPARING)
S -> DB : lich_su_trang_thai_don (PENDING→PREPARING)
K -> S : updateStatus(SERVED)
S -> DB : served_at, lịch sử
K -> S : chargeToRoom(id)
S -> DB : booking CHECKED_IN? (BR-BIZ-27)
S -> DB : đã ghi nợ đơn này chưa?
S -> DB : Folio OPEN? tổng nợ + đơn này <= hạn mức? (L8)
S -> DB : INSERT giao_dich_so_khach (FNB, DEBIT, business_date = ngày làm việc OPEN)
@enduml
```

### 6.2. Sequence — Error Path: Folio chưa mở

```plantuml
@startuml M3_Error
participant DonMonServiceImpl as S
database MySQL as DB
S -> DB : soKhachRepository.findByDatPhong_IdAndStatus(id, OPEN)
DB --> S : empty
S --> "Bếp" : 400 "Không tìm thấy hóa đơn lưu trú đang mở cho khách"
note right : Hiện luôn xảy ra với booking check-in mới\nvì M2 chưa tạo so_khach (M2-G21)
@enduml
```

### 6.3. State Machine

**KOT (`don_mon.status`)** — đã đúng trong code:

```plantuml
@startuml OrderStatus
[*] --> PENDING
PENDING --> PREPARING : Bếp bắt đầu nấu
PENDING --> CANCELLED : Khách hủy (MỚI) / Bếp từ chối
PREPARING --> SERVED : Phục vụ xong
SERVED --> [*]
CANCELLED --> [*]
note right of SERVED : Chỉ Admin void kèm lý do (MỚI).\nVoid = ghi dòng đối ứng Folio nếu đã ghi nợ, không sửa đơn
@enduml
```

**Đặt bàn (`dat_ban.status`)** — đã có trong `DatBanServiceImpl`:

```plantuml
@startuml TableReservation
[*] --> CONFIRMED
CONFIRMED --> SEATED : Khách đến
CONFIRMED --> CANCELLED : Khách/nhân viên hủy
CONFIRMED --> NO_SHOW : Quá giờ + thời gian ân hạn
SEATED --> COMPLETED
@enduml
```

> **⚠️ Invariant:**
>
> - Một `don_mon` có tối đa **một** dòng `giao_dich_so_khach` loại `FOOD_ORDER` không bị đối ứng.
> - `charge_to_room = 1` thì `dat_phong_id` khác NULL (`ck_dm_charge_to_room`).
> - Hai `dat_ban` đang hiệu lực của cùng một bàn không có khung giờ chồng nhau.

---

## 7. Domain Event Catalog

### 7.1. Events Published

| Event Name             | Trigger               | Publisher             | Subscriber                           | Cơ chế                         | Async? |
| ---------------------- | --------------------- | --------------------- | ------------------------------------ | -------------------------------- | ------ |
| `OrderCreated`       | `placeOrder`        | `DonMonServiceImpl` | Màn hình bếp                      | SSE`KotRealtimeService`        | Yes    |
| `OrderStatusChanged` | `updateStatus`      | `DonMonServiceImpl` | Màn hình bếp, phục vụ           | SSE                              | Yes    |
| `FnbChargedToRoom`   | `chargeToRoom`      | `DonMonServiceImpl` | M5 hóa đơn, Night Audit           | Dòng`giao_dich_so_khach`      | No     |
| `TableReserved`      | `createReservation` | `DatBanServiceImpl` | Email/SMS xác nhận (UC12 bước 6) | `nhat_ky_thong_bao` *(MỚI)* | Yes    |

### 7.2. Events Consumed

| Event Name           | Source | Handler          | Action                                            |
| -------------------- | ------ | ---------------- | ------------------------------------------------- |
| `GuestCheckedIn`   | M2     | `chargeToRoom` | Cần Folio`OPEN`                                |
| `NightAuditClosed` | M5     | `chargeToRoom` | Dùng ngày làm việc mới làm`business_date` |

---

## 8. Interface Specification (Đặc tả Giao diện)

### 8.1. `DonMonService`

```java
// service/DonMonService.java
// @version 1.1
/** @trace UC11, UC13, UC14 | EIS-G2-POS-IMP-001 */
public interface DonMonService {
    /** @trace UC11 | BR-BIZ-23, BR-BIZ-28, BR-BIZ-30, BR-TECH-04 | TC-UC11-01..07 */
    BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId, boolean staffOrder); // hiện có

    BaseResponse<List<DonMonResponse>> getKitchenOrders(OrderStatus status);                               // hiện có

    /** @trace UC13 | BR-BIZ-25, BR-BIZ-29 | TC-UC13-01, 03 */
    BaseResponse<DonMonResponse> updateStatus(String id, OrderStatus targetStatus, String nguoiDungId);     // hiện có

    /** @trace UC14 | BR-BIZ-27, BR-DATA-06 | TC-UC14-01..09
     *  ĐỔI nội dung: chấp nhận DINE_IN gắn booking (L6), tự đặt cờ chargeToRoom (L7), kiểm hạn mức (L8) */
    BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId);                               // hiện có

    /** @trace UC13 | TC-UC13-05 — khách hủy đơn của mình khi còn PENDING */
    BaseResponse<DonMonResponse> huyDonCuaKhach(String id, String nguoiDungId);                             // MỚI

    /** @trace UC13 | BR-BIZ-25 | TC-UC13-06 — chỉ ADMIN; ghi đối ứng Folio nếu đã ghi nợ */
    BaseResponse<DonMonResponse> voidDonMon(String id, String lyDo, String adminId);                         // MỚI
}
```

### 8.2. `DatBanService` — thay đổi nội dung

```java
/** @trace UC12 | BR-BIZ-26, BR12-1 | TC-UC12-01, 03, 04 — khóa ban_an (ADR-008), chặn quá khứ */
BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId);   // hiện có

/** @trace UC12 | BR-LEGAL-06 | TC-UC12-05 — đơn không có chủ chỉ nhân viên hủy được */
BaseResponse<DatBanResponse> cancelReservation(String id, String nguoiDungId);               // hiện có
```

### 8.3. Repository — bổ sung

```java
// BanAnRepository — MỚI (ADR-008)
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT b FROM BanAn b WHERE b.id = :id")
Optional<BanAn> findByIdForUpdate(@Param("id") String id);

// GiaoDichSoKhachRepository — MỚI: tổng nợ chưa thanh toán của Folio để kiểm hạn mức
@Query(value = "SELECT balance FROM v_so_du_folio WHERE so_khach_id = :soKhachId", nativeQuery = true)
BigDecimal laySoDuTheoFolio(@Param("soKhachId") String soKhachId);
```

---

## 9. API Specification

### 9.1. Endpoints Table

| Method    | Path                                                        | Auth              | Roles                           | Idempotent?               | Trạng thái                                 |
| --------- | ----------------------------------------------------------- | ----------------- | ------------------------------- | ------------------------- | -------------------------------------------- |
| `GET`   | `/api/mon-an`, `/api/mon-an/nhom`, `/api/mon-an/{id}` | Public            | —                              | Yes                       | Hiện có                                    |
| `GET`   | `/api/ban-an`, `/api/ban-an/kha-dung`                   | JWT*(hiện tại)* | any                             | Yes                       | Hiện có — đề xuất`permitAll` theo L4 |
| `POST`  | `/api/don-mon`                                            | JWT               | GUEST (CHECKED_IN) / FNB_STAFF+ | No                        | Hiện có                                    |
| `PATCH` | `/api/don-mon/{id}/huy`                                   | JWT               | Chủ đơn                      | Yes                       | MỚI                                         |
| `GET`   | `/api/don-mon/kitchen`, `/kitchen/stream`               | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Hiện có                                    |
| `PATCH` | `/api/don-mon/{id}/status`                                | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |
| `POST`  | `/api/don-mon/{id}/charge-to-room`                        | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Hiện có — ĐỔI nội dung                 |
| `POST`  | `/api/don-mon/{id}/void`                                  | JWT               | ADMIN                           | Yes                       | MỚI                                         |
| `POST`  | `/api/don-mon/{id}/thanh-toan`                            | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes (`Idempotency-Key`) | MỚI (G13)                                   |
| `POST`  | `/api/dat-ban`                                            | Public*(đích)*  | —                              | No                        | Hiện có — ĐỔI quyền                    |
| `PATCH` | `/api/dat-ban/{id}/cancel`                                | JWT               | Chủ đơn / FNB_STAFF+         | Yes                       | Hiện có — ĐỔI                           |
| `GET`   | `/api/dat-ban/staff`                                      | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Hiện có                                    |
| `PATCH` | `/api/dat-ban/{id}/status`, `/{id}/table`               | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |
| `POST`  | `/api/dat-ban/staff/walk-in`                              | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |

### 9.2. Request / Response Schemas

#### `POST /api/don-mon`

```json
{ "orderType": "ROOM_SERVICE", "bookingCode": "BK12345678", "chargeToRoom": true,
  "note": "Không hành", "items": [ { "monAnId": "…", "quantity": 2, "note": "ít cay" } ] }
```

**201:**

```json
{ "code": 201, "msg": "Dat mon thanh cong",
  "data": { "orderCode": "FO20261001100000A1B2", "status": "PENDING", "totalAmount": 450000.00,
            "roomNumber": "302", "duKienPhucVuPhut": 25 } }
```

> `duKienPhucVuPhut` là MỚI (G1) = `MAX(mon_an.prep_minutes)` của các món trong đơn.

#### `POST /api/don-mon/{id}/charge-to-room`

**200:** `{ "code": 200, "data": { "orderCode": "…", "folioCharged": true } }`
**400 (vượt hạn mức, MỚI):** `{ "code": 400, "msg": "Vượt hạn mức ghi nợ phòng 5.000.000 ₫. Dư nợ hiện tại 4.800.000 ₫, đơn này 450.000 ₫" }`

#### `POST /api/dat-ban`

```json
{ "banAnId": "…", "reservationDate": "2026-10-05", "slotStart": "18:00", "slotEnd": "20:00",
  "partySize": 4, "contactName": "Khách Test", "contactPhone": "0900000001" }
```

**409 (hiện tại):** `{ "code": 409, "msg": "Ban nay vua duoc dat trong khung gio da chon. Vui long chon ban hoac thoi gian khac." }`
**409 (đích, có dấu — G14):** `{ "code": 409, "msg": "Bàn này vừa được đặt trong khung giờ đã chọn. Vui lòng chọn bàn hoặc thời gian khác." }`
**400 (MỚI):** `{ "code": 400, "msg": "Không thể đặt bàn cho thời điểm đã qua" }`

---

## 10. Bảng mã lỗi (Error Codes)

| Code        | HTTP | Message (VI)                                                                        | Trigger         | Hiện trạng           |
| ----------- | ---- | ----------------------------------------------------------------------------------- | --------------- | ---------------------- |
| `POS-001` | 400  | Room Service chỉ áp dụng cho booking đang lưu trú của tài khoản hiện tại | BR-BIZ-23       | ✅ (hiện không dấu) |
| `POS-002` | 400  | Danh sách món không được để trống                                          | BR-BIZ-28       | ✅                     |
| `POS-003` | 400  | Món ăn hiện không khả dụng                                                    | BR-BIZ-30       | ✅                     |
| `POS-004` | 422  | Không thể chuyển trạng thái từ {A} sang {B}                                   | BR-BIZ-25       | ✅                     |
| `POS-005` | 409  | Bàn không khả dụng trong khung giờ này                                        | BR-BIZ-26       | ✅                     |
| `POS-006` | 400  | Không thể đặt bàn cho thời điểm đã qua                                    | BR12-1          | MỚI                   |
| `POS-007` | 400  | Khách hiện không có lượt lưu trú đang check-in                             | BR-BIZ-27       | ✅                     |
| `POS-008` | 400  | Đơn đã được ghi nợ vào phòng trước đó                                 | Chống trùng   | ✅                     |
| `POS-009` | 400  | Không tìm thấy hóa đơn lưu trú đang mở                                    | Folio chưa mở | ✅                     |
| `POS-010` | 400  | Vượt hạn mức ghi nợ phòng                                                     | L8              | MỚI                   |
| `POS-011` | 403  | Bạn không có quyền hủy đơn này                                              | BR-LEGAL-06     | ✅ một phần          |

> Các thông báo hiện có trong `DonMonServiceImpl`, `DatBanServiceImpl` đang viết **tiếng Việt không dấu**. Screen_Flow §5.4 yêu cầu 100% tiếng Việt có dấu. Cần sửa toàn bộ chuỗi thông báo (G14).

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] **M2 Chặng M2-5 (mở Folio khi check-in) đã merge** — nếu chưa, UC14 không thể demo
- [ ] CORE Chặng 1 (409 cho `DataIntegrityViolationException`)
- [ ] ADR-008 `Accepted`; BA xác nhận L4, L6, L8

### 11.3. Implementation Steps

#### Chặng M3-1 — UC12 chặn quá khứ và khóa bàn

```java
// [BR12-1] Không đặt bàn cho thời điểm đã qua (giờ VN)
if (LocalDateTime.of(request.getReservationDate(), request.getSlotStart())
        .isBefore(LocalDateTime.now(clock))) {
    return BaseResponse.error(400, "Không thể đặt bàn cho thời điểm đã qua");
}
// [BR-BIZ-26] Khóa dòng ban_an để tuần tự hóa các request cùng bàn (ADR-008)
BanAn banAn = banAnRepository.findByIdForUpdate(request.getBanAnId()).orElse(null);
```

#### Chặng M3-2 — UC12 quyền hủy

Đơn `nguoiDung == null` → chỉ vai trò `FNB_STAFF`, `MANAGER`, `ADMIN` hủy được. Controller truyền thêm cờ `isStaff`.

#### Chặng M3-3 — UC14 mở rộng Charge to Room

1. Chấp nhận `DINE_IN` khi `donMon.datPhong` là booking `CHECKED_IN` (L6).
2. Nếu `chargeToRoom == false` nhưng có `datPhong` hợp lệ → đặt `true` rồi ghi (L7).
3. Kiểm hạn mức: `laySoDuTheoFolio(soKhachId) + totalAmount <= creditLimit` (L8).
4. `business_date` = ngày làm việc `OPEN` từ `ngay_lam_viec` (phụ thuộc M5; tạm dùng `LocalDate.now(clock)` nếu M5 chưa xong).

#### Chặng M3-4 — UC13 khách hủy, Admin void; UC11 thời gian dự kiến; sửa thông báo có dấu

#### Chặng M3-5 — Thanh toán trực tiếp F&B (G13)

Tạo `thanh_toan` scope `FNB_DIRECT`, `don_mon_id`. Không ghi Folio.

### 11.4. Deployment Checklist

- [ ] Luồng BF-03 chạy hết: khách gọi món → bếp nấu → phục vụ → ghi nợ → Folio có dòng FNB
- [ ] Màn hình bếp nhận KOT dưới 3 giây trên mạng LAN demo

---

## 12. Rollback & Incident Runbook

| Điều kiện                  | Ngưỡng      | Hành động                                                                                                             |
| ----------------------------- | ------------- | ------------------------------------------------------------------------------------------------------------------------ |
| Ghi nợ sai số tiền         | Bất kỳ      | **Không** xóa dòng Folio (trigger chặn). Ghi dòng `ADJUSTMENT`/`REFUND` đối ứng có `reversal_of_id` |
| SSE mất kết nối liên tục | > 5 lần/giờ | Bếp tải lại trang; kiểm tra timeout proxy                                                                            |

```bash
git revert <commit-hash>
```

---

## 13. Kịch bản Kiểm thử Chi tiết

> Chi tiết: [EIS-G2-POS-TDD-001](EIS-G2-POS-TDD-001_TestSpec_Restaurant-POS.md).

```gherkin
Feature: UC14 Ghi nợ vào phòng
  Scenario: TC-UC14-05 Luồng đầy đủ sau khi M2 mở Folio
    Given test data classification: SYNTHETIC
    And đơn phòng "BK1" vừa check-in qua API M2 (Folio OPEN, số dư 0)
    And khách gọi món ROOM_SERVICE 450.000 ₫, bếp đã SERVED
    When nhân viên F&B gọi charge-to-room
    Then trả 200, folioCharged = true
    And v_so_du_folio.balance của "BK1" = 450.000

Feature: UC12 Không đặt bàn trùng
  Scenario: TC-UC12-04 Khung giờ chồng lấn, start khác nhau
    Given bàn "T01" trống ngày 2026-10-05
    When đồng thời đặt 18:00–20:00 và 18:30–20:30 cho "T01"
    Then đúng 1 đơn thành công
```

| Nhóm | Số TC | Mã              |
| ----- | ------ | ---------------- |
| UC11  | 8      | TC-UC11-01 … 08 |
| UC12  | 6      | TC-UC12-01 … 06 |
| UC13  | 6      | TC-UC13-01 … 06 |
| UC14  | 10     | TC-UC14-01 … 10 |

---

## 14. Phương pháp Xác minh

```sql
-- Mỗi đơn chỉ ghi nợ một lần (kỳ vọng 0 dòng)
SELECT source_ref_id, COUNT(*) FROM giao_dich_so_khach
WHERE source_ref_type = 'FOOD_ORDER' AND reversal_of_id IS NULL
GROUP BY source_ref_id HAVING COUNT(*) > 1;

-- Không có hai đặt bàn chồng giờ trên cùng bàn (kỳ vọng 0 dòng)
SELECT a.id, b.id FROM dat_ban a JOIN dat_ban b
  ON a.ban_an_id = b.ban_an_id AND a.reservation_date = b.reservation_date AND a.id < b.id
WHERE a.status NOT IN ('CANCELLED','NO_SHOW') AND b.status NOT IN ('CANCELLED','NO_SHOW')
  AND a.slot_start < b.slot_end AND a.slot_end > b.slot_start;

-- Mốc thời gian KOT cho KPI bếp (BR-BIZ-29)
SELECT dm.order_code, l.from_status, l.to_status, l.changed_at
FROM don_mon dm JOIN lich_su_trang_thai_don l ON l.don_mon_id = dm.id
ORDER BY dm.order_code, l.changed_at;
```

---

## 15. Mẫu thử thực tế (API Verification Samples)

```bash
# Bếp nghe SSE
curl -N http://localhost:8080/api/don-mon/kitchen/stream -H "Authorization: Bearer <token-fnb>"

# Khách gọi món
curl -i -X POST http://localhost:8080/api/don-mon -H "Authorization: Bearer <token-khach>" \
  -H "Content-Type: application/json" \
  -d '{"orderType":"ROOM_SERVICE","chargeToRoom":true,"items":[{"monAnId":"<id>","quantity":1}]}'

# Bếp chuyển trạng thái
curl -i -X PATCH http://localhost:8080/api/don-mon/<id>/status -H "Authorization: Bearer <token-fnb>" \
  -H "Content-Type: application/json" -d '{"status":"PREPARING"}'

# Đặt bàn quá khứ → 400 (sau Chặng M3-1)
curl -i -X POST http://localhost:8080/api/dat-ban -H "Content-Type: application/json" \
  -d '{"banAnId":"<id>","reservationDate":"2020-01-01","slotStart":"18:00","slotEnd":"20:00","partySize":2,"contactName":"A"}'
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint                                                           | Anonymous | GUEST             | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
| ------------------------------------------------------------------ | --------- | ----------------- | ------------ | --------- | ---------- | ------- | ----- |
| `GET /api/mon-an/**`                                             | ✅        | ✅                | ✅           | ✅        | ✅         | ✅      | ✅    |
| `POST /api/don-mon` (ROOM_SERVICE)                               | ❌        | ✅ CHECKED_IN Own | ❌           | ✅        | ❌         | ✅      | ✅    |
| `POST /api/don-mon` (DINE_IN)                                    | ❌        | ✅ bàn SEATED    | ❌           | ✅        | ❌         | ✅      | ✅    |
| `PATCH /api/don-mon/{id}/huy`                                    | ❌        | ✅ Own, PENDING   | ❌           | ❌        | ❌         | ❌      | ❌    |
| `/api/don-mon/kitchen/**`, `/{id}/status`, `/charge-to-room` | ❌        | ❌                | ❌           | ✅        | ❌         | ✅      | ✅    |
| `POST /api/don-mon/{id}/void`                                    | ❌        | ❌                | ❌           | ❌        | ❌         | ❌      | ✅    |
| `POST /api/dat-ban`                                              | ✅ (L4)   | ✅                | ✅           | ✅        | ✅         | ✅      | ✅    |
| `PATCH /api/dat-ban/{id}/cancel`                                 | ❌        | ✅ Own            | ❌           | ✅        | ❌         | ✅      | ✅    |
| `/api/dat-ban/staff/**`, `/{id}/status`, `/{id}/table`       | ❌        | ❌                | ❌           | ✅        | ❌         | ✅      | ✅    |

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| #  | Constraint                                                                                                                                             | Source              | Last Verified |
| -- | ------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------- | ------------- |
| C1 | Trạng thái KOT dùng`OrderStatus` (`PENDING`, `PREPARING`, `SERVED`, `CANCELLED`). Không thêm `COOKING`, `DELIVERED`, `BILLED`     | L1, L2              | 2026-09-30    |
| C2 | Ghi Folio bằng`giaoDichSoKhachRepository.insertFolioTransaction(...)`. Sửa sai bằng dòng đối ứng. KHÔNG UPDATE/DELETE `giao_dich_so_khach` | Trigger append-only | 2026-09-30    |
| C3 | Trước khi ghi nợ: booking`CHECKED_IN`, Folio `OPEN`, chưa ghi đơn này, dư nợ + đơn ≤ hạn mức cấu hình                              | BR-BIZ-27, L8       | 2026-09-30    |
| C4 | Đặt bàn: khóa`ban_an` bằng `findByIdForUpdate` trước khi kiểm chồng giờ; chặn thời điểm đã qua                                     | ADR-008, BR12-1     | 2026-09-30    |
| C5 | Giữ mẫu`ResponseEntity.status(response.getCode()).body(response)` đang dùng trong M3                                                             | ADR-003 đề xuất  | 2026-09-30    |
| C6 | Thông báo lỗi tiếng Việt**có dấu**                                                                                                        | Screen_Flow §5.4   | 2026-09-30    |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M3 POS]
Theo EIS-G2-POS-IMP-001, ADR-001, ADR-008:

1. OrderStatus: PENDING -> PREPARING -> SERVED; PENDING -> CANCELLED. Dùng ALLOWED_TRANSITIONS hiện có.
2. Folio append-only: insertFolioTransaction(soKhachId, "FNB", "DEBIT", amount, desc, "FOOD_ORDER", donMonId, businessDate, actorId).
3. chargeToRoom: CHECKED_IN + Folio OPEN + chưa ghi + (dư nợ + đơn) <= app.folio.credit-limit. Cho phép ROOM_SERVICE và DINE_IN có datPhong.
4. createReservation: banAnRepository.findByIdForUpdate(id) trước isTableAvailable(); chặn reservationDate+slotStart < now.
5. Trả BaseResponse với code đúng và Controller dùng ResponseEntity.status(code).
6. Thông báo tiếng Việt có dấu. Gắn "@trace UCxx | BR-xxx | TC-UCxx-yy".

[CONTEXT BLOCK]
- Bounded Context: F&B, Kitchen Display, Folio Posting
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16

[TASK BLOCK]
Implement {Chặng M3-x}. Tests phải cover TC tương ứng trong EIS-G2-POS-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [ ] Traceable · [x] Không generic · [x] ≥ 3 constraint · [x] Tham chiếu §8, §16

### 17.4. Anti-Pattern Detection

| AP-ID     | Dấu hiệu                                                      | Hành động                                  |
| --------- | --------------------------------------------------------------- | --------------------------------------------- |
| AP-AI-001 | Dùng`giaoDichSoKhachRepository.save(...)` rồi sửa bản ghi | Reject — entity`@Immutable`, trigger chặn |
| AP-AI-003 | Tự chia khung giờ 30 phút cho đặt bàn                     | Reject — trái ADR-008                       |
| AP-AI-005 | Gọi`OrderStatus.COOKING`                                     | Reject — không tồn tại                    |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
