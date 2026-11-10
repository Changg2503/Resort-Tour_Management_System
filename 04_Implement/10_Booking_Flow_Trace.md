# Truy vết luồng code: Đặt phòng → Thanh toán → Lễ tân xác nhận → Check-in

> **Traceability:** UC06 (Tra cứu phòng), UC07 (Đặt phòng online), UC08 (Đặt phòng tại quầy), UC09 (Check-in)
> · BR-BIZ-11, BR-BIZ-12 (chống double booking), BR-BIZ-21 (phòng hỏng / ngừng hoạt động), BR-BIZ-22 (gán phòng vật lý khi check-in)
> · PAY-01, PAY-02, PAY-03, PAY-04, PAY-05, PAY-07, PAY-10, PAY-12, PAY-14
>
> Tài liệu ghi theo **tên hàm** (không ghi số dòng vì số dòng đổi liên tục). Muốn nhảy tới code: `Ctrl+Shift+F` tìm đúng tên hàm.

## 0. Quy ước chung: đọc 1 chức năng bất kỳ theo thứ tự này

```
FRONTEND                                                     BACKEND
Page (.tsx) → Hook (hooks/useXxx.ts) → Service FE ──HTTP──► Controller → ServiceImpl (logic) → Repository → MySQL
              (state + xử lý UI)      (services/xxxService.ts)  (chỉ nhận/trả)  (nghiệp vụ, transaction)  (query)
```

| Lớp         | Thư mục                         | Vai trò                                                                               | Khi review hỏi...      |
| ----------- | ------------------------------- | ------------------------------------------------------------------------------------- | ---------------------- |
| Page        | `frontend/src/page/`            | Giao diện, ghép component                                                             | "Màn hình này ở đâu?"  |
| Hook        | `frontend/src/hooks/`           | State, validate phía client, gọi service                                              | "Bấm nút thì chạy gì?" |
| Service FE  | `frontend/src/services/`        | Khai báo URL API                                                                      | "Gọi API nào?"         |
| `http.ts`   | `frontend/src/services/http.ts` | Axios chung, interceptor gắn token, `baseURL=/api` (vite proxy sang `localhost:8080`) | "Token gắn ở đâu?"     |
| Controller  | `backend/.../controller/`       | Map URL, phân quyền `@PreAuthorize`                                                   | "API này ai được gọi?" |
| ServiceImpl | `backend/.../service/impl/`     | **Toàn bộ logic nghiệp vụ**, `@Transactional`                                         | "Logic xử lý ở đâu?"   |
| Repository  | `backend/.../repository/`       | Query DB (JPA / native SQL)                                                           | "Ghi vào bảng nào?"    |

**Mẹo tìm nhanh:** biết URL → tìm URL trong `services/*.ts` (FE) và trong `controller/` (BE). Biết tên bảng → tìm trong `repository/` hoặc `entity/`.

---

## 1. Khách xem danh sách phòng (UC06)

| #   | File                                                 | Hàm                                          | Làm gì                                                                                |
| --- | ---------------------------------------------------- | -------------------------------------------- | ------------------------------------------------------------------------------------- |
| 1   | `frontend/src/page/Rooms.tsx` (route `/rooms`)       | —                                            | Ô tìm kiếm + danh sách `RoomCard`                                                     |
| 2   | `frontend/src/hooks/useRooms.ts`                     | `load()`                                     | Gom filter + khoảng ngày `checkIn/checkOut`                                           |
| 3   | `frontend/src/services/hangPhongService.ts`          | `filter()`                                   | `POST /api/hang-phong/filter?checkIn=&checkOut=`                                      |
| 4   | `backend/.../controller/HangPhongController.java`    | `filter()`                                   | Nhận request                                                                          |
| 5   | `backend/.../service/impl/HangPhongServiceImpl.java` | `filterHangPhong()` → `enrichAvailability()` | Lọc, phân trang, gắn `soPhongTrong` cho từng hạng                                     |
| 6   | `backend/.../repository/TonKhoPhongRepository.java`  | `findAvailabilityByRange()`                  | **1 câu SQL** cho cả trang: `MIN(allotment - sold)` qua các đêm `[checkIn, checkOut)` |

→ `RoomCard` (`components/room/RoomCard.tsx`) dùng `soPhongTrong` để khóa nút "Chọn" khi hết phòng.
`useRooms.getRemainingRooms()` trừ đi số slot khác đã chọn cùng hạng → khách không chọn quá số phòng còn lại.

---

## 2. Khách tạo đơn (UC07) — bước quan trọng nhất

### 2.1 Frontend

| #   | File                                                     | Hàm                        | Làm gì                                                                                                                                                                |
| --- | -------------------------------------------------------- | -------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | `hooks/useRooms.ts`                                      | `handleContinue()`         | Trình duyệt còn đơn chờ thanh toán (`readPendingPayment()`) → chặn, báo "Vui lòng thanh toán hoá đơn cũ". Không thì lưu phòng đã chọn, chuyển sang `/booking/payment` |
| 2   | `page/BookingPayment.tsx` + `hooks/useBookingPayment.ts` | `handleSubmitBooking()`    | Chặn đơn chờ thêm lần nữa, validate form, mở `BookingReviewModal` để khách xem lại                                                                                    |
| 3   | `hooks/useBookingPayment.ts`                             | `handleProceedToPayment()` | Khách bấm "Thanh toán" trong modal xem lại → gọi API tạo đơn; thành công thì mở `BookingPaymentModal` (mục 3)                                                         |
| 4   | `services/datPhongService.ts`                            | `taoDatPhong()`            | `POST /api/dat-phong`, body có `hangPhongIds: [...]` — **mỗi phần tử = 1 phòng**                                                                                      |

### 2.2 Backend

| #   | File                                    | Hàm                                       |
| --- | --------------------------------------- | ----------------------------------------- |
| 5   | `controller/DatPhongController.java`    | `taoDatPhong()`                           |
| 6   | `service/impl/DatPhongServiceImpl.java` | `taoDatPhong()` → `taoDatPhongInternal()` |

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

| Chạy ở đâu                   | Việc gì                                                                                                    | Bao lâu 1 lần                                                                    | Cấu hình ở đâu                                           |
| ---------------------------- | ---------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------- | -------------------------------------------------------- |
| FE `SepayPaymentPanel`       | Đọc trạng thái trong DB: `GET /api/thanh-toan/{code}`                                                      | **3 giây** (lần đầu sau 3s kể từ khi mở QR)                                      | `POLL_INTERVAL_MS = 3000`                                |
| FE `SepayPaymentPanel`       | Nhờ backend hỏi SePay: `POST /api/thanh-toan/{code}/kiem-tra` — **thay cho** lần GET đúng nhịp đó          | **15 giây** (lần poll thứ 5, 10, 15...)                                          | `SEPAY_PULL_EVERY_N_POLLS = 5`                           |
| FE nút "Tôi đã chuyển khoản" | Cũng gọi `POST .../kiem-tra`, sau đó khóa nút                                                              | Theo lần bấm, khóa **5 giây**                                                    | `CHECK_COOLDOWN_MS = 5000`                               |
| FE `SepayPaymentPanel`       | Đếm ngược thời gian giữ chỗ trên màn hình (không gọi API)                                                  | 1 giây                                                                           | Tính từ `expiresAt` backend trả về                       |
| FE `PendingPaymentBanner`    | **Không poll.** Chỉ `GET /api/thanh-toan/{code}` 1 lần khi tải trang / có đơn chờ mới / khách quay lại tab | Theo sự kiện                                                                     | `visibilitychange`                                       |
| BE `SepayApiClient`          | Cache kết quả gọi SePay, dùng chung **toàn backend** (không tính riêng từng khách)                         | Tối đa **1 lần gọi SePay / 5 giây**                                              | `CACHE_TTL_MS = 5_000`                                   |
| BE `SepayApiClient`          | Timeout khi gọi SePay                                                                                      | Kết nối 5s, đọc 10s                                                              | `setConnectTimeout`, `setReadTimeout`                    |
| BE `PaymentExpiryScheduler`  | Hủy các thanh toán quá hạn                                                                                 | **60 giây**, tính từ lúc lần trước chạy xong; lần đầu sau 30s từ khi khởi động   | `@Scheduled(fixedDelay = 60_000, initialDelay = 30_000)` |
| BE                           | Thời gian giữ chỗ chờ thanh toán                                                                           | **8 phút** từ `thanh_toan.created_at`                                            | `app.payment.hold-minutes: 8`                            |
| BE `RateLimitFilter`         | Giới hạn `POST /kiem-tra`, `/huy`, `/api/dat-phong`, `/api/tra-cuu-don` (chung bộ đếm với `/api/auth/*`)   | **100 request / phút / IP**, quá thì 429. `GET` trạng thái **không** bị giới hạn | `auth-requests-per-minute: 100`                          |

**Một tab mở QR gọi bao nhiêu request?** Mỗi phút 16 `GET` + 4 `POST kiem-tra`. Trọn 8 phút khoảng 128 `GET` + 32 `POST`. Trình duyệt có thể làm chậm timer khi tab bị ẩn nên số thực tế có thể ít hơn.

**Khách chuyển xong bao lâu thì màn hình đổi?** (tính từ lúc SePay đã ghi nhận giao dịch)

| Tình huống                                         | Thời gian                                                                                                |
| -------------------------------------------------- | -------------------------------------------------------------------------------------------------------- |
| Có webhook (production, hoặc localhost dùng ngrok) | **≤ 3 giây** — webhook ghi DB, lần `GET` kế tiếp thấy ngay                                               |
| Không có webhook (localhost không ngrok)           | **≤ khoảng 20 giây** — tối đa 15s chờ tới lần `kiem-tra` kế tiếp, cộng tối đa 5s nếu gặp cache cũ        |
| Không có webhook, khách bấm nút                    | Ngay sau khi API trả về nếu cache đã có giao dịch; không thì báo "Chưa nhận được tiền" và bấm lại sau 5s |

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

| API                                    | Ai gọi                                            | Đăng nhập?                                                                              | Làm gì                                                                                         |
| -------------------------------------- | ------------------------------------------------- | --------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| `POST /api/dat-phong`                  | FE, 1 lần khi tạo đơn                             | Không                                                                                   | Tạo đơn + trả QR                                                                               |
| `GET /api/thanh-toan/{code}`           | FE poll 3s                                        | Không — `paymentCode` ngẫu nhiên đóng vai trò "vé", response không có tên / email / SĐT | Chỉ đọc DB, **không** hỏi SePay                                                                |
| `POST /api/thanh-toan/{code}/kiem-tra` | FE poll 15s + nút "Tôi đã chuyển khoản"           | Không                                                                                   | Hỏi SePay rồi xác nhận nếu khớp. Đã có kết quả (không còn `INITIATED`) thì không gọi SePay nữa |
| `POST /api/thanh-toan/{code}/huy`      | Link "Bỏ đơn này"                                 | Không                                                                                   | Khách bỏ đơn chưa trả tiền (PAY-14)                                                            |
| `POST /api/thanh-toan/sepay`           | "Đặt chỗ của tôi" (`MyBookings` → `PaymentModal`) | **Có** — chủ đơn hoặc nhân viên                                                         | Lấy lại QR cho đơn đang chờ                                                                    |
| `POST /api/tra-cuu-don`                | Trang tra cứu (`BookingLookup`)                   | Không — cần đúng mã đơn + email                                                         | Tra đơn, đơn `PENDING` thì trả kèm `paymentCode` (PAY-10)                                      |
| `POST /api/webhooks/sepay`             | **Máy chủ SePay** gọi vào                         | Không JWT — dùng header `Authorization: Apikey {SEPAY_WEBHOOK_API_KEY}`                 | Báo có tiền vào                                                                                |

Backend / trình duyệt gọi ra SePay:

| API của SePay                                                                   | Ai gọi                                                             | Ghi chú                                                                          |
| ------------------------------------------------------------------------------- | ------------------------------------------------------------------ | -------------------------------------------------------------------------------- |
| `GET https://my.sepay.vn/userapi/transactions/list?account_number=...&limit=50` | `SepayApiClient`, header `Authorization: Bearer {SEPAY_API_TOKEN}` | Chỉ để pull. Lỗi mạng / chưa cấu hình → trả danh sách rỗng, không báo lỗi lên FE |
| `https://qr.sepay.vn/img?acc=&bank=&amount=&des=`                               | Thẻ `<img>` trên trình duyệt (`BankTransferDetails`)               | Ảnh QR. `des` = `paymentCode`                                                    |

Các trường chính trong `ThanhToanResponse`: `paymentCode`, `status`, `bookingStatus`, `amount`, `bookingCode`, `qrUrl`, `bankCode`, `accountNumber`, `accountHolder`, `expiresAt`, `paidAt`, `testMode`. `expiresAt` không lưu trong DB mà tính khi trả về: `created_at + hold-minutes`.

### 3.4 Bước 1 — Hiện QR

| #   | File                                                      | Hàm                                      | Làm gì                                                           |
| --- | --------------------------------------------------------- | ---------------------------------------- | ---------------------------------------------------------------- |
| 1   | `page/BookingPayment.tsx`                                 | `BookingPaymentModal`                    | Mở modal sau khi tạo đơn thành công                              |
| 2   | `components/booking/accommodation/BookingPaymentStep.tsx` | —                                        | Truyền `booking.payment` vào panel                               |
| 3   | `components/payment/SepayPaymentPanel.tsx`                | `savePendingPayment()` trong `useEffect` | Lưu mã vào localStorage để lỡ đóng tab vẫn mở lại được (mục 3.9) |
| 4   | `components/common/BankTransferDetails.tsx`               | —                                        | Hiện ảnh QR, số tài khoản, số tiền, nội dung chuyển khoản        |

### 3.5 Bước 2 — Backend biết tiền về (2 đường)

**Đường push — webhook:** `controller/SepayWebhookController.java#receive()`

| Kiểm tra                                                                                      | Trả về                  |
| --------------------------------------------------------------------------------------------- | ----------------------- |
| Sai / thiếu API key (`SepayProperties.isValidWebhookAuthorization()`, so sánh hằng thời gian) | `401`                   |
| Body không phải JSON hợp lệ                                                                   | `400`                   |
| Hợp lệ → `ThanhToanServiceImpl.xuLyWebhook()`                                                 | `200 {"success": true}` |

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

| #   | Điều kiện                                                                | Xử lý                                                                           | Nghiệp vụ         |
| --- | ------------------------------------------------------------------------ | ------------------------------------------------------------------------------- | ----------------- |
| 1   | `gateway_txn_id` đã tồn tại (`SEPAY-{id}`)                               | Bỏ qua                                                                          | Chống xử lý trùng |
| 2   | `lockByPaymentCode()` — **khóa dòng** (`PESSIMISTIC_WRITE`); không có mã | Log, bỏ qua                                                                     |                   |
| 3   | Đang `FAILED` (đơn đã hết hạn / đã bỏ)                                   | `log.error`, **không** xác nhận, xử lý thủ công                                 | PAY-05            |
| 4   | Đang `CANCELLED` (đã thu tại quầy)                                       | `log.error`, thu trùng, hoàn tiền thủ công                                      | PAY-07            |
| 5   | Trạng thái khác `INITIATED` (đã `SUCCEEDED`)                             | Bỏ qua                                                                          | Idempotent        |
| 6   | Tiền nhận **<** số tiền cần thu                                          | Giữ `INITIATED`, log; hết hạn sẽ tự hủy. Các lần chuyển **không được cộng dồn** | PAY-04            |
| 7   | Tiền nhận **≥** số tiền cần thu                                          | `thanh_toan` → `SUCCEEDED`, lưu `gateway_txn_id`, `paid_at`, rồi xác nhận đơn   | PAY-01, PAY-02    |

Sau đó trong **cùng transaction**:

- `DatPhongServiceImpl.xacNhanDaThanhToan()`: `dat_phong` → `CONFIRMED`, `deposit_amount = estimated_total`.
- `auditLogService.log(PAYMENT_SUCCEEDED, ...)`.

**Email:** `BookingEmailServiceImpl.guiEmailDatPhongThanhCong()` đăng ký gửi **sau khi commit** và chạy async. Gửi mail lỗi chỉ ghi log, không rollback tiền; transaction rollback thì không có mail nào được gửi.

> **Webhook và pull chạy cùng lúc có xác nhận 2 lần không?** Không. Cả 2 đều xin khóa cùng 1 dòng; bên vào sau thấy đã `SUCCEEDED` nên dừng ở điều kiện 5. Job hết hạn và "Bỏ đơn" cũng khóa đúng dòng này, nên tiền về đúng lúc hết hạn thì chỉ 1 bên thắng.

### 3.7 Bước 4 — FE nhận kết quả

Panel dùng 2 hàm trong `components/payment/pendingPayment.ts`: `isPaymentSettled()` (đã có kết quả chưa) và `isBookingPaid()` (đã trả tiền chưa).

| `status`    | `bookingStatus` | Ý nghĩa                   | FE làm gì                                                    |
| ----------- | --------------- | ------------------------- | ------------------------------------------------------------ |
| `INITIATED` | `PENDING`       | Chưa có tiền              | Tiếp tục hiện QR và poll                                     |
| `SUCCEEDED` | `CONFIRMED`     | Đã nhận đủ tiền qua QR    | Dừng poll, xóa localStorage, gọi `onPaid`                    |
| `CANCELLED` | `CONFIRMED`     | Lễ tân đã thu tại quầy    | Như trên — vẫn coi là đã thanh toán                          |
| `FAILED`    | `CANCELLED`     | Hết hạn hoặc khách bỏ đơn | Dừng poll, xóa localStorage, gọi `onExpired` / `onCancelled` |

Trên trang đặt phòng, `onPaid` là `useBookingPayment.handlePaymentPaid()`: đóng modal, `setIsSuccess(true)`, xóa dữ liệu trong sessionStorage → hiện `BookingCheckoutSuccess`.

> `ThanhToanFactory.toResponse()` có **kiểm tra kép**: đơn đã `CONFIRMED` mà dòng thanh toán vẫn `INITIATED` thì trả về `CANCELLED`. Đây chỉ là đổi giá trị hiển thị trong response, không ghi xuống DB.

### 3.8 Nhánh không thành công

**Hết hạn (PAY-03):** `scheduler/PaymentExpiryScheduler.java#huyThanhToanQuaHan()` tìm dòng `INITIATED` có `created_at` quá 8 phút → `PaymentExpirer.expire()` → khóa dòng, `thanh_toan` → `FAILED` → `DatPhongServiceImpl.huyDoQuaHanThanhToan()` → `dat_phong` → `CANCELLED` + **trả lại toàn bộ phòng** (`traPhong()` → `TonKhoPhongRepository.traChoSoLuong()`). Lỗi ở 1 mã không chặn các mã còn lại, lần chạy sau thử lại.

> Job chạy 60s/lần nên **đơn thực tế có thể sống tới khoảng 9 phút**. Màn hình về 00:00 nhưng QR vẫn hiện đến khi job chạy, và `confirm()` không so `expiresAt`: tiền về trong khoảng này vẫn được xác nhận bình thường.

**Khách bỏ đơn (PAY-14):** link "Bỏ đơn này" → `POST .../huy` → `ThanhToanServiceImpl.huyDonChuaThanhToan()` → `PaymentExpirer.cancelByCustomer()`, xử lý giống hết hạn (`FAILED`, đơn `CANCELLED`, trả phòng). Đơn đã `SUCCEEDED` hoặc tiền vừa về đúng lúc bấm → `409`. Dự án không hỗ trợ hủy / hoàn tiền đơn đã thanh toán.

### 3.9 Khách lỡ đóng modal / tab — mở lại QR cũ

`SepayPaymentPanel` lưu `{paymentCode, bookingCode, loai, expiresAt}` vào localStorage key `pendingPayment`. Đơn cũ vẫn đang giữ phòng nên khách quay lại đúng QR đó, không tạo đơn mới.

| Cửa vào                                        | File                                                                     | API gọi trước khi mở QR                                  |
| ---------------------------------------------- | ------------------------------------------------------------------------ | -------------------------------------------------------- |
| Thanh nổi "Thanh toán tiếp" ở mọi trang public | `components/payment/PendingPaymentBanner.tsx` (gắn trong `PublicLayout`) | `GET /api/thanh-toan/{code}`                             |
| Nút "Mở lại mã QR" trên trang đặt phòng        | `page/BookingPayment.tsx`                                                | Không — dùng lại `pendingBooking` trong state            |
| Trang tra cứu đơn                              | `page/BookingLookup.tsx`                                                 | `POST /api/tra-cuu-don` rồi `GET /api/thanh-toan/{code}` |
| "Đặt chỗ của tôi" (có tài khoản)               | `page/MyBookings.tsx` → `components/payment/PaymentModal.tsx`            | `POST /api/thanh-toan/sepay`                             |

Cả 4 cửa đều dùng chung `SepayPaymentPanel`, nên polling giống hệt mục 3.1.

> **Đóng modal là dừng poll**, vì panel bị gỡ khỏi màn hình; lúc đó chỉ còn banner, mà banner không poll. Khi đó FE chỉ biết kết quả lúc khách quay lại tab, tải lại trang, hoặc mở lại QR.

### 3.10 Chế độ dev / demo

| Biến `backend/.env`         | Tác dụng                                                                                                                                                           | Lưu ý                                                               |
| --------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------- |
| `PAYMENT_MOCK_SUCCESS=true` | `kiem-tra` coi như đã nhận đủ tiền, không gọi SePay, vẫn đi qua `confirm()` với mã `MOCK-{code}`. Không cần bấm nút: **khoảng 15s sau khi mở QR là tự thành công** | Chỉ khai báo trong `application-dev.yml`, profile prod luôn `false` |
| `SEPAY_TEST_AMOUNT=2000`    | QR chỉ thu 2.000đ nhưng đơn vẫn tính đã trả đủ (`deposit_amount = estimated_total`), màn hình hiện cảnh báo chế độ thử nghiệm                                      | Production phải để `0`                                              |

Cấu hình webhook, ngrok, API token: xem `06_SePay_Integration_Guide.md` và `07_Ngrok_Guide.md`.

### 3.11 Điểm cần lưu ý (rút ra khi đọc code, chưa sửa, chưa tái hiện trên môi trường thật)

| Mức        | Vấn đề                                                                                                                                                                                                                                                                         | Hậu quả                                                                                                                                                       |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Cao        | **Tiền về muộn / thu trùng chỉ có `log.error`** (điều kiện 3, 4 mục 3.6), không ghi DB, không báo cho admin                                                                                                                                                                    | Khách mất tiền mà không ai biết nếu không đọc log                                                                                                             |
| Cao        | **2 đồng hồ 8 phút độc lập.** `BOOKING_TIMEOUT_SECONDS` của trang đặt phòng tính từ lúc **mở trang**, QR tính từ lúc **tạo đơn**, và timer trang không dừng khi đã có QR                                                                                                       | Khách điền form 5 phút rồi mới tạo đơn: sau 3 phút `BookingTimeoutModal` đã hiện trong khi QR còn 5 phút. Đơn vẫn giữ và mở lại được qua banner               |
| Trung bình | **Không webhook + khách đóng modal:** không còn ai gọi `kiem-tra`                                                                                                                                                                                                              | Khách đã chuyển tiền nhưng không mở lại QR thì job hủy đơn khi hết hạn, rơi vào PAY-05. Production có webhook nên không bị, trừ khi webhook lỗi               |
| Trung bình | **`kiemTraQuaSepay()` `break` ngay giao dịch khớp mã đầu tiên**, kể cả khi nó thiếu tiền                                                                                                                                                                                       | Khách chuyển thiếu rồi chuyển bù đủ: đường pull có thể chỉ thấy giao dịch thiếu, tùy thứ tự SePay trả về. Đường webhook không bị vì mỗi giao dịch xử lý riêng |
| Trung bình | **`PendingPaymentBanner` xóa nhắc nhở khi gặp mọi lỗi** (`.catch(() => clearPendingPayment())`), kể cả lỗi mạng tạm thời                                                                                                                                                       | Mất thanh nhắc dù đơn còn giữ phòng; khách vẫn vào được Tra cứu đơn                                                                                           |
| Thấp       | **Thu tại quầy không khóa dòng `thanh_toan`** như `confirm()`                                                                                                                                                                                                                  | Khách chuyển khoản đúng lúc lễ tân thu tiền: có thể có 2 dòng `SUCCEEDED` cho 1 đơn                                                                           |
| Thấp       | **Pull chỉ xem 50 giao dịch gần nhất** của tài khoản                                                                                                                                                                                                                           | Tài khoản nhiều giao dịch thì giao dịch cũ có thể trôi khỏi danh sách; webhook không bị                                                                       |
| Thấp       | **Comment / tài liệu cũ:** `SepayApiClient` ghi "chỉ gọi khi khách bấm" (giờ còn poll 15s); `huyDoQuaHanThanhToan` ghi "khách không tự hủy" (đã có PAY-14); `PaymentConfirmer` ghi email "tích hợp sau" (đã gửi); `06_SePay_Integration_Guide.md` ghi giữ chỗ 15' (thực tế 8') | Dễ đọc nhầm khi review                                                                                                                                        |

---

## 4. Lễ tân xem danh sách đơn (UC08)

| #   | File                                                                  | Hàm                       | Làm gì                                                                  |
| --- | --------------------------------------------------------------------- | ------------------------- | ----------------------------------------------------------------------- |
| 1   | `frontend/src/page/admin/DatPhongPage.tsx` (route `/admin/dat-phong`) | `loadData()`              |                                                                         |
| 2   | `services/datPhongService.ts`                                         | `layTatCaDatPhongAdmin()` | `GET /api/dat-phong/admin/all?page=&size=&search=&status=`              |
| 3   | `controller/DatPhongController.java`                                  | `layTatCaDatPhongAdmin()` | `@PreAuthorize` RECEPTIONIST / MANAGER / ADMIN                          |
| 4   | `service/impl/DatPhongServiceImpl.java`                               | `layTatCaDatPhongAdmin()` | Dựng `Specification` lọc → `datPhongRepository.findAll(spec, pageable)` |

---

## 5. Lễ tân thu tiền tại quầy (PAY-07)

| #   | File                                    | Hàm                         | Làm gì                                                                                                                                                                                                                                  |
| --- | --------------------------------------- | --------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | `page/admin/DatPhongPage.tsx`           | `handleConfirmBooking()`    |                                                                                                                                                                                                                                         |
| 2   | `services/datPhongService.ts`           | `xacNhanThanhToanTaiQuay()` | `POST /api/dat-phong/admin/{id}/xac-nhan?method=CASH`                                                                                                                                                                                   |
| 3   | `controller/DatPhongController.java`    | `xacNhanThanhToanTaiQuay()` |                                                                                                                                                                                                                                         |
| 4   | `service/impl/DatPhongServiceImpl.java` | `xacNhanThanhToanTaiQuay()` | ① `ThanhToanFactory.ghiNhanThuTaiQuay()` → 1 dòng `thanh_toan` `SUCCEEDED` ② `ThanhToanRepository.cancelPendingPaymentsOfBooking()` → QR cũ thành `CANCELLED` ③ `dat_phong` → `CONFIRMED` ④ audit log + email                           |
| 5   | Tab của khách                           |                             | **Đang mở QR:** `SepayPaymentPanel` thấy `bookingStatus = CONFIRMED` ở lần poll kế tiếp (≤ 3s) → đóng QR, hiện "Đặt phòng thành công". **Đã đóng QR:** `PendingPaymentBanner` chỉ biết khi khách quay lại tab / tải lại trang (mục 3.9) |

**Đặt phòng tại quầy (walk-in):** `page/admin/DatPhongTaiQuayPage.tsx` + `hooks/useDatPhongTaiQuay.ts` → `POST /api/dat-phong/admin/walk-in` → cùng hàm `taoDatPhongInternal()` ở mục 2 (tham số `donOnline = false`: không tạo QR, không bắt buộc email). Vì không có dòng `thanh_toan` nên job hết hạn ở mục 3.8 không quét đơn này.

---

## 6. Check-in — gán phòng vật lý (UC09, BR-BIZ-22)

| #   | File                                      | Hàm                 | Làm gì                                                                                                                                                                                                                |
| --- | ----------------------------------------- | ------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | `page/admin/CheckInBookingOnlinePage.tsx` | dropdown chọn phòng | Chỉ liệt kê phòng **đang hoạt động + còn trống** (`lib/phong.ts#isPhongCoTheGan`)                                                                                                                                     |
| 2   | `services/datPhongService.ts`             | `checkInLuuTru()`   | `POST /api/dat-phong/admin/{id}/check-in`                                                                                                                                                                             |
| 3   | `controller/DatPhongController.java`      | `checkIn()`         |                                                                                                                                                                                                                       |
| 4   | `service/impl/DatPhongServiceImpl.java`   | `checkInLuuTru()`   | Kiểm tra ngày nhận phòng → `assertPhongCoTheGan()` (phòng phải `IN_SERVICE` + `VACANT`) → gán `chi_tiet_dat_phong.phong_id` → phòng `OCCUPIED` → lưu khai báo lưu trú (CCCD mã hóa) → đơn `CHECKED_IN` → tự tạo folio |

Đổi phòng khi đang ở: `doiPhongLuuTru()` — cũng gọi `assertPhongCoTheGan()`.

> Frontend lọc chỉ để **hiển thị** cho tiện; chốt chặn thật là `assertPhongCoTheGan()` ở backend (gọi API trực tiếp vẫn bị chặn).

---

## 7. Quản lý trạng thái phòng → đồng bộ tồn kho (BR-BIZ-21)

Phòng **hỏng hóc** (`OUT_OF_ORDER`) hoặc **ngừng hoạt động** (`OUT_OF_SERVICE`) thì không bán được → số phòng có thể bán của hạng phải giảm theo.

| #   | File                                                                      | Hàm                                                                              | Làm gì                                                                                |
| --- | ------------------------------------------------------------------------- | -------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------- |
| 1   | `page/admin/PhongPage.tsx` → `components/admin/room/PhongStatusModal.tsx` |                                                                                  | Đổi trạng thái vận hành                                                               |
| 2   | `controller/PhongController.java`                                         |                                                                                  | `PATCH /api/phong/{id}/trang-thai`                                                    |
| 3   | `service/impl/PhongServiceImpl.java`                                      | `updateTrangThai()` (+ `createPhong`, `updatePhong` khi đổi hạng, `deletePhong`) | Lưu phòng → `dongBoTonKho()`                                                          |
| 4   | `repository/TonKhoPhongRepository.java`                                   | `dongBoAllotment()`                                                              | Các đêm từ hôm nay: `allotment = GREATEST(sold, số phòng IN_SERVICE)`                 |
| 5   |                                                                           | `countDemDaBanVuotSoPhong()`                                                     | Đã bán nhiều hơn số phòng còn hoạt động → trả kèm cảnh báo cho lễ tân sắp xếp lại đơn |

Khi backend khởi động: `config/TonKhoPhongSyncRunner.java` chạy `dongBoAllotmentTatCa()` 1 lần để sửa dữ liệu tồn kho đã lệch từ trước.

---

## 8. Bảng DB liên quan

| Bảng                 | Ý nghĩa                                                                                                                                                                                                      | Ghi ở bước |
| -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ---------- |
| `hang_phong`         | Hạng phòng (giá, VAT, sức chứa)                                                                                                                                                                              | —          |
| `phong`              | Phòng vật lý: `occupancy_status`, `housekeeping_status`, `service_status`                                                                                                                                    | 6, 7       |
| `ton_kho_phong`      | (hạng, ngày) → `allotment` (bán được), `sold` (đã bán)                                                                                                                                                       | 2, 3, 7    |
| `dat_phong`          | Đơn đặt: status `PENDING → CONFIRMED → CHECKED_IN → CHECKED_OUT` (hoặc `CANCELLED` / `NO_SHOW`)                                                                                                              | 2, 3, 5, 6 |
| `chi_tiet_dat_phong` | Mỗi dòng = 1 phòng của đơn; `phong_id` gán khi check-in                                                                                                                                                      | 2, 6       |
| `thanh_toan`         | Giao dịch: `INITIATED` → `SUCCEEDED` (đã nhận đủ) / `FAILED` (hết hạn hoặc khách bỏ đơn) / `CANCELLED` (QR bị bỏ vì đã thu tại quầy). `gateway_txn_id` chống xử lý trùng, `gateway_response` lưu webhook gốc | 2, 3, 5    |
| `khai_bao_luu_tru`   | Khai báo lưu trú (CCCD mã hóa AES)                                                                                                                                                                           | 6          |

---

## 9. Test chứng minh

`backend/src/test/java/com/dev/backend/service/impl/DatPhongInventoryIntegrationTest.java` (chạy trên MySQL local):

```
cd 05_Development/backend
.\mvnw.cmd test "-Dtest=DatPhongInventoryIntegrationTest"
```

| Nhóm                         | Test tiêu biểu                                                                                                                               |
| ---------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| Đặt quá số lượng             | `taoDatPhong_motDonVuotSoPhong_conflict`, `taoDatPhong_donSauKhiHetPhong_conflict`, `taoDatPhong_trungMotDemHetPhong_conflict`               |
| Trả phòng                    | `huyDoQuaHanThanhToan_traLaiDuSoPhong`, `huyDoQuaHanThanhToan_xongDatLaiDuoc`                                                                |
| Phòng hỏng / ngừng hoạt động | `ngungHoatDongPhong_giamAllotment_chanDatQua`, `hongHocPhong_giamAllotment_suaXongTangLai`, `ngungHoatDongPhong_daBanHet_canhBaoVuotSoPhong` |
| Check-in                     | `checkIn_phongNgungHoatDong_biTuChoi`, `checkIn_phongDangCoKhach_biTuChoi`                                                                   |

**Test luồng thanh toán** (mục 3) — unit test backend, lần chạy 2026-11-04: 52/52 pass:

```
cd 05_Development/backend
.\mvnw.cmd test "-Dtest=PaymentConfirmerTest,PaymentExpirerTest,ThanhToanFactoryTest,ThanhToanServiceImplTest,PaymentExpirySchedulerTest"
```

| Nhóm               | Test tiêu biểu                                                                                                 |
| ------------------ | -------------------------------------------------------------------------------------------------------------- |
| Chốt tiền          | `duTienDonPhong_xacNhanVaGhiAudit`, `chuyenThieu_giuInitiated`, `chuyenDu_vanXacNhan`                          |
| Chống xử lý trùng  | `giaoDichDaXuLy_boQua`, `trangThaiKhongPhaiInitiated_khongXacNhan`                                             |
| Webhook            | `webhook_hopLe_xacNhan`, `webhook_tienRa_boQua`, `webhook_khongCoMa_boQua`                                     |
| Pull qua SePay API | `kiemTra_coGiaoDichKhop_xacNhan`, `kiemTra_daThanhToan_khongGoiSepay`, `kiemTra_cheDoMock_xacNhanQuaConfirmer` |
| Khách bỏ đơn       | `boDon_thanhCong`, `boDon_daThanhToan_409`, `boDon_tienVuaVe_409`                                              |

Các test này chỉ kiểm tra backend. Polling phía FE và chu kỳ của job (3s / 15s / 60s) chưa được test tự động — số liệu ở mục 3.1 lấy từ hằng số trong code.
