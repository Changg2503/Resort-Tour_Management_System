# Coding Convention — ISP392-SU26 Hotel Management

# Quy ước viết code theo kiến trúc MVC (Dành cho người không chuyên code)

**Version:** 1.0
**Date:** 2026-09-30
**Áp dụng cho:** Backend (Spring Boot) + Frontend (React)
**Tham chiếu:** ADR-001_MVC-Architecture.md

> **Hướng dẫn đọc tài liệu này:**
> Mỗi quy tắc đều có phần **"CODE TRUY VẾT"** — tức là bạn thấy ở file thật trong dự án,
> tại dòng code cụ thể nào, để bạn có thể mở file đó ra và kiểm chứng ngay.

---

## MỤC LỤC

1. [Quy tắc đặt tên File](#1-quy-tắc-đặt-tên-file)
2. [Quy tắc tầng Controller](#2-quy-tắc-tầng-controller)
3. [Quy tắc tầng Service](#3-quy-tắc-tầng-service)
4. [Quy tắc tầng Repository](#4-quy-tắc-tầng-repository)
5. [Quy tắc DTO - Dữ liệu trung gian](#5-quy-tắc-dto---dữ-liệu-trung-gian)
6. [Quy tắc xử lý lỗi](#6-quy-tắc-xử-lý-lỗi)
7. [Quy tắc bảo vệ dữ liệu cá nhân](#7-quy-tắc-bảo-vệ-dữ-liệu-cá-nhân)
8. [Quy tắc viết Comment](#8-quy-tắc-viết-comment)
9. [Quy tắc Frontend React](#9-quy-tắc-frontend-react)
10. [Checklist trước khi commit](#10-checklist-trước-khi-commit)

---

## 1. Quy tắc đặt tên File

### 1.1 Backend — Tên file Java

| Tầng                  | Hậu tố bắt buộc       | Ví dụ đúng                 | Ví dụ sai                            |
| ---------------------- | ------------------------- | ------------------------------ | -------------------------------------- |
| Controller             | `Controller`            | `DatPhongController.java`    | `DatPhongAPI.java`                   |
| Service Interface      | `Service`               | `DatPhongService.java`       | `DatPhongManager.java`               |
| Service Implementation | `ServiceImpl`           | `DatPhongServiceImpl.java`   | `DatPhongServiceImplementation.java` |
| Repository             | `Repository`            | `DatPhongRepository.java`    | `DatPhongDAO.java`                   |
| Entity (Bảng DB)      | *(không có hậu tố)* | `DatPhong.java`              | `DatPhongEntity.java`                |
| DTO Request            | `Request`               | `DatPhongCreateRequest.java` | `DatPhongInput.java`                 |
| DTO Response           | `Response`              | `DatPhongResponse.java`      | `DatPhongOutput.java`                |

> **CODE TRUY VẾT — Kiểm chứng ngay:**
> Mở folder `e:\ISP392-SU26\05_Development\backend\src\main\java\com\dev\backend\`
>
> - `controller\DatPhongController.java` ← đúng chuẩn
> - `service\DatPhongService.java` ← Interface
> - `service\impl\DatPhongServiceImpl.java` ← Implementation
> - `dto\request\DatPhongCreateRequest.java` ← DTO đầu vào
> - `dto\response\DatPhongResponse.java` ← DTO đầu ra

### 1.2 Quy tắc đặt tên Package (thư mục)

```
Bắt buộc theo đúng cấu trúc:

com.dev.backend.controller     ← tất cả Controller
com.dev.backend.service        ← tất cả Service Interface
com.dev.backend.service.impl   ← tất cả ServiceImpl
com.dev.backend.repository     ← tất cả Repository
com.dev.backend.entity         ← tất cả Entity
com.dev.backend.dto.request    ← tất cả DTO đầu vào
com.dev.backend.dto.response   ← tất cả DTO đầu ra
com.dev.backend.exception      ← Exception handling
com.dev.backend.security       ← JWT, Security
com.dev.backend.config         ← Cấu hình Bean
```

---

## 2. Quy tắc tầng Controller

### 2.1 Controller CHỈ được làm 3 việc

```
ĐÚNG — Controller làm đúng 3 việc:

1. Khai báo endpoint (URL, method HTTP)
2. Lấy thông tin người dùng từ JWT
3. Gọi Service và trả kết quả về
```

### 2.2 Template Controller chuẩn

```java
@RestController                           // (1) Annotation bắt buộc
@RequestMapping("/api/dat-phong")         // (2) Tiền tố URL
@RequiredArgsConstructor                  // (3) Inject Service qua constructor
public class DatPhongController {

    private final DatPhongService datPhongService;  // (4) Chỉ inject Service, không inject Repository

    @PostMapping                          // (5) Khai báo HTTP method
    public ResponseEntity<DatPhongResponse> taoDatPhong(  // (6) Trả về DTO, không trả Entity
            @Valid @RequestBody DatPhongCreateRequest request,  // (7) Nhận DTO, không nhận Entity
            Authentication authentication) {              // (8) Lấy user từ JWT
        String username = authentication != null ? authentication.getName() : null;
        return ResponseEntity.ok(datPhongService.taoDatPhong(request, username)); // (9) Gọi Service
    }
}
```

> **CODE TRUY VẾT:**
> File: `e:\ISP392-SU26\05_Development\backend\src\main\java\com\dev\backend\controller\DatPhongController.java`
>
> - Dòng 16-18: Các annotation bắt buộc (`@RestController`, `@RequestMapping`, `@RequiredArgsConstructor`)
> - Dòng 21: Inject Service qua `private final` (không `new`)
> - Dòng 23-29: Method nhận request, lấy username từ JWT, gọi Service

### 2.3 Phân quyền trong Controller

```java
// Endpoint chỉ dành cho ADMIN, MANAGER, RECEPTIONIST
@PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
public ResponseEntity<?> endpointAdmin(...) { ... }

// Endpoint yêu cầu đăng nhập (bất kỳ role nào)
@PreAuthorize("isAuthenticated()")
public ResponseEntity<?> endpointUser(...) { ... }

// Endpoint không cần đăng nhập (khách vãng lai)
// --> Không cần @PreAuthorize, nhưng PHẢI kiểm tra authentication != null trong method
```

> **CODE TRUY VẾT:**
> File: `DatPhongController.java`
>
> - Dòng 32: `@PreAuthorize("isAuthenticated()")` — endpoint xem lịch sử đặt phòng của mình
> - Dòng 43: `@PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")` — endpoint admin
> - Dòng 23: Không có `@PreAuthorize` — khách vãng lai cũng có thể đặt phòng

### 2.4 Các lỗi phổ biến ở tầng Controller — KHÔNG được làm

```java
// SAI (1): Viết logic nghiệp vụ trong Controller
@PostMapping
public ResponseEntity<?> taoDatPhong(@RequestBody DatPhongCreateRequest req) {
    if (req.getCheckInDate().isBefore(LocalDate.now())) {  // SAI: validate ở đây
        return ResponseEntity.badRequest().body("Ngày không hợp lệ");
    }
    // ... thêm code xử lý nữa
}

// SAI (2): Inject Repository vào Controller
@RestController
public class DatPhongController {
    private final DatPhongRepository repo;  // SAI: Controller không được dùng Repository trực tiếp
}

// SAI (3): Trả Entity ra ngoài
public ResponseEntity<DatPhong> taoDatPhong(...) { ... }  // SAI: DatPhong là Entity
// ĐÚNG:
public ResponseEntity<DatPhongResponse> taoDatPhong(...) { ... }  // ĐÚNG: DatPhongResponse là DTO
```

---

## 3. Quy tắc tầng Service

### 3.1 Luôn tạo Interface trước, Implementation sau

```
Bước 1: Tạo Interface trong package com.dev.backend.service
        Ví dụ: DatPhongService.java

Bước 2: Tạo Implementation trong com.dev.backend.service.impl
        Ví dụ: DatPhongServiceImpl.java implements DatPhongService
```

### 3.2 Template Service chuẩn

```java
// FILE 1: DatPhongService.java (Interface — "Bản hợp đồng")
public interface DatPhongService {
    DatPhongResponse taoDatPhong(DatPhongCreateRequest request, String username);
    DatPhongResponse xacNhanDatPhong(String datPhongId);
    List<DatPhongResponse> layDanhSachDatPhongCuaToi(String username);
}

// FILE 2: DatPhongServiceImpl.java (Thực thi thật sự)
@Service                                    // (1) Annotation bắt buộc
@RequiredArgsConstructor                    // (2) Inject Repository qua constructor
public class DatPhongServiceImpl implements DatPhongService {

    private final DatPhongRepository datPhongRepository;     // (3) Inject Repository
    private final HangPhongRepository hangPhongRepository;    // (3) Inject thêm Repository khác nếu cần

    @Override
    @Transactional                          // (4) Thêm @Transactional khi ghi DB
    public DatPhongResponse taoDatPhong(DatPhongCreateRequest request, String username) {
        // (5) BƯỚC 1: Validate dữ liệu đầu vào
        if (request.getCheckInDate().isBefore(LocalDate.now())) {
            throw new CommonException("Ngày nhận phòng không được trước hôm nay");
        }

        // (6) BƯỚC 2: Tìm dữ liệu liên quan
        HangPhong hangPhong = hangPhongRepository.findById(request.getHangPhongId())
                .orElseThrow(() -> new CommonException("Hạng phòng không tồn tại"));

        // (7) BƯỚC 3: Tính toán, xử lý nghiệp vụ
        long nights = ChronoUnit.DAYS.between(request.getCheckInDate(), request.getCheckOutDate());
        BigDecimal total = hangPhong.getBasePrice().multiply(BigDecimal.valueOf(nights));

        // (8) BƯỚC 4: Lưu vào DB
        DatPhong saved = datPhongRepository.save(datPhong);

        // (9) BƯỚC 5: Chuyển Entity -> DTO và trả về
        return toResponse(saved);
    }
}
```

> **CODE TRUY VẾT:**
> File: `e:\ISP392-SU26\05_Development\backend\src\main\java\com\dev\backend\service\impl\DatPhongServiceImpl.java`
>
> - Dòng 26-27: `@Service` và `@RequiredArgsConstructor`
> - Dòng 28: `implements DatPhongService` — bắt buộc implement interface
> - Dòng 30-36: Inject các Repository cần thiết
> - Dòng 40-129: Method `taoDatPhong` — đầy đủ 5 bước

### 3.3 Trình tự bắt buộc trong một method Service

```
Mỗi method ServiceImpl PHẢI theo thứ tự này:

BƯỚC 1: Validate — Kiểm tra dữ liệu đầu vào hợp lệ không
BƯỚC 2: Find — Tìm các Entity cần thiết từ DB
BƯỚC 3: Business Logic — Tính toán, kiểm tra nghiệp vụ
BƯỚC 4: Save — Lưu vào DB
BƯỚC 5: Convert — Chuyển Entity sang DTO Response
BƯỚC 6: Return — Trả về DTO
```

> **CODE TRUY VẾT — Xem 5 bước thực tế trong dự án:**
> File: `DatPhongServiceImpl.java`, method `taoDatPhong` (dòng 40-129):
>
> - Dòng 42-66: BƯỚC 1 — Validate (check-in date, check-out date, SĐT, CCCD)
> - Dòng 68-69: BƯỚC 2 — Find HangPhong từ DB
> - Dòng 76-86: BƯỚC 3 — Tính số đêm, tiền phòng, tạo booking code
> - Dòng 88-114: BƯỚC 4 — Lưu DatPhong và ChiTietDatPhong
> - Dòng 128: BƯỚC 5+6 — Convert và return

### 3.4 Quy tắc @Transactional

```java
// Khi method GHI vào DB (INSERT, UPDATE, DELETE) -> Phải có @Transactional
@Transactional
public DatPhongResponse taoDatPhong(...) { ... }

// Khi method CHỈ ĐỌC từ DB -> Dùng @Transactional(readOnly = true) để tối ưu
@Transactional(readOnly = true)
public List<DatPhongResponse> layDanhSach(...) { ... }
```

> **CODE TRUY VẾT:**
> File: `DatPhongServiceImpl.java`
>
> - Dòng 39: `@Transactional` — method `taoDatPhong` có ghi DB
> - Dòng 154: `@Transactional(readOnly = true)` — method chỉ đọc danh sách

---

## 4. Quy tắc tầng Repository

### 4.1 Template Repository chuẩn

```java
@Repository  // Có thể bỏ qua vì JpaRepository tự đăng ký, nhưng nên để rõ ràng
public interface DatPhongRepository extends JpaRepository<DatPhong, String> {

    // Query tự động từ tên method — Spring Data JPA tự tạo SQL
    List<DatPhong> findByNguoiDung_IdOrderByCreatedAtDesc(String nguoiDungId);

    List<DatPhong> findAllByOrderByCreatedAtDesc();

    // Query phức tạp hơn dùng @Query
    @Query("SELECT d FROM DatPhong d WHERE d.status = :status AND d.checkInDate = :date")
    List<DatPhong> findByStatusAndDate(@Param("status") BookingStatus status,
                                       @Param("date") LocalDate date);
}
```

> **CODE TRUY VẾT:**
> File: `e:\ISP392-SU26\05_Development\backend\src\main\java\com\dev\backend\repository\`
> Xem `DatPhongRepository.java` để thấy các method query thực tế

### 4.2 Quy tắc đặt tên Query Method

```
Cú pháp: find[Entity]By[Field]OrderBy[Field][Asc/Desc]

Ví dụ:
findByNguoiDung_Id(...)                     ← Tìm theo userId
findByStatus(...)                            ← Tìm theo trạng thái
findByNguoiDung_IdOrderByCreatedAtDesc(...)  ← Tìm theo userId, sắp xếp mới nhất trước
findAllByOrderByCreatedAtDesc()              ← Lấy tất cả, sắp xếp mới nhất trước
```

---

## 5. Quy tắc DTO - Dữ liệu trung gian

### 5.1 Tại sao cần DTO?

```
VẤN ĐỀ nếu không dùng DTO:

Client gửi lên:  { "id": "...", "status": "ADMIN", "password": "..." }
                              ^-- Khách tự chỉnh status!  ^-- Lộ password!

GIẢI PHÁP dùng DTO:

DatPhongCreateRequest chỉ có:
  { "hangPhongId", "checkInDate", "checkOutDate", "contactName", ... }
  Không có "id", "status", "password" — khách không thể tự sửa những trường này
```

### 5.2 Template Request DTO chuẩn

```java
@Data                   // Lombok: tự tạo getter, setter, toString
@Builder                // Lombok: cho phép dùng builder pattern
@NoArgsConstructor      // Lombok: tạo constructor không tham số
@AllArgsConstructor     // Lombok: tạo constructor đủ tham số
public class DatPhongCreateRequest {

    @NotBlank(message = "Hạng phòng không được để trống")
    private String hangPhongId;

    @NotNull(message = "Ngày check-in không được để trống")
    private LocalDate checkInDate;

    @NotNull(message = "Ngày check-out không được để trống")
    private LocalDate checkOutDate;

    @Min(value = 1, message = "Phải có ít nhất 1 người lớn")
    private Integer numAdults;

    private Integer numChildren;  // Không bắt buộc, mặc định 0

    private String contactName;
    private String contactPhone;
    private String contactEmail;
    private String idNumber;      // CCCD — không bắt buộc khi đặt online
    private String specialRequest;
    private Boolean consentAccepted; // Đồng ý xử lý dữ liệu cá nhân
}
```

### 5.3 Template Response DTO chuẩn

```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DatPhongResponse {
    private String id;
    private String bookingCode;
    private String contactName;
    private String contactEmail;
    private String contactPhone;
    private String idNumberMasked;    // CCCD đã che (***1234), KHÔNG phải CCCD gốc
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Integer numAdults;
    private Integer numChildren;
    private BookingStatus status;
    private BigDecimal depositAmount;
    private BigDecimal estimatedTotal;
    private String specialRequest;
    private LocalDateTime createdAt;
    private String hangPhongId;
    private String hangPhongName;
    private String chiTietDatPhongId;
    private String phongId;
    private String roomNumber;
}
```

> **LƯU Ý QUAN TRỌNG:** Field `idNumberMasked` — KHÔNG ĐƯỢC để field này là `idNumber` (tên gốc).
> Đặt tên `idNumberMasked` để nhắc nhở rằng đây là dữ liệu đã che, không phải CCCD thật.

> **CODE TRUY VẾT:**
> File: `e:\ISP392-SU26\05_Development\backend\src\main\java\com\dev\backend\dto\request\DatPhongCreateRequest.java`
> File: `e:\ISP392-SU26\05_Development\backend\src\main\java\com\dev\backend\dto\response\DatPhongResponse.java`

---

## 6. Quy tắc xử lý lỗi

### 6.1 Chỉ dùng CommonException để ném lỗi

```java
// ĐÚNG: Dùng CommonException (đã có GlobalExceptionHandler xử lý)
throw new CommonException("Ngày nhận phòng không được trước ngày hôm nay");

// SAI: Throw Exception chung chung
throw new Exception("lỗi");  // SAI

// SAI: Return null thay vì throw exception
return null;  // SAI — Controller sẽ bị NullPointerException
```

### 6.2 Message lỗi phải rõ ràng bằng Tiếng Việt

```java
// ĐÚNG: Message rõ ràng, người dùng hiểu được
throw new CommonException("Số điện thoại liên hệ phải là số điện thoại Việt Nam hợp lệ (10 - 11 chữ số, bắt đầu bằng số 0)");

// SAI: Message mơ hồ, kỹ thuật quá
throw new CommonException("Invalid phone format");  // SAI
throw new CommonException("ERROR_PHONE_001");       // SAI
```

> **CODE TRUY VẾT:**
> File: `DatPhongServiceImpl.java`, dòng 55-58:
>
> ```java
> throw new CommonException(
>     "Số điện thoại liên hệ phải là số điện thoại Việt Nam hợp lệ (10 - 11 chữ số, bắt đầu bằng số 0)");
> ```
>
> Đây là mẫu message lỗi chuẩn — Tiếng Việt, đủ thông tin, người dùng hiểu.

### 6.3 Xử lý "không tìm thấy" từ Database

```java
// ĐÚNG: Dùng orElseThrow với CommonException rõ ràng
HangPhong hangPhong = hangPhongRepository.findById(request.getHangPhongId())
        .orElseThrow(() -> new CommonException("Hạng phòng không tồn tại: " + request.getHangPhongId()));

// SAI: Dùng .get() — có thể gây NoSuchElementException khó debug
HangPhong hangPhong = hangPhongRepository.findById(id).get();  // SAI

// SAI: Check null thủ công nhưng không throw exception rõ ràng
Optional<HangPhong> opt = hangPhongRepository.findById(id);
if (!opt.isPresent()) return null;  // SAI
```

---

## 7. Quy tắc bảo vệ dữ liệu cá nhân

> **Đây là quy tắc BẮT BUỘC theo Nghị định 356/2025/NĐ-CP**

### 7.1 CCCD — Không bao giờ trả CCCD gốc ra ngoài API

```
Luồng CCCD trong hệ thống:

Khách nhập CCCD --> Lưu vào DB (idNumberRaw) --> ServiceImpl đọc
                                                       |
                                       Kiểm tra quyền (canViewFullIdNumber)
                                            /                    \
                                    ADMIN/MANAGER            Người khác
                                    Xem đầy đủ               Che: ****1234
                                            \                    /
                                        Trả về DatPhongResponse.idNumberMasked
```

> **CODE TRUY VẾT:**
> File: `DatPhongServiceImpl.java`
>
> - Dòng 387-389: Logic quyết định che hay hiển thị đầy đủ
> - Dòng 419-430: method `canViewFullIdNumber()` — kiểm tra role
> - Dòng 432-441: method `maskIdNumber()` — che CCCD (ví dụ: `************1234`)

### 7.2 Consent (Đồng ý xử lý dữ liệu)

```java
// BẮT BUỘC: Khi khách đồng ý, phải lưu DongYDuLieu
if (nguoiDung != null && Boolean.TRUE.equals(request.getConsentAccepted())) {
    DongYDuLieu dongY = DongYDuLieu.builder()
            .nguoiDung(nguoiDung)
            .consentType(ConsentType.IDENTITY_DOCUMENT)
            .policyVersion("ND356/2025")   // Phiên bản chính sách
            .granted(true)
            .ipAddress("127.0.0.1")        // TODO: lấy IP thật từ request
            .build();
    dongYDuLieuRepository.save(dongY);
}
```

> **CODE TRUY VẾT:**
> File: `DatPhongServiceImpl.java`, dòng 116-126

### 7.3 KhaiBaoLuuTru — Khai báo lưu trú theo Luật Cư trú

```java
// BẮT BUỘC khi check-in: lưu danh sách khách cho cơ quan quản lý
// Dữ liệu CCCD của khách phải được mã hoá khi lưu (getBytes hoặc encrypt thật)
byte[] idEncrypted = g.getIdNumber() != null
        ? g.getIdNumber().getBytes(StandardCharsets.UTF_8)  // TODO: dùng AES thay vì getBytes
        : new byte[0];
```

> **CODE TRUY VẾT:**
> File: `DatPhongServiceImpl.java`, dòng 224-242 (method `checkInLuuTru`)

---

## 8. Quy tắc viết Comment

### 8.1 Comment giải thích "TẠI SAO", không phải "CÁI GÌ"

```java
// SAI: Comment nói điều hiển nhiên
// Kiểm tra ngày check-in
if (request.getCheckInDate().isBefore(today)) {

// ĐÚNG: Comment giải thích lý do nghiệp vụ
// CCCD/Hộ chiếu KHÔNG bắt buộc khi đặt online - lễ tân sẽ xác minh & bổ sung khi check-in
// Nếu khách đã điền thì vẫn kiểm tra đúng định dạng.
String idNumber = request.getIdNumber() != null ...
```

### 8.2 Comment cho các đoạn code phức tạp

```java
// Sinh mã booking ngẫu nhiên độc nhất BK + timestamp
String bookingCode = "BK" + (System.currentTimeMillis() % 100000000L);

// Cọc 30% tổng tiền phòng
.depositAmount(estimatedTotal.multiply(BigDecimal.valueOf(0.3)))

// Lưu vết Consent đồng ý dữ liệu cá nhân theo Nghị định 356/2025/NĐ-CP
if (nguoiDung != null && Boolean.TRUE.equals(request.getConsentAccepted())) {
```

> **CODE TRUY VẾT:**
> File: `DatPhongServiceImpl.java`
>
> - Dòng 59-60: Comment giải thích tại sao CCCD không bắt buộc khi đặt online
> - Dòng 85: Comment giải thích logic sinh mã booking
> - Dòng 116: Comment nêu rõ cơ sở pháp lý (NĐ 356)

### 8.3 TODO Comment — Việc chưa hoàn thiện

```java
// TODO: Thay thế getBytes bằng AES-256 encryption cho CCCD
byte[] idEncrypted = g.getIdNumber().getBytes(StandardCharsets.UTF_8);

// TODO: Lấy IP address thật từ HttpServletRequest thay vì hardcode
.ipAddress("127.0.0.1")
```

---

## 9. Quy tắc Frontend React

### 9.1 Cấu trúc thư mục Frontend

```
src/
├── api/              ← Tất cả code gọi API backend
│   ├── datPhongApi.js
│   └── authApi.js
├── components/       ← Component tái sử dụng
│   ├── common/       ← Button, Input, Modal chung
│   └── feature/      ← Component theo tính năng
├── pages/            ← Trang đầy đủ (kết hợp nhiều Component)
│   ├── BookingPage.jsx
│   └── LoginPage.jsx
├── hooks/            ← Custom React hooks
├── store/            ← Quản lý state (Redux/Zustand)
├── utils/            ← Hàm tiện ích
└── constants/        ← Hằng số (URL, config)
```

### 9.2 Quy tắc gọi API

```javascript
// ĐÚNG: Tất cả URL API đặt trong constants hoặc api/ folder
// Không được hardcode URL trong Component

// File: src/api/datPhongApi.js
const API_BASE = import.meta.env.VITE_API_URL; // Lấy từ .env

export const taoDatPhong = async (request) => {
    const response = await fetch(`${API_BASE}/api/dat-phong`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
            'Authorization': `Bearer ${getToken()}`,  // Gửi JWT token
        },
        body: JSON.stringify(request),
    });
    if (!response.ok) {
        const error = await response.json();
        throw new Error(error.message);  // Lấy message từ CommonException backend
    }
    return response.json();
};

// SAI: Hardcode URL trong Component
// fetch('http://localhost:8080/api/dat-phong', ...)  // SAI
```

### 9.3 Không hiển thị CCCD gốc trên UI

```javascript
// ĐÚNG: Hiển thị idNumberMasked từ response — đã che sẵn
<p>Số CCCD: {booking.idNumberMasked}</p>
// Kết quả hiển thị: "Số CCCD: ************1234"

// SAI: Không bao giờ lưu hay hiển thị CCCD gốc
localStorage.setItem('cccd', userData.idNumber);  // SAI - KHÔNG được lưu CCCD vào localStorage
```

---

## 10. Checklist trước khi Commit

Trước khi `git commit`, kiểm tra từng mục sau:

### Backend Checklist

- [ ] **Controller** không chứa logic nghiệp vụ (chỉ gọi Service)
- [ ] **Controller** return DTO Response, không return Entity
- [ ] **ServiceImpl** có `@Transactional` cho method ghi DB
- [ ] **ServiceImpl** validate đầy đủ trước khi gọi Repository
- [ ] **Exception** dùng `CommonException` với message Tiếng Việt rõ ràng
- [ ] **CCCD** không bao giờ trả về nguyên vẹn trong Response (phải qua `maskIdNumber`)
- [ ] **Consent** được lưu khi có `consentAccepted = true`
- [ ] **KhaiBaoLuuTru** được lưu khi check-in
- [ ] File đặt tên đúng hậu tố (Controller, Service, ServiceImpl, Repository, Request, Response)
- [ ] Package đúng cấu trúc `com.dev.backend.*`

### Frontend Checklist

- [ ] URL API không hardcode trong Component (phải qua `api/` folder hoặc constants)
- [ ] JWT token được gửi trong header Authorization
- [ ] Không lưu thông tin nhạy cảm (CCCD, password) vào localStorage
- [ ] Hiển thị `idNumberMasked`, không phải `idNumber`
- [ ] Xử lý lỗi từ API (hiển thị message lỗi cho người dùng)

### Review Checklist (cho người review code)

- [ ] Đọc tên file, xác nhận đúng convention
- [ ] Tìm trong Controller xem có logic nghiệp vụ không
- [ ] Tìm trong ServiceImpl xem có gọi trực tiếp SQL không
- [ ] Tìm các chỗ xử lý CCCD, xác nhận có che trước khi trả về
- [ ] Tìm các chỗ lưu dữ liệu cá nhân, xác nhận có lưu Consent

---

## Tóm tắt nhanh (Quick Reference)

```
Khi làm tính năng mới, tạo các file theo thứ tự:

1. Entity.java              ← Bảng DB (nếu cần bảng mới)
2. EntityRepository.java    ← Query DB
3. XxxRequest.java          ← DTO nhận dữ liệu từ client (dto/request/)
4. XxxResponse.java         ← DTO trả dữ liệu về client (dto/response/)
5. XxxService.java          ← Interface định nghĩa method (service/)
6. XxxServiceImpl.java      ← Implement thật sự (service/impl/)
7. XxxController.java       ← Nhận HTTP request (controller/)
```

---

*Coding Convention v1.0 — ISP392-SU26 G2*
*Tham chiếu: ADR-001_MVC-Architecture.md*
*Cập nhật: 2026-09-30*
