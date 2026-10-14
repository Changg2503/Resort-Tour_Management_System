# RULE: Tuân thủ kiến trúc MVC & Coding Convention — ISP392-SU26

> **Trigger**: `always_on`
> **Phạm vi**: Toàn bộ quá trình sinh code Backend (Java/Spring Boot) và Frontend (React/TypeScript)
> **Tài liệu gốc**:
> - Kiến trúc: `e:\ISP392-SU26\03_Design\ADR\ADR-001_MVC-Architecture.md`
> - Convention: `e:\ISP392-SU26\03_Design\ADR\CODING-CONVENTION_MVC.md`

---

## CHECKPOINT — Các ràng buộc BẮT BUỘC (Luôn áp dụng)

Mỗi khi sinh code, PHẢI tự kiểm tra toàn bộ các điểm sau trước khi xuất kết quả:

---

### [CP-01] PHÂN TẦNG MVC — Không được vi phạm ranh giới layer

| Layer | Được làm | KHÔNG được làm |
|-------|----------|----------------|
| `controller/` | Nhận HTTP request, lấy Authentication, gọi Service, wrap ResponseEntity | Viết logic nghiệp vụ, gọi Repository trực tiếp, tính toán |
| `service/impl/` | Validate, xử lý nghiệp vụ, gọi Repository, chuyển Entity→DTO | Nhận HttpServletRequest, dùng @RequestBody |
| `repository/` | Query DB bằng Spring Data JPA hoặc @Query | Viết logic nghiệp vụ, gọi Service |

**Vi phạm mẫu — KHÔNG được sinh code theo những pattern sau:**
```java
// VI PHẠM: Controller gọi Repository trực tiếp
@RestController
public class XxxController {
    private final XxxRepository repo;  // SAI
}

// VI PHẠM: Controller chứa logic nghiệp vụ
@PostMapping
public ResponseEntity<?> create(@RequestBody XxxRequest req) {
    if (req.getDate().isBefore(LocalDate.now())) { ... }  // SAI: validate phải ở Service
}

// VI PHẠM: Trả Entity ra ngoài API
public ResponseEntity<DatPhong> taoDatPhong(...) { ... }  // SAI: phải là DTO Response
```

---

### [CP-02] ĐẶT TÊN FILE — Bắt buộc theo hậu tố chuẩn

```
Controller      → XxxController.java          (package: com.dev.backend.controller)
Service         → XxxService.java             (package: com.dev.backend.service)
ServiceImpl     → XxxServiceImpl.java         (package: com.dev.backend.service.impl)
Repository      → XxxRepository.java          (package: com.dev.backend.repository)
Entity          → Xxx.java                    (package: com.dev.backend.entity)
DTO Request     → XxxCreateRequest.java       (package: com.dev.backend.dto.request)
DTO Response    → XxxResponse.java            (package: com.dev.backend.dto.response)
```

Không được tự ý đặt hậu tố khác: `API`, `Manager`, `DAO`, `Handler`, `Input`, `Output`.

---

### [CP-03] TRÌNH TỰ BƯỚC TRONG SERVICE — Bắt buộc theo thứ tự

Mỗi method trong `ServiceImpl` PHẢI theo đúng thứ tự:

```
1. VALIDATE   → Kiểm tra dữ liệu đầu vào (ngày tháng, regex, null check)
2. FIND       → Tìm Entity từ DB bằng Repository.findById().orElseThrow()
3. BUSINESS   → Tính toán, đổi trạng thái, áp dụng quy tắc nghiệp vụ
4. SAVE       → Lưu vào DB bằng Repository.save()
5. CONVERT    → Chuyển Entity → DTO Response
6. RETURN     → Trả về DTO
```

---

### [CP-04] EXCEPTION — Chỉ dùng CommonException với message Tiếng Việt

```java
// ĐÚNG
throw new CommonException("Ngày nhận phòng không được trước ngày hôm nay");
throw new CommonException("Không tìm thấy đơn đặt phòng: " + id);

// SAI
throw new Exception("error");
throw new RuntimeException("Not found");
return null;  // KHÔNG trả null thay cho exception
```

Khi dùng `findById()`:
```java
// BẮT BUỘC: orElseThrow với message rõ ràng
Entity e = repository.findById(id)
    .orElseThrow(() -> new CommonException("Không tìm thấy [tên nghiệp vụ]: " + id));
```

---

### [CP-05] DTO — Không bao giờ expose Entity ra ngoài API

```java
// Controller return type:
ResponseEntity<XxxResponse>  // ĐÚNG — DTO
ResponseEntity<Xxx>          // SAI  — Entity

// Service method return type:
XxxResponse methodName(...)  // ĐÚNG — DTO
Xxx methodName(...)          // SAI  — Entity (ngoại lệ: method private nội bộ)
```

---

### [CP-06] AUTHENTICATION — Lấy từ SecurityContext, không hardcode

```java
// ĐÚNG: Lấy username từ tham số truyền xuống từ Controller
public XxxResponse create(XxxRequest request, String username) { ... }

// ĐÚNG: Lấy từ SecurityContextHolder khi cần kiểm tra role nội bộ trong Service
Authentication auth = SecurityContextHolder.getContext().getAuthentication();

// SAI: Hardcode user/id
String userId = "admin";  // SAI
```

---

### [CP-07] BẢO VỆ DỮ LIỆU CÁ NHÂN — Bắt buộc theo NĐ 356/2025

| Dữ liệu | Quy tắc |
|---------|---------|
| CCCD/CMND trong Response | PHẢI qua `maskIdNumber()` — trả `****1234`, không trả số thật |
| CCCD trong Request | KHÔNG bắt buộc khi đặt online, validate format nếu có |
| Đồng ý xử lý dữ liệu | Khi `consentAccepted = true` → PHẢI lưu `DongYDuLieu` |
| Khai báo lưu trú | Khi check-in → PHẢI lưu `KhaiBaoLuuTru` cho từng khách |

Field trả về CCCD trong Response DTO phải tên là `idNumberMasked`, không phải `idNumber`.

---

### [CP-08] ANNOTATION BẮT BUỘC

```java
// Controller
@RestController
@RequestMapping("/api/ten-endpoint")
@RequiredArgsConstructor

// ServiceImpl
@Service
@RequiredArgsConstructor
// Method ghi DB:
@Transactional
// Method chỉ đọc:
@Transactional(readOnly = true)

// Repository
// extends JpaRepository<Entity, String>
```

---

### [CP-09] THỨ TỰ TẠO FILE KHI LÀM TÍNH NĂNG MỚI

```
Bước 1: Entity.java                (nếu cần bảng mới)
Bước 2: XxxRepository.java
Bước 3: XxxCreateRequest.java      (dto/request/)
Bước 4: XxxResponse.java           (dto/response/)
Bước 5: XxxService.java            (service/ — Interface)
Bước 6: XxxServiceImpl.java        (service/impl/)
Bước 7: XxxController.java         (controller/)
```

Không được bỏ qua bước Interface (Bước 5) — ServiceImpl phải implements Interface.

---

### [CP-10] FRONTEND — Các ràng buộc bổ sung

```typescript
// API URL: KHÔNG hardcode trong Component
// SAI:
fetch('http://localhost:8080/api/dat-phong', ...)

// ĐÚNG: Đặt trong src/api/ hoặc dùng biến môi trường
const API_BASE = import.meta.env.VITE_API_URL;

// CCCD: Hiển thị idNumberMasked, không lưu localStorage
// SAI:
localStorage.setItem('cccd', user.idNumber);

// ĐÚNG:
<p>{booking.idNumberMasked}</p>  // đã che sẵn từ backend
```

---

## CHECKLIST TỰ KIỂM TRA TRƯỚC KHI XUẤT CODE

Trước khi trả lời với bất kỳ đoạn code nào, hãy tự hỏi:

- [ ] Controller có gọi Repository không? → Nếu có: **VI PHẠM CP-01**
- [ ] Controller có logic nghiệp vụ không? → Nếu có: **VI PHẠM CP-01**
- [ ] Return type có phải Entity không? → Nếu có: **VI PHẠM CP-05**
- [ ] Tên file có đúng hậu tố không? → Nếu sai: **VI PHẠM CP-02**
- [ ] Service có `@Transactional` không? → Nếu thiếu: **VI PHẠM CP-08**
- [ ] Có dùng `.get()` thay vì `orElseThrow()`? → Nếu có: **VI PHẠM CP-04**
- [ ] CCCD response có phải `idNumberMasked` không? → Nếu không: **VI PHẠM CP-07**
- [ ] ServiceImpl có implements Interface không? → Nếu không: **VI PHẠM CP-09**

---

*Rule file version 1.0 — ISP392-SU26 G2*
*Checkpoint được tạo từ: 03_Design/ADR/ADR-001_MVC-Architecture.md & CODING-CONVENTION_MVC.md*
*Cập nhật: 2026-09-30*
