# ADR-001 — Chọn kiến trúc MVC phân tầng (Layered MVC) cho PhucNguyen Resort & Tour Hub

**Status:** `Accepted`
**Date:** 2026-09-30
**Deciders:** Nhóm IS2005 EIS G2 — Tài, Khôi, Trang *(bổ sung đủ họ tên + vai trò: Tech Lead / BA / Dev)*
**Context tags:** #architecture #mvc #layering #traceability #consent #enforcement
**US References:** `UC01`, `UC02`, `UC07`, `UC09`, `UC11`, `UC13`, `UC20` ⭐ *CASE 2.0*
**BR References:** `BR-LEGAL-01`, `BR-LEGAL-05`, `BR-LEGAL-06`, `BR-BIZ-12`, `BR-BIZ-19`, `BR-DATA-08`, `BR-TECH-04` ⭐ *CASE 2.0*

> 📎 Tài liệu đi kèm: [`CODING_CONVENTION.md`](./CODING_CONVENTION.md) — quy ước viết code và **cách gắn mã truy vết** cho từng dòng code theo ADR này.

---

## 0. Đọc nhanh cho người không chuyên code (1 phút)

Hãy hình dung hệ thống như **một nhà hàng trong resort**:

| Vai trò trong nhà hàng | Thành phần MVC | Trong dự án là gì | Làm gì |
|---|---|---|---|
| 🧾 Thực đơn & bàn ăn khách nhìn thấy | **View** | Frontend React (`05_Development/frontend/src/page`, `components`) | Hiển thị màn hình, nhận thao tác của khách |
| 🧑‍🍳 Người phục vụ nhận order | **Controller** | `backend/.../controller/*Controller.java` | Nhận yêu cầu, kiểm tra giấy tờ (đăng nhập, quyền), chuyển cho bếp |
| 👨‍🍳 Bếp trưởng nấu theo công thức | **Service** (Model – nghiệp vụ) | `backend/.../service/impl/*ServiceImpl.java` | Áp dụng **quy tắc nghiệp vụ (BR)**: chống đặt trùng phòng, chặn check-out khi còn nợ… |
| 📦 Thủ kho | **Repository** (Model – dữ liệu) | `backend/.../repository/*Repository.java` | Lấy / cất dữ liệu vào MySQL |
| 🥩 Nguyên liệu & món ăn | **Entity / DTO** (Model – dữ liệu) | `entity/*.java`, `dto/request`, `dto/response` | Hình dạng dữ liệu |

**Quy tắc vàng:** người phục vụ không được tự nấu, thủ kho không được tự quyết giá.
→ Mỗi quy tắc nghiệp vụ (BR) **chỉ nằm ở đúng 1 tầng**, nên khi thầy/cô hoặc Auditor hỏi *"BR-BIZ-12 được code ở đâu?"*, ta tìm ra ngay bằng một lệnh:

```bash
git grep -n "BR-BIZ-12"
```

---

## Context — Bối cảnh

**Vấn đề cần giải quyết:** Dự án cần một kiến trúc thống nhất để 3–5 thành viên (không phải ai cũng code giỏi) cùng phát triển 5 module (M1 Auth, M2 Room, M3 POS, M4 Tour, M5 Billing — 24 Use Case, 65 Business Rules) mà **vẫn truy vết được** từ yêu cầu → code → test, đúng tinh thần RTM: *BR ↔ UC ↔ TC ↔ Code*.

**Ràng buộc kỹ thuật (đã có sẵn trong repo):**
- Backend: **Spring Boot 4.0.6 + Java 21**, `spring-boot-starter-web` (chính là Spring **MVC**), Spring Data JPA, Spring Security + JWT, MapStruct, Lombok, Swagger (springdoc).
- Frontend: **React 19 + TypeScript + Vite + Tailwind v4**, gọi API qua `axios` (`src/services/http.ts`).
- Database: **MySQL** `hotel_management` (33 bảng), `ddl-auto: none` → schema do file SQL quản lý.
- Code hiện tại **đã chia** thư mục `controller / service / service/impl / repository / entity / dto / mapper / exception / security` → quyết định này **chuẩn hóa** cái nhóm đang làm, không đập đi làm lại.

**Ràng buộc nghiệp vụ & pháp lý:**
- `BR-BIZ-12` chống **double-booking** (cần transaction + khóa bản ghi `SELECT … FOR UPDATE`).
- `BR-BIZ-19` **chặn check-out** khi Folio còn nợ — phải chặn ở **cả UI và API**.
- `BR-DATA-08` máy trạng thái Booking không được "nhảy cóc".
- `BR-LEGAL-01/05/06` (Luật BVDLCN 91/2025/QH15, NĐ 356/2025/NĐ-CP): mã hóa CCCD/Passport, ghi Audit Log, **enforce phân quyền ở tầng API chứ không chỉ UI**.
- `BR-TECH-04` KOT real-time < 3 giây (WebSocket/SSE).

**Ràng buộc con người / môn học:** thời gian 1 học kỳ, nhóm sinh viên, cần kiến trúc **dễ học, dễ chấm, dễ trình bày** trong báo cáo ISP392.

---

## Options Considered — Các lựa chọn đã xem xét

| Option | Mô tả | Pros | Cons |
|--------|-------|------|------|
| **A** | **MVC truyền thống render phía server** (Servlet/JSP hoặc Thymeleaf — "Model 2") | Quen thuộc với sinh viên FPT (PRJ301); 1 project duy nhất | Không khớp frontend React đã có; UI kém tương tác (ReservationBoard, Kitchen Dashboard real-time); View và Controller dính nhau → khó truy vết |
| **B** | **Layered MVC: Spring MVC REST API (Controller → Service → Repository) + React SPA làm View** | **Khớp 100% code hiện tại**; tách vai trò rõ → mỗi BR nằm đúng 1 tầng → truy vết bằng `git grep`; Spring có sẵn `@Transactional`, `@Lock`, `@PreAuthorize` để hiện thực BR-BIZ-12, BR-LEGAL-06; Swagger tự sinh tài liệu API | 2 project (FE/BE) → cần giữ đồng bộ kiểu dữ liệu `types/*.ts` ↔ `dto/*.java`; dễ bị "Service phình to" nếu không có convention |
| **C** | **Clean / Hexagonal Architecture** (Domain – Use case – Adapter – Port) | Tách biệt nghiệp vụ tuyệt đối; test đơn vị rất tốt | Nhiều lớp trừu tượng (port/adapter/mapper 2 chiều) → quá nặng cho nhóm sinh viên 1 kỳ; người không chuyên code khó đọc; phải viết lại cấu trúc hiện có |
| **D** | **Microservices** (mỗi module 1 service riêng) | Scale độc lập từng module | Cần Docker/K8s, API Gateway, phân tán transaction → **không thể** đảm bảo BR-BIZ-19 (Folio gom từ F&B + Tour + Room) đơn giản; quá sức phạm vi môn học |

---

## Decision — Quyết định

**Chúng ta chọn Option B — Layered MVC:**

```
View (React SPA)  ──HTTP/JSON──►  Controller  ──►  Service  ──►  Repository  ──►  MySQL
   ▲  src/page, components          (Spring MVC)     (nghiệp vụ)    (Spring Data JPA)
   └────────────── BaseResponse<T> (JSON) ◄──────────────────────────────┘
```

```mermaid
flowchart LR
    subgraph V["VIEW — Frontend React"]
        P["page/*.tsx<br/>components/*.tsx"] --> S["services/*Service.ts<br/>(gọi API)"]
    end
    subgraph C["CONTROLLER — Spring MVC"]
        CT["*Controller.java<br/>@RestController"]
    end
    subgraph M["MODEL"]
        SV["service/impl/*ServiceImpl.java<br/>⭐ Business Rules"]
        RP["repository/*Repository.java"]
        EN["entity/*.java · dto/*.java · mapper/*.java"]
    end
    DB[("MySQL<br/>hotel_management")]
    S -- "HTTP JSON + JWT" --> CT --> SV --> RP --> DB
    SV -.dùng.-> EN
```

### Trách nhiệm từng tầng (đây là "luật chơi" — bắt buộc)

| Tầng | Thư mục | ĐƯỢC làm | KHÔNG được làm |
|---|---|---|---|
| **View** | `frontend/src/page`, `components` | Hiển thị, validate form sơ bộ (`validations/*.ts` – zod), ẩn/hiện nút theo vai trò | Gọi `axios` trực tiếp (phải qua `services/`); tự tính tiền/giá làm kết quả cuối |
| **View-Service** | `frontend/src/services` | Gọi đúng 1 endpoint, bóc `BaseResponse` | Chứa logic nghiệp vụ |
| **Controller** | `backend/.../controller` | Nhận request, `@Valid` DTO, kiểm tra quyền `@PreAuthorize`, gọi **1** hàm Service, trả `BaseResponse` | Gọi Repository; viết `if` nghiệp vụ; trả Entity ra ngoài |
| **Service** | `backend/.../service` (interface) + `service/impl` | **Toàn bộ BR-BIZ / BR-LEGAL**, `@Transactional`, ném `CommonException` | Đọc `HttpServletRequest`; trả về `ResponseEntity` |
| **Repository** | `backend/.../repository` | Truy vấn DB, khóa bản ghi (`@Lock`) | Chứa quy tắc nghiệp vụ |
| **Model dữ liệu** | `entity`, `dto`, `mapper`, `constant/enums` | Mô tả dữ liệu, ràng buộc cột (BR-DATA) | Chứa logic gọi DB |

---

## Rationale — Lý do

1. **Khớp code đang có → rủi ro thấp nhất.** Repo đã có đủ 10 Controller, 11 Service + Impl, 17 Repository, 33 Entity. Chọn B chỉ là "đặt tên và luật" cho thứ đã tồn tại. Option A/C/D đều buộc viết lại.
2. **Truy vết tốt nhất cho người không chuyên code.** Vì mỗi loại quy tắc có "nhà" cố định (xem bảng dưới), BA/tester chỉ cần biết mã BR là tìm được file:

   | Loại yêu cầu | Luôn nằm ở tầng | Ví dụ |
   |---|---|---|
   | `BR-BIZ-*` (nghiệp vụ) | Service Impl | `DatPhongServiceImpl` — BR-BIZ-12, BR-BIZ-19 |
   | `BR-LEGAL-06` (phân quyền) | Controller (`@PreAuthorize`) + `SecurityConfig` | `DatPhongController` |
   | `BR-LEGAL-01/05` (mã hóa, audit) | Service (+ tiện ích dùng chung) | `HoSoKhach` được mã hóa trước khi `save` |
   | `BR-DATA-*` (toàn vẹn dữ liệu) | Entity + SQL schema | `DatPhong.tongTien` kiểu `BigDecimal` / `DECIMAL(15,2)` |
   | `BR-TECH-*` (kỹ thuật) | `config/`, `security/`, `KotRealtimeService` | BR-TECH-04 WebSocket |
   | Kiểm tra form (UX) | View `validations/*.ts` | `datPhongValidation.ts` |

3. **Spring MVC có sẵn công cụ hiện thực các BR "khó":** `@Transactional` + `@Lock(PESSIMISTIC_WRITE)` cho BR-BIZ-12; `@PreAuthorize("hasRole('RECEPTIONIST')")` cho BR-LEGAL-06; `GlobalExceptionHandler` trả lỗi thống nhất.
4. **React làm View** cho phép màn hình tương tác cao (ReservationBoard, KitchenDashboard real-time) mà Option A không làm tốt.
5. **Dễ chấm & dễ trình bày:** sequence diagram trong PHASE-3_TDS §6 (Client → Controller → Service → Repository → DB) **trùng khớp 1-1** với kiến trúc này.

### Ví dụ truy vết đầy đủ — UC07 "Đặt phòng" (đọc từ trên xuống)

> Đây là **"sợi chỉ vàng"**: một yêu cầu đi qua 5 file, file nào cũng mang cùng mã `UC07` và mã BR liên quan. Code dưới đây là **bản minh họa rút gọn** theo cấu trúc thật của repo; khi sửa code thật, chỉ cần thêm các dòng chú thích `[TRACE]`, `[BR-…]` y hệt.

**① VIEW — màn hình gọi service** (`frontend/src/services/datPhongService.ts` — hàm đã có thật)

```ts
/**
 * [TRACE] UC07 — Đặt phòng & thanh toán tiền cọc
 * [LAYER] View-Service  |  [ADR] ADR-001
 * [API]   POST /api/dat-phong  →  DatPhongController.taoDatPhong()
 */
async taoDatPhong(data: DatPhongCreateRequest): Promise<DatPhongResponse> {
  const res = await http.post<DatPhongResponse>("/dat-phong", data);
  return res.data;
},
```

**② CONTROLLER — người phục vụ** (`backend/.../controller/DatPhongController.java`)

```java
/**
 * [TRACE] UC07 — Đặt phòng & thanh toán tiền cọc
 * [LAYER] Controller  |  [ADR] ADR-001
 * [RULE]  BR-LEGAL-06 (chỉ khách đã đăng nhập được đặt)
 * [TEST]  TC-UC07-01
 * Việc của hàm: nhận form đặt phòng → kiểm tra hợp lệ → chuyển cho Service. KHÔNG tự xử lý nghiệp vụ.
 */
@PostMapping
@PreAuthorize("hasRole('CUSTOMER')")                                   // [BR-LEGAL-06] chặn ở tầng API
public BaseResponse<DatPhongResponse> taoDatPhong(
        @Valid @RequestBody DatPhongCreateRequest request,              // BƯỚC 1: kiểm tra dữ liệu form
        @AuthenticationPrincipal CustomUserDetails currentUser) {       // BƯỚC 2: lấy người dùng từ JWT, KHÔNG lấy từ body
    DatPhongResponse result = datPhongService.taoDatPhong(request, currentUser.getId()); // BƯỚC 3: giao cho Service
    return BaseResponse.success(result);                                // BƯỚC 4: trả kết quả chuẩn
}
```

**③ SERVICE — bếp trưởng, nơi chứa quy tắc** (`backend/.../service/impl/DatPhongServiceImpl.java`)

```java
/**
 * [TRACE] UC07 — Đặt phòng
 * [LAYER] Service  |  [ADR] ADR-001
 * [RULE]  BR-BIZ-11, BR-BIZ-12, BR-BIZ-14, BR-DATA-02, BR-DATA-08
 * [TEST]  TC-UC07-01, TC-UC07-03, TC-UC07-06, TC-UC07-08
 */
@Override
@Transactional                                                          // [BR-BIZ-12] cả hàm là 1 giao dịch: lỗi → hoàn tác toàn bộ
public DatPhongResponse taoDatPhong(DatPhongCreateRequest req, String nguoiDungId) {

    // [BR-BIZ-11] BƯỚC 1: ngày nhận phòng ≥ hôm nay, ngày trả > ngày nhận
    kiemTraNgayHopLe(req.getNgayNhan(), req.getNgayTra());

    // [BR-BIZ-12] BƯỚC 2: KHÓA tồn kho phòng rồi mới đếm → 2 khách không thể giành cùng 1 phòng
    long soPhongTrong = tonKhoPhongRepository.demPhongTrongCoKhoa(
            req.getHangPhongId(), req.getNgayNhan(), req.getNgayTra());
    if (soPhongTrong < req.getSoLuongPhong()) {
        throw new CommonException(ErrorCode.ROOM_NOT_AVAILABLE);        // → TC-UC07-01 kiểm tra lỗi này
    }

    // [BR-BIZ-14][BR-DATA-02] BƯỚC 3: tính tiền cọc bằng BigDecimal (không dùng double)
    BigDecimal tongTien = tinhTongTien(req);
    BigDecimal tienCoc  = tongTien.multiply(cauHinh.getTyLeCoc());       // tỷ lệ cọc lấy từ cấu hình, không viết cứng

    // [BR-DATA-08] BƯỚC 4: đơn mới luôn bắt đầu ở PENDING_PAYMENT
    DatPhong datPhong = datPhongMapper.toEntity(req);
    datPhong.setTrangThai(BookingStatus.PENDING_PAYMENT);
    datPhong.setTongTien(tongTien);
    datPhong.setTienCoc(tienCoc);

    // BƯỚC 5: lưu và trả về DTO (không trả Entity)
    return datPhongMapper.toResponse(datPhongRepository.save(datPhong));
}
```

**④ REPOSITORY — thủ kho** (`backend/.../repository/TonKhoPhongRepository.java`)

```java
/**
 * [TRACE] UC07  |  [LAYER] Repository  |  [ADR] ADR-001
 * [RULE]  BR-BIZ-12 — SELECT ... FOR UPDATE để chống double-booking
 */
@Lock(LockModeType.PESSIMISTIC_WRITE)                                   // [BR-BIZ-12] khóa các dòng đang đọc
@Query("SELECT COALESCE(MIN(t.soPhongTrong), 0) FROM TonKhoPhong t " +
       "WHERE t.hangPhong.id = :hangPhongId AND t.ngay >= :tu AND t.ngay < :den")
long demPhongTrongCoKhoa(String hangPhongId, LocalDate tu, LocalDate den);
```

**⑤ MODEL dữ liệu** (`backend/.../entity/DatPhong.java`)

```java
/** [TRACE] UC07  |  [LAYER] Entity  |  [RULE] BR-DATA-02, BR-DATA-05, BR-DATA-08 */
@Column(name = "tong_tien", precision = 15, scale = 2, nullable = false)  // [BR-DATA-02] DECIMAL(15,2)
private BigDecimal tongTien;

@Enumerated(EnumType.STRING)
@Column(name = "trang_thai", nullable = false)                            // [BR-DATA-08] chỉ nhận giá trị trong BookingStatus
private BookingStatus trangThai;
```

**Kết quả truy vết** — chạy `git grep -n "UC07"` sẽ thấy đủ 5 file trên. Bảng tóm tắt đưa vào RTM:

| Requirement | Tầng | Thành phần Code | Test |
|---|---|---|---|
| UC07 | View | `datPhongService.taoDatPhong()` · `components/booking/BookingForm.tsx` | E2E |
| BR-LEGAL-06 | Controller | `DatPhongController.taoDatPhong()` `@PreAuthorize` | TC-UC07-01 |
| BR-BIZ-11 | Service | `DatPhongServiceImpl.kiemTraNgayHopLe()` | TC-UC07-* |
| BR-BIZ-12 | Service + Repository | `@Transactional` + `TonKhoPhongRepository.demPhongTrongCoKhoa()` `@Lock` | TC-UC07-01 |
| BR-BIZ-14 | Service | `DatPhongServiceImpl.taoDatPhong()` BƯỚC 3 | TC-UC07-03 |
| BR-DATA-02 | Entity | `DatPhong.tongTien` `BigDecimal` | TC-UC07-06 |
| BR-DATA-08 | Service + Enum | `BookingStatus`, BƯỚC 4 | TC-UC07-08 |

---

## Consequences — Hệ quả

**Positive:**
- Mỗi BR có "địa chỉ nhà" cố định → BA, tester, giảng viên tra được code bằng mã BR/UC mà không cần đọc hiểu Java.
- Chuẩn hóa được cách làm cho cả 3 nhánh `tai/feature`, `khoi/feature`, `trang/feature` → giảm conflict khi merge.
- Service test được độc lập (mock Repository) → viết TC theo PHASE-4_Test-Spec dễ dàng.
- Sequence diagram, Class diagram trong PHASE-3_TDS vẽ theo đúng 4 tầng, không phải "bịa" kiến trúc.

**Negative (trade-offs accepted):**
- Phải duy trì **2 bộ kiểu dữ liệu** (`frontend/src/types/*.ts` ↔ `backend/dto/*.java`). *Giảm thiểu:* đặt tên giống hệt nhau, đối chiếu qua Swagger `/swagger-ui.html`.
- `BaseServiceImpl` (~19 KB) và các `*ServiceImpl` lớn (`DatPhongServiceImpl` ~21 KB) có nguy cơ phình to. *Giảm thiểu:* tách hàm theo BR (mỗi BR ≥ 1 hàm private có tên rõ), giới hạn trong CODING_CONVENTION §5.
- Kiến trúc không "đẹp" bằng Clean Architecture — chấp nhận vì phù hợp phạm vi môn học.

**Risks:**
- **Logic nghiệp vụ lọt vào Controller hoặc React** (ví dụ tính tiền cọc ở FE rồi gửi lên). → Review PR theo checklist CODING_CONVENTION §9; Service luôn **tính lại** mọi con số.
- **Chỉ chặn ở UI mà quên chặn ở API** (vi phạm BR-LEGAL-06, BR-BIZ-19). → Mỗi nút bị ẩn trên UI phải có `@PreAuthorize` / kiểm tra tương ứng ở backend.
- **Số liệu BR chưa thống nhất giữa tài liệu:** `Business_Rules.md` ghi BR-BIZ-13 = 10 phút, BR-BIZ-14 = 30%; `Requirements_Traceability_Matrix.md` ghi 15 phút, 50%. → BA chốt lại; code **không viết cứng** các số này mà đọc từ cấu hình.
- **Bí mật lộ trong cấu hình:** `application.yml` đang có mật khẩu DB và JWT secret mặc định, `cors.allowed-origins: "*"`. → Chuyển sang biến môi trường (CODING_CONVENTION §7).

**Compliance Impact:** ⭐ *CASE 2.0*
- **Luật BVDLCN 91/2025/QH15 & NĐ 356/2025/NĐ-CP:** kiến trúc phân tầng cho phép đặt **một điểm duy nhất** mã hóa CCCD/Passport (`BR-LEGAL-01`) và ghi Audit Log (`BR-LEGAL-05`) tại tầng Service trước khi Repository lưu — không tầng nào khác được ghi PII trực tiếp.
- **Least Privilege (`BR-LEGAL-06`):** bắt buộc enforce ở Controller/SecurityConfig; UI chỉ là lớp phụ.
- **Luật Cư trú 2020 (`BR-LEGAL-11..15`):** dữ liệu khai báo tạm trú đi qua `KhaiBaoLuuTru` Entity → Service → Repository, có thể xuất báo cáo từ tầng Service.
- **Truyền tải (`BR-LEGAL-07`):** View chỉ gọi API qua `VITE_API_BASE_URL` dạng `https://` khi deploy.

**Decisions unlocked (ADR tiếp theo có thể viết):**
- ADR-002: Chiến lược chống double-booking — Pessimistic Lock vs Optimistic Lock (`BR-BIZ-12`).
- ADR-003: Mã hóa PII AES-256-GCM & quản lý khóa (`BR-LEGAL-01`).
- ADR-004: Kênh real-time KOT — WebSocket (STOMP) vs SSE (`BR-TECH-04`).
- ADR-005: Chuẩn phản hồi lỗi API — HTTP status thật vs `HTTP 200 + BaseResponse.code`.
- ADR-006: Lưu JWT ở `localStorage` vs HttpOnly Cookie (`BR-BIZ-03`).

---

## §AI Prompt Constraint ⭐ CASE 2.0 — BẮT BUỘC

> **Đóng góp cốt lõi của CASE 2.0.** Đoạn text dưới đây sẽ được **inject trực tiếp** vào AI prompt khi implement tại Phase 5.
> Mỗi constraint phải **specific** và **actionable** — không generic.
> ADR thiếu section này = ADR chưa hoàn chỉnh theo CASE 2.0.

```
Theo ADR-001 (Layered MVC) và 00_Policy/CODING_CONVENTION.md:
1. PHẢI đặt mọi quy tắc nghiệp vụ BR-BIZ-* và BR-LEGAL-01/05 trong lớp
   com.dev.backend.service.impl.*ServiceImpl, có @Transactional khi ghi DB;
   mỗi BR là một hàm private tên tiếng Việt không dấu, camelCase (vd: kiemTraConNo()).
2. KHÔNG được gọi *Repository từ *Controller; KHÔNG trả Entity ra khỏi Service
   (luôn trả DTO trong com.dev.backend.dto.response qua MapStruct *Mapper);
   KHÔNG gọi axios trực tiếp trong page/components React — chỉ qua src/services/*Service.ts.
3. Controller dùng @RestController + @RequestMapping("/api/<kebab-case>"), nhận
   @Valid @RequestBody *Request, trả BaseResponse<T>; lỗi nghiệp vụ ném CommonException
   để GlobalExceptionHandler xử lý; chống double-booking bằng @Lock(PESSIMISTIC_WRITE)
   trong Repository (BR-BIZ-12).
4. Danh tính người dùng lấy từ @AuthenticationPrincipal CustomUserDetails (JWT qua
   JwtAuthenticationFilter), KHÔNG lấy userId từ request body/query; phân quyền bằng
   @PreAuthorize ở Controller (BR-LEGAL-06) — ẩn nút ở UI không thay thế được.
5. Mọi class/hàm public mới PHẢI có khối chú thích truy vết:
   [TRACE] UCxx — tên | [LAYER] View/Controller/Service/Repository/Entity |
   [ADR] ADR-001 | [RULE] BR-... | [TEST] TC-UCxx-yy ; và mỗi dòng hiện thực BR
   có chú thích cùng dòng // [BR-XXX-NN] mô tả tiếng Việt.
```

---
*Template version 2.0 — PrivacyOps Architecture Team — Tích hợp CASE 2.0*
*Section đánh dấu ⭐ là bổ sung mới từ CASE 2.0 methodology.*
