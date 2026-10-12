# HƯỚNG DẪN TÍCH HỢP SEPAY — THANH TOÁN 100% KHI ĐẶT PHÒNG & ĐẶT TOUR

> Dự án: PhucNguyen Resort & Tour Hub. Backend Spring Boot 4, Frontend React 19.
> Quy tắc nghiệp vụ mới: **không cọc**. Khách phải **thanh toán đủ 100%** giá trị dịch vụ qua SePay (VietQR) thì đơn đặt phòng / đặt tour mới được xác nhận.

---

## 0. Chọn SePay hay VNPay Sandbox?

| Tiêu chí               | SePay (VietQR + Webhook/API)                                                                                                                                           | VNPay Sandbox                                                                               |
| ------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| Lấy key                 | Đăng ký my.sepay.vn, liên kết TK ngân hàng thật, tự đặt API Key cho webhook, tạo API Token                                                                 | Đăng ký sandbox.vnpayment.vn/devreg, nhận`vnp_TmnCode` + `vnp_HashSecret` qua email |
| Tiền thật?             | Có (test chuyển 2.000đ)                                                                                                                                             | Không (thẻ test NCB)                                                                      |
| Chạy trên localhost    | Webhook cần**ngrok**. Không có ngrok thì backend tự gọi **SePay API** kiểm tra giao dịch (§8)                                                     | Được (Return URL redirect trình duyệt)                                                 |
| Độ phức tạp code     | **Thấp**: không cần ký/hash                                                                                                                                  | Trung bình: sắp xếp tham số, URL encode, HMAC-SHA512 (hay sai chữ ký)                 |
| Luồng UI                | Hiện QR tại chỗ, FE polling trạng thái                                                                                                                            | Redirect sang trang VNPay rồi quay về trang Return mới                                   |
| Khớp dự án hiện tại | **Rất khớp**: FE đã có `BankTransferDetails` (VietQR); `02_Third_Party_Integrations.md` và Screen Flow đã chốt SePay + `POST /api/webhooks/sepay` | Phải đổi Screen Flow, viết thêm trang Return                                           |

**Kết luận: với dự án này, SePay dễ làm hơn.** Nếu nhóm bắt buộc demo offline thì xem Phụ lục B (VNPay).

---

## 1. Quy tắc nghiệp vụ & các quyết định thiết kế

### 1.1. Quy tắc

| Mã    | Quy tắc                                                                                                                                                                                                                                                                                                                                                 |
| ------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| PAY-01 | Đặt phòng và đặt tour online phải**thanh toán 100%** (`dat_phong.estimated_total`, `dat_tour.unit_price × num_participants`). Không còn khái niệm cọc.                                                                                                                                                                           |
| PAY-02 | Đơn chỉ được coi là**đặt thành công** khi ở trạng thái `CONFIRMED`, tức là đã có bản ghi `thanh_toan` `SUCCEEDED` đủ tiền.                                                                                                                                                                                            |
| PAY-03 | Khi khách bấm thanh toán, đơn được tạo ở trạng thái`PENDING` (**chờ thanh toán**, giữ chỗ). Sau **15 phút** chưa nhận đủ tiền thì hệ thống tự hủy đơn và nhả phòng / nhả chỗ tour.                                                                                                                       |
| PAY-04 | Chuyển thiếu tiền thì không xác nhận. Đơn giữ`PENDING` cho tới khi hết hạn, lễ tân xử lý hoàn tiền thủ công.                                                                                                                                                                                                                      |
| PAY-05 | Tiền về**sau khi đơn đã hết hạn** thì không tự xác nhận (phòng có thể đã bán cho người khác). Ghi log, admin hoàn tiền thủ công.                                                                                                                                                                                         |
| PAY-06 | Tour**Charge to Room** (khách đang lưu trú) **không** qua SePay. Giữ luồng hiện tại: ghi nợ vào folio, trả lúc checkout.                                                                                                                                                                                                        |
| PAY-07 | Đơn tạo tại quầy (lễ tân) thanh toán tiền mặt/thẻ: lễ tân bấm "Xác nhận đã thu tiền", hệ thống ghi`thanh_toan` `CASH`/`CARD` `SUCCEEDED`.                                                                                                                                                                                   |
| PAY-08 | **Không bắt buộc tài khoản.** Khách có hoặc không có tài khoản đều đặt phòng, đặt tour và thanh toán online được. Đơn của khách không có tài khoản có `nguoi_dung_id = NULL`; `contact_email` và `contact_phone` là bắt buộc.                                                                           |
| PAY-09 | Thanh toán thành công thì hệ thống**gửi email xác nhận** (mã đơn, chi tiết, số tiền đã trả, link tra cứu) tới `contact_email`. Gửi lỗi **không** được làm hỏng giao dịch; ghi `nhat_ky_thong_bao` để gửi lại.                                                                                           |
| PAY-10 | Khách không có tài khoản tra cứu đơn bằng**mã đơn + email** (trang "Tra cứu đơn"). Hủy hoặc đổi đơn thì liên hệ lễ tân.                                                                                                                                                                                                  |
| PAY-11 | Trong thời gian lưu trú, dịch vụ phát sinh (F&B, room service, tour) được**ghi nợ vào folio của lượt lưu trú** (`so_khach` gắn với `dat_phong`, không gắn với tài khoản) và thanh toán khi checkout. Khách không có tài khoản thì **nhân viên** tạo order / ghi folio theo số phòng hoặc mã đơn. |

### 1.2. Vì sao vẫn tạo đơn `PENDING` trước khi trả tiền?

"Chỉ booking khi đã trả đủ tiền" **không có nghĩa** là chưa insert gì vào DB. Nếu chưa có bản ghi nào:

1. Không có mã nào để đưa vào nội dung chuyển khoản, nên tiền về không biết là của đơn nào.
2. Không giữ được phòng / chỗ tour. Hai khách cùng trả tiền cho slot cuối thì một người mất tiền mà không có chỗ. Tour hiện đã trừ chỗ ngay lúc tạo đơn (`reserveSeats`).
3. Khách trả tiền xong rồi đóng tab thì tiền vào tài khoản nhưng hệ thống không có đơn nào.

Vì vậy: **`PENDING` = đang giữ chỗ, chờ thanh toán** → nhận đủ tiền → **`CONFIRMED` = đặt thành công**. Đơn hết hạn thì **`CANCELLED`**. Mọi màn hình "đơn hợp lệ" (báo cáo, check-in, manifest tour) chỉ lấy `CONFIRMED` trở đi.

### 1.3. Ánh xạ dữ liệu (gần như không phải đổi DB)

| Thứ cần lưu             | Dùng gì                                                                                                                                                                                                                                                                                                     |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Yêu cầu thanh toán      | Bảng`thanh_toan` có sẵn: `payment_code` (UNIQUE), `amount`, `status INITIATED/SUCCEEDED/FAILED`, `gateway_txn_id`, `gateway_response`, `paid_at`                                                                                                                                             |
| Phương thức             | `method = BANK_TRANSFER` (SePay), `CASH`/`CARD` (tại quầy). Enum đã có                                                                                                                                                                                                                             |
| Loại thanh toán          | Tour:`TOUR_DIRECT` (đã có). Phòng: **thêm `ROOM_PREPAID`** (1 câu `ALTER`, §4.1)                                                                                                                                                                                                           |
| Số tiền phòng đã trả | Tái dùng cột`dat_phong.deposit_amount` với nghĩa **"đã trả trước"**: tạo đơn = 0, thanh toán xong = số tiền đã trả. Nhờ vậy `FolioServiceImpl` (ghi có khoản trả trước khi check-in), `CheckInDrawer`, `CheckOutInvoiceModal` vẫn chạy đúng mà không phải sửa |
| Hạn thanh toán           | `thanh_toan.created_at + 15 phút`, không cần cột mới                                                                                                                                                                                                                                                   |

> Nếu nhóm muốn tên cột rõ nghĩa hơn thì đổi `deposit_amount` thành `prepaid_amount`. Đổi tên sẽ phải sửa entity, DTO, FE và folio, nên để sau.

### 1.4. Đặt không cần tài khoản (guest checkout): cần lưu ý gì?

Mô hình này **hợp lý** và phổ biến: các khách sạn, hãng bay, trang OTA đều cho đặt không cần tài khoản rồi gửi mã đơn qua email. Nó phù hợp với resort, vì nhiều khách chỉ đặt một lần. Vấn đề là khi không còn JWT, hệ thống phải có cách khác để biết ai được làm gì:

| Vấn đề                                                                                          | Cách xử lý trong hướng dẫn này                                                                                                                                                                                                                                                                                              |
| -------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Không có JWT thì lấy gì kiểm quyền khi tạo QR / polling / bấm "Tôi đã chuyển khoản"? | Tạo đơn thì**trả luôn thông tin thanh toán** trong cùng response (§5.7a), không cần gọi API riêng có kiểm chủ đơn. Sau đó **`paymentCode` (10 ký tự ngẫu nhiên) đóng vai "vé"** để xem trạng thái. Response trạng thái chỉ chứa thông tin tối thiểu, **không có PII** |
| Mã đơn phòng`BK + millis % 1e8` dễ đoán, mà tra cứu dùng mã đơn + email             | Đổi sang mã ngẫu nhiên, ví dụ`BK-yyyyMMdd-XXXXXX` giống tour (§5.6a). Tra cứu bắt buộc khớp **cả mã lẫn email**, trả dữ liệu đã che bớt, có rate limit                                                                                                                                              |
| Khách gõ sai email thì không nhận được mã                                                 | Bước review có ô**nhập lại email**; màn thành công hiện to mã đơn + nút sao chép; FE lưu mã vào `sessionStorage`                                                                                                                                                                                         |
| Ai cũng tạo được đơn PENDING thì có thể spam giữ hết phòng / chỗ tour                | Giữ chỗ chỉ 15',**rate limit** `POST /api/dat-phong`, `/api/dat-tour` theo IP, giới hạn số đơn PENDING cùng email/SĐT (§5.15)                                                                                                                                                                                 |
| CCCD                                                                                               | Code hiện**không nhận CCCD online** từ khách không có tài khoản (consent cần `nguoi_dung_id`, BR-LEGAL-02). Giữ nguyên: lễ tân thu CCCD khi check-in. Email xác nhận nhắc khách mang giấy tờ                                                                                                           |
| Room service / Charge to Room hiện**yêu cầu đơn thuộc tài khoản đang đăng nhập** | **Đây là lỗ hổng thật**: khách không có tài khoản hiện không ghi folio được. Sửa ở §5.14 để nhân viên ghi folio theo số phòng hoặc mã đơn                                                                                                                                                       |
| Sau này khách tạo tài khoản bằng cùng email                                                 | (Tùy chọn) sau khi xác thực email, gắn các đơn`nguoi_dung_id IS NULL AND contact_email = email` vào tài khoản mới                                                                                                                                                                                                    |

---

## 2. Hiện trạng code & chỗ phải sửa

| #  | Vị trí                                                                                                           | Vấn đề / việc cần làm                                                                                                                                                 |
| -- | ------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1  | `DatPhongServiceImpl.taoDatPhong`                                                                                | Đang set`depositAmount = 30% × total` → đổi thành `BigDecimal.ZERO`                                                                                               |
| 2  | `DatPhongController` `POST /api/dat-phong/{id}/thanh-toan-coc`                                                 | Chủ đơn**tự xác nhận** mà không trả tiền. Đổi thành endpoint của lễ tân "xác nhận đã thu tiền tại quầy" (PAY-07)                               |
| 3  | `TourServiceImpl.adminCapNhatTrangThai`                                                                          | Logic xác nhận tour (phát vé`qrTicketCode`, gửi thông báo) nằm trong hàm admin → tách ra hàm dùng chung để thanh toán xong gọi được                   |
| 4  | `DatPhongServiceImpl.huyDatPhong`, `TourServiceImpl.cancelBooking`                                             | Có kiểm quyền / là private → cần hàm hủy "của hệ thống" cho job hết hạn                                                                                        |
| 5  | FE`BookingDepositStep.tsx`, `DepositPaymentModal.tsx`, `utils/bookingEstimate.ts`, `BookingReviewStep.tsx` | Toàn bộ khái niệm cọc 30% → đổi sang thanh toán tổng tiền; QR hiện**sau khi** tạo đơn, nội dung là mã thanh toán                                   |
| 6  | FE`TourBookingModal.tsx`                                                                                         | Thêm bước thanh toán sau khi tạo booking tour                                                                                                                          |
| 7  | `SecurityConfig`                                                                                                 | **Giữ** `POST /api/dat-phong`, `/api/dat-tour` là `permitAll` (PAY-08). Mở thêm các endpoint trạng thái thanh toán và tra cứu đơn (§5.11)          |
| 7a | FE`BookingModal.tsx`                                                                                             | Đang chặn khách chưa đăng nhập bằng màn "Đăng nhập để đặt phòng" → bỏ, cho đặt và thanh toán luôn                                                   |
| 7b | `DatPhongServiceImpl.taoDatPhong`                                                                                | `bookingCode = "BK" + millis` dễ đoán → đổi sang mã ngẫu nhiên (§5.6a)                                                                                          |
| 7c | `DonMonServiceImpl.resolveCheckedInBooking`                                                                      | Room service chỉ tìm đơn CHECKED_IN**của tài khoản đang đăng nhập** → nhân viên không order hộ được cho khách không có tài khoản (§5.14)     |
| 7d | `TourServiceImpl.datTour`                                                                                        | Charge to Room ném lỗi "Khách vãng lai không thể ghi chi phí tour vào phòng" → cho lễ tân đặt hộ (§5.14)                                                    |
| 7e | `EmailService`                                                                                                   | Hiện chỉ có`LoggingEmailService` (in ra log); `queueTicketNotification` của tour chỉ ghi `nhat_ky_thong_bao` trạng thái `QUEUED` → cần gửi thật (§5.12) |
| 8  | Tài liệu                                                                                                         | `02_Third_Party_Integrations.md` (cọc 50%), Business Rules, Screen Flow → cập nhật thành 100%                                                                        |
| 9  | Backend                                                                                                            | Chưa có`ThanhToanRepository`                                                                                                                                            |

---

## 3. Luồng tổng thể

```mermaid
sequenceDiagram
    participant FE as Frontend
    participant BE as Backend
    participant DB as MySQL
    participant Bank as App ngân hàng
    participant SP as SePay

    FE->>BE: POST /api/dat-phong (hoặc /api/dat-tour) — có hoặc không có JWT
    BE->>DB: Đơn PENDING (giữ phòng / trừ chỗ) + thanh_toan INITIATED (PNXXXXXXXX, 100%)
    BE-->>FE: {booking, payment: {paymentCode, amount, qrUrl, expiresAt}}
    FE->>FE: Hiện QR + đếm ngược 15' + polling GET /api/thanh-toan/{code}
    Bank->>SP: Khách chuyển khoản, nội dung PNXXXXXXXX
    alt Có ngrok (webhook)
        SP->>BE: POST /api/webhooks/sepay
    else Chỉ localhost
        FE->>BE: Bấm "Tôi đã chuyển khoản" → POST /api/thanh-toan/{code}/kiem-tra
        BE->>SP: GET /userapi/transactions/list
    end
    BE->>DB: thanh_toan SUCCEEDED, đơn CONFIRMED (tour: phát vé)
    BE-->>Bank: (sau commit) Email xác nhận + mã đơn tới contact_email
    FE->>FE: Polling thấy SUCCEEDED → màn hình đặt thành công (hiện mã đơn)
    Note over BE,DB: Job mỗi phút: INITIATED quá 15' → FAILED, đơn → CANCELLED, nhả chỗ
```

**Mã thanh toán**: `PN` + 8 ký tự `[A-Z0-9]` (ví dụ `PN7K2QX9AB`), sinh ngẫu nhiên nên khó đoán. Không dùng `bookingCode` làm nội dung chuyển khoản, vì `bookingCode` phòng hiện là `BK + millis` (dễ đoán, có thể trùng).

---

## 4. Thao tác trên SePay để lấy key

> Giao diện SePay thay đổi theo thời gian, tên menu có thể khác đôi chút. Tra thêm tại https://docs.sepay.vn nếu không thấy.

### 4.0. Tạo tài khoản & liên kết ngân hàng

1. Đăng ký tại **https://my.sepay.vn** (gói Free đủ cho đồ án; xem giới hạn giao dịch/tháng ở trang Bảng giá).
2. **Ngân hàng → Kết nối tài khoản** → chọn ngân hàng → nhập số TK, CCCD, SĐT → xác nhận OTP. Chọn ngân hàng có trong danh sách hỗ trợ của SePay; dùng TK cá nhân của một thành viên là được.
3. Ghi lại **mã ngân hàng** (cho QR, vd `MBBank`, `ACB`), **số TK**, **tên chủ TK**.

### 4.1. Cấu hình nhận diện mã thanh toán

**Công ty → Cấu hình chung → Cấu trúc mã thanh toán**: tiền tố `PN`, hậu tố 8 ký tự chữ + số. SePay sẽ tách sẵn mã vào field `code`. Backend vẫn có regex dự phòng trên `content`.

### 4.2. API Key cho webhook (cách push)

```bash
openssl rand -hex 32
```

Dán chuỗi này vào form webhook (§4.4). SePay sẽ gửi header `Authorization: Apikey <key>`. Nếu form SePay tự sinh key thì copy key đó.

### 4.3. API Token (cách pull, dùng cho localhost)

**Công ty → Cấu hình → API Access → + Thêm API** → quyền đọc giao dịch → copy token.

Lưu tất cả vào `backend/.env` (không commit), thêm key rỗng vào `backend/.env.example`:

```env
SEPAY_WEBHOOK_API_KEY=<chuỗi openssl>
SEPAY_API_TOKEN=<token API Access>
SEPAY_BANK_CODE=MBBank
SEPAY_ACCOUNT_NUMBER=0123456789
SEPAY_ACCOUNT_HOLDER=NGUYEN VAN A
```

### 4.4. Tạo webhook (khi có ngrok)

```bash
ngrok http 8080        # → https://abcd-1234.ngrok-free.app (URL đổi mỗi lần chạy lại)
```

**Tích hợp WebHooks → + Thêm webhooks**:

| Trường                           | Giá trị                                                                                        |
| ---------------------------------- | ------------------------------------------------------------------------------------------------ |
| Sự kiện                          | **Có tiền vào**                                                                         |
| Điều kiện                       | TK ngân hàng đã liên kết;**Bỏ qua nếu nội dung không có Code thanh toán: Có** |
| URL                                | `https://abcd-1234.ngrok-free.app/api/webhooks/sepay`                                          |
| Là webhook xác thực thanh toán | Có                                                                                              |
| Gọi lại khi                      | HTTP status không nằm trong 200–299                                                           |
| Kiểu chứng thực                 | **API Key** (`SEPAY_WEBHOOK_API_KEY`)                                                    |
| Content type                       | `application/json`                                                                             |

Debug: **Nhật ký WebHooks** trên SePay.

---

## 5. Backend

Gốc package: `05_Development/backend/src/main/java/com/dev/backend/`

### 5.1. DB: thêm `ROOM_PREPAID`

Tạo `src/main/resources/db/migration/V3__payment_full_prepaid.sql` theo cùng phong cách V2 (chạy tay trên DB đang có). Đồng thời sửa định nghĩa bảng trong `database/hotel_management.sql`:

```sql
ALTER TABLE thanh_toan
    MODIFY payment_scope ENUM('DEPOSIT','FINAL_INVOICE','TOUR_DIRECT','FNB_DIRECT','REFUND','ROOM_PREPAID') NOT NULL;
```

Giữ lại `DEPOSIT` để không làm hỏng dữ liệu cũ. `constant/enums/PaymentScope.java`:

```java
public enum PaymentScope {
    DEPOSIT,        // không dùng nữa — giữ cho dữ liệu cũ
    FINAL_INVOICE, TOUR_DIRECT, FNB_DIRECT, REFUND,
    ROOM_PREPAID    // PAY-01: trả trước 100% tiền phòng
}
```

### 5.2. `application.yml`

```yaml
app:
  payment:
    sepay:
      webhook-api-key: ${SEPAY_WEBHOOK_API_KEY:}
      api-token: ${SEPAY_API_TOKEN:}
      bank-code: ${SEPAY_BANK_CODE:}
      account-number: ${SEPAY_ACCOUNT_NUMBER:}
      account-holder: ${SEPAY_ACCOUNT_HOLDER:}
      payment-code-prefix: PN
    hold-minutes: 15 # PAY-03: thời gian giữ chỗ chờ thanh toán
```

### 5.3. `config/SepayProperties.java` (mới)

```java
package com.dev.backend.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Getter
@Component
public class SepayProperties {

    @Value("${app.payment.sepay.webhook-api-key:}")
    private String webhookApiKey;

    @Value("${app.payment.sepay.api-token:}")
    private String apiToken;

    @Value("${app.payment.sepay.bank-code:}")
    private String bankCode;

    @Value("${app.payment.sepay.account-number:}")
    private String accountNumber;

    @Value("${app.payment.sepay.account-holder:}")
    private String accountHolder;

    @Value("${app.payment.sepay.payment-code-prefix:PN}")
    private String paymentCodePrefix;

    @Value("${app.payment.hold-minutes:15}")
    private int holdMinutes;

    /** So sánh hằng thời gian để tránh timing attack. Key rỗng = từ chối mọi request. */
    public boolean isValidAuthorization(String authorizationHeader) {
        if (webhookApiKey == null || webhookApiKey.isBlank() || authorizationHeader == null) {
            return false;
        }
        byte[] expected = ("Apikey " + webhookApiKey).getBytes(StandardCharsets.UTF_8);
        byte[] actual = authorizationHeader.trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }
}
```

### 5.4. `repository/ThanhToanRepository.java` (mới)

```java
package com.dev.backend.repository;

import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.entity.ThanhToan;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ThanhToanRepository extends JpaRepository<ThanhToan, String> {

    Optional<ThanhToan> findByPaymentCode(String paymentCode);

    /** Khóa dòng khi xác nhận / hết hạn — webhook, nút kiểm tra và job không giẫm lên nhau. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from ThanhToan t where t.paymentCode = :code")
    Optional<ThanhToan> lockByPaymentCode(String code);

    boolean existsByGatewayTxnId(String gatewayTxnId);

    Optional<ThanhToan> findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc(String datPhongId, PaymentStatus status);

    Optional<ThanhToan> findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(String datTourId, PaymentStatus status);

    List<ThanhToan> findByStatusAndCreatedAtBefore(PaymentStatus status, LocalDateTime before);
}
```

### 5.5. DTO

`dto/request/TaoThanhToanRequest.java`:

```java
@Getter @Setter @NoArgsConstructor
public class TaoThanhToanRequest {
    @NotNull private LoaiThanhToan loai;   // DAT_PHONG | DAT_TOUR
    @NotBlank private String doiTuongId;   // dat_phong.id hoặc dat_tour.id
    public enum LoaiThanhToan { DAT_PHONG, DAT_TOUR }
}
```

`dto/response/ThanhToanResponse.java`:

```java
@Getter @Builder
public class ThanhToanResponse {
    private String paymentCode;        // cũng là nội dung chuyển khoản
    private PaymentScope scope;
    private PaymentStatus status;      // INITIATED | SUCCEEDED | FAILED
    private BigDecimal amount;
    private String bookingCode;        // mã đơn phòng/tour để hiển thị
    private String bankCode;
    private String accountNumber;
    private String accountHolder;
    private String qrUrl;
    private LocalDateTime expiresAt;
}
```

`dto/request/SepayWebhookPayload.java` (format SePay gửi, xem mẫu ở `02_Third_Party_Integrations.md` §1.2):

```java
@Getter @Setter @NoArgsConstructor
public class SepayWebhookPayload {
    private Long id;               // ID giao dịch SePay, dùng chống xử lý trùng
    private String gateway;
    private String transactionDate;
    private String accountNumber;
    private String code;           // mã thanh toán SePay tự tách (§4.1)
    private String content;
    private String transferType;   // "in" | "out"
    private Long transferAmount;
    private Long accumulated;
    private String subAccount;
    private String referenceCode;
    private String description;
}
```

DTO đọc SePay API (cho cách pull). Tên field theo docs SePay mục _API → Giao dịch_; **đối chiếu lại docs trước khi dùng**:

```java
public record SepayTransactionListResponse(Integer status, List<SepayTransaction> transactions) {}

public record SepayTransaction(
        String id,
        @JsonProperty("transaction_content") String transactionContent,
        @JsonProperty("amount_in") BigDecimal amountIn,   // SePay trả dạng chuỗi "2277000.00"
        String code) {}
```

### 5.6. Sửa `DatPhongServiceImpl` & `TourServiceImpl`

**a) `taoDatPhong`**: bỏ cọc, đổi mã đơn, tạo luôn yêu cầu thanh toán.

```java
// PAY-10: mã đơn dùng để tra cứu → phải ngẫu nhiên, không dùng millis
String bookingCode = "BK-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
        + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
...
.depositAmount(BigDecimal.ZERO)   // PAY-01: "đã trả trước", cập nhật khi thanh toán thành công
```

Cột `booking_code` là `VARCHAR(20)`, mã mới dài 18 ký tự nên vẫn vừa.

Bắt buộc email cho đơn online (cột `contact_email` của `dat_phong` đang nullable, vì đơn tại quầy có thể không có email). Validate ở `taoDatPhong` khi người tạo **không phải** nhân viên:

```java
if (!isBookingStaff() && (request.getContactEmail() == null || request.getContactEmail().isBlank())) {
    throw new CommonException("Email liên hệ là bắt buộc để nhận xác nhận đặt phòng");
}
```

Cuối `taoDatPhong` (và `TourServiceImpl.datTour`), với đơn online (không phải lễ tân tạo, không phải `chargeToRoom`), tạo thanh toán ngay và trả về cùng response. Nhờ vậy khách không có tài khoản không cần gọi API thứ hai có kiểm chủ đơn:

```java
DatPhongResponse response = toDatPhongResponse(saved, ct);
if (!isBookingStaff()) {
    response.setPayment(thanhToanService.taoChoDatPhongMoi(saved));   // §5.7a, không kiểm quyền
}
return response;
```

Thêm field `private ThanhToanResponse payment;` vào `DatPhongResponse` và `DatTourResponse` (có `@Setter` hoặc builder). `ThanhToanService` không phụ thuộc ngược `DatPhongService`, nên không bị vòng phụ thuộc bean.

**b) Hàm xác nhận / hủy dùng chung, không kiểm quyền người dùng** (chỉ gọi từ service thanh toán và job, không mở ra controller):

`DatPhongService`:

```java
/** Thanh toán đủ → CONFIRMED, ghi nhận số tiền đã trả trước. */
void xacNhanDaThanhToan(String datPhongId, BigDecimal soTienDaTra);
/** Job hết hạn: hủy đơn PENDING chưa thanh toán (không kiểm quyền). */
void huyDoQuaHanThanhToan(String datPhongId);
```

```java
@Override
@Transactional
public void xacNhanDaThanhToan(String datPhongId, BigDecimal soTienDaTra) {
    DatPhong dp = datPhongRepository.findById(datPhongId)
            .orElseThrow(() -> new CommonException("Không tìm thấy đơn đặt phòng: " + datPhongId));
    if (dp.getStatus() != BookingStatus.PENDING) return;
    dp.setDepositAmount(soTienDaTra);
    dp.setStatus(BookingStatus.CONFIRMED);
    queueBookingConfirmEmail(dp, soTienDaTra);   // PAY-09, §5.12 — cùng transaction với việc xác nhận
}

@Override
@Transactional
public void huyDoQuaHanThanhToan(String datPhongId) {
    datPhongRepository.findById(datPhongId)
            .filter(dp -> dp.getStatus() == BookingStatus.PENDING)
            .ifPresent(dp -> {
                dp.setStatus(BookingStatus.CANCELLED);
                dp.setCancelledAt(LocalDateTime.now());
                // nhả phòng giống huyDatPhong (đặt Phong về VACANT nếu đã gán)
            });
}
```

Nên tách phần "nhả phòng" trong `huyDatPhong` ra một private method rồi dùng lại ở đây, tránh copy code.

`TourService`: **tách nhánh CONFIRMED** trong `adminCapNhatTrangThai` thành hàm riêng để admin và thanh toán dùng chung:

```java
void xacNhanDaThanhToan(String datTourId);   // phát qrTicketCode + gửi vé, giống admin xác nhận
void huyDoQuaHanThanhToan(String datTourId); // gọi cancelBooking(datTour, null) → hoàn chỗ
```

```java
@Override
@Transactional
public void xacNhanDaThanhToan(String datTourId) {
    DatTour datTour = datTourRepository.findById(datTourId)
            .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
    if (datTour.getStatus() != BookingStatus.PENDING) return;
    confirmBooking(datTour);   // private: phần code hiện nằm trong nhánh else của adminCapNhatTrangThai
}
```

**c) Endpoint cũ `thanh-toan-coc`** đổi thành dành cho lễ tân (PAY-07):

```java
@PostMapping("/admin/{id}/xac-nhan-thanh-toan")
@PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
public ResponseEntity<DatPhongResponse> xacNhanThanhToanTaiQuay(
        @PathVariable String id, @RequestParam PaymentMethod method) {   // CASH | CARD
    return ResponseEntity.ok(datPhongService.xacNhanThanhToanTaiQuay(id, method));
    // service: tạo thanh_toan(ROOM_PREPAID, method, amount = estimatedTotal, SUCCEEDED, paidAt = now)
    //          → xacNhanDaThanhToan(id, estimatedTotal)
}
```

### 5.7. `service/ThanhToanService.java` + `service/impl/ThanhToanServiceImpl.java` (mới, trung tâm)

```java
public interface ThanhToanService {
    /** §5.7a — gọi nội bộ ngay khi tạo đơn (khách có hoặc không có tài khoản). Không kiểm quyền. */
    ThanhToanResponse taoChoDatPhongMoi(DatPhong datPhong);
    ThanhToanResponse taoChoDatTourMoi(DatTour datTour);

    /** Khách CÓ tài khoản mở lại đơn PENDING từ "Đặt chỗ của tôi" — kiểm chủ đơn. */
    ThanhToanResponse taoThanhToanSepay(TaoThanhToanRequest request);

    /** Không cần đăng nhập: paymentCode là "vé"; response không chứa PII. */
    ThanhToanResponse layTrangThai(String paymentCode);
    ThanhToanResponse kiemTraQuaSepayApi(String paymentCode);   // nút "Tôi đã chuyển khoản"

    void xuLyWebhook(SepayWebhookPayload payload, String rawJson);
}
```

**§5.7a. Quyền truy cập cho khách không có tài khoản:**

- `taoChoDatPhongMoi` / `taoChoDatTourMoi` **không** kiểm quyền, vì chỉ được gọi nội bộ từ `taoDatPhong` / `datTour` ngay khi tạo đơn. Hai hàm private `taoChoDatPhong` / `taoChoDatTour` (dành cho khách có tài khoản mở lại đơn) mới kiểm chủ đơn rồi gọi tiếp hàm `...Moi`.
- `layTrangThai` **không kiểm** `assertOwnerOrStaff(ownerOf(tt))`. `paymentCode` có 8 ký tự ngẫu nhiên từ bảng 32 ký tự (~10¹² tổ hợp), lại có rate limit, nên không đoán được. Response chỉ có trạng thái, số tiền, mã đơn, thông tin TK nhận tiền; **không** có tên, email, SĐT.
- `kiemTraQuaSepayApi` dùng cùng cơ chế, có thêm rate limit (§5.15).

```java
package com.dev.backend.service.impl;

@Slf4j
@Service
@RequiredArgsConstructor
public class ThanhToanServiceImpl implements ThanhToanService {

    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // bỏ O/0/I/1 dễ nhầm
    private static final int CODE_SUFFIX_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final List<String> STAFF_ROLES = List.of("RECEPTIONIST", "MANAGER", "ADMIN");

    private final SepayProperties props;
    private final ThanhToanRepository thanhToanRepository;
    private final DatPhongRepository datPhongRepository;
    private final DatTourRepository datTourRepository;
    private final PaymentConfirmer paymentConfirmer;   // §5.8 — bean riêng để @Transactional có hiệu lực

    // ───────────── Tạo yêu cầu thanh toán ─────────────

    @Override
    @Transactional
    public ThanhToanResponse taoThanhToanSepay(TaoThanhToanRequest req) {
        return switch (req.getLoai()) {
            case DAT_PHONG -> taoChoDatPhong(req.getDoiTuongId());
            case DAT_TOUR -> taoChoDatTour(req.getDoiTuongId());
        };
    }

    private ThanhToanResponse taoChoDatPhong(String datPhongId) {
        DatPhong dp = datPhongRepository.findById(datPhongId)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn đặt phòng"));
        assertOwnerOrStaff(dp.getNguoiDung());
        return taoChoDatPhongMoi(dp);
    }

    @Override
    @Transactional
    public ThanhToanResponse taoChoDatPhongMoi(DatPhong dp) {
        assertPending(dp.getStatus());
        // Mở lại modal → trả đúng mã cũ nếu còn hạn
        ThanhToan tt = thanhToanRepository
                .findFirstByDatPhong_IdAndStatusOrderByCreatedAtDesc(dp.getId(), PaymentStatus.INITIATED)
                .orElseGet(() -> thanhToanRepository.save(ThanhToan.builder()
                        .paymentCode(generatePaymentCode())
                        .paymentScope(PaymentScope.ROOM_PREPAID)
                        .datPhong(dp)
                        .method(PaymentMethod.BANK_TRANSFER)
                        .amount(roundVnd(dp.getEstimatedTotal()))   // PAY-01: 100%
                        .build()));
        return toResponse(tt, dp.getBookingCode());
    }

    private ThanhToanResponse taoChoDatTour(String datTourId) {
        DatTour dt = datTourRepository.findById(datTourId)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy booking tour"));
        assertOwnerOrStaff(dt.getNguoiDung());
        return taoChoDatTourMoi(dt);
    }

    @Override
    @Transactional
    public ThanhToanResponse taoChoDatTourMoi(DatTour dt) {
        assertPending(dt.getStatus());
        if (Boolean.TRUE.equals(dt.getChargeToRoom())) {
            throw new CommonException("Tour ghi vào phòng sẽ thanh toán khi trả phòng");   // PAY-06
        }

        BigDecimal total = dt.getUnitPrice().multiply(BigDecimal.valueOf(dt.getNumParticipants()));
        ThanhToan tt = thanhToanRepository
                .findFirstByDatTour_IdAndStatusOrderByCreatedAtDesc(dt.getId(), PaymentStatus.INITIATED)
                .orElseGet(() -> thanhToanRepository.save(ThanhToan.builder()
                        .paymentCode(generatePaymentCode())
                        .paymentScope(PaymentScope.TOUR_DIRECT)
                        .datTour(dt)
                        .method(PaymentMethod.BANK_TRANSFER)
                        .amount(roundVnd(total))
                        .build()));
        return toResponse(tt, dt.getBookingCode());
    }

    // ───────────── Trạng thái (FE polling) ─────────────

    @Override
    @Transactional(readOnly = true)
    public ThanhToanResponse layTrangThai(String paymentCode) {
        ThanhToan tt = thanhToanRepository.findByPaymentCode(paymentCode)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy giao dịch"));
        // PAY-08: không kiểm chủ đơn — paymentCode ngẫu nhiên là "vé", response không chứa PII (§5.7a)
        return toResponse(tt, bookingCodeOf(tt));
    }

    // ───────────── Cách pull: nút "Tôi đã chuyển khoản" ─────────────

    @Override
    public ThanhToanResponse kiemTraQuaSepayApi(String paymentCode) {
        ThanhToanResponse current = layTrangThai(paymentCode);
        if (current.getStatus() != PaymentStatus.INITIATED) return current;

        // Gọi HTTP NGOÀI transaction để không giữ lock DB trong lúc chờ mạng
        SepayTransactionListResponse res = RestClient.create("https://my.sepay.vn").get()
                .uri(u -> u.path("/userapi/transactions/list")
                        .queryParam("account_number", props.getAccountNumber())
                        .queryParam("limit", 50)
                        .build())
                .header("Authorization", "Bearer " + props.getApiToken())
                .retrieve()
                .body(SepayTransactionListResponse.class);

        if (res != null && res.transactions() != null) {
            for (SepayTransaction t : res.transactions()) {
                String source = (t.code() != null ? t.code() : "") + " " + t.transactionContent();
                if (t.amountIn() != null && t.amountIn().signum() > 0
                        && source.toUpperCase(Locale.ROOT).contains(paymentCode)) {
                    paymentConfirmer.confirm(paymentCode, t.amountIn(), "SEPAY-" + t.id(), null);
                    break;
                }
            }
        }
        return layTrangThai(paymentCode);
    }

    // ───────────── Cách push: webhook ─────────────

    @Override
    public void xuLyWebhook(SepayWebhookPayload p, String rawJson) {
        if (!"in".equalsIgnoreCase(p.getTransferType()) || p.getId() == null || p.getTransferAmount() == null) {
            return;
        }
        String code = extractPaymentCode(p.getCode(), p.getContent());
        if (code == null) {
            log.warn("SePay webhook {} không có mã thanh toán, content='{}'", p.getId(), p.getContent());
            return;
        }
        paymentConfirmer.confirm(code, BigDecimal.valueOf(p.getTransferAmount()), "SEPAY-" + p.getId(), rawJson);
    }

    // ───────────── Helpers ─────────────

    private String generatePaymentCode() {
        StringBuilder sb = new StringBuilder(props.getPaymentCodePrefix());
        for (int i = 0; i < CODE_SUFFIX_LENGTH; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    private String extractPaymentCode(String... sources) {
        Pattern pattern = Pattern.compile(
                Pattern.quote(props.getPaymentCodePrefix()) + "[A-Z0-9]{" + CODE_SUFFIX_LENGTH + "}");
        for (String s : sources) {
            if (s == null) continue;
            Matcher m = pattern.matcher(s.toUpperCase(Locale.ROOT));
            if (m.find()) return m.group();
        }
        return null;
    }

    /** VND không có số lẻ — làm tròn để khớp số tiền trên QR và trong webhook. */
    private static BigDecimal roundVnd(BigDecimal v) {
        return v.setScale(0, RoundingMode.HALF_UP);
    }

    private static void assertPending(BookingStatus status) {
        if (status != BookingStatus.PENDING) {
            throw new CommonException("Đơn không ở trạng thái chờ thanh toán");
        }
    }

    /** Chống IDOR: chủ đơn hoặc lễ tân/quản lý/admin. */
    private static void assertOwnerOrStaff(NguoiDung owner) {
        if (SecurityUtils.hasAnyRole(STAFF_ROLES.toArray(String[]::new))) return;
        String uid = SecurityUtils.currentUserId().orElse(null);
        if (uid == null || owner == null || !uid.equals(owner.getId())) {
            throw new CommonException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem giao dịch này");
        }
    }

    private static String bookingCodeOf(ThanhToan tt) {
        if (tt.getDatPhong() != null) return tt.getDatPhong().getBookingCode();
        if (tt.getDatTour() != null) return tt.getDatTour().getBookingCode();
        return null;
    }

    private ThanhToanResponse toResponse(ThanhToan tt, String bookingCode) {
        String qrUrl = UriComponentsBuilder.fromUriString("https://qr.sepay.vn/img")
                .queryParam("acc", props.getAccountNumber())
                .queryParam("bank", props.getBankCode())
                .queryParam("amount", tt.getAmount().toBigInteger())
                .queryParam("des", tt.getPaymentCode())
                .queryParam("template", "compact")
                .encode()
                .toUriString();
        return ThanhToanResponse.builder()
                .paymentCode(tt.getPaymentCode())
                .scope(tt.getPaymentScope())
                .status(tt.getStatus())
                .amount(tt.getAmount())
                .bookingCode(bookingCode)
                .bankCode(props.getBankCode())
                .accountNumber(props.getAccountNumber())
                .accountHolder(props.getAccountHolder())
                .qrUrl(qrUrl)
                .expiresAt(tt.getCreatedAt() != null ? tt.getCreatedAt().plusMinutes(props.getHoldMinutes()) : null)
                .build();
    }
}
```

> Kiểm tra lại chữ ký `SecurityUtils.hasAnyRole(...)`: truyền mã role có hay không có tiền tố `ROLE_`. Trong `DatPhongServiceImpl` đang gọi `SecurityUtils.hasAnyRole("GUEST")`, tức là không có tiền tố.

### 5.8. `service/impl/PaymentConfirmer.java` (mới): một chỗ duy nhất đổi trạng thái tiền

Tách ra bean riêng vì gọi `@Transactional` từ chính class của nó sẽ bị Spring bỏ qua (self-invocation).

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentConfirmer {

    private final ThanhToanRepository thanhToanRepository;
    private final DatPhongService datPhongService;
    private final TourService tourService;

    /** Idempotent: SePay retry, bấm nút nhiều lần, webhook + nút cùng lúc đều an toàn. */
    @Transactional
    public void confirm(String paymentCode, BigDecimal amountReceived, String gatewayTxnId, String rawJson) {
        if (thanhToanRepository.existsByGatewayTxnId(gatewayTxnId)) return;

        ThanhToan tt = thanhToanRepository.lockByPaymentCode(paymentCode).orElse(null);
        if (tt == null) {
            log.warn("{}: mã {} không tồn tại", gatewayTxnId, paymentCode);
            return;
        }
        if (tt.getStatus() == PaymentStatus.FAILED) {
            // PAY-05: tiền về sau khi hết hạn → không tự xác nhận, admin hoàn tiền
            log.error("{}: nhận {} cho mã {} ĐÃ HẾT HẠN — cần hoàn tiền thủ công", gatewayTxnId, amountReceived, paymentCode);
            return;
        }
        if (tt.getStatus() != PaymentStatus.INITIATED) return;
        if (amountReceived.compareTo(tt.getAmount()) < 0) {
            // PAY-04
            log.warn("{}: chuyển thiếu {} / {} cho mã {}", gatewayTxnId, amountReceived, tt.getAmount(), paymentCode);
            return;
        }

        tt.setStatus(PaymentStatus.SUCCEEDED);
        tt.setGatewayTxnId(gatewayTxnId);
        tt.setGatewayResponse(rawJson);
        tt.setPaidAt(LocalDateTime.now());

        switch (tt.getPaymentScope()) {
            case ROOM_PREPAID -> datPhongService.xacNhanDaThanhToan(tt.getDatPhong().getId(), tt.getAmount());
            case TOUR_DIRECT -> tourService.xacNhanDaThanhToan(tt.getDatTour().getId());
            default -> log.warn("Scope {} chưa hỗ trợ xác nhận tự động", tt.getPaymentScope());
        }
        // PAY-09: email xác nhận được XẾP HÀNG trong cùng transaction (outbox, §5.12):
        //  - phòng: xacNhanDaThanhToan ghi nhat_ky_thong_bao BOOKING_CONFIRM
        //  - tour : confirmBooking đã có sẵn queueTicketNotification (TOUR_TICKET_QR)
    }
}
```

Gợi ý: gọi `auditLogService.log(...)` ở cuối hàm để có vết kiểm toán (BR-LEGAL-05), giống các service khác.

### 5.9. Job hết hạn: `scheduler/PaymentExpiryScheduler.java` (mới)

Dự án đã có `@EnableScheduling`.

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentExpiryScheduler {

    private final ThanhToanRepository thanhToanRepository;
    private final PaymentExpirer paymentExpirer;   // bean có @Transactional, xử lý từng mã
    private final SepayProperties props;

    @Scheduled(fixedDelay = 60_000)
    public void huyThanhToanQuaHan() {
        LocalDateTime han = LocalDateTime.now().minusMinutes(props.getHoldMinutes());
        for (ThanhToan tt : thanhToanRepository.findByStatusAndCreatedAtBefore(PaymentStatus.INITIATED, han)) {
            try {
                paymentExpirer.expire(tt.getPaymentCode());
            } catch (Exception e) {
                log.error("Không hủy được thanh toán quá hạn {}", tt.getPaymentCode(), e);
            }
        }
    }
}
```

```java
@Component
@RequiredArgsConstructor
public class PaymentExpirer {
    private final ThanhToanRepository thanhToanRepository;
    private final DatPhongService datPhongService;
    private final TourService tourService;

    @Transactional
    public void expire(String paymentCode) {
        ThanhToan tt = thanhToanRepository.lockByPaymentCode(paymentCode).orElse(null);
        if (tt == null || tt.getStatus() != PaymentStatus.INITIATED) return;   // webhook vừa xác nhận xong
        tt.setStatus(PaymentStatus.FAILED);
        if (tt.getDatPhong() != null) datPhongService.huyDoQuaHanThanhToan(tt.getDatPhong().getId());
        if (tt.getDatTour() != null) tourService.huyDoQuaHanThanhToan(tt.getDatTour().getId());
    }
}
```

Cả `PaymentConfirmer` và `PaymentExpirer` đều khóa cùng dòng `thanh_toan`. Khi webhook và job chạy cùng lúc, bên vào sau sẽ thấy trạng thái đã đổi rồi dừng, nên không có chuyện vừa xác nhận vừa hủy.

### 5.10. Controllers

`controller/ThanhToanController.java` (mới):

```java
@RestController
@RequestMapping("/api/thanh-toan")
@RequiredArgsConstructor
public class ThanhToanController {

    private final ThanhToanService thanhToanService;

    /** Khách có tài khoản mở lại đơn PENDING. Khách không tài khoản nhận payment ngay trong response tạo đơn. */
    @PostMapping("/sepay")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ThanhToanResponse> taoThanhToan(@Valid @RequestBody TaoThanhToanRequest request) {
        return ResponseEntity.ok(thanhToanService.taoThanhToanSepay(request));
    }

    // Hai endpoint dưới public (§5.11): paymentCode ngẫu nhiên là "vé", response không có PII
    @GetMapping("/{paymentCode}")
    public ResponseEntity<ThanhToanResponse> layTrangThai(@PathVariable String paymentCode) {
        return ResponseEntity.ok(thanhToanService.layTrangThai(paymentCode));
    }

    @PostMapping("/{paymentCode}/kiem-tra")
    public ResponseEntity<ThanhToanResponse> kiemTra(@PathVariable String paymentCode) {
        return ResponseEntity.ok(thanhToanService.kiemTraQuaSepayApi(paymentCode));
    }
}
```

`controller/SepayWebhookController.java` (mới):

```java
@Slf4j
@RestController
@RequestMapping("/api/webhooks/sepay")
@RequiredArgsConstructor
public class SepayWebhookController {

    private final SepayProperties sepayProperties;
    private final ThanhToanService thanhToanService;
    private final ObjectMapper objectMapper;   // Spring Boot 4 / Jackson 3: tools.jackson.databind.ObjectMapper

    @PostMapping
    public ResponseEntity<Map<String, Object>> receive(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody String rawBody) {
        if (!sepayProperties.isValidAuthorization(authorization)) {
            log.warn("SePay webhook bị từ chối: sai API key");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false));
        }
        SepayWebhookPayload payload = objectMapper.readValue(rawBody, SepayWebhookPayload.class);
        thanhToanService.xuLyWebhook(payload, rawBody);
        // SePay cần HTTP 2xx + {"success": true}, nếu không sẽ gọi lại
        return ResponseEntity.ok(Map.of("success", true));
    }
}
```

> Nếu project đang dùng Jackson 2 thì import `com.fasterxml.jackson.databind.ObjectMapper` và bắt `JsonProcessingException`. Nhận `String rawBody` để lưu nguyên văn vào `gateway_response` phục vụ đối soát.

### 5.11. `config/SecurityConfig.java`

```java
private static final String[] PUBLIC_ENDPOINTS = {
        "/api/auth/**",
        "/api/weather/**",
        "/api/webhooks/**",      // SePay — xác thực bằng API Key trong controller
        ...
};
```

Giữ `POST /api/dat-phong`, `/api/dat-tour` là `permitAll` (PAY-08) và mở thêm:

```java
.requestMatchers(HttpMethod.POST, "/api/dat-phong", "/api/dat-tour").permitAll()
.requestMatchers(HttpMethod.GET, "/api/thanh-toan/*").permitAll()
.requestMatchers(HttpMethod.POST, "/api/thanh-toan/*/kiem-tra", "/api/tra-cuu-don").permitAll()
```

`POST /api/thanh-toan/sepay` vẫn cần đăng nhập. Hai controller đặt phòng/tour đã xử lý `authentication == null` (khách không có tài khoản) nên không phải sửa chỗ nhận request.

Header `Authorization: Apikey ...` không ảnh hưởng `JwtAuthenticationFilter`, vì filter này chỉ đọc header có tiền tố `Bearer `.

### 5.12. Email xác nhận (PAY-09): outbox `nhat_ky_thong_bao` + job gửi

**Tại sao không gửi email ngay trong `PaymentConfirmer`?** Nếu gửi trước khi commit mà transaction rollback, khách nhận email "đặt thành công" cho một đơn không tồn tại. Nếu SMTP chậm hoặc lỗi, webhook bị treo và SePay phải gọi lại. Vì vậy ghi bản ghi `QUEUED` vào bảng `nhat_ky_thong_bao` (có sẵn) **trong cùng transaction**, rồi để job gửi. Tour đã làm đúng kiểu này với `TOUR_TICKET_QR`, chỉ là hiện chưa có ai gửi.

**a) Xếp hàng email phòng** (`DatPhongServiceImpl`, inject `NhatKyThongBaoRepository`):

```java
private void queueBookingConfirmEmail(DatPhong dp, BigDecimal soTienDaTra) {
    if (dp.getContactEmail() == null || dp.getContactEmail().isBlank()) return;
    String payload = "{"
            + "\"bookingCode\":\"" + dp.getBookingCode() + "\","
            + "\"contactName\":\"" + jsonEscape(dp.getContactName()) + "\","
            + "\"checkIn\":\"" + dp.getCheckInDate() + "\","
            + "\"checkOut\":\"" + dp.getCheckOutDate() + "\","
            + "\"paidAmount\":" + soTienDaTra.toPlainString()
            + "}";
    nhatKyThongBaoRepository.save(NhatKyThongBao.builder()
            .channel("EMAIL")
            .templateCode("BOOKING_CONFIRM")
            .recipient(dp.getContactEmail())
            .subject("Xác nhận đặt phòng " + dp.getBookingCode() + " - PhucNguyen Resort")
            .payload(payload)
            .status("QUEUED")
            .build());
}
```

`jsonEscape` copy theo hàm `json(...)` đang có trong `TourServiceImpl`. Tốt hơn là chuyển hàm đó sang `util/` để hai bên dùng chung.

**b) Repository** `NhatKyThongBaoRepository`:

```java
List<NhatKyThongBao> findTop50ByStatusAndTemplateCodeInOrderByCreatedAtAsc(String status, Collection<String> templateCodes);
```

**c) Job gửi** `scheduler/EmailDispatchScheduler.java`:

```java
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailDispatchScheduler {

    /** Chỉ gửi các template đã có nội dung; template khác (vd mời đánh giá) giữ QUEUED như hiện tại. */
    private static final List<String> TEMPLATES = List.of("BOOKING_CONFIRM", "TOUR_TICKET_QR");

    private final NhatKyThongBaoRepository repo;
    private final EmailService emailService;
    private final EmailTemplateRenderer renderer;   // dựng nội dung từ templateCode + payload

    @Scheduled(fixedDelay = 30_000)
    @Transactional
    public void guiEmailDangCho() {
        for (NhatKyThongBao n : repo.findTop50ByStatusAndTemplateCodeInOrderByCreatedAtAsc("QUEUED", TEMPLATES)) {
            try {
                emailService.send(n.getRecipient(), n.getSubject(), renderer.render(n.getTemplateCode(), n.getPayload()));
                n.setStatus("SENT");
                n.setSentAt(LocalDateTime.now());
            } catch (Exception e) {
                n.setStatus("FAILED");
                String msg = String.valueOf(e.getMessage());
                n.setErrorMessage(msg.length() > 500 ? msg.substring(0, 500) : msg);
                log.error("Gửi email {} tới {} lỗi", n.getTemplateCode(), n.getRecipient(), e);
            }
        }
    }
}
```

> `EmailService` hiện **nuốt lỗi bên trong** (theo javadoc: "implementation tự retry/log"), nên nhánh `catch` hiếm khi chạy. Muốn đánh dấu `FAILED` chính xác thì cho implementation SMTP ném exception, hoặc trả `boolean`.

**d) `EmailTemplateRenderer`**: parse `payload` bằng `ObjectMapper` thành `Map`, rồi ghép nội dung (text thuần là đủ):

- `BOOKING_CONFIRM`: lời chào `contactName`; **mã đơn**; ngày nhận/trả phòng; số tiền đã thanh toán; dòng _"Vui lòng mang CCCD/Hộ chiếu khi nhận phòng"_; link tra cứu `{app.frontend-url}/tra-cuu-don?code={bookingCode}`; _"Cần hủy/đổi đơn vui lòng liên hệ lễ tân"_.
- `TOUR_TICKET_QR`: mã booking, tên tour, ngày/giờ khởi hành, số người, tổng tiền, `qrPayload` (có thể render ảnh QR qua dịch vụ ảnh QR, hoặc ghi mã vé dạng text).

**e) Gửi thật bằng SMTP** (hiện `app.mail.mode=log` chỉ in ra log, đủ để demo):

1. Thêm `spring-boot-starter-mail` vào `pom.xml`.
2. Cấu hình `spring.mail.*` (Gmail: host `smtp.gmail.com`, port 587, STARTTLS, user + **App Password** lấy trong Google Account → Security → App passwords). Đưa vào `.env`.
3. Viết `SmtpEmailService implements EmailService` dùng `JavaMailSender`. Chọn bean theo `app.mail.mode` (`log` | `smtp`), ví dụ `@ConditionalOnProperty(name = "app.mail.mode", havingValue = "smtp")`. `LoggingEmailService` hiện là `@Service` không điều kiện, nên phải thêm điều kiện ngược lại (`havingValue = "log", matchIfMissing = true`) để không có 2 bean.

### 5.13. Tra cứu đơn cho khách không có tài khoản (PAY-10)

`POST /api/tra-cuu-don` (public, có rate limit):

```java
public record TraCuuDonRequest(@NotBlank String bookingCode, @NotBlank @Email String email) {}
```

- Tìm `DatPhong` theo `bookingCode` (hoặc `DatTour` nếu mã bắt đầu bằng `TOUR-`), rồi so `contactEmail` **không phân biệt hoa thường**.
- Sai mã **hoặc** sai email thì trả **cùng một** thông báo 404 _"Không tìm thấy đơn phù hợp"_, để không lộ mã nào tồn tại.
- Response **rút gọn**: mã đơn, trạng thái, loại phòng / tên tour, ngày, số khách, tổng tiền, đã thanh toán. Tên và SĐT **che bớt** (vd `Ng*** V** A`, `09******89`). **Không** trả CCCD.
- Nếu đơn còn `PENDING` và `thanh_toan` còn `INITIATED`, trả thêm `paymentCode` để khách quét QR tiếp (trường hợp lỡ đóng tab).
- Ghi audit log (BR-LEGAL-05) cho mỗi lần tra cứu thành công.

### 5.14. Folio cho khách không có tài khoản (PAY-11)

Folio (`so_khach`) gắn với `dat_phong`, nên khi check-in khách không có tài khoản **vẫn có folio** (`FolioServiceImpl` không dùng `nguoi_dung`). Folio ghi nợ tiền phòng và ghi có khoản đã trả trước, nên số dư bằng 0. Những gì phát sinh sau đó cộng vào folio và trả khi checkout. Hai chỗ đang chặn khách không có tài khoản:

**a) Room service** — `DonMonServiceImpl.resolveCheckedInBooking` luôn lọc theo `nguoiDungId` của người gọi. Nhân viên F&B order hộ thì id là của nhân viên, nên không bao giờ khớp. Cách sửa: khi `staffOrder = true`, tìm đơn CHECKED_IN theo `bookingCode` hoặc số phòng **không lọc user**:

```java
if (staffOrder) {
    return datPhongRepository.findModule3BookingByCodeAndStatus(request.getBookingCode().trim(), "CHECKED_IN")
            .orElse(null);   // query mới, bản sao của ...AndUser nhưng bỏ điều kiện nguoi_dung_id
}
```

Ghi folio thì đã có sẵn: `POST /api/don-mon/{id}/charge-to-room` (FNB_STAFF/MANAGER/ADMIN). Khách tự order qua app thì vẫn cần tài khoản như hiện tại. Đó là hợp lý, vì app không biết khách đang ở phòng nào.

**b) Tour Charge to Room** — `TourServiceImpl.datTour` ném lỗi khi `nguoiDung == null`. Cách sửa: cho phép khi người gọi là **RECEPTIONIST/MANAGER/ADMIN** và truyền `datPhongId` của một đơn CHECKED_IN. Lúc đó bỏ qua `resolveCheckedInBooking(nguoiDung, ...)`, kiểm tra trực tiếp `datPhong.status == CHECKED_IN`.

**c) Dine-in tại nhà hàng**: thanh toán tại bàn (billing nhà hàng có sẵn), hoặc nhân viên ghi vào phòng theo cách (a).

### 5.15. Chống lạm dụng khi mở cho khách không có tài khoản

- **Rate limit**: `RateLimitFilter` hiện chỉ lọc `/api/auth/` (`shouldNotFilter`). Mở rộng thêm `POST /api/dat-phong`, `POST /api/dat-tour`, `POST /api/thanh-toan/*/kiem-tra`, `POST /api/tra-cuu-don`, ví dụ 10 req/phút/IP.
- **Giới hạn đơn chờ**: mỗi email hoặc SĐT tối đa 2 đơn `PENDING` cùng lúc. Kiểm tra trong `taoDatPhong` / `datTour`.
- **Giữ chỗ ngắn** (15', PAY-03) và job hết hạn (§5.9) để chỗ bị giữ ảo được nhả nhanh.
- (Tùy chọn) reCAPTCHA / Cloudflare Turnstile trên form đặt khi không đăng nhập.

---

## 6. Frontend

Gốc: `05_Development/frontend/src/`

### 6.1. Types & service

`types/` (thêm):

```ts
export type LoaiThanhToan = "DAT_PHONG" | "DAT_TOUR";
export type PaymentStatus = "INITIATED" | "SUCCEEDED" | "FAILED";

export interface ThanhToanResponse {
  paymentCode: string;
  scope: string;
  status: PaymentStatus;
  amount: number;
  bookingCode: string;
  bankCode: string;
  accountNumber: string;
  accountHolder: string;
  qrUrl: string;
  expiresAt: string;
}
```

`services/thanhToanService.ts` (mới):

```ts
import http from "./http";
import type { LoaiThanhToan, ThanhToanResponse } from "../types";

export const thanhToanService = {
  async taoThanhToan(
    loai: LoaiThanhToan,
    doiTuongId: string,
  ): Promise<ThanhToanResponse> {
    const res = await http.post<ThanhToanResponse>("/thanh-toan/sepay", {
      loai,
      doiTuongId,
    });
    return res.data;
  },
  async layTrangThai(paymentCode: string): Promise<ThanhToanResponse> {
    const res = await http.get<ThanhToanResponse>(`/thanh-toan/${paymentCode}`);
    return res.data;
  },
  async kiemTra(paymentCode: string): Promise<ThanhToanResponse> {
    const res = await http.post<ThanhToanResponse>(
      `/thanh-toan/${paymentCode}/kiem-tra`,
    );
    return res.data;
  },
};

export default thanhToanService;
```

Xóa `thanhToanCoc` trong `datPhongService.ts`, thêm `xacNhanThanhToanTaiQuay(id, method)` cho admin.

### 6.2. `components/common/BankTransferDetails.tsx`

Thêm prop `qrUrl?` và `bank?` lấy từ API. Không truyền thì fallback về `BANK_TRANSFER_INFO` như cũ để không ảnh hưởng chỗ khác, ví dụ billing nhà hàng.

### 6.3. Component mới `components/payment/SepayPaymentPanel.tsx`

Dùng chung cho **phòng và tour**:

```tsx
import { useEffect, useState } from "react";
import { toast } from "sonner";
import Button from "@/components/common/Button";
import BankTransferDetails from "@/components/common/BankTransferDetails";
import thanhToanService from "@/services/thanhToanService";
import { getErrorMessage } from "@/services/http";
import type { LoaiThanhToan, ThanhToanResponse } from "@/types";

const POLL_INTERVAL_MS = 3000;
const CHECK_COOLDOWN_MS = 5000;

interface Props {
  /** Có sẵn từ response tạo đơn (mọi khách) hoặc từ tra cứu đơn — khi đó không gọi API tạo. */
  initialPayment?: ThanhToanResponse;
  /** Chỉ dùng khi khách CÓ tài khoản mở lại đơn từ "Đặt chỗ của tôi". */
  loai?: LoaiThanhToan;
  doiTuongId?: string;
  onPaid: () => void; // bọc useCallback ở component cha
  onExpired: () => void;
}

export default function SepayPaymentPanel({
  initialPayment,
  loai,
  doiTuongId,
  onPaid,
  onExpired,
}: Props) {
  const [payment, setPayment] = useState<ThanhToanResponse | null>(
    initialPayment ?? null,
  );
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const [secondsLeft, setSecondsLeft] = useState<number | null>(null);

  useEffect(() => {
    if (initialPayment || !loai || !doiTuongId) return;
    thanhToanService
      .taoThanhToan(loai, doiTuongId)
      .then(setPayment)
      .catch((e) => setError(getErrorMessage(e)));
  }, [initialPayment, loai, doiTuongId]);

  // Lưu mã để khách lỡ đóng tab vẫn quay lại được (khách không có tài khoản không có "Đặt chỗ của tôi")
  useEffect(() => {
    if (!payment) return;
    try {
      sessionStorage.setItem(
        "pendingPayment",
        JSON.stringify({
          code: payment.paymentCode,
          bookingCode: payment.bookingCode,
        }),
      );
    } catch {
      /* storage bị chặn */
    }
  }, [payment]);

  // Polling backend: webhook xác nhận xong → tự chuyển màn
  useEffect(() => {
    if (!payment) return;
    const timer = window.setInterval(async () => {
      try {
        const latest = await thanhToanService.layTrangThai(payment.paymentCode);
        if (latest.status === "SUCCEEDED") {
          window.clearInterval(timer);
          onPaid();
        }
        if (latest.status === "FAILED") {
          window.clearInterval(timer);
          onExpired();
        }
      } catch {
        // lỗi mạng tạm thời — lần poll sau thử lại
      }
    }, POLL_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, [payment, onPaid, onExpired]);

  // Đếm ngược thời gian giữ chỗ (PAY-03)
  useEffect(() => {
    if (!payment?.expiresAt) return;
    const expiresAt = new Date(payment.expiresAt).getTime();
    const tick = () =>
      setSecondsLeft(Math.max(0, Math.floor((expiresAt - Date.now()) / 1000)));
    tick();
    const timer = window.setInterval(tick, 1000);
    return () => window.clearInterval(timer);
  }, [payment]);

  const handleCheck = async () => {
    if (!payment) return;
    setChecking(true);
    try {
      const latest = await thanhToanService.kiemTra(payment.paymentCode);
      if (latest.status === "SUCCEEDED") onPaid();
      else toast.info("Chưa nhận được tiền, vui lòng thử lại sau 10–30 giây");
    } catch (e) {
      toast.error(getErrorMessage(e));
    } finally {
      window.setTimeout(() => setChecking(false), CHECK_COOLDOWN_MS); // tránh vượt giới hạn tần suất API SePay
    }
  };

  if (error) return <p className="text-sm text-red-600">{error}</p>;
  if (!payment)
    return <p className="text-sm text-gray-500">Đang tạo mã thanh toán...</p>;

  const mm =
    secondsLeft !== null
      ? String(Math.floor(secondsLeft / 60)).padStart(2, "0")
      : "--";
  const ss =
    secondsLeft !== null ? String(secondsLeft % 60).padStart(2, "0") : "--";

  return (
    <div className="space-y-3">
      <p className="text-center text-sm text-gray-600">
        Đơn <b className="font-mono">#{payment.bookingCode}</b> được giữ trong{" "}
        <b>
          {mm}:{ss}
        </b>
      </p>
      <BankTransferDetails
        amount={payment.amount}
        transferContent={payment.paymentCode}
        qrUrl={payment.qrUrl}
        bank={{
          name: payment.bankCode,
          accountNumber: payment.accountNumber,
          accountHolder: payment.accountHolder,
        }}
        amountLabel="Tổng tiền cần thanh toán (100%)"
      />
      <p className="text-xs italic text-gray-500">
        Giữ nguyên nội dung chuyển khoản <b>{payment.paymentCode}</b>. Đơn chỉ
        được xác nhận khi nhận đủ số tiền.
      </p>
      <Button
        onClick={handleCheck}
        loading={checking}
        disabled={checking}
        className="w-full"
      >
        Tôi đã chuyển khoản
      </Button>
    </div>
  );
}
```

### 6.4. Đặt phòng: `components/booking/accommodation/*`

| File                                                                | Thay đổi                                                                                                                                                                                                                                                                                                                                                      |
| ------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `utils/bookingEstimate.ts`                                        | Bỏ`depositAmount = total × 0.3`, chỉ trả `{ nights, estimatedTotal }`                                                                                                                                                                                                                                                                                   |
| `BookingReviewStep.tsx`                                           | Bỏ dòng "Tiền cọc", hiển thị**"Tổng thanh toán"**. Nút**"Thanh toán"**. Hiện to email nhận xác nhận kèm dòng _"Kiểm tra kỹ email — mã đơn sẽ gửi về đây"_                                                                                                                                                                    |
| `BookingForm` (form bước 1)                                     | Email**bắt buộc**, thêm ô **"Nhập lại email"** khớp nhau (zod `refine`). Khách chưa đăng nhập: ẩn ô CCCD (backend không nhận, đã có sẵn logic `assertIdNumberAllowedAtBooking`)                                                                                                                                             |
| `BookingModal.tsx`                                                | **Bỏ màn chặn "Đăng nhập để đặt phòng"** (nhánh `!isAuthenticated`), chỉ còn gợi ý nhỏ _"Đăng nhập để theo dõi đơn dễ hơn"_. Luồng `form → review → (taoDatPhong → PENDING + payment) → payment → success`. Lưu `createdBooking` (có `createdBooking.payment`) vào state. `handleConfirmPaid` cũ bỏ đi |
| `BookingDepositStep.tsx` → đổi tên `BookingPaymentStep.tsx` | Render`<SepayPaymentPanel initialPayment={createdBooking.payment} onPaid={() => setStep('success')} onExpired={...} />` cho **mọi khách**. Nhánh `guestCheckout` cũ (thanh toán tại quầy) bỏ đi                                                                                                                                              |
| Bước`success`                                                   | Hiện to**mã đơn** + nút sao chép + _"Đã gửi xác nhận tới {email}"_ + link "Tra cứu đơn". Xóa `sessionStorage.pendingPayment`                                                                                                                                                                                                          |
| `DepositPaymentModal.tsx` → đổi tên `PaymentModal.tsx`      | Từ "Đặt chỗ của tôi", đơn`PENDING` còn hạn thì bấm **"Thanh toán"** → mở `SepayPaymentPanel` (backend trả lại đúng mã cũ). **Xóa nút "Giả lập SePay Webhook"**                                                                                                                                                         |
| `page/MyBookings.tsx`                                             | Đổi label`PENDING` thành **"Chờ thanh toán"**, nút "Thanh toán cọc" thành "Thanh toán"                                                                                                                                                                                                                                                        |
| `BookingDetailModal.tsx`                                          | Label "Tiền cọc" → "Đã thanh toán" (vẫn đọc`depositAmount`)                                                                                                                                                                                                                                                                                          |

### 6.5. Đặt tour: `components/tour/TourBookingModal.tsx`

- Cho đặt khi chưa đăng nhập (giống phòng). Email bắt buộc + nhập lại email.
- Sau khi `POST /api/dat-tour` trả về booking:
  - `chargeToRoom = true`: giữ luồng cũ (PAY-06). Lựa chọn này chỉ hiện khi đã đăng nhập và đang lưu trú.
  - Còn lại: chuyển sang bước thanh toán `<SepayPaymentPanel initialPayment={booking.payment} ... />`.
- Màn "Tour của tôi" (khách có tài khoản): booking `PENDING` thì hiện nút "Thanh toán" (`loai="DAT_TOUR" doiTuongId={booking.id}`), đổi label thành "Chờ thanh toán". Kiểm tra `DatTourResponse` có `id` chưa, chưa có thì thêm.

### 6.5b. Trang mới "Tra cứu đơn" (`/tra-cuu-don`, public)

- Thêm `PATH.BOOKING_LOOKUP = '/tra-cuu-don'`, route nằm ngoài nhóm route cần đăng nhập trong `App.tsx`. Đặt link ở header/footer.
- Form: mã đơn + email, gọi `POST /api/tra-cuu-don`. Đọc sẵn `?code=` từ link trong email.
- Kết quả: thông tin rút gọn (§5.13). Nếu còn `PENDING` và có `paymentCode` thì hiện `SepayPaymentPanel` với `initialPayment = await thanhToanService.layTrangThai(paymentCode)`.
- Khi mở trang chủ mà `sessionStorage.pendingPayment` còn, hiện banner _"Bạn có đơn đang chờ thanh toán"_ dẫn tới trang này.

### 6.6. Admin

- `ADMIN_RESERVATIONS`: nút cũ "Xác nhận cọc" đổi thành **"Xác nhận đã thu tiền tại quầy"** (chọn CASH/CARD) → `POST /api/dat-phong/admin/{id}/xac-nhan-thanh-toan`. Cột "Khách" ghi rõ _"Không có tài khoản"_ khi `nguoiDungId` null.
- Màn order F&B của nhân viên (room service): cho nhập **mã đơn / số phòng** để tìm lượt lưu trú CHECKED_IN (§5.14a).
- Lễ tân đặt tour hộ khách đang lưu trú: chọn lượt lưu trú → `chargeToRoom` (§5.14b).
- Màn nhật ký email (tùy chọn): liệt kê `nhat_ky_thong_bao` FAILED để bấm gửi lại (đặt lại `QUEUED`).
- Admin tour: chỉ nên cho bấm CONFIRMED với booking đã thanh toán hoặc chargeToRoom. Nếu không, admin xác nhận tay sẽ lách được PAY-02.
- `PATH.ADMIN_TRANSACTIONS` (`/admin/thanh-toan`) đã có path nhưng chưa có trang. Làm sau để liệt kê bảng `thanh_toan` đối soát (lọc FAILED có tiền về để hoàn tiền).

---

## 7. Kiểm thử

### 7.1. Giả lập webhook bằng curl (không tốn tiền)

```bash
curl -X POST http://localhost:8080/api/webhooks/sepay \
  -H "Content-Type: application/json" \
  -H "Authorization: Apikey <SEPAY_WEBHOOK_API_KEY>" \
  -d '{"id":900001,"gateway":"MBBank","transactionDate":"2026-10-09 10:30:15","accountNumber":"0123456789","code":null,"content":"PNXXXXXXXX thanh toan","transferType":"in","transferAmount":5000000,"accumulated":0,"subAccount":null,"referenceCode":"FT000001","description":""}'
```

Thay `PNXXXXXXXX` và `transferAmount` theo màn QR. Trong khoảng 3 giây FE sẽ chuyển sang màn thành công.

### 7.2. Test case

| Case                                                                                   | Kỳ vọng                                                                                                                       |
| -------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| Phòng: đúng mã, đủ 100%                                                          | `thanh_toan` SUCCEEDED, `dat_phong` CONFIRMED, `deposit_amount = estimated_total`                                         |
| Tour: đúng mã, đủ tiền                                                           | SUCCEEDED,`dat_tour` CONFIRMED, có `qr_ticket_code`, có thông báo vé                                                   |
| Chuyển thiếu                                                                         | INITIATED, log warn, hết 15' thì đơn CANCELLED                                                                              |
| Quá 15' không chuyển                                                                | `thanh_toan` FAILED, đơn CANCELLED, phòng/chỗ tour được nhả (`booked_seats` giảm)                                  |
| Tiền về sau khi hết hạn                                                            | Không đổi trạng thái, log error "cần hoàn tiền"                                                                         |
| SePay gửi lại cùng`id`                                                            | 200, không xử lý lần 2                                                                                                      |
| Webhook và nút "Tôi đã chuyển khoản" cùng lúc                                 | Chỉ xác nhận 1 lần                                                                                                          |
| Sai / thiếu`Authorization` webhook                                                  | 401                                                                                                                             |
| `GET /api/thanh-toan/{code}` không đăng nhập                                     | 200,**không** có tên/email/SĐT trong response                                                                         |
| Tour`chargeToRoom = true` gọi `/thanh-toan/sepay`                                 | 400                                                                                                                             |
| Khách**không tài khoản** đặt phòng → trả đủ                           | Đơn CONFIRMED,`nguoi_dung_id` NULL, `nhat_ky_thong_bao` BOOKING_CONFIRM: QUEUED → SENT (mode log: thấy email trong log) |
| Khách không tài khoản đặt tour → trả đủ                                      | CONFIRMED, có vé, TOUR_TICKET_QR → SENT                                                                                      |
| Đặt online thiếu email                                                              | 400                                                                                                                             |
| Tra cứu đúng mã + đúng email (khác hoa thường)                                | 200, dữ liệu đã che                                                                                                         |
| Tra cứu đúng mã + sai email / mã không tồn tại                                 | Cùng 404 "Không tìm thấy đơn phù hợp"                                                                                   |
| Spam`POST /api/dat-phong` > giới hạn/phút từ 1 IP                                | 429                                                                                                                             |
| Email/SĐT đã có 2 đơn PENDING tạo thêm                                         | 400/409                                                                                                                         |
| Khách không tài khoản đã check-in, nhân viên order room service theo mã đơn | Order tạo được,`charge-to-room` → folio có dòng FNB                                                                    |
| Lễ tân đặt tour chargeToRoom cho khách không tài khoản đang lưu trú         | Tạo được, folio có dòng TOUR khi xác nhận                                                                               |
| Checkout khách không tài khoản                                                     | Hóa đơn = phòng (đã trả) + F&B + tour; chỉ phải trả phần phát sinh                                                  |
| Transaction xác nhận rollback                                                        | Không có email QUEUED (cùng transaction)                                                                                     |
| Mở lại "Thanh toán" từ "Đặt chỗ của tôi" khi còn hạn                        | Đúng mã & QR cũ, đồng hồ đếm tiếp                                                                                     |
| Check-in đơn đã trả đủ                                                          | Folio có dòng ghi có = tổng tiền, số dư phòng = 0                                                                       |

### 7.3. Test thật end-to-end

Bật ngrok + webhook (§4.4) hoặc dùng nút "Tôi đã chuyển khoản" (§8). Tạo một hạng phòng hoặc tour giá ~2.000đ để test, quét QR bằng app ngân hàng, rồi xem **Nhật ký WebHooks** và log backend.

---

## 8. Chạy chỉ localhost (không webhook) & cập nhật UI

| Môi trường           | SePay báo về backend bằng                                                               | UI tự cập nhật nhờ                        |
| ----------------------- | ------------------------------------------------------------------------------------------ | --------------------------------------------- |
| Localhost, không ngrok | Nút**"Tôi đã chuyển khoản"** → backend gọi SePay API (§5.7`kiemTraQuaSepayApi`) | Kết quả của nút bấm                      |
| Backend mở qua ngrok   | Webhook (§5.10)                                                                           | Polling 3s (§6.3), nút bấm làm dự phòng |
| Demo lỗi mạng         | Lễ tân "Xác nhận đã thu tiền" hoặc curl giả lập (§7.1)                          | Polling 3s                                    |

- SePay **chỉ gọi vào server** (webhook), không đẩy gì xuống trình duyệt. Polling 3 giây là đủ, **không cần socket.io**. Nếu sau này cần realtime trên Spring thì dùng SSE (`SseEmitter`) hoặc WebSocket/STOMP.
- API SePay có giới hạn tần suất, nên chỉ gọi khi khách bấm nút (đã có cooldown 5 giây), không poll SePay liên tục.
- Bấm nút mà chưa thấy tiền thì **không** báo "đặt thất bại". Ngân hàng và SePay thường đồng bộ trễ vài giây đến vài chục giây.

---

## 9. Lỗi hay gặp

- **Webhook 401**: thiếu tiền tố `Apikey `, hoặc `.env` chưa load (backend phải chạy với working dir chứa `.env`, vì `BackendApplication` dùng `Dotenv.configure().ignoreIfMissing()`).
- **Webhook 403/302**: quên thêm `/api/webhooks/**` vào `PUBLIC_ENDPOINTS`.
- **Lệch số tiền**: FE phải hiển thị `payment.amount` từ API, **không** tự tính lại bằng `computeBookingEstimate`.
- **`Data truncated for column 'payment_scope'`**: chưa chạy câu `ALTER` ở §5.1.
- **`@Transactional` không có tác dụng**: gọi hàm transactional từ chính class của nó. Đó là lý do tách `PaymentConfirmer` / `PaymentExpirer`.
- **Ngân hàng đổi nội dung chuyển khoản**: đã có regex `PN[A-Z0-9]{8}` trên cả `code` lẫn `content`.
- **ngrok đổi URL**: cập nhật lại webhook trên SePay mỗi lần restart ngrok.

---

## 10. Thứ tự làm đề xuất (~3 ngày cho 1 người, nên chia 2–3 người)

1. SePay: tài khoản, ngân hàng, mã thanh toán, API Key, API Token (§4)
2. DB `ROOM_PREPAID` + `ThanhToanRepository` + DTO (§5.1–5.5)
3. Sửa `DatPhongServiceImpl` / `TourServiceImpl`: bỏ cọc, mã đơn ngẫu nhiên, bắt buộc email, trả `payment` khi tạo đơn (§5.6)
4. `ThanhToanService` + `PaymentConfirmer` + controllers + security (§5.7, 5.8, 5.10, 5.11), test bằng curl (§7.1)
5. Job hết hạn (§5.9)
6. Email outbox + job gửi (§5.12). Demo bằng `mail.mode=log` trước, SMTP sau
7. Tra cứu đơn (§5.13) + rate limit / giới hạn đơn chờ (§5.15)
8. Folio cho khách không tài khoản: room service, tour chargeToRoom do nhân viên (§5.14)
9. FE: `SepayPaymentPanel` → luồng phòng → luồng tour → trang tra cứu → admin (§6)
10. Test thật (§7.3)
11. Cập nhật tài liệu: Business Rules (bỏ cọc, thêm PAY-01…11), `02_Third_Party_Integrations.md`, Screen Flow (thêm màn "Tra cứu đơn", bỏ màn chặn đăng nhập), Test Plan

> Nếu thiếu thời gian, có thể cắt theo thứ tự: SMTP thật (để mode log) → captcha → trang tra cứu (email vẫn có mã đơn, lễ tân tra giúp).

---

## Phụ lục A — Mở rộng sau

- **Hủy đơn đã thanh toán / hoàn tiền**: khách hủy đơn `CONFIRMED` thì tính `refund_amount` theo chính sách, tạo bản ghi `thanh_toan` scope `REFUND` (`refund_of_id` trỏ về giao dịch gốc), rồi kế toán chuyển khoản trả lại thủ công. SePay chỉ ghi nhận tiền vào, không tự hoàn tiền.
- **F&B**: tái dùng `ThanhToanService`, thêm `LoaiThanhToan.DON_MON` → scope `FNB_DIRECT`.
- **Realtime**: dự án đã có `KotRealtimeService`, có thể đẩy sự kiện thanh toán qua cùng cơ chế. Với đồ án thì polling là đủ.

## Phụ lục B — Khi nào chọn VNPay Sandbox

- Demo bắt buộc offline / không có Internet công khai, hoặc không ai muốn liên kết TK ngân hàng thật.
- Giảng viên yêu cầu luồng redirect cổng thanh toán (thẻ ATM/Visa).

Khi đó đăng ký `https://sandbox.vnpayment.vn/devreg/` để lấy `vnp_TmnCode` + `vnp_HashSecret`, dùng code mẫu Java chính thức của VNPay, test bằng thẻ NCB trong tài liệu sandbox. Toàn bộ phần thiết kế ở trên (đơn PENDING giữ chỗ, `thanh_toan`, `PaymentConfirmer`, job hết hạn) vẫn dùng lại được, chỉ thay `method = VNPAY` và nguồn xác nhận là IPN/Return URL của VNPay.
