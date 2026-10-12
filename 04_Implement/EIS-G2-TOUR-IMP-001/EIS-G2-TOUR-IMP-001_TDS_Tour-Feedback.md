# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0
# Đặc tả Kỹ thuật — Module 4: Tour du lịch, Manifest & Đánh giá

| Field | Value |
|-------|-------|
| **Document ID** | `EIS-G2-TOUR-IMP-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Draft` |
| **Document Owner** | `[Thành viên phụ trách Module 4]` |
| **Author** | `[Tên] — Backend Developer` |
| **Reviewed by** | `[Tech Lead]` |
| **DPO Sign-off** | `[ ] Pending` *(manifest chứa tên, SĐT khách, hiển thị cho hướng dẫn viên)* |
| **Approved by** | `[Giảng viên hướng dẫn]` |
| **Last Review** | `2026-09-30` |
| **Based on EDS** | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md) |
| **Tuân thủ** | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-TOUR-TDD-001](EIS-G2-TOUR-TDD-001_TestSpec_Tour-Feedback.md) |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên — Backend] | Tạo tài liệu, đối chiếu UC15–UC19 với code hiện tại |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code) · 1. [Tổng quan](#1-tổng-quan-module) · 2. [Truy vết](#2-ma-trận-truy-vết-traceability-matrix) · 3. [ADR](#3-architecture-decision-records-adr) · 4. [NFR](#4-non-functional-requirements--sla) · 5. [Static](#5-static-modeling-mô-hình-tĩnh) · 6. [Dynamic](#6-dynamic-modeling-mô-hình-động) · 7. [Events](#7-domain-event-catalog) · 8. [Interface](#8-interface-specification-đặc-tả-giao-diện) · 9. [API](#9-api-specification) · 10. [Mã lỗi](#10-bảng-mã-lỗi-error-codes) · 11. [Triển khai](#11-quy-trình-triển-khai-step-by-step) · 12. [Rollback](#12-rollback--incident-runbook) · 13. [Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết) · 14. [Xác minh](#14-phương-pháp-xác-minh) · 15. [Mẫu API](#15-mẫu-thử-thực-tế-api-verification-samples) · 16. [Phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix) · 17. [AI Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 4 là **quầy tour**: khách xem tour, xem thời tiết, đặt chỗ; hướng dẫn viên mở danh sách đoàn, điểm danh; khách đánh giá sau chuyến đi; Admin duyệt đánh giá.

**Module này làm tốt phần khó nhất:** chống bán quá số chỗ đã đúng chuẩn, vé QR có chữ ký số, chỉ hướng dẫn viên được phân công mới mở được danh sách đoàn qua API manifest.

| Use Case | Đã có | Còn thiếu quan trọng nhất |
|---|---|---|
| UC15 Xem tour & thời tiết | Đủ 3 thông tin pháp lý, có dự phòng khi mất thời tiết | Gọi API thời tiết **không có giới hạn thời gian chờ**; thiếu số thẻ hướng dẫn viên |
| UC16 Đặt tour | Chống bán vượt chỗ, chặn tour sắp khởi hành, xác nhận chính sách hoàn tiền, QR ký số | Chưa có thanh toán trực tuyến; khách không đăng nhập vẫn đặt được |
| UC17 Manifest, điểm danh | Chặn HDV xem tour không được phân công qua API manifest | **API danh sách booking của Admin cho HDV xem khách của mọi tour**; manifest lộ email và mã QR; chưa có quét QR điểm danh |
| UC18 Gửi đánh giá | Chỉ sau khi tour hoàn thành, 1 lần, trong 30 ngày | Chưa đánh giá được kỳ lưu trú phòng |
| UC19 Duyệt đánh giá | Duyệt / ẩn | Chưa ghi lý do khi ẩn |

---

## 1. Tổng quan Module

| Field | Value |
|-------|-------|
| **Module Name** | `M4 — Tour Booking & Feedback` |
| **Bounded Context** | `Tour Catalog (đọc)`, `Tour Reservation`, `Guide Operations`, `Review & Moderation` |
| **Data Classification** | `PII` (tên, SĐT, email khách trong manifest) + `Financial` (giá vé, ghi nợ Folio) |
| **Compliance Scope** | Luật Du lịch 2017 Ch.VI · NĐ 356/2025 (tối thiểu hóa dữ liệu cho HDV) |
| **Upstream Dependencies** | M1 (catalog tour — UC04, user `ACTIVE`), M2 (booking `CHECKED_IN`, Folio `OPEN` cho ghi nợ), OpenWeather |
| **Downstream Consumers** | M5 (dòng `TOUR` trong Folio; doanh thu Minor Operated Departments) |

### 1.1. Use Case trong phạm vi

| UC | Tên | Actor | Priority |
|---|---|---|---|
| UC15 | Duyệt tour & xem thời tiết/bản đồ | Guest, Customer, OpenWeather, Google Maps | 🟡 |
| UC16 | Đặt tour | Customer, Payment Gateway, Email | 🟠 |
| UC17 | Manifest & điểm danh | Tour Guide | 🟡 |
| UC18 | Gửi đánh giá | Customer | 🟡 |
| UC19 | Kiểm duyệt đánh giá | Admin | 🟡 |

### 1.2. Thành phần code hiện có

| Tầng | File | Ghi chú |
|---|---|---|
| Controller | `TourController` — `/api/tours`, `/api/dat-tour/**`, `/api/guide/**` | Trả DTO trực tiếp |
| Controller | `AdminTourController` — `/api/admin/tours/**`, `/tour-departures/**`, `/tour-bookings/**`, `/tour-guides` | |
| Controller | `DanhGiaController` — `/api/tours/{id}/danh-gia`, `/api/danh-gia`, `/api/admin/danh-gia/**` | |
| Controller | `WeatherController` — `/api/weather/current` | Công khai |
| Service | `TourServiceImpl`, `AdminTourServiceImpl`, `DanhGiaServiceImpl`, `WeatherService`; `TourMapper` (nằm sai chỗ trong `service/impl/`, ADR-001 R5) | |
| Repository | `LichKhoiHanhTourRepository.reserveSeats()`, `releaseSeats()`, `findByIdForUpdate()` | UPDATE nguyên tử — **mẫu tốt cho M2** |
| DB | `tour`, `anh_tour`, `lich_khoi_hanh_tour` (`CHECK booked_seats <= capacity`), `dat_tour` (`total_amount` GENERATED), `danh_gia` (UNIQUE `nguoi_dung, target_type, target_id`), view `v_manifest_tour` | |
| Frontend | `tourService.ts`, `adminTourService.ts`, `tourGuideService.ts`, `danhGiaService.ts`, `weatherService.ts`; trang `Tours.tsx`, `TourDetail.tsx`, `admin/TourPage.tsx`, `admin/TourBookingPage.tsx`, `admin/TourReviewPage.tsx`, `page/guide/*` | |

---

## 2. Ma trận Truy vết (Traceability Matrix)

### 2.1. UC15 — Duyệt tour

| Requirement ID | Mô tả | Thành phần Code | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-LEGAL-16** | Hiển thị cảnh báo an toàn, bảo hiểm, chính sách hoàn tiền | `TourResponse`; cột `NOT NULL` | ✅ | — | TC-UC15-01 |
| BR-LEGAL-17 | Tên và **số thẻ** HDV | `LichKhoiHanhResponse.guideName` | 🟡 Có tên, **không có số thẻ** (schema không có cột) | G1 | TC-UC15-02 |
| BR-TECH-05 | Timeout OpenWeather 3 giây | `WeatherService` (`new RestTemplate()`) | ❌ Không đặt timeout | G2 | TC-UC15-03 |
| BR-TECH-06 | Mất thời tiết vẫn hiển thị tour | `WeatherService.getFallbackWeather()` | ✅ Có dự phòng | — | TC-UC15-04 |
| UC15 bước 4 | Dự báo 7 ngày theo tọa độ tour | `tour.latitude`, `longitude` | ❌ Chỉ có thời tiết hiện tại của Đà Nẵng | G3 | TC-UC15-05 |
| UC15 | Chỉ hiện lịch còn đặt được | `TourServiceImpl.toTourResponse()` lọc `isBookable` | ✅ | — | TC-UC15-06 |

### 2.2. UC16 — Đặt tour

| Requirement ID | Mô tả | Thành phần Code | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-BIZ-31** | Không over-booking | `LichKhoiHanhTourRepository.reserveSeats()` | ✅ UPDATE nguyên tử, trả 0 khi hết | — | TC-UC16-01 |
| BR-BIZ-32 | Không đặt tour quá khứ hoặc khởi hành < 2 giờ | `TourMapper.isBookable()` | ✅ | — | TC-UC16-02 |
| BR-BIZ-33 | QR duy nhất, có chữ ký số | `TourMapper.buildQrPayload()` HMAC-SHA256 | ✅ Nhưng ký bằng **chung khóa JWT** `app.jwt.secret` | G4 | TC-UC16-03 |
| **BR-LEGAL-18** | Xác nhận đã đọc chính sách hoàn tiền; chính sách song ngữ VI + EN | `DatTourRequest.refundPolicyAcknowledged` `@AssertTrue` | 🟡 Có xác nhận. ❌ `tour.refund_policy` chỉ một trường, không tách song ngữ | G5 | TC-UC16-04 |
| BR-LEGAL-19 | `participants ≤ capacity`; chỉ Admin tăng sức chứa | `datTour()`, `capNhatLichKhoiHanh()` | 🟡 Chặn vượt chỗ, chặn giảm dưới số đã bán. ❌ `MANAGER` cũng sửa được sức chứa | G6 | TC-UC16-05 |
| BR-DATA-02 | DECIMAL | `unit_price`, `total_amount` | ✅ | — | TC-UC16-06 |
| BR-DATA-05 | UUID | `BaseEntity` | ✅ | — | TC-UC16-07 |
| BR-TECH-02 | Idempotency thanh toán tour | Không có luồng thanh toán | ❌ Booking chờ Admin xác nhận thủ công | G7 | TC-UC16-08 |
| BR-BIZ-04 | User chưa xác thực không đặt | `datTour()` | ✅ Chặn user khác `ACTIVE` | — | TC-UC16-09 |
| UC16 Precondition | Phải đăng nhập | `SecurityConfig` `permitAll POST /api/dat-tour` | ❌ Khách không đăng nhập đặt được (L3) | G8 | TC-UC16-10 |
| UC16 BR16-2 | Ghi nợ tour vào phòng khi `CHECKED_IN` | `adminCapNhatTrangThai()` → `insertFolioTransaction(TOUR)` | ✅ Ghi khi xác nhận; phụ thuộc Folio `OPEN` từ M2 | — | TC-UC16-11 |
| — | Không đặt trùng cùng lịch | `existsByNguoiDung_EmailAndLichKhoiHanh_IdAndStatusIn` | ✅ | — | TC-UC16-12 |
| — | Hủy trả chỗ và đối ứng Folio | `cancelBooking()` | ✅ | — | TC-UC16-13 |

### 2.3. UC17 — Manifest & điểm danh

| Requirement ID | Mô tả | Thành phần Code | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-BIZ-34** | HDV chỉ xem khách tour của mình, enforce ở API | `getTourManifest()` kiểm `guide.email` | ✅ Endpoint manifest đúng | — | TC-UC17-01 |
| **BR-BIZ-34** | Như trên | `AdminTourController.getDanhSachKhachDatTour()`, `getChiTietBooking()` | ❌ **Lỗ hổng**: `@PreAuthorize` cho `TOUR_GUIDE` gọi `/api/admin/tour-bookings`, trả khách của **mọi** tour | G9 | TC-UC17-03 |
| BR-LEGAL-06 | Manifest chỉ hiện tên, năm sinh, SĐT khẩn cấp | `getTourManifest()` trả `DatTourResponse` đầy đủ | ❌ Có `customerEmail`, `contactEmail`, `qrPayload`, `qrTicketCode`, `datPhongBookingCode` | G10 | TC-UC17-02 |
| UC17 bước 5–6 | Quét QR điểm danh, `attended = true` | `diemDanhBangQr()` *(MỚI)* | ❌ Không có. Schema không có cột `attended` (L4) | G11 | TC-UC17-04 |
| UC17 bước 7–8 | Kết thúc chuyến, mời đánh giá | `hoanThanhChuyenDi()` | ✅ Có. ⚠️ Tự đổi khách `CONFIRMED` chưa điểm danh thành `COMPLETED` (L5) | G12 | TC-UC17-05 |
| BR-BIZ-34 | "trong ngày" | `getTourManifest()` | 🟡 Không giới hạn ngày | G13 | TC-UC17-06 |

### 2.4. UC18, UC19 — Đánh giá

| Requirement ID | Mô tả | Thành phần Code | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-35 | Chỉ đánh giá sau check-out **hoặc** sau tour | `guiDanhGia()` kiểm `COMPLETED` | 🟡 Chỉ hỗ trợ tour; ❌ chưa đánh giá kỳ lưu trú phòng (`ROOM_STAY`) | G14 | TC-UC18-01, TC-UC18-05 |
| BR-BIZ-36 | Một booking một đánh giá | Service + UNIQUE DB | ✅ | — | TC-UC18-02 |
| BR-BIZ-37 | Chờ duyệt trước khi công khai | `isVisible = false` lúc tạo | ✅ | — | TC-UC18-03 |
| BR-BIZ-38 | Hạn 30 ngày | `REVIEW_WINDOW_DAYS = 30` | ✅ | — | TC-UC18-04 |
| — | Chỉ chủ booking đánh giá | `guiDanhGia()` | ✅ 403 | — | TC-UC18-06 |
| UC19 | Duyệt / Ẩn | `duyetDanhGia()` | ✅ | — | TC-UC19-01 |
| UC19 bước 4 | Ẩn kèm lý do | — | ❌ Không có cột lý do | G15 | TC-UC19-02 |
| BR-LEGAL-06 | Ai được xem danh sách review chờ duyệt | `@PreAuthorize` gồm cả `RECEPTIONIST`, `TOUR_GUIDE` | 🟡 Rộng hơn cần thiết | G16 | TC-UC19-03 |

### 2.5. Logic Issues

| # | Nguồn A | Nguồn B | Quyết định |
|---|---|---|---|
| L1 | BR-BIZ-37: `PENDING_MODERATION`, `APPROVED`, `HIDDEN` | Schema: `is_visible` + `moderated_at`. Code đã có hằng số chuỗi `DanhGiaServiceImpl.STATUS_PENDING/APPROVED/HIDDEN` để lọc | Giữ cách hiện tại: `PENDING_MODERATION` = `is_visible = 0 AND moderated_at IS NULL`; `APPROVED` = `is_visible = 1`; `HIDDEN` = `is_visible = 0 AND moderated_at IS NOT NULL` |
| L2 | UC16 Postcondition: `CONFIRMED` ngay sau thanh toán | Code: `PENDING` rồi Admin/Manager xác nhận thủ công | Giai đoạn 1 giữ luồng thủ công (đã chạy). Giai đoạn 2 thêm thanh toán theo ADR-007 của M2 (G7) |
| L3 | UC16 Precondition: Customer đã đăng nhập | `SecurityConfig` cho khách vãng lai | Theo UC16: bắt đăng nhập. **BA xác nhận** cùng quyết định L6 của M2 |
| L4 | UC17: cột `attended = true` | Schema không có | Dùng trạng thái `dat_tour.status`: điểm danh → `COMPLETED`; vắng → `NO_SHOW`. Không thêm cột |
| L5 | UC17 bước 5–7: điểm danh rồi mới kết thúc | `hoanThanhChuyenDi()` tự chuyển mọi `CONFIRMED` còn lại thành `COMPLETED` | Đề xuất: khách chưa điểm danh chuyển `NO_SHOW` (không được đánh giá theo BR-BIZ-35). **BA xác nhận** vì ảnh hưởng quyền đánh giá |
| L6 | RTM TC-UC16-03: QR gửi "sau khi thanh toán thành công" | Code gửi khi Admin xác nhận | Nhất quán với L2 |
| L7 | BR-LEGAL-19: "chỉ Admin có quyền tăng capacity" | Code cho `ADMIN`, `MANAGER` | Theo BR: tách quyền. `MANAGER` giảm hoặc giữ nguyên được, tăng thì chỉ `ADMIN` |

---

## 3. Architecture Decision Records (ADR)

| ADR | Áp dụng |
|---|---|
| ADR-001 | Toàn bộ. `TourMapper` cần chuyển sang `mapper/` (R5) |
| ADR-005 | M4 đã hiện thực đúng tinh thần (UPDATE nguyên tử). Dùng làm mẫu |
| ADR-007 (M2) | Tái sử dụng khi thêm thanh toán tour (G7) |

### ADR-009 — Tách khóa ký QR khỏi khóa JWT

| Field | Value |
|-------|-------|
| **Status** | `Proposed` |
| **Date** | `2026-09-30` |

#### Bối cảnh
`TourMapper` ký QR bằng `app.jwt.secret`. Nếu phải đổi khóa JWT (lộ khóa), mọi vé QR đã phát hành mất hiệu lực. Ngược lại, lộ khóa QR cũng là lộ khóa JWT.

#### Quyết định
Thêm `app.tour.qr-secret` (biến môi trường `TOUR_QR_SECRET`), không có giá trị mặc định. `TourMapper.sign()` đọc khóa này.

---

## 4. Non-Functional Requirements & SLA

| Category | Requirement | Target | Measurement | Basis |
|---|---|---|---|---|
| Timeout | OpenWeather | 3 giây connect + read | Test với server giả trả chậm | BR-TECH-05 |
| Degradation | Trang tour khi mất thời tiết | Trả tour bình thường, widget báo "Tính năng tạm thời không khả dụng" | TC-UC15-04 | BR-TECH-06 |
| Concurrency | 20 người tranh 1 chỗ cuối | Đúng 1 thành công | TC-UC16-01 | BR-BIZ-31 |
| Privacy | Manifest | Chỉ trường tối thiểu | TC-UC17-02 | BR-LEGAL-06 |

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram

```plantuml
@startuml M4_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA
class Tour <<Entity>> { code, name, pricePerPerson, safetyWarning, insuranceInfo, refundPolicy, latitude, longitude, isActive }
class LichKhoiHanhTour <<Entity>> { departureDate, departureTime, capacity, bookedSeats, status: DepartureStatus }
class DatTour <<Entity>> { bookingCode, numParticipants, unitPrice, totalAmount, chargeToRoom, status: BookingStatus, qrTicketCode }
class DanhGia <<Entity>> { targetType: ReviewTargetType, targetId, rating, comment, isVisible, moderatedAt }
class NguoiDung <<Entity>>

interface TourService
interface AdminTourService
interface DanhGiaService
class TourMapper <<@Component, nên chuyển sang mapper/>> {
  + buildQrPayload(DatTour): String
  + isBookable(LichKhoiHanhTour): boolean
  - sign(String): String
}
class ManifestKhachResponse <<DTO MỚI>> { bookingCode, contactName, contactPhone, numParticipants, status, specialRequests }

Tour "1" *-- "*" LichKhoiHanhTour
LichKhoiHanhTour "*" --> "0..1" NguoiDung : guide
LichKhoiHanhTour "1" *-- "*" DatTour
DatTour "*" --> "0..1" DatPhong : chargeToRoom
TourService ..> TourMapper
TourService ..> ManifestKhachResponse
@enduml
```

### 5.2. Data Structure

Bảng hiện có: `tour` (485), `anh_tour` (510), `lich_khoi_hanh_tour` (525), `dat_tour` (546), `danh_gia` (584); view `v_manifest_tour` (863).

**Thay đổi MỚI:**

```sql
-- [BR-LEGAL-17] Số thẻ hướng dẫn viên du lịch
CREATE TABLE ho_so_huong_dan_vien (
    nguoi_dung_id   CHAR(36)     NOT NULL,
    so_the_hdv      VARCHAR(30)  NOT NULL,
    ngay_het_han    DATE             NULL,
    CONSTRAINT pk_ho_so_hdv PRIMARY KEY (nguoi_dung_id),
    CONSTRAINT uq_so_the_hdv UNIQUE (so_the_hdv),
    CONSTRAINT fk_hshdv_nguoi_dung FOREIGN KEY (nguoi_dung_id) REFERENCES nguoi_dung (id) ON DELETE RESTRICT
) ENGINE = InnoDB;

-- [BR-LEGAL-18] Chính sách hoàn tiền song ngữ
ALTER TABLE tour ADD COLUMN refund_policy_en TEXT NULL AFTER refund_policy;

-- [UC19] Lý do ẩn đánh giá
ALTER TABLE danh_gia ADD COLUMN moderation_note VARCHAR(500) NULL AFTER moderated_at;
```

> Chọn bảng riêng cho số thẻ HDV thay vì thêm cột vào `nguoi_dung`, vì chỉ vai trò `TOUR_GUIDE` có dữ liệu này.

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence — UC16 Đặt tour (hiện trạng đã đúng phần lõi)

```plantuml
@startuml UC16
actor Customer
participant TourServiceImpl as S
participant LichKhoiHanhTourRepository as L
database MySQL as DB
Customer -> S : datTour(request{refundPolicyAcknowledged=true}, username)
S -> S : user ACTIVE? (BR-BIZ-04)\ntour active, lịch SCHEDULED, isBookable (BR-BIZ-32)\nkhông trùng booking
S -> L : reserveSeats(lichId, n)
alt trả 0
  S --> Customer : 409 "Lịch khởi hành vừa hết chỗ"
else > 0
  S -> DB : INSERT dat_tour PENDING
  S --> Customer : 200 bookingCode
end
... Admin xác nhận ...
S -> DB : (nếu chargeToRoom) insertFolioTransaction(TOUR, DEBIT)
S -> DB : qr_ticket_code, CONFIRMED
S -> DB : nhat_ky_thong_bao TOUR_TICKET_QR
@enduml
```

### 6.2. Sequence — UC17 Điểm danh bằng QR (đích)

```plantuml
@startuml UC17_Attendance
actor "HDV" as G
participant TourServiceImpl as S
participant TourMapper as M
database MySQL as DB
G -> S : diemDanhBangQr(lichId, qrPayload, guideEmail)
S -> DB : lịch có guide = guideEmail? (BR-BIZ-34)
S -> S : tách "PNTOUR|id|date|n|sig"
S -> M : buildQrPayload(datTour) == qrPayload ?
alt chữ ký sai / booking khác lịch / không CONFIRMED
  S --> G : 400 "Vé không hợp lệ cho chuyến này"
else hợp lệ
  S -> DB : dat_tour.status = COMPLETED
  S --> G : 200 tên khách, số người
end
@enduml
```

### 6.3. State Machine

**Booking tour (`dat_tour.status`):**

```plantuml
@startuml TourBooking
[*] --> PENDING : datTour (đã trừ chỗ)
PENDING --> CONFIRMED : Admin xác nhận / thanh toán (G7)
PENDING --> CANCELLED : khách/Admin hủy (trả chỗ)
CONFIRMED --> CANCELLED : hủy trước khi tour hết hạn đặt (trả chỗ, đối ứng Folio)
CONFIRMED --> COMPLETED : HDV điểm danh / kết thúc chuyến
CONFIRMED --> NO_SHOW : HDV đánh dấu vắng
COMPLETED --> [*]
@enduml
```

**Lịch khởi hành (`lich_khoi_hanh_tour.status`):** `SCHEDULED ⇄ FULL` (tự tính theo chỗ), `→ COMPLETED` (HDV kết thúc), `→ CANCELLED` (chỉ khi không còn booking hiệu lực — đã có trong code).

> **⚠️ Invariant:**
> - `booked_seats` = tổng `num_participants` của booking `PENDING` + `CONFIRMED` + `COMPLETED` + `NO_SHOW` thuộc lịch.
> - Mỗi `(nguoi_dung, TOUR, dat_tour.id)` tối đa một `danh_gia`.

---

## 7. Domain Event Catalog

| Event Name | Trigger | Publisher | Subscriber | Cơ chế |
|---|---|---|---|---|
| `TourBookingConfirmed` | Admin xác nhận | `TourServiceImpl` | Email vé QR | `nhat_ky_thong_bao` `TOUR_TICKET_QR` ✅ |
| `TourChargedToRoom` | Xác nhận booking `chargeToRoom` | `TourServiceImpl` | M5 | Dòng Folio `TOUR` ✅ |
| `TourDepartureCompleted` | HDV kết thúc | `TourServiceImpl` | Email mời đánh giá | `TOUR_REVIEW_INVITE` ✅ |
| `ReviewSubmitted` | Khách gửi | `DanhGiaServiceImpl` | ADMIN, MANAGER | `nhat_ky_thong_bao` ✅ |

---

## 8. Interface Specification (Đặc tả Giao diện)

### 8.1. `TourService` — bổ sung

```java
// service/TourService.java  @version 1.1
/** @trace UC17 | BR-BIZ-34, BR-LEGAL-06 | TC-UC17-01, 02 — ĐỔI kiểu trả về sang DTO tối thiểu */
List<ManifestKhachResponse> getTourManifest(String departureId, String guideEmail);         // ĐỔI

/** @trace UC17 | BR-BIZ-33, BR-BIZ-34 | TC-UC17-04 */
ManifestKhachResponse diemDanhBangQr(String departureId, String qrPayload, String guideEmail); // MỚI

/** @trace UC17 | L5 | TC-UC17-05 */
LichKhoiHanhResponse hoanThanhChuyenDi(String departureId, String guideEmail);               // hiện có — ĐỔI nội dung
```

> Các method còn lại của `TourService` (13 method hiện có) giữ nguyên chữ ký.

### 8.2. `DanhGiaService` — bổ sung

```java
/** @trace UC18 | BR-BIZ-35..38 | TC-UC18-05 — đánh giá kỳ lưu trú phòng */
DanhGiaResponse guiDanhGiaLuuTru(DanhGiaLuuTruRequest request, String username);             // MỚI

/** @trace UC19 | TC-UC19-02 */
DanhGiaResponse duyetDanhGia(String id, boolean approved, String lyDo, String moderatorUsername); // ĐỔI
```

### 8.3. `WeatherService` — cấu hình timeout

```java
// Thay new RestTemplate() bằng RestTemplate có timeout 3 giây (BR-TECH-05).
// SimpleClientHttpRequestFactory có setConnectTimeout(int) và setReadTimeout(int) tính bằng mili giây.
SimpleClientHttpRequestFactory f = new SimpleClientHttpRequestFactory();
f.setConnectTimeout(3000);
f.setReadTimeout(3000);
RestTemplate restTemplate = new RestTemplate(f);
```

---

## 9. API Specification

### 9.1. Endpoints Table

| Method | Path | Auth | Roles | Trạng thái |
|---|---|---|---|---|
| `GET` | `/api/tours`, `/api/tours/{id}`, `/api/tours/{id}/danh-gia` | Public | — | Hiện có |
| `GET` | `/api/weather/current` | Public | — | Hiện có — ĐỔI timeout |
| `POST` | `/api/dat-tour` | JWT *(đích, L3)* | GUEST ACTIVE | Hiện có — ĐỔI quyền |
| `GET` | `/api/dat-tour/my-bookings`, `/phong-luu-tru`, `/{code}` | JWT | any / chủ booking | Hiện có |
| `PUT` | `/api/dat-tour/{code}/cancel` | JWT | Chủ booking | Hiện có |
| `GET` | `/api/guide/my-departures` | JWT | TOUR_GUIDE | Hiện có |
| `GET` | `/api/guide/departures/{id}/manifest` | JWT | TOUR_GUIDE được phân công | Hiện có — ĐỔI DTO |
| `POST` | `/api/guide/departures/{id}/diem-danh` | JWT | TOUR_GUIDE được phân công | MỚI |
| `PUT` | `/api/guide/departures/{id}/complete` | JWT | TOUR_GUIDE được phân công | Hiện có — ĐỔI (L5) |
| `PUT` | `/api/dat-tour/{id}/guide-update` | JWT | TOUR_GUIDE, ADMIN, MANAGER | Hiện có |
| `GET` | `/api/admin/tour-bookings`, `/{id}` | JWT | ADMIN, MANAGER, RECEPTIONIST | Hiện có — **ĐỔI: bỏ `TOUR_GUIDE`** (G9) |
| `PUT` | `/api/admin/tour-departures/{id}` | JWT | ADMIN; MANAGER không tăng sức chứa | Hiện có — ĐỔI (L7) |
| `POST` | `/api/danh-gia` | JWT | Chủ booking | Hiện có |
| `POST` | `/api/danh-gia/luu-tru` | JWT | Chủ đơn phòng | MỚI |
| `GET` | `/api/admin/danh-gia` | JWT | ADMIN, MANAGER | Hiện có — ĐỔI: thu hẹp (G16) |
| `PUT` | `/api/admin/danh-gia/{id}/duyet?approved=&lyDo=` | JWT | ADMIN, MANAGER | Hiện có — ĐỔI |

### 9.2. Request / Response Schemas

#### `GET /api/guide/departures/{id}/manifest` → 200 (đích)

```json
[ { "bookingCode": "TOUR-20261010-A1B2C3", "contactName": "Khách Test", "contactPhone": "0900000001",
    "numParticipants": 2, "status": "CONFIRMED", "specialRequests": "Ăn chay" } ]
```

> Không trả `contactEmail`, `customerEmail`, `qrPayload`, `qrTicketCode`, `datPhongBookingCode`, `unitPrice`, `totalAmount`.

#### `POST /api/guide/departures/{id}/diem-danh`

```json
{ "qrPayload": "PNTOUR|<datTourId>|2026-10-10|2|<chữ ký>" }
```
**400:** `{ "code": 400, "msg": "Vé không hợp lệ cho chuyến này" }`

---

## 10. Bảng mã lỗi (Error Codes)

| Code | HTTP | Message (VI) | Trigger | Hiện trạng |
|---|---|---|---|---|
| `TOUR-001` | 403 | Tài khoản chưa được kích hoạt/xác thực email nên chưa thể đặt tour | BR-BIZ-04 | ✅ |
| `TOUR-002` | 400 | Không thể đặt tour đã qua hoặc khởi hành trong vòng 2 giờ tới | BR-BIZ-32 | ✅ |
| `TOUR-003` | 409 | Lịch khởi hành vừa hết chỗ | BR-BIZ-31 | ✅ |
| `TOUR-004` | 409 | Không đủ chỗ. Chỗ còn lại: X | BR-LEGAL-19 | ✅ |
| `TOUR-005` | 400 | Bạn phải xác nhận đã đọc chính sách hoàn tiền tour | BR-LEGAL-18 | ✅ |
| `TOUR-006` | 409 | Bạn đã đặt tour này cho lịch khởi hành... | Trùng | ✅ |
| `TOUR-007` | 403 | Bạn không được phân công cho chuyến đi này (BR-BIZ-34) | BR-BIZ-34 | ✅ |
| `TOUR-008` | 400 | Vé không hợp lệ cho chuyến này | QR sai | MỚI |
| `TOUR-009` | 403 | Chỉ Admin được tăng sức chứa lịch khởi hành | L7 | MỚI |
| `REV-001` | 400 | Bạn chỉ có thể đánh giá sau khi tour đã hoàn thành | BR-BIZ-35 | ✅ |
| `REV-002` | 409 | Bạn đã gửi đánh giá cho booking tour này rồi | BR-BIZ-36 | ✅ |
| `REV-003` | 400 | Đã hết thời hạn gửi đánh giá (tối đa 30 ngày sau ngày tour) | BR-BIZ-38 | ✅ |

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] CORE Chặng 0
- [ ] ADR-009 `Accepted`; biến `TOUR_QR_SECRET` đã cấu hình
- [ ] BA xác nhận L3, L5

### 11.3. Implementation Steps

#### Chặng M4-1 — Vá rò rỉ manifest 🔴

1. Test TC-UC17-02, TC-UC17-03 → đỏ.
2. Bỏ `TOUR_GUIDE` khỏi `@PreAuthorize` của `/api/admin/tour-bookings/**`.
3. Tạo `ManifestKhachResponse`; `getTourManifest()` trả DTO mới.
4. Sửa `tourGuideService.ts` và trang `page/guide/*` cùng PR.

```
fix(UC17): HDV chỉ xem khách của chuyến được phân công, ẩn email và mã QR [BR-BIZ-34, BR-LEGAL-06]
```

#### Chặng M4-2 — Timeout thời tiết (BR-TECH-05), tách khóa QR (ADR-009)

#### Chặng M4-3 — Điểm danh QR (G11), quy tắc kết thúc chuyến (L5)

#### Chặng M4-4 — Sức chứa chỉ Admin tăng (L7); số thẻ HDV (G1); chính sách song ngữ (G5)

#### Chặng M4-5 — Đánh giá kỳ lưu trú (G14), lý do ẩn (G15)

#### Chặng M4-6 — Thanh toán tour trực tuyến (G7) theo ADR-007

### 11.4. Deployment Checklist

- [ ] Đăng nhập HDV A, gọi `/api/admin/tour-bookings` → 403
- [ ] Manifest không còn email, QR
- [ ] Tắt mạng tới OpenWeather → trang tour vẫn tải trong < 4 giây

---

## 12. Rollback & Incident Runbook

| Điều kiện | Hành động |
|---|---|
| Vé QR cũ không quét được sau ADR-009 | Tạm cấu hình `TOUR_QR_SECRET` = giá trị cũ của `JWT_SECRET` cho các vé đã phát hành; phát hành lại vé cho chuyến sắp tới |
| `booked_seats` lệch | Chạy truy vấn đối soát §14; sửa bằng tay có biên bản |

```bash
git revert <commit-hash>
```

---

## 13. Kịch bản Kiểm thử Chi tiết

> Chi tiết: [EIS-G2-TOUR-TDD-001](EIS-G2-TOUR-TDD-001_TestSpec_Tour-Feedback.md).

```gherkin
Feature: UC17 Cô lập manifest
  Scenario: TC-UC17-03 HDV gọi API danh sách booking của Admin
    Given HDV "guide.a" được phân công tour X, không phân công tour Y
    When "guide.a" gọi GET /api/admin/tour-bookings
    Then trả 403
    And không có dữ liệu khách của tour Y trong response
```

| Nhóm | Số TC | Mã |
|---|---|---|
| UC15 | 6 | TC-UC15-01 … 06 |
| UC16 | 13 | TC-UC16-01 … 13 |
| UC17 | 6 | TC-UC17-01 … 06 |
| UC18 | 6 | TC-UC18-01 … 06 |
| UC19 | 3 | TC-UC19-01 … 03 |

---

## 14. Phương pháp Xác minh

```sql
-- Đối soát chỗ đã bán (kỳ vọng 0 dòng)
SELECT l.id, l.booked_seats,
       COALESCE(SUM(d.num_participants), 0) AS thuc_te
FROM lich_khoi_hanh_tour l
LEFT JOIN dat_tour d ON d.lich_khoi_hanh_id = l.id AND d.status IN ('PENDING','CONFIRMED','COMPLETED','NO_SHOW')
GROUP BY l.id, l.booked_seats
HAVING l.booked_seats <> thuc_te;

-- Review công khai đều đã được duyệt (kỳ vọng 0 dòng)
SELECT id FROM danh_gia WHERE is_visible = 1 AND moderated_at IS NULL;
```

---

## 15. Mẫu thử thực tế (API Verification Samples)

```bash
# HDV thử xem danh sách booking toàn hệ thống → 403 (sau Chặng M4-1)
curl -i http://localhost:8080/api/admin/tour-bookings -H "Authorization: Bearer <token-hdv>"

# Đặt tour thiếu xác nhận chính sách → 400
curl -i -X POST http://localhost:8080/api/dat-tour -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"lichKhoiHanhId":"<id>","numParticipants":2,"contactName":"A","contactEmail":"a@test.local","contactPhone":"0900000001","refundPolicyAcknowledged":false}'
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint | Anonymous | GUEST | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
|---|---|---|---|---|---|---|---|
| `GET /api/tours/**` | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `POST /api/dat-tour` | ❌ (L3) | ✅ ACTIVE | ✅ | ❌ | ❌ | ✅ | ✅ |
| `PUT /api/dat-tour/{code}/cancel` | ❌ | ✅ Own | ❌ | ❌ | ❌ | ❌ | ❌ |
| `/api/guide/**` | ❌ | ❌ | ❌ | ❌ | ✅ Own departures | ❌ | ❌ |
| `GET /api/admin/tour-bookings/**` | ❌ | ❌ | ✅ | ❌ | **❌ (sửa G9)** | ✅ | ✅ |
| `PUT /api/admin/tour-departures/{id}` tăng sức chứa | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ (L7) | ✅ |
| `POST /api/danh-gia` | ❌ | ✅ Own COMPLETED | ❌ | ❌ | ❌ | ❌ | ❌ |
| `GET /api/admin/danh-gia` | ❌ | ❌ | ❌ (G16) | ❌ | ❌ (G16) | ✅ | ✅ |
| `PUT /api/admin/danh-gia/{id}/duyet` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| # | Constraint | Source | Last Verified |
|---|---|---|---|
| C1 | Trừ và trả chỗ chỉ qua `reserveSeats()` / `releaseSeats()`; không `setBookedSeats(...)` rồi `save()` | BR-BIZ-31 | 2026-09-30 |
| C2 | HDV chỉ truy cập lịch có `guide.email = Authentication.getName()`. Không cấp `TOUR_GUIDE` cho endpoint `/api/admin/**` | BR-BIZ-34 | 2026-09-30 |
| C3 | Manifest trả `ManifestKhachResponse` tối thiểu, không email, không QR | BR-LEGAL-06 | 2026-09-30 |
| C4 | Ký và kiểm QR bằng `TourMapper.buildQrPayload()`; khóa `app.tour.qr-secret` | BR-BIZ-33, ADR-009 | 2026-09-30 |
| C5 | Trạng thái review theo ánh xạ L1, dùng hằng số `STATUS_*` có sẵn trong `DanhGiaServiceImpl`; không thêm cột `status` hay enum mới | L1 | 2026-09-30 |
| C6 | Gọi API ngoài có timeout; lỗi thì trả dữ liệu dự phòng, không ném exception ra client | BR-TECH-05, 06 | 2026-09-30 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M4 TOUR]
Theo EIS-G2-TOUR-IMP-001, ADR-001, ADR-009:

1. Chỗ ngồi: lichKhoiHanhRepository.reserveSeats(id, n) == 0 -> 409; hủy -> releaseSeats(id, n).
2. HDV: so lich.getGuide().getEmail() với Authentication.getName(); sai -> 403 TOUR-007.
3. Manifest: List<ManifestKhachResponse> {bookingCode, contactName, contactPhone, numParticipants, status, specialRequests}.
4. QR: tourMapper.buildQrPayload(datTour).equals(qrPayload) mới điểm danh; khóa app.tour.qr-secret.
5. Review: PENDING = isVisible false & moderatedAt null; APPROVED = isVisible true; HIDDEN = isVisible false & moderatedAt != null.
6. RestTemplate cho OpenWeather: connect/read timeout 3000 ms; lỗi -> getFallbackWeather().
7. Gắn "@trace UCxx | BR-xxx | TC-UCxx-yy".

[CONTEXT BLOCK]
- Bounded Context: Tour Reservation, Guide Operations, Review
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16

[TASK BLOCK]
Implement {Chặng M4-x}. Tests phải cover TC tương ứng trong EIS-G2-TOUR-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [x] Traceable · [x] Không generic · [x] ≥ 3 constraint · [x] Tham chiếu §8, §16

### 17.4. Anti-Pattern Detection

| AP-ID | Dấu hiệu | Hành động |
|---|---|---|
| AP-AI-001 | Thêm `@PreAuthorize("hasRole('TOUR_GUIDE')")` vào endpoint `/api/admin/**` | Reject — vi phạm C2 |
| AP-AI-003 | Thêm cột `attended` | Reject — trái L4, cần ADR |
| AP-AI-005 | Gọi `ReviewStatus.PENDING_MODERATION` hoặc `danhGia.getStatus()` | Reject — không có enum hay cột này; dùng `STATUS_*` và `isVisible`, `moderatedAt` |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
