# Truy vết luồng code: Xóa tài khoản (UC05) & Tự động xóa dữ liệu theo đơn

> **Traceability:** UC05 (Quyền xóa dữ liệu cá nhân) · NĐ 356/2025 (Điều 5 khoản 4) · Luật Cư trú
> · BR-LEGAL-01/02/03/04/05/08, BR-DATA-04, BR-BIZ-10, EF05-A, EF05-B
>
> Tài liệu ghi theo **tên hàm** (không ghi số dòng). Muốn nhảy tới code: `Ctrl+Shift+F` tìm đúng tên hàm.
> Thiết kế gốc: `08_Data_Erasure_Request_Design.md` · Kịch bản test: `09_Data_Erasure_Test_Plan.md`.

## 0. Hai cơ chế khác nhau — đừng nhầm

|                     | **A. Xóa tài khoản (UC05)**                                                                                 | **B. Tự động xóa dữ liệu theo đơn**                                           |
| ------------------- | -------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------- |
| Ai khởi động     | **Khách** tự gửi yêu cầu, **ADMIN** duyệt                                                          | **Job** tự quét đơn đã kết thúc; nhân viên chỉ hoãn / xóa sớm           |
| Phạm vi            | **Toàn bộ** dữ liệu cá nhân của 1 tài khoản (mọi đơn phòng, tour, đặt bàn, hồ sơ, consent…) | **Từng đơn** (phòng hoặc tour), kể cả đơn của khách không có tài khoản |
| Tài khoản         | Bị ẩn danh + soft delete, không đăng nhập được nữa                                                         | **Không đụng** tới tài khoản người đặt                                      |
| Thời điểm        | Ngay khi ADMIN duyệt (lỗi thì job thử lại, hạn 72h)                                                            | 7 ngày sau khi đơn kết thúc (`purge-after-hours = 168`)                              |
| Bảng điều khiển | `yeu_cau_du_lieu`                                                                                                  | `hang_cho_xoa_du_lieu`                                                                    |
| Màn hình admin    | `/admin/yeu-cau-du-lieu?tab=tai-khoan` (MANAGER, ADMIN)                                                            | `/admin/yeu-cau-du-lieu` tab "Theo đơn" (RECEPTIONIST, MANAGER, ADMIN)                  |
| Service lõi        | `YeuCauDuLieuServiceImpl` + `DataAnonymizationService.anonymize()`                                               | `PersonalDataPurgeService` + `PersonalDataPurgeScheduler`                               |

**Nguyên tắc chung của cả hai:** xóa dữ liệu **định danh** (tên, email, SĐT, CCCD, ghi chú tự do có thể chứa thông tin sức khỏe), **GIỮ** dữ liệu **kế toán** (số tiền, ngày, trạng thái đơn, mã giao dịch, folio) để làm chứng từ ≥ 5 năm (BR-LEGAL-08).

Ngoài ra còn một job thứ ba, **C. Lưu trữ giấy tờ** (`DataRetentionScheduler`): xóa ảnh CCCD và khai báo lưu trú 30 ngày sau check-out (mục 3).

---

## 1. A — Xóa tài khoản (UC05)

### 1.1 Vòng đời yêu cầu

```
RECEIVED ──ADMIN duyệt──► PROCESSING ──thực thi ẩn danh OK──► COMPLETED
    │                         │
    └──ADMIN từ chối──► REJECTED   └──thực thi lỗi / khách còn đơn đang hoạt động
                                     → giữ PROCESSING, job 02:00 thử lại (hạn 72h)
```

| Trạng thái           | Ý nghĩa                                                    | Cột được ghi                                                  |
| ---------------------- | ------------------------------------------------------------ | ----------------------------------------------------------------- |
| `RECEIVED`           | Khách vừa gửi, chờ ADMIN xét                            | `requested_at`, `reason`                                      |
| `PROCESSING`         | ADMIN đã duyệt, đang / sẽ thực thi                     | `approved_at`, `due_at = approved_at + 72h`, `processed_by` |
| `COMPLETED`          | Đã ẩn danh xong                                           | `processed_at`                                                  |
| `REJECTED`           | ADMIN từ chối (bắt buộc lý do)                          | `reject_reason`, `processed_at`, `processed_by`             |
| (cờ) `escalated_at` | Quá 72h vẫn `RECEIVED` → đã cảnh báo admin (EF05-B) | —                                                                |

### 1.2 Bước 1 — Khách gửi yêu cầu

| # | File                                                                          | Hàm               | Làm gì                                                                                                                                      |
| - | ----------------------------------------------------------------------------- | ------------------ | --------------------------------------------------------------------------------------------------------------------------------------------- |
| 1 | `frontend/src/page/Profile.tsx` (tab `quyen-rieng-tu`, chỉ GUEST)        | —                 | Hiện `PrivacySection`                                                                                                                      |
| 2 | `components/profile/PrivacySection.tsx` + `hooks/useMyErasureRequests.ts` | —                 | Nút "Xóa tài khoản" **bị khóa** khi đã có yêu cầu `RECEIVED` / `PROCESSING`; hiện lịch sử (`ErasureRequestHistory`) |
| 3 | `components/profile/ErasureRequestModal.tsx`                                | submit             | Nhập **mật khẩu hiện tại** (bắt buộc) + lý do (≤ 500 ký tự)                                                                  |
| 4 | `services/yeuCauDuLieuService.ts`                                           | `guiYeuCauXoa()` | `POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa`                                                                                                 |
| 5 | `controller/YeuCauDuLieuController.java`                                    | `guiYeuCauXoa()` | `@PreAuthorize("isAuthenticated()")`                                                                                                        |
| 6 | `service/impl/YeuCauDuLieuServiceImpl.java`                                 | `guiYeuCauXoa()` | Xem các kiểm tra bên dưới                                                                                                                |

Bên trong `guiYeuCauXoa()` — `@Transactional(noRollbackFor = CommonException.class)` (lỗi nghiệp vụ không rollback, để **giữ bộ đếm sai mật khẩu**):

| # | Kiểm tra                                                                                                                                                  | Không thỏa                                                    |
| - | ---------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------- |
| 1 | `findForUpdateByEmail()` — **khóa dòng** người dùng (gửi song song không đếm thiếu lần sai mật khẩu)                                 | `401`                                                         |
| 2 | Chỉ tài khoản **GUEST** (có bất kỳ vai trò khác GUEST → nhân viên)                                                                        | `403` "Tài khoản nhân viên không dùng chức năng này" |
| 3 | `NguoiDungService.verifyPasswordWithLockout()` — sai mật khẩu **tính vào bộ đếm khóa tạm** như đăng nhập (BR-BIZ-02)                 | `400` "Mật khẩu xác nhận không đúng"                   |
| 4 | Đã có yêu cầu `RECEIVED` / `PROCESSING`                                                                                                           | `409`                                                         |
| 5 | `assertNoActiveBooking()` → `activeBookingReason()` (EF05-A / BR-BIZ-10)                                                                              | `409` (xem bảng dưới)                                      |
| 6 | Lưu `yeu_cau_du_lieu` (`RECEIVED`), audit `DATA_ERASURE_REQUESTED`, **email cho mọi ADMIN** (chỉ mã yêu cầu, không kèm PII) sau commit | —                                                              |

**`activeBookingReason()` — chặn khi nào:**

| Điều kiện (theo `nguoi_dung_id`)                                                                                                                                               | Thông báo                                                                                         |
| ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| Đơn phòng **hoặc** tour đang `PENDING` (chờ thanh toán, đang giữ phòng / chỗ)                                                                                    | "Vui lòng thanh toán hoặc bỏ các đơn đang chờ thanh toán trước khi xóa tài khoản"    |
| Đơn phòng `CONFIRMED` / `CHECKED_IN`, hoặc đơn tour `CONFIRMED`                                                                                                         | "Vui lòng hoàn tất các đặt chỗ (phòng, tour) trước khi xóa tài khoản"                  |
| Đặt bàn nhà hàng `CONFIRMED` / `SEATED` có ngày **từ hôm nay trở đi** (`DatBanRepository.existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual`) | "Vui lòng hoàn tất hoặc hủy các đặt bàn nhà hàng sắp tới trước khi xóa tài khoản" |

> Vì sao chặn `PENDING`? Ẩn danh lúc đó **không trả lại tồn kho** và không đóng phiên QR SePay — phòng / chỗ sẽ bị giữ ảo.

### 1.3 Bước 2 — ADMIN duyệt hoặc từ chối

| # | File                                                                                       | Hàm                                                             | Làm gì                                                                     |
| - | ------------------------------------------------------------------------------------------ | ---------------------------------------------------------------- | ---------------------------------------------------------------------------- |
| 1 | `page/admin/YeuCauDuLieuPage.tsx` → `components/admin/privacy/ErasureRequestsTab.tsx` | —                                                               | Tab chỉ hiện cho MANAGER / ADMIN; lọc theo trạng thái, phân trang      |
| 2 | `hooks/useErasureRequests.ts`                                                            | duyệt / từ chối                                               | Dùng `useConfirm()` (ConfirmModal) trước khi gọi API                   |
| 3 | `services/yeuCauDuLieuService.ts`                                                        | `layTatCaYeuCauAdmin()`, `duyetYeuCau()`, `tuChoiYeuCau()` | `GET /admin/all`, `POST /admin/{id}/duyet`, `POST /admin/{id}/tu-choi` |
| 4 | `YeuCauDuLieuController`                                                                 |                                                                  | Xem danh sách: MANAGER, ADMIN · **Duyệt / từ chối: chỉ ADMIN**   |

**Duyệt — `duyetYeuCau()` chạy 2 transaction tách rời** (class không có `@Transactional`):

| Transaction | Hàm                | Làm gì                                                                                                                                                                                                                                                                                                                       | Lỗi thì                                                                             |
| ----------- | ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------------------------------------- |
| 1           | `approve()`       | Khóa dòng yêu cầu; phải `RECEIVED` + loại `ERASURE`; **kiểm tra lại** `assertNoActiveBooking()`; **folio còn mở có dư nợ ≠ 0** (view `v_so_du_folio`) → `409` "Khách còn hóa đơn chưa thanh toán"; chuyển `PROCESSING`, `due_at = now + 72h`; audit `DATA_ERASURE_APPROVED` | Rollback, yêu cầu vẫn `RECEIVED`                                                 |
| 2           | `executeSafely()` | Khóa dòng; vẫn `PROCESSING`; **kiểm tra lại lần 3** đơn đang hoạt động (khách có thể vừa đặt thêm); gọi `DataAnonymizationService.anonymize()`; chuyển `COMPLETED`; audit `DATA_ERASURE_EXECUTED`                                                                                           | **Giữ `PROCESSING`**, audit `DATA_ERASURE_EXECUTION_FAILED`, job thử lại |

> Vì sao tách 2 transaction? Nếu thực thi lỗi (vd DB tạm lỗi), quyết định duyệt của ADMIN **không bị mất** — job sẽ thực thi lại.

**Từ chối — `tuChoiYeuCau()`:** chỉ từ `RECEIVED`; lý do bắt buộc (≤ 500 ký tự); audit `DATA_ERASURE_REJECTED` (không ghi lý do vào audit); **email cho khách** kèm lý do. Khách được gửi lại yêu cầu mới.

### 1.4 Bước 3 — Ẩn danh hóa: `DataAnonymizationService.anonymize()`

**1 transaction**, **idempotent** (chạy lại trên tài khoản đã ẩn danh không lỗi). Thứ tự xử lý:

| #   | Bảng                                                      | Xóa / thay                                                                                                                                                                                                                                                                                                                                           | GIỮ                                                                                                        |
| --- | ---------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------- |
| 1   | `ho_so_khach`                                            | **Xóa cả dòng**; file ảnh CCCD xóa **sau commit** (rollback thì không mất file nửa chừng)                                                                                                                                                                                                                                       | —                                                                                                          |
| 2   | `dong_y_du_lieu`                                         | Mọi consent đang hiệu lực → `granted = 0`, `revoked_at = now` (`ConsentService.revoke()`)                                                                                                                                                                                                                                                  | Bản ghi làm bằng chứng (BR-LEGAL-02)                                                                    |
| 2b  | (gom dữ liệu)                                            | `collectContacts()` + `collectBookingCodes()`: lấy email / SĐT của tài khoản và mọi liên hệ trên đơn phòng, tour, bàn, cùng mã đơn — **trước** khi xóa, để dùng ở bước 4e                                                                                                                                       | —                                                                                                          |
| 3   | `dat_phong` (mọi đơn của user)                       | `contact_name = Anon_1a2b3c4d`, `contact_email`, `contact_phone`, `special_request`, `id_number_raw`, `id_number_encrypted`, `id_number_hash` → NULL                                                                                                                                                                                   | Ngày, số người, tiền, trạng thái, mã đơn                                                          |
| 3b  | `thanh_toan` (của đơn phòng / món / tour của user) | `gateway_response` → NULL (JSON ngân hàng có số TK, nội dung CK)                                                                                                                                                                                                                                                                              | Số tiền, mã giao dịch, trạng thái                                                                     |
| 4   | `dat_ban`                                                | `contact_name = Anon_…`, `contact_phone`, **`contact_email`**, `note` → NULL                                                                                                                                                                                                                                                          | Ngày giờ, bàn, số khách                                                                                |
| 4b  | `dat_tour`                                               | `contact_name`, `contact_email`, `contact_phone`, `special_requests`, `attendance_note`                                                                                                                                                                                                                                                     | Số người, đơn giá, trạng thái                                                                       |
| 4b' | `khach_tham_gia_tour`                                    | `full_name = Anon_…`, `phone`, `date_of_birth` → NULL                                                                                                                                                                                                                                                                                         | Thứ tự, kết quả điểm danh                                                                             |
| 4c  | `don_mon` (của user hoặc gắn đơn phòng của user)  | `note` → NULL (có thể chứa dị ứng = dữ liệu sức khỏe)                                                                                                                                                                                                                                                                                     | Món, tiền                                                                                                 |
| 4e  | `nhat_ky_thong_bao`                                      | `recipient = "[đã xóa]"` nếu trùng một liên hệ ở bước 2b **hoặc** `payload.bookingCode` thuộc đơn của khách (`maskNotificationLog()`)                                                                                                                                                                                    | Loại thông báo, trạng thái gửi                                                                        |
| 4f  | `danh_gia`                                               | `comment` → NULL (chữ khách tự viết)                                                                                                                                                                                                                                                                                                           | **Số sao** (điểm trung bình tour không lệch)                                                    |
| 4d  | `khai_bao_luu_tru`                                       | **Xóa** bản của đơn `CHECKED_OUT` **và đã khai báo công an** (`exported_at` có giá trị)                                                                                                                                                                                                                                  | Bản chưa khai báo / đang lưu trú → **giữ** (Luật Cư trú), job mục 3 xử lý sau; log WARN |
| 5   | `nguoi_dung`                                             | `email = anon_1a2b3c4d@anonymized.local`, `full_name = Anon_1a2b3c4d` (8 ký tự hex **cuối** của id; email trùng thì dùng cả 32 ký tự id), `phone` → NULL, **mật khẩu ngẫu nhiên** không ai biết, xóa token xác thực / mật khẩu tạm, `status = ANONYMIZED`, `anonymized_at`, `deleted_at` (soft delete) | Dòng tài khoản (FK của chứng từ)                                                                      |
| 6   | `refresh_token`                                          | `revokeAllForUser()` — cắt **mọi phiên đăng nhập**                                                                                                                                                                                                                                                                                     | —                                                                                                          |
| 7   | Email                                                      | Gửi xác nhận tới **email gốc** (lấy trước khi xóa), sau commit                                                                                                                                                                                                                                                                         | —                                                                                                          |

Audit `DATA_ERASURE_EXECUTED` chỉ ghi số đếm: `residence_deleted=…, residence_kept=…, notification_masked=…, review_cleared=…` (không PII).

> **SQL tương đương:** stored procedure `sp_an_danh_hoa_khach` trong `hotel_management.sql` áp cùng quy tắc ở tầng DB (đã đồng bộ `dat_ban.contact_email`, `nhat_ky_thong_bao`, `danh_gia.comment`). **Code Java không gọi SP này** — luồng thật là `anonymize()`.

### 1.5 Job hỗ trợ (chạy trong `DataRetentionScheduler.runDaily()`, 02:00 hằng ngày)

| Hàm                                | Làm gì                                                                                                                                                                                                 |
| ----------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `escalateUnreviewed()` (EF05-B)   | Yêu cầu `RECEIVED` quá **72h** chưa duyệt, chưa cảnh báo → ghi `escalated_at`, audit `DATA_ERASURE_ESCALATED`, **email cảnh báo mọi ADMIN** (chỉ liệt kê mã yêu cầu) |
| `retryProcessing()` (BR-LEGAL-03) | Mọi yêu cầu `PROCESSING` → gọi lại `executeSafely()`. Quá `due_at` mà vẫn chưa được → log ERROR + audit `DATA_ERASURE_ESCALATED` "quá hạn thực thi"                             |

Màn admin hiện cờ **quá hạn** khi `RECEIVED` và `requested_at + 72h < now` (`toResponse()` → `overdue`).

### 1.6 Sơ đồ

```mermaid
sequenceDiagram
    actor K as Khách
    participant FE as FE Profile
    participant BE as YeuCauDuLieuServiceImpl
    participant AN as DataAnonymizationService
    participant DB as MySQL
    actor AD as ADMIN

    K->>FE: Nhập mật khẩu + lý do
    FE->>BE: POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa
    BE->>DB: Khóa user, kiểm mật khẩu, kiểm đơn đang hoạt động
    BE->>DB: yeu_cau_du_lieu RECEIVED + audit
    BE-)AD: Email có yêu cầu mới (chỉ mã)
    AD->>BE: POST /admin/{id}/duyet
    Note over BE,DB: Transaction 1: kiểm lại đơn + folio, chuyển PROCESSING, due_at = now + 72h
    Note over BE,DB: Transaction 2: kiểm lại đơn lần 3 rồi gọi anonymize()
    BE->>AN: anonymize(userId)
    AN->>DB: Xóa hồ sơ, thu hồi consent, ẩn danh đơn / bàn / tour / món, xóa khai báo đã báo cáo
    AN->>DB: nguoi_dung ANONYMIZED, cắt refresh token
    AN-)K: Email xác nhận (email gốc)
    BE->>DB: yeu_cau_du_lieu COMPLETED + audit
```

---

## 2. B — Tự động xóa dữ liệu theo đơn

### 2.1 Vòng đời một mục trong hàng chờ

```
(đơn kết thúc) ──job đưa vào──► SCHEDULED ──tới due_at──► PURGED
                                  │   ▲
                       nhân viên hoãn │ gỡ hoãn (due_at ≥ now + 24h)
                                  ▼   │
                                ON_HOLD

SCHEDULED + purge_requested_at (lễ tân đánh dấu "khách yêu cầu xóa ngay") ──ADMIN "Xóa ngay"──► PURGED
```

| Trạng thái  | Ý nghĩa                                                                                                                        |
| ------------- | -------------------------------------------------------------------------------------------------------------------------------- |
| `SCHEDULED` | Đang đếm ngược tới `due_at`                                                                                              |
| `ON_HOLD`   | Tạm hoãn (khiếu nại, tra soát giao dịch, sự cố bảo hiểm tour) — DB bắt buộc có `hold_reason` (`ck_hcxdl_hold`) |
| `PURGED`    | Đã xóa. `purged_by = NULL` nghĩa là job tự động                                                                        |

### 2.2 Bước 1 — Đưa đơn vào hàng chờ

`scheduler/PersonalDataPurgeScheduler.java#run()` — cron `app.privacy.purge-job-cron` (mặc định **phút 15 mỗi giờ**) → `PersonalDataPurgeService.enqueueEndedBookings()`:

| Loại        | Câu SQL                                                  | Điều kiện vào hàng chờ                                                                                     |
| ------------ | --------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| Đơn phòng | `HangChoXoaDuLieuRepository.enqueueEndedRoomBookings()` | `status IN (CHECKED_OUT, NO_SHOW, CANCELLED)`, chưa có trong hàng chờ, **không có folio `OPEN`** |
| Đơn tour   | `enqueueEndedTourBookings()`                            | `status IN (COMPLETED, NO_SHOW, CANCELLED)`, chưa có trong hàng chờ                                        |
| Đặt bàn   | `enqueueEndedTableReservations()`                       | `status IN (COMPLETED, NO_SHOW, CANCELLED)`, chưa có trong hàng chờ                                        |

- `due_at = now + purge-after-hours` (mặc định **168h = 7 ngày**; demo đặt `PRIVACY_PURGE_AFTER_HOURS=1`).
- `INSERT IGNORE` + `UNIQUE (target_type, target_id)` → chạy lại không tạo trùng.
- **Quét** thay vì móc vào từng chỗ đổi trạng thái (check-out, no-show, hủy quá hạn, HDV điểm danh…) để không sót luồng nào. Đổi lại, thời điểm bắt đầu đếm lệch tối đa 1 chu kỳ job (1 giờ).
- Audit `PERSONAL_DATA_PURGE_SCHEDULED` (chỉ số đếm).

> Từ khi check-out bắt buộc folio đã quyết toán (mục 10 của `10_Booking_Flow_Trace.md`), đơn `CHECKED_OUT` luôn có folio `CLOSED` → không còn kẹt ngoài hàng chờ vì folio mở.

### 2.3 Bước 2 — Xóa khi tới hạn

Vẫn trong `PersonalDataPurgeScheduler.run()` → `purgeDueEntries()`:

1. `findDueIds()` — lấy tối đa **200** mục `SCHEDULED` có `due_at <= now` (`BATCH_SIZE`), còn lại để lượt sau.
2. Mỗi mục gọi `purgeDue()` trong **transaction riêng** (1 đơn lỗi không chặn đơn khác):
   - Khóa dòng; kiểm tra lại: vẫn `SCHEDULED`, vẫn tới hạn.
   - `checkEligible()`: đơn phòng phải ở trạng thái kết thúc **và không còn folio `OPEN`**; đơn tour / đặt bàn phải kết thúc. Đơn đã bị xóa khỏi DB coi như đủ điều kiện. Không đủ → ghi `last_error` (vd "Đặt bàn đang ở trạng thái CONFIRMED"), bỏ qua.
   - `purgeTarget()` (bảng 2.4) → `markPurged()` → audit `PERSONAL_DATA_PURGED` (`manual=false`).
3. Lỗi → `recordFailure()`: `attempts + 1`, `last_error` (≤ 255 ký tự), thử lại lượt sau. Đúng lúc chạm **`ALERT_ATTEMPTS = 5`** → audit `PERSONAL_DATA_PURGE_STUCK` + log ERROR **một lần** (không lặp ở lần 6, 7…).

### 2.4 Xóa gì — `purgeTarget()`

| Loại đơn | Bảng                                                            | Xóa / thay                                                                                                                                    | GIỮ                                       |
| ----------- | ---------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------ |
| Phòng      | `dat_phong`                                                    | `contact_name = "Khách đã ẩn danh"`, `contact_email`, `contact_phone`, `special_request`, `id_number_raw/encrypted/hash` → NULL | Ngày, tiền, trạng thái                 |
| Phòng      | `don_mon` của đơn                                           | `note` → NULL                                                                                                                               | Món, tiền                                |
| Phòng      | `thanh_toan` của đơn                                        | `gateway_response` → NULL                                                                                                                   | Số tiền, mã, thời gian                 |
| Tour        | `dat_tour`                                                     | `contact_name = "Khách đã ẩn danh"`, `contact_email`, `contact_phone`, `special_requests`, `attendance_note` → NULL             | Số người, tiền, trạng thái           |
| Tour        | `khach_tham_gia_tour`                                          | `full_name = "Khách 1", "Khách 2"…`, `phone`, `date_of_birth` → NULL                                                                 | Số người, kết quả điểm danh         |
| Tour        | `thanh_toan` của đơn                                        | `gateway_response` → NULL                                                                                                                   | Số tiền, mã                             |
| Bàn        | `dat_ban`                                                      | `contact_name = "Khách đã ẩn danh"`, `contact_email`, `contact_phone`, `note` → NULL                                              | Ngày giờ, bàn, số khách, trạng thái |
| Bàn        | `nhat_ky_thong_bao` (người nhận = liên hệ gốc của bàn) | `recipient = "[đã xóa]"` (đặt bàn không có mã đơn trong payload)                                                                  | Loại thông báo, trạng thái gửi       |
| Cả hai     | `nhat_ky_thong_bao` (`payload.bookingCode` = mã đơn)      | `recipient = "[đã xóa]"`                                                                                                                  | Loại thông báo, trạng thái gửi       |

**KHÔNG đụng:**

| Không đụng                        | Lý do                                                                                                                       |
| ------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------- |
| Tài khoản người đặt            | A đặt hộ B → xóa dữ liệu của B trên đơn, tài khoản A giữ nguyên. Muốn xóa tài khoản thì dùng cơ chế A |
| `khai_bao_luu_tru`                 | Luật Cư trú — job C xử lý                                                                                              |
| `so_khach`, `giao_dich_so_khach` | Chứng từ kế toán (và trigger DB chặn sửa / xóa)                                                                      |

### 2.5 Thao tác của nhân viên

| Nút (FE)                            | API                                                                      | Quyền                       | Service               | Điều kiện / tác dụng                                                                                                                                                                                  |
| ------------------------------------ | ------------------------------------------------------------------------ | ---------------------------- | --------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Danh sách + bộ lọc                | `GET /api/admin/hang-cho-xoa?status=&keyword=&requestedOnly=&dueSoon=` | RECEPTIONIST, MANAGER, ADMIN | `search()`          | Lọc trạng thái, mã đơn, "khách yêu cầu xóa ngay", "tới hạn trong 24h". Sắp xếp: đang chờ / hoãn → hạn gần nhất trước; đã xóa → mới xóa trước                                |
| Thống kê (5 thẻ)                  | `GET /api/admin/hang-cho-xoa/thong-ke`                                 | như trên                   | `thongKe()`         | Yêu cầu xóa ngay / đang đếm ngược / tới hạn 24h / tạm hoãn / đã xóa                                                                                                                         |
| **Khách yêu cầu xóa ngay** | `POST /{id}/yeu-cau-xoa-ngay` (body: cách xác minh, ≤ 255)          | RECEPTIONIST, MANAGER, ADMIN | `requestPurgeNow()` | Chỉ `SCHEDULED`, chưa đánh dấu. Lễ tân xác minh khách (mã đơn + giấy tờ) rồi ghi cách xác minh. **Không đổi trạng thái** — ADMIN chưa xử lý thì tới hạn job vẫn xóa |
| **Tạm hoãn**                 | `POST /{id}/hoan` (lý do bắt buộc, ≤ 255)                          | RECEPTIONIST, MANAGER, ADMIN | `hold()`            | Mọi trạng thái trừ `PURGED`. **Bỏ luôn yêu cầu xóa ngay** (đang tranh chấp thì ưu tiên giữ). Lý do không ghi vào audit                                                           |
| **Gỡ hoãn**                  | `POST /{id}/go-hoan`                                                   | RECEPTIONIST, MANAGER, ADMIN | `release()`         | Chỉ `ON_HOLD` → `SCHEDULED`, `due_at = max(hạn cũ, now + 24h)` để còn kịp hoãn lại                                                                                                         |
| **Xóa ngay**                  | `POST /{id}/xoa-ngay`                                                  | **chỉ ADMIN**         | `purgeNow()`        | Không được `ON_HOLD` / `PURGED`; qua `checkEligible()`; xóa ngay, `purged_by` = admin, audit `manual=true`                                                                                  |

FE: `components/admin/privacy/PurgeQueueTab.tsx` / `PurgeQueueTable` / `PurgeQueueRow` + `hooks/usePurgeQueue.ts` (mọi thao tác hỏi lại bằng `useConfirm()`), xem chi tiết đơn qua `hooks/usePurgeBookingDetail.ts`.

> Căn cứ thời hạn: NĐ 356/2025 Điều 5 khoản 4 cho phép thực hiện trong 20 ngày — mặc định 7 ngày đã đáp ứng, nên "xóa ngay" chỉ là đi tắt theo yêu cầu khách.

---

## 3. C — Lưu trữ giấy tờ (`DataRetentionScheduler.runDaily()`, 02:00)

| Hàm                                                                                          | Quy tắc                                                                                                 | Ghi chú                                                                                                                                                                                                                            |
| --------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `purgeExpiredIdDocuments()` → `DataAnonymizationService.purgeIdDocument()` (BR-LEGAL-08) | Xóa **ảnh** CCCD (file + `id_document_*`) **30 ngày** sau check-out                     | Khóa dòng hồ sơ và kiểm tra lại ngay trước khi xóa: ảnh tải trước cutoff, không còn đơn `PENDING` / `CONFIRMED` / `CHECKED_IN`, không có lần check-out sau cutoff. **Giữ số CCCD đã mã hóa** |
| `purgeResidenceDeclarations()`                                                              | Xóa `khai_bao_luu_tru` của đơn `CHECKED_OUT` quá 30 ngày **và đã khai báo công an** | Chưa khai báo → **giữ**, log WARN + audit `pending_export=…`                                                                                                                                                           |
| `escalateUnreviewedRequests()` / `retryApprovedRequests()`                                | Mục 1.5                                                                                                 |                                                                                                                                                                                                                                     |

Mỗi phần bọc `try/catch` riêng — một phần lỗi không chặn phần khác.

---

## 4. Cấu hình & thời gian

| Khóa                                                             | Mặc định                           | Dùng cho                                             |
| ----------------------------------------------------------------- | ------------------------------------- | ----------------------------------------------------- |
| `app.data-retention.erasure-sla-hours`                          | 72                                    | Hạn duyệt (EF05-B) và hạn thực thi (BR-LEGAL-03) |
| `app.data-retention.id-document-days-after-checkout`            | 30                                    | Xóa ảnh CCCD + khai báo lưu trú                  |
| `app.data-retention.job-cron`                                   | `0 0 2 * * *` (02:00)               | Job C + job hỗ trợ UC05                             |
| `app.privacy.purge-after-hours` (`PRIVACY_PURGE_AFTER_HOURS`) | 168 (7 ngày)                         | Hạn xóa theo đơn                                  |
| `app.privacy.purge-job-cron` (`PRIVACY_PURGE_JOB_CRON`)       | `0 15 * * * *` (phút 15 mỗi giờ) | Job B                                                 |
| `RELEASE_GRACE_HOURS` (hằng)                                   | 24                                    | Gỡ hoãn còn tối thiểu 24h                        |
| `BATCH_SIZE` (hằng)                                            | 200                                   | Số mục xóa mỗi lượt                             |

---

## 5. Bảng DB liên quan

| Bảng                                                                                          | Vai trò                                                                                                                                                                                                                                 | Đụng ở |
| ---------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------- |
| `yeu_cau_du_lieu`                                                                            | Yêu cầu UC05: `request_type` (`ERASURE` dùng thật; `ACCESS`, `RECTIFICATION` dự phòng), `status`, `requested_at`, `approved_at`, `due_at`, `escalated_at`, `reject_reason`, `processed_at`, `processed_by` | A         |
| `hang_cho_xoa_du_lieu`                                                                       | Hàng chờ xóa theo đơn: `target_type` + `target_id` (UNIQUE), `trigger_status`, `enqueued_at`, `due_at`, `status`, `hold_*`, `purge_requested_*`, `purged_at/by`, `attempts`, `last_error`                     | B         |
| `nguoi_dung`                                                                                 | Ẩn danh + `status = ANONYMIZED`, `anonymized_at`, `deleted_at`                                                                                                                                                                    | A         |
| `ho_so_khach`                                                                                | Xóa cả dòng (A) / xóa ảnh (C)                                                                                                                                                                                                       | A, C      |
| `dong_y_du_lieu`                                                                             | Thu hồi consent, giữ bản ghi                                                                                                                                                                                                          | A         |
| `refresh_token`                                                                              | Thu hồi mọi phiên                                                                                                                                                                                                                     | A         |
| `dat_phong`, `dat_tour`, `khach_tham_gia_tour`, `dat_ban`, `don_mon`, `thanh_toan` | Xóa trường định danh / ghi chú / JSON cổng thanh toán                                                                                                                                                                            | A, B      |
| `khai_bao_luu_tru`                                                                           | Xóa bản đã khai báo công an của đơn đã trả phòng                                                                                                                                                                            | A, C      |
| `nhat_ky_thong_bao`                                                                          | Che người nhận theo liên hệ / mã đơn                                                                                                                                                                                             | A, B      |
| `danh_gia`                                                                                   | Xóa nội dung, giữ số sao                                                                                                                                                                                                             | A         |
| `nhat_ky_kiem_toan`                                                                          | Audit mọi bước, **không ghi PII / lý do** (BR-LEGAL-05)                                                                                                                                                                       | A, B, C   |
| View `v_so_du_folio`                                                                         | Kiểm dư nợ folio mở khi ADMIN duyệt                                                                                                                                                                                                 | A         |

**Audit action:** `DATA_ERASURE_REQUESTED / APPROVED / REJECTED / EXECUTED / ESCALATED / EXECUTION_FAILED`, `PERSONAL_DATA_PURGE_SCHEDULED / REQUESTED / HELD / RELEASED`, `PERSONAL_DATA_PURGED`, `PERSONAL_DATA_PURGE_STUCK`, `ID_DOCUMENT_RETENTION_PURGE`. Job ghi `actor = NULL`, `role = SYSTEM`.

---

## 6. Dữ liệu demo sẵn có (`hotel_management.sql`)

| Tài khoản / đơn                | Kịch bản                                                                                      |
| ---------------------------------- | ----------------------------------------------------------------------------------------------- |
| `xoa.ok@demo.phucnguyen.vn`      | Có yêu cầu `RECEIVED`, mọi đơn đã kết thúc → ADMIN duyệt → ẩn danh thành công |
| `xoa.chan.phong@…`              | Còn đơn phòng `CONFIRMED` sắp tới → gửi yêu cầu bị `409`                         |
| `xoa.chan.tour@…`               | Còn đơn tour `CONFIRMED` sắp khởi hành → `409`                                       |
| `xoa.tuchoi@…`                  | Đã có 1 yêu cầu `REJECTED` → được gửi lại                                          |
| Tài khoản `…015`              | Kết quả sau khi xóa (lọc "Đã ẩn danh")                                                   |
| Hàng chờ BK-DEMO-005 / 006 / 007 | Lần lượt `SCHEDULED` (còn 2 ngày) / `PURGED` / `ON_HOLD` (khiếu nại no-show)       |

> Lần đầu backend chạy, job B (phút 15) sẽ tự đưa **mọi đơn đã kết thúc** khác vào hàng chờ (gồm ~150 đơn tour demo đã đi / vắng / hủy) — màn "Theo đơn" sẽ đông lên, đó là đúng hành vi.

Chi tiết từng ca kiểm thử: `09_Data_Erasure_Test_Plan.md`. Test tự động: `backend/src/test/java/com/dev/backend/service/impl/YeuCauDuLieuServiceImplTest.java`, e2e `05_Development/e2e/tests/06-privacy.spec.ts`.

---

## 7. Điểm cần lưu ý (đã rà soát và sửa ngày 11/11/2026)

| Mức                                    | Vấn đề                                                                                                                       | Ảnh hưởng                                                                                                                              |
| --------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------- |
| ~~Trung bình~~ **Đã sửa**    | ~~Xóa tài khoản không che `nhat_ky_thong_bao`~~                                                                          | `anonymize()` bước 4e che theo email / SĐT và mã đơn của khách                                                                 |
| ~~Trung bình~~ **Đã sửa**    | ~~Không chặn khi còn đặt bàn sắp tới~~                                                                                 | `activeBookingReason()` chặn `409` cả 3 lần kiểm (gửi / duyệt / thực thi)                                                      |
| ~~Thấp~~ **Đã sửa**          | ~~Nội dung đánh giá không bị xóa~~                                                                                      | Bước 4f xóa `comment`, giữ số sao                                                                                                  |
| Thấp (giữ nguyên, có chủ đích)   | **Đơn đặt không đăng nhập (`nguoi_dung_id = NULL`) trùng email tài khoản** không bị cơ chế A đụng tới | Khớp theo email dễ xóa nhầm đơn người khác đặt hộ → để cơ chế B xóa khi tới hạn (≤ 7 ngày sau khi đơn kết thúc) |
| **Đã sửa** (phát hiện thêm) | ~~`anonymize()` không xóa `dat_ban.contact_email`~~                                                                      | Bước 4 xóa thêm cột này (cả SP)                                                                                                    |

Kiểm thử: `DataErasureIntegrationTest` (5 ca, MySQL thật, rollback) + `YeuCauDuLieuServiceImplTest` (thêm 2 ca chặn đặt bàn).
| ~~Thấp~~ **Đã sửa** | ~~Cơ chế B chưa hỗ trợ đặt bàn~~ | Job quét `dat_ban` đã kết thúc, xóa liên hệ khi tới hạn; màn hàng chờ hiện "Đặt bàn · Bàn HB-01 · ngày" |
| ~~Thấp~~ **Đã sửa** | ~~`ALERT_ATTEMPTS` chưa dùng~~ | Lỗi tới lần thứ 5 → audit `PERSONAL_DATA_PURGE_STUCK` + log ERROR một lần |
