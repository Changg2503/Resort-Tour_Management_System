# CODING CONVENTION — PhucNguyen Resort & Tour Hub

| Field                   | Value                                                                                                                                            |
| ----------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Document ID**   | `EIS-G2-POLICY-CONV-001`                                                                                                                       |
| **Version**       | `1.0`                                                                                                                                          |
| **Date**          | `2026-09-30`                                                                                                                                   |
| **Status**        | `Draft` *(chuyển `Approved` sau khi nhóm review)*                                                                                        |
| **Based on**      | [ADR-001 — Kiến trúc MVC phân tách](ADR-001_MVC_Architecture.md)                                                                             |
| **Kế thừa từ** | `05_Development/.agent/rule/coding-rule.md` *(giữ nguyên các quy tắc cũ, bổ sung phần truy vết và sửa chỗ lệch với code thật)* |
| **Áp dụng cho** | `05_Development/backend`, `05_Development/frontend`, `05_Development/database`                                                             |

## CHANGELOG

| Ngày      | Người thực hiện | Nội dung thay đổi                                                         |
| ---------- | ------------------- | ---------------------------------------------------------------------------- |
| 2026-09-30 | [Tên — Role]      | Tạo tài liệu lần đầu, bổ sung quy ước**code truy vết** (§3) |

---

## MỤC LỤC

0. [Đọc nhanh cho người không chuyên code](#0-đọc-nhanh-cho-người-không-chuyên-code)
1. [Kiến trúc: code nào đặt ở đâu](#1-kiến-trúc-code-nào-đặt-ở-đâu)
2. [Quy tắc đặt tên](#2-quy-tắc-đặt-tên)
3. [Quy ước code truy vết (Traceable Code)](#3-quy-ước-code-truy-vết-traceable-code) ⭐ *Cốt lõi*
4. [Backend — Quy tắc từng tầng](#4-backend--quy-tắc-từng-tầng)
5. [Response &amp; xử lý lỗi](#5-response--xử-lý-lỗi)
6. [Frontend](#6-frontend)
7. [Bảo mật &amp; dữ liệu cá nhân](#7-bảo-mật--dữ-liệu-cá-nhân)
8. [Database](#8-database)
9. [Git: commit, branch, Pull Request](#9-git-commit-branch-pull-request)
10. [Checklist review cho người không code](#10-checklist-review-cho-người-không-code)
11. [Việc chưa thống nhất / TODO](#11-việc-chưa-thống-nhất--todo)

---

## 0. Đọc nhanh cho người không chuyên code

> **Mục tiêu của tài liệu này:** Bất kỳ ai trong nhóm, kể cả BA hay Tester không viết code, đều có thể trả lời được 3 câu hỏi:
>
> 1. *"Quy tắc BR-xxx được code ở đâu?"* → Tìm mã `BR-xxx` trong project (xem §3.4).
> 2. *"Đoạn code này phục vụ yêu cầu nào?"* → Đọc dòng `@trace` ngay trên đoạn code (xem §3.2).
> 3. *"Commit này sửa cái gì, cho Use Case nào?"* → Đọc tiêu đề commit, luôn có mã `UCxx` (xem §9).

**Ba luật vàng:**

| # | Luật                                                     | Diễn giải đời thường                                                                                                                                                                |
| - | --------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | **Không có mã truy vết thì không merge**      | Code không ghi rõ phục vụ UC/BR nào thì coi như "hàng không rõ nguồn gốc", không được nhận vào nhánh`main`.                                                          |
| 2 | **Quy tắc nghiệp vụ chỉ nằm ở tầng Service** | Giống quy định của resort chỉ do phòng quản lý ban hành, quầy lễ tân không tự đặt luật.                                                                                  |
| 3 | **Mã truy vết phải tồn tại trong RTM**         | Không được tự bịa mã. Mọi mã phải có trong[RTM](../02_Requirements/Requirements_Traceability_Matrix.md) hoặc [Business_Rules.md](../02_Requirements/Context/Business_Rules.md). |

---

## 1. Kiến trúc: code nào đặt ở đâu

Theo [ADR-001](ADR-001_MVC_Architecture.md), hệ thống chia 3 phần **Model – View – Controller**:

```
VIEW (React)          CONTROLLER (Spring)        MODEL (Spring + MySQL)
page/ components/  →  controller/           →   service/impl/  →  repository/  →  entity/  →  MySQL
services/*.ts         (nhận & điều phối)         (quy tắc BR)      (truy vấn)      (bảng)
                                                 mapper/ + dto/  (đóng gói dữ liệu trả về)
```

**Bảng tra cứu nhanh "cái gì để ở đâu":**

| Tôi cần viết...                                   | Đặt ở thư mục                           | Ví dụ file thật              |
| ---------------------------------------------------- | -------------------------------------------- | ------------------------------- |
| Một endpoint API mới                               | `backend/.../controller/`                  | `DatPhongController.java`     |
| Một quy tắc nghiệp vụ (`BR-BIZ`, `BR-LEGAL`) | `backend/.../service/impl/`                | `DatPhongServiceImpl.java`    |
| Một câu truy vấn DB                               | `backend/.../repository/`                  | `DatPhongRepository.java`     |
| Ánh xạ một bảng DB                               | `backend/.../entity/`                      | `DatPhong.java`               |
| Dữ liệu client gửi lên                           | `backend/.../dto/request/`                 | `CheckInRequest.java`         |
| Dữ liệu trả về client                            | `backend/.../dto/response/`                | `DatPhongResponse.java`       |
| Chuyển Entity ↔ DTO                                | `backend/.../mapper/`                      | `PhongMapper.java`            |
| Hằng số trạng thái                               | `backend/.../constant/enums/`              | `BookingStatus.java`          |
| Một màn hình                                      | `frontend/src/page/` hoặc `page/admin/` | `page/admin/DatPhongPage.tsx` |
| Một khối giao diện tái sử dụng                 | `frontend/src/components/<domain>/`        | `components/booking/...`      |
| Hàm gọi API                                        | `frontend/src/services/`                   | `datPhongService.ts`          |
| Kiểu dữ liệu TypeScript                           | `frontend/src/types/`                      |                                 |
| Kiểm tra form                                       | `frontend/src/validations/`                | `datPhongValidation.ts`       |
| Thay đổi bảng/cột DB                             | `database/hotel_management.sql`            |                                 |

> Backend: đường dẫn gốc là `05_Development/backend/src/main/java/com/dev/backend/`.

---

## 2. Quy tắc đặt tên

| Đối tượng                                  | Quy tắc                                      | Đúng                                                     | Sai                                                          |
| ---------------------------------------------- | --------------------------------------------- | ---------------------------------------------------------- | ------------------------------------------------------------ |
| Khái niệm **nghiệp vụ khách sạn** | Tiếng Việt không dấu, khớp tên bảng DB | `DatPhong`, `HangPhong`, `khaiBaoLuuTru`             | `Booking`, `RoomType` *(nếu bảng là `dat_phong`)* |
| Khái niệm**kỹ thuật chung**          | Tiếng Anh                                    | `accessToken`, `status`, `email`, `page`, `size` | `maTruyCap`, `thuDienTu`                                 |
| Class Java, Component React                    | `PascalCase`                                | `DatPhongServiceImpl`, `DatPhongPage`                  | `datPhongService_impl`                                     |
| Field, method, biến                           | `camelCase`                                 | `checkInLuuTru`, `phongMoiId`                          | `CheckIn_LuuTru`                                           |
| Hằng số, giá trị enum                      | `UPPER_SNAKE_CASE`                          | `CHECKED_IN`, `TOKEN_KEY`                              | `checkedIn`                                                |
| Bảng, cột DB                                 | `snake_case`, tiếng Việt không dấu      | `dat_phong`, `khai_bao_luu_tru`                        | `DatPhong`, `datPhong`                                   |
| URL API                                        | `kebab-case`, tiền tố `/api/`           | `/api/dat-phong/admin/{id}/check-in`                     | `/api/DatPhong/checkIn`                                    |
| File service FE                                | `camelCase` + `Service.ts`                | `datPhongService.ts`                                     | `DatPhong.service.ts`                                      |
| Method Service backend                         | Động từ tiếng Việt + đối tượng       | `taoDatPhong`, `huyDatPhong`, `layChiTiet`           | `doIt`, `process`                                        |

**Không trộn 2 kiểu cho cùng một khái niệm.** Đã có `NguoiDung.email` thì không tạo thêm `thuDienTu`.

---

## 3. Quy ước code truy vết (Traceable Code)

> ⭐ **Phần cốt lõi.** Mục tiêu là tạo "sợi chỉ" nối liền: **Luật → BR → UC → Code → Test Case → Commit**.

### 3.1. Bộ mã được phép dùng

| Loại mã                 | Định dạng                      | Nguồn tra cứu                                                    | Ví dụ         |
| ------------------------- | --------------------------------- | ------------------------------------------------------------------ | --------------- |
| Use Case                  | `UC` + 2 số                    | [RTM](../02_Requirements/Requirements_Traceability_Matrix.md) §1.1 | `UC09`        |
| Quy tắc pháp lý        | `BR-LEGAL-` + 2 số             | [Business_Rules.md](../02_Requirements/Context/Business_Rules.md)   | `BR-LEGAL-11` |
| Quy tắc nghiệp vụ      | `BR-BIZ-` + 2 số               | Business_Rules.md                                                  | `BR-BIZ-19`   |
| Quy tắc dữ liệu        | `BR-DATA-` + 2 số              | Business_Rules.md                                                  | `BR-DATA-02`  |
| Quy tắc kỹ thuật       | `BR-TECH-` + 2 số              | Business_Rules.md                                                  | `BR-TECH-05`  |
| Test Case                 | `TC-UC` + 2 số + `-` + 2 số | RTM §3                                                            | `TC-UC01-03`  |
| Quyết định kiến trúc | `ADR-` + 3 số                  | `00_Policy/ADR-*.md`                                             | `ADR-001`     |

### 3.2. Cách gắn mã trong code Backend (Java)

Có **3 cấp** gắn mã, từ lớn đến nhỏ:

**Cấp 1 — Đầu class:** ghi Use Case mà cả class phục vụ.

```java
/**
 * Xử lý nghiệp vụ đặt phòng, check-in, check-out.
 *
 * @trace UC07, UC09 | ADR-001
 */
@Service
@RequiredArgsConstructor
public class DatPhongServiceImpl implements DatPhongService {
```

**Cấp 2 — Đầu method public:** ghi đủ UC, BR, TC mà method hiện thực.

```java
/**
 * Lễ tân làm thủ tục nhận phòng cho khách.
 *
 * @trace UC09 | BR-LEGAL-11, BR-LEGAL-01 | TC-UC09-01
 */
@Override
@Transactional
public DatPhongResponse checkInLuuTru(String datPhongId, CheckInRequest request) {
```

**Cấp 3 — Ngay trên dòng code hiện thực quy tắc:** dùng dạng `// [MÃ] lý do bằng tiếng Việt`.

```java
// [BR-LEGAL-11] Luật Cư trú: không được check-in nếu thiếu khai báo tạm trú
if (request.getDanhSachKhach() == null || request.getDanhSachKhach().isEmpty()) {
    throw new CommonException("Phải khai báo lưu trú cho ít nhất 1 khách trước khi check-in");
}
```

**Quy tắc viết:**

- Dòng `@trace` luôn theo thứ tự: `UC | BR | TC`. Phần nào chưa có thì bỏ, không để trống kiểu `| |`.
- Comment cấp 3 giải thích **tại sao** (quy định gì), không lặp lại code đang làm gì.
  - ✅ `// [BR-BIZ-19] Còn nợ Folio thì không cho check-out, tránh thất thoát doanh thu`
  - ❌ `// kiểm tra nếu nợ lớn hơn 0 thì throw exception`
- Controller chỉ cần `@trace UCxx` ở từng endpoint, vì Controller không chứa BR.
- Code tạm chưa hiện thực đủ quy tắc thì đánh dấu `// TODO [BR-xxx]` để tra được việc còn nợ.

```java
// TODO [BR-LEGAL-01] Chưa mã hóa AES-256-GCM, hiện chỉ đổi sang byte. Chờ ADR-002.
byte[] idEncrypted = g.getIdNumber().getBytes(StandardCharsets.UTF_8);
```

### 3.3. Cách gắn mã trong code Frontend (React + TypeScript)

**Đầu file page:** ghi Use Case mà màn hình phục vụ.

```tsx
/**
 * Màn hình quản lý đặt phòng cho lễ tân.
 *
 * @trace UC08, UC09
 */
export default function DatPhongPage() {
```

**Đầu hàm service gọi API:** ghi UC và endpoint.

```ts
/** @trace UC09 | POST /api/dat-phong/admin/{id}/check-in */
async checkInLuuTru(id: string, data: CheckInRequest): Promise<DatPhongResponse> {
```

**Chỗ UI hiển thị hoặc chặn theo quy tắc:** ghi rõ đây chỉ là lớp UI, chốt chặn thật ở backend.

```tsx
{/* [BR-BIZ-19] Chỉ để hiển thị. Backend mới là nơi chặn thật. */}
<Button disabled={soDuNo > 0}>Check-out</Button>
```

### 3.4. Cách tra cứu (dành cho BA, Tester, giảng viên)

**Cách 1 — Trong VS Code:** bấm `Ctrl + Shift + F`, gõ mã cần tìm, ví dụ `BR-BIZ-19`. Kết quả hiện ra tất cả file có dính quy tắc đó.

**Cách 2 — Bằng lệnh git** tại thư mục gốc project:

```bash
# Tìm code hiện thực quy tắc
git grep -n "BR-BIZ-19" -- 05_Development/backend/src 05_Development/frontend/src

# Tìm các quy tắc còn đang nợ
git grep -n "TODO \[BR-" -- 05_Development

# Tìm các commit đã sửa cho Use Case 09
git log --oneline --grep="UC09"
```

**Đọc kết quả thế nào:**

| Kết quả tìm                  | Ý nghĩa                                                          |
| ------------------------------- | ------------------------------------------------------------------ |
| Có trong`service/impl/`      | ✅ Quy tắc đã được hiện thực ở đúng tầng               |
| Chỉ có trong`frontend/`     | ⚠️ Mới chặn ở giao diện, backend chưa chặn, cần báo lỗi |
| Chỉ có dạng`TODO [BR-xxx]` | 🟡 Đã biết nhưng chưa làm xong                               |
| Không tìm thấy gì           | ❌ Quy tắc chưa được code hoặc quên gắn mã                |

### 3.5. Đồng bộ ngược về RTM

Khi hoàn thành một BR, người code **phải** cập nhật cột "Thành phần Code" trong ma trận truy vết theo mẫu:

| Requirement ID | Loại         | Thành phần Code                       | Test Case  | Trạng thái |
| -------------- | ------------- | --------------------------------------- | ---------- | ------------ |
| BR-LEGAL-11    | Business Rule | `DatPhongServiceImpl.checkInLuuTru()` | TC-UC09-01 | ✅ Đã code |

### 3.6. Ví dụ hoàn chỉnh: một luồng được truy vết từ đầu đến cuối

Luồng **UC09 Check-in**, đi qua đủ 3 phần MVC:

```
[VIEW]        page/admin/DatPhongPage.tsx            @trace UC09
                 │ gọi
              services/datPhongService.ts → checkInLuuTru()  @trace UC09 | POST /api/dat-phong/admin/{id}/check-in
                 │ HTTP
[CONTROLLER]  DatPhongController.checkIn()             @trace UC09   (+ @PreAuthorize RECEPTIONIST/MANAGER/ADMIN)
                 │ gọi
[MODEL]       DatPhongServiceImpl.checkInLuuTru()      @trace UC09 | BR-LEGAL-11, BR-LEGAL-01 | TC-UC09-01
                 ├─ // [BR-LEGAL-11] bắt buộc có khai báo lưu trú
                 ├─ // TODO [BR-LEGAL-01] mã hóa CCCD
                 └─ KhaiBaoLuuTruRepository.save()
```

Chỉ cần tìm `UC09` là thấy đủ cả 4 file trên.

---

## 4. Backend — Quy tắc từng tầng

### 4.1. Controller *(bộ điều phối)*

- **Được làm:** nhận request, `@Valid` kiểm tra DTO, `@PreAuthorize` kiểm tra vai trò, gọi **đúng 1** method Service, trả `ResponseEntity`.
- **Không được làm:** viết `if/else` nghiệp vụ, gọi Repository, tự `try/catch` nuốt lỗi.
- Request body luôn có `@Valid` đứng trước `@RequestBody`.
- Endpoint nhân viên đặt dưới `/admin/` và có `@PreAuthorize("hasAnyRole(...)")`, theo mẫu `DatPhongController`.
- Danh tính người gọi lấy từ `Authentication`, **không** nhận `userId` từ body hay query string.

### 4.2. Service *(nơi chứa quy tắc nghiệp vụ)*

- Mọi `BR-BIZ`, `BR-LEGAL` đặt ở đây, kèm mã truy vết §3.2.
- Có interface trong `service/` và bản cài đặt trong `service/impl/`.
- Module chỉ cần CRUD và lọc phân trang thì **kế thừa `BaseServiceImpl<Entity, ID>`**, không viết lại.
- Method ghi dữ liệu dùng `@Transactional`. Method chỉ đọc dùng `@Transactional(readOnly = true)`.
- Method kiểm tra quyền sở hữu (khách chỉ thao tác trên đơn của mình) phải nhận thông tin người gọi từ Controller.

### 4.3. Repository *(truy vấn DB)*

- Interface extends `JpaRepository<Entity, String>`, thêm `JpaSpecificationExecutor<Entity>` nếu Service dùng `filter()`.
- Ưu tiên query method theo tên (`findByEmail`, `existsByEmail`). Chỉ viết `@Query` khi Specification không làm được, và ghi comment lý do.

### 4.4. Entity *(ánh xạ bảng)*

- Luôn extends `BaseEntity` để có `id` UUID tự sinh (`BR-DATA-05`). Không tự khai báo `@Id` khác trừ bảng khóa ghép có lý do rõ ràng.
- Quan hệ mặc định `FetchType.LAZY`. Cần lấy kèm thì dùng `@EntityGraph` hoặc `JOIN FETCH`, không đổi sang `EAGER`.
- Tiền tệ dùng `BigDecimal` (`BR-DATA-02`), không dùng `double` hay `float`.

### 4.5. DTO & Mapper

- Không bao giờ dùng Entity làm DTO, không trả Entity ra API.
- DTO request có annotation `jakarta.validation` với `message` tiếng Việt rõ ràng.
- Chuyển đổi Entity ↔ DTO bằng MapStruct `@Mapper(componentModel = "spring")`, đặt trong thư mục `mapper/`.

---

## 5. Response & xử lý lỗi

### 5.1. Báo lỗi nghiệp vụ

- Throw `CommonException`, để `GlobalExceptionHandler` chuyển thành JSON chuẩn. Không tự trả response lỗi rải rác.
- **Lưu ý về code hiện tại** *(đã kiểm tra ngày 2026-09-30)*:

  | Cách tạo                                    | HTTP trả về | Ghi chú                                                                                                            |
  | --------------------------------------------- | ------------- | ------------------------------------------------------------------------------------------------------------------- |
  | `new CommonException("thông báo")`        | `400`       | Cách dùng phổ biến hiện nay                                                                                    |
  | `new CommonException("thông báo", cause)` | `500`       | Dùng cho lỗi hệ thống bọc exception gốc                                                                       |
  | `new CommonException(HttpStatus, data)`     | Theo tham số | ⚠️ Tham số thứ 2 là`data`, **không phải message**. Không dùng kiểu này để truyền thông báo. |

  Hiện chưa có cách chuẩn để trả `404` hay `409` kèm thông báo. Xem TODO §11.
- Không `try/catch` nuốt lỗi. Chỉ bắt khi có xử lý riêng có lý do, ví dụ `JwtAuthenticationFilter` tự trả `401`.
- Thêm loại lỗi mới thì thêm `@ExceptionHandler` vào `GlobalExceptionHandler`, không tạo file handler thứ hai.

### 5.2. Thông báo lỗi

- Viết tiếng Việt, người dùng cuối đọc hiểu được, không chứa stack trace, tên bảng hay câu SQL.
- Không đưa CCCD, mật khẩu, token vào thông báo lỗi.

### 5.3. Định dạng response thành công

- Chuẩn mong muốn: bọc trong `BaseResponse<T>` dạng `{ code, msg, data }` qua `BaseResponse.success(data)`. Danh sách phân trang dùng `BaseResponsePaging<T>`.
- **Thực tế:** một số Controller như `DatPhongController` đang trả DTO trực tiếp. Frontend tương ứng đọc `res.data` trực tiếp, còn module dùng `BaseResponse` thì phải `unwrap()`.
- **Quy tắc tạm thời cho đến khi có ADR-003:**
  - Module mới dùng `BaseResponse<T>`.
  - Module cũ giữ nguyên kiểu đang dùng, không đổi lẻ tẻ vì sẽ làm hỏng frontend.

---

## 6. Frontend

### 6.1. Cấu trúc & trách nhiệm

- `page/` chỉ ghép component và gọi service. Không gọi `axios` trực tiếp trong page hay component.
- Mỗi domain có 1 file trong `src/services/`, export object các hàm gọi API, theo mẫu `datPhongService.ts`.
- Mọi request đi qua instance chung trong `src/services/http.ts`. Không tạo `axios.create()` ở nơi khác.
- Đường dẫn trang dùng hằng số `PATH.*` trong `src/configs/path.ts`, không viết cứng chuỗi URL.

### 6.2. Validation & quy tắc nghiệp vụ ở UI

- Kiểm tra định dạng form bằng `zod` trong `src/validations/`.
- UI **không** là nơi quyết định quy tắc nghiệp vụ. UI chỉ hiển thị hoặc làm mờ nút cho tiện, backend mới là chốt chặn (`BR-BIZ-19`, `BR-LEGAL-06` yêu cầu chặn ở tầng API).

### 6.3. Kiểu dữ liệu & lỗi

- Type trong `src/types/` phải khớp đúng tên field backend trả về. Field tiếng Việt giữ nguyên, không tự dịch.
- Khi backend đổi DTO, người sửa backend **phải** cập nhật type FE trong cùng Pull Request.
- Đọc lỗi API bằng `getErrorMessage()` và `getFieldErrors()` trong `http.ts`, hiển thị bằng `toast.error()` của `sonner`.

### 6.4. Giao diện

- Bám [DESIGN.md](../DESIGN.md) và [03_Design/front-end-template.md](../03_Design/front-end-template.md).
- Chỉ dùng màu `navy`, `ink`, `gold`, `cream` và các màu trạng thái `emerald`, `red`, `amber`, `sky`.
- Tiền tệ hiển thị qua `formatVnd()` trong `src/lib/format.ts`.
- **Không dùng `antd`.** Dùng component tự xây trong `src/components/ui/` và icon `lucide-react`.

---

## 7. Bảo mật & dữ liệu cá nhân

| Quy tắc                                         | Mã nguồn gốc | Cách làm                                                                                                 |
| ------------------------------------------------ | --------------- | ---------------------------------------------------------------------------------------------------------- |
| Endpoint mới mặc định phải đăng nhập     | `BR-LEGAL-06` | Chỉ thêm vào danh sách public trong`SecurityConfig` khi chắc chắn cần, và ghi comment lý do     |
| Kiểm tra vai trò ở backend                    | `BR-LEGAL-06` | `@PreAuthorize` trên Controller. Không dựa vào việc ẩn nút ở UI                                  |
| Khách chỉ thao tác trên dữ liệu của mình | `BR-LEGAL-06` | Service so khớp người gọi với chủ bản ghi                                                           |
| CCCD/Passport phải mã hóa khi lưu            | `BR-LEGAL-01` | Đi qua Service. Chưa có service mã hóa thì đánh dấu`TODO [BR-LEGAL-01]`                         |
| CCCD trả về phải che số dạng`****1234`    | `BR-LEGAL-06` | Che trong Service hoặc Mapper, không để FE tự che                                                     |
| Ghi Audit Log thao tác dữ liệu nhạy cảm     | `BR-LEGAL-05` | Chờ ADR-004 chốt cơ chế                                                                                |
| Mật khẩu băm BCrypt                           | `BR-BIZ-01`   | Dùng bean`PasswordEncoder` có sẵn, không tự viết hàm băm                                         |
| Không lộ trường nhạy cảm                   | `BR-LEGAL-01` | `passwordHash`, token, CCCD gốc không xuất hiện trong Response DTO                                   |
| Không ghi log dữ liệu nhạy cảm              | `BR-LEGAL-05` | Không`System.out.println` hay `console.log` CCCD, mật khẩu, token                                   |
| Không commit bí mật                           | —              | `.env` chứa `JWT_SECRET`, `DB_PASSWORD` không được đưa lên git. Chỉ commit `.env.example` |

---

## 8. Database

- `ddl-auto: none`. Đổi bảng hoặc cột thì **phải** sửa `database/hotel_management.sql` và Entity trong cùng Pull Request.
- Khóa chính `CHAR(36)` UUID v4 (`BR-DATA-05`).
- Tiền tệ `DECIMAL(15,2)` (`BR-DATA-02`).
- Cột có ràng buộc duy nhất phải có `UNIQUE INDEX`, ví dụ email (`BR-DATA-07`).
- Câu lệnh SQL thay đổi schema có comment mã truy vết:

```sql
-- [BR-DATA-07] Mỗi email chỉ thuộc về 1 tài khoản
ALTER TABLE nguoi_dung ADD UNIQUE INDEX uq_nguoi_dung_email (email);
```

---

## 9. Git: commit, branch, Pull Request

### 9.1. Commit message

**Định dạng:**

```
<loại>(<UCxx>): <mô tả ngắn tiếng Việt> [<BR-xxx>, ...]
```

| Loại        | Dùng khi                                  |
| ------------ | ------------------------------------------ |
| `feat`     | Thêm chức năng mới                     |
| `fix`      | Sửa lỗi                                  |
| `refactor` | Sắp xếp lại code, không đổi hành vi |
| `docs`     | Chỉ sửa tài liệu                       |
| `test`     | Thêm hoặc sửa test                      |
| `chore`    | Cấu hình, thư viện, việc lặt vặt    |

**Ví dụ:**

```
feat(UC09): bắt buộc khai báo lưu trú khi check-in [BR-LEGAL-11]
fix(UC09): chặn check-out khi còn nợ Folio [BR-BIZ-19]
docs(ADR-001): bổ sung quyết định kiến trúc MVC
```

Commit không gắn với Use Case nào, ví dụ cấu hình chung, thì ghi `chore(config): ...`.

### 9.2. Branch

- Giữ cách đặt tên nhóm đang dùng: `<tên>/<mô-tả>`, ví dụ `khoi_2/feature`.
- Khuyến nghị thêm mã UC khi nhánh chỉ làm một Use Case: `khoi_2/UC09-check-in`.
- Không commit thẳng vào `main`. Mọi thay đổi vào `main` qua Merge Request.

### 9.3. Mô tả Pull Request / Merge Request

```markdown
## Truy vết
- Use Case: UC09
- Business Rules: BR-LEGAL-11, BR-BIZ-19
- Test Case: TC-UC09-01
- ADR liên quan: ADR-001

## Thay đổi
- ...

## Đã kiểm tra
- [ ] Chạy thử qua Swagger UI
- [ ] Đã cập nhật RTM cột "Thành phần Code"
```

---

## 10. Checklist review cho người không code

> Người review **không cần đọc hiểu Java hay TypeScript**. Chỉ cần kiểm tra các dấu hiệu dưới đây trong phần thay đổi của Pull Request.

| # | Câu hỏi kiểm tra                                                                           | Cách nhìn                                                                    |
| - | --------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| 1 | Tiêu đề commit/PR có mã`UCxx` không?                                                  | Đọc tiêu đề                                                               |
| 2 | Mỗi method mới trong`service/impl/` có dòng `@trace` không?                          | Tìm chữ`@trace` trong file thay đổi                                      |
| 3 | Các mã BR ghi trong code có tồn tại trong Business_Rules.md không?                      | `Ctrl + F` mã đó trong Business_Rules.md                                  |
| 4 | Có file nào trong`controller/` chứa chữ `Repository` không?                          | Nếu có là**sai tầng**, yêu cầu sửa                                |
| 5 | Có quy tắc BR nào chỉ nằm trong`frontend/` mà không có ở `service/impl/` không? | Tìm mã BR như §3.4                                                         |
| 6 | Có thêm`TODO [BR-...]` mới không?                                                       | Nếu có, đã tạo task theo dõi chưa?                                      |
| 7 | Có đổi file`.sql` thì có đổi Entity tương ứng không, và ngược lại?           | Xem danh sách file thay đổi                                                 |
| 8 | Có file`.env` hoặc chuỗi giống mật khẩu bị đưa lên không?                        | Xem danh sách file thay đổi                                                 |
| 9 | RTM đã được cập nhật chưa?                                                            | Xem`02_Requirements/Requirements_Traceability_Matrix.md` có trong PR không |

---

## 11. Việc chưa thống nhất / TODO

| #  | Vấn đề                                                                                                                                                                   | Đề xuất                                                                                       | Theo dõi bởi                              |
| -- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------ | ------------------------------------------- |
| T1 | `CommonException` chưa hỗ trợ trả `404`, `409` kèm thông báo                                                                                                   | Thêm constructor`(HttpStatus, String message)`                                                | ADR-001 rủi ro R3                          |
| T2 | Chuẩn response chưa thống nhất giữa các module                                                                                                                        | Viết ADR-003 để chốt                                                                         | §5.3                                       |
| T3 | Chưa có service mã hóa CCCD AES-256-GCM                                                                                                                                 | Viết ADR-002                                                                                    | ADR-001 rủi ro R1                          |
| T4 | Chưa có cơ chế Audit Log                                                                                                                                                | Viết ADR-004                                                                                    | `BR-LEGAL-05`                             |
| T5 | Chưa có quy ước soft delete, dù`BaseServiceImpl.changeStatus()` đã hỗ trợ `trangThai`                                                                          | Nhóm quyết định áp dụng cho bảng nào                                                     | Kế thừa từ coding-rule cũ               |
| T6 | Chưa có test tự động                                                                                                                                                   | Bổ sung unit test cho Service chứa BR Critical trước, đặt tên test kèm mã`TC-UCxx-yy` | [PHASE-4_Test-Spec.md](PHASE-4_Test-Spec.md) |
| T7 | [project-context.md](../.agents/rule/project-context.md) tham chiếu `.agents/rule/coding-rule.md` nhưng file thật nằm ở `05_Development/.agent/rule/coding-rule.md` | Sửa đường dẫn hoặc trỏ về tài liệu này                                                | —                                          |

---

*Tài liệu này là nguồn chuẩn cho quy ước code của nhóm G2. Có đề xuất sửa đổi thì ghi vào CHANGELOG, không xóa nội dung cũ.*
