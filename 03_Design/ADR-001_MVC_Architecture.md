# ADR-001 — Lựa chọn kiến trúc MVC phân tách (REST API Spring Boot + React View)

**Status:** `Proposed` *(chuyển sang `Accepted` sau khi cả nhóm G2 review và đồng ý)*
**Date:** 2026-09-30
**Deciders:** [Tech Lead nhóm G2], [BA nhóm G2], [Thành viên Backend], [Thành viên Frontend] *(điền tên cụ thể)*
**Context tags:** #architecture #mvc #traceability #layering #pii #consent
**US References:** `UC01`–`UC24` ⭐ *CASE 2.0* *(dự án dùng mã Use Case `UCxx` thay cho User Story, xem [RTM](../02_Requirements/Requirements_Traceability_Matrix.md))*
**BR References:** `BR-LEGAL-01`, `BR-LEGAL-05`, `BR-LEGAL-06`, `BR-LEGAL-11`, `BR-BIZ-12`, `BR-BIZ-19`, `BR-TECH-08` ⭐ *CASE 2.0*

---

## Đọc nhanh cho người không chuyên code

> **MVC là gì?** Là cách chia phần mềm thành 3 "phòng ban", mỗi phòng làm đúng một việc:
>
> | Phòng ban           | Tên kỹ thuật                   | Ví von trong resort                                                                                     | Ở đâu trong dự án                                             |
> | -------------------- | --------------------------------- | -------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------ |
> | **Model**      | Mô hình dữ liệu + nghiệp vụ | **Phòng kế toán & kho hồ sơ**: giữ sổ sách, áp dụng quy định                           | `05_Development/backend/.../service`, `repository`, `entity` |
> | **View**       | Giao diện                        | **Quầy lễ tân / sảnh**: nơi khách nhìn thấy và thao tác                                  | `05_Development/frontend/src/page`, `components`               |
> | **Controller** | Bộ điều phối                  | **Nhân viên điều phối**: nhận yêu cầu từ quầy, chuyển đúng phòng ban, trả kết quả | `05_Development/backend/.../controller`                          |
>
> **Vì sao quan trọng với việc truy vết?** Mỗi quy tắc nghiệp vụ (BR) chỉ được đặt ở **một phòng ban duy nhất** (tầng Service). Khi giảng viên hoặc kiểm toán hỏi *"Quy tắc BR-BIZ-19 nằm ở đâu trong code?"*, ta chỉ cần tìm mã `BR-BIZ-19` là ra đúng chỗ. Cách gắn mã được quy định trong [Coding_Convention.md](Coding_Convention.md).

---

## Context — Bối cảnh

**Vấn đề cần giải quyết:** Hệ thống PhucNguyen Resort & Tour Hub gồm 5 module (Auth, Room, POS, Tour, Billing), 24 Use Case và 65 Business Rule. Nhóm cần một kiến trúc giúp:

1. **Nhiều người code song song** mà không giẫm chân nhau (Backend và Frontend tách biệt).
2. **Truy vết được** từ quy định pháp lý → Use Case → dòng code → Test Case, vì RTM là tài liệu bắt buộc của môn học.
3. **Bảo vệ dữ liệu cá nhân nhạy cảm** (CCCD, Passport) theo NĐ 356/2025, Luật Cư trú 2020.
4. **Dễ đọc cho thành viên không chuyên code** (BA, Tester) khi review.

**Ràng buộc kỹ thuật đã có:**

| Ràng buộc                                                                                                                     | Nguồn                                                      |
| ------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------- |
| Backend Java 21, Spring Boot 4.0.6, Spring Security JWT, JPA, MySQL 8                                                           | [project-context.md](../.agents/rule/project-context.md) §3 |
| Frontend React 19 + TypeScript + Vite, gọi API qua axios                                                                       | [project-context.md](../.agents/rule/project-context.md) §3 |
| Schema DB quản lý thủ công,`ddl-auto: none`, 33 bảng tên tiếng Việt không dấu                                       | [project-context.md](../.agents/rule/project-context.md) §3 |
| Code hiện tại**đã có** các tầng `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `mapper/` | `05_Development/backend/src/main/java/com/dev/backend/`   |

**Ràng buộc pháp lý:**

| Quy tắc        | Yêu cầu tác động tới kiến trúc                                                                                   |
| --------------- | ------------------------------------------------------------------------------------------------------------------------ |
| `BR-LEGAL-01` | CCCD/Passport phải mã hóa AES-256-GCM trước khi lưu DB → cần **một chỗ duy nhất** xử lý mã hóa     |
| `BR-LEGAL-05` | Mọi thao tác trên dữ liệu nhạy cảm phải ghi Audit Log → cần tầng trung gian bắt buộc mọi truy cập đi qua |
| `BR-LEGAL-06` | Chặn quyền xem CCCD ở**tầng API, không chỉ UI** → phân quyền phải nằm ở backend                        |
| `BR-BIZ-19`   | Chặn Check-out khi còn nợ, validate ở**cả UI và API** → logic gốc ở backend, UI chỉ hiển thị           |

---

## Options Considered — Các lựa chọn đã xem xét

| Option                                                         | Mô tả                                                                                                                                                                                 | Pros                                                                                                                                              | Cons                                                                                                   |
| -------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ |
| **A. MVC truyền thống (Server-side rendering)**        | Spring MVC + Thymeleaf/JSP. Server trả về trang HTML hoàn chỉnh.                                                                                                                    | Đơn giản, một project duy nhất; quen thuộc với sinh viên Java                                                                             | Frontend React đã xây dựng sẵn sẽ phải bỏ; UI kém mượt; khó tách người làm FE/BE       |
| **B. MVC phân tách: REST API + SPA** *(Layered MVC)* | Backend Spring Boot đóng vai**Controller + Model** (chia tầng Controller → Service → Repository → Entity). Frontend React đóng vai **View**, giao tiếp bằng JSON. | Khớp 100% với code hiện có; FE/BE code song song; logic nghiệp vụ và phân quyền tập trung ở backend; dễ gắn mã truy vết theo tầng | Phải định nghĩa hợp đồng API (DTO) rõ ràng; cần đồng bộ type FE ↔ BE bằng tay           |
| **C. Không chia tầng (Transaction Script)**            | Controller gọi thẳng Repository, viết logic ngay trong Controller.                                                                                                                   | Viết nhanh lúc đầu                                                                                                                            | Logic rải rác nhiều nơi → không truy vết được BR; dễ quên kiểm tra quyền; khó test      |
| **D. Clean / Hexagonal Architecture**                    | Tách Domain thuần, Port/Adapter, Use Case Interactor.                                                                                                                                 | Rất dễ test, độc lập framework                                                                                                               | Quá phức tạp cho đồ án một học kỳ; nhóm chưa quen; phải viết lại toàn bộ code đã có |

---

## Decision — Quyết định

**Chúng ta chọn Option B — MVC phân tách: Backend REST API chia tầng + Frontend React làm View.**

Ánh xạ cụ thể MVC vào dự án:

```
┌──────────────────────── VIEW (React 19) ────────────────────────┐
│ page/  →  components/  →  services/*.ts  →  http.ts (axios)    │
│ Chỉ hiển thị + kiểm tra định dạng input. KHÔNG chứa quy tắc BR. │
└───────────────────────────────┬─────────────────────────────────┘
                                │ JSON qua HTTPS  (/api/...)
┌───────────────────────────────▼─────────────────────────────────┐
│ CONTROLLER  controller/*Controller.java                         │
│ Nhận request, @Valid DTO, @PreAuthorize phân quyền, gọi Service │
├─────────────────────────────────────────────────────────────────┤
│ MODEL                                                           │
│  ├─ service/ + service/impl/   ← NƠI DUY NHẤT chứa BR-xxx       │
│  ├─ repository/                ← truy vấn DB                    │
│  ├─ entity/                    ← ánh xạ 33 bảng MySQL           │
│  ├─ dto/request, dto/response  ← hợp đồng dữ liệu với View      │
│  └─ mapper/ (MapStruct)        ← Entity ↔ DTO                   │
└─────────────────────────────────────────────────────────────────┘
```

Kèm theo quyết định: **mọi code mới phải gắn mã truy vết** (`UCxx`, `BR-xxx`, `TC-xxx`, `ADR-001`) theo [Coding_Convention.md](Coding_Convention.md).

---

## Rationale — Lý do

1. **Khớp với thực tế.** Code hiện tại đã theo đúng Option B. Ví dụ `DatPhongController` → `DatPhongService` → `DatPhongRepository`. Chọn A hoặc D đồng nghĩa với viết lại, không khả thi trong 1 học kỳ.
2. **Truy vết theo tầng rõ ràng.** Mỗi loại mã yêu cầu có một "địa chỉ nhà" cố định:
   | Loại yêu cầu                         | Tầng chịu trách nhiệm            | Vị trí phải đặt code (file thật)                                                        | Đã hiện thực?                 |
   | --------------------------------------- | ------------------------------------ | --------------------------------------------------------------------------------------------- | --------------------------------- |
   | Use Case`UCxx` (luồng người dùng) | Controller (endpoint) + View (page)  | `UC09` → `DatPhongController`, `POST /api/dat-phong/admin/{id}/check-in`               | ✅ Có endpoint                   |
   | Business Rule`BR-BIZ-xx`              | Service                              | `BR-BIZ-19` → `DatPhongServiceImpl.checkOutLuuTru()`                                     | ❌ Chưa, xem R7                  |
   | Pháp lý`BR-LEGAL-xx`                | Service + Security config            | `BR-LEGAL-11` → `DatPhongServiceImpl.checkInLuuTru()`                                    | 🟡 Một phần, xem R2             |
   | Dữ liệu`BR-DATA-xx`                 | Entity + file SQL                    | `BR-DATA-02` → field `BigDecimal` trong `entity/HoaDon.java` ↔ cột `DECIMAL(15,2)` | ✅ Có dùng`BigDecimal`        |
   | Kỹ thuật`BR-TECH-xx`                | Config / Filter / Service tích hợp | `BR-TECH-05` → `WeatherService`                                                          | ❌ Chưa thấy cấu hình timeout |
3. **An toàn dữ liệu nhạy cảm.** Vì View không bao giờ truy cập DB trực tiếp, mọi dữ liệu CCCD bắt buộc đi qua Service. Đây là điểm duy nhất cần đặt mã hóa (`BR-LEGAL-01`), che số (`BR-LEGAL-06`) và ghi Audit Log (`BR-LEGAL-05`).
4. **Chia việc song song.** Người làm FE chỉ cần biết hợp đồng DTO và Swagger (`/swagger-ui.html`), không cần đọc code Java.
5. **Đơn giản vừa đủ.** So với Option D, MVC chia tầng dễ hiểu cho cả thành viên không chuyên code, đúng nguyên tắc "tránh over-engineering".

---

## Consequences — Hệ quả

**Positive:**

- Tìm code theo mã BR/UC chỉ bằng một lần tìm kiếm toàn project (xem Coding Convention §3.4).
- Phân quyền và quy tắc nghiệp vụ tập trung ở backend, UI có bị bypass thì API vẫn chặn.
- Có thể thay đổi giao diện mà không đụng tới logic nghiệp vụ và ngược lại.
- Có Swagger làm tài liệu API sống cho Tester và BA.

**Negative (trade-offs accepted):**

- Mỗi tính năng phải viết nhiều file hơn (Controller, Service, DTO, Mapper, service FE, type FE). Nhóm chấp nhận để đổi lấy tính truy vết.
- Type TypeScript ở FE phải cập nhật thủ công khi DTO backend đổi. Giảm thiểu: quy định trong Coding Convention §6.3.
- Kiểm tra dữ liệu có thể bị lặp 2 lần (FE bằng `zod`, BE bằng `@Valid`). Chấp nhận vì FE kiểm tra là để trải nghiệm, BE kiểm tra mới là chốt chặn thật.

**Risks:** *(phát hiện khi đối chiếu code thật ngày 2026-09-30, cần tạo task xử lý)*

| #  | Rủi ro                                                                                                                          | Bằng chứng trong code                                                                                    | Mức độ                                              | Hướng xử lý                                                  |
| -- | -------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------- | ------------------------------------------------------ | ---------------------------------------------------------------- |
| R1 | CCCD của khách khai báo lưu trú**chưa được mã hóa**, chỉ chuyển sang byte thô rồi lưu                      | `DatPhongServiceImpl.checkInLuuTru()`, trường `idNumberEncrypted` gán bằng `getBytes(UTF_8)`     | 🔴 Critical, vi phạm`BR-LEGAL-01`                   | Tạo service mã hóa AES-256-GCM dùng chung, cần ADR-002      |
| R2 | Check-in vẫn thành công khi danh sách khai báo khách rỗng                                                                 | `checkInLuuTru()` chỉ lưu khi `danhSachKhach != null`                                                | 🔴 Critical, vi phạm`BR-LEGAL-11`                   | Thêm kiểm tra bắt buộc ở Service                            |
| R3 | `CommonException` chỉ có constructor theo message, luôn trả HTTP 400. Lỗi "không tìm thấy" đang trả 400 thay vì 404 | `exception/customize/CommonException.java`                                                               | 🟠 High                                                | Bổ sung constructor`(HttpStatus, String)`                     |
| R4 | Controller đặt phòng trả DTO trực tiếp, không bọc`BaseResponse` như quy tắc cũ yêu cầu                            | `DatPhongController` trả `ResponseEntity<DatPhongResponse>`                                           | 🟡 Medium                                              | Nhóm chốt một chuẩn, xem Coding Convention §5.3             |
| R5 | `TourMapper` đặt sai tầng, nằm trong `service/impl/` thay vì `mapper/`                                                | `service/impl/TourMapper.java`                                                                           | 🟢 Low                                                 | Di chuyển khi refactor module Tour                              |
| R6 | Tài liệu kiến trúc ghi package`vn.phucnguyen.hotel` nhưng code thật là `com.dev.backend`                              | [01_Technical_Architecture.md](../04_Implement/01_Technical_Architecture.md) §2                            | 🟢 Low                                                 | Cập nhật tài liệu                                            |
| R7 | Check-out**không kiểm tra công nợ Folio**, khách còn nợ F&B/Tour vẫn check-out được                             | `DatPhongServiceImpl.checkOutLuuTru()` chỉ kiểm tra trạng thái `CHECKED_IN`                        | 🔴 Critical, vi phạm`BR-BIZ-19`                     | Thêm bước tính tổng nợ trước khi đổi trạng thái      |
| R8 | Endpoint khách tự check-out không kiểm tra người gọi có phải chủ đơn                                                 | `DatPhongController.checkOutGuest()` không có `@PreAuthorize`, Service không so sánh người đặt | 🔴 Critical, vi phạm`BR-LEGAL-06` (least privilege) | Truyền`Authentication` xuống Service và so khớp chủ đơn |

**Compliance Impact:** ⭐ *CASE 2.0*

- **NĐ 356/2025 (Bảo vệ dữ liệu cá nhân):** Tầng Service là điểm kiểm soát duy nhất cho dữ liệu nhạy cảm. Điều này giúp đáp ứng mã hóa (`BR-LEGAL-01`), đồng ý tường minh (`BR-LEGAL-02`), quyền xóa và ẩn danh (`BR-LEGAL-03`, `BR-LEGAL-04`), audit log (`BR-LEGAL-05`). Hiện **chưa đạt** `BR-LEGAL-01` do rủi ro R1.
- **Luật Cư trú 2020:** Thu thập khai báo tạm trú tại Check-in nằm ở `DatPhongServiceImpl`. Hiện **chưa chặn đủ** do rủi ro R2.
- **Quy tắc nghiệp vụ trọng yếu:** `BR-BIZ-19` (chặn check-out khi còn nợ) **chưa được hiện thực** do rủi ro R7, gây nguy cơ thất thoát doanh thu.
- **Luật Du lịch 2017:** Logic Tour và Manifest nằm ở `TourService`, `AdminTourService`, không ảnh hưởng tiêu cực.
- **Luật Kế toán:** Dữ liệu tiền tệ đi qua Entity với kiểu `BigDecimal` ↔ `DECIMAL(15,2)` (`BR-DATA-02`).

**Decisions unlocked (ADR tiếp theo có thể viết):**

- ADR-002: Chiến lược mã hóa trường nhạy cảm (AES-256-GCM, quản lý khóa qua biến môi trường).
- ADR-003: Chuẩn response API thống nhất (`BaseResponse` bắt buộc hay trả DTO trực tiếp).
- ADR-004: Cơ chế Audit Log (AOP annotation hay gọi tường minh trong Service).
- ADR-005: Chống Double-Booking bằng khóa bi quan `SELECT FOR UPDATE` (`BR-BIZ-12`).

---

## §AI Prompt Constraint ⭐ CASE 2.0 — BẮT BUỘC

> **Đóng góp cốt lõi của CASE 2.0.** Đoạn text dưới đây sẽ được **inject trực tiếp** vào AI prompt khi implement tại Phase 5.
> Mỗi constraint phải **specific** và **actionable** — không generic.
> ADR thiếu section này = ADR chưa hoàn chỉnh theo CASE 2.0.

```
Theo ADR-001 (MVC phân tách REST API + React View):
1. PHẢI đặt mọi quy tắc nghiệp vụ BR-BIZ-xx, BR-LEGAL-xx trong tầng Service
   (05_Development/backend/src/main/java/com/dev/backend/service/impl/*ServiceImpl.java).
   Controller chỉ được: nhận DTO có @Valid, kiểm tra quyền bằng @PreAuthorize, gọi đúng 1 method Service, trả ResponseEntity.
2. KHÔNG được gọi Repository từ Controller, KHÔNG trả Entity ra API, KHÔNG đặt quy tắc BR trong React component.
   Frontend chỉ kiểm tra định dạng input bằng zod và hiển thị lỗi từ backend.
3. PHẢI dùng MapStruct (@Mapper(componentModel = "spring")) trong thư mục mapper/ để chuyển Entity ↔ DTO.
   PHẢI throw CommonException để báo lỗi nghiệp vụ, để GlobalExceptionHandler xử lý tập trung.
4. Danh tính người dùng PHẢI lấy từ Authentication (Spring Security, JWT qua JwtAuthenticationFilter),
   KHÔNG lấy userId từ request body. Endpoint mới mặc định yêu cầu đăng nhập trong SecurityConfig.
5. PHẢI gắn mã truy vết theo Coding_Convention.md §3: mỗi method Service public có Javadoc
   dòng "@trace UCxx | BR-xxx | TC-xxx", mỗi dòng code hiện thực một BR có comment "// [BR-xxx] lý do".
   Frontend: mỗi page có comment đầu file "@trace UCxx".
6. Dữ liệu CCCD/Passport PHẢI đi qua Service để mã hóa (BR-LEGAL-01) và che số khi trả về (BR-LEGAL-06).
   KHÔNG log giá trị CCCD, password, token ra console hay file log.
```

---

*Template version 2.0 — PrivacyOps Architecture Team — Tích hợp CASE 2.0*
*Section đánh dấu ⭐ là bổ sung mới từ CASE 2.0 methodology.*
