# ADR-001 — Lựa chọn kiến trúc MVC Pattern cho Spring Boot Backend

**Status:** `Accepted`
**Date:** 2026-09-30
**Deciders:** IS2005-G2 Team (Backend Team, Tech Lead)
**Context tags:** #architecture #mvc #spring-boot #layered-architecture #backend
**US References:** Toàn bộ User Stories có API endpoint
**BR References:** `BR-ARCH-001` — Kiến trúc phải tách biệt rõ ràng giữa các tầng

---

## Context — Bối cảnh

Dự án **Hotel Management System** (IS2005-G2) sử dụng **Spring Boot 4.0.6 + Java 21** làm backend REST API.

**Vấn đề cần giải quyết:**
- Nhóm có **nhiều thành viên cùng code song song** → cần quy tắc rõ ràng để không xung đột
- Người không chuyên code cần **truy vết luồng xử lý** dễ dàng (request đi từ đâu → đến đâu)
- Cần **kiến trúc chuẩn** để AI có thể generate code đúng chỗ, đúng layer

**Ràng buộc kỹ thuật đang tồn tại** (đọc từ `pom.xml`):
```
Spring Boot 4.0.6
Java 21
Spring Data JPA (ORM → MySQL)
Spring Security + JJWT 0.12.6 (Authentication)
MapStruct 1.6.3 (Object mapping)
Lombok (Boilerplate reduction)
SpringDoc OpenAPI 3.1.0 (Swagger UI)
```

**Cấu trúc package thực tế** (đọc từ `src/main/java/com/dev/backend/`):
```
controller/         ← tầng Controller (MVC-C)
service/            ← tầng Service (MVC-M phần logic)
  └─ impl/          ← implementation của interface
  └─ entities/      ← (entity service nếu có)
repository/         ← tầng Repository (MVC-M phần data)
entity/             ← JPA Entity (ánh xạ database table)
dto/
  ├─ request/       ← object nhận từ client
  └─ response/      ← object trả về cho client
mapper/             ← chuyển đổi Entity ↔ DTO
config/             ← Spring Configuration beans
security/           ← JWT filter, Security config
exception/
  └─ customize/     ← Custom exception classes
constant/
  └─ enums/         ← Enum constants
```

---

## Options Considered — Các lựa chọn đã xem xét

| Option | Mô tả | Pros | Cons |
|--------|-------|------|------|
| **A — MVC thuần** | 3 tầng cơ bản: Controller → Service → Repository | Đơn giản, Spring Boot native, dễ học | Controller có thể phình to, Entity bị expose |
| **B — Hexagonal Architecture** | Tách domain ra hoàn toàn, dùng interface Port | Rất linh hoạt, dễ test | Quá phức tạp cho nhóm sinh viên, overkill |
| **C — MVC mở rộng với DTO + Mapper** | Như A nhưng bổ sung DTO tách Entity, dùng MapStruct | Bảo mật hơn, rõ ràng, AI-traceable | Cần viết thêm DTO và Mapper class |
| **D — Microservices** | Tách thành nhiều service nhỏ độc lập | Scale tốt | Quá phức tạp, không phù hợp với deadline |

---

## Decision — Quyết định

**Chúng ta chọn Option C — MVC mở rộng với DTO layer + Mapper.**

Kiến trúc 5 tầng rõ ràng:
```
Client Request
     │
     ▼
┌─────────────┐
│ CONTROLLER  │  ← @RestController  →  nhận/trả HTTP request
└──────┬──────┘
       │ gọi Service interface
       ▼
┌─────────────┐
│   SERVICE   │  ← @Service / interface + impl  →  business logic
└──────┬──────┘
       │ gọi Repository
       ▼
┌─────────────┐
│ REPOSITORY  │  ← @Repository / JpaRepository  →  truy vấn DB
└──────┬──────┘
       │ trả Entity
       ▼
┌─────────────┐
│   ENTITY    │  ← @Entity  →  ánh xạ database table (KHÔNG ra ngoài)
└──────┬──────┘
       │ MapStruct convert
       ▼
┌─────────────┐
│     DTO     │  ← record/class  →  data transfer object (ra/vào API)
└─────────────┘
```

---

## Rationale — Lý do

**Tại sao C tốt hơn các option khác trong context cụ thể này:**

1. **Đã có sẵn trong project** — package `controller/`, `service/impl/`, `repository/`, `entity/`, `dto/request/`, `dto/response/`, `mapper/` đã được tạo sẵn → nhóm chỉ cần follow, không cần refactor.

2. **MapStruct đã có trong `pom.xml`** → bắt buộc dùng Mapper layer, không convert thủ công trong Controller/Service.

3. **Dễ truy vết cho người không chuyên code** — luồng xử lý chỉ đi 1 chiều: `Controller → Service → Repository → Entity → DTO`, không có vòng lặp ngược.

4. **AI-friendly** — khi generate code mới, AI biết chính xác file cần tạo ở package nào.

5. **Tách biệt Entity và DTO** — bảo mật tốt hơn (không lộ cột DB ra ngoài), dễ thay đổi response mà không ảnh hưởng database schema.

---

## Consequences — Hệ quả

**Positive:**
- Mỗi thành viên làm rõ 1 layer → ít conflict git hơn
- Dễ viết unit test cho từng layer độc lập
- Swagger UI tự generate từ Controller + DTO annotation
- Thay đổi DB schema chỉ ảnh hưởng Entity + Mapper, không ảnh hưởng Controller

**Negative (trade-offs accepted):**
- Mỗi feature mới cần tạo ≥ 4 file (Controller, Service, Repository, DTO) → tốn thời gian hơn
- Mapper cần maintain khi Entity hoặc DTO thay đổi

**Risks:**
- Thành viên nhầm lẫn viết business logic trong Controller → **buộc phải review PR**
- Circular dependency giữa Service nếu không cẩn thận → dùng interface để giải quyết

**Compliance Impact:** ⭐ *CASE 2.0*
- Tách DTO khỏi Entity đảm bảo **không vô tình expose dữ liệu nhạy cảm** (password hash, internal ID) ra API response
- Phù hợp với nguyên tắc Data Minimization

**Decisions unlocked (ADR tiếp theo có thể viết):**
- ADR-002: Chiến lược Exception Handling (GlobalExceptionHandler)
- ADR-003: JWT Authentication Flow (Security layer)
- ADR-004: API Response Wrapper format chuẩn

---

## §AI Prompt Constraint ⭐ CASE 2.0 — BẮT BUỘC

> **Đóng góp cốt lõi của CASE 2.0.** Đoạn text dưới đây sẽ được **inject trực tiếp** vào AI prompt khi implement tại Phase 5.
> Mỗi constraint phải **specific** và **actionable** — không generic.
> ADR thiếu section này = ADR chưa hoàn chỉnh theo CASE 2.0.

```
Theo ADR-001 (MVC Architecture):

1. PHẢI tạo đúng các file theo đúng package sau, không được đặt sai chỗ:
   - Controller  → com.dev.backend.controller
   - Service     → com.dev.backend.service (interface) + com.dev.backend.service.impl (implementation)
   - Repository  → com.dev.backend.repository
   - Entity      → com.dev.backend.entity
   - DTO Request → com.dev.backend.dto.request
   - DTO Response→ com.dev.backend.dto.response
   - Mapper      → com.dev.backend.mapper

2. KHÔNG được trả Entity trực tiếp từ Controller (@GetMapping, @PostMapping...).
   Controller chỉ được trả DTO Response.

3. KHÔNG được inject Repository trực tiếp vào Controller.
   Controller chỉ được gọi Service interface, KHÔNG gọi ServiceImpl cụ thể.

4. Business logic PHẢI nằm trong Service layer.
   Controller chỉ được làm: nhận request → validate input → gọi service → trả response.

5. Chuyển đổi Entity ↔ DTO PHẢI dùng MapStruct Mapper (package com.dev.backend.mapper).
   KHÔNG được dùng new DTO(...) thủ công trong Controller hoặc Service.

6. Authentication identity (user hiện tại) lấy từ SecurityContextHolder trong Security layer,
   truyền xuống Service qua method parameter, KHÔNG inject SecurityContext vào Repository.

7. Tầng Repository chỉ chịu trách nhiệm truy vấn database.
   KHÔNG được đặt business rule (if-else, validation) trong Repository.
```

---

## Phụ lục — Ví dụ code minh họa luồng MVC

### Ví dụ: GET /api/rooms/{id} — Lấy thông tin phòng theo ID

**Bước 1 — Controller** (`controller/RoomController.java`)
```java
// File: src/main/java/com/dev/backend/controller/RoomController.java
@RestController
@RequestMapping("/api/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;   // inject SERVICE INTERFACE, không phải Impl

    @GetMapping("/{id}")
    public ResponseEntity<RoomResponse> getById(@PathVariable Long id) {
        RoomResponse response = roomService.findById(id); // gọi service, nhận DTO
        return ResponseEntity.ok(response);               // trả DTO (KHÔNG trả Entity)
    }
}
```

**Bước 2 — Service Interface** (`service/RoomService.java`)
```java
// File: src/main/java/com/dev/backend/service/RoomService.java
public interface RoomService {
    RoomResponse findById(Long id);   // trả DTO, nhận primitive
}
```

**Bước 3 — Service Implementation** (`service/impl/RoomServiceImpl.java`)
```java
// File: src/main/java/com/dev/backend/service/impl/RoomServiceImpl.java
@Service
@RequiredArgsConstructor
public class RoomServiceImpl implements RoomService {

    private final RoomRepository roomRepository;  // inject Repository
    private final RoomMapper roomMapper;          // inject MapStruct Mapper

    @Override
    public RoomResponse findById(Long id) {
        Room room = roomRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + id));
        return roomMapper.toResponse(room);       // Entity → DTO qua Mapper
    }
}
```

**Bước 4 — Repository** (`repository/RoomRepository.java`)
```java
// File: src/main/java/com/dev/backend/repository/RoomRepository.java
@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {
    // Chỉ query, KHÔNG có business logic ở đây
    Optional<Room> findByRoomNumberAndIsActive(String roomNumber, Boolean isActive);
}
```

**Bước 5 — Entity** (`entity/Room.java`)
```java
// File: src/main/java/com/dev/backend/entity/Room.java
@Entity
@Table(name = "rooms")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Room {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_number", unique = true, nullable = false)
    private String roomNumber;

    private String type;
    private Double pricePerNight;
    private Boolean isActive;
}
```

**Bước 6 — DTO Response** (`dto/response/RoomResponse.java`)
```java
// File: src/main/java/com/dev/backend/dto/response/RoomResponse.java
// Chỉ chứa field cần trả ra API — KHÔNG có field nhạy cảm từ DB
public record RoomResponse(
    Long id,
    String roomNumber,
    String type,
    Double pricePerNight
) {}
```

**Bước 7 — Mapper** (`mapper/RoomMapper.java`)
```java
// File: src/main/java/com/dev/backend/mapper/RoomMapper.java
@Mapper(componentModel = "spring")   // MapStruct tự generate implementation
public interface RoomMapper {
    RoomResponse toResponse(Room room);    // Entity → Response DTO
    Room toEntity(RoomRequest request);    // Request DTO → Entity
}
```

### Sơ đồ luồng đầy đủ (truy vết bằng mắt)

```
HTTP GET /api/rooms/5
         │
         ▼
RoomController.getById(5)
         │  gọi
         ▼
RoomService.findById(5)              ← interface (không gọi Impl trực tiếp)
         │  implements
         ▼
RoomServiceImpl.findById(5)
         │  gọi
         ▼
RoomRepository.findById(5)           ← JPA query MySQL
         │  trả Optional<Room>
         ▼
Room entity (id=5, roomNumber="101", ...)
         │  MapStruct convert
         ▼
RoomMapper.toResponse(room)
         │  trả
         ▼
RoomResponse(id=5, roomNumber="101", type="Deluxe", price=1500000)
         │
         ▼
HTTP 200 OK {"id":5,"roomNumber":"101","type":"Deluxe","pricePerNight":1500000}
```

---

*Template version 2.0 — IS2005-G2 Architecture Team*
*Dựa trên PHASE-2_ADR.md template — Tích hợp CASE 2.0*
*Created: 2026-09-30*
