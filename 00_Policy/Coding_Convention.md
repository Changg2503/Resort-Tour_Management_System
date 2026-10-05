# CODING CONVENTION — PhucNguyen Resort & Tour Hub (ISP392 · IS2005 EIS G2)

| Field | Value |
|-------|-------|
| **Document ID** | `PNR-ALL-CONV-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `In Review` |
| **Based on** | [`ADR-001_MVC-Architecture.md`](./ADR-001_MVC-Architecture.md) · [`PHASE-3_TDS.md`](./PHASE-3_TDS.md) · `02_Requirements/Requirements_Traceability_Matrix.md` |
| **Áp dụng cho** | `05_Development/backend` (Spring Boot 4 · Java 21) · `05_Development/frontend` (React 19 · TypeScript) · `05_Development/database` (MySQL) |

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | Nhóm G2 | Tạo tài liệu lần đầu, dựa trên cấu trúc code hiện có của repo |

---

## MỤC LỤC

1. [Nguyên tắc cốt lõi — "Không truy vết được = chưa xong"](#1-nguyên-tắc-cốt-lõi)
2. [Chuẩn code truy vết (Traceable Code)](#2-chuẩn-code-truy-vết-traceable-code) ⭐ quan trọng nhất
3. [Cấu trúc thư mục theo MVC](#3-cấu-trúc-thư-mục-theo-mvc)
4. [Quy tắc đặt tên](#4-quy-tắc-đặt-tên)
5. [Quy tắc riêng từng tầng (Backend)](#5-quy-tắc-riêng-từng-tầng-backend)
6. [Quy tắc Frontend (View)](#6-quy-tắc-frontend-view)
7. [Database, cấu hình & bảo mật](#7-database-cấu-hình--bảo-mật)
8. [Git: nhánh, commit, merge request](#8-git-nhánh-commit-merge-request)
9. [Checklist review trước khi merge](#9-checklist-review-trước-khi-merge)
10. [Hướng dẫn truy vết cho người không chuyên code](#10-hướng-dẫn-truy-vết-cho-người-không-chuyên-code)

---

## 1. Nguyên tắc cốt lõi

| # | Nguyên tắc | Nghĩa là |
|---|---|---|
| P1 | **Không viết code nếu không biết code đó phục vụ UC/BR nào** | Mọi hàm public đều ghi mã UC/BR (PHASE-3_TDS §2) |
| P2 | **Một quy tắc — một nơi** | Mỗi BR chỉ được hiện thực ở đúng 1 tầng theo ADR-001 (tránh 2 chỗ tính tiền khác nhau) |
| P3 | **Đọc được bằng tiếng Việt** | Chú thích viết tiếng Việt có dấu, theo kiểu "BƯỚC 1, BƯỚC 2…" để người không code cũng hiểu luồng |
| P4 | **Backend là nguồn sự thật** | UI được ẩn nút, kiểm form — nhưng backend **luôn** kiểm tra lại (BR-LEGAL-06, BR-BIZ-19) |
| P5 | **Không dữ liệu thật trong code/test** | Dữ liệu test là `SYNTHETIC` (PHASE-3_TDS §13); không commit mật khẩu, token, CCCD thật |

---

## 2. Chuẩn code truy vết (Traceable Code)

> **Mục tiêu:** một người **không đọc được Java/TypeScript** vẫn trả lời được 3 câu hỏi:
> 1. *Quy tắc BR-xxx được code ở đâu?* 2. *Đoạn code này làm để đáp ứng yêu cầu nào?* 3. *Test nào chứng minh nó đúng?*

### 2.1. Bộ nhãn truy vết (Trace Tags)

| Nhãn | Bắt buộc | Giá trị | Nguồn tra cứu |
|---|:---:|---|---|
| `[TRACE]` | ✅ | `UCxx — Tên use case` | RTM §1.1 (UC01–UC24) |
| `[LAYER]` | ✅ | `View` · `View-Service` · `Controller` · `Service` · `Repository` · `Entity` · `DTO` · `Mapper` · `Config` | ADR-001 |
| `[ADR]` | ✅ | `ADR-001` (+ ADR khác nếu liên quan) | `00_Policy/ADR-*.md` |
| `[RULE]` | ✅ nếu có BR | `BR-BIZ-12, BR-DATA-08` | `02_Requirements/Context/Business_Rules.md` |
| `[TEST]` | ✅ nếu có BR | `TC-UC07-01` | RTM (cột Test Case) |
| `[API]` | View-Service, Controller | `POST /api/dat-phong` | Swagger `/swagger-ui.html` |
| `[TODO-TRACE]` | khi chưa rõ | Ghi lý do | Phải xử lý trước khi merge vào `main` |

### 2.2. Ba cấp chú thích

**Cấp 1 — Đầu class/file:** cho biết file thuộc module nào.

```java
/**
 * [TRACE]  M2 Room — UC06, UC07, UC08, UC09
 * [LAYER]  Service
 * [ADR]    ADR-001
 * Mô tả:   Xử lý nghiệp vụ Đặt phòng: tạo đơn, thanh toán cọc, check-in, check-out, hủy.
 */
@Service
@RequiredArgsConstructor
public class DatPhongServiceImpl implements DatPhongService { ... }
```

**Cấp 2 — Đầu mỗi hàm public:** cho biết hàm phục vụ UC/BR/TC nào.

```java
/**
 * [TRACE] UC09 — Thủ tục Check-out
 * [LAYER] Service  |  [ADR] ADR-001
 * [RULE]  BR-BIZ-19 (chặn check-out khi còn nợ), BR-DATA-08 (CHECKED_IN → CHECKED_OUT)
 * [TEST]  TC-UC09-08
 * Đầu vào:  datPhongId — mã đơn đặt phòng
 * Đầu ra:   DatPhongResponse sau khi đã trả phòng
 * Lỗi:      FOLIO_CON_NO nếu Master Folio còn số dư ≠ 0
 */
```

**Cấp 3 — Trong thân hàm:** đánh số BƯỚC và gắn mã BR ngay dòng hiện thực.

```java
@Override
@Transactional
public DatPhongResponse checkOut(String datPhongId) {
    // BƯỚC 1: tìm đơn, không có thì báo lỗi
    DatPhong datPhong = timDatPhongHoacLoi(datPhongId);

    // [BR-DATA-08] BƯỚC 2: chỉ đơn đang CHECKED_IN mới được trả phòng
    kiemTraChuyenTrangThai(datPhong, BookingStatus.CHECKED_OUT);

    // [BR-BIZ-19] BƯỚC 3: CHỐT CHẶN — còn nợ F&B / Tour thì KHÔNG cho check-out
    kiemTraConNo(datPhong);

    // BƯỚC 4: cập nhật trạng thái và lưu
    datPhong.setTrangThai(BookingStatus.CHECKED_OUT);
    return datPhongMapper.toResponse(datPhongRepository.save(datPhong));
}

/** [RULE] BR-BIZ-19  |  [TEST] TC-UC09-08 */
private void kiemTraConNo(DatPhong datPhong) {
    BigDecimal soDu = hoaDonRepository.tinhSoDuFolio(datPhong.getId());
    if (soDu.compareTo(BigDecimal.ZERO) != 0) {                   // [BR-BIZ-19] Balance ≠ 0 → chặn
        throw new CommonException(ErrorCode.FOLIO_CON_NO);
    }
}
```

> 💡 **Quy tắc tách hàm theo BR:** mỗi BR quan trọng (🔴 Critical) nên là **một hàm private riêng** có tên nói rõ việc nó làm (`kiemTraConNo`, `kiemTraNgayHopLe`, `khoaTonKhoPhong`). Nhờ vậy danh sách hàm của một Service đọc lên giống **danh sách quy tắc nghiệp vụ**.

### 2.3. Truy vết ở Frontend (TypeScript/React)

```tsx
/**
 * [TRACE] UC09 — Check-out (màn hình Lễ tân)
 * [LAYER] View  |  [ADR] ADR-001
 * [RULE]  BR-BIZ-19 (UI chỉ cảnh báo; chặn thật nằm ở backend)
 * [API]   POST /api/dat-phong/admin/{id}/check-out
 */
const handleCheckOutBooking = async (id: string) => {
  // BƯỚC 1: hỏi xác nhận người dùng
  // BƯỚC 2: gọi service (KHÔNG gọi axios trực tiếp)
  await datPhongService.checkOutAdmin(id);
  // BƯỚC 3: thông báo & tải lại danh sách
};
```

### 2.4. Truy vết ở Test

```java
/**
 * [TEST]  TC-UC09-08
 * [RULE]  BR-BIZ-19
 * [DATA]  SYNTHETIC
 * Kịch bản: Folio còn nợ 150.000đ → check-out phải bị từ chối với FOLIO_CON_NO
 */
@Test
void checkOut_khiConNo_thiBiChan() { ... }
```

Tên hàm test: `tenHam_dieuKien_ketQuaMongDoi` (tiếng Việt không dấu).

### 2.5. Truy vết ở Database (SQL)

```sql
-- [TRACE] UC07 | [RULE] BR-DATA-02, BR-DATA-05, BR-DATA-08
CREATE TABLE dat_phong (
  id          CHAR(36)       NOT NULL PRIMARY KEY,           -- [BR-DATA-05] UUID v4
  tong_tien   DECIMAL(15,2)  NOT NULL,                       -- [BR-DATA-02] không dùng FLOAT
  trang_thai  VARCHAR(20)    NOT NULL,                       -- [BR-DATA-08] theo enum BookingStatus
  created_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,                        -- [BR-DATA-03]
  updated_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

---

## 3. Cấu trúc thư mục theo MVC

```
05_Development/
├── backend/src/main/java/com/dev/backend/
│   ├── controller/        ← CONTROLLER   *Controller.java        (nhận request, @PreAuthorize)
│   ├── service/           ← MODEL-logic  *Service.java           (interface = "hợp đồng")
│   │   └── impl/          ←              *ServiceImpl.java       ⭐ nơi DUY NHẤT chứa BR-BIZ
│   ├── repository/        ← MODEL-data   *Repository.java        (Spring Data JPA)
│   ├── entity/            ← MODEL-data   *.java                  (ánh xạ bảng MySQL)
│   ├── dto/request/       ← MODEL-data   *Request.java           (dữ liệu VÀO từ View)
│   ├── dto/response/      ← MODEL-data   *Response.java          (dữ liệu RA cho View)
│   ├── mapper/            ←              *Mapper.java            (MapStruct Entity ↔ DTO)
│   ├── constant/enums/    ←              BookingStatus.java …    (trạng thái, loại)
│   ├── exception/         ←              GlobalExceptionHandler, customize/CommonException
│   ├── security/          ←              JWT, CustomUserDetails
│   └── config/            ←              SecurityConfig, SwaggerConfig
│
└── frontend/src/
    ├── page/              ← VIEW         màn hình theo route (Rooms.tsx, admin/DatPhongPage.tsx)
    ├── components/        ← VIEW         khối giao diện tái sử dụng (booking/, admin/, ui/)
    ├── services/          ← View-Service *Service.ts — gọi API, 1 hàm = 1 endpoint
    ├── types/             ← DTO phía FE  *.interface.ts — khớp tên với dto/*.java
    ├── validations/       ← View         kiểm tra form (zod)
    ├── context/           ← View         trạng thái đăng nhập (AuthContext)
    ├── constants/, configs/, lib/, utils/
```

**Luồng gọi hợp lệ (một chiều, không đi tắt):**

```
page → components → services(FE) → [HTTP] → Controller → Service → Repository → DB
```

❌ Cấm: `page → axios`, `Controller → Repository`, `Repository → Service`, `Entity → trả ra JSON`.

---

## 4. Quy tắc đặt tên

### 4.1. Ngôn ngữ đặt tên

Dự án dùng **tên nghiệp vụ tiếng Việt không dấu** (đã có sẵn: `DatPhong`, `HangPhong`, `DonMon`, `BanAn`, `HoaDon`) và **tên kỹ thuật tiếng Anh** (`Controller`, `Service`, `Repository`, `Request`, `Response`). Giữ nguyên quy ước này.

| Đối tượng | Quy tắc | Ví dụ đúng | Ví dụ sai |
|---|---|---|---|
| Class Java | `PascalCase` = Nghiệp vụ + Vai trò | `DatPhongController`, `DatPhongServiceImpl` | `datphongCtrl`, `BookingRoomController` (lẫn EN/VI) |
| Interface Service | `<Tên>Service` ; bản cài: `<Tên>ServiceImpl` | `HangPhongService` / `HangPhongServiceImpl` | `IHangPhongService` |
| Hàm / biến | `camelCase`, động từ đứng đầu | `taoDatPhong()`, `kiemTraConNo()`, `tongTien` | `DatPhong1()`, `x`, `temp` |
| Hằng số | `UPPER_SNAKE_CASE` | `TY_LE_COC_MAC_DINH` | `tyLeCoc` (nếu là hằng) |
| Enum | `PascalCase`, giá trị `UPPER_SNAKE_CASE` | `BookingStatus.PENDING_PAYMENT` | `status.pending` |
| DTO | `<Tên><Hành động?>Request` / `<Tên>Response` | `DatPhongCreateRequest`, `DatPhongResponse` | `DatPhongDTO2` |
| Bảng & cột MySQL | `snake_case` | `dat_phong`, `tong_tien` | `DatPhong`, `tongTien` |
| URL API | `/api/<kebab-case>` danh từ số ít | `/api/dat-phong/{id}/check-out` | `/api/getDatPhong` |
| File React component | `PascalCase.tsx` | `BookingForm.tsx` | `bookingform.tsx` |
| File service FE | `camelCase` + `Service.ts` | `datPhongService.ts` | `DatPhong.api.ts` |
| File type FE | `kebab-case.interface.ts` | `hang-phong.interface.ts` | `HangPhongType.ts` |
| Hàm test | `tenHam_dieuKien_ketQua` | `checkOut_khiConNo_thiBiChan` | `test1` |

### 4.2. Động từ chuẩn cho tên hàm

| Hành động | Động từ | Ví dụ |
|---|---|---|
| Tạo mới | `tao` | `taoDatPhong` |
| Lấy 1 bản ghi | `layChiTiet` / `getById` | `layChiTiet(id)` |
| Lấy danh sách | `layDanhSach` / `filter` | `layDanhSachCuaToi()` |
| Sửa | `capNhat` / `sua` | `capNhatTrangThai` |
| Hủy / xóa mềm | `huy` | `huyDatPhong` |
| Kiểm tra quy tắc (ném lỗi nếu sai) | `kiemTra` | `kiemTraConNo` |
| Tính toán | `tinh` | `tinhTongTien` |

> Code cũ dùng tiếng Anh (`getById`, `filter`, `update`) **vẫn hợp lệ**, không bắt buộc đổi tên; code **mới** ưu tiên bảng trên. Trong **một** class không trộn hai kiểu cho cùng loại hành động.

---

## 5. Quy tắc riêng từng tầng (Backend)

### 5.1. Controller — "người phục vụ"

- `@RestController` + `@RequestMapping("/api/<kebab-case>")`, tiêm phụ thuộc bằng `@RequiredArgsConstructor` (constructor injection, **không** `@Autowired` field).
- Mỗi hàm: `@Valid` DTO → lấy user từ `@AuthenticationPrincipal CustomUserDetails` → gọi **đúng 1** hàm Service → trả `BaseResponse<T>`.
- Phân quyền bằng `@PreAuthorize` hoặc `SecurityConfig` — **bắt buộc** với mọi endpoint `/admin/**` (`BR-LEGAL-06`).
- Mỗi hàm ≤ **15 dòng**. Không `if` nghiệp vụ, không `try/catch` (để `GlobalExceptionHandler` lo).
- Mô tả Swagger: `@Operation(summary = "UC07 — Tạo đơn đặt phòng")`.

### 5.2. Service — "bếp trưởng" ⭐

- Interface ở `service/`, cài đặt ở `service/impl/`. Controller chỉ biết interface.
- Hàm ghi dữ liệu có `@Transactional`; hàm chỉ đọc có `@Transactional(readOnly = true)`.
- Lỗi nghiệp vụ: `throw new CommonException(...)` với mã lỗi theo module (PHASE-3_TDS §10): `AUTH-`, `ROOM-`, `POS-`, `TOUR-`, `BILL-`.
- Tiền tệ: **luôn** `BigDecimal`, so sánh bằng `compareTo`, không `double`/`float` (`BR-DATA-02`).
- Chuyển trạng thái: chỉ qua 1 hàm `kiemTraChuyenTrangThai(...)` dùng chung cho mỗi Entity (`BR-DATA-08`, `BR-BIZ-20`).
- Con số nghiệp vụ có thể thay đổi (tỷ lệ cọc, số phút giữ phòng, giờ check-in) → đọc từ `application.yml` / bảng cấu hình, **không viết cứng**.
- PII (CCCD, Passport): mã hóa trước khi `save`, ghi Audit Log (`BR-LEGAL-01`, `BR-LEGAL-05`); trả ra ngoài ở dạng che `****1234` (`BR-LEGAL-06`).
- Hàm public ≤ **40 dòng**; dài hơn → tách hàm private theo BR. Class > **500 dòng** → cân nhắc tách Service con.

### 5.3. Repository — "thủ kho"

- `interface XxxRepository extends JpaRepository<Xxx, String>`.
- Ưu tiên tên truy vấn tự sinh (`findByTrangThai`); truy vấn phức tạp dùng `@Query` JPQL có **tham số đặt tên** — **cấm** nối chuỗi SQL (chống SQL Injection).
- Truy vấn cần khóa chống tranh chấp: `@Lock(LockModeType.PESSIMISTIC_WRITE)` + ghi `// [BR-BIZ-12]`.
- Không chứa quy tắc nghiệp vụ.

### 5.4. Entity / DTO / Mapper

- Entity kế thừa `BaseEntity` (có `createdAt`, `updatedAt` — `BR-DATA-03`); khóa chính UUID (`BR-DATA-05`).
- Dữ liệu nghiệp vụ **xóa mềm** (`BR-DATA-04`), không `repository.delete()` với Booking/KOT/Invoice/Review.
- **Không** trả Entity ra Controller; luôn map sang `*Response` qua MapStruct `*Mapper`.
- DTO Request dùng annotation kiểm tra (`@NotBlank`, `@Future`, `@Min`) kèm `message` tiếng Việt.
- Entity dùng Lombok `@Getter @Setter` — **tránh** `@Data` trên Entity (lỗi `equals/hashCode` với quan hệ JPA).

### 5.5. Xử lý lỗi & phản hồi

- Mọi phản hồi dùng `BaseResponse<T>`; danh sách phân trang dùng `BaseResponsePaging<T>`.
- Mọi exception đi qua `GlobalExceptionHandler` — không `e.printStackTrace()`, không nuốt lỗi `catch {}` rỗng.
- Log: dùng `@Slf4j`; **cấm** log mật khẩu, token, số CCCD/Passport, số thẻ (`BR-LEGAL-05`, PHASE-3_TDS §14.2).

---

## 6. Quy tắc Frontend (View)

- **Component chỉ hiển thị**; mọi gọi API nằm trong `src/services/*Service.ts` thông qua `http` (`services/http.ts`) — không `axios`/`fetch` trực tiếp.
- Kiểu dữ liệu trong `src/types/*.interface.ts` **trùng tên field** với DTO backend (`DatPhongResponse` ↔ `DatPhongResponse.java`). Cấm `any`; dùng `unknown` rồi thu hẹp kiểu.
- Kiểm tra form bằng `zod` trong `src/validations/` — chỉ để UX tốt hơn; backend vẫn kiểm tra lại.
- Hiển thị lỗi bằng `getErrorMessage(err)` + `toast` (`sonner`). Không `alert()`.
- Tiền, ngày hiển thị qua `lib/format.ts` (một chỗ định dạng duy nhất). FE **không** tự tính số tiền cuối cùng để gửi lên.
- Route & quyền: khai báo tập trung ở `configs/path.ts`, bảo vệ bằng `RequireAuth`.
- Style: Tailwind + design token trong `index.css` (`03_Design/DESIGN.md`). Không thêm thư viện UI mới khi chưa thống nhất (hiện `antd` không còn dùng).
- Chạy `npm run lint` không lỗi trước khi tạo Merge Request.

---

## 7. Database, cấu hình & bảo mật

| # | Quy tắc | Nguồn |
|---|---|---|
| S1 | Schema thay đổi → sửa `database/hotel_management.sql` **và** ghi chú `-- [TRACE] ... [RULE] ...` cho cột mới | BR-DATA-* |
| S2 | `ddl-auto: none` — không để Hibernate tự sửa bảng | ADR-001 |
| S3 | **Không commit bí mật**: mật khẩu DB, `app.jwt.secret`, API key đặt qua biến môi trường (`${DB_PASSWORD}`, `${JWT_SECRET}`) hoặc file `application-local.yml` đã nằm trong `.gitignore` | BR-LEGAL-05 |
| S4 | **Không nhúng token vào URL git remote** (`https://user:token@gitlab.com/...`). Dùng Git Credential Manager | Bảo mật repo |
| S5 | `cors.allowed-origins` liệt kê domain cụ thể khi deploy, không để `"*"` | BR-LEGAL-07 |
| S6 | Deploy bắt buộc HTTPS; `VITE_API_BASE_URL` phải là `https://…` | BR-LEGAL-07 |
| S7 | File upload: kiểm MIME thật, ≤ 5MB, JPG/PNG/WEBP/PDF | BR-TECH-07 |
| S8 | Mật khẩu băm BCrypt, không lưu plaintext | BR-BIZ-01 |

---

## 8. Git: nhánh, commit, merge request

**Nhánh:** `main` (ổn định) ← `<ten>/feature` (đang dùng: `tai/feature`, `khoi/feature`, `trang/feature`). Tính năng lớn: `<ten>/UC07-dat-phong`.

**Commit message — có mã truy vết ở đầu:**

```
[UC09][BR-BIZ-19] feat(dat-phong): chặn check-out khi Folio còn nợ

- Thêm DatPhongServiceImpl.kiemTraConNo()
- Thêm test TC-UC09-08
```

| Loại | Dùng khi |
|---|---|
| `feat` | thêm chức năng |
| `fix` | sửa lỗi |
| `refactor` | sửa cấu trúc, không đổi hành vi |
| `test` | thêm/sửa test |
| `docs` | sửa tài liệu |
| `chore` | cấu hình, thư viện |

**Merge Request** phải ghi: UC/BR liên quan · ảnh chụp màn hình (nếu đổi UI) · TC đã chạy · tick checklist §9.

---

## 9. Checklist review trước khi merge

**Truy vết**
- [ ] Mọi class/hàm public mới có `[TRACE] [LAYER] [ADR]` (§2.2)
- [ ] Mỗi dòng hiện thực BR có `// [BR-XXX-NN]`
- [ ] Mã UC/BR/TC tồn tại thật trong RTM (không bịa mã)
- [ ] Không còn `[TODO-TRACE]`

**Đúng tầng (ADR-001)**
- [ ] Controller không gọi Repository, không có `if` nghiệp vụ
- [ ] Không trả Entity ra ngoài Service
- [ ] Component React không gọi `axios` trực tiếp
- [ ] Endpoint `/admin/**` có kiểm tra quyền ở backend

**Chất lượng & bảo mật**
- [ ] Tiền dùng `BigDecimal` / `DECIMAL(15,2)`
- [ ] Không log / commit mật khẩu, token, CCCD
- [ ] `./mvnw test` và `npm run lint` + `npm run build` chạy qua
- [ ] Có ít nhất 1 test cho mỗi BR 🔴 Critical bị chạm tới

---

## 10. Hướng dẫn truy vết cho người không chuyên code

> Dành cho BA / Tester / người viết báo cáo. Mở Terminal (hoặc Git Bash) tại thư mục dự án.

| Câu hỏi | Lệnh | Kết quả |
|---|---|---|
| BR-BIZ-19 được code ở đâu? | `git grep -n "BR-BIZ-19"` | Danh sách `file:dòng` có nhãn BR-BIZ-19 |
| UC07 gồm những file nào? | `git grep -l "UC07"` | Danh sách file của use case Đặt phòng |
| Test nào kiểm BR-BIZ-12? | `git grep -n "BR-BIZ-12" -- "*Test*.java"` | Các hàm test liên quan |
| Commit nào đã sửa BR-BIZ-19? | `git log --oneline --grep="BR-BIZ-19"` | Lịch sử thay đổi quy tắc |
| Còn chỗ nào chưa truy vết? | `git grep -n "TODO-TRACE"` | Việc còn nợ |

**Cách đọc một đoạn code có truy vết** — chỉ cần đọc các dòng chú thích:

```
[TRACE] UC09 — Thủ tục Check-out        ← yêu cầu gốc
[RULE]  BR-BIZ-19, BR-DATA-08           ← quy tắc áp dụng
[TEST]  TC-UC09-08                      ← bằng chứng đã kiểm thử
BƯỚC 1: tìm đơn                         ← luồng xử lý, đọc như văn bản
BƯỚC 2: [BR-DATA-08] chỉ CHECKED_IN mới được trả phòng
BƯỚC 3: [BR-BIZ-19] còn nợ thì chặn
BƯỚC 4: lưu
```

→ Đối chiếu với `UseCase_Specifications.md` (luồng chính) và `Business_Rules.md` là biết code **làm đủ** hay **thiếu** bước nào, không cần hiểu cú pháp Java.

---
*Coding Convention v1.0 — tuân thủ ADR-001 (Layered MVC) và EDS v2.x (PHASE-3_TDS).*
*Đề xuất sửa đổi: tạo Issue với label `docs-policy`.*
