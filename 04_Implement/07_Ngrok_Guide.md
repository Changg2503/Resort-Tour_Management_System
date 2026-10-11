# HƯỚNG DẪN CHẠY NGROK CHO WEBHOOK SEPAY

> Dùng khi chạy dự án trên máy cá nhân (localhost) mà muốn SePay **tự gọi webhook** về backend để xác nhận thanh toán.
> Không có ngrok vẫn demo được: màn QR tự hỏi SePay API mỗi ~15 giây, hoặc khách bấm **"Tôi đã chuyển khoản"** (xem `06_SePay_Integration_Guide.md` §8).

---

## 1. Chạy ngrok cho frontend hay backend?

**Backend (cổng 8080).** SePay gọi webhook `POST /api/webhooks/sepay` thẳng vào backend, server với server. Frontend vẫn chạy `http://localhost:5173` như bình thường, không cần mở ra ngoài.

```
App ngân hàng ──► SePay ──(webhook)──► https://xxxx.ngrok-free.app ──► ngrok ──► localhost:8080 (Spring Boot)
                                                                                          ▲
Trình duyệt (localhost:5173) ── polling trạng thái 3s ───────────────────────────────────┘
```

---

## 2. Cài đặt (làm 1 lần)

1. Đăng ký tài khoản miễn phí tại https://ngrok.com → đăng nhập Dashboard.
2. Cài ngrok trên Windows, chọn **một** cách:
   - `winget install ngrok.ngrok`
   - hoặc tải file zip ở Dashboard → **Getting Started → Setup & Installation**, giải nén `ngrok.exe` vào một thư mục rồi thêm thư mục đó vào `PATH`.
3. Kiểm tra: `ngrok version`
4. Gắn authtoken. Token nằm ở Dashboard → **Your Authtoken**:
   ```powershell
   ngrok config add-authtoken <AUTHTOKEN_CỦA_BẠN>
   ```
   Authtoken là bí mật của từng người, **không commit, không gửi vào nhóm chat**.

---

## 3. Mỗi lần demo

### Bước 1: chạy backend
Chạy Spring Boot như bình thường (IntelliJ hoặc `./mvnw spring-boot:run`), đợi log có dòng `Started BackendApplication`.

### Bước 2: mở tunnel tới cổng 8080
Mở một terminal **riêng** (để nguyên, không tắt):
```powershell
ngrok http 8080
```
Màn hình ngrok hiện dòng:
```
Forwarding   https://a1b2-113-161-xx-xx.ngrok-free.app -> http://localhost:8080
```
Copy địa chỉ `https://….ngrok-free.app`.

> Bản miễn phí có **1 domain tĩnh** (Dashboard → **Domains**). Dùng domain này thì URL không đổi giữa các lần chạy, khỏi phải sửa webhook trên SePay mỗi lần:
> ```powershell
> ngrok http --url=<ten-domain>.ngrok-free.app 8080
> ```
> Bản ngrok cũ dùng cờ `--domain=` thay cho `--url=`. Nếu cờ báo lỗi thì chạy `ngrok http --help` để xem đúng tên cờ.

### Bước 3: khai báo webhook trên SePay
my.sepay.vn → **Tích hợp WebHooks** → sửa (hoặc thêm) webhook:

| Trường | Giá trị |
|---|---|
| Sự kiện | Có tiền vào |
| Gọi đến URL | `https://<địa-chỉ-ngrok>/api/webhooks/sepay` |
| Là webhook xác thực thanh toán | Có |
| Kiểu chứng thực | **API Key**, giá trị = `SEPAY_WEBHOOK_API_KEY` trong `backend/.env` |
| Content type | `application/json` |
| Bỏ qua nếu nội dung không có Code thanh toán | Chỉ bật **Có** khi đã cấu hình *Công ty → Cấu hình chung → Cấu trúc mã thanh toán* (tiền tố `PN`, 8 ký tự). Chưa cấu hình mà bật thì SePay **không gửi webhook** |

### Bước 4: kiểm tra tunnel thông
```powershell
curl.exe -i -X POST https://<địa-chỉ-ngrok>/api/webhooks/sepay -H "Content-Type: application/json" -d "{}"
```
Kết quả mong đợi: `HTTP/1.1 401` (sai/thiếu API key). Như vậy request **đã tới được backend**. Nếu ra `404`/`502` thì xem mục 5.

### Bước 5: thanh toán thử
1. Đặt phòng hoặc tour trên web, đi tới màn QR.
2. Quét QR chuyển khoản. **Giữ nguyên nội dung** `PNxxxxxxxx` và **đúng số tiền** trên QR. Chuyển thiếu thì hệ thống không xác nhận.
   - Muốn test bằng 2.000đ: thêm `SEPAY_TEST_AMOUNT=2000` vào `backend/.env` rồi chạy lại backend. QR sẽ chỉ thu 2.000đ nhưng đơn vẫn được tính là trả đủ. **Nhớ đổi về `0` khi nộp bài hoặc deploy.**
3. Vài giây sau màn hình tự chuyển sang "Thanh toán thành công".

### Theo dõi request
- **ngrok Inspector**: mở http://127.0.0.1:4040 để xem từng request SePay gửi tới, gồm body, response và nút **Replay** để gửi lại.
- **SePay**: menu **Nhật ký WebHooks** xem SePay đã gọi chưa và backend trả gì.
- **Backend log**: tìm `SePay` (ví dụ `đã xác nhận thanh toán`, `chuyển thiếu`, `không tìm thấy mã thanh toán`).

---

## 4. Muốn mở cả frontend cho người khác xem (tuỳ chọn)

Chỉ cần khi muốn mở web trên điện thoại hoặc máy khác. Webhook **không** cần bước này.

1. Mở tunnel cho cổng 5173: `ngrok http 5173` (terminal thứ hai; tài khoản miễn phí có giới hạn số tunnel chạy đồng thời, kiểm tra trên Dashboard).
2. Vite mặc định từ chối host lạ. Thêm vào `vite.config.ts` → `server` (chỉ trên máy mình, **đừng commit**):
   ```ts
   allowedHosts: ['.ngrok-free.app'],
   ```
3. Frontend phải gọi API qua proxy `/api` của Vite. Nếu `frontend/.env` đang đặt `VITE_API_BASE_URL=http://localhost:8080/api` thì máy khác sẽ gọi vào `localhost` của chính nó và lỗi. Khi demo kiểu này, hãy bỏ biến đó để dùng mặc định `/api`.
4. Thêm URL ngrok của frontend vào CORS backend nếu cần: `APP_CORS_ALLOWED_ORIGINS=http://localhost:5173,https://<fe>.ngrok-free.app`.

---

## 5. Lỗi thường gặp

| Hiện tượng | Nguyên nhân / cách xử lý |
|---|---|
| `ERR_NGROK_4018` / yêu cầu authtoken | Chưa chạy `ngrok config add-authtoken` |
| `502 Bad Gateway` | Backend chưa chạy hoặc không chạy ở cổng 8080 |
| `404` | Sai đường dẫn, phải đúng `/api/webhooks/sepay` |
| `401` khi SePay gọi | Sai API Key (SePay gửi `Authorization: Apikey <key>`), kiểm tra `SEPAY_WEBHOOK_API_KEY`. Đổi `.env` thì phải chạy lại backend |
| SePay không gọi webhook | Đang bật "Bỏ qua nếu không có Code thanh toán" mà chưa cấu hình Cấu trúc mã thanh toán; hoặc URL webhook là địa chỉ ngrok cũ |
| Webhook 200 nhưng đơn không xác nhận | Chuyển thiếu tiền / sai nội dung / mã đã hết hạn giữ chỗ (8 phút). Xem log backend |
| URL đổi mỗi lần chạy | Dùng domain tĩnh miễn phí (mục 3, bước 2) |
| Trang cảnh báo "You are about to visit…" trên trình duyệt | Chỉ ảnh hưởng người mở bằng trình duyệt; SePay gọi server-to-server nên không bị chặn |

---

## 6. Checklist trước khi demo
- [ ] Backend đang chạy, log có `Started BackendApplication`
- [ ] `ngrok http 8080` đang chạy, curl kiểm tra trả `401`
- [ ] Webhook SePay trỏ đúng URL ngrok hiện tại + đúng API Key
- [ ] `SEPAY_TEST_AMOUNT` đúng ý (2000 khi test, 0 khi chạy thật)
- [ ] Đã mở http://127.0.0.1:4040 để theo dõi
