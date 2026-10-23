# Backend context

> Áp dụng cho`05_Development/backend`. Đọc file này trước khi sửa backend. Cập nhật khi API, state machine, package hoặc trách nhiệm module thay đổi.

## 1. Stack và cách chạy

- Java 21, Spring Boot 4.0.6, Maven Wrapper.
- Spring Web MVC, Spring Data JPA, Spring Security, Bean Validation.
- MySQL; schema được quản lý bằng `05_Development/database/hotel_management.sql` vì `ddl-auto: none`.
- JWT bằng JJWT 0.12.6; password dùng BCrypt.
- Lombok + MapStruct 1.6.3.
- OpenAPI/Swagger bằng springdoc 3.1.0.
- SSE (`SseEmitter`) cho cập nhật bếp thời gian thực.
- OpenWeather được gọi từ backend bằng `RestTemplate`.
- Entry point: `BackendApplication.java`.
- Config runtime: `src/main/resources/application.yml`; `.env` chỉ dùng local, không commit secret.

Lệnh chuẩn dự kiến:

```powershell
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

Hiện Maven Wrapper trên môi trường Windows đang lỗi `Cannot start maven from wrapper`, máy không có Maven global. Đây là blocker công cụ cần sửa trước khi dùng compile/test backend làm quality gate.

## 2. Kiến trúc hiện tại

```text
controller -> service interface -> service/impl -> repository -> entity -> MySQL
     |               |                  |
     +------------> dto <------------ mapper
                     |
              exception/security/config
```

Quy tắc layer:

1. Controller chỉ xử lý HTTP, validation, authentication principal và gọi service; không viết business rule hoặc query.
2. Service giữ transaction boundary, state transition, authorization theo dữ liệu và nghiệp vụ liên module.
3. Repository chỉ truy cập dữ liệu; query thay đổi tồn kho/chỗ phải atomic và chạy trong transaction.
4. Entity không trả trực tiếp ra API. Request/response qua DTO.
5. Mapper chỉ map dữ liệu, không gọi repository và không thực hiện state transition.
6. Security phải được kiểm tra ở endpoint bằng `SecurityConfig` và/hoặc `@PreAuthorize`; sidebar frontend không phải authorization.
7. Không đưa secret/default production credential vào source. Config dùng environment variable.
8. Mọi thay đổi enum/cột phải đồng bộ Java entity, DTO, repository query và SQL schema/seed.

## 3. Package inventory

Root package: `com.dev.backend` với 193 file Java.

| Package              | Trách nhiệm                                                                          |
| -------------------- | -------------------------------------------------------------------------------------- |
| `config`           | Security và Swagger.                                                                  |
| `constant/enums`   | Enum bám theo giá trị DB/API.                                                       |
| `controller`       | REST endpoints.                                                                        |
| `dto/request`      | Input DTO và filter/sort request.                                                     |
| `dto/response`     | Output DTO, response wrapper và paging.                                               |
| `entity`           | JPA entities ánh xạ schema MySQL.                                                    |
| `exception`        | Global exception handling và exception tùy chỉnh.                                   |
| `mapper`           | Entity ↔ response DTO.                                                                |
| `repository`       | Spring Data repository, JPQL/native query.                                             |
| `security`         | JWT filter/provider, user details, token blacklist.                                    |
| `service`          | Service contract; hiện còn một số class đặt sai package.                         |
| `service/impl`     | Business logic implementation.                                                         |
| `service/entities` | Hiện chỉ có`NguoiDungService`; package này không nhất quán và cần refactor. |

### Config và security

- `SecurityConfig`: stateless JWT, CORS, public catalog/auth/weather và guest booking phòng/tour.
- `SwaggerConfig`: metadata OpenAPI.
- `CustomUserDetails`, `CustomUserDetailsService`: ánh xạ user/role cho Spring Security.
- `JwtAuthenticationFilter`: đọc Bearer token, kiểm tra blacklist, đặt authentication.
- `JwtTokenProvider`: sinh/parse/validate JWT.
- `TokenBlacklistService`: blacklist token logout trong memory; dữ liệu mất khi restart và không dùng chung giữa nhiều instance.

Public endpoint chính:

- `/api/auth/**`, `/api/weather/**`, Swagger.
- GET catalog `/api/hang-phong/**`, `/api/tours/**`, `/api/mon-an/**`.
- POST filter catalog tương ứng.
- Guest được POST `/api/dat-phong`, `/api/dat-tour`, `/api/dat-ban` và thanh toán cọc booking phòng.
- Các endpoint còn lại yêu cầu JWT; quyền chi tiết nằm ở `@PreAuthorize`.

### Controllers và API domain

- `AuthController` — `/api/auth`: register, login, logout.
- `NguoiDungController` — `/api/user`: chi tiết/cập nhật user.
- `HangPhongController` — `/api/hang-phong`: catalog, CRUD hạng phòng và ảnh.
- `PhongController` — `/api/phong`: filter, CRUD và trạng thái phòng.
- `DatPhongController` — `/api/dat-phong`: booking phòng, danh sách cá nhân/admin, xác nhận, cọc, check-in, đổi phòng, check-out, no-show, sửa pending, hủy.
- `BanAnController` — `/api/ban-an`: danh sách/khả dụng bàn.
- `DatBanController` — `/api/dat-ban`: tạo đặt bàn xác nhận trực tiếp với bàn được tự động gán; staff vận hành trạng thái và đổi bàn.
- `MonAnController` — `/api/mon-an`: nhóm món, menu, chi tiết.
- `DonMonController` — `/api/don-mon`: đặt món, kitchen queue/SSE, đổi trạng thái, charge-to-room.
- `TourController`: catalog `/api/tours`, booking `/api/dat-tour`, guide `/api/guide`.
- `AdminTourController` — `/api/admin`: CRUD tour/lịch, guide, danh sách và trạng thái booking tour.
- `DanhGiaController`: review public/user/admin.
- `WeatherController` — `/api/weather/current`.
- `YeuCauDuLieuController` — `/api/yeu-cau-du-lieu`: yêu cầu xóa dữ liệu và duyệt admin.

### Service contracts và implementations

- Auth/user: `AuthService` → `AuthServiceImpl`; `NguoiDungService` hiện là concrete service tại `service/entities`.
- Room inventory: `HangPhongService` → `HangPhongServiceImpl`; `PhongService` → `PhongServiceImpl`.
- Accommodation booking: `DatPhongService` → `DatPhongServiceImpl`.
- Restaurant: `BanAnService`, `DatBanService`, `MonAnService`, `DonMonService`, `KotRealtimeService` và các implementation tương ứng.
- Tour: `TourService` → `TourServiceImpl`; `AdminTourService` → `AdminTourServiceImpl`; `DanhGiaService` → `DanhGiaServiceImpl`; mapping riêng ở `TourMapper`.
- Privacy request: `YeuCauDuLieuService` → `YeuCauDuLieuServiceImpl`.
- Weather: `WeatherService` hiện là concrete class nằm trực tiếp trong package `service`.
- Generic CRUD/filter: `BaseService` và `service/impl/BaseServiceImpl`.

Service lớn cần thận trọng khi sửa:

- `TourServiceImpl` ~549 dòng: catalog, booking, lifecycle, guide manifest, capacity, folio, notification/review.
- `DatPhongServiceImpl` ~442 dòng: booking, availability, guest/profile, deposit, room assignment, check-in/out.
- `DonMonServiceImpl` ~394 dòng: order, items, kitchen state, bàn/phòng, folio, realtime.
- `AdminTourServiceImpl` ~351 dòng: tour/departure CRUD, filtering, guide và booking admin.
- `DatBanServiceImpl` ~314 dòng: reservation lifecycle và table allocation.

### Entities và database groups

- Base: `BaseEntity` sinh UUID `CHAR(36)` phía ứng dụng.
- Identity/privacy: `NguoiDung`, `VaiTro`, `HoSoKhach`, `DongYDuLieu`, `YeuCauDuLieu`.
- Room/catalog: `HangPhong`, `AnhHangPhong`, `Phong`, `GiaPhongTheoNgay`, `TonKhoPhong`, `HangPhongNgayId`.
- Accommodation: `DatPhong`, `ChiTietDatPhong`, `KhaiBaoLuuTru`, `SoKhach`, `GiaoDichSoKhach`, `HoaDon`, `ChiTietHoaDon`, `ThanhToan`.
- Restaurant: `BanAn`, `DatBan`, `NhomMonAn`, `MonAn`, `DonMon`, `ChiTietDonMon`, `LichSuTrangThaiDon`.
- Tour: `Tour`, `AnhTour`, `LichKhoiHanhTour`, `DatTour`, `DanhGia`, `NgayLamViec`, `NhatKyThongBao`.

Repository có native query quan trọng:

- `DatPhongRepository`: kiểm tra overlap/availability và booking liên quan.
- `LichKhoiHanhTourRepository`: reserve/release seat atomic, tránh oversell.
- `GiaoDichSoKhachRepository`: insert folio transaction append-only.
- Không sửa query/native column name nếu chưa đối chiếu `hotel_management.sql`.

### DTO, mapper và response

- Request DTO nằm ở `dto/request`; dùng `@Valid` tại controller và Bean Validation trong DTO.
- Response DTO nằm ở `dto/response`.
- `BaseResponse<T>` là envelope `{code,msg,data}`; `BaseResponsePaging<T>` chứa dữ liệu phân trang.
- Mapping hiện không đồng nhất:
  - MapStruct: `HangPhongMapper`, `PhongMapper`, `NguoiDungMapper`.
  - Mapper thủ công: `BanAnMapper`, `MonAnMapper`, `NhomMonAnMapper`, `TourMapper`.
  - Một số service tự build response.
- Controller response cũng chưa đồng nhất: có endpoint trả `BaseResponse`, endpoint trả DTO/List/Page trực tiếp.

### Enums và state machine quan trọng

- `BookingStatus`: `PENDING`, `CONFIRMED`, `CHECKED_IN`, `CHECKED_OUT`, `COMPLETED`, `CANCELLED`, `NO_SHOW`.
  - Phòng dùng `PENDING -> CONFIRMED -> CHECKED_IN -> CHECKED_OUT`; có `CANCELLED`, `NO_SHOW`.
  - Tour dùng `PENDING -> CONFIRMED -> COMPLETED`; có `CANCELLED`, `NO_SHOW`.
- `DepartureStatus`: `SCHEDULED`, `FULL`, `DEPARTED`, `COMPLETED`, `CANCELLED`.
- `TableReservationStatus`: `CONFIRMED`, `SEATED`, `COMPLETED`, `CANCELLED`, `NO_SHOW`.
- `OrderStatus`: `PENDING`, `PREPARING`, `SERVED`, `CANCELLED`.
- Các enum tài chính: `Direction`, `TransactionType`, `SourceRefType`, `PaymentMethod`, `PaymentStatus`, `PaymentScope`, `OpenClosedStatus`, `InvoiceStatus`.
- Không set status trực tiếp ngoài service method kiểm tra transition.

## 4. Quy tắc nghiệp vụ liên module

- Tour booking mới là `PENDING`; chỉ xác nhận mới sinh QR, gửi thông báo và ghi folio nếu charge-to-room.
- `availableSlots` không lưu DB: tính bằng `capacity - bookedSeats`.
- Reserve/release tour seat phải dùng query atomic trong `LichKhoiHanhTourRepository` và transaction.
- Charge-to-room chỉ hợp lệ khi booking phòng đang `CHECKED_IN` và folio (`SoKhach`) đang mở.
- Folio dùng giao dịch append-only; hủy dịch vụ tạo CREDIT/REFUND đối ứng, không xóa DEBIT cũ.
- Guest có thể đặt phòng/tour/nhà hàng theo endpoint cho phép, nhưng phải cung cấp contact fields phù hợp.
- Role đang dùng gồm `ADMIN`, `MANAGER`, `RECEPTIONIST`, `FNB_STAFF`, `TOUR_GUIDE`, `GUEST` (đối chiếu seed DB khi thêm role).
- `open-in-view: false`: service phải fetch đủ relation cần map trong transaction, không dựa vào lazy loading ở controller.

## 5. Error, transaction và conventions

- Business transaction đặt tại public service method bằng `@Transactional`; read-only query dùng `@Transactional(readOnly = true)`.
- Dùng constructor injection (`@RequiredArgsConstructor`/final field), không field injection.
- `GlobalExceptionHandler` hiện hỗ trợ validation, auth, `CommonException`, `IllegalArgumentException`, `IllegalStateException` và fallback.
- `CommonException` mang HTTP status/data; `InvalidFieldException` phục vụ generic filter.
- Tên Java hiện pha tiếng Việt không dấu và tiếng Anh. Khi thêm code trong domain đang tồn tại, ưu tiên tên nhất quán với public contract của domain; không rename hàng loạt cùng lúc với sửa nghiệp vụ.
- Timezone nghiệp vụ: `Asia/Ho_Chi_Minh`; tour service dùng zone VN khi sinh code/thời gian.

## 6. Technical debt và rủi ro đã xác nhận

1. **Không có test:** chưa có `src/test`; state machine, security và native query chưa có regression safety net.
2. **Generic service bị nhân đôi:** `BaseService.java` chứa cả nested `BaseServiceImpl` khoảng 450 dòng, trong khi `service/impl/BaseServiceImpl.java` có implementation gần như trùng. Các service thực tế dùng bản standalone; nested class nên loại bỏ.
3. **Service quá lớn/nhiều trách nhiệm:** tour, booking phòng, order và admin tour khó test và dễ gây side effect chéo.
4. **API response không đồng nhất:** frontend phải xử lý cả envelope lẫn DTO/List/Page trực tiếp; exception handler cũng trả hai shape khác nhau.
5. **Package không nhất quán:** concrete `NguoiDungService` nằm trong `service/entities`; concrete `WeatherService` nằm cùng interface; `TourMapper` nằm trong `service/impl` thay vì `mapper`.
6. **Controller tour chồng trách nhiệm:** `TourController` chứa public booking, admin legacy và guide; một phần admin booking trùng vai trò với `AdminTourController`.
7. **Security config có default không an toàn:** DB password có fallback `123456`, JWT secret có fallback hard-coded, CORS mặc định `*` trong khi `allowCredentials=true`. Chỉ phù hợp local, không phù hợp deploy.
8. **Token blacklist in-memory:** logout không bền qua restart và không scale nhiều instance.
9. **Mapping strategy phân mảnh:** MapStruct, mapper thủ công và mapping trong service cùng tồn tại.
10. **Logging development bật mạnh:** `show-sql` và Hibernate SQL DEBUG nên tách profile dev/prod.
11. **Không có migration tool:** schema phụ thuộc file SQL lớn; khó version hóa thay đổi incremental.
12. **Weather client tự tạo `RestTemplate`:** khó mock/test, chưa có client bean/timeouts/retry/circuit policy rõ ràng.
13. **SSE KOT lưu emitter trong memory:** không scale ngang và cần theo dõi cleanup/backpressure.
14. **Fallback 500 lộ message exception:** `"Lỗi hệ thống: " + ex.getMessage()` có thể lộ chi tiết nội bộ.

## 7. Plan refactor đề xuất

### Phase 0 — Khôi phục quality gate

- Sửa Maven Wrapper hoặc chuẩn hóa Maven toolchain.
- Tạo `src/test` và ít nhất một context smoke test.
- Thêm test profile/database test độc lập; không chạy test trên DB development.
- Thiết lập `mvn test` làm gate trước mỗi phase.

### Phase 1 — Cleanup cấu trúc không đổi hành vi

- Xóa nested implementation khỏi `BaseService.java`, chỉ giữ interface.
- Giữ một `BaseServiceImpl` tại `service/impl` hoặc thay generic reflection filter bằng component riêng nếu ít domain cần.
- Chuyển `NguoiDungService` thành interface + `NguoiDungServiceImpl` đúng package.
- Tách interface/implementation của `WeatherService` hoặc đổi thành `WeatherClient` + service.
- Chuyển `TourMapper` vào package `mapper`.
- Verify compile/test sau từng move.

### Phase 2 — Chuẩn hóa API contract và error

- Chọn một response convention cho toàn API; khuyến nghị `BaseResponse<T>` và một paging payload thống nhất.
- Tạo một error response duy nhất gồm timestamp, status/code, message, fieldErrors, traceId tùy chọn.
- Không trả exception message nội bộ cho lỗi 500; log server-side kèm stack trace/traceId.
- Chuẩn hóa endpoint naming/versioning; lập deprecation plan cho admin tour endpoint legacy trước khi xóa.
- Cập nhật frontend service theo từng domain, không đổi toàn bộ trong một lần.

### Phase 3 — Tách service lớn theo use case

- Tour: tách catalog/query, booking command, booking lifecycle, guide operation, folio/notification collaborator.
- Accommodation: tách availability, booking lifecycle, check-in/out, deposit/payment.
- Restaurant: tách reservation, order lifecycle, kitchen query/realtime, charge-to-room.
- Giữ transaction ở application/use-case service; helper không tự mở transaction chồng chéo.
- Mỗi state transition có unit test và integration test.

### Phase 4 — Security và configuration hardening

- Bỏ fallback DB password/JWT secret; fail fast nếu production thiếu biến môi trường.
- Tách `application-dev.yml`, `application-test.yml`, `application-prod.yml`.
- CORS whitelist theo profile; không dùng wildcard credentialed origin ở production.
- Rà toàn bộ endpoint với ma trận role; thêm method-security tests.
- Chọn persistence cho blacklist hoặc chuyển sang access token ngắn hạn + refresh-token rotation.
- Không log token, password, PII hoặc SQL parameter nhạy cảm.

### Phase 5 — Persistence và integration

- Thêm Flyway/Liquibase; chuyển schema lớn thành baseline + migration incremental.
- Viết integration test cho native query reserve/release seat, overlap phòng, folio transaction.
- Chuẩn hóa fetch plan/projection để tránh N+1 với `open-in-view: false`.
- Đưa OpenWeather HTTP client thành bean có timeout; mock bằng contract test.
- Nếu deploy nhiều instance, đưa KOT realtime qua broker/shared pub-sub hoặc ghi rõ giới hạn single-instance.

### Phase 6 — Observability và cleanup

- Thêm structured logging, correlation/trace ID, health/readiness và metrics cần thiết.
- Tách log level theo profile; production tắt `show-sql`/Hibernate DEBUG.
- Chuẩn hóa mapper strategy theo domain; ưu tiên MapStruct cho mapping thuần, mapper thủ công khi có aggregate logic.
- Xóa code, repository method, DTO và enum không dùng sau khi xác minh bằng test và `rg`.
- Cập nhật tài liệu này theo kiến trúc cuối.

## 8. Definition of done cho mỗi phase

- Compile và test pass bằng Maven Wrapper.
- Không thay đổi API/state transition ngoài scope đã mô tả.
- Controller/service/repository đúng trách nhiệm và không tạo dependency vòng.
- Security role được test cho happy path và forbidden path.
- Native query hoặc transaction quan trọng có integration test.
- SQL migration, entity, DTO và frontend contract đồng bộ.
- Không có secret/PII trong source, log hoặc test fixture.
- `backend-context.md` phản ánh đúng hiện trạng sau thay đổi.
