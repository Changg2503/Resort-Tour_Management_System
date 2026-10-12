# Ý TƯỞNG TRIỂN KHAI: YÊU CẦU XÓA DỮ LIỆU THEO **CHỦ THỂ DỮ LIỆU**

> Phạm vi: mở rộng UC05 (quyền xóa dữ liệu, NĐ 356/2025) để xử lý trường hợp **đặt hộ**: khách A có tài khoản đặt phòng/tour giúp khách B (không có tài khoản). Khi có yêu cầu xóa dữ liệu của B, hệ thống phải **hiển thị và xóa dữ liệu của B**, không đụng tới tài khoản A.
>
> Tài liệu này là **đề xuất thiết kế**, chưa có code. Mục 1 mô tả hiện trạng, đã đối chiếu với code ngày 12/10/2026.

---

## 1. Hiện trạng (UC05 đang có)

| Thành phần | Đang làm gì |
|---|---|
| `POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa` | Chỉ **tài khoản GUEST đang đăng nhập** gửi được; nhập lại mật khẩu; chặn nếu còn booking CONFIRMED/CHECKED_IN hoặc đã có yêu cầu mở |
| `yeu_cau_du_lieu` | Gắn cứng `nguoi_dung_id NOT NULL`, tức yêu cầu luôn thuộc về **một tài khoản** |
| Admin duyệt → `DataAnonymizationService.anonymize(userId)` | Ẩn danh **toàn bộ** dữ liệu theo `nguoi_dung_id`: hồ sơ CCCD, consent, mọi `dat_phong` / `dat_tour` / `dat_ban` của tài khoản, khai báo lưu trú (nếu đã khai báo + đã check-out), rồi khóa tài khoản (`ANONYMIZED`) |

### Vấn đề với trường hợp đặt hộ
Khi A đặt hộ B, đơn có `dat_phong.nguoi_dung_id = A` nhưng `contact_name/email/phone`, CCCD và khai báo lưu trú lại là **dữ liệu của B**.

1. **B không gửi được yêu cầu**, vì B không có tài khoản, mà API bắt buộc đăng nhập.
2. **Xóa nhầm chủ thể.** Muốn xóa dữ liệu của B thì cách duy nhất hiện tại là A gửi yêu cầu, và khi đó `anonymize(A)` xóa sạch **tài khoản A** cùng mọi đơn khác của A.
3. **A xóa tài khoản thì dữ liệu của B bị xóa theo** dù B không yêu cầu. Ngược lại, nếu muốn giữ đơn của B thì code hiện tại không phân biệt được đâu là dữ liệu của A, đâu là của B.
4. **Không có khái niệm "người sử dụng dịch vụ"** tách khỏi "người đặt". Thông tin đó đang ngầm nằm trong `contact_*`.

---

## 2. Nguyên tắc thiết kế

1. **Chủ thể dữ liệu (data subject) là người mà dữ liệu nói về, không phải người đã bấm đặt.** Với đơn đặt hộ: người đặt là A (tài khoản), người sử dụng dịch vụ là B (`contact_*`, CCCD, khai báo lưu trú).
2. **Phạm vi xóa = dữ liệu của chủ thể yêu cầu, ở đúng các bản ghi của họ.** Không xóa tài khoản A khi B yêu cầu, và ngược lại.
3. **Xác minh danh tính chủ thể** trước khi hiển thị hoặc xóa. B không có mật khẩu, nên xác minh bằng **OTP gửi tới email/SĐT liên hệ của B** trên đơn. Không gửi OTP cho A.
4. **Giữ phần pháp luật bắt buộc lưu**: số tiền, ngày, mã giao dịch (chứng từ kế toán); khai báo lưu trú chưa gửi công an hoặc chưa quá 30 ngày sau check-out (Luật Cư trú, BR-LEGAL-08). Những phần này chỉ ẩn danh tên, **không xóa bản ghi**.
5. **Không lộ dữ liệu qua chức năng tra cứu.** Mọi màn hình trước khi xác minh xong chỉ hiện dữ liệu đã che.

---

## 3. Các kịch bản

| # | Ai gửi | Xóa dữ liệu của ai | Xác minh | Ghi chú |
|---|---|---|---|---|
| **S1** | A (có tài khoản) | A, gồm tài khoản và các đơn **A tự sử dụng** | Mật khẩu (như hiện tại) | Đơn A đặt hộ B: **không xóa dữ liệu của B**, chỉ gỡ liên kết với A (xem 6.3) |
| **S2** | B (không tài khoản) | B, trên các đơn B là người sử dụng dịch vụ (kể cả đơn A đặt hộ) | OTP tới email/SĐT liên hệ của B trên đơn | **Trọng tâm của yêu cầu này** |
| **S3** | A thay mặt B | B | OTP gửi tới **B** (không phải A); B bấm xác nhận thì yêu cầu mới được ghi nhận | A chỉ "khởi tạo hộ", quyết định thuộc về B |
| **S4** | B có tài khoản riêng (khác A) | B | Đăng nhập tài khoản B, hệ thống gom thêm các đơn có `contact_email` / `contact_phone` trùng với B | Sau xác minh, gộp S1 (tài khoản B) với S2 (đơn người khác đặt hộ B) |

---

## 4. Nhận diện "người sử dụng dịch vụ" trên đơn

### 4.1. Ghi nhận từ lúc đặt (đề xuất thêm)
Form đặt phòng / tour thêm lựa chọn: **"Tôi đặt cho người khác"**.
- Không tích: người sử dụng = chủ tài khoản. `contact_*` mặc định lấy từ tài khoản.
- Có tích: `contact_*` là thông tin của **người sử dụng (B)**. Ghi thêm cờ `booked_on_behalf = 1`.

Cột mới trên `dat_phong` và `dat_tour`:

| Cột | Kiểu | Ý nghĩa |
|---|---|---|
| `booked_on_behalf` | TINYINT(1) | 1 = đặt hộ, `contact_*` là của người khác |
| `contact_email_hash` | CHAR(64) | SHA-256(lowercase email): tìm đơn của B mà không cần quét plaintext, và vẫn tìm được sau khi đã ẩn danh một phần |
| `contact_phone_hash` | CHAR(64) | SHA-256(SĐT chuẩn hóa) |

Đơn cũ không có cờ thì suy luận: `booked_on_behalf = (contact_email ≠ email tài khoản) AND (contact_phone ≠ phone tài khoản)`. Kết quả suy luận chỉ dùng để **gợi ý cho admin**, không tự động quyết định.

### 4.2. Khách lưu trú khác (không phải người liên hệ)
`khai_bao_luu_tru` chứa từng khách lưu trú, có CCCD đã mã hóa nhưng **chưa có hash**. Đề xuất thêm `id_number_hash` (cùng HMAC như `dat_phong.id_number_hash`), để chủ thể là một khách đi cùng cũng tìm được bản khai báo của mình bằng số giấy tờ (đã xác minh).

---

## 5. Luồng S2: B (không tài khoản) yêu cầu xóa dữ liệu

```mermaid
sequenceDiagram
    actor B as Khách B (không tài khoản)
    participant FE as Trang "Yêu cầu xóa dữ liệu" (public)
    participant BE as Backend
    participant Admin

    B->>FE: Nhập email hoặc SĐT đã dùng khi được đặt hộ (+ 1 mã đơn bất kỳ)
    FE->>BE: POST /api/yeu-cau-du-lieu/chu-the/bat-dau
    BE->>BE: Tìm đơn theo contact_email_hash / contact_phone_hash (luôn trả cùng một thông báo, chống dò)
    BE-->>B: Gửi OTP 6 số tới đúng email/SĐT đó (hạn 10 phút, tối đa 5 lần nhập)
    B->>FE: Nhập OTP
    FE->>BE: POST /api/yeu-cau-du-lieu/chu-the/xac-minh
    BE-->>FE: Phiên xác minh ngắn hạn + DANH SÁCH đơn của B (đã che): mã đơn, loại, ngày, trạng thái, "đặt bởi: tài khoản khác"
    B->>FE: Chọn đơn cần xóa dữ liệu (hoặc "tất cả") + lý do
    FE->>BE: POST /api/yeu-cau-du-lieu/chu-the/gui
    BE->>BE: Tạo yeu_cau_du_lieu (subject_type = BOOKING_GUEST) + các dòng mục tiêu
    Admin->>BE: Xem yêu cầu: chủ thể = B (đã che), danh sách bản ghi sẽ bị ảnh hưởng, A chỉ hiện "người đặt hộ"
    Admin->>BE: Duyệt
    BE->>BE: Ẩn danh dữ liệu của B trên đúng các bản ghi đã chọn — KHÔNG đụng tài khoản A
    BE-->>B: Thông báo hoàn tất (qua email/SĐT của B)
```

**Hiển thị cho B sau khi xác minh** (ví dụ):

| Mã đơn | Dịch vụ | Ngày | Trạng thái | Người đặt |
|---|---|---|---|---|
| BK-20261003-7F2A1C | Deluxe Ocean View | 05/10 → 07/10/2026 | Đã trả phòng | Người khác đặt hộ |
| TOUR-20261004-91BC02 | Bà Nà Hills | 06/10/2026 | Hoàn thành | Người khác đặt hộ |

Không hiển thị tên, email hay SĐT của A, chỉ ghi "người khác đặt hộ".

---

## 6. Quy tắc xóa (ẩn danh) theo bản ghi

### 6.1. Dữ liệu của B trên đơn được chọn (S2 / S3)

| Bảng / cột | Hành động | Lý do giữ / xóa |
|---|---|---|
| `dat_phong.contact_name` | → `Anonymous_<8 ký tự id yêu cầu>` | Giữ được dòng đơn để đối soát |
| `dat_phong.contact_email`, `contact_phone`, `special_request` | → NULL | PII của B |
| `dat_phong.contact_email_hash`, `contact_phone_hash` | Giữ để chặn trùng yêu cầu, hoặc xóa nếu muốn "quên hoàn toàn" (nhóm chốt) | Hash một chiều, không đọc ngược được |
| `dat_phong.id_number_encrypted`, `id_number_hash` | → NULL | CCCD của B |
| `khai_bao_luu_tru` của đơn | Đã khai báo công an (`exported_at`) **và** quá 30 ngày sau check-out → **xóa**; còn lại → **giữ**, đánh dấu chờ job BR-LEGAL-08 xử lý | Luật Cư trú |
| `dat_tour.contact_name/phone/email`, `special_requests` | Như `dat_phong` | PII của B |
| `thanh_toan`, `hoa_don`, `giao_dich_so_khach` | **Giữ** số tiền, ngày, mã; `gateway_response` → NULL | Luật Kế toán (chứng từ); `gateway_response` có thể chứa tên chủ tài khoản ngân hàng |
| `nguoi_dung` **A** | **Không đổi** | A không phải chủ thể |
| Đơn khác của A mà A tự sử dụng | **Không đổi** | Không phải dữ liệu của B |

### 6.2. Điều kiện chặn
- Đơn của B đang **CONFIRMED / CHECKED_IN** thì chưa xóa, vì còn đang sử dụng dịch vụ (BR-BIZ-10). Cho gửi yêu cầu nhưng giữ ở PROCESSING, job thử lại sau khi đơn kết thúc (giống `retryProcessing` hiện có).
- Folio đơn đó còn **dư nợ** thì chặn, vì phải tất toán trước.
- Đơn **PENDING** chưa thanh toán thì hủy luôn và trả phòng/chỗ (dùng `huyDoQuaHanThanhToan`).

### 6.3. Khi A tự xóa tài khoản (S1): sửa lại hành vi hiện tại
`anonymize(A)` hiện ẩn danh **mọi** đơn có `nguoi_dung_id = A`. Đề xuất tách:
- Đơn **A tự sử dụng** (`booked_on_behalf = 0`): ẩn danh như hiện tại.
- Đơn **A đặt hộ** (`booked_on_behalf = 1`): **giữ nguyên dữ liệu của B**, chỉ đặt `nguoi_dung_id = NULL`. Dữ liệu của B tiếp tục theo chính sách lưu trữ chung và B tự yêu cầu xóa theo S2 nếu muốn.

Đây là quyết định nghiệp vụ, **nhóm cần chốt**. Phương án thay thế là xóa luôn dữ liệu B theo A, đơn giản hơn nhưng sai chủ thể.

---

## 7. Thay đổi dữ liệu (đề xuất)

### 7.1. `yeu_cau_du_lieu`
| Thay đổi | Mô tả |
|---|---|
| `nguoi_dung_id` → **NULL được** | Yêu cầu của B không gắn tài khoản |
| `subject_type ENUM('ACCOUNT','BOOKING_GUEST')` | S1/S4 = ACCOUNT; S2/S3 = BOOKING_GUEST |
| `subject_email_hash`, `subject_phone_hash` CHAR(64) | Chủ thể là ai, ở dạng hash; chặn trùng yêu cầu đang mở |
| `subject_name_masked` VARCHAR(150) | Tên đã che (`N***** V** B`) để admin nhận diện |
| `initiated_by_user_id` CHAR(36) NULL | S3: A khởi tạo hộ (chỉ để audit) |
| `verified_at`, `verification_channel ENUM('PASSWORD','EMAIL_OTP','SMS_OTP')` | Bằng chứng đã xác minh chủ thể |

### 7.2. Bảng mới `yeu_cau_du_lieu_muc_tieu` (các bản ghi bị ảnh hưởng)
```sql
CREATE TABLE yeu_cau_du_lieu_muc_tieu (
    id            CHAR(36)   NOT NULL DEFAULT (UUID()),
    yeu_cau_id    CHAR(36)   NOT NULL,
    target_type   ENUM('DAT_PHONG','DAT_TOUR','DAT_BAN','KHAI_BAO_LUU_TRU') NOT NULL,
    target_id     CHAR(36)   NOT NULL,
    status        ENUM('PENDING','DONE','KEPT_BY_LAW','BLOCKED') NOT NULL DEFAULT 'PENDING',
    note          VARCHAR(255) NULL,          -- vd "giữ theo Luật Cư trú tới 2026-11-07"
    processed_at  DATETIME     NULL,
    CONSTRAINT pk_ycdl_mt PRIMARY KEY (id),
    CONSTRAINT fk_ycdl_mt_yc FOREIGN KEY (yeu_cau_id) REFERENCES yeu_cau_du_lieu (id) ON DELETE CASCADE
) ENGINE = InnoDB;
```
Admin xem trước được chính xác những gì sẽ bị xóa, còn B xem được kết quả từng bản ghi: đã xóa / giữ theo luật.

### 7.3. OTP xác minh chủ thể
Bảng `xac_minh_chu_the(id, channel, target_hash, otp_hash, expires_at, attempts, verified_at, ip)`. Lưu **hash** của OTP, không lưu plaintext. Hạn 10 phút, tối đa 5 lần nhập.

---

## 8. API (phác thảo)

| Method | Endpoint | Auth | Mô tả |
|---|---|---|---|
| POST | `/api/yeu-cau-du-lieu/chu-the/bat-dau` | Public + rate limit | `{ email \| phone, bookingCode? }` → gửi OTP nếu tìm thấy; **luôn trả cùng thông báo** |
| POST | `/api/yeu-cau-du-lieu/chu-the/xac-minh` | Public + rate limit | `{ verificationId, otp }` → token ngắn hạn (15 phút) + danh sách đơn đã che |
| POST | `/api/yeu-cau-du-lieu/chu-the/gui` | Token xác minh | `{ targetIds[], reason }` → tạo yêu cầu `BOOKING_GUEST` |
| GET | `/api/yeu-cau-du-lieu/chu-the/{id}` | Token xác minh | Trạng thái yêu cầu + kết quả từng mục tiêu |
| POST | `/api/yeu-cau-du-lieu/gui-yeu-cau-xoa` | Đăng nhập (giữ nguyên) | S1, sửa hành vi theo 6.3 |
| POST | `/api/yeu-cau-du-lieu/thay-mat` | Đăng nhập (A) | S3: A chọn đơn mình đặt hộ → hệ thống gửi OTP/link xác nhận cho **B** |
| GET | `/api/yeu-cau-du-lieu/admin/{id}/xem-truoc` | ADMIN | Danh sách mục tiêu + dự kiến xóa / giữ theo luật |

---

## 9. Giao diện (phác thảo)

- **Trang public "Yêu cầu xóa dữ liệu"** (link ở footer, cạnh "Tra cứu đơn"): nhập email/SĐT, nhập OTP, xem danh sách đơn đã che, chọn đơn, gửi.
- **Profile → Quyền riêng tư** (tài khoản A):
  - "Xóa dữ liệu tài khoản của tôi" (S1, như hiện tại).
  - Mục mới **"Đơn tôi đặt hộ người khác"**: liệt kê các đơn `booked_on_behalf`, kèm nút "Gửi yêu cầu xóa cho người sử dụng". Nút này gửi xác nhận tới B (S3). A **không** xóa trực tiếp được.
- **Admin → Yêu cầu dữ liệu**: hiện thêm cột "Chủ thể" (Tài khoản / Khách được đặt hộ), tên đã che, kênh xác minh, và bảng "Bản ghi bị ảnh hưởng" trước khi bấm Duyệt.

---

## 10. Bảo mật & tuân thủ
- **Chống dò** email/SĐT: `bat-dau` luôn trả cùng thông báo và cùng thời gian phản hồi, có rate limit theo IP và theo hash đích (ví dụ 3 OTP/giờ).
- **Không lộ dữ liệu của A cho B và ngược lại.** B chỉ thấy "người khác đặt hộ"; A chỉ thấy tên B đã che.
- **Audit (BR-LEGAL-05)**: ghi `DATA_ERASURE_REQUESTED`, `..._VERIFIED`, `..._EXECUTED` kèm `subject_type` và số bản ghi; **không ghi PII**.
- **SLA 72 giờ (BR-LEGAL-03)**: giữ cơ chế `due_at`, `escalateUnreviewed`, `retryProcessing` hiện có cho cả loại yêu cầu mới.
- **Kênh OTP**: dùng `EmailService` đang có (mode log khi dev). Gửi SMS cần nhà cung cấp, có thể để giai đoạn sau.

---

## 11. Trường hợp biên
| Tình huống | Xử lý |
|---|---|
| B dùng cùng email cho nhiều đơn, do nhiều người đặt hộ | Gom tất cả theo `contact_email_hash` sau khi xác minh |
| A đặt hộ nhưng nhập email **của A** vào `contact_email` | B không xác minh được qua email. Cho phép xác minh bằng SĐT, hoặc B đến quầy kèm CCCD (lễ tân xác minh, tạo yêu cầu thay) |
| B là khách đi cùng (không phải người liên hệ) | Tìm theo `khai_bao_luu_tru.id_number_hash` (mục 4.2), xác minh tại quầy bằng giấy tờ |
| B sau này tạo tài khoản bằng cùng email | Theo S4: gộp yêu cầu tài khoản B với các đơn người khác đặt hộ B |
| Đơn đã ẩn danh trước đó | Bỏ qua, đánh dấu mục tiêu `DONE` |

---

## 12. Đề xuất triển khai theo giai đoạn
1. **Giai đoạn 1 (tối thiểu cho demo):** thêm `booked_on_behalf` + hash liên hệ; luồng S2 với OTP email (mode log); bảng mục tiêu; admin xem trước rồi duyệt; hàm `anonymizeBookingSubject(targetIds)` tách riêng khỏi `anonymize(userId)`.
2. **Giai đoạn 2:** sửa S1 theo 6.3; luồng S3 (A khởi tạo, B xác nhận); mục "Đơn tôi đặt hộ" trong Profile.
3. **Giai đoạn 3:** hash CCCD cho `khai_bao_luu_tru`; xác minh tại quầy; SMS OTP.

**Cần nhóm chốt trước khi code:**
- (a) Khi A xóa tài khoản thì giữ hay xóa dữ liệu của B (mục 6.3).
- (b) Sau khi xóa thì giữ hay xóa hash liên hệ (mục 6.1).
- (c) S3 có cần B xác nhận không, hay cho A xóa trực tiếp.
- (d) Có bắt buộc tích "Tôi đặt cho người khác" khi đặt không.
