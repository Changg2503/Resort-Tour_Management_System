ru

# Coding Rule — Hotel Management

> Quy tắc code cho dự án này. Rút ra từ pattern **đã tồn tại thật trong code** (module `NguoiDung` + `Auth`) — khi code module mới (phòng, tour, nhà hàng, hoá đơn...) phải theo đúng khuôn này để toàn bộ backend đồng nhất. Phần nào nhóm muốn đổi thì sửa trực tiếp trong file này.

## 1. Kiến trúc chung (bắt buộc theo đúng thứ tự lớp)

```
Controller  →  Service (interface + Impl, hoặc extends BaseServiceImpl)  →  Repository  →  Entity
                        ↕
                    Mapper (MapStruct)  ↔  DTO (request/response)
```

- **Controller**: chỉ nhận request, gọi Service, trả `ResponseEntity`. **Không** viết business logic, **không** query DB trực tiếp trong Controller.
- **Service**: chứa toàn bộ business logic. Nếu entity cần CRUD chuẩn (create/update/delete/getOne/getAll/filter phân trang) thì **kế thừa `BaseServiceImpl<Entity, ID>`** thay vì viết lại từ đầu (xem `NguoiDungService`).
- **Repository**: interface extends `JpaRepository<Entity, ID>` + `JpaSpecificationExecutor<Entity>` (bắt buộc có `JpaSpecificationExecutor` nếu Service dùng `filter()` của `BaseServiceImpl`). Chỉ thêm query method khi cần (`findByEmail`, `existsByEmail`...), không tự viết `@Query` native trừ khi Specification không làm được.
- **Entity**: extends `BaseEntity` (đã có `id` UUID sinh tự động, không tự khai báo `@Id` riêng).
- **Mapper**: dùng MapStruct (`@Mapper(componentModel = "spring")`), không convert Entity ↔ DTO bằng tay trong Service.

## 2. Quy tắc đặt tên

- **Domain nghiệp vụ** (entity, field liên quan trực tiếp tới nghiệp vụ khách sạn) → đặt tên **tiếng Việt không dấu**, khớp với tên bảng/cột DB: `NguoiDung`, `HangPhong`, `DatPhong`, `hoSoKhach`, `vaiTro`...
- **Khái niệm kỹ thuật chung** (không đặc thù nghiệp vụ VN) → đặt tên **tiếng Anh chuẩn**: `accessToken`, `refreshToken`, `email`, `password`, `status`, `code`, `msg`, `data`, `page`, `size`, `total`.
- Không trộn lẫn 2 kiểu trong cùng một khái niệm (ví dụ đã có `NguoiDung.email` thì đừng tạo field khác gọi là `thuDienTu`).
- Bảng/cột DB: `snake_case`, tiếng Việt không dấu (`nguoi_dung`, `password_hash`, `full_name`).
- Class Java: `PascalCase`; field/method: `camelCase`; hằng số: `UPPER_SNAKE_CASE`.
- Comment trong code (nếu cần) ưu tiên viết ngắn, tiếng Việt, giải thích **lý do** (WHY) chứ không lặp lại code đang làm gì — theo đúng phong cách đã có sẵn trong `BaseServiceImpl`, `AuthServiceImpl`.
- Đặt tên biến, tham số phải rõ ràng, không được viết tắt. Ví dụ:

```tsx
Sai ->  setShowPassword((s) => !s);
Đúng -> setShowPassword((show) => !show);
```

## 3. Response format — PHẢI đồng nhất

- Response thường: bọc trong `BaseResponse<T>` — `{ code, msg, data }`.
  - Dùng `BaseResponse.success(data)` / `BaseResponse.error(code, msg)` khi có thể, thay vì `new BaseResponse<>()` rồi set tay (trừ khi cần set nhiều field như `AuthServiceImpl` đang làm).
- Response có phân trang: dùng `BaseResponsePaging<T>` — `{ data: List<T>, page, size, total }`.
- Controller luôn trả `ResponseEntity<BaseResponse<T>>` (hoặc `BaseResponsePaging<T>`), HTTP status đặt qua `ResponseEntity`, không nhồi status code vào body rồi luôn trả `200`.
- **Không bao giờ trả Entity trực tiếp ra API** — luôn qua Mapper để convert sang Response DTO.

## 4. Validation & xử lý lỗi

- Validate request bằng annotation `jakarta.validation` (`@NotBlank`, `@Email`, `@Size`, `@Pattern`...) trên DTO request, kèm `message` tiếng Việt rõ ràng cho từng lỗi (xem `RegisterRequest`).
- Controller nhận request phải có `@Valid` trước `@RequestBody`.
- Lỗi nghiệp vụ (409 email tồn tại, 404 not found, 403 tài khoản bị khoá...) → throw `CommonException(HttpStatus, message)` hoặc `CommonException(HttpStatus, message, data)`, **không** tự trả `BaseResponse` lỗi rải rác trong Service nếu đã có exception type phù hợp.
- Không viết `try/catch` nuốt lỗi âm thầm trong Service/Controller — để `GlobalExceptionHandler` xử lý tập trung. Chỉ bắt exception khi thật sự cần logic riêng (ví dụ `JwtAuthenticationFilter` bắt exception để tự set 401 thay vì 500 — đây là ngoại lệ hợp lý, không phải nuốt lỗi).
- Thêm loại lỗi mới → thêm `@ExceptionHandler` vào `GlobalExceptionHandler`, không tạo file exception-handler thứ hai.

## 5. Security

- Mọi endpoint mới **mặc định phải yêu cầu authenticated**. Chỉ thêm vào danh sách `PUBLIC_ENDPOINTS` (hoặc whitelist GET catalog) trong `SecurityConfig` khi endpoint đó **chắc chắn** cần public (ví dụ xem danh sách phòng/tour/món ăn cho khách vãng lai).
- Không tắt CSRF/CORS thêm ngoài cấu hình đã có sẵn, không hardcode `permitAll()` cho `anyRequest()`.
- Password luôn hash bằng `PasswordEncoder` (BCrypt) đã khai báo bean trong `SecurityConfig` — không tự implement hash khác.
- Token JWT tạo qua `JwtTokenProvider`, không tự ký/parse token bằng thư viện khác trong Service.
- Field nhạy cảm (`passwordHash`, token nội bộ...) **không** được xuất hiện trong bất kỳ Response DTO nào.

## 6. Database / JPA

- `ddl-auto: none` — schema quản lý bằng tay qua file SQL trong `database/`. Đổi schema (thêm bảng/cột) thì phải cập nhật file `.sql` tương ứng, không chỉ sửa Entity rồi để Hibernate tự chạy (vì nó sẽ không chạy).
- ID luôn là `String` (UUID) nhờ kế thừa `BaseEntity`, không tự khai `@Id` kiểu khác trừ khi có lý do đặc biệt (ghi rõ lý do bằng comment).
- Quan hệ (`@ManyToMany`, `@OneToOne`, `@OneToMany`...) mặc định `FetchType.LAZY`, tránh N+1 khi query danh sách — nếu cần fetch kèm, dùng `@EntityGraph` hoặc JPQL `JOIN FETCH`, không đổi mặc định sang `EAGER`.
- Không viết SQL native trừ khi Specification (`createSpecification` trong `BaseServiceImpl`) không đáp ứng được.

## 7. Frontend (React + TS)

- Gọi API qua instance `axios` chung trong `src/services/` (theo mẫu `authService.ts`), không tạo `axios.create()` rải rác nhiều nơi.
- Mỗi domain (auth, phòng, tour, nhà hàng...) có 1 file service riêng trong `src/services/`, export object các hàm gọi API + type request/response tương ứng.
- Type response FE phải khớp đúng field trả về từ `BaseResponse`/entity backend (chú ý: field domain tiếng Việt như `roles`, `vaiTro`... giữ nguyên tên, không tự dịch sang tiếng Anh ở FE).
- Lỗi từ API luôn parse qua `getErrorMessage()` / `getFieldErrors()` (đã có trong `authService.ts`), không tự viết lại logic đọc `error.response.data` ở từng component.
- Token lưu ở `localStorage` (`accessToken`, `refreshToken`), gắn vào header qua interceptor — không tự gắn token thủ công trong từng request.
- Trước khi viết 1 hàm helper, ví dụ: formatDate,... thì phải kiểm tra trong 05_Development\frontend\src\lib\format.ts đã có chưa, nếu có thì import, còn nếu k thì phải viết 1 hàm helper mới trong đó rồi export ra sử dụng. ĐẶC BIỆT LƯU Ý: NẾU 2 HÀM HELPER GIỐNG NHAU 99% ví dụ 2 hàm return ngày tháng năm và return ngày tháng năm giờ phút --> nếu cần thiết thì mới viết hàm, không thì tái sử dụng nếu k quá quan trọng.

## 8. Trước khi thêm module mới (checklist)

1. Entity đã có sẵn trong `entity/`? → kiểm tra kỹ field/tên cột khớp DB trước khi viết Repository.
2. Tạo Repository (extends `JpaRepository` + `JpaSpecificationExecutor` nếu cần filter).
3. Tạo Service (interface nếu module phức tạp cần mock/test, hoặc kế thừa `BaseServiceImpl` nếu chỉ cần CRUD + filter chuẩn).
4. Tạo DTO request/response riêng, **không** dùng Entity làm DTO.
5. Tạo Mapper MapStruct Entity ↔ DTO.
6. Tạo Controller, khai báo đúng `@RequestMapping` theo chuẩn REST (`/api/<ten-tai-nguyen>`), thêm `@Valid` cho request body.
7. Cập nhật `SecurityConfig` nếu endpoint cần public.
8. Test qua Swagger UI (`/swagger-ui.html`) trước khi báo hoàn thành.

## 9. Việc chưa thống nhất / TODO

- Chưa có convention rõ ràng cho **soft delete** (nhiều bảng có khả năng cần `trangThai`/status thay vì xoá cứng — `BaseServiceImpl.changeStatus()` đã hỗ trợ sẵn field `trangThai` mặc định, cần xác nhận có áp dụng cho toàn bộ entity hay không).
- Chưa có test tự động (unit test/integration test) cho Service/Controller — cân nhắc bổ sung khi module ổn định.
- Chưa quyết định convention Git commit/branch (feature branch, tên PR...) — bổ sung khi nhóm thống nhất.
