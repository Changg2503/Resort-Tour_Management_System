# Truy vết luồng code: Đặt phòng → Thanh toán → Lễ tân xác nhận → Check-in → Check-out

> **Traceability:** UC06 (Tra cứu phòng), UC07 (Đặt phòng online), UC08 (Đặt phòng tại quầy), UC09 (Check-in)
> · BR-BIZ-11, BR-BIZ-12 (chống double booking), BR-BIZ-21 (phòng hỏng / ngừng hoạt động), BR-BIZ-22 (gán phòng vật lý khi check-in), BR-BIZ-19 (chặn check-out khi còn nợ folio)
> · PAY-01, PAY-02, PAY-03, PAY-04, PAY-05, PAY-06, PAY-07, PAY-10, PAY-11, PAY-12, PAY-14
>
> Tài liệu ghi theo **tên hàm** (không ghi số dòng vì số dòng đổi liên tục). Muốn nhảy tới code: `Ctrl+Shift+F` tìm đúng tên hàm.

## 0. Quy ước chung: đọc 1 chức năng bất kỳ theo thứ tự này

```
FRONTEND                                                     BACKEND
Page (.tsx) → Hook (hooks/useXxx.ts) → Service FE ──HTTP──► Controller → ServiceImpl (logic) → Repository → MySQL
              (state + xử lý UI)      (services/xxxService.ts)  (chỉ nhận/trả)  (nghiệp vụ, transaction)  (query)
```

| Lớp        | Thư mục                         | Vai trò                                                                                   | Khi review hỏi...          |
| ----------- | --------------------------------- | ------------------------------------------------------------------------------------------ | --------------------------- |
| Page        | `frontend/src/page/`            | Giao diện, ghép component                                                                | "Màn hình này ở đâu?" |
| Hook        | `frontend/src/hooks/`           | State, validate phía client, gọi service                                                 | "Bấm nút thì chạy gì?" |
| Service FE  | `frontend/src/services/`        | Khai báo URL API                                                                          | "Gọi API nào?"            |
| `http.ts` | `frontend/src/services/http.ts` | Axios chung, interceptor gắn token, `baseURL=/api` (vite proxy sang `localhost:8080`) | "Token gắn ở đâu?"      |
| Controller  | `backend/.../controller/`       | Map URL, phân quyền `@PreAuthorize`                                                    | "API này ai được gọi?" |
| ServiceImpl | `backend/.../service/impl/`     | **Toàn bộ logic nghiệp vụ**, `@Transactional`                                  | "Logic xử lý ở đâu?"   |
| Repository  | `backend/.../repository/`       | Query DB (JPA / native SQL)                                                                | "Ghi vào bảng nào?"      |

**Mẹo tìm nhanh:** biết URL → tìm URL trong `services/*.ts` (FE) và trong `controller/` (BE). Biết tên bảng → tìm trong `repository/` hoặc `entity/`.

---

## 1. Khách xem danh sách phòng (UC06)

| # | File                                                   | Hàm                                               | Làm gì                                                                                             |
| - | ------------------------------------------------------ | -------------------------------------------------- | ---------------------------------------------------------------------------------------------------- |
| 1 | `frontend/src/page/Rooms.tsx` (route `/rooms`)     | —                                                 | Ô tìm kiếm + danh sách `RoomCard`                                                              |
| 2 | `frontend/src/hooks/useRooms.ts`                     | `load()`                                         | Gom filter + khoảng ngày `checkIn/checkOut`                                                      |
| 3 | `frontend/src/services/hangPhongService.ts`          | `filter()`                                       | `POST /api/hang-phong/filter?checkIn=&checkOut=`                                                   |
| 4 | `backend/.../controller/HangPhongController.java`    | `filter()`                                       | Nhận request                                                                                        |
| 5 | `backend/.../service/impl/HangPhongServiceImpl.java` | `filterHangPhong()` → `enrichAvailability()` | Lọc, phân trang, gắn `soPhongTrong` cho từng hạng                                             |
| 6 | `backend/.../repository/TonKhoPhongRepository.java`  | `findAvailabilityByRange()`                      | **1 câu SQL** cho cả trang: `MIN(allotment - sold)` qua các đêm `[checkIn, checkOut)` |

→ `RoomCard` (`components/room/RoomCard.tsx`) dùng `soPhongTrong` để khóa nút "Chọn" khi hết phòng.
`useRooms.getRemainingRooms()` trừ đi số slot khác đã chọn cùng hạng → khách không chọn quá số phòng còn lại.

---

## 2. Khách tạo đơn (UC07) — bước quan trọng nhất

### 2.1 Frontend

| # | File                                                         | Hàm                         | Làm gì                                                                                                                                                                                          |
| - | ------------------------------------------------------------ | ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | `hooks/useRooms.ts`                                        | `handleContinue()`         | Trình duyệt còn đơn chờ thanh toán (`readPendingPayment()`) → chặn, báo "Vui lòng thanh toán hoá đơn cũ". Không thì lưu phòng đã chọn, chuyển sang `/booking/payment` |
| 2 | `page/BookingPayment.tsx` + `hooks/useBookingPayment.ts` | `handleSubmitBooking()`    | Chặn đơn chờ thêm lần nữa, validate form, mở `BookingReviewModal` để khách xem lại                                                                                                  |
| 3 | `hooks/useBookingPayment.ts`                               | `handleProceedToPayment()` | Khách bấm "Thanh toán" trong modal xem lại → gọi API tạo đơn; thành công thì mở `BookingPaymentModal` (mục 3)                                                                     |
| 4 | `services/datPhongService.ts`                              | `taoDatPhong()`            | `POST /api/dat-phong`, body có `hangPhongIds: [...]` — **mỗi phần tử = 1 phòng**                                                                                                  |

### 2.2 Backend

| # | File                                      | Hàm                                           |
| - | ----------------------------------------- | ---------------------------------------------- |
| 5 | `controller/DatPhongController.java`    | `taoDatPhong()`                              |
| 6 | `service/impl/DatPhongServiceImpl.java` | `taoDatPhong()` → `taoDatPhongInternal()` |

Bên trong `taoDatPhongInternal()` — **1 transaction**, lỗi ở đâu rollback toàn bộ:

1. **Validate:** ngày, số người, SĐT, email, consent; mỗi email / SĐT tối đa 2 đơn đang chờ thanh toán (`assertPendingLimit`, `MAX_PENDING_PER_CONTACT = 2`, PAY-12).
2. **Tính tiền:** giá × (1 + VAT%) × số đêm.
3. **Giữ phòng (BR-BIZ-12):** gom `hangPhongIds` thành `demandMap` (hạng → số lượng), mỗi hạng gọi `giuPhong()`:
   - `TonKhoPhongRepository.khoiTaoNeuThieu()` — tạo dòng tồn kho cho đêm chưa có (allotment = số phòng `IN_SERVICE`).
   - `TonKhoPhongRepository.giuChoSoLuong()` — `UPDATE ton_kho_phong SET sold = sold + K WHERE ... AND sold + K <= allotment`.
   - Số đêm giữ được ≠ số đêm cần → `CommonException(409 CONFLICT)` → rollback.
4. **Ghi DB:**
   - `datPhongRepository.save()` → bảng `dat_phong` (status `PENDING`)
   - `chiTietDatPhongRepository.save()` mỗi phòng → bảng `chi_tiet_dat_phong` (chưa gán phòng vật lý)
5. **Tạo QR:** `service/payment/ThanhToanFactory.java` → `taoHoacLayChoDatPhong()` → bảng `thanh_toan` (status `INITIATED`, mã `PN` + 8 ký tự ngẫu nhiên). Thông tin QR trả luôn trong `response.payment` của API tạo đơn, nên FE không phải gọi thêm API nào để lấy QR.

> **Vì sao không bị đặt trùng?** Câu `UPDATE ... WHERE sold + K <= allotment` là nguyên tử: 2 khách tranh phòng cuối thì MySQL khóa dòng, chỉ 1 UPDATE thỏa điều kiện. Không có bước "đếm trước rồi mới ghi" nên không có khe hở race condition.
> Bằng chứng: test `taoDatPhong_donSauKhiHetPhong_conflict` trong `DatPhongInventoryIntegrationTest`.

---

## 3. Khách thanh toán QR — hệ thống tự xác nhận (PAY-01)

**Tóm tắt:** khách quét QR và chuyển khoản. Tiền về SePay thì backend biết theo 1 trong 2 đường: SePay gọi webhook (**push**), hoặc backend tự hỏi SePay (**pull**). Cả 2 đường đều vào `PaymentConfirmer.confirm()` — nơi duy nhất chốt tiền online. Trong lúc đó FE poll để biết kết quả. FE **không tự kết luận** đã thanh toán, chỉ đọc trạng thái từ backend.

### 3.1 Các chu kỳ và thời gian

| Chạy ở đâu                     | Việc gì                                                                                                                     | Bao lâu 1 lần                                                                                         | Cấu hình ở đâu                                        |
| ---------------------------------- | ----------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------- |
| FE `SepayPaymentPanel`           | Đọc trạng thái trong DB: `GET /api/thanh-toan/{code}`                                                                   | **3 giây** (lần đầu sau 3s kể từ khi mở QR)                                                | `POLL_INTERVAL_MS = 3000`                                |
| FE `SepayPaymentPanel`           | Nhờ backend hỏi SePay: `POST /api/thanh-toan/{code}/kiem-tra` — **thay cho** lần GET đúng nhịp đó            | **15 giây** (lần poll thứ 5, 10, 15...)                                                        | `SEPAY_PULL_EVERY_N_POLLS = 5`                           |
| FE nút "Tôi đã chuyển khoản" | Cũng gọi `POST .../kiem-tra`, sau đó khóa nút                                                                         | Theo lần bấm, khóa **5 giây**                                                                 | `CHECK_COOLDOWN_MS = 5000`                               |
| FE `SepayPaymentPanel`           | Đếm ngược thời gian giữ chỗ trên màn hình (không gọi API)                                                         | 1 giây                                                                                                 | Tính từ `expiresAt` backend trả về                   |
| FE `PendingPaymentBanner`        | **Không poll.** Chỉ `GET /api/thanh-toan/{code}` 1 lần khi tải trang / có đơn chờ mới / khách quay lại tab | Theo sự kiện                                                                                          | `visibilitychange`                                       |
| BE `SepayApiClient`              | Cache kết quả gọi SePay, dùng chung **toàn backend** (không tính riêng từng khách)                            | Tối đa **1 lần gọi SePay / 5 giây**                                                          | `CACHE_TTL_MS = 5_000`                                   |
| BE `SepayApiClient`              | Timeout khi gọi SePay                                                                                                        | Kết nối 5s, đọc 10s                                                                                 | `setConnectTimeout`, `setReadTimeout`                  |
| BE `PaymentExpiryScheduler`      | Hủy các thanh toán quá hạn                                                                                               | **60 giây**, tính từ lúc lần trước chạy xong; lần đầu sau 30s từ khi khởi động     | `@Scheduled(fixedDelay = 60_000, initialDelay = 30_000)` |
| BE                                 | Thời gian giữ chỗ chờ thanh toán                                                                                         | **8 phút** từ `thanh_toan.created_at`                                                         | `app.payment.hold-minutes: 8`                            |
| BE `RateLimitFilter`             | Giới hạn `POST /kiem-tra`, `/huy`, `/api/dat-phong`, `/api/tra-cuu-don` (chung bộ đếm với `/api/auth/*`)      | **100 request / phút / IP**, quá thì 429. `GET` trạng thái **không** bị giới hạn | `auth-requests-per-minute: 100`                          |

**Một tab mở QR gọi bao nhiêu request?** Mỗi phút 16 `GET` + 4 `POST kiem-tra`. Trọn 8 phút khoảng 128 `GET` + 32 `POST`. Trình duyệt có thể làm chậm timer khi tab bị ẩn nên số thực tế có thể ít hơn.

**Khách chuyển xong bao lâu thì màn hình đổi?** (tính từ lúc SePay đã ghi nhận giao dịch)

| Tình huống                                          | Thời gian                                                                                                                  |
| ----------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------- |
| Có webhook (production, hoặc localhost dùng ngrok) | **≤ 3 giây** — webhook ghi DB, lần `GET` kế tiếp thấy ngay                                                   |
| Không có webhook (localhost không ngrok)           | **≤ khoảng 20 giây** — tối đa 15s chờ tới lần `kiem-tra` kế tiếp, cộng tối đa 5s nếu gặp cache cũ  |
| Không có webhook, khách bấm nút                  | Ngay sau khi API trả về nếu cache đã có giao dịch; không thì báo "Chưa nhận được tiền" và bấm lại sau 5s |

### 3.2 Sơ đồ luồng đầy đủ

```mermaid
sequenceDiagram
    actor K as Khách
    participant FE as FE SepayPaymentPanel
    participant BE as Backend
    participant DB as MySQL
    participant SP as SePay

    FE->>BE: POST /api/dat-phong
    BE->>DB: Giữ phòng, tạo dat_phong PENDING, thanh_toan INITIATED
    BE-->>FE: DatPhongResponse kèm payment (qrUrl, paymentCode, expiresAt)
    FE->>K: Hiện QR và đếm ngược 8 phút
    K->>SP: Quét QR, chuyển khoản, nội dung là paymentCode

    loop Mỗi 3 giây đến khi kết thúc
        alt 4 lần đầu của mỗi chu kỳ 15 giây
            FE->>BE: GET /api/thanh-toan/{code}
            BE->>DB: Đọc trạng thái
        else Lần thứ 5
            FE->>BE: POST /api/thanh-toan/{code}/kiem-tra
            BE->>SP: GET /userapi/transactions/list (cache 5 giây)
            SP-->>BE: 50 giao dịch gần nhất
            BE->>BE: Có giao dịch khớp mã thì gọi confirm()
        end
        BE-->>FE: ThanhToanResponse
    end

    opt Có webhook
        SP->>BE: POST /api/webhooks/sepay (Authorization Apikey)
        BE->>BE: Kiểm tra key rồi gọi confirm()
        BE-->>SP: 200 success true
    end

    Note over BE,DB: confirm(): khóa dòng thanh_toan, đủ tiền thì SUCCEEDED và dat_phong CONFIRMED
    BE-)K: Email xác nhận (gửi sau khi commit)
    FE->>K: Lần poll kế tiếp thấy đã trả tiền, hiện màn hình thành công
```

### 3.3 Danh sách API

| API                                      | Ai gọi                                                     | Đăng nhập?                                                                                         | Làm gì                                                                                                          |
| ---------------------------------------- | ----------------------------------------------------------- | ----------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------- |
| `POST /api/dat-phong`                  | FE, 1 lần khi tạo đơn                                   | Không                                                                                                | Tạo đơn + trả QR                                                                                              |
| `GET /api/thanh-toan/{code}`           | FE poll 3s                                                  | Không — `paymentCode` ngẫu nhiên đóng vai trò "vé", response không có tên / email / SĐT | Chỉ đọc DB, **không** hỏi SePay                                                                        |
| `POST /api/thanh-toan/{code}/kiem-tra` | FE poll 15s + nút "Tôi đã chuyển khoản"               | Không                                                                                                | Hỏi SePay rồi xác nhận nếu khớp. Đã có kết quả (không còn `INITIATED`) thì không gọi SePay nữa |
| `POST /api/thanh-toan/{code}/huy`      | Link "Bỏ đơn này"                                       | Không                                                                                                | Khách bỏ đơn chưa trả tiền (PAY-14)                                                                        |
| `POST /api/thanh-toan/sepay`           | "Đặt chỗ của tôi" (`MyBookings` → `PaymentModal`) | **Có** — chủ đơn hoặc nhân viên                                                         | Lấy lại QR cho đơn đang chờ                                                                                 |
| `POST /api/tra-cuu-don`                | Trang tra cứu (`BookingLookup`)                          | Không — cần đúng mã đơn + email                                                               | Tra đơn, đơn `PENDING` thì trả kèm `paymentCode` (PAY-10)                                              |
| `POST /api/webhooks/sepay`             | **Máy chủ SePay** gọi vào                         | Không JWT — dùng header `Authorization: Apikey {SEPAY_WEBHOOK_API_KEY}`                          | Báo có tiền vào                                                                                               |

Backend / trình duyệt gọi ra SePay:

| API của SePay                                                                    | Ai gọi                                                                | Ghi chú                                                                                         |
| --------------------------------------------------------------------------------- | ---------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------ |
| `GET https://my.sepay.vn/userapi/transactions/list?account_number=...&limit=50` | `SepayApiClient`, header `Authorization: Bearer {SEPAY_API_TOKEN}` | Chỉ để pull. Lỗi mạng / chưa cấu hình → trả danh sách rỗng, không báo lỗi lên FE |
| `https://qr.sepay.vn/img?acc=&bank=&amount=&des=`                               | Thẻ `<img>` trên trình duyệt (`BankTransferDetails`)           | Ảnh QR. `des` = `paymentCode`                                                               |

Các trường chính trong `ThanhToanResponse`: `paymentCode`, `status`, `bookingStatus`, `amount`, `bookingCode`, `qrUrl`, `bankCode`, `accountNumber`, `accountHolder`, `expiresAt`, `paidAt`, `testMode`. `expiresAt` không lưu trong DB mà tính khi trả về: `created_at + hold-minutes`.

### 3.4 Bước 1 — Hiện QR

| # | File                                                        | Hàm                                         | Làm gì                                                                        |
| - | ----------------------------------------------------------- | -------------------------------------------- | ------------------------------------------------------------------------------- |
| 1 | `page/BookingPayment.tsx`                                 | `BookingPaymentModal`                      | Mở modal sau khi tạo đơn thành công                                       |
| 2 | `components/booking/accommodation/BookingPaymentStep.tsx` | —                                           | Truyền `booking.payment` vào panel                                          |
| 3 | `components/payment/SepayPaymentPanel.tsx`                | `savePendingPayment()` trong `useEffect` | Lưu mã vào localStorage để lỡ đóng tab vẫn mở lại được (mục 3.9) |
| 4 | `components/common/BankTransferDetails.tsx`               | —                                           | Hiện ảnh QR, số tài khoản, số tiền, nội dung chuyển khoản             |

### 3.5 Bước 2 — Backend biết tiền về (2 đường)

**Đường push — webhook:** `controller/SepayWebhookController.java#receive()`

| Kiểm tra                                                                                           | Trả về                  |
| --------------------------------------------------------------------------------------------------- | ------------------------- |
| Sai / thiếu API key (`SepayProperties.isValidWebhookAuthorization()`, so sánh hằng thời gian) | `401`                   |
| Body không phải JSON hợp lệ                                                                     | `400`                   |
| Hợp lệ → `ThanhToanServiceImpl.xuLyWebhook()`                                                  | `200 {"success": true}` |

`xuLyWebhook()` bỏ qua giao dịch tiền ra (`transferType != "in"`), thiếu `id` / `transferAmount`, hoặc không tìm thấy mã `PN...` trong `code` / `content`. Các trường hợp bị bỏ qua **vẫn trả 200**, vì SePay được cấu hình gọi lại khi nhận HTTP ngoài 200–299 (xem `06_SePay_Integration_Guide.md` §4.4). `rawBody` được lưu nguyên vào `thanh_toan.gateway_response` để đối soát.

**Đường pull — backend tự hỏi:** `controller/ThanhToanController.java#kiemTra()` → `ThanhToanServiceImpl.kiemTraQuaSepay()`

1. Tìm `thanh_toan` theo mã. Không còn `INITIATED` thì trả trạng thái luôn, không gọi SePay.
2. `SepayApiClient.layGiaoDichGanDay()` lấy 50 giao dịch gần nhất (cache 5s).
3. Tìm giao dịch có `amountIn > 0` và chứa đúng mã → `confirm()`.

> **Vì sao có cả 2 đường?** Webhook nhanh nhưng SePay phải gọi được vào máy mình, chạy localhost không có ngrok thì không tới. Pull chạy được mọi nơi nhưng chậm hơn và SePay API có giới hạn tần suất, nên mới có cache 5s.
>
> **Vì sao `kiemTraQuaSepay()` không có `@Transactional`?** Để không giữ transaction / lock DB trong lúc chờ mạng (có thể tới 15s). `confirm()` mới mở transaction riêng.

### 3.6 Bước 3 — Chốt tiền: `PaymentConfirmer.confirm()`

`service/payment/PaymentConfirmer.java`, chạy trong **1 transaction**. Kiểm tra lần lượt:

| # | Điều kiện                                                                             | Xử lý                                                                                                | Nghiệp vụ           |
| - | ---------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------ | --------------------- |
| 1 | `gateway_txn_id` đã tồn tại (`SEPAY-{id}`)                                       | Bỏ qua                                                                                                | Chống xử lý trùng |
| 2 | `lockByPaymentCode()` — **khóa dòng** (`PESSIMISTIC_WRITE`); không có mã | Log, bỏ qua                                                                                           |                       |
| 3 | Đang `FAILED` (đơn đã hết hạn / đã bỏ)                                       | `log.error`, **không** xác nhận, xử lý thủ công                                         | PAY-05                |
| 4 | Đang `CANCELLED` (đã thu tại quầy)                                                | `log.error`, thu trùng, hoàn tiền thủ công                                                      | PAY-07                |
| 5 | Trạng thái khác `INITIATED` (đã `SUCCEEDED`)                                    | Bỏ qua                                                                                                | Idempotent            |
| 6 | Tiền nhận **<** số tiền cần thu                                               | Giữ `INITIATED`, log; hết hạn sẽ tự hủy. Các lần chuyển **không được cộng dồn** | PAY-04                |
| 7 | Tiền nhận **≥** số tiền cần thu                                              | `thanh_toan` → `SUCCEEDED`, lưu `gateway_txn_id`, `paid_at`, rồi xác nhận đơn           | PAY-01, PAY-02        |

Sau đó trong **cùng transaction**:

- `DatPhongServiceImpl.xacNhanDaThanhToan()`: `dat_phong` → `CONFIRMED`, `deposit_amount = estimated_total`.
- `auditLogService.log(PAYMENT_SUCCEEDED, ...)`.

**Email:** `BookingEmailServiceImpl.guiEmailDatPhongThanhCong()` đăng ký gửi **sau khi commit** và chạy async. Gửi mail lỗi chỉ ghi log, không rollback tiền; transaction rollback thì không có mail nào được gửi.

> **Webhook và pull chạy cùng lúc có xác nhận 2 lần không?** Không. Cả 2 đều xin khóa cùng 1 dòng; bên vào sau thấy đã `SUCCEEDED` nên dừng ở điều kiện 5. Job hết hạn và "Bỏ đơn" cũng khóa đúng dòng này, nên tiền về đúng lúc hết hạn thì chỉ 1 bên thắng.

### 3.7 Bước 4 — FE nhận kết quả

Panel dùng 2 hàm trong `components/payment/pendingPayment.ts`: `isPaymentSettled()` (đã có kết quả chưa) và `isBookingPaid()` (đã trả tiền chưa).

| `status`    | `bookingStatus` | Ý nghĩa                        | FE làm gì                                                         |
| ------------- | ----------------- | -------------------------------- | ------------------------------------------------------------------- |
| `INITIATED` | `PENDING`       | Chưa có tiền                  | Tiếp tục hiện QR và poll                                        |
| `SUCCEEDED` | `CONFIRMED`     | Đã nhận đủ tiền qua QR     | Dừng poll, xóa localStorage, gọi `onPaid`                      |
| `CANCELLED` | `CONFIRMED`     | Lễ tân đã thu tại quầy     | Như trên — vẫn coi là đã thanh toán                         |
| `FAILED`    | `CANCELLED`     | Hết hạn hoặc khách bỏ đơn | Dừng poll, xóa localStorage, gọi `onExpired` / `onCancelled` |

Trên trang đặt phòng, `onPaid` là `useBookingPayment.handlePaymentPaid()`: đóng modal, `setIsSuccess(true)`, xóa dữ liệu trong sessionStorage → hiện `BookingCheckoutSuccess`.

> `ThanhToanFactory.toResponse()` có **kiểm tra kép**: đơn đã `CONFIRMED` mà dòng thanh toán vẫn `INITIATED` thì trả về `CANCELLED`. Đây chỉ là đổi giá trị hiển thị trong response, không ghi xuống DB.

### 3.8 Nhánh không thành công

**Hết hạn (PAY-03):** `scheduler/PaymentExpiryScheduler.java#huyThanhToanQuaHan()` tìm dòng `INITIATED` có `created_at` quá 8 phút → `PaymentExpirer.expire()` → khóa dòng, `thanh_toan` → `FAILED` → `DatPhongServiceImpl.huyDoQuaHanThanhToan()` → `dat_phong` → `CANCELLED` + **trả lại toàn bộ phòng** (`traPhong()` → `TonKhoPhongRepository.traChoSoLuong()`). Lỗi ở 1 mã không chặn các mã còn lại, lần chạy sau thử lại.

> Job chạy 60s/lần nên **đơn thực tế có thể sống tới khoảng 9 phút**. Màn hình về 00:00 nhưng QR vẫn hiện đến khi job chạy, và `confirm()` không so `expiresAt`: tiền về trong khoảng này vẫn được xác nhận bình thường.

**Khách bỏ đơn (PAY-14):** link "Bỏ đơn này" → `POST .../huy` → `ThanhToanServiceImpl.huyDonChuaThanhToan()` → `PaymentExpirer.cancelByCustomer()`, xử lý giống hết hạn (`FAILED`, đơn `CANCELLED`, trả phòng). Đơn đã `SUCCEEDED` hoặc tiền vừa về đúng lúc bấm → `409`. Dự án không hỗ trợ hủy / hoàn tiền đơn đã thanh toán.

### 3.9 Khách lỡ đóng modal / tab — mở lại QR cũ

`SepayPaymentPanel` lưu `{paymentCode, bookingCode, loai, expiresAt}` vào localStorage key `pendingPayment`. Đơn cũ vẫn đang giữ phòng nên khách quay lại đúng QR đó, không tạo đơn mới.

| Cửa vào                                           | File                                                                          | API gọi trước khi mở QR                                   |
| --------------------------------------------------- | ----------------------------------------------------------------------------- | ------------------------------------------------------------- |
| Thanh nổi "Thanh toán tiếp" ở mọi trang public | `components/payment/PendingPaymentBanner.tsx` (gắn trong `PublicLayout`) | `GET /api/thanh-toan/{code}`                                |
| Nút "Mở lại mã QR" trên trang đặt phòng     | `page/BookingPayment.tsx`                                                   | Không — dùng lại `pendingBooking` trong state           |
| Trang tra cứu đơn                                | `page/BookingLookup.tsx`                                                    | `POST /api/tra-cuu-don` rồi `GET /api/thanh-toan/{code}` |
| "Đặt chỗ của tôi" (có tài khoản)            | `page/MyBookings.tsx` → `components/payment/PaymentModal.tsx`            | `POST /api/thanh-toan/sepay`                                |

Cả 4 cửa đều dùng chung `SepayPaymentPanel`, nên polling giống hệt mục 3.1.

> **Đóng modal là dừng poll**, vì panel bị gỡ khỏi màn hình; lúc đó chỉ còn banner, mà banner không poll. Khi đó FE chỉ biết kết quả lúc khách quay lại tab, tải lại trang, hoặc mở lại QR.

### 3.10 Chế độ dev / demo

| Biến `backend/.env`        | Tác dụng                                                                                                                                                                                            | Lưu ý                                                                    |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------- |
| `PAYMENT_MOCK_SUCCESS=true` | `kiem-tra` coi như đã nhận đủ tiền, không gọi SePay, vẫn đi qua `confirm()` với mã `MOCK-{code}`. Không cần bấm nút: **khoảng 15s sau khi mở QR là tự thành công** | Chỉ khai báo trong `application-dev.yml`, profile prod luôn `false` |
| `SEPAY_TEST_AMOUNT=2000`    | QR chỉ thu 2.000đ nhưng đơn vẫn tính đã trả đủ (`deposit_amount = estimated_total`), màn hình hiện cảnh báo chế độ thử nghiệm                                                 | Production phải để `0`                                                |

Cấu hình webhook, ngrok, API token: xem `06_SePay_Integration_Guide.md` và `07_Ngrok_Guide.md`.

### 3.11 Điểm cần lưu ý (rút ra khi đọc code, chưa sửa, chưa tái hiện trên môi trường thật)

| Mức        | Vấn đề                                                                                                                                                                                                                                                                                                             | Hậu quả                                                                                                                                                                                      |
| ----------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Cao         | **Tiền về muộn / thu trùng chỉ có `log.error`** (điều kiện 3, 4 mục 3.6), không ghi DB, không báo cho admin                                                                                                                                                                                      | Khách mất tiền mà không ai biết nếu không đọc log                                                                                                                                    |
| Cao         | **2 đồng hồ 8 phút độc lập.** `BOOKING_TIMEOUT_SECONDS` của trang đặt phòng tính từ lúc **mở trang**, QR tính từ lúc **tạo đơn**, và timer trang không dừng khi đã có QR                                                                                               | Khách điền form 5 phút rồi mới tạo đơn: sau 3 phút `BookingTimeoutModal` đã hiện trong khi QR còn 5 phút. Đơn vẫn giữ và mở lại được qua banner                     |
| Trung bình | **Không webhook + khách đóng modal:** không còn ai gọi `kiem-tra`                                                                                                                                                                                                                                      | Khách đã chuyển tiền nhưng không mở lại QR thì job hủy đơn khi hết hạn, rơi vào PAY-05. Production có webhook nên không bị, trừ khi webhook lỗi                         |
| Trung bình | **`kiemTraQuaSepay()` `break` ngay giao dịch khớp mã đầu tiên**, kể cả khi nó thiếu tiền                                                                                                                                                                                                         | Khách chuyển thiếu rồi chuyển bù đủ: đường pull có thể chỉ thấy giao dịch thiếu, tùy thứ tự SePay trả về. Đường webhook không bị vì mỗi giao dịch xử lý riêng |
| Trung bình | **`PendingPaymentBanner` xóa nhắc nhở khi gặp mọi lỗi** (`.catch(() => clearPendingPayment())`), kể cả lỗi mạng tạm thời                                                                                                                                                                        | Mất thanh nhắc dù đơn còn giữ phòng; khách vẫn vào được Tra cứu đơn                                                                                                           |
| Thấp       | **Thu tại quầy không khóa dòng `thanh_toan`** như `confirm()`                                                                                                                                                                                                                                         | Khách chuyển khoản đúng lúc lễ tân thu tiền: có thể có 2 dòng `SUCCEEDED` cho 1 đơn                                                                                           |
| Thấp       | **Pull chỉ xem 50 giao dịch gần nhất** của tài khoản                                                                                                                                                                                                                                                     | Tài khoản nhiều giao dịch thì giao dịch cũ có thể trôi khỏi danh sách; webhook không bị                                                                                          |
| Thấp       | **Comment / tài liệu cũ:** `SepayApiClient` ghi "chỉ gọi khi khách bấm" (giờ còn poll 15s); `huyDoQuaHanThanhToan` ghi "khách không tự hủy" (đã có PAY-14); `PaymentConfirmer` ghi email "tích hợp sau" (đã gửi); `06_SePay_Integration_Guide.md` ghi giữ chỗ 15' (thực tế 8') | Dễ đọc nhầm khi review                                                                                                                                                                     |

---

## 4. Lễ tân xem danh sách đơn (UC08)

| # | File                                                                      | Hàm                        | Làm gì                                                                       |
| - | ------------------------------------------------------------------------- | --------------------------- | ------------------------------------------------------------------------------ |
| 1 | `frontend/src/page/admin/DatPhongPage.tsx` (route `/admin/dat-phong`) | `loadData()`              |                                                                                |
| 2 | `services/datPhongService.ts`                                           | `layTatCaDatPhongAdmin()` | `GET /api/dat-phong/admin/all?page=&size=&search=&status=`                   |
| 3 | `controller/DatPhongController.java`                                    | `layTatCaDatPhongAdmin()` | `@PreAuthorize` RECEPTIONIST / MANAGER / ADMIN                               |
| 4 | `service/impl/DatPhongServiceImpl.java`                                 | `layTatCaDatPhongAdmin()` | Dựng `Specification` lọc → `datPhongRepository.findAll(spec, pageable)` |

---

## 5. Lễ tân thu tiền tại quầy (PAY-07)

| # | File                                      | Hàm                          | Làm gì                                                                                                                                                                                                                                                                              |
| - | ----------------------------------------- | ----------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | `page/admin/DatPhongPage.tsx`           | `handleConfirmBooking()`    |                                                                                                                                                                                                                                                                                       |
| 2 | `services/datPhongService.ts`           | `xacNhanThanhToanTaiQuay()` | `POST /api/dat-phong/admin/{id}/xac-nhan?method=CASH`                                                                                                                                                                                                                               |
| 3 | `controller/DatPhongController.java`    | `xacNhanThanhToanTaiQuay()` |                                                                                                                                                                                                                                                                                       |
| 4 | `service/impl/DatPhongServiceImpl.java` | `xacNhanThanhToanTaiQuay()` | ① `ThanhToanFactory.ghiNhanThuTaiQuay()` → 1 dòng `thanh_toan` `SUCCEEDED` ② `ThanhToanRepository.cancelPendingPaymentsOfBooking()` → QR cũ thành `CANCELLED` ③ `dat_phong` → `CONFIRMED` ④ audit log + email                                                 |
| 5 | Tab của khách                           |                               | **Đang mở QR:** `SepayPaymentPanel` thấy `bookingStatus = CONFIRMED` ở lần poll kế tiếp (≤ 3s) → đóng QR, hiện "Đặt phòng thành công". **Đã đóng QR:** `PendingPaymentBanner` chỉ biết khi khách quay lại tab / tải lại trang (mục 3.9) |

**Đặt phòng tại quầy (walk-in):** `page/admin/DatPhongTaiQuayPage.tsx` + `hooks/useDatPhongTaiQuay.ts` → `POST /api/dat-phong/admin/walk-in` → cùng hàm `taoDatPhongInternal()` ở mục 2 (tham số `donOnline = false`: không tạo QR, không bắt buộc email). Vì không có dòng `thanh_toan` nên job hết hạn ở mục 3.8 không quét đơn này.

---

## 6. Check-in — gán phòng vật lý (UC09, BR-BIZ-22)

| # | File                                        | Hàm                  | Làm gì                                                                                                                                                                                                                                                              |
| - | ------------------------------------------- | --------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | `page/admin/CheckInBookingOnlinePage.tsx` | dropdown chọn phòng | Chỉ liệt kê phòng **đang hoạt động + còn trống** (`lib/phong.ts#isPhongCoTheGan`)                                                                                                                                                                   |
| 2 | `services/datPhongService.ts`             | `checkInLuuTru()`   | `POST /api/dat-phong/admin/{id}/check-in`                                                                                                                                                                                                                           |
| 3 | `controller/DatPhongController.java`      | `checkIn()`         |                                                                                                                                                                                                                                                                       |
| 4 | `service/impl/DatPhongServiceImpl.java`   | `checkInLuuTru()`   | Kiểm tra ngày nhận phòng → `assertPhongCoTheGan()` (phòng phải `IN_SERVICE` + `VACANT`) → gán `chi_tiet_dat_phong.phong_id` → phòng `OCCUPIED` → lưu khai báo lưu trú (CCCD mã hóa) → đơn `CHECKED_IN` → tự tạo folio (mục 10.2) |

Đổi phòng khi đang ở: `doiPhongLuuTru()` — cũng gọi `assertPhongCoTheGan()`.

> Frontend lọc chỉ để **hiển thị** cho tiện; chốt chặn thật là `assertPhongCoTheGan()` ở backend (gọi API trực tiếp vẫn bị chặn).

---

## 7. Quản lý trạng thái phòng → đồng bộ tồn kho (BR-BIZ-21)

Phòng **hỏng hóc** (`OUT_OF_ORDER`) hoặc **ngừng hoạt động** (`OUT_OF_SERVICE`) thì không bán được → số phòng có thể bán của hạng phải giảm theo.

| # | File                                                                           | Hàm                                                                                        | Làm gì                                                                                                     |
| - | ------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| 1 | `page/admin/PhongPage.tsx` → `components/admin/room/PhongStatusModal.tsx` |                                                                                             | Đổi trạng thái vận hành                                                                                |
| 2 | `controller/PhongController.java`                                            |                                                                                             | `PATCH /api/phong/{id}/trang-thai`                                                                         |
| 3 | `service/impl/PhongServiceImpl.java`                                         | `updateTrangThai()` (+ `createPhong`, `updatePhong` khi đổi hạng, `deletePhong`) | Lưu phòng → `dongBoTonKho()`                                                                            |
| 4 | `repository/TonKhoPhongRepository.java`                                      | `dongBoAllotment()`                                                                       | Các đêm từ hôm nay: `allotment = GREATEST(sold, số phòng IN_SERVICE)`                               |
| 5 |                                                                                | `countDemDaBanVuotSoPhong()`                                                              | Đã bán nhiều hơn số phòng còn hoạt động → trả kèm cảnh báo cho lễ tân sắp xếp lại đơn |

Khi backend khởi động: `config/TonKhoPhongSyncRunner.java` chạy `dongBoAllotmentTatCa()` 1 lần để sửa dữ liệu tồn kho đã lệch từ trước.

---

## 8. Bảng DB liên quan

| Bảng                             | Ý nghĩa                                                                                                                                                                                                                                           | Ghi ở bước  |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------- |
| `hang_phong`                    | Hạng phòng (giá, VAT, sức chứa)                                                                                                                                                                                                                | —             |
| `phong`                         | Phòng vật lý: `occupancy_status`, `housekeeping_status`, `service_status`                                                                                                                                                                  | 6, 7, 10       |
| `ton_kho_phong`                 | (hạng, ngày) → `allotment` (bán được), `sold` (đã bán)                                                                                                                                                                                | 2, 3, 7        |
| `dat_phong`                     | Đơn đặt: status `PENDING → CONFIRMED → CHECKED_IN → CHECKED_OUT` (hoặc `CANCELLED` / `NO_SHOW`)                                                                                                                                       | 2, 3, 5, 6, 10 |
| `chi_tiet_dat_phong`            | Mỗi dòng = 1 phòng của đơn; `phong_id` gán khi check-in                                                                                                                                                                                    | 2, 6, 10       |
| `thanh_toan`                    | Giao dịch: `INITIATED` → `SUCCEEDED` (đã nhận đủ) / `FAILED` (hết hạn hoặc khách bỏ đơn) / `CANCELLED` (QR bị bỏ vì đã thu tại quầy). `gateway_txn_id` chống xử lý trùng, `gateway_response` lưu webhook gốc | 2, 3, 5        |
| `khai_bao_luu_tru`              | Khai báo lưu trú (CCCD mã hóa AES)                                                                                                                                                                                                             | 6              |
| `so_khach`                      | Folio — sổ nợ của 1 đơn lưu trú (`OPEN` / `CLOSED`)                                                                                                                                                                                     | 6, 10          |
| `giao_dich_so_khach`            | Từng dòng DEBIT / CREDIT của folio, chỉ ghi thêm (trigger chặn sửa / xóa)                                                                                                                                                                   | 6, 10          |
| `hoa_don`, `chi_tiet_hoa_don` | Hóa đơn cuối kỳ — có trong schema, **code chưa dùng**                                                                                                                                                                                | —             |

---

## 9. Test chứng minh

`backend/src/test/java/com/dev/backend/service/impl/DatPhongInventoryIntegrationTest.java` (chạy trên MySQL local):

```
cd 05_Development/backend
.\mvnw.cmd test "-Dtest=DatPhongInventoryIntegrationTest"
```

| Nhóm                              | Test tiêu biểu                                                                                                                                   |
| ---------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| Đặt quá số lượng             | `taoDatPhong_motDonVuotSoPhong_conflict`, `taoDatPhong_donSauKhiHetPhong_conflict`, `taoDatPhong_trungMotDemHetPhong_conflict`               |
| Trả phòng                        | `huyDoQuaHanThanhToan_traLaiDuSoPhong`, `huyDoQuaHanThanhToan_xongDatLaiDuoc`                                                                  |
| Phòng hỏng / ngừng hoạt động | `ngungHoatDongPhong_giamAllotment_chanDatQua`, `hongHocPhong_giamAllotment_suaXongTangLai`, `ngungHoatDongPhong_daBanHet_canhBaoVuotSoPhong` |
| Check-in                           | `checkIn_phongNgungHoatDong_biTuChoi`, `checkIn_phongDangCoKhach_biTuChoi`                                                                     |

**Test luồng thanh toán** (mục 3) — unit test backend, lần chạy 2026-11-04: 52/52 pass:

```
cd 05_Development/backend
.\mvnw.cmd test "-Dtest=PaymentConfirmerTest,PaymentExpirerTest,ThanhToanFactoryTest,ThanhToanServiceImplTest,PaymentExpirySchedulerTest"
```

| Nhóm                 | Test tiêu biểu                                                                                                     |
| --------------------- | -------------------------------------------------------------------------------------------------------------------- |
| Chốt tiền           | `duTienDonPhong_xacNhanVaGhiAudit`, `chuyenThieu_giuInitiated`, `chuyenDu_vanXacNhan`                          |
| Chống xử lý trùng | `giaoDichDaXuLy_boQua`, `trangThaiKhongPhaiInitiated_khongXacNhan`                                               |
| Webhook               | `webhook_hopLe_xacNhan`, `webhook_tienRa_boQua`, `webhook_khongCoMa_boQua`                                     |
| Pull qua SePay API    | `kiemTra_coGiaoDichKhop_xacNhan`, `kiemTra_daThanhToan_khongGoiSepay`, `kiemTra_cheDoMock_xacNhanQuaConfirmer` |
| Khách bỏ đơn      | `boDon_thanhCong`, `boDon_daThanhToan_409`, `boDon_tienVuaVe_409`                                              |

Các test này chỉ kiểm tra backend. Polling phía FE và chu kỳ của job (3s / 15s / 60s) chưa được test tự động — số liệu ở mục 3.1 lấy từ hằng số trong code.

## 10. Check-out — quyết toán Folio → trả phòng (BR-BIZ-19)

**Tóm tắt:** mỗi đơn lưu trú có đúng 1 **folio** (sổ nợ, bảng `so_khach`). Mọi khoản phát sinh là 1 dòng trong `giao_dich_so_khach`: **DEBIT** = khách nợ thêm, **CREDIT** = khách đã trả / được giảm. **Dư nợ = Σ DEBIT − Σ CREDIT**. Khi trả phòng, lễ tân làm 2 bước **tách rời**, gọi 2 API khác nhau:

1. **Quyết toán folio** (`POST /api/folio/admin/{id}/settle`): thu nốt dư nợ (nếu có) rồi **đóng** folio.
2. **Check-out** (`POST /api/dat-phong/admin/{id}/check-out`): chỉ chặn nếu dư nợ > 0, sau đó trả phòng và đổi đơn sang `CHECKED_OUT`.

> Check-out **không** tự quyết toán, **không** tự đóng folio. Đơn có dư nợ = 0 (khách đã trả trước 100%) check-out được luôn, dù folio vẫn `OPEN`.

### 10.1 Vòng đời

```
dat_phong :  CONFIRMED ──check-in──► CHECKED_IN ─────────────────────────check-out──► CHECKED_OUT
                                         │                                    ▲
so_khach  :                    (mở) OPEN ┴── ghi nợ / ghi có ... ──settle──► CLOSED   (không bắt buộc)
                                                                              │
                                          check-out chỉ đòi: dư nợ ≤ 0 ───────┘
```

### 10.2 Folio được mở khi nào — và vì sao có (hoặc không có) dư nợ

Hàm mở: `FolioServiceImpl.autoCreateFolioForCheckedInBooking()`. Đã có folio cho đơn (dù `OPEN` hay `CLOSED`) thì trả folio đó, không tạo thêm. Mỗi đơn chỉ có 1 folio, DB chặn bằng `UNIQUE (dat_phong_id)`.

Folio mới gồm:

| Trường / dòng              | Giá trị                                                                                                                           |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------------------------------- |
| `folio_number`              | `BK-yyyyMMdd-XXXXXX` → `FO-yyyyMMdd-XXXXXX` (tối đa 20 ký tự); không có mã đơn thì `FO-` + 8 ký tự đầu của id |
| Dòng 1 — DEBIT `ROOM`     | `dat_phong.estimated_total`, mô tả "Tiền phòng & Dịch vụ lưu trú", `source_ref_type = ROOM_NIGHT` (chỉ ghi khi > 0)    |
| Dòng 2 — CREDIT `PAYMENT` | `dat_phong.deposit_amount`, mô tả "Tiền cọc trước Check-in", `source_ref_type = PAYMENT` (chỉ ghi khi > 0)               |

**Ai gọi hàm mở folio:**

| Nơi gọi                                           | Khi nào                                                                                                              |
| --------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| `DatPhongServiceImpl.checkInLuuTru()`             | Ngay khi check-in (bọc `try/catch` nuốt lỗi)                                                                     |
| `FolioServiceImpl.layChiTietFolioTheoBookingId()` | Đơn `CHECKED_IN` mà chưa có folio — kể cả khi gọi từ `GET` hoặc từ check-out                          |
| `FolioServiceImpl.layTatCaFolioAdmin()`           | Mỗi lần mở trang Folio: quét **toàn bộ** `dat_phong`, mở folio cho mọi đơn `CHECKED_IN` chưa có |
| `HoaDonPhienBanServiceImpl.ghiNoPhong()`          | Gộp hóa đơn nhà hàng vào phòng                                                                                |
| `TourServiceImpl.confirmBooking()`                | Tour ghi vào phòng mà chưa có folio `OPEN`                                                                     |

**Dư nợ ban đầu theo loại đơn:**

| Loại đơn lúc check-in                                                                                                                                          | `deposit_amount`                               | Dư nợ ngay sau check-in          |
| ------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------ | ---------------------------------- |
| Online đã trả 100% qua SePay (mục 3)                                                                                                                           | = `estimated_total` (`xacNhanDaThanhToan()`) | **0**                        |
| Đã thu tại quầy (mục 5)                                                                                                                                       | = `estimated_total`                            | **0**                        |
| Đơn vẫn `PENDING` (chưa trả) — `checkInLuuTru()` **cho phép** check-in, chỉ chặn `CANCELLED` / `NO_SHOW` / `CHECKED_OUT` / `CHECKED_IN` | 0                                                | **= toàn bộ tiền phòng** |

### 10.3 Phát sinh nợ / ghi có trong lúc khách ở

| # | Nguồn                                | API                                                                                                   | Quyền                                            | Điều kiện                                                                                                                                                         | Ghi vào `giao_dich_so_khach`                                                                                                                                   |
| - | ------------------------------------- | ----------------------------------------------------------------------------------------------------- | ------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | Lễ tân ghi tay                      | `POST /api/folio/admin/{id}/post-charge` → `FolioServiceImpl.ghiNoFolio()`                       | RECEPTIONIST, MANAGER, ADMIN, **FNB_STAFF** | Folio phải `OPEN`. Body: `transactionType`, `direction`, `amount ≥ 0,01`, `description` bắt buộc                                                       | Loại / chiều theo body. `source_ref_type`: FNB→`FOOD_ORDER`, TOUR→`TOUR_BOOKING`, PAYMENT→`PAYMENT`, còn lại→`MANUAL`; `source_ref_id = null` |
| 2 | Room service                          | `POST /api/don-mon/{id}/charge-to-room` → `DonMonServiceImpl.chargeToRoom()`                     | FNB_STAFF, MANAGER, ADMIN                         | Đơn `ROOM_SERVICE`, đã `SERVED`, cờ `chargeToRoom`, đơn phòng `CHECKED_IN`, chưa ghi lần nào, **phải có folio `OPEN`** (không tự mở) | DEBIT `FNB` = `don_mon.total_amount`, `source_ref = FOOD_ORDER / don_mon.id`                                                                                |
| 3 | Ăn tại nhà hàng, gộp vào phòng | `POST /api/dat-ban/{datBanId}/invoice/charge-to-room` → `HoaDonPhienBanServiceImpl.ghiNoPhong()` | FNB_STAFF, MANAGER, ADMIN                         | Đơn phòng `CHECKED_IN`; tự mở / lấy folio; bỏ qua KOT đã ghi                                                                                              | Mỗi KOT 1 dòng DEBIT `FNB`, `source_ref = FOOD_ORDER / kot.id`; audit `FNB_SESSION_CHARGED_TO_ROOM`                                                       |
| 4 | Tour ghi vào phòng (PAY-06, PAY-11) | Tạo booking tour có `chargeToRoom = true` → `TourServiceImpl.confirmBooking()`                 | Khách / lễ tân                                 | Đơn phòng `CHECKED_IN` (kiểm tra lúc tạo booking); chưa ghi lần nào                                                                                       | DEBIT `TOUR` = `unit_price × num_participants`, `source_ref = TOUR_BOOKING / dat_tour.id`                                                                  |

Các nguồn 2–4 chống ghi trùng bằng `existsBySourceRefTypeAndSourceRefId()` (có index `ix_gdsk_source`).

> **UI:** chưa có màn hình cho nguồn 1. `components/admin/folio/FolioPostChargeModal.tsx` đã viết nhưng **không được import ở đâu**. API vẫn gọi được trực tiếp.

### 10.4 Bước 1 — Quyết toán folio

**FE:** `page/admin/FolioPage.tsx` (route trang Folio) → `handleSettle(folio)`:

| Dư nợ trên màn hình | FE làm gì                                                                                                                                                                                     |
| ------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **> 0**            | Mở `components/admin/folio/FolioPaymentModal.tsx`: QR SePay số tiền = dư nợ, nội dung chuyển khoản = `folio_number`. Lễ tân bấm "Xác nhận đã thanh toán" → gọi `settle` |
| **≤ 0**           | `window.confirm("Xác nhận quyết toán toàn bộ và ĐÓNG Folio...")` → gọi `settle` → tải lại danh sách                                                                          |

**BE:** `POST /api/folio/admin/{id}/settle` (RECEPTIONIST, MANAGER, ADMIN — **không** có FNB_STAFF) → `FolioController.thanhToanQuyetToanFolio()` → `FolioServiceImpl.thanhToanQuyetToanFolio()`, **1 transaction**:

| #  | Kiểm tra                               | Kết quả                                                                                                                                                                                                           |
| -- | --------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1  | Không tìm thấy folio                 | `400` "Không tìm thấy Folio"                                                                                                                                                                                   |
| 2  | Folio đã `CLOSED`                   | `400` "Folio này đã được quyết toán và đóng trước đó!"                                                                                                                                             |
| 3  | Tính dư nợ từ các dòng giao dịch | —                                                                                                                                                                                                                  |
| 4a | **Dư nợ > 0**                   | Ghi 1 dòng **CREDIT `PAYMENT`** đúng bằng dư nợ, mô tả "Quyết toán toàn bộ dư nợ Folio khi Check-out", `source_ref = PAYMENT / dat_phong.id`, `posted_by` = người bấm → dư nợ về 0 |
| 4b | **Dư nợ = 0**                   | Không ghi gì thêm                                                                                                                                                                                                |
| 4c | **Dư nợ < 0** (khách trả dư) | Không ghi gì thêm, **không** tạo dòng `REFUND` — số âm giữ nguyên                                                                                                                                |
| 5  | Luôn luôn                             | `so_khach.status = CLOSED`, `closed_at = now()`                                                                                                                                                                 |

> **Backend không kiểm tra tiền đã về thật chưa.** Bước 4a tin hoàn toàn vào lễ tân: không đối chiếu SePay, không tạo dòng `thanh_toan`, không lưu hình thức thu (tiền mặt / thẻ / chuyển khoản). Webhook SePay cũng **không** tự quyết toán folio, vì nội dung chuyển khoản là `FO-...` chứ không phải mã `PN...` mà `extractPaymentCode()` tìm (mục 3.5).

### 10.5 Bước 2 — Check-out

**FE:** `page/admin/DatPhongPage.tsx` → nút "Check-out" (chỉ hiện khi đơn `CHECKED_IN`, `BookingTable.tsx`) → `handleCheckOutBooking(id)`:

1. `GET /api/folio/booking/{id}` → dư nợ > 0 thì toast "Chưa thể Check-out: Khách còn dư nợ Folio" và **dừng**.
2. API lỗi (vd chưa có folio) → **bỏ qua, đi tiếp**.
3. `window.confirm("Xác nhận hoàn tất Check-out...")` → `POST /api/dat-phong/admin/{id}/check-out` → tải lại danh sách.

> Bước 1 chỉ để báo sớm cho lễ tân; chốt chặn thật nằm ở backend.

**BE:** 2 endpoint cùng gọi `DatPhongServiceImpl.checkOutLuuTru()`:

| Endpoint                                     | Quyền                                                                  | Ghi chú                                     |
| -------------------------------------------- | ----------------------------------------------------------------------- | -------------------------------------------- |
| `POST /api/dat-phong/admin/{id}/check-out` | RECEPTIONIST, MANAGER, ADMIN                                            | FE đang dùng                               |
| `POST /api/dat-phong/{id}/check-out-guest` | Đã đăng nhập; service kiểm **chủ đơn hoặc nhân viên** | Khách tự check-out; FE chưa có nút gọi |

Bên trong `checkOutLuuTru()` — **1 transaction**:

| # | Bước                                                                                                       | Không thỏa thì                                                                                                                                                                         |
| - | ------------------------------------------------------------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | Tìm `dat_phong`                                                                                           | `400` "Không tìm thấy đơn đặt phòng"                                                                                                                                            |
| 2 | `assertOwnerOrStaff()`                                                                                     | `403`                                                                                                                                                                                   |
| 3 | Đơn phải `CHECKED_IN`                                                                                   | `400` "Chỉ có thể Check-out khi khách đang ở trạng thái CHECKED_IN"                                                                                                             |
| 4 | `layChiTietFolioTheoBookingId()` (chưa có folio thì mở luôn ở đây), **dư nợ > 0** → chặn | `400` "Không thể hoàn tất Check-out: Khách hàng vẫn còn dư nợ 1.080.000 VNĐ trên Sổ Folio #FO-... Vui lòng quyết toán chi phí trước khi làm thủ tục trả phòng!" |
| 5 | Phòng của **chi tiết đầu tiên** (`details.get(0)`) → `occupancy_status = VACANT`            | —                                                                                                                                                                                        |
| 6 | `dat_phong.status = CHECKED_OUT`                                                                           | —                                                                                                                                                                                        |

**Những việc check-out KHÔNG làm** (đọc code, không thấy):

| Không làm                                                           | Ảnh hưởng                                                                                                                                                |
| --------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Đóng folio                                                          | Folio dư nợ 0 vẫn `OPEN` sau check-out; vẫn ghi nợ thêm được qua `post-charge` vì hàm này chỉ kiểm folio, không kiểm trạng thái đơn |
| Đổi `housekeeping_status` sang `DIRTY`                          | Phòng vừa trả vẫn hiện `CLEAN`                                                                                                                       |
| Ghi `chi_tiet_dat_phong.actual_check_out`, `checked_out_by`       | Cột có sẵn trong entity nhưng bỏ trống (check-in thì có ghi `actual_check_in`, `checked_in_by`)                                                 |
| Trả tồn kho (`ton_kho_phong`) khi trả phòng sớm                | Các đêm còn lại vẫn tính là đã bán                                                                                                               |
| Tạo hóa đơn (`hoa_don`, `chi_tiet_hoa_don`), audit log, email | Không có chứng từ cuối kỳ lưu trú                                                                                                                   |

### 10.6 Các tình huống

| Tình huống                                                                      | Quyết toán                                                                    | Check-out                                                         |
| --------------------------------------------------------------------------------- | ------------------------------------------------------------------------------- | ----------------------------------------------------------------- |
| Đã trả trước 100%, không phát sinh                                         | Không bắt buộc; nếu bấm thì chỉ đóng folio (4b)                        | **Thành công**                                            |
| **Còn dư nợ**, chưa quyết toán                                        | —                                                                              | **Bị chặn** `400` (bước 4)                            |
| Còn dư nợ → quyết toán (ghi CREDIT, đóng) → check-out                    | CREDIT = dư nợ, `CLOSED`                                                    | **Thành công**                                            |
| Khách trả dư (dư nợ < 0)                                                     | Đóng folio, số âm giữ nguyên, không hoàn tiền                          | **Thành công**                                            |
| Đơn `CHECKED_IN` **chưa có folio** mà còn nợ                       | —                                                                              | **Lọt qua — đáng lẽ phải chặn** (lỗi A, mục 10.10) |
| Đã quyết toán (`CLOSED`) rồi khách gọi thêm tour / gộp bill nhà hàng | Nợ mới ghi vào folio **đã đóng**, không quyết toán lại được | **Kẹt** — bị chặn vì dư nợ > 0 (lỗi B)              |
| Đơn không phải `CHECKED_IN`                                                 | —                                                                              | `400`                                                           |
| Khách check-out đơn của người khác qua `check-out-guest`                 | —                                                                              | `403`                                                           |

### 10.7 Sơ đồ luồng

```mermaid
sequenceDiagram
    actor LT as Lễ tân
    participant FP as FE FolioPage
    participant DP as FE DatPhongPage
    participant BE as Backend
    participant DB as MySQL

    LT->>FP: Mở trang Folio
    FP->>BE: GET /api/folio/admin/all
    BE->>DB: Mở folio còn thiếu cho đơn CHECKED_IN, đọc so_khach và giao_dich_so_khach
    BE-->>FP: Danh sách folio kèm balance

    alt Dư nợ lớn hơn 0
        FP->>LT: Modal QR, nội dung chuyển khoản là FO-...
        LT->>FP: Bấm Xác nhận đã thanh toán
    else Dư nợ nhỏ hơn hoặc bằng 0
        FP->>LT: Hộp xác nhận đóng folio
    end
    FP->>BE: POST /api/folio/admin/{id}/settle
    BE->>DB: Nếu còn nợ thì ghi CREDIT PAYMENT, so_khach chuyển CLOSED
    BE-->>FP: FolioResponse

    LT->>DP: Bấm Check-out
    DP->>BE: GET /api/folio/booking/{id}
    BE-->>DP: balance
    alt balance lớn hơn 0
        DP->>LT: Toast còn dư nợ, dừng
    else Còn lại
        DP->>BE: POST /api/dat-phong/admin/{id}/check-out
        BE->>DB: Kiểm dư nợ lần nữa, phòng chuyển VACANT, dat_phong chuyển CHECKED_OUT
        BE-->>DP: DatPhongResponse
    end
```

### 10.8 Bảng DB dùng trong check-out (`05_Development/database/hotel_management.sql`)

| Bảng / view                                           | Cột chính                                                                                                                                                                                                                                                                                                                                                                                             | Đọc / ghi ở bước                                                                                                                                             |
| ------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `dat_phong`                                          | `status` (`CHECKED_IN` → `CHECKED_OUT`), `estimated_total` (thành dòng DEBIT `ROOM`), `deposit_amount` (thành dòng CREDIT lúc mở folio)                                                                                                                                                                                                                                              | Đọc khi mở folio; ghi `status` khi check-out                                                                                                                 |
| `chi_tiet_dat_phong`                                 | `phong_id` (lấy phòng để trả), `actual_check_out`, `checked_out_by` (**chưa được ghi**)                                                                                                                                                                                                                                                                                            | Đọc khi check-out                                                                                                                                               |
| `phong`                                              | `occupancy_status` → `VACANT`; `housekeeping_status` (**không đổi**)                                                                                                                                                                                                                                                                                                                    | Ghi khi check-out                                                                                                                                                 |
| `so_khach`                                           | `id`, `folio_number` (UNIQUE), `dat_phong_id` (UNIQUE, FK `RESTRICT`), `status` `OPEN`/`CLOSED`, `opened_at`, `closed_at`                                                                                                                                                                                                                                                             | Tạo lúc check-in; đóng lúc quyết toán                                                                                                                      |
| `giao_dich_so_khach`                                 | `transaction_type` (`ROOM, FNB, TOUR, SERVICE_CHARGE, VAT, PAYMENT, REFUND, ADJUSTMENT`), `direction` (`DEBIT`/`CREDIT`), `amount` (`CHECK > 0`), `signed_amount` (**cột sinh**: DEBIT = `+amount`, CREDIT = `−amount`), `source_ref_type`, `source_ref_id`, `business_date`, `posted_at`, `posted_by`, `reversal_of_id` (có sẵn, **code chưa dùng**) | Ghi khi mở folio, ghi nợ, quyết toán; đọc để tính dư nợ                                                                                                |
| Trigger `trg_gdsk_no_update`, `trg_gdsk_no_delete` | Chặn mọi `UPDATE` / `DELETE` trên `giao_dich_so_khach` → sổ **chỉ ghi thêm** (append-only). Ghi nhầm thì phải ghi dòng đối ứng                                                                                                                                                                                                                                                | —                                                                                                                                                                |
| View `v_so_du_folio`                                 | `balance = SUM(signed_amount)`, `total_charges`, `total_payments`                                                                                                                                                                                                                                                                                                                                 | **Check-out không dùng** (dư nợ tính bằng Java trong `toFolioResponse()`); chỉ luồng xóa dữ liệu cá nhân dùng (`YeuCauDuLieuServiceImpl`) |
| View `v_doanh_thu_theo_nguon`                        | Doanh thu theo `business_date` từ các dòng `ROOM` / `FNB` / `TOUR`                                                                                                                                                                                                                                                                                                                           | Báo cáo                                                                                                                                                         |
| `don_mon`, `dat_tour`                              | Là nguồn của các dòng FNB / TOUR (`source_ref_id`)                                                                                                                                                                                                                                                                                                                                               | Đọc khi ghi nợ                                                                                                                                                 |
| `hoa_don`, `chi_tiet_hoa_don`                      | Thiết kế sẵn hóa đơn cuối kỳ (subtotal phòng / F&B / tour, phí dịch vụ 5%, VAT 8%, `DRAFT → ISSUED → PAID → VOID`)                                                                                                                                                                                                                                                                     | **Code chưa dùng** — không service / repository nào ghi                                                                                                |
| `thanh_toan`                                         | Có cột `hoa_don_id`                                                                                                                                                                                                                                                                                                                                                                                 | **Không dùng** khi quyết toán folio                                                                                                                     |
| `ton_kho_phong`                                      | —                                                                                                                                                                                                                                                                                                                                                                                                      | **Không đụng tới** khi check-out                                                                                                                        |

### 10.9 Test

```
cd 05_Development/backend
.\mvnw.cmd test "-Dtest=FolioServiceImplTest,FolioPaymentIntegrationTest,FolioPaymentApiIntegrationTest"
```

Lần chạy 2026-11-10 (integration test chạy trên MySQL local): **54 test, 51 pass, 3 fail**.

| Lớp test                                             | Kết quả      | Test tiêu biểu                                                                                                                                                                               |
| ----------------------------------------------------- | -------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `FolioServiceImplTest` (unit, mock)                 | 24/24 pass     | `moFolio_moi_ghiTienPhongVaTienDaTra`, `quyetToan_conNo_ghiCreditVaDong`, `quyetToan_khongNo_chiDong`, `ghiNo_folioDaDong_baoLoi`                                                      |
| `FolioPaymentApiIntegrationTest` (phân quyền API) | 11/11 pass     | `quyetToan_phanQuyen`, `ghiNo_phanQuyen`, `ghiNo_validation`                                                                                                                             |
| `FolioPaymentIntegrationTest` (MySQL thật)         | 16/19 pass     | Pass: `checkOut_conNo_biChan`, `checkOut_sauQuyetToan_thanhCong`, `checkOut_khongPhaiChuDon_403`, `folio_quyetToan_duLieuDb`, `folio_triggerChanUpdate`, `folio_triggerChanDelete` |
|                                                       | **Fail** | `checkOut_chuaCoFolio_vanPhaiChan` — check-out không bị chặn (lỗi A)                                                                                                                    |
|                                                       | **Fail** | `folio_moMoi_responseCoTienPhong` — mong đợi 1.080.000, nhận 0 (lỗi C)                                                                                                                  |
|                                                       | **Fail** | `folio_quyetToan_responseBaoDuNoBangKhong` — mong đợi 0, nhận 1.080.000 (lỗi C)                                                                                                         |

### 10.10 Lỗi và điểm cần lưu ý (chưa sửa)

| Mã | Mức          | Vấn đề                                                                                                                                                                                                                                                                                                                                                                                                                   | Bằng chứng                                   |
| --- | ------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------- |
| A   | **Cao** | **Đơn còn nợ nhưng chưa có folio thì check-out vẫn lọt.** Bước 4 mở folio ngay trong transaction check-out. Dòng giao dịch được ghi bằng **native SQL**, còn `so_khach.transactions` đang nằm trong persistence context là list rỗng, không nạp lại, nên dư nợ đọc ra = 0. Xảy ra khi check-in lỗi lúc mở folio (lỗi bị nuốt) hoặc dữ liệu cũ chưa có folio      | Test `checkOut_chuaCoFolio_vanPhaiChan` fail |
| B   | **Cao** | **Quyết toán xong mà khách vẫn ở thì đơn bị kẹt.** `autoCreateFolioForCheckedInBooking()` trả về cả folio `CLOSED`, nên `ghiNoPhong()` (gộp bill nhà hàng) và `confirmBooking()` (tour ghi vào phòng) vẫn ghi nợ vào folio đã đóng. Sau đó check-out bị chặn vì dư nợ > 0, mà quyết toán lại thì báo "đã đóng". Room service không bị vì đòi folio `OPEN` | Đọc code, chưa tái hiện                   |
| C   | Trung bình   | **Response sau khi mở folio / quyết toán trả số cũ** (cùng nguyên nhân với A). Trang Folio không bị ảnh hưởng vì FE tải lại danh sách; client khác tin response thì sai                                                                                                                                                                                                                          | 2 test fail ở mục 10.9                       |
| D   | **Cao** | **Quyết toán không kiểm tra tiền đã về.** "Xác nhận đã thanh toán" ghi CREDIT đủ dư nợ chỉ theo lời lễ tân; không có dòng `thanh_toan`, không lưu hình thức thu. QR quyết toán dùng nội dung `FO-...` nên webhook SePay không nhận ra                                                                                                                                          | Đọc code                                     |
| E   | Trung bình   | **FNB_STAFF được `post-charge` cả chiều CREDIT / PAYMENT với số tiền bất kỳ**, tức là giảm nợ của khách mà không ai duyệt                                                                                                                                                                                                                                                                        | `@PreAuthorize` trong `FolioController`    |
| F   | Trung bình   | **Check-out chỉ trả phòng của `details.get(0)`.** Đơn nhiều phòng thì các phòng còn lại vẫn `OCCUPIED` (check-in thì gán đủ tất cả phòng)                                                                                                                                                                                                                                                    | Đọc code                                     |
| G   | Trung bình   | **QR quyết toán lấy tài khoản từ hằng số FE** (`constants/payment.constants.ts` `BANK_TRANSFER_INFO`), không lấy cấu hình SePay ở backend như mục 3 — đổi tài khoản nhận tiền thì phải sửa 2 nơi. Tiêu đề / mô tả modal vẫn là "Thanh toán đặt phòng... hệ thống tự cập nhật sau vài giây", không đúng với luồng này                                            | Đọc code                                     |
| H   | Thấp         | **`try/catch` khi mở folio lúc check-in có thể không cứu được check-in.** `autoCreateFolioForCheckedInBooking()` có `@Transactional` và tham gia transaction của check-in; ném `RuntimeException` qua proxy sẽ đánh dấu rollback-only, nên commit check-in sẽ lỗi (theo cơ chế mặc định của Spring)                                                                                 | Đọc code, chưa tái hiện                   |
| I   | Thấp         | **`GET` có ghi DB:** `GET /api/folio/admin/all` và `GET /api/folio/booking/{id}` có thể tạo folio. `layTatCaFolioAdmin()` còn `findAll()` toàn bảng `dat_phong` mỗi lần mở trang                                                                                                                                                                                                               | Đọc code                                     |
| J   | Thấp         | Check-out không đổi phòng sang `DIRTY`, không ghi `actual_check_out` / `checked_out_by`, không trả tồn kho khi trả sớm, không tạo hóa đơn, không audit log; dư nợ âm không có dòng `REFUND`                                                                                                                                                                                                   | Mục 10.5                                      |
