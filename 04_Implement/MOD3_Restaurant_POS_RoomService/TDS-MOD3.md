# TECHNICAL DESIGN SPECIFICATION (TDS)
# MOD3 — RESTAURANT POS & ROOM SERVICE

| Field | Value |
|-------|-------|
| **Document ID** | `HOS-MOD3-IMP-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Approved` |
| **Document Owner** | `IS2005-G2 Tech Lead` |
| **Author** | `IS2005-G2 Backend Team` |
| **Reviewed by** | `Tech Lead` |
| **DPO Sign-off** | `[ ] Pending` *(module không xử lý PII trực tiếp — chỉ liên kết booking_id)* |
| **Approved by** | `Principal Architect` |
| **Last Review** | `2026-09-30` |
| **Based on EDS** | `v2.0` |
| **Based on ADR** | `ADR-001 — MVC Architecture` |
| **Based on Convention** | `CODING-CONVENTION.md v1.0` |

---

## CHANGELOG

> **Policy 4.4 — Immutable History:** Không bao giờ xóa thông tin cũ.

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | IS2005-G2 Backend Team | Tạo tài liệu lần đầu — TDS & TDD cho Module 3 |

---

## MỤC LỤC

1. [Tổng quan Module](#1-tổng-quan-module)
2. [Ma trận Truy vết](#2-ma-trận-truy-vết-traceability-matrix)
3. [Architecture Decision Records](#3-architecture-decision-records)
4. [Non-Functional Requirements & SLA](#4-non-functional-requirements--sla)
5. [Static Modeling — Cấu trúc Code](#5-static-modeling--cấu-trúc-code)
6. [Dynamic Modeling — Luồng xử lý](#6-dynamic-modeling--luồng-xử-lý)
7. [Domain Event Catalog](#7-domain-event-catalog)
8. [Interface Specification](#8-interface-specification)
9. [API Specification](#9-api-specification)
10. [Bảng mã lỗi](#10-bảng-mã-lỗi-error-codes)
11. [Quy trình Triển khai](#11-quy-trình-triển-khai)
12. [Rollback & Incident Runbook](#12-rollback--incident-runbook)
13. [Bảng tổng hợp phân quyền](#13-bảng-tổng-hợp-phân-quyền-authorization-matrix)
14. [AI Prompt Constraints — CASE 2.0](#14-ai-prompt-constraints--case-20)

---

## 1. Tổng quan Module

Module 3 vận hành **điểm bán hàng F&B (Restaurant POS)** và **dịch vụ phòng (Room Service)** của PhucNguyen Resort. Đây là tầng trung gian kết nối `Guest → Kitchen → Master Folio`, thực hiện ghi nợ chi phí ăn uống vào hóa đơn phòng để thanh toán tổng hợp tại Check-out.

| Field | Value |
|-------|-------|
| **Module Name** | `Restaurant POS & Room Service` |
| **Bounded Context** | `F&B Operations` |
| **Data Classification** | `Internal` *(không chứa PII trực tiếp — chỉ liên kết `booking_id`, `guest_id`)* |
| **Compliance Scope** | `TCVN 4391:2015` *(Room Service 24/7 chuẩn 5 sao)*, `NĐ 356/2025` *(gián tiếp qua Folio)* |
| **Upstream Dependencies** | `Module 1 — Auth` (JWT xác thực), `Module 2 — Room Reservation` (booking status CHECKED_IN) |
| **Downstream Consumers** | `Module 5 — Consolidated Billing` (Folio items → Invoice) |

### 1.1. Phạm vi Use Case

| UC | Tên | Actor | Priority |
|----|-----|-------|----------|
| **UC11** | Đặt món ăn giao về phòng (Room Service) | Customer (CHECKED_IN), Receptionist | 🟠 High |
| **UC12** | Đặt bàn nhà hàng | Customer, Guest, F&B Staff | 🟡 Medium |
| **UC13** | Quản lý KOT — Kitchen Order Ticket | F&B Staff | 🔴 Critical |
| **UC14** | Ghi nợ tiền ăn vào hóa đơn phòng (Charge to Room) | F&B Staff, Customer | 🔴 Critical |

### 1.2. Business Rules áp dụng (BR liên quan)

| BR ID | Tóm tắt | Mức độ |
|-------|---------|--------|
| BR-BIZ-23 | Room Service chỉ cho Guest CHECKED_IN | 🔴 Critical |
| BR-BIZ-24 | Room Service 24/7 (TCVN 4391:2015) | 🟡 Medium |
| BR-BIZ-25 | KOT không rollback từ COOKING về PENDING | 🟠 High |
| BR-BIZ-26 | Strict Concurrency — Chống Double-Booking Bàn | 🔴 Critical |
| BR-BIZ-27 | Charge to Room chỉ với Guest CHECKED_IN | 🔴 Critical |
| BR-BIZ-28 | KOT phải có ít nhất 1 item | 🟡 Medium |
| BR-BIZ-29 | Ghi timestamp cho mỗi KOT transition | 🟡 Medium |
| BR-BIZ-30 | Menu SOLD_OUT tự động ẩn | 🟡 Medium |
| BR-BIZ-26A | Hostess Board mặc định theo ngày hiện tại | 🟠 High |
| BR-BIZ-26B | Table Reservation State Machine | 🔴 Critical |
| BR-BIZ-26C | No-Show Policy 30 phút | 🟠 High |
| BR-BIZ-26D | Đổi bàn kiểm tra capacity và slot trống | 🟠 High |
| BR-BIZ-26E | Walk-in phải tạo reservation record | 🟡 Medium |
| BR-DATA-05A | Unique active table slot (DB constraint) | 🔴 Critical |
| BR-TECH-04 | Real-time KOT < 3 giây (WebSocket/SSE) | 🔴 Critical |

---

## 2. Ma trận Truy vết (Traceability Matrix)

> **Policy:** Không viết code nếu không biết code đó phục vụ Rule nào.

| Requirement ID | Loại | Mô tả yêu cầu | Thành phần Code | ADR liên quan |
|----------------|------|---------------|-----------------|---------------|
| UC11 | Use Case | Đặt món Room Service | `KotController.createRoomServiceOrder()` | ADR-001 |
| UC12 | Use Case | Đặt bàn nhà hàng | `TableReservationController.create()` | ADR-001 |
| UC13 | Use Case | Quản lý KOT | `KotController.updateStatus()` | ADR-001 |
| UC14 | Use Case | Charge to Room | `FolioController.chargeToRoom()` | ADR-001 |
| BR-BIZ-23 | Business Rule | Verify CHECKED_IN trước Room Service | `KotService.validateCheckedInStatus()` | ADR-001 |
| BR-BIZ-25 | Business Rule | KOT state machine | `KotService.transitionStatus()` | ADR-001 |
| BR-BIZ-26 | Business Rule | Concurrency bàn ăn | `TableReservationRepository` (DB unique constraint) | ADR-001 |
| BR-BIZ-27 | Business Rule | Charge to Room chỉ CHECKED_IN | `FolioService.addFnbCharge()` | ADR-001 |
| BR-BIZ-29 | Business Rule | KOT timestamps | `KotEntity` (cooking_started_at, delivered_at) | ADR-001 |
| BR-DATA-05A | Data Rule | Unique active table slot | `TableReservationEntity` (DB UNIQUE INDEX) | ADR-001 |
| BR-TECH-04 | Tech Rule | WebSocket < 3s | `KitchenWebSocketService` | ADR-001 |

---

## 3. Architecture Decision Records

### ADR-001 (Tham chiếu) — MVC Architecture

> Xem chi tiết: [`03_Design/ADR/ADR-001_MVC-Architecture.md`](../../03_Design/ADR/ADR-001_MVC-Architecture.md)

| Field | Value |
|-------|-------|
| **Status** | `Accepted` |
| **Date** | `2026-09-30` |

**Áp dụng cho Module 3:**
- `KotController`, `TableReservationController`, `FolioController` → `com.dev.backend.controller`
- `KotService` (interface) + `KotServiceImpl` → `com.dev.backend.service` + `.impl`
- `KotRepository`, `TableReservationRepository`, `GuestFolioRepository` → `com.dev.backend.repository`
- `Kot`, `TableReservation`, `GuestFolio`, `MenuItem` → `com.dev.backend.entity`
- `KotRequest`, `TableReservationRequest` → `com.dev.backend.dto.request`
- `KotResponse`, `TableReservationResponse`, `FolioItemResponse` → `com.dev.backend.dto.response`
- `KotMapper`, `TableReservationMapper`, `FolioMapper` → `com.dev.backend.mapper`

### ADR-MOD3-001 — KOT Real-time: WebSocket vs SSE

| Field | Value |
|-------|-------|
| **Status** | `Accepted` |
| **Deciders** | `IS2005-G2 Backend Team` |
| **Date** | `2026-09-30` |

#### Bối cảnh
Kitchen Dashboard cần nhận KOT mới trong < 3 giây (BR-TECH-04). Cần quyết định cơ chế push real-time.

#### Các phương án đã xem xét

| Phương án | Mô tả | Ưu điểm | Nhược điểm |
|-----------|-------|----------|------------|
| A — Polling | Client poll mỗi 2s | Đơn giản | Tốn resource, latency cao |
| B — WebSocket | Kết nối 2 chiều full-duplex | Latency thấp, push từ server | Cần maintain connection pool |
| C — SSE (Server-Sent Events) | Push 1 chiều từ server | Đơn giản hơn WebSocket, HTTP/1.1 compatible | Chỉ server→client |

#### Quyết định
> Chọn **Phương án C — SSE** (Server-Sent Events) vì Kitchen Dashboard chỉ cần nhận data từ server (server→client), không cần 2 chiều. SSE đơn giản hơn WebSocket, tích hợp tốt với Spring Boot `SseEmitter`.

#### Hệ quả
**Tích cực:**
- Tích hợp native với Spring Boot (`SseEmitter`)
- Không cần thư viện bên ngoài
- Auto-reconnect tích hợp sẵn trên browser

**Tiêu cực / Trade-offs:**
- Chỉ 1 chiều — Staff không thể gửi dữ liệu về qua SSE (phải dùng REST cho update status)
- Browser limit: tối đa 6 SSE connections/domain (đủ cho scope này)

### ADR-MOD3-002 — KOT State Machine Enforcement

| Field | Value |
|-------|-------|
| **Status** | `Accepted` |
| **Deciders** | `IS2005-G2 Backend Team` |
| **Date** | `2026-09-30` |

#### Quyết định
> State machine `PENDING → COOKING → DELIVERED` (hoặc `PENDING → CANCELLED`) được enforce tại **Service layer**, không phải Controller. Service throws `IllegalStateTransitionException` nếu vi phạm (BR-BIZ-25).

---

## 4. Non-Functional Requirements & SLA

### 4.1. Performance & Availability

| Category | Requirement | Target SLA | Measurement Method |
|----------|-------------|------------|---------------------|
| Latency | API response (p99) | `< 300ms` | JMeter load test |
| KOT Push | SSE delivery time | `< 3 giây` (BR-TECH-04) | End-to-end timer test |
| Availability | Kitchen Dashboard uptime | `99.5%` | Uptime monitor |
| Concurrency | Bàn đặt đồng thời | 0 double-booking | Concurrent JUnit test |

### 4.2. Data Integrity

| Category | Requirement | Verification |
|----------|-------------|--------------|
| KOT timestamps | Ghi đủ created_at, cooking_started_at, delivered_at | DB query kiểm tra |
| Folio integrity | Mọi charge_to_room phải có booking_id hợp lệ | FK constraint |
| Table slot uniqueness | Không 2 booking active cùng bàn cùng slot | UNIQUE INDEX |

### 4.3. Security

| Category | Requirement | Compliance |
|----------|-------------|------------|
| Room Service auth | Verify CHECKED_IN status ở API layer | BR-BIZ-23 |
| Charge to Room auth | Verify CHECKED_IN + Role FB_STAFF | BR-BIZ-27 |
| KOT access | Chỉ FB_STAFF được update KOT status | RBAC |

---

## 5. Static Modeling — Cấu trúc Code

### 5.1. Package Structure (theo ADR-001)

```
com.dev.backend/
│
├── controller/
│   ├── KotController.java                  ← UC11 + UC13: Room Service & KOT management
│   ├── TableReservationController.java     ← UC12: Đặt bàn
│   └── FolioController.java               ← UC14: Charge to Room
│
├── service/
│   ├── KotService.java                    ← Interface
│   ├── TableReservationService.java       ← Interface
│   ├── FolioService.java                  ← Interface (dùng chung với Module 2/5)
│   ├── KitchenSseService.java             ← SSE push service (ADR-MOD3-001)
│   └── impl/
│       ├── KotServiceImpl.java
│       ├── TableReservationServiceImpl.java
│       └── FolioServiceImpl.java
│
├── repository/
│   ├── KotRepository.java
│   ├── KotItemRepository.java
│   ├── TableReservationRepository.java
│   ├── MenuItemRepository.java
│   └── GuestFolioRepository.java
│
├── entity/
│   ├── Kot.java                           ← Kitchen Order Ticket
│   ├── KotItem.java                       ← Chi tiết món trong KOT
│   ├── TableReservation.java              ← Đặt bàn
│   ├── MenuItem.java                      ← Danh mục món ăn
│   └── GuestFolio.java                   ← Hóa đơn phòng
│
├── dto/
│   ├── request/
│   │   ├── KotRequest.java               ← Tạo order Room Service
│   │   ├── KotStatusUpdateRequest.java   ← Cập nhật trạng thái KOT
│   │   └── TableReservationRequest.java  ← Đặt bàn
│   └── response/
│       ├── KotResponse.java
│       ├── KotItemResponse.java
│       ├── TableReservationResponse.java
│       ├── MenuItemResponse.java
│       └── FolioItemResponse.java
│
├── mapper/
│   ├── KotMapper.java
│   ├── TableReservationMapper.java
│   └── FolioMapper.java
│
└── constant/enums/
    ├── KotStatus.java                    ← PENDING, COOKING, DELIVERED, CANCELLED
    ├── TableReservationStatus.java       ← CONFIRMED, SEATED, COMPLETED, CANCELLED, NO_SHOW
    └── MenuItemStatus.java               ← AVAILABLE, SOLD_OUT, HIDDEN
```

### 5.2. Entity Definitions (JPA)

#### Entity: `Kot` (Kitchen Order Ticket)

```java
// File: src/main/java/com/dev/backend/entity/Kot.java
package com.dev.backend.entity;

import com.dev.backend.constant.enums.KotStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "kots")                          // ← tên bảng: snake_case, số nhiều
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Kot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "VARCHAR(36)")
    private String id;                          // UUID — BR-DATA-05: tránh enumeration attack

    @Column(name = "booking_id", nullable = false)
    private String bookingId;                   // FK logic đến Booking (Module 2)

    @Column(name = "room_number", nullable = false, length = 20)
    private String roomNumber;                  // Phòng cần giao món

    @Column(name = "guest_id", nullable = false)
    private String guestId;                     // Người đặt món

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private KotStatus status;                   // BR-BIZ-25: state machine enforcement

    @Column(name = "special_notes", length = 500)
    private String specialNotes;               // Ghi chú dị ứng / yêu cầu đặc biệt

    @Column(name = "folio_charged")
    private Boolean folioCharged = false;      // UC14: đã charge to room chưa

    // Timestamps (BR-BIZ-29: ghi nhận thời gian KOT transitions)
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;           // Thời điểm tạo KOT

    @Column(name = "cooking_started_at")
    private LocalDateTime cookingStartedAt;   // Thời điểm bắt đầu nấu

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;         // Thời điểm giao món

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "kot", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<KotItem> items;               // Danh sách món trong KOT

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.status = KotStatus.PENDING;       // Trạng thái khởi đầu luôn là PENDING
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
```

#### Entity: `KotItem` (Chi tiết món trong KOT)

```java
// File: src/main/java/com/dev/backend/entity/KotItem.java
package com.dev.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity
@Table(name = "kot_items")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KotItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "VARCHAR(36)")
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kot_id", nullable = false)
    private Kot kot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_item_id", nullable = false)
    private MenuItem menuItem;

    @Column(name = "quantity", nullable = false)
    private Integer quantity;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;              // BR-DATA-02: DECIMAL(15,2)

    @Column(name = "subtotal", nullable = false, precision = 15, scale = 2)
    private BigDecimal subtotal;               // = quantity × unitPrice
}
```

#### Entity: `TableReservation` (Đặt bàn nhà hàng)

```java
// File: src/main/java/com/dev/backend/entity/TableReservation.java
package com.dev.backend.entity;

import com.dev.backend.constant.enums.TableReservationStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "table_reservations",
    uniqueConstraints = {
        // BR-DATA-05A: Unique active table slot — không double-booking bàn
        @UniqueConstraint(
            name = "uq_dat_ban_slot",
            columnNames = {"ban_an_id", "reservation_date", "slot_start", "active_slot"}
        )
    }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TableReservation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "VARCHAR(36)")
    private String id;

    @Column(name = "ban_an_id", nullable = false)
    private String banAnId;                    // ID bàn ăn vật lý

    @Column(name = "customer_name", nullable = false, length = 200)
    private String customerName;

    @Column(name = "customer_phone", length = 20)
    private String customerPhone;

    @Column(name = "guest_id")
    private String guestId;                    // null nếu là walk-in

    @Column(name = "reservation_date", nullable = false)
    private LocalDate reservationDate;

    @Column(name = "slot_start", nullable = false)
    private LocalTime slotStart;

    @Column(name = "slot_end", nullable = false)
    private LocalTime slotEnd;

    @Column(name = "party_size", nullable = false)
    private Integer partySize;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TableReservationStatus status;     // BR-BIZ-26B: state machine

    // BR-DATA-05A: active_slot = 'Y' khi CONFIRMED/SEATED, NULL khi CANCELLED/NO_SHOW/COMPLETED
    @Column(name = "active_slot", length = 1)
    private String activeSlot;                // 'Y' hoặc NULL (không dùng 'N')

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "no_show_checked_at")
    private LocalDateTime noShowCheckedAt;    // BR-BIZ-26C: timestamp kiểm tra no-show

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
```

#### Entity: `GuestFolio` (Khoản nợ phòng)

```java
// File: src/main/java/com/dev/backend/entity/GuestFolio.java
package com.dev.backend.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "guest_folios")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuestFolio {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(columnDefinition = "VARCHAR(36)")
    private String id;

    @Column(name = "booking_id", nullable = false)
    private String bookingId;                  // BR-DATA-06: BẮT BUỘC có booking_id hợp lệ

    @Column(name = "item_type", nullable = false, length = 20)
    private String itemType;                   // "F&B", "TOUR", "ROOM_CHARGE"

    @Column(name = "reference_id", nullable = false)
    private String referenceId;               // KOT ID hoặc TourBooking ID

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;                // BR-DATA-02: DECIMAL(15,2)

    @Column(name = "status", nullable = false, length = 20)
    private String status;                    // "UNPAID", "PAID"

    @Column(name = "charged_at", nullable = false)
    private LocalDateTime chargedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        this.createdAt = LocalDateTime.now();
        this.chargedAt = LocalDateTime.now();
        this.status = "UNPAID";               // Mặc định UNPAID khi mới tạo
    }
}
```

#### Enum: `KotStatus`

```java
// File: src/main/java/com/dev/backend/constant/enums/KotStatus.java
package com.dev.backend.constant.enums;

// BR-BIZ-25: State machine hợp lệ
// PENDING → COOKING → DELIVERED
// PENDING → CANCELLED (chỉ khi chưa COOKING)
public enum KotStatus {
    PENDING,     // Vừa tạo — chờ bếp xác nhận
    COOKING,     // Đang chế biến
    DELIVERED,   // Đã giao món
    CANCELLED    // Hủy (chỉ từ PENDING)
}
```

#### Enum: `TableReservationStatus`

```java
// File: src/main/java/com/dev/backend/constant/enums/TableReservationStatus.java
package com.dev.backend.constant.enums;

// BR-BIZ-26B: State machine
// CONFIRMED → SEATED → COMPLETED
// CONFIRMED → CANCELLED / NO_SHOW
public enum TableReservationStatus {
    CONFIRMED,   // Đã xác nhận
    SEATED,      // Khách đã ngồi vào bàn
    COMPLETED,   // Hoàn tất bữa ăn
    CANCELLED,   // Hủy
    NO_SHOW      // Không đến sau 30 phút (BR-BIZ-26C)
}
```

### 5.3. DTO Definitions

#### Request: `KotRequest`

```java
// File: src/main/java/com/dev/backend/dto/request/KotRequest.java
package com.dev.backend.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public class KotRequest {

    @NotBlank(message = "bookingId là bắt buộc")
    private String bookingId;

    @NotBlank(message = "roomNumber là bắt buộc")
    private String roomNumber;

    @NotNull(message = "Phải có ít nhất 1 món")   // BR-BIZ-28
    @Size(min = 1, message = "Phải có ít nhất 1 món")
    @Valid
    private List<KotItemRequest> items;

    @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
    private String specialNotes;

    // Getters/Setters (Lombok @Data)
}
```

#### Request: `KotStatusUpdateRequest`

```java
// File: src/main/java/com/dev/backend/dto/request/KotStatusUpdateRequest.java
package com.dev.backend.dto.request;

import com.dev.backend.constant.enums.KotStatus;
import jakarta.validation.constraints.NotNull;

public class KotStatusUpdateRequest {

    @NotNull(message = "Status là bắt buộc")
    private KotStatus status;    // Chỉ nhận COOKING, DELIVERED, CANCELLED

    // Getters/Setters (Lombok @Data)
}
```

#### Response: `KotResponse`

```java
// File: src/main/java/com/dev/backend/dto/response/KotResponse.java
package com.dev.backend.dto.response;

import com.dev.backend.constant.enums.KotStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

// Dùng Java Record — immutable
public record KotResponse(
    String id,
    String bookingId,
    String roomNumber,
    KotStatus status,
    List<KotItemResponse> items,
    BigDecimal totalAmount,
    String specialNotes,
    Boolean folioCharged,
    LocalDateTime createdAt,
    LocalDateTime cookingStartedAt,
    LocalDateTime deliveredAt
) {}
```

---

## 6. Dynamic Modeling — Luồng xử lý

### 6.1. Sequence Diagram — UC11: Room Service (Happy Path)

```plantuml
@startuml MOD3_RoomService_HappyPath
skinparam sequenceArrowThickness 2
skinparam roundcorner 10
skinparam backgroundColor #FAFAFA

actor       "Guest (Phòng 302)"  as Guest
participant "KotController"      as Controller
participant "KotService"         as Service
participant "BookingRepository"  as BookingRepo
participant "KotRepository"      as KotRepo
participant "KitchenSseService"  as SSE
database    "MySQL"              as DB

Guest -> Controller : POST /api/fnb/room-service\n{bookingId, roomNumber, items[], specialNotes}
activate Controller

Controller -> Controller : @Valid — validate KotRequest\n(Kiểm tra: items không rỗng — BR-BIZ-28)
Controller -> Service : createRoomServiceOrder(kotRequest, guestId)
activate Service

Service -> BookingRepo : findByIdAndStatus(bookingId, CHECKED_IN)
activate BookingRepo
BookingRepo -> DB : SELECT * FROM bookings\nWHERE id=? AND status='CHECKED_IN'
DB --> BookingRepo : Booking record hoặc null
deactivate BookingRepo

alt Booking tìm thấy và CHECKED_IN (BR-BIZ-23)
    Service -> Service : Tính totalAmount = sum(quantity × unitPrice)
    Service -> KotRepo : save(kot)
    activate KotRepo
    KotRepo -> DB : INSERT INTO kots (...)\ncreated_at = NOW(), status = 'PENDING'
    DB --> KotRepo : Kot saved (id = UUID)
    deactivate KotRepo

    Service -> SSE : pushNewKot(kotResponse)
    note right of SSE
        Đẩy KOT qua SSE đến
        Kitchen Dashboard
        trong < 3 giây
        (BR-TECH-04)
    end note

    Service --> Controller : KotResponse
else Booking không tồn tại hoặc không CHECKED_IN
    Service --> Controller : throw KotException("MOD3-003")
end

Controller --> Guest : HTTP 201 Created\n{id, status: "PENDING", items, createdAt}
deactivate Controller
deactivate Service

@enduml
```

### 6.2. Sequence Diagram — UC13: KOT Status Update (F&B Staff)

```plantuml
@startuml MOD3_KOT_StatusUpdate
skinparam sequenceArrowThickness 2
skinparam backgroundColor #FAFAFA

actor       "F&B Staff"         as Staff
participant "KotController"     as Controller
participant "KotService"        as Service
participant "KotRepository"     as Repo
participant "KitchenSseService" as SSE
database    "MySQL"             as DB

Staff -> Controller : PATCH /api/fnb/kots/{kotId}/status\n{status: "COOKING"}
activate Controller

Controller -> Service : updateKotStatus(kotId, newStatus, staffId)
activate Service

Service -> Repo : findById(kotId)
Repo -> DB : SELECT * FROM kots WHERE id=?
DB --> Repo : Kot entity

Service -> Service : validateTransition(currentStatus, newStatus)\n// BR-BIZ-25: State machine enforcement
note right of Service
    Hợp lệ:
    PENDING → COOKING ✅
    COOKING → DELIVERED ✅
    PENDING → CANCELLED ✅
    Không hợp lệ:
    COOKING → PENDING ❌
    DELIVERED → anything ❌
end note

alt Transition hợp lệ
    Service -> Service : Ghi timestamp theo trạng thái mới\n(BR-BIZ-29)\ncookingStartedAt=NOW() nếu COOKING\ndeliveredAt=NOW() nếu DELIVERED

    Service -> Repo : save(updatedKot)
    Repo -> DB : UPDATE kots SET status=?,\ncooking_started_at=?, updated_at=NOW()
    DB --> Repo : Updated

    Service -> SSE : broadcastStatusUpdate(kotId, newStatus)
    Service --> Controller : KotResponse (updated)
else Transition không hợp lệ
    Service --> Controller : throw IllegalStateTransitionException("MOD3-006")
end

Controller --> Staff : HTTP 200 OK / 409 Conflict
deactivate Controller
deactivate Service

@enduml
```

### 6.3. Sequence Diagram — UC14: Charge to Room

```plantuml
@startuml MOD3_ChargeToRoom
skinparam sequenceArrowThickness 2
skinparam backgroundColor #FAFAFA

actor       "F&B Staff"           as Staff
participant "FolioController"     as Controller
participant "FolioService"        as Service
participant "KotRepository"       as KotRepo
participant "BookingRepository"   as BookingRepo
participant "GuestFolioRepository" as FolioRepo
database    "MySQL"               as DB

Staff -> Controller : POST /api/fnb/kots/{kotId}/charge-to-room
activate Controller

Controller -> Service : chargeToRoom(kotId, staffId)
activate Service

Service -> KotRepo : findById(kotId)
KotRepo -> DB : SELECT * FROM kots WHERE id=?
DB --> KotRepo : Kot entity

Service -> Service : Validate: kot.status == DELIVERED\nValidate: kot.folioCharged == false

Service -> BookingRepo : findByIdAndStatus(kot.bookingId, CHECKED_IN)
BookingRepo -> DB : SELECT * FROM bookings\nWHERE id=? AND status='CHECKED_IN'
DB --> BookingRepo : Booking hoặc null

alt KOT DELIVERED + Booking CHECKED_IN + chưa charge (BR-BIZ-27)

    note over Service
        @Transactional — đảm bảo atomicity
        cả 2 thao tác hoặc cùng commit
        hoặc cùng rollback
    end note

    Service -> FolioRepo : save(guestFolio)
    FolioRepo -> DB : INSERT INTO guest_folios\n(booking_id, item_type='F&B',\nreference_id=kotId, amount, status='UNPAID')
    DB --> FolioRepo : FolioItem saved

    Service -> KotRepo : save(kot với folioCharged=true)
    KotRepo -> DB : UPDATE kots SET folio_charged=true
    DB --> KotRepo : Updated

    Service --> Controller : FolioItemResponse
else KOT chưa DELIVERED
    Service --> Controller : throw KotException("MOD3-007")
else Guest không CHECKED_IN
    Service --> Controller : throw KotException("MOD3-008")
else Đã charge rồi
    Service --> Controller : throw KotException("MOD3-009")
end

Controller --> Staff : HTTP 201 Created / 422 Unprocessable
deactivate Controller
deactivate Service

@enduml
```

### 6.4. State Machine — KOT Status

```plantuml
@startuml MOD3_KOT_StateMachine
skinparam backgroundColor #FAFAFA
skinparam StateBackgroundColor #D5E8F0
skinparam StateBorderColor #2E75B6

[*] --> PENDING : Guest tạo order\ncreatedAt = NOW()

PENDING --> COOKING   : F&B Staff nhấn "Start Cooking"\ncookingStartedAt = NOW()
PENDING --> CANCELLED : Guest hủy trước khi COOKING

COOKING --> DELIVERED : F&B Staff nhấn "Delivered"\ndeliveredAt = NOW()

DELIVERED --> [*] : KOT hoàn tất\n(sẵn sàng Charge to Room)

note right of COOKING
  BR-BIZ-25: Không rollback
  từ COOKING về PENDING
end note

note right of DELIVERED
  Sau DELIVERED:
  - Charge to Room (UC14)
  - hoặc Guest thanh toán ngay
end note

@enduml
```

### 6.5. State Machine — Table Reservation

```plantuml
@startuml MOD3_TableReservation_StateMachine
skinparam backgroundColor #FAFAFA
skinparam StateBackgroundColor #D5E8F0
skinparam StateBorderColor #2E75B6

[*] --> CONFIRMED : Khách đặt bàn\nactive_slot = 'Y'

CONFIRMED --> SEATED    : F&B Staff check-in khách vào bàn
CONFIRMED --> CANCELLED : Khách hủy\nactive_slot = NULL (BR-DATA-05A)
CONFIRMED --> NO_SHOW   : Sau 30 phút không thấy khách (BR-BIZ-26C)\nactive_slot = NULL

SEATED --> COMPLETED : Khách ăn xong, rời bàn\nactive_slot = NULL

COMPLETED --> [*]
CANCELLED --> [*]
NO_SHOW   --> [*]

note right of CONFIRMED
  Khi active_slot = 'Y':
  Không thể có reservation
  khác của bàn này tại cùng slot
  (UNIQUE constraint BR-DATA-05A)
end note

@enduml
```

---

## 7. Domain Event Catalog

### 7.1. Events Published (Phát ra)

| Event Name | Trigger | Publisher | Subscriber(s) | Async? |
|------------|---------|-----------|---------------|--------|
| `KotCreated` | Guest tạo room service order | `KotServiceImpl` | `KitchenSseService` (push to kitchen) | Yes (SSE) |
| `KotStatusChanged` | F&B Staff update KOT status | `KotServiceImpl` | `KitchenSseService` | Yes (SSE) |
| `FnbChargedToRoom` | Charge to Room thành công | `FolioServiceImpl` | `Module 5 — Billing` | No |
| `TableReservationCreated` | Đặt bàn thành công | `TableReservationServiceImpl` | `Email Service` (nếu cần) | Yes |
| `TableReservationNoShow` | Hết 30 phút không đến | `NoShowScheduler` | `TableReservationServiceImpl` | Yes (Scheduler) |

### 7.2. Events Consumed (Tiêu thụ)

| Event Name | Source | Action thực hiện |
|------------|--------|-----------------|
| `BookingCheckedIn` | Module 2 — Booking | Mở Folio cho phòng (booking_id) |
| `BookingCheckedOut` | Module 2 — Booking | Validate Folio balance = 0 trước khi cho phép |

---

## 8. Interface Specification

### 8.1. KotService Interface

```java
// File: src/main/java/com/dev/backend/service/KotService.java
package com.dev.backend.service;

import com.dev.backend.constant.enums.KotStatus;
import com.dev.backend.dto.request.KotRequest;
import com.dev.backend.dto.request.KotStatusUpdateRequest;
import com.dev.backend.dto.response.FolioItemResponse;
import com.dev.backend.dto.response.KotResponse;
import java.util.List;

/**
 * Service contract cho Kitchen Order Ticket management.
 * @version 1.0
 * Implements: UC11 (Room Service), UC13 (KOT Management), UC14 (Charge to Room)
 */
public interface KotService {

    /**
     * Tạo KOT mới từ Room Service order của Guest.
     * Validate: booking phải CHECKED_IN (BR-BIZ-23)
     * Validate: items không rỗng (BR-BIZ-28)
     * @throws KotException("MOD3-003") nếu Guest không CHECKED_IN
     * @throws KotException("MOD3-001") nếu không có items
     */
    KotResponse createRoomServiceOrder(KotRequest request, String guestId);

    /**
     * Cập nhật trạng thái KOT — enforce state machine (BR-BIZ-25)
     * @throws IllegalStateTransitionException("MOD3-006") nếu transition không hợp lệ
     */
    KotResponse updateStatus(String kotId, KotStatusUpdateRequest request);

    /**
     * Lấy tất cả KOT đang PENDING/COOKING cho Kitchen Dashboard
     */
    List<KotResponse> findActiveKots();

    /**
     * Lấy KOT theo ID
     * @throws KotException("MOD3-004") nếu không tìm thấy
     */
    KotResponse findById(String kotId);
}
```

### 8.2. FolioService Interface

```java
// File: src/main/java/com/dev/backend/service/FolioService.java
package com.dev.backend.service;

import com.dev.backend.dto.response.FolioItemResponse;
import java.util.List;

/**
 * Service contract cho Guest Folio management.
 * @version 1.0
 * Implements: UC14 (Charge to Room), UC20 (Consolidated Billing)
 */
public interface FolioService {

    /**
     * Ghi nợ F&B vào Guest Folio sau khi KOT DELIVERED.
     * Validate: KOT status = DELIVERED (UC14)
     * Validate: Guest booking status = CHECKED_IN (BR-BIZ-27)
     * Validate: Chưa charge (folioCharged = false)
     * @Transactional — atomicity giữa Folio insert và KOT update
     * @throws KotException("MOD3-007") nếu KOT chưa DELIVERED
     * @throws KotException("MOD3-008") nếu Guest không CHECKED_IN
     * @throws KotException("MOD3-009") nếu đã charge rồi
     */
    FolioItemResponse addFnbCharge(String kotId, String staffId);

    /**
     * Lấy tất cả Folio items của một booking (dùng ở Module 5 checkout)
     */
    List<FolioItemResponse> findByBookingId(String bookingId);
}
```

### 8.3. TableReservationService Interface

```java
// File: src/main/java/com/dev/backend/service/TableReservationService.java
package com.dev.backend.service;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.TableReservationRequest;
import com.dev.backend.dto.response.TableReservationResponse;
import java.time.LocalDate;
import java.util.List;

/**
 * Service contract cho Table Reservation management.
 * @version 1.0
 * Implements: UC12 (Đặt bàn), UC25 (Hostess Board)
 */
public interface TableReservationService {

    /**
     * Tạo đặt bàn mới — enforce concurrency (BR-BIZ-26, BR-DATA-05A)
     * @throws TableReservationException("MOD3-010") nếu slot đã bị đặt
     */
    TableReservationResponse create(TableReservationRequest request);

    /**
     * Cập nhật trạng thái đặt bàn — enforce state machine (BR-BIZ-26B)
     * Tự động xử lý active_slot (BR-DATA-05A)
     */
    TableReservationResponse updateStatus(String reservationId, TableReservationStatus newStatus);

    /**
     * Lấy danh sách đặt bàn theo ngày (Hostess Board — BR-BIZ-26A)
     * Mặc định: reservationDate = today
     */
    List<TableReservationResponse> findByDate(LocalDate date);
}
```

---

## 9. API Specification

### 9.1. Endpoints Table

| Method | Path | Auth Level | Required Roles | Mô tả |
|--------|------|------------|----------------|-------|
| `POST` | `/api/fnb/room-service` | JWT Bearer | `CUSTOMER` (CHECKED_IN) | UC11: Tạo Room Service order |
| `GET` | `/api/fnb/kots` | JWT Bearer | `FB_STAFF` | UC13: Xem danh sách KOT active |
| `GET` | `/api/fnb/kots/{id}` | JWT Bearer | `FB_STAFF` | UC13: Xem chi tiết KOT |
| `PATCH` | `/api/fnb/kots/{id}/status` | JWT Bearer | `FB_STAFF` | UC13: Cập nhật KOT status |
| `POST` | `/api/fnb/kots/{id}/charge-to-room` | JWT Bearer | `FB_STAFF` | UC14: Charge to Room |
| `GET` | `/api/fnb/menu` | Public | - | Xem menu (Guest/Customer) |
| `POST` | `/api/fnb/reservations` | JWT / Public | `CUSTOMER`, `GUEST` | UC12: Đặt bàn |
| `GET` | `/api/fnb/reservations` | JWT Bearer | `FB_STAFF` | UC25: Hostess Board |
| `PATCH` | `/api/fnb/reservations/{id}/status` | JWT Bearer | `FB_STAFF` | UC25: Update trạng thái bàn |
| `GET` | `/api/fnb/kitchen/stream` | JWT Bearer | `FB_STAFF` | SSE stream cho Kitchen |

### 9.2. Request / Response Schemas

#### `POST /api/fnb/room-service` — UC11: Tạo Room Service

**Request Body:**
```json
{
  "bookingId": "550e8400-e29b-41d4-a716-446655440000",
  "roomNumber": "302",
  "items": [
    {
      "menuItemId": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
      "quantity": 2
    },
    {
      "menuItemId": "3f2504e0-4f89-11d3-9a0c-0305e82c3301",
      "quantity": 1
    }
  ],
  "specialNotes": "Không cho hành, dị ứng đậu phộng"
}
```

**Response — 201 Created:**
```json
{
  "id": "a3bb189e-8bf9-3888-9a47-4f9e0c0a6b1e",
  "bookingId": "550e8400-e29b-41d4-a716-446655440000",
  "roomNumber": "302",
  "status": "PENDING",
  "items": [
    {
      "menuItemId": "7c9e6679-7425-40de-944b-e07fc1f90ae7",
      "menuItemName": "Cơm chiên dương châu",
      "quantity": 2,
      "unitPrice": 85000,
      "subtotal": 170000
    }
  ],
  "totalAmount": 255000,
  "specialNotes": "Không cho hành, dị ứng đậu phộng",
  "folioCharged": false,
  "createdAt": "2026-09-30T10:30:00"
}
```

**Response — 422 Unprocessable Entity (Guest chưa CHECKED_IN — BR-BIZ-23):**
```json
{
  "error": {
    "code": "MOD3-003",
    "message": "Room Service chỉ dành cho khách đang lưu trú. Vui lòng kiểm tra trạng thái đặt phòng.",
    "details": [{ "field": "bookingId", "message": "Booking không ở trạng thái CHECKED_IN" }]
  }
}
```

#### `PATCH /api/fnb/kots/{id}/status` — UC13: Update KOT Status

**Request Body:**
```json
{
  "status": "COOKING"
}
```

**Response — 200 OK:**
```json
{
  "id": "a3bb189e-8bf9-3888-9a47-4f9e0c0a6b1e",
  "status": "COOKING",
  "cookingStartedAt": "2026-09-30T10:35:00",
  "roomNumber": "302"
}
```

**Response — 409 Conflict (Transition không hợp lệ — BR-BIZ-25):**
```json
{
  "error": {
    "code": "MOD3-006",
    "message": "Không thể chuyển trạng thái KOT từ COOKING về PENDING.",
    "details": []
  }
}
```

#### `POST /api/fnb/kots/{id}/charge-to-room` — UC14

**Response — 201 Created:**
```json
{
  "folioId": "b1d2c3e4-...",
  "bookingId": "550e8400-...",
  "itemType": "F&B",
  "referenceId": "a3bb189e-...",
  "description": "Room Service - KOT #a3bb189e",
  "amount": 255000,
  "status": "UNPAID",
  "chargedAt": "2026-09-30T11:00:00"
}
```

---

## 10. Bảng mã lỗi (Error Codes)

> Tiền tố `MOD3-` cho toàn bộ Module 3.

| Code | HTTP Status | Message (VI) | Trigger Condition |
|------|-------------|--------------|-------------------|
| `MOD3-001` | 400 | Đơn hàng phải có ít nhất 1 món | `items` rỗng hoặc null (BR-BIZ-28) |
| `MOD3-002` | 400 | Dữ liệu đầu vào không hợp lệ | Validation Bean không pass |
| `MOD3-003` | 422 | Room Service chỉ dành cho khách đang lưu trú | Booking không CHECKED_IN (BR-BIZ-23) |
| `MOD3-004` | 404 | Không tìm thấy đơn hàng | KOT ID không tồn tại |
| `MOD3-005` | 404 | Không tìm thấy món ăn | menuItemId không tồn tại |
| `MOD3-006` | 409 | Chuyển trạng thái KOT không hợp lệ | Vi phạm state machine (BR-BIZ-25) |
| `MOD3-007` | 422 | Đơn hàng chưa được giao, không thể ghi nợ | KOT chưa DELIVERED (UC14) |
| `MOD3-008` | 422 | Khách không trong trạng thái lưu trú | Booking không CHECKED_IN (BR-BIZ-27) |
| `MOD3-009` | 409 | Đơn hàng này đã được ghi vào hóa đơn phòng | `folioCharged = true` |
| `MOD3-010` | 409 | Bàn đã được đặt trong khung giờ này | Double-booking bàn (BR-BIZ-26) |
| `MOD3-011` | 404 | Không tìm thấy đặt bàn | reservationId không tồn tại |
| `MOD3-012` | 409 | Chuyển trạng thái đặt bàn không hợp lệ | Vi phạm state machine (BR-BIZ-26B) |
| `MOD3-013` | 403 | Không có quyền thực hiện thao tác này | RBAC violation |
| `MOD3-014` | 500 | Lỗi hệ thống | Internal server error |

---

## 11. Quy trình Triển khai

### 11.1. Prerequisites

- [ ] ADR-001 đã `Accepted`
- [ ] ADR-MOD3-001 (SSE) đã `Accepted`
- [ ] ADR-MOD3-002 (State Machine) đã `Accepted`
- [ ] Module 2 (Booking entity + repository) đã hoạt động
- [ ] MySQL schema cho Module 2 đã migrate

### 11.2. Implementation Steps — theo ADR-001

#### Chặng 1 — Entities & Enums

```
Tạo theo thứ tự (dependency order):
1. MenuItemStatus.java    ← enum, không phụ thuộc
2. KotStatus.java         ← enum, không phụ thuộc
3. TableReservationStatus.java ← enum
4. MenuItem.java          ← entity độc lập
5. Kot.java               ← entity
6. KotItem.java           ← entity (phụ thuộc Kot, MenuItem)
7. TableReservation.java  ← entity
8. GuestFolio.java        ← entity
```

#### Chặng 2 — Repositories

```
Tạo theo thứ tự:
1. MenuItemRepository.java
2. KotRepository.java
3. KotItemRepository.java
4. TableReservationRepository.java
5. GuestFolioRepository.java
```

#### Chặng 3 — DTOs & Mappers

```
Tạo song song (không phụ thuộc nhau):
- dto/request: KotRequest, KotItemRequest, KotStatusUpdateRequest, TableReservationRequest
- dto/response: KotResponse, KotItemResponse, TableReservationResponse, FolioItemResponse, MenuItemResponse
- mapper: KotMapper, TableReservationMapper, FolioMapper
```

#### Chặng 4 — Services (Interface trước, impl sau)

```
1. KotService.java           ← interface
2. FolioService.java         ← interface
3. TableReservationService.java ← interface
4. KitchenSseService.java    ← SSE implementation
5. KotServiceImpl.java       ← implement KotService
6. FolioServiceImpl.java     ← implement FolioService
7. TableReservationServiceImpl.java ← implement TableReservationService
```

#### Chặng 5 — Controllers

```
1. KotController.java
2. FolioController.java
3. TableReservationController.java
```

#### Chặng 6 — Database Migration

```sql
-- MySQL migration script

-- Bảng menu_items (đã có từ Master Data nếu Module 1 đã migrate)
CREATE TABLE IF NOT EXISTS menu_items (
    id              VARCHAR(36)    PRIMARY KEY,
    name            VARCHAR(200)   NOT NULL,
    description     TEXT,
    price           DECIMAL(15,2)  NOT NULL CHECK (price > 0),
    category        VARCHAR(50)    NOT NULL,  -- APPETIZER, MAIN, DESSERT, BEVERAGE
    status          VARCHAR(20)    NOT NULL DEFAULT 'AVAILABLE',
    image_url       VARCHAR(500),
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- Bảng kots
CREATE TABLE IF NOT EXISTS kots (
    id                  VARCHAR(36)    PRIMARY KEY,
    booking_id          VARCHAR(36)    NOT NULL,
    room_number         VARCHAR(20)    NOT NULL,
    guest_id            VARCHAR(36)    NOT NULL,
    status              VARCHAR(20)    NOT NULL DEFAULT 'PENDING',
    special_notes       VARCHAR(500),
    folio_charged       BOOLEAN        NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    cooking_started_at  TIMESTAMP      NULL,
    delivered_at        TIMESTAMP      NULL,
    updated_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_kots_booking_id (booking_id),
    INDEX idx_kots_status (status),
    INDEX idx_kots_room_number (room_number)
);

-- Bảng kot_items
CREATE TABLE IF NOT EXISTS kot_items (
    id              VARCHAR(36)    PRIMARY KEY,
    kot_id          VARCHAR(36)    NOT NULL,
    menu_item_id    VARCHAR(36)    NOT NULL,
    quantity        INT            NOT NULL CHECK (quantity > 0),
    unit_price      DECIMAL(15,2)  NOT NULL,
    subtotal        DECIMAL(15,2)  NOT NULL,
    FOREIGN KEY (kot_id) REFERENCES kots(id) ON DELETE RESTRICT,
    FOREIGN KEY (menu_item_id) REFERENCES menu_items(id) ON DELETE RESTRICT
);

-- Bảng table_reservations
CREATE TABLE IF NOT EXISTS table_reservations (
    id               VARCHAR(36)    PRIMARY KEY,
    ban_an_id        VARCHAR(36)    NOT NULL,
    customer_name    VARCHAR(200)   NOT NULL,
    customer_phone   VARCHAR(20),
    guest_id         VARCHAR(36),
    reservation_date DATE           NOT NULL,
    slot_start       TIME           NOT NULL,
    slot_end         TIME           NOT NULL,
    party_size       INT            NOT NULL CHECK (party_size > 0),
    status           VARCHAR(20)    NOT NULL DEFAULT 'CONFIRMED',
    active_slot      CHAR(1)        NULL,   -- 'Y' khi active, NULL khi không
    notes            VARCHAR(500),
    created_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    no_show_checked_at TIMESTAMP    NULL,
    -- BR-DATA-05A: Unique active table slot
    UNIQUE KEY uq_dat_ban_slot (ban_an_id, reservation_date, slot_start, active_slot),
    INDEX idx_res_date (reservation_date),
    INDEX idx_res_status (status)
);

-- Bảng guest_folios
CREATE TABLE IF NOT EXISTS guest_folios (
    id              VARCHAR(36)    PRIMARY KEY,
    booking_id      VARCHAR(36)    NOT NULL,  -- BR-DATA-06: BẮT BUỘC
    item_type       VARCHAR(20)    NOT NULL,  -- 'F&B', 'TOUR', 'ROOM_CHARGE'
    reference_id    VARCHAR(36)    NOT NULL,  -- KOT ID hoặc TourBooking ID
    description     VARCHAR(500),
    amount          DECIMAL(15,2)  NOT NULL,
    status          VARCHAR(20)    NOT NULL DEFAULT 'UNPAID',
    charged_at      TIMESTAMP      NOT NULL,
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_folio_booking_id (booking_id),
    INDEX idx_folio_status (status)
);
```

### 11.3. Deployment Checklist

- [ ] Migration chạy thành công trên staging
- [ ] UNIQUE constraint `uq_dat_ban_slot` được tạo đúng
- [ ] SSE endpoint `/api/fnb/kitchen/stream` respond trong < 3s
- [ ] Health check: `GET /api/health` → 200
- [ ] Test BR-BIZ-23: Guest không CHECKED_IN → 422

---

## 12. Rollback & Incident Runbook

### 12.1. Điều kiện kích hoạt Rollback

| Điều kiện | Ngưỡng | Người quyết định |
|-----------|--------|------------------|
| Error rate tăng | > 5% trong 5 phút | On-call Engineer |
| Double-booking bàn xảy ra | Bất kỳ case nào | Tech Lead |
| Folio không sync với KOT | Bất kỳ case nào | Tech Lead |
| SSE không push đến Kitchen | > 1 phút | On-call Engineer |

### 12.2. Rollback Procedure

```bash
# Bước 1: Revert migration
# Chạy script rollback (bảo toàn dữ liệu hiện có)
mysql -u root -p hotel_db < rollback_mod3_migration.sql

# Bước 2: Re-deploy phiên bản cũ
# (dùng Git tag hoặc Docker image cũ)

# Bước 3: Verify
curl -X GET http://localhost:8080/api/health
# Expected: {"status": "UP"}

# Bước 4: Kiểm tra không còn bảng MOD3
mysql -u root -p hotel_db -e "SHOW TABLES LIKE '%kots%';"
# Expected: Empty set
```

### 12.3. Rollback SQL Script

```sql
-- rollback_mod3_migration.sql
-- Chạy theo thứ tự ngược (dependency order)
DROP TABLE IF EXISTS guest_folios;
DROP TABLE IF EXISTS kot_items;
DROP TABLE IF EXISTS kots;
DROP TABLE IF EXISTS table_reservations;
-- KHÔNG xóa menu_items (shared với Module 1 Master Data)
```

---

## 13. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint | `GUEST` (unauthenticated) | `CUSTOMER` (CHECKED_IN) | `FB_STAFF` | `RECEPTIONIST` | `ADMIN` |
|----------|--------------------------|------------------------|------------|----------------|---------|
| `GET /api/fnb/menu` | ✅ (Xem public) | ✅ | ✅ | ✅ | ✅ |
| `POST /api/fnb/room-service` | ❌ 401 | ✅ Own (CHECKED_IN) | ❌ | ❌ | ✅ |
| `GET /api/fnb/kots` | ❌ 401 | ❌ 403 | ✅ All | ❌ 403 | ✅ All |
| `PATCH /api/fnb/kots/{id}/status` | ❌ 401 | ❌ 403 | ✅ | ❌ 403 | ✅ |
| `POST /api/fnb/kots/{id}/charge-to-room` | ❌ 401 | ❌ 403 | ✅ | ❌ 403 | ✅ |
| `POST /api/fnb/reservations` | ✅ (Walk-in) | ✅ | ✅ | ❌ | ✅ |
| `GET /api/fnb/reservations` | ❌ 401 | ❌ Own | ✅ All (ngày hiện tại) | ❌ | ✅ All |
| `PATCH /api/fnb/reservations/{id}/status` | ❌ 401 | ❌ 403 | ✅ | ❌ 403 | ✅ |
| `GET /api/fnb/kitchen/stream` | ❌ 401 | ❌ 403 | ✅ | ❌ 403 | ✅ |

---

## 14. AI Prompt Constraints — CASE 2.0

> ⭐⭐ **Section cốt lõi.** Copy đoạn dưới vào AI prompt khi generate code cho Module 3.

### 14.1 Constraint Summary Table

| # | Constraint | Source (ADR/BR) | Verified |
|---|-----------|-----------------|---------|
| C1 | PHẢI đặt file đúng package theo ADR-001 (controller/, service/impl/, repository/, entity/, dto/, mapper/) | ADR-001 | 2026-09-30 |
| C2 | KHÔNG inject Repository vào Controller; Controller chỉ gọi Service interface | ADR-001 | 2026-09-30 |
| C3 | KHÔNG trả Entity từ Controller — chỉ trả DTO Response | ADR-001 | 2026-09-30 |
| C4 | Verify `Booking.status = CHECKED_IN` ở Service layer TRƯỚC khi tạo KOT hoặc Charge to Room | BR-BIZ-23, BR-BIZ-27 | 2026-09-30 |
| C5 | KOT state machine PHẢI enforce tại Service layer: COOKING→PENDING là illegal; throws `IllegalStateTransitionException` | BR-BIZ-25 | 2026-09-30 |
| C6 | Charge to Room PHẢI là `@Transactional` — atomically insert GuestFolio AND set kot.folioCharged=true | UC14 | 2026-09-30 |
| C7 | Ghi timestamp tự động: `cookingStartedAt=NOW()` khi set COOKING; `deliveredAt=NOW()` khi set DELIVERED | BR-BIZ-29 | 2026-09-30 |
| C8 | Convert Entity↔DTO PHẢI qua MapStruct Mapper; KHÔNG convert thủ công trong Service | ADR-001, CODING-CONVENTION | 2026-09-30 |
| C9 | POST endpoint trả 201; PATCH/GET trả 200; lỗi trả đúng mã theo §10 Error Codes | ADR-001 | 2026-09-30 |
| C10 | `@Valid` bắt buộc trước mọi `@RequestBody` | CODING-CONVENTION | 2026-09-30 |

### 14.2 Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: MOD3 Restaurant POS & Room Service]
Theo TDS HOS-MOD3-IMP-001, ADR-001, và CODING-CONVENTION.md:

1. PHẢI đặt file đúng package:
   Controller → com.dev.backend.controller
   Service Interface → com.dev.backend.service
   Service Impl → com.dev.backend.service.impl
   Repository → com.dev.backend.repository
   Entity → com.dev.backend.entity
   DTO Request → com.dev.backend.dto.request
   DTO Response → com.dev.backend.dto.response
   Mapper → com.dev.backend.mapper

2. Trước khi tạo KOT hoặc Charge to Room, Service PHẢI gọi
   BookingRepository.findByIdAndStatus(bookingId, CHECKED_IN).
   Nếu không tìm thấy → throw exception với code MOD3-003 hoặc MOD3-008.

3. KOT State Machine tại KotService:
   - PENDING → COOKING: hợp lệ, set cookingStartedAt = LocalDateTime.now()
   - COOKING → DELIVERED: hợp lệ, set deliveredAt = LocalDateTime.now()
   - PENDING → CANCELLED: hợp lệ
   - Mọi transition khác: throw IllegalStateTransitionException("MOD3-006")

4. chargeToRoom() PHẢI có @Transactional:
   a) INSERT INTO guest_folios (booking_id, item_type='F&B', reference_id=kotId, ...)
   b) UPDATE kots SET folio_charged=true WHERE id=kotId
   Nếu bất kỳ bước nào fail → rollback cả 2.

5. KHÔNG inject Repository vào Controller.
   KHÔNG trả Entity từ Controller.
   KHÔNG convert thủ công — luôn dùng KotMapper, FolioMapper.

[CONTEXT BLOCK]
- Bounded Context: F&B Operations
- Data Classification: Internal
- Upstream: Module 2 Booking (Booking entity phải tồn tại và CHECKED_IN)
- Downstream: Module 5 Billing (GuestFolio.status=UNPAID sẽ được gom vào Invoice)
- Error codes: §10 Error Codes Table trong TDS này
- Auth matrix: §13 Authorization Matrix trong TDS này

[TASK BLOCK]
Implement {feature/method} thỏa mãn constraints trên.
Output PHẢI tuân thủ §8 Interface Specification.
Tests PHẢI cover §13 Test Scenarios (xem TEST-SPEC-MOD3.md).
```

---

## Phụ lục A — Thuật ngữ Module 3

| Thuật ngữ | Định nghĩa |
|-----------|------------|
| KOT | Kitchen Order Ticket — Phiếu đặt món gửi xuống bếp |
| Room Service | Dịch vụ giao món ăn tận phòng (24/7 — TCVN 4391:2015) |
| Charge to Room | Ghi nợ chi phí F&B vào Guest Folio thay vì thanh toán ngay |
| Guest Folio | Sổ ghi nợ tổng hợp của khách trong suốt kỳ lưu trú |
| Active Slot | `active_slot = 'Y'` — bàn đang được giữ chỗ tại một time slot |
| KDS | Kitchen Display System — màn hình hiển thị KOT tại bếp |
| SSE | Server-Sent Events — cơ chế push real-time từ server đến browser |
| No-Show | Khách đặt bàn nhưng không đến sau 30 phút (BR-BIZ-26C) |

## Phụ lục B — Tài liệu tham chiếu

| Document | Path |
|----------|------|
| ADR-001 MVC Architecture | `03_Design/ADR/ADR-001_MVC-Architecture.md` |
| Coding Convention | `00-Policy/CODING-CONVENTION.md` |
| Use Case Specifications (UC11-14) | `02_Requirements/UseCase/UseCase_Specifications.md` |
| Business Rules (BR-BIZ-23 đến 30) | `02_Requirements/Context/Business_Rules.md` |
| Screen Flow (BF-03) | `02_Requirements/Context/Screen_Flow.md` |
| Test Specification | `04_Implement/MOD3_Restaurant_POS_RoomService/TEST-SPEC-MOD3.md` |

---

*TDS HOS-MOD3-IMP-001 — Version 1.0 — IS2005-G2 Backend Team*
*Tích hợp CASE 2.0 AI Prompt Constraints (§14)*
*Created: 2026-09-30*
