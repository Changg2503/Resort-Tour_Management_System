# CODING CONVENTION — IS2005-G2 Hotel Management Backend

**Version:** 1.0
**Date:** 2026-09-30
**Tech Stack:** Java 21 · Spring Boot 4.0.6 · Spring Data JPA · Spring Security · MapStruct · Lombok
**Áp dụng:** Toàn bộ source code tại `src/main/java/com/dev/backend/`
**Liên kết:** [ADR-001_MVC-Architecture.md](../03_Design/ADR/ADR-001_MVC-Architecture.md)

> **Mục đích của file này:** Dù bạn không phải là developer chuyên nghiệp, bạn vẫn có thể đọc file này và biết chính xác:
> - File mới cần đặt ở **đâu**
> - Class/Method cần đặt **tên gì**
> - Code cần viết **theo mẫu nào**
> - Điều gì là **sai** và bị từ chối khi review

---

## Mục lục

1. [Cấu trúc Package](#1-cấu-trúc-package)
2. [Quy tắc đặt tên](#2-quy-tắc-đặt-tên)
3. [Convention từng Layer](#3-convention-từng-layer)
   - [3.1 Entity](#31-entity)
   - [3.2 Repository](#32-repository)
   - [3.3 DTO](#33-dto)
   - [3.4 Mapper](#34-mapper)
   - [3.5 Service](#35-service)
   - [3.6 Controller](#36-controller)
   - [3.7 Exception](#37-exception)
   - [3.8 Security](#38-security)
4. [Checklist trước khi commit](#4-checklist-trước-khi-commit)
5. [Danh sách điều cấm (Anti-pattern)](#5-danh-sách-điều-cấm-anti-pattern)

---

## 1. Cấu trúc Package

```
src/main/java/com/dev/backend/
│
├── controller/              ← Layer 1: HTTP endpoint
│   └── RoomController.java
│
├── service/                 ← Layer 2a: Service INTERFACE
│   ├── RoomService.java
│   └── impl/                ← Layer 2b: Service IMPLEMENTATION
│       └── RoomServiceImpl.java
│
├── repository/              ← Layer 3: JPA Repository (query DB)
│   └── RoomRepository.java
│
├── entity/                  ← Layer 4: JPA Entity (ánh xạ table DB)
│   └── Room.java
│
├── dto/
│   ├── request/             ← Object nhận từ client (POST/PUT body)
│   │   └── RoomRequest.java
│   └── response/            ← Object trả về cho client
│       └── RoomResponse.java
│
├── mapper/                  ← MapStruct: chuyển đổi Entity ↔ DTO
│   └── RoomMapper.java
│
├── config/                  ← Spring @Configuration beans
│   ├── SecurityConfig.java
│   └── OpenApiConfig.java
│
├── security/                ← JWT filter, UserDetailsService
│   ├── JwtAuthFilter.java
│   └── JwtService.java
│
├── exception/
│   ├── GlobalExceptionHandler.java
│   └── customize/           ← Custom exception classes
│       ├── ResourceNotFoundException.java
│       └── BadRequestException.java
│
└── constant/
    ├── ApiEndpoint.java      ← String constants cho URL
    └── enums/
        └── RoomStatus.java   ← Enum values
```

**Quy tắc tổng quát:**
> Mỗi "tính năng" (feature) tạo **1 bộ file đầy đủ**, không thiếu layer nào.
> Ví dụ: Feature "Booking" → BookingController + BookingService + BookingRepository + Booking(Entity) + BookingRequest + BookingResponse + BookingMapper

---

## 2. Quy tắc đặt tên

### 2.1 Tên Class — Quy tắc `[Entity][LayerSuffix]`

| Layer | Suffix | Ví dụ |
|-------|--------|-------|
| Entity | _(không có suffix)_ | `Room`, `Booking`, `User` |
| Controller | `Controller` | `RoomController` |
| Service Interface | `Service` | `RoomService` |
| Service Implementation | `ServiceImpl` | `RoomServiceImpl` |
| Repository | `Repository` | `RoomRepository` |
| DTO Request | `Request` | `RoomRequest`, `CreateRoomRequest` |
| DTO Response | `Response` | `RoomResponse`, `RoomDetailResponse` |
| Mapper | `Mapper` | `RoomMapper` |
| Custom Exception | `Exception` | `ResourceNotFoundException` |

### 2.2 Tên Method trong từng Layer

| Layer | Prefix chuẩn | Ví dụ |
|-------|-------------|-------|
| Service / Repository | `find` → trả về 1 object | `findById`, `findByEmail` |
| Service / Repository | `findAll` → trả List | `findAllByStatus`, `findAllRooms` |
| Service | `create` → tạo mới | `createRoom`, `createBooking` |
| Service | `update` → cập nhật | `updateRoom`, `updateStatus` |
| Service | `delete` → xóa | `deleteRoom`, `deleteById` |
| Repository | `existsBy` → kiểm tra tồn tại | `existsByEmail`, `existsByRoomNumber` |

### 2.3 Tên Field & Variable

```java
// ĐÚNG: camelCase, rõ nghĩa
private String roomNumber;
private Double pricePerNight;
private Boolean isActive;
Long bookingId;

// SAI: tên quá ngắn, không rõ nghĩa
private String rn;
private Double p;
int x;
```

### 2.4 Tên Constant & Enum

```java
// Constant → SCREAMING_SNAKE_CASE
public static final String API_PREFIX = "/api/v1";
public static final int MAX_RETRY = 3;

// Enum value → SCREAMING_SNAKE_CASE
public enum RoomStatus {
    AVAILABLE,
    OCCUPIED,
    UNDER_MAINTENANCE
}
```

---

## 3. Convention từng Layer

### 3.1 Entity

**Mẫu chuẩn:**
```java
// File: src/main/java/com/dev/backend/entity/Room.java
package com.dev.backend.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "rooms")      // ← tên bảng trong DB, dùng snake_case, số nhiều
@Data                       // Lombok: tự generate getter/setter/equals/hashCode
@Builder                    // Lombok: hỗ trợ Builder pattern
@NoArgsConstructor          // Lombok: constructor không tham số (JPA cần)
@AllArgsConstructor         // Lombok: constructor đủ tham số
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;                    // ← ID luôn là Long, không dùng int

    @Column(name = "room_number",       // ← tên cột DB: snake_case
            unique = true,
            nullable = false,
            length = 20)
    private String roomNumber;          // ← field Java: camelCase

    @Column(name = "price_per_night",
            nullable = false)
    private Double pricePerNight;

    @Enumerated(EnumType.STRING)        // ← Enum lưu dưới dạng String, không phải số
    private RoomStatus status;

    @ManyToOne(fetch = FetchType.LAZY)  // ← LAZY loading mặc định
    @JoinColumn(name = "hotel_id")
    private Hotel hotel;
}
```

**Quy tắc Entity:**
- ✅ Tên class: **số ít** (`Room`, không phải `Rooms`)
- ✅ `@Table(name = ...)`: tên bảng **snake_case, số nhiều** (`rooms`, `room_bookings`)
- ✅ `@Column(name = ...)`: tên cột **snake_case** (`room_number`, không phải `roomNumber`)
- ✅ Luôn dùng `FetchType.LAZY` cho `@ManyToOne`, `@OneToMany`
- ✅ Enum lưu bằng `@Enumerated(EnumType.STRING)`
- ❌ KHÔNG đặt business logic (if-else, validation) trong Entity
- ❌ KHÔNG để Entity implement Serializable trừ khi có lý do cụ thể

---

### 3.2 Repository

**Mẫu chuẩn:**
```java
// File: src/main/java/com/dev/backend/repository/RoomRepository.java
package com.dev.backend.repository;

import com.dev.backend.entity.Room;
import com.dev.backend.constant.enums.RoomStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {

    // Method query tên chuẩn Spring Data JPA
    Optional<Room> findByRoomNumber(String roomNumber);

    List<Room> findAllByStatus(RoomStatus status);

    boolean existsByRoomNumber(String roomNumber);

    // Custom JPQL query — dùng khi Spring Data JPA tên method quá dài
    @Query("SELECT r FROM Room r WHERE r.status = :status AND r.hotel.id = :hotelId")
    List<Room> findAvailableByHotel(RoomStatus status, Long hotelId);
}
```

**Quy tắc Repository:**
- ✅ Extends `JpaRepository<Entity, IdType>`
- ✅ Chỉ chứa query logic, không có business logic
- ✅ Dùng `Optional<T>` khi có thể trả về null
- ✅ `@Query` dùng JPQL (Java class name), không phải SQL thuần
- ❌ KHÔNG inject Repository khác vào Repository
- ❌ KHÔNG có `@Autowired`, dùng constructor injection

---

### 3.3 DTO

**Mẫu Request:**
```java
// File: src/main/java/com/dev/backend/dto/request/RoomRequest.java
package com.dev.backend.dto.request;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data                       // Lombok getter/setter cho Request (cần setter để Jackson bind)
public class RoomRequest {

    @NotBlank(message = "Room number is required")
    @Size(max = 20, message = "Room number must not exceed 20 characters")
    private String roomNumber;

    @NotNull(message = "Price is required")
    @DecimalMin(value = "0.0", inclusive = false, message = "Price must be positive")
    private Double pricePerNight;

    @NotNull(message = "Status is required")
    private RoomStatus status;
}
```

**Mẫu Response:**
```java
// File: src/main/java/com/dev/backend/dto/response/RoomResponse.java
package com.dev.backend.dto.response;

// Dùng Java Record cho Response (immutable, concise)
// Không cần @Data vì record tự generate getter
public record RoomResponse(
    Long id,
    String roomNumber,
    Double pricePerNight,
    String status          // ← trả String, không phải Enum object
) {}
```

**Quy tắc DTO:**
- ✅ **Request**: dùng `@Data` class + Validation annotations (`@NotBlank`, `@NotNull`, `@Size`...)
- ✅ **Response**: ưu tiên dùng `record` (Java 16+) — ngắn gọn, immutable
- ✅ Tên field trong Response DTO: phản ánh đúng data cần trả, không phải tên column DB
- ❌ KHÔNG đặt Entity hoặc JPA object vào DTO
- ❌ Response KHÔNG được chứa: `password`, `passwordHash`, audit fields thừa

---

### 3.4 Mapper

**Mẫu chuẩn:**
```java
// File: src/main/java/com/dev/backend/mapper/RoomMapper.java
package com.dev.backend.mapper;

import com.dev.backend.dto.request.RoomRequest;
import com.dev.backend.dto.response.RoomResponse;
import com.dev.backend.entity.Room;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring")   // ← BẮT BUỘC để Spring inject được Mapper
public interface RoomMapper {

    // Entity → Response DTO (dùng khi đọc data)
    RoomResponse toResponse(Room room);

    // Request DTO → Entity (dùng khi tạo mới)
    Room toEntity(RoomRequest request);

    // Cập nhật Entity từ Request (dùng khi update, tránh tạo object mới)
    @Mapping(target = "id", ignore = true)   // ← ignore field không map
    void updateEntity(RoomRequest request, @MappingTarget Room room);
}
```

**Quy tắc Mapper:**
- ✅ `@Mapper(componentModel = "spring")` — bắt buộc
- ✅ Method `toResponse(Entity)` → DTO Response
- ✅ Method `toEntity(Request)` → Entity
- ✅ Method `updateEntity(Request, @MappingTarget Entity)` cho update
- ✅ Dùng `@Mapping(target = "...", ignore = true)` để bỏ qua field không cần map
- ❌ KHÔNG convert thủ công trong Service/Controller, phải luôn qua Mapper

---

### 3.5 Service

**Mẫu chuẩn — Interface:**
```java
// File: src/main/java/com/dev/backend/service/RoomService.java
package com.dev.backend.service;

import com.dev.backend.dto.request.RoomRequest;
import com.dev.backend.dto.response.RoomResponse;
import java.util.List;

public interface RoomService {

    // Trả DTO, nhận DTO hoặc primitive — KHÔNG có Entity trong signature
    RoomResponse findById(Long id);
    List<RoomResponse> findAll();
    RoomResponse create(RoomRequest request);
    RoomResponse update(Long id, RoomRequest request);
    void delete(Long id);
}
```

**Mẫu chuẩn — Implementation:**
```java
// File: src/main/java/com/dev/backend/service/impl/RoomServiceImpl.java
package com.dev.backend.service.impl;

import com.dev.backend.dto.request.RoomRequest;
import com.dev.backend.dto.response.RoomResponse;
import com.dev.backend.entity.Room;
import com.dev.backend.exception.customize.ResourceNotFoundException;
import com.dev.backend.mapper.RoomMapper;
import com.dev.backend.repository.RoomRepository;
import com.dev.backend.service.RoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor           // Lombok: inject qua constructor (không dùng @Autowired)
public class RoomServiceImpl implements RoomService {

    private final RoomRepository roomRepository;
    private final RoomMapper roomMapper;

    @Override
    public RoomResponse findById(Long id) {
        Room room = roomRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));
        return roomMapper.toResponse(room);
    }

    @Override
    public List<RoomResponse> findAll() {
        return roomRepository.findAll()
            .stream()
            .map(roomMapper::toResponse)   // ← dùng method reference
            .toList();
    }

    @Override
    @Transactional                         // ← dùng cho create/update/delete
    public RoomResponse create(RoomRequest request) {
        // 1. Validate business rule
        if (roomRepository.existsByRoomNumber(request.getRoomNumber())) {
            throw new BadRequestException("Room number already exists: " + request.getRoomNumber());
        }
        // 2. Convert DTO → Entity
        Room room = roomMapper.toEntity(request);
        // 3. Save
        Room saved = roomRepository.save(room);
        // 4. Convert Entity → DTO và trả về
        return roomMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public RoomResponse update(Long id, RoomRequest request) {
        Room existing = roomRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));
        roomMapper.updateEntity(request, existing);   // ← cập nhật trực tiếp, không tạo mới
        return roomMapper.toResponse(roomRepository.save(existing));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!roomRepository.existsById(id)) {
            throw new ResourceNotFoundException("Room not found with id: " + id);
        }
        roomRepository.deleteById(id);
    }
}
```

**Quy tắc Service:**
- ✅ Luôn tạo **interface trước**, rồi mới tạo impl
- ✅ Dùng `@Transactional` cho mọi method create/update/delete
- ✅ Dùng `@RequiredArgsConstructor` thay vì `@Autowired`
- ✅ Business logic (validate, check duplicate...) đặt ở đây
- ❌ KHÔNG trả Entity từ Service public method
- ❌ KHÔNG gọi `roomMapper.toEntity()` rồi `.set...()` thủ công — dùng `updateEntity`

---

### 3.6 Controller

**Mẫu chuẩn:**
```java
// File: src/main/java/com/dev/backend/controller/RoomController.java
package com.dev.backend.controller;

import com.dev.backend.dto.request.RoomRequest;
import com.dev.backend.dto.response.RoomResponse;
import com.dev.backend.service.RoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/rooms")       // ← URL prefix: /api/{entity-name-plural}
@RequiredArgsConstructor
@Tag(name = "Room", description = "Room management APIs")   // Swagger tag
public class RoomController {

    private final RoomService roomService;   // ← inject INTERFACE, không phải Impl

    @GetMapping
    @Operation(summary = "Get all rooms")
    public ResponseEntity<List<RoomResponse>> getAll() {
        return ResponseEntity.ok(roomService.findAll());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get room by ID")
    public ResponseEntity<RoomResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(roomService.findById(id));
    }

    @PostMapping
    @Operation(summary = "Create a new room")
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody RoomRequest request) {
        // @Valid ← BẮT BUỘC để kích hoạt Bean Validation
        return ResponseEntity.status(HttpStatus.CREATED).body(roomService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update room by ID")
    public ResponseEntity<RoomResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody RoomRequest request) {
        return ResponseEntity.ok(roomService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete room by ID")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        roomService.delete(id);
        return ResponseEntity.noContent().build();   // ← DELETE trả 204 No Content
    }
}
```

**Quy tắc Controller — HTTP Status Code chuẩn:**

| Hành động | HTTP Method | Status Code thành công |
|-----------|-------------|------------------------|
| Lấy danh sách | GET | `200 OK` |
| Lấy 1 object | GET | `200 OK` |
| Tạo mới | POST | `201 Created` |
| Cập nhật | PUT / PATCH | `200 OK` |
| Xóa | DELETE | `204 No Content` |

**Quy tắc URL (REST convention):**
```
GET    /api/rooms          → lấy tất cả phòng
GET    /api/rooms/{id}     → lấy phòng theo ID
POST   /api/rooms          → tạo phòng mới
PUT    /api/rooms/{id}     → cập nhật phòng
DELETE /api/rooms/{id}     → xóa phòng
GET    /api/rooms/{id}/bookings → lấy booking của phòng (nested resource)
```

**Quy tắc Controller:**
- ✅ `@Valid` trước mọi `@RequestBody` để validate input
- ✅ Luôn trả `ResponseEntity<T>` với đúng HTTP status code
- ✅ `@Operation(summary = ...)` cho mọi endpoint để có Swagger doc
- ❌ KHÔNG đặt business logic trong Controller
- ❌ KHÔNG inject Repository vào Controller
- ❌ KHÔNG gọi `roomMapper` trong Controller

---

### 3.7 Exception

**Custom Exception:**
```java
// File: src/main/java/com/dev/backend/exception/customize/ResourceNotFoundException.java
package com.dev.backend.exception.customize;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
```

**Global Exception Handler:**
```java
// File: src/main/java/com/dev/backend/exception/GlobalExceptionHandler.java
package com.dev.backend.exception;

import com.dev.backend.exception.customize.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.HashMap;
import java.util.Map;

@RestControllerAdvice   // ← bắt exception từ mọi Controller
public class GlobalExceptionHandler {

    // Bắt lỗi validation (@Valid không pass)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> handleValidation(
            MethodArgumentNotValidException ex) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
            .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));
        return ResponseEntity.badRequest().body(errors);
    }

    // Bắt lỗi không tìm thấy resource
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<String> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ex.getMessage());
    }

    // Bắt tất cả exception còn lại (safety net)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<String> handleAll(Exception ex) {
        return ResponseEntity.internalServerError().body("Internal server error");
    }
}
```

---

### 3.8 Security

**Quy tắc lấy user đang đăng nhập:**
```java
// ĐÚNG — Lấy trong Service, truyền qua parameter
// Ở Controller:
@GetMapping("/my-bookings")
public ResponseEntity<List<BookingResponse>> getMyBookings(
        Authentication authentication) {       // ← Spring inject tự động
    String userEmail = authentication.getName();
    return ResponseEntity.ok(bookingService.findByUserEmail(userEmail));
}

// SAI — KHÔNG làm thế này trong Repository hoặc Entity
// repository.findBySecurityContext();  ← sai!
```

---

## 4. Checklist trước khi commit

Trước khi push code lên git, tự kiểm tra:

### ✅ File placement
- [ ] Entity nằm trong `entity/`
- [ ] Repository nằm trong `repository/`
- [ ] Service interface trong `service/`, impl trong `service/impl/`
- [ ] Controller trong `controller/`
- [ ] DTO Request trong `dto/request/`, DTO Response trong `dto/response/`
- [ ] Mapper trong `mapper/`

### ✅ Naming
- [ ] Class name đúng suffix (Controller, Service, ServiceImpl, Repository, Request, Response, Mapper)
- [ ] Method name dùng đúng prefix (find, findAll, create, update, delete, existsBy)
- [ ] Field name camelCase, có nghĩa

### ✅ Layer rules
- [ ] Controller KHÔNG có business logic
- [ ] Controller KHÔNG inject Repository
- [ ] Service method không trả Entity ra ngoài
- [ ] Conversion Entity ↔ DTO đều đi qua Mapper
- [ ] Create/Update/Delete Service method có `@Transactional`
- [ ] Controller POST method trả `201 Created`, DELETE trả `204 No Content`
- [ ] `@Valid` có trước `@RequestBody`

### ✅ Code quality
- [ ] Không có `System.out.println()` (dùng Logger nếu cần)
- [ ] Không có code bị comment-out dài hàng chục dòng
- [ ] Không có import không dùng (`Unused import`)

---

## 5. Danh sách điều cấm (Anti-pattern)

Những pattern dưới đây sẽ bị **từ chối trong code review**:

### ❌ Anti-pattern 1: Inject Repository vào Controller
```java
// SAI
@RestController
public class RoomController {
    @Autowired
    private RoomRepository roomRepository;   // ← SAI! không được inject Repository vào Controller
}

// ĐÚNG
@RestController
public class RoomController {
    private final RoomService roomService;   // ← chỉ inject Service
}
```

### ❌ Anti-pattern 2: Trả Entity từ Controller
```java
// SAI
@GetMapping("/{id}")
public ResponseEntity<Room> getById(@PathVariable Long id) {  // ← SAI! Room là Entity
    return ResponseEntity.ok(roomRepository.findById(id).get());
}

// ĐÚNG
@GetMapping("/{id}")
public ResponseEntity<RoomResponse> getById(@PathVariable Long id) {  // ← RoomResponse là DTO
    return ResponseEntity.ok(roomService.findById(id));
}
```

### ❌ Anti-pattern 3: Convert thủ công không qua Mapper
```java
// SAI
public RoomResponse findById(Long id) {
    Room room = roomRepository.findById(id).orElseThrow(...);
    RoomResponse response = new RoomResponse(  // ← SAI! không convert thủ công
        room.getId(),
        room.getRoomNumber(),
        ...
    );
    return response;
}

// ĐÚNG
public RoomResponse findById(Long id) {
    Room room = roomRepository.findById(id).orElseThrow(...);
    return roomMapper.toResponse(room);   // ← đúng! dùng Mapper
}
```

### ❌ Anti-pattern 4: Business logic trong Controller
```java
// SAI
@PostMapping
public ResponseEntity<RoomResponse> create(@RequestBody RoomRequest request) {
    if (roomRepository.existsByRoomNumber(request.getRoomNumber())) {  // ← SAI! logic này thuộc Service
        return ResponseEntity.badRequest().build();
    }
    ...
}

// ĐÚNG — logic validate đặt trong Service
@PostMapping
public ResponseEntity<RoomResponse> create(@Valid @RequestBody RoomRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(roomService.create(request));
}
```

### ❌ Anti-pattern 5: Dùng @Autowired thay vì constructor injection
```java
// SAI
@Service
public class RoomServiceImpl {
    @Autowired
    private RoomRepository roomRepository;   // ← field injection, khó test
}

// ĐÚNG
@Service
@RequiredArgsConstructor
public class RoomServiceImpl {
    private final RoomRepository roomRepository;   // ← constructor injection qua @RequiredArgsConstructor
}
```

---

*Coding Convention version 1.0 — IS2005-G2 Backend Team*
*Cập nhật: 2026-09-30*
*Liên kết: [ADR-001_MVC-Architecture.md](../03_Design/ADR/ADR-001_MVC-Architecture.md)*
