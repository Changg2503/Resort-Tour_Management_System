# KẾ HOẠCH KIỂM THỬ: XÓA DỮ LIỆU CÁ NHÂN

> Phạm vi: (A) hàng chờ tự động xóa dữ liệu theo đơn, (B) xóa tài khoản khách (UC05), (C) danh sách mọi tài khoản ở trang Admin.
> Thiết kế: [08_Data_Erasure_Request_Design.md](08_Data_Erasure_Request_Design.md). Format cùng kiểu [04_Test_Plan_&_Test_Cases.md](04_Test_Plan_&_Test_Cases.md).

---

## 0. Chuẩn bị

### 0.1. Dữ liệu và cấu hình

1. **Reset DB** bằng `05_Development/database/hotel_management.sql`. File có `DROP DATABASE`, nên backup trước nếu cần. Cuối file, mọi cột `invalid_*` phải bằng **0**, và bảng "Khách test UC05" phải ra **5 dòng**.
2. **Cấu hình demo** trong `backend/.env`. Dùng cho nhóm A. Nhóm B và C không cần.
   ```
   PRIVACY_PURGE_AFTER_HOURS=1
   PRIVACY_PURGE_JOB_CRON=*/20 * * * * *
   ```
   Với cấu hình này, đơn kết thúc vào hàng chờ trong ≤ 20 giây và tới hạn sau 1 giờ. Muốn test **tự xóa** ngay thì đặt `PRIVACY_PURGE_AFTER_HOURS=0`.
3. Chạy lại backend + frontend.
4. **Sau khi test xong:** xóa 2 dòng `PRIVACY_*` (mặc định là 7 ngày, chạy phút 15 mỗi giờ) và reset DB lại.

### 0.2. Tài khoản

Tất cả dùng mật khẩu `123456`.

| Email | Vai trò | Dùng cho |
|---|---|---|
| `admin@phucnguyenresort.vn` | Admin | Xóa ngay, duyệt / từ chối UC05 |
| `manager@phucnguyenresort.vn` | Quản lý | Xem tab UC05, tạm hoãn |
| `reception@phucnguyenresort.vn` | Lễ tân | Tạm hoãn, yêu cầu xóa ngay |
| `restaurant@phucnguyenresort.vn` | F&B | Kiểm tra bị chặn quyền |
| `xoa.ok@demo.phucnguyen.vn` | Khách | Có yêu cầu RECEIVED, mọi đơn đã kết thúc → duyệt thành công |
| `xoa.chan.phong@demo.phucnguyen.vn` | Khách | Còn đơn phòng CONFIRMED (BK-DEMO-012) → bị chặn |
| `xoa.chan.tour@demo.phucnguyen.vn` | Khách | Còn tour CONFIRMED (TOUR-DEMO-013) → bị chặn |
| `xoa.tuchoi@demo.phucnguyen.vn` | Khách | Đã có yêu cầu REJECTED → được gửi lại |
| `giahan@phucnguyen.vn` | Khách | Còn đơn PENDING (BK-DEMO-001) → bị chặn |
| `david@phucnguyen.vn` | Khách | Chủ đơn BK-DEMO-005, kiểm tra tài khoản không bị đụng khi xóa theo đơn |

### 0.3. Seed hàng chờ

| Đơn | Trạng thái trong hàng chờ |
|---|---|
| BK-DEMO-005 | Đang đếm ngược, còn khoảng 2 ngày |
| BK-DEMO-006 | Đã xóa |
| BK-DEMO-007 | Tạm hoãn |
| BK-DEMO-011 (của `xoa.ok`) | Job tự đưa vào ở lượt chạy đầu (đơn đã trả phòng, folio đóng) |

---

## A. Hàng chờ tự động xóa theo đơn

Màn hình: **Admin → Xóa Dữ liệu (NĐ 356) → tab "Tự động xóa theo đơn"**.

| Mã | Nhóm | Bước | Kết quả mong đợi |
|---|---|---|---|
| **TC-PQ-01** | Vào hàng chờ | Khách đặt phòng, ở bước QR bấm "Bỏ đơn" | ≤ 20 giây sau, đơn xuất hiện với "Kết thúc vì: Đã hủy", trạng thái **Đang đếm ngược** |
| **TC-PQ-02** | Vào hàng chờ | Đặt phòng, không thanh toán, đợi hết 8 phút giữ chỗ | Đơn bị hủy tự động rồi vào hàng chờ |
| **TC-PQ-03** | Vào hàng chờ | Check-in → Check-out nhưng **chưa quyết toán** folio | Đơn **không** xuất hiện |
| **TC-PQ-04** | Vào hàng chờ | Tiếp TC-PQ-03: vào Folio → Quyết toán | Lượt chạy kế tiếp, đơn xuất hiện với "Đã trả phòng" |
| **TC-PQ-05** | Vào hàng chờ | Lễ tân đánh dấu No-show một đơn | Đơn vào hàng chờ với "Không đến" |
| **TC-PQ-06** | Vào hàng chờ | HDV điểm danh booking tour thành Hoàn tất | Booking tour vào hàng chờ với "Hoàn tất tour" |
| **TC-PQ-07** | Tự xóa | Đặt `PRIVACY_PURGE_AFTER_HOURS=0`, tạo 1 đơn hủy | Sau ≤ 40 giây, đơn chuyển **Đã xóa**, hiện "tự động" |
| **TC-PQ-08** | Tạm hoãn | Lễ tân bấm Tạm hoãn, để trống lý do | Báo lỗi bắt nhập lý do |
| **TC-PQ-09** | Tạm hoãn | Nhập lý do → Tạm hoãn | Trạng thái **Tạm hoãn**, hiện lý do, người hoãn, thời điểm; **không** bị xóa dù quá hạn |
| **TC-PQ-10** | Gỡ hoãn | Bấm Gỡ hoãn trên đơn đã quá hạn cũ | Về **Đang đếm ngược**, hạn mới ≥ 24 giờ kể từ lúc gỡ |
| **TC-PQ-11** | Xóa ngay | Lễ tân: Yêu cầu xóa ngay, để trống ghi chú | Báo lỗi bắt ghi cách xác minh |
| **TC-PQ-12** | Xóa ngay | Lễ tân ghi "Đối chiếu CCCD khớp" → gửi | Badge đỏ "Khách yêu cầu xóa ngay", ghi chú, người chuyển. Bộ lọc "Khách yêu cầu xóa ngay (1)" |
| **TC-PQ-13** | Xóa ngay | Admin mở bộ lọc "Khách yêu cầu xóa ngay" → Xóa ngay | Đơn **Đã xóa**, hiện "bởi Nguyễn Minh Quản" |
| **TC-PQ-14** | Xóa ngay | Đơn đang có yêu cầu xóa ngay → lễ tân Tạm hoãn | Cờ yêu cầu bị bỏ, số đếm ở bộ lọc giảm |
| **TC-PQ-15** | Phân quyền | Đăng nhập lễ tân / quản lý | Không có nút **Xóa ngay** |
| **TC-PQ-16** | Phân quyền | Đăng nhập F&B, gõ `/admin/yeu-cau-du-lieu` | Bị chặn, không vào được |
| **TC-PQ-17** | Phân quyền | Lễ tân gõ `/admin/yeu-cau-du-lieu?tab=tai-khoan` | Vẫn chỉ thấy tab "Tự động xóa theo đơn" |
| **TC-PQ-18** | Bộ lọc | Thử lần lượt: Tất cả, Đang đếm ngược, Khách yêu cầu xóa ngay, Tạm hoãn, Tới hạn trong 24 giờ, Đã xóa; tìm theo mã `demo-005` | Mỗi lựa chọn ra đúng nhóm; số trong ngoặc khớp thẻ thống kê |
| **TC-PQ-19** | Sau khi xóa | `/booking-lookup` với mã + email của đơn đã xóa | "Không tìm thấy đơn", không lộ là đã xóa |
| **TC-PQ-20** | Sau khi xóa | Đăng nhập `david@phucnguyen.vn` (chủ BK-DEMO-005 đã xóa) | Đăng nhập được, "Đặt chỗ của tôi" vẫn thấy đơn với tên "Khách đã ẩn danh" |

**SQL kiểm chứng** — chạy sau TC-PQ-07 hoặc TC-PQ-13, thay `<mã đơn>` bằng mã thật:

```sql
-- Liên hệ / CCCD / ghi chú phải NULL; số tiền, ngày còn nguyên
SELECT booking_code, contact_name, contact_email, contact_phone, id_number_hash, special_request, estimated_total
FROM dat_phong WHERE booking_code = '<mã đơn>';
-- JSON ngân hàng NULL, số tiền còn
SELECT payment_code, amount, gateway_response FROM thanh_toan t
JOIN dat_phong d ON d.id = t.dat_phong_id WHERE d.booking_code = '<mã đơn>';
-- Audit: không chứa email / SĐT / lý do hoãn
SELECT action, target_type, detail, created_at FROM nhat_ky_kiem_toan
WHERE action LIKE 'PERSONAL_DATA%' ORDER BY created_at DESC LIMIT 10;
```

---

## B. Xóa tài khoản khách (UC05)

Luồng:
1. Khách vào **Hồ sơ → Quyền riêng tư → "Yêu cầu xóa dữ liệu"**, nhập mật khẩu để gửi yêu cầu.
2. Admin vào **Xóa Dữ liệu (NĐ 356) → tab "Yêu cầu xóa tài khoản"** để duyệt hoặc từ chối.

| Mã | Nhóm | Bước | Kết quả mong đợi |
|---|---|---|---|
| **TC-AD-01** | Gửi yêu cầu | `xoa.tuchoi` gửi yêu cầu, nhập **sai** mật khẩu | Báo "Mật khẩu xác nhận không đúng"; sai 5 lần thì tài khoản bị khóa tạm như khi đăng nhập |
| **TC-AD-02** | Gửi yêu cầu | `xoa.tuchoi` nhập đúng mật khẩu | Gửi được (yêu cầu cũ đã bị từ chối), lịch sử có 2 dòng |
| **TC-AD-03** | Gửi yêu cầu | `xoa.tuchoi` gửi thêm lần nữa | Bị chặn: "đã có yêu cầu đang được xử lý" |
| **TC-AD-04** | Chặn | `xoa.chan.phong` gửi yêu cầu | Bị chặn: "Vui lòng hoàn tất các đặt chỗ (phòng, tour)…" |
| **TC-AD-05** | Chặn | `xoa.chan.tour` gửi yêu cầu | Bị chặn như trên. Trước bản sửa, tour CONFIRMED không bị chặn |
| **TC-AD-06** | Chặn | `giahan` (có đơn PENDING BK-DEMO-001) gửi yêu cầu | Bị chặn: "Vui lòng thanh toán hoặc bỏ các đơn đang chờ thanh toán…" |
| **TC-AD-07** | Chặn | Tài khoản nhân viên gọi API gửi yêu cầu | 403, nhân viên không dùng chức năng này |
| **TC-AD-08** | Duyệt | Admin duyệt yêu cầu của `xoa.ok` | Trạng thái **Đã ẩn danh hóa**; mail xác nhận gửi tới email gốc (xem log nếu `APP_MAIL_MODE=log`) |
| **TC-AD-09** | Sau khi xóa | Đăng nhập lại `xoa.ok` | Thất bại |
| **TC-AD-10** | Sau khi xóa | Admin → Tài khoản, lọc Trạng thái = "Đã ẩn danh" | Thấy tài khoản dạng `…@anonymized.local`, tên `Anonymous_10000000` |
| **TC-AD-11** | Từ chối | Admin từ chối yêu cầu mới của `xoa.tuchoi`, để trống lý do | Báo lỗi bắt nhập lý do |
| **TC-AD-12** | Từ chối | Nhập lý do → Từ chối | Trạng thái **Đã từ chối**; khách thấy lý do trong lịch sử yêu cầu |
| **TC-AD-13** | Tồn kho | Sau TC-AD-08, so `ton_kho_phong.sold` trước và sau | Không đổi (không còn tự hủy đơn PENDING) |

**SQL kiểm chứng** — chạy sau TC-AD-08:

```sql
SET @uid = '10000000-0000-0000-0000-000000000011';   -- xoa.ok
SELECT email, full_name, phone, status, deleted_at FROM nguoi_dung WHERE id = @uid;        -- ẩn danh, ANONYMIZED, có deleted_at
SELECT COUNT(*) AS ho_so_con_lai FROM ho_so_khach WHERE nguoi_dung_id = @uid;              -- 0
SELECT consent_type, revoked_at FROM dong_y_du_lieu WHERE nguoi_dung_id = @uid;            -- revoked_at có giá trị
SELECT booking_code, contact_name, contact_email, contact_phone, id_number_raw, special_request, estimated_total
FROM dat_phong WHERE nguoi_dung_id = @uid;                                                 -- liên hệ / CCCD / ghi chú NULL, tiền còn
SELECT contact_name, contact_phone, note FROM dat_ban WHERE nguoi_dung_id = @uid;          -- ẩn danh, note NULL
SELECT note FROM don_mon WHERE nguoi_dung_id = @uid;                                       -- NULL (ghi chú dị ứng)
SELECT payment_code, amount, gateway_response FROM thanh_toan WHERE payment_code = 'PNDEMO0011';  -- JSON NULL, tiền còn
```

Muốn kiểm phần **tour** của UC05: trên DB test, chuyển tour của `xoa.chan.tour` sang hoàn tất rồi làm lại TC-AD-08 cho tài khoản này.

```sql
UPDATE dat_tour SET status = 'COMPLETED' WHERE booking_code = 'TOUR-DEMO-013';
-- sau khi duyệt:
SELECT contact_name, contact_email, contact_phone, special_requests, attendance_note FROM dat_tour WHERE booking_code = 'TOUR-DEMO-013';
SELECT full_name, phone, date_of_birth FROM khach_tham_gia_tour WHERE dat_tour_id = '52000000-0000-0000-0000-000000000013';
```

---

## C. Danh sách tài khoản (Admin → Tài khoản)

| Mã | Bước | Kết quả mong đợi |
|---|---|---|
| **TC-AC-01** | Mở trang với bộ lọc mặc định | Hiện cả nhân viên lẫn khách; tổng = "Tất cả nhân viên" + "Khách hàng" |
| **TC-AC-02** | Vai trò = "Tất cả nhân viên" | Không có dòng nào badge "Khách hàng" |
| **TC-AC-03** | Vai trò = "Khách hàng" | Chỉ khách hàng (có 4 tài khoản test `xoa.*` đang hoạt động) |
| **TC-AC-04** | Vai trò = "Lễ tân" | Chỉ lễ tân |
| **TC-AC-05** | Trạng thái = "Đã ẩn danh" | Chỉ tài khoản đã xóa; các bộ lọc khác **không** hiện tài khoản này |
| **TC-AC-06** | Dòng khách hàng | Chỉ có nút **Vô hiệu hóa / Kích hoạt**; không có Sửa, Đổi vai trò, Reset mật khẩu |
| **TC-AC-07** | Vô hiệu hóa `xoa.tuchoi` → đăng nhập bằng tài khoản đó | Đăng nhập bị từ chối; Kích hoạt lại thì đăng nhập được |
| **TC-AC-08** | Đăng nhập Quản lý, lọc "Khách hàng" | Xem được danh sách khách; vẫn không thao tác được trên tài khoản Admin / Quản lý khác |

---

## D. Đã chạy thử (27/10/2026, DB tạm, gọi API thật)

| Bộ test | Kết quả |
|---|---|
| Danh sách tài khoản + UC05 (C, B) | 23/23 pass |
| Kiểm từng cột sau khi ẩn danh, gồm cả tour | Đạt |
| Hồi quy hàng chờ (A) | 12/12 pass |

Chưa chạy: các bước trên giao diện (click tay), và mail thật qua SMTP.
