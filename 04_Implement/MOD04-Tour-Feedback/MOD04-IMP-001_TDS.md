# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0

# Module 4 — Tour Booking & Feedback System

| Field                    | Value                                                      |
| ------------------------ | ---------------------------------------------------------- |
| **Document ID**    | `ISP392-MOD04-IMP-001`                                   |
| **Version**        | `1.0`                                                    |
| **Date**           | `2026-09-30`                                             |
| **Status**         | `Draft`                                                  |
| **Document Owner** | `Nhóm G2 — ISP392-SU26`                                |
| **Author**         | `Backend Team + Frontend Team`                           |
| **Reviewed by**    | `Tech Lead — Nhóm G2`                                  |
| **DPO Sign-off**   | `[ ] Pending` *(module xử lý QR ticket — PII nhẹ)* |
| **Approved by**    | `Project Lead`                                           |
| **Last Review**    | `2026-09-30`                                             |
| **Based on EDS**   | `v2.0`                                                   |
| **ADR Reference**  | `03_Design/ADR/ADR-001_MVC-Architecture.md`              |
| **Convention**     | `03_Design/ADR/CODING-CONVENTION_MVC.md`                 |

---

## CHANGELOG

> **Policy 4.4 — Immutable History:** Không bao giờ xóa thông tin cũ.

| Ngày      | Người thực hiện            | Nội dung thay đổi                                                           |
| ---------- | ------------------------------ | ------------------------------------------------------------------------------ |
| 2026-09-30 | Nhóm G2 — Backend + Frontend | Tạo TDS lần đầu từ UC15-UC19, Business Rules BR-BIZ-31-38, BR-LEGAL-16-19 |

---

## MỤC LỤC

1. [Tổng quan Module](#1-tổng-quan-module)
2. [Ma trận Truy vết](#2-ma-trận-truy-vết-traceability-matrix)
3. [Architecture Decision Records](#3-architecture-decision-records-adr)
4. [Non-Functional Requirements &amp; SLA](#4-non-functional-requirements--sla)
5. [Static Modeling](#5-static-modeling-mô-hình-tĩnh)
6. [Dynamic Modeling](#6-dynamic-modeling-mô-hình-động)
7. [Domain Event Catalog](#7-domain-event-catalog)
8. [Interface Specification](#8-interface-specification-đặc-tả-giao-diện)
9. [API Specification](#9-api-specification)
10. [Bảng mã lỗi](#10-bảng-mã-lỗi-error-codes)
11. [Quy trình Triển khai](#11-quy-trình-triển-khai-step-by-step)
12. [Rollback &amp; Incident Runbook](#12-rollback--incident-runbook)
13. [Kịch bản Kiểm thử Chi tiết](#13-kịch-bản-kiểm-thử-chi-tiết--xem-file-tdd)
14. [Phương pháp Xác minh](#14-phương-pháp-xác-minh)
15. [Mẫu thử thực tế](#15-mẫu-thử-thực-tế-api-verification-samples)
16. [Authorization Matrix](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix)
17. [AI Prompt Constraints](#17-ai-prompt-constraints-case-20)

> **Lưu ý:** Section 13 (Kịch bản Kiểm thử) được tách thành file riêng:
> `MOD04-IMP-002_TDD.md` — Test Driven Development cho Module 4

---

## 1. Tổng quan Module

Module 4 quản lý toàn bộ vòng đời của sản phẩm tour du lịch sinh thái tại PhucNguyen Resort: từ lúc khách duyệt danh mục, đặt chỗ, thanh toán, đến lúc tour guide điểm danh và khách gửi đánh giá chất lượng. Module tích hợp sâu với **Master Folio** (Module 5) và **Email/QR Service**.

| Field                           | Value                                                                                            |
| ------------------------------- | ------------------------------------------------------------------------------------------------ |
| **Module Name**           | `Tour Booking & Feedback System`                                                               |
| **Module Code**           | `MOD04`                                                                                        |
| **Bounded Context**       | `Tour Operations & Guest Experience`                                                           |
| **Use Cases**             | UC15, UC16, UC17, UC18, UC19                                                                     |
| **Screen Flow**           | Tour Page -> Tour Detail Page -> Booking Tour Form -> Payment -> Tour Bookings (Guide) -> Review |
| **Data Classification**   | `Internal` (booking data) / `Public` (catalog, reviews)                                      |
| **Compliance Scope**      | Luật Du lịch 2017 (Chương VI), NĐ 356/2025 (QR ticket), BR-LEGAL-16 đến BR-LEGAL-19       |
| **Upstream Dependencies** | `MOD01` (Auth/JWT), `MOD02` (Room Folio cho Charge-to-Room)                                  |
| **Downstream Consumers**  | `MOD05` (Folio billing, Invoice tổng hợp), Email/SMS Service, Payment Gateway                |

---

## 2. Ma trận Truy vết (Traceability Matrix)

> Anh xa: [Ma yeu cau] -> [Thanh phan Code theo ADR-001 MVC] -> [Compliance Target]

| Requirement ID | Loại         | Mô tả yêu cầu                           | Thành phần Code (MVC Layer)                                                                  | Compliance                 | ADR     |
| -------------- | ------------- | ------------------------------------------- | ---------------------------------------------------------------------------------------------- | -------------------------- | ------- |
| UC15           | UseCase       | Duyệt Tour & Thời tiết/Bản đồ         | `AdminTourController.GET /api/tours` -> `AdminTourService.layDanhSachTour()`               | BR-LEGAL-16                | ADR-001 |
| UC16           | UseCase       | Đặt Tour & Thanh toán                    | `DatTourController.POST /api/dat-tour` -> `DatTourServiceImpl.taoDatTour()`                | BR-BIZ-31, BR-LEGAL-18     | ADR-001 |
| UC17           | UseCase       | Manifest & Điểm danh                      | `DatTourController.GET /api/dat-tour/guide/manifest` -> `DatTourServiceImpl.layManifest()` | BR-BIZ-34                  | ADR-001 |
| UC18           | UseCase       | Gửi Đánh giá 5 sao                      | `DanhGiaController.POST /api/danh-gia` -> `DanhGiaServiceImpl.guiDanhGia()`                | BR-BIZ-35, BR-BIZ-36       | ADR-001 |
| UC19           | UseCase       | Kiểm duyệt Đánh giá                    | `DanhGiaController.PUT /api/danh-gia/{id}/duyet` -> `DanhGiaServiceImpl.duyetDanhGia()`    | BR-BIZ-37                  | ADR-001 |
| BR-BIZ-31      | Business Rule | Chống Over-booking slot tour (Concurrency) | `DatTourServiceImpl.taoDatTour()` — dùng `@Transactional` + UPDATE WHERE slots > 0       | —                         | ADR-001 |
| BR-BIZ-33      | Business Rule | QR Code vé tour sau booking                | `DatTourServiceImpl.taoDatTour()` -> Email Service                                           | —                         | ADR-001 |
| BR-BIZ-34      | Business Rule | Guide chi xem Manifest cua minh             | `DatTourController` — `@PreAuthorize("hasRole('TOUR_GUIDE')")` + filter by guideId        | —                         | ADR-001 |
| BR-LEGAL-16    | Legal         | Canh bao an toan bat buoc tren Tour         | `Tour` entity: field `safety_warning` NOT NULL                                             | Luật Du lịch 2017, Ch.VI | —      |
| BR-LEGAL-18    | Legal         | Consent chinh sach hoan tien                | `DatTourCreateRequest.refundPolicyAccepted` validate = true                                  | Luật Du lịch 2017        | —      |

---

## 3. Architecture Decision Records (ADR)

### ADR-001 (Kế thừa) — MVC Layered Architecture

| Field                   | Value                                         |
| ----------------------- | --------------------------------------------- |
| **Status**        | `Accepted`                                  |
| **Deciders**      | `Nhóm G2 — ISP392-SU26`                   |
| **Date**          | `2026-09-30`                                |
| **Full Document** | `03_Design/ADR/ADR-001_MVC-Architecture.md` |

#### Áp dụng cho Module 4 — Code truy vết

```
Luồng đặt tour (UC16) — theo đúng ADR-001:

POST /api/dat-tour
    │
    v
DatTourController.java
    │  Nhận request từ client
    │  Lấy username từ JWT Authentication
    │  Gọi datTourService.taoDatTour(request, username)
    │
    v
DatTourServiceImpl.java
    │  VALIDATE (Bước 1):
    │    - participantCount >= 1
    │    - refundPolicyAccepted = true (BR-LEGAL-18)
    │    - tourDate >= today (BR-BIZ-32)
    │  FIND (Bước 2): findById(tourId).orElseThrow(...)
    │  BUSINESS (Bước 3):
    │    - Atomic UPDATE: available_slots -= N WHERE slots >= N
    │    - Nếu 0 rows affected -> throw CommonException("Tour không đủ chỗ")
    │  SAVE (Bước 4): datTourRepository.save(datTour)
    │  SINH QR: generateQrCode(datTour) (BR-BIZ-33)
    │  CONVERT+RETURN (Bước 5+6): toResponse(datTour)
    │
    v
DatTourRepository.java
    │  Lưu vào bảng dat_tour (MySQL)
    │
    v
DatTourResponse <- trả về cho Controller -> Client
```

### ADR-MOD04-001 — Chiến lược Chống Over-booking Tour (Concurrency)

| Field              | Value            |
| ------------------ | ---------------- |
| **Status**   | `Accepted`     |
| **Deciders** | `Backend Team` |
| **Date**     | `2026-09-30`   |

#### Bối cảnh

BR-BIZ-31 yêu cầu chống tình trạng 2 khách cùng đặt slot cuối cùng của tour.

#### Các phương án đã xem xét

| Phương án                             | Mô tả                                                                            | Ưu điểm              | Nhược điểm              |
| ---------------------------------------- | ---------------------------------------------------------------------------------- | ----------------------- | --------------------------- |
| A — Optimistic Lock                     | `@Version` field, retry khi conflict                                             | Không block thread     | Cần retry logic phức tạp |
| **B — Pessimistic UPDATE** (chon) | `UPDATE tour SET available_slots -= N WHERE slots >= N` trong `@Transactional` | Đơn giản, đảm bảo | Row-level lock ngắn        |
| C — Redis Distributed Lock              | Lock qua Redis                                                                     | Scale tốt              | Thêm dependency            |

#### Quyết định

**Phương án B** — Pessimistic UPDATE. Phù hợp scale hiện tại (MySQL đơn, team sinh viên).

---

## 4. Non-Functional Requirements & SLA

### 4.1. Performance & Availability

| Category                   | Requirement                          | Target SLA                               |
| -------------------------- | ------------------------------------ | ---------------------------------------- |
| Latency — Danh sách tour | `GET /api/tours`                   | `< 200ms`                              |
| Latency — Đặt tour      | `POST /api/dat-tour`               | `< 500ms`                              |
| Concurrency                | 10 req đồng thời đặt tour cuối | Không over-book                         |
| External API timeout       | OpenWeather                          | `< 3s`, graceful fallback (BR-TECH-05) |

### 4.2. Data Integrity & Retention

| Category     | Requirement                       | Compliance         |
| ------------ | --------------------------------- | ------------------ |
| Tour booking | Không mất đơn khi thanh toán | `@Transactional` |
| Review       | Giữ >= 5 năm, soft delete       | BR-DATA-04         |
| QR ticket    | Unique mỗi booking               | BR-BIZ-33          |

### 4.3. Security

| Category        | Requirement                                                                    |
| --------------- | ------------------------------------------------------------------------------ |
| Guide isolation | ServiceImpl filter theo`guideId` của người đang đăng nhập (BR-BIZ-34) |
| Tour catalog    | Public`GET /api/tours` không cần auth                                      |
| Đặt tour      | Yêu cầu JWT:`@PreAuthorize("isAuthenticated()")`                           |

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Package Structure theo ADR-001

```
com.dev.backend/
|-- controller/
|   |-- AdminTourController.java     <- UC15 (xem danh sach), UC16 (dat tour), UC17 (manifest)
|   +-- DanhGiaController.java       <- UC18 (gui review), UC19 (duyet review)
|
|-- service/
|   |-- AdminTourService.java        <- Interface
|   |-- DatTourService.java          <- Interface
|   |-- DanhGiaService.java          <- Interface
|   +-- impl/
|       |-- AdminTourServiceImpl.java
|       |-- DatTourServiceImpl.java  <- QUAN TRONG: chua logic BR-BIZ-31, BR-LEGAL-18
|       +-- DanhGiaServiceImpl.java  <- QUAN TRONG: check BR-BIZ-35, 36, 38
|
|-- repository/
|   |-- TourRepository.java
|   |-- DatTourRepository.java
|   +-- DanhGiaRepository.java
|
|-- entity/
|   |-- Tour.java
|   |-- DatTour.java
|   +-- DanhGia.java
|
|-- dto/
|   |-- request/
|   |   |-- DatTourCreateRequest.java
|   |   +-- DanhGiaCreateRequest.java
|   +-- response/
|       |-- TourResponse.java
|       |-- DatTourResponse.java
|       |-- ManifestResponse.java
|       +-- DanhGiaResponse.java
|
+-- constant/enums/
    |-- TourStatus.java           <- ACTIVE | INACTIVE | FULL
    |-- TourBookingStatus.java    <- CONFIRMED | CANCELLED | COMPLETED
    +-- ReviewStatus.java         <- PENDING_MODERATION | APPROVED | HIDDEN
```

### 5.2. Database Schema (MySQL)

```sql
-- === BANG TOUR ===
CREATE TABLE tour (
    id              CHAR(36)       NOT NULL PRIMARY KEY,
    ten_tour        VARCHAR(255)   NOT NULL,
    mo_ta           TEXT,
    hanh_trinh      TEXT,
    gia_per_person  DECIMAL(15,2)  NOT NULL,          -- BR-DATA-02: DECIMAL
    max_capacity    INT            NOT NULL CHECK (max_capacity > 0),
    available_slots INT            NOT NULL,
    tour_date       DATE           NOT NULL,
    safety_warning  TEXT           NOT NULL,          -- BR-LEGAL-16: NOT NULL bat buoc
    refund_policy   TEXT           NOT NULL,          -- BR-LEGAL-18: phai co
    insurance_info  TEXT,
    status          VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    guide_id        CHAR(36)       REFERENCES nguoi_dung(id) ON DELETE RESTRICT,
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- === BANG DAT_TOUR ===
CREATE TABLE dat_tour (
    id                        CHAR(36)      NOT NULL PRIMARY KEY,
    booking_code              VARCHAR(20)   NOT NULL UNIQUE,
    tour_id                   CHAR(36)      NOT NULL REFERENCES tour(id) ON DELETE RESTRICT,
    nguoi_dung_id             CHAR(36)      REFERENCES nguoi_dung(id) ON DELETE RESTRICT,
    contact_name              VARCHAR(255)  NOT NULL,
    contact_phone             VARCHAR(20)   NOT NULL,
    contact_email             VARCHAR(255),
    participant_count         INT           NOT NULL CHECK (participant_count >= 1),
    total_amount              DECIMAL(15,2) NOT NULL,
    status                    VARCHAR(30)   NOT NULL DEFAULT 'CONFIRMED',
    charge_to_room_folio_id   CHAR(36),
    qr_code_data              TEXT,                   -- BR-BIZ-33
    refund_policy_accepted    TINYINT(1)    NOT NULL DEFAULT 0,  -- BR-LEGAL-18
    attended                  TINYINT(1)    NOT NULL DEFAULT 0,
    cancelled_at              TIMESTAMP,
    created_at                TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at                TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_dat_tour_tour_id (tour_id),
    INDEX idx_dat_tour_nguoi_dung (nguoi_dung_id)
);

-- === BANG DANH_GIA ===
CREATE TABLE danh_gia (
    id              CHAR(36)     NOT NULL PRIMARY KEY,
    dat_tour_id     CHAR(36)     REFERENCES dat_tour(id) ON DELETE RESTRICT,
    dat_phong_id    CHAR(36)     REFERENCES dat_phong(id) ON DELETE RESTRICT,
    nguoi_dung_id   CHAR(36)     NOT NULL REFERENCES nguoi_dung(id) ON DELETE RESTRICT,
    rating          TINYINT      NOT NULL CHECK (rating BETWEEN 1 AND 5),
    noi_dung        TEXT,
    status          VARCHAR(30)  NOT NULL DEFAULT 'PENDING_MODERATION',
    review_type     VARCHAR(20)  NOT NULL,
    expired_at      TIMESTAMP,                         -- BR-BIZ-38: 30 ngay
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_review_dat_tour (dat_tour_id, nguoi_dung_id)  -- BR-BIZ-36: 1 review/booking
);
```

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Luồng UC16 — Đặt Tour (Happy Path)

```HTML
Customer ──POST /api/dat-tour──> DatTourController
                                      │ taoDatTour(req, username)
                                      v
                                 DatTourServiceImpl
                                      │
                                      │ [VALIDATE - Bước 1]
                                      │ - participantCount >= 1
                                      │ - refundPolicyAccepted = true
                                      │ - tourDate > today
                                      │
                                      │ [FIND - Bước 2]
                                      │──findById(tourId)──> TourRepository
                                      │<──Tour entity──────────────────────
                                      │
                                      │ [BUSINESS - Bước 3]
                                      │ UPDATE tour SET
                                      │   available_slots = available_slots - participantCount
                                      │   WHERE id = tourId
                                      │     AND available_slots >= participantCount
                                      │ (Atomic - BR-BIZ-31)
                                      │
                                      │ [SAVE - Bước 4]
                                      │──save(DatTour)──> DatTourRepository
                                      │ generateQrCode() (BR-BIZ-33)
                                      │ sendEmailWithQr()
                                      │
                                      │ [CONVERT+RETURN - Bước 5+6]
                                      v
                                 DatTourResponse
                                      │
DatTourController <──────────────────
      │ ResponseEntity.ok(response)
      v
201 Created -> Client
```

### 6.2. Luồng UC16 — Lỗi Hết Slot (Error Path)

```
Customer ──POST /api/dat-tour──> DatTourServiceImpl
                                      │ Tour.availableSlots = 1
                                      │ Request.participantCount = 3
                                      │
                                      │ UPDATE affected = 0 (1 < 3)
                                      │ throw CommonException(
                                      │   "Tour chi con 1 cho trong, khong du cho 3 nguoi")
                                      │
DatTourController <── CommonException
      │ GlobalExceptionHandler bat
      v
400 {"error": {"code": "TOUR-003", "message": "Tour chi con 1 cho..."}}
```

### 6.3. State Machine — TourBookingStatus

```
            taoDatTour()
[*] ──────────────────────> CONFIRMED
                                 │
                    huyDatTour() │         hoanTatTour() [Tour Guide confirm]
                                 │          (trigger email moi review)
                   (hoan slots)  │
                                 v                    v
                          CANCELLED          COMPLETED
                                            (BR-BIZ-35: du dieu kien gui review)

Invariant: COMPLETED khong duoc chuyen sang CANCELLED
Invariant: CANCELLED khong duoc chuyen sang COMPLETED
```

### 6.4. State Machine — ReviewStatus

```
guiDanhGia()
[*] ──────────────> PENDING_MODERATION
                           │
              ┌────────────┴────────────┐
              │                        │
         duyetDanhGia()           anDanhGia()
              │                        │
              v                        v
         APPROVED                   HIDDEN
         (public)               (khong hien thi)

Invariant: Chi Admin/Manager moi thay doi duoc status
Invariant: 1 DatTour chi co toi da 1 DanhGia (UNIQUE constraint)
```

---

## 7. Domain Event Catalog

### 7.1. Events Published

| Event Name         | Trigger                     | Publisher          | Subscriber                 | Async? |
| ------------------ | --------------------------- | ------------------ | -------------------------- | ------ |
| `TourBooked`     | `taoDatTour()` thanh cong | `DatTourService` | Email Service (QR ticket)  | Yes    |
| `TourCompleted`  | `hoanTatTour()` boi Guide | `DatTourService` | Email Service (moi review) | Yes    |
| `ReviewApproved` | `duyetDanhGia()`          | `DanhGiaService` | Notification (optional)    | No     |

### 7.2. Payload — TourBooked

```json
{
  "eventId": "uuid",
  "eventType": "TourBooked",
  "occurredAt": "2026-09-30T10:00:00Z",
  "version": "1.0",
  "payload": {
    "datTourId": "uuid",
    "bookingCode": "TK98765432",
    "tourId": "uuid",
    "tourName": "Tour Cu Lao Cham 1 ngay",
    "tourDate": "2026-10-05",
    "participantCount": 2,
    "totalAmount": 1400000,
    "qrCodeData": "eyJhbGciOiJIUzI1NiJ9...",
    "contactEmail": "guest@example.com"
  },
  "metadata": {
    "correlationId": "uuid",
    "causedBy": "nguoiDungId"
  }
}
```

---

## 8. Interface Specification

### 8.1. DatTourService Interface

```java
// com.dev.backend.service.DatTourService — @version 1.0
public interface DatTourService {
    /**
     * Tao don dat tour moi
     * @throws CommonException "Phai dong y chinh sach hoan tien" khi refundPolicyAccepted=false (BR-LEGAL-18)
     * @throws CommonException "Tour khong du cho" khi slots < participantCount (BR-BIZ-31)
     * @throws CommonException "Khong the dat tour cho ngay da qua" khi tourDate < today (BR-BIZ-32)
     * @throws CommonException "Khong tim thay tour" khi tourId khong ton tai
     */
    DatTourResponse taoDatTour(DatTourCreateRequest request, String username);

    /**
     * Huy dat tour — hoan slots ve tour
     * @throws CommonException "Khong the huy tour da hoan thanh" khi status=COMPLETED
     */
    DatTourResponse huyDatTour(String datTourId);

    /**
     * Lay Manifest (danh sach hanh khach) cho Tour Guide
     * Guide chi xem tour duoc phan cong cho minh (BR-BIZ-34)
     * @throws CommonException "Khong co quyen xem manifest nay" khi guide khong duoc phan cong
     */
    ManifestResponse layManifest(String guideId, String tourId);

    /**
     * Diem danh hanh khach bang QR Code
     */
    DatTourResponse diemDanh(String datTourId);

    /**
     * Tour Guide xac nhan hoan tat tour — trigger email moi review (BR-BIZ-35)
     */
    void hoanTatTour(String tourId, String guideId);
}
```

### 8.2. DanhGiaService Interface

```java
// com.dev.backend.service.DanhGiaService — @version 1.0
public interface DanhGiaService {
    /**
     * Gui danh gia sau khi hoan thanh tour/check-out
     * @throws CommonException "Chua hoan thanh tour/check-out" (BR-BIZ-35)
     * @throws CommonException "Da gui danh gia cho tour nay" khi duplicate (BR-BIZ-36)
     * @throws CommonException "Link danh gia da het han" khi qua 30 ngay (BR-BIZ-38)
     */
    DanhGiaResponse guiDanhGia(DanhGiaCreateRequest request, String username);

    DanhGiaResponse duyetDanhGia(String danhGiaId);
    DanhGiaResponse anDanhGia(String danhGiaId, String lyDo);
    List<DanhGiaResponse> layDanhSachChoTour(String tourId);
    List<DanhGiaResponse> layTatCaDanhGiaCho();   // Admin — bao gom PENDING_MODERATION
}
```

---

## 9. API Specification

### 9.1. Endpoints Table

| Method   | Path                                     | Auth   | Required Roles         | Description                    |
| -------- | ---------------------------------------- | ------ | ---------------------- | ------------------------------ |
| `GET`  | `/api/tours`                           | Public | —                     | Danh sach tour active          |
| `GET`  | `/api/tours/{id}`                      | Public | —                     | Chi tiet tour + safety warning |
| `POST` | `/api/dat-tour`                        | JWT    | `isAuthenticated()`  | Dat tour                       |
| `GET`  | `/api/dat-tour/my-tours`               | JWT    | `isAuthenticated()`  | Tour da dat cua toi            |
| `PUT`  | `/api/dat-tour/{id}/cancel`            | JWT    | `isAuthenticated()`  | Huy dat tour                   |
| `GET`  | `/api/dat-tour/guide/manifest`         | JWT    | `TOUR_GUIDE`         | Manifest cua Guide hom nay     |
| `POST` | `/api/dat-tour/{id}/diem-danh`         | JWT    | `TOUR_GUIDE`         | Diem danh hanh khach           |
| `POST` | `/api/dat-tour/tour/{tourId}/hoan-tat` | JWT    | `TOUR_GUIDE`         | Hoan tat tour                  |
| `POST` | `/api/danh-gia`                        | JWT    | `isAuthenticated()`  | Gui danh gia                   |
| `GET`  | `/api/danh-gia/tour/{tourId}`          | Public | —                     | Xem review APPROVED            |
| `PUT`  | `/api/danh-gia/{id}/duyet`             | JWT    | `ADMIN`, `MANAGER` | Duyet review                   |
| `PUT`  | `/api/danh-gia/{id}/an`                | JWT    | `ADMIN`, `MANAGER` | An review                      |
| `GET`  | `/api/admin/danh-gia`                  | JWT    | `ADMIN`, `MANAGER` | Tat ca review cho admin        |

### 9.2. Request / Response Schemas

#### `POST /api/dat-tour` — Dat Tour

**Request Body:**

```json
{
  "tourId": "uuid-tour",
  "participantCount": 2,
  "contactName": "Nguyen Van A",
  "contactPhone": "0901234567",
  "contactEmail": "vana@gmail.com",
  "refundPolicyAccepted": true,
  "chargeToRoomFolioId": null
}
```

**Response — 201 Created:**

```json
{
  "id": "uuid-dat-tour",
  "bookingCode": "TK98765432",
  "tourId": "uuid-tour",
  "tourName": "Tour Cu Lao Cham 1 ngay",
  "tourDate": "2026-10-05",
  "participantCount": 2,
  "totalAmount": 1400000,
  "status": "CONFIRMED",
  "qrCodeData": "eyJhbGciOiJIUzI1NiJ9...",
  "createdAt": "2026-09-30T09:30:00"
}
```

**Response — 400 (Thieu chap thuan chinh sach):**

```json
{
  "error": {
    "code": "TOUR-001",
    "message": "Phai dong y chinh sach hoan tien truoc khi dat tour"
  }
}
```

**Response — 400 (Het slot):**

```json
{
  "error": {
    "code": "TOUR-003",
    "message": "Tour chi con 1 cho trong, khong du cho 2 nguoi tham gia"
  }
}
```

#### `GET /api/dat-tour/guide/manifest?tourId={id}` — Manifest HDV

**Response — 200:**

```json
{
  "tourId": "uuid-tour",
  "tourName": "Tour Cu Lao Cham 1 ngay",
  "tourDate": "2026-10-05",
  "totalParticipants": 15,
  "attendedCount": 10,
  "bookings": [
    {
      "datTourId": "uuid",
      "bookingCode": "TK123",
      "contactName": "Nguyen Van A",
      "participantCount": 2,
      "attended": false,
      "status": "CONFIRMED"
    }
  ]
}
```

#### `POST /api/danh-gia` — Gui Danh gia

**Request Body:**

```json
{
  "datTourId": "uuid-dat-tour",
  "rating": 5,
  "noiDung": "Tour rat tuyet, huong dan vien nhiet tinh!",
  "reviewType": "TOUR"
}
```

**Response — 201:**

```json
{
  "id": "uuid-review",
  "tourName": "Tour Cu Lao Cham 1 ngay",
  "rating": 5,
  "noiDung": "Tour rat tuyet...",
  "status": "PENDING_MODERATION",
  "createdAt": "2026-09-30T10:00:00"
}
```

---

## 10. Bảng mã lỗi (Error Codes)

| Code           | HTTP | Message (VI)                                 | Trigger Condition                                  |
| -------------- | ---- | -------------------------------------------- | -------------------------------------------------- |
| `TOUR-001`   | 400  | Phai dong y chinh sach hoan tien             | `refundPolicyAccepted = false` (BR-LEGAL-18)     |
| `TOUR-002`   | 404  | Khong tim thay tour                          | `tourId` khong ton tai                           |
| `TOUR-003`   | 400  | Tour khong du cho                            | `available_slots < participantCount` (BR-BIZ-31) |
| `TOUR-004`   | 400  | Khong the dat tour cho ngay da qua           | `tourDate < today` (BR-BIZ-32)                   |
| `TOUR-005`   | 403  | Guide khong duoc xem Manifest cua Guide khac | `guideId != assignedGuideId` (BR-BIZ-34)         |
| `TOUR-006`   | 400  | Khong the huy tour da hoan thanh             | `status = COMPLETED`                             |
| `TOUR-007`   | 404  | Khong tim thay don dat tour                  | `datTourId` khong ton tai                        |
| `REVIEW-001` | 403  | Chua du dieu kien gui danh gia               | Tour chua COMPLETED (BR-BIZ-35)                    |
| `REVIEW-002` | 409  | Da gui danh gia cho tour nay                 | Duplicate review (BR-BIZ-36)                       |
| `REVIEW-003` | 400  | Link danh gia da het han                     | Qua 30 ngay (BR-BIZ-38)                            |
| `REVIEW-004` | 404  | Khong tim thay danh gia                      | `danhGiaId` khong ton tai                        |

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] ADR-001 MVC Architecture da Accepted
- [ ] Schema `tour`, `dat_tour`, `danh_gia` da duoc migrate vao DB
- [ ] Module 1 (Auth/JWT) da hoat dong
- [ ] Email Service da cau hinh

### 11.2. Pre-Migration Checklist

- [ ] Backup DB: `mysqldump hotel_management > backup_20260930.sql`
- [ ] Kiem tra FK: `tour.guide_id` tham chieu dung bang `nguoi_dung`
- [ ] Kiem tra UNIQUE: `danh_gia(dat_tour_id, nguoi_dung_id)`

### 11.3. Implementation Steps — theo ADR-001 CP-09

```
Buoc 1: Entity
  Tour.java, DatTour.java, DanhGia.java
  Enums: TourStatus, TourBookingStatus, ReviewStatus

Buoc 2: Repository
  TourRepository.java
  DatTourRepository.java
  DanhGiaRepository.java (existsByDatTour_IdAndNguoiDung_Id)

Buoc 3+4: DTO
  request/: DatTourCreateRequest, DanhGiaCreateRequest
  response/: TourResponse, DatTourResponse, ManifestResponse, DanhGiaResponse

Buoc 5: Service Interface
  AdminTourService.java, DatTourService.java, DanhGiaService.java

Buoc 6: ServiceImpl (QUAN TRONG nhat)
  AdminTourServiceImpl.java
  DatTourServiceImpl.java   <- BR-BIZ-31 (atomic UPDATE), BR-LEGAL-18 (consent check)
  DanhGiaServiceImpl.java   <- BR-BIZ-35 (check COMPLETED), BR-BIZ-36 (no duplicate), BR-BIZ-38 (30 days)

Buoc 7: Controller
  AdminTourController.java, DanhGiaController.java
```

### 11.4. Deployment Checklist (Smoke Test)

- [ ] `GET /api/tours` tra 200 va danh sach tour co `safetyWarning` khong null
- [ ] `POST /api/dat-tour` voi `refundPolicyAccepted: false` → 400 TOUR-001
- [ ] Dat tour khi het slot → 400 TOUR-003
- [ ] Tour Guide goi manifest cua Guide khac → 403 TOUR-005
- [ ] Gui review duplicate → 409 REVIEW-002
- [ ] Review vua tao co status = PENDING_MODERATION, khong phai APPROVED

---

## 12. Rollback & Incident Runbook

### 12.1. Dieu kien kich hoat Rollback

| Dieu kien                                | Phan ung                  |
| ---------------------------------------- | ------------------------- |
| `available_slots` bi am (over-booking) | Rollback ngay, fix by SQL |
| Review hien thi public khi chua duyet    | An review bat buoc ngay   |
| QR Code trung nhau                       | Rollback, sinh lai QR     |

### 12.2. Rollback SQL

```sql
-- Khoi phuc slots neu co over-booking
UPDATE tour
SET available_slots = max_capacity - (
    SELECT COUNT(participant_count) FROM dat_tour
    WHERE tour_id = tour.id AND status = 'CONFIRMED'
)
WHERE id = '[tour_id_bi_loi]';

-- An review neu xuat hien public chua duyet
UPDATE danh_gia SET status = 'HIDDEN'
WHERE status = 'APPROVED'
  AND created_at > '[thoi_diem_incident]';
```

---

## 14. Phương pháp Xác minh

### 14.1. Database Inspection

```sql
-- Kiem tra tour con slots sau khi dat
SELECT id, ten_tour, max_capacity, available_slots
FROM tour WHERE id = '[tour_id]';

-- Kiem tra dat_tour da tao
SELECT id, booking_code, status, participant_count, refund_policy_accepted
FROM dat_tour WHERE tour_id = '[tour_id]'
ORDER BY created_at DESC;

-- Kiem tra review chua duyet
SELECT id, rating, status, created_at
FROM danh_gia WHERE status = 'PENDING_MODERATION'
ORDER BY created_at ASC;

-- Kiem tra UNIQUE constraint (khong co review duplicate)
SELECT dat_tour_id, nguoi_dung_id, COUNT(*) as so_review
FROM danh_gia
GROUP BY dat_tour_id, nguoi_dung_id
HAVING so_review > 1;
-- Expected: no rows
```

### 14.2. Log Verification

```bash
# Kiem tra log dat tour thanh cong
kubectl logs -l app=backend | grep "taoDatTour" | tail -10

# Kiem tra khong co over-booking
kubectl logs -l app=backend | grep "Tour khong du cho" | tail -5
```

---

## 15. Mẫu thử thực tế (API Verification Samples)

### 15.1. Happy Path — Dat Tour

```bash
# Dang nhap lay token truoc
TOKEN="Bearer eyJhbGciOiJIUzI1NiJ9..."

# Dat tour
curl -X POST http://localhost:8080/api/dat-tour \
  -H "Authorization: $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "tourId": "uuid-tour",
    "participantCount": 2,
    "contactName": "Nguyen Van A",
    "contactPhone": "0901234567",
    "contactEmail": "vana@gmail.com",
    "refundPolicyAccepted": true
  }'
# Expected: 201 {"bookingCode": "TK...", "status": "CONFIRMED", "qrCodeData": "..."}
```

### 15.2. Error Path — Chua Chap Thuan Chinh Sach

```bash
curl -X POST http://localhost:8080/api/dat-tour \
  -H "Authorization: $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "tourId": "uuid-tour",
    "participantCount": 2,
    "contactName": "Nguyen Van A",
    "contactPhone": "0901234567",
    "refundPolicyAccepted": false
  }'
# Expected: 400 {"error": {"code": "TOUR-001", "message": "Phai dong y chinh sach..."}}
```

### 15.3. Guide xem Manifest

```bash
GUIDE_TOKEN="Bearer [token cua Tour Guide]"
curl -X GET "http://localhost:8080/api/dat-tour/guide/manifest?tourId=uuid-tour" \
  -H "Authorization: $GUIDE_TOKEN"
# Expected: 200 {"tourName": "...", "bookings": [...]}
```

### 15.4. Gui Danh gia

```bash
# Chi hoat dong sau khi tour COMPLETED
curl -X POST http://localhost:8080/api/danh-gia \
  -H "Authorization: $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "datTourId": "uuid-dat-tour",
    "rating": 5,
    "noiDung": "Tour rat tuyet!",
    "reviewType": "TOUR"
  }'
# Expected: 201 {"status": "PENDING_MODERATION"}
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint                                  | `GUEST`     | `CUSTOMER`  | `TOUR_GUIDE` | `RECEPTIONIST` | `MANAGER` | `ADMIN` |
| ----------------------------------------- | ------------- | ------------- | -------------- | ---------------- | ----------- | --------- |
| `GET /api/tours`                        | OK            | OK            | OK             | OK               | OK          | OK        |
| `GET /api/tours/{id}`                   | OK            | OK            | OK             | OK               | OK          | OK        |
| `POST /api/dat-tour`                    | NO            | OK            | NO             | OK (walk-in)     | OK          | OK        |
| `GET /api/dat-tour/my-tours`            | NO            | OK (Own)      | NO             | NO               | OK (All)    | OK (All)  |
| `PUT /api/dat-tour/{id}/cancel`         | NO            | OK (Own)      | NO             | OK               | OK          | OK        |
| `GET /api/dat-tour/guide/manifest`      | NO            | NO            | OK (Own tours) | NO               | OK (All)    | OK (All)  |
| `POST /api/dat-tour/{id}/diem-danh`     | NO            | NO            | OK (Own)       | NO               | OK          | OK        |
| `POST /api/dat-tour/tour/{id}/hoan-tat` | NO            | NO            | OK (Own)       | NO               | OK          | OK        |
| `POST /api/danh-gia`                    | NO            | OK (sau tour) | NO             | NO               | NO          | OK        |
| `GET /api/danh-gia/tour/{id}`           | OK (APPROVED) | OK            | OK             | OK               | OK          | OK        |
| `PUT /api/danh-gia/{id}/duyet`          | NO            | NO            | NO             | NO               | OK          | OK        |
| `PUT /api/danh-gia/{id}/an`             | NO            | NO            | NO             | NO               | OK          | OK        |
| `GET /api/admin/danh-gia`               | NO            | NO            | NO             | NO               | OK          | OK        |

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1 Constraint Summary Table

| #   | Constraint                                                                              | Source          | Verified   |
| --- | --------------------------------------------------------------------------------------- | --------------- | ---------- |
| C1  | Toan bo code MOD04 PHAI theo MVC: Controller -> ServiceImpl -> Repository               | ADR-001         | 2026-09-30 |
| C2  | Controller KHONG duoc chua logic nghiep vu (validate slots, check duplicate review)     | ADR-001 CP-01   | 2026-09-30 |
| C3  | Controller KHONG duoc return Entity — phai return DTO                                  | ADR-001 CP-05   | 2026-09-30 |
| C4  | Logic chong over-booking PHAI dung atomic UPDATE trong @Transactional                   | BR-BIZ-31       | 2026-09-30 |
| C5  | `refundPolicyAccepted` PHAI duoc validate = true trong ServiceImpl                    | BR-LEGAL-18     | 2026-09-30 |
| C6  | `safetyWarning` trong Entity Tour PHAI la NOT NULL                                    | BR-LEGAL-16     | 2026-09-30 |
| C7  | Tour Guide chi xem manifest cua tour co`guide_id = currentUserId`                     | BR-BIZ-34       | 2026-09-30 |
| C8  | Truoc khi luu DanhGia: check (a) tour COMPLETED (b) chua co review (c) chua qua 30 ngay | BR-BIZ-35,36,38 | 2026-09-30 |
| C9  | DanhGia.status mac dinh = PENDING_MODERATION, khong bao gio APPROVED ngay               | BR-BIZ-37       | 2026-09-30 |
| C10 | Username/guideId lay tu Authentication truyen tu Controller, khong hardcode             | ADR-001 CP-06   | 2026-09-30 |

### 17.2. Inject Prompt

```
Theo ADR-001 (MVC) va MOD04-IMP-001:

1. Thu tu tao file PHAI la:
   Entity -> Repository -> DTO Request -> DTO Response -> Service Interface -> ServiceImpl -> Controller

2. DatTourServiceImpl.taoDatTour() PHAI theo 6 buoc:
   VALIDATE -> FIND -> BUSINESS (atomic) -> SAVE -> CONVERT -> RETURN

3. Chong over-booking bang query trong @Transactional:
   UPDATE tour SET available_slots = available_slots - :count
   WHERE id = :id AND available_slots >= :count
   Neu affected = 0 -> throw CommonException("Tour chi con X cho trong")

4. Guide isolation:
   if (!tour.getGuideId().equals(currentGuideId))
     throw new CommonException("Khong co quyen xem manifest nay");

5. Truoc khi luu DanhGia, kiem tra tuan tu trong ServiceImpl:
   a) DatTour.status == COMPLETED
   b) !danhGiaRepo.existsByDatTour_IdAndNguoiDung_Id(datTourId, userId)
   c) LocalDate.now().isBefore(datTour.getCreatedAt().toLocalDate().plusDays(30))

6. KHONG duoc tra Entity ra API. Phai chuyen qua DTO Response.

7. Tat ca Exception dung CommonException voi message Tieng Viet ro rang.
```

---

*EDS v2.0 — ISP392-SU26 G2 — Module 4: Tour Booking & Feedback*
*Tham chieu ADR: 03_Design/ADR/ADR-001_MVC-Architecture.md*
*Coding Convention: 03_Design/ADR/CODING-CONVENTION_MVC.md*
*Tao ngay: 2026-09-30*
