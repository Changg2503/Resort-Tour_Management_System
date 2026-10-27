# Ý TƯỞNG TRIỂN KHAI: TỰ ĐỘNG XÓA DỮ LIỆU CÁ NHÂN THEO ĐƠN BOOKING

> **Thay đổi hướng** (16/10/2026): bỏ mô hình "khách phải gửi _yêu cầu_ xóa dữ liệu", chuyển sang **chính sách tự động xóa**. Mỗi đơn booking hoàn tất sẽ được đưa vào **hàng chờ xóa**, và sau **thời hạn lưu trữ (đề xuất 7 ngày, cấu hình được)** hệ thống tự xóa dữ liệu cá nhân **của đơn đó**. Không cần tài khoản, không cần yêu cầu.
>
> **Cập nhật 16/10/2026:** đã đối chiếu `00_Policy/` (mục 2.4) và chốt các điểm còn mở (mục 10).
>
> **Đã triển khai giai đoạn 1 (20/10/2026)** — xem **mục 11** để biết file nào làm gì và các điểm khác so với bản đề xuất ban đầu. Mục 1 mô tả hiện trạng _trước khi_ triển khai. Mục 2 là đánh giá ý tưởng.

---

## 0. Tóm tắt nhanh

| Câu hỏi                                                | Kết luận                                                                                                                                                                                                                                                                                                                                       |
| ------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Ý tưởng có hợp lý không?                               | **Hợp lý và tốt hơn hướng cũ.** Đúng nguyên tắc _giới hạn thời gian lưu trữ_ của luật bảo vệ dữ liệu cá nhân, áp dụng cho **mọi khách** (kể cả không có tài khoản), và giải quyết tự nhiên trường hợp A đặt hộ B                                                                                                                               |
| Xóa theo đơn hay theo tài khoản?                       | **Theo đơn.** Đơn A đặt hộ B chứa dữ liệu của B, nên xóa dữ liệu trên đơn đó. Tài khoản A không bị đụng tới                                                                                                                                                                                                                                    |
| Tour có cần đưa vào không?                             | **Có.** `dat_tour` lưu họ tên, email, SĐT và `special_requests`. Ghi chú này hay chứa thông tin sức khỏe (dị ứng, khuyết tật, mang thai), thuộc nhóm dữ liệu nhạy cảm                                                                                                                                                                          |
| Dữ liệu phải giữ theo luật?                            | **Không xóa mù.** Khai báo lưu trú giữ theo Luật Cư trú (quy tắc riêng, đã có job); chứng từ thanh toán giữ số tiền nhưng ẩn danh người trả                                                                                                                                                                                                    |
| Cần điều chỉnh gì?                                     | 5 điểm ở mục 2.2, quan trọng nhất là: đưa cả đơn **hủy / no-show** vào hàng chờ; **cho phép tạm hoãn xóa** khi có khiếu nại; **thời hạn phải cấu hình được**; **vẫn giữ kênh yêu cầu xóa tài khoản**                                                                                                                                           |
| 72 giờ có căn cứ không?                                | **Không còn căn cứ.** Con số 72 giờ nằm ở NĐ 13/2023 (Điều 16 khoản 5) và chỉ áp dụng cho **xóa theo yêu cầu**; NĐ 13/2023 đã **hết hiệu lực từ 01/01/2026** (NĐ 356/2025). Pháp luật **không quy định** một con số cho việc tự động xóa, nên doanh nghiệp tự đặt trong chính sách lưu trữ. **Đề xuất: 7 ngày** sau khi đơn kết thúc (mục 2.4) |
| Danh sách khách tour (họ tên, SĐT, email) có phải giữ? | **Không có điều khoản bắt buộc giữ họ tên / SĐT / email khách tour** trong các văn bản ở `00_Policy/`. Luật Du lịch chỉ yêu cầu báo cáo, thống kê, kế toán và lưu hồ sơ "theo quy định của pháp luật" (dẫn sang luật khác). Vì vậy **xóa theo cùng chính sách**, chỉ giữ số liệu tổng hợp + chứng từ (mục 2.4)                                 |

---

## 1. Hiện trạng (đối chiếu code)

| Thành phần                                       | Đang làm gì                                                                                                                                                                                                                                                                                                                                                |
| ------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| UC05 `POST /api/yeu-cau-du-lieu/gui-yeu-cau-xoa` | Chỉ **tài khoản GUEST** gửi được, nhập lại mật khẩu, admin duyệt → `DataAnonymizationService.anonymize(userId)`                                                                                                                                                                                                                                            |
| `anonymize(userId)`                              | Xóa theo **tài khoản**: hồ sơ CCCD, consent, mọi `dat_phong` / `dat_tour` / `dat_ban` của tài khoản, khai báo lưu trú đã khai báo + đã check-out, rồi khóa tài khoản                                                                                                                                                                                       |
| `DataRetentionScheduler` (2:00 hằng ngày)        | BR-LEGAL-08: xóa **ảnh** CCCD sau 30 ngày kể từ check-out; xóa `khai_bao_luu_tru` đã khai báo công an + quá 30 ngày sau check-out                                                                                                                                                                                                                          |
| Dữ liệu cá nhân trên đơn                         | `dat_phong`: `contact_name/email/phone`, `id_number_encrypted/hash`, `special_request` · `dat_tour`: `contact_name/email/phone`, `special_requests` · `khai_bao_luu_tru`: họ tên, ngày sinh, giới tính, CCCD, quốc tịch, địa chỉ của **từng khách lưu trú** · `thanh_toan.gateway_response`: JSON SePay (nội dung chuyển khoản, số tài khoản người chuyển) |

**Vấn đề:** khách không có tài khoản không có cách nào để dữ liệu được xóa. Đơn đặt hộ thì dữ liệu của B nằm dưới tài khoản A, nên xóa theo tài khoản là xóa sai người.

---

## 2. Đánh giá ý tưởng

### 2.1. Điểm hợp lý

1. **Đúng nguyên tắc pháp lý.** Luật bảo vệ dữ liệu cá nhân yêu cầu chỉ lưu dữ liệu trong thời gian cần thiết cho mục đích xử lý. Mục đích ở đây là cung cấp dịch vụ lưu trú/tour, nên khi dịch vụ đã xong thì xóa là đúng tinh thần đó. Đây là **chủ động bảo vệ**, mạnh hơn mô hình "khách phải tự yêu cầu".
2. **Bình đẳng cho mọi khách**, có hay không có tài khoản đều được xóa.
3. **Giải quyết dứt điểm trường hợp đặt hộ.** Đơn A đặt hộ B được xóa theo đơn, dữ liệu của B biến mất mà tài khoản A vẫn nguyên. Không cần OTP, không cần xác minh B (các luồng S2/S3 của bản thiết kế cũ trở nên **không cần thiết**).
4. **Đơn giản để làm và để demo**: một job định kỳ cộng một bảng hàng chờ, không có màn hình phê duyệt phức tạp.

### 2.2. Điểm cần điều chỉnh

| #   | Vấn đề                                                                                                                                                                                           | Đề xuất                                                                                                                                                                                                                                                   |
| --- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1   | **Tên gọi "dữ liệu nhạy cảm" chưa chính xác.** Theo pháp luật, họ tên, SĐT, email, số CCCD là _dữ liệu cá nhân cơ bản_. Dữ liệu _nhạy cảm_ là nhóm hẹp hơn (sức khỏe, sinh trắc học, tài chính…) | Gọi chung là **"Tự động xóa dữ liệu cá nhân sau khi hoàn tất dịch vụ"**. Trong chính sách, nói rõ phạm vi: thông tin liên hệ, giấy tờ tùy thân, ghi chú yêu cầu đặc biệt (có thể chứa thông tin sức khỏe)                                                 |
| 2   | **Chỉ xét đơn "thành công" là thiếu.** Đơn hết hạn thanh toán (CANCELLED) hoặc khách không đến (NO_SHOW) cũng chứa email, SĐT, có khi cả CCCD, mà không còn mục đích nào để giữ                  | Đưa **mọi trạng thái kết thúc** vào hàng chờ: CHECKED_OUT, COMPLETED, NO_SHOW, CANCELLED (bảng 3.1)                                                                                                                                                       |
| 3   | **72h (đề xuất ban đầu) rất ngắn** cho các việc phát sinh sau khi trả phòng: khiếu nại, đồ thất lạc, bồi thường hư hỏng, tra soát giao dịch ngân hàng                                            | (a) Thời hạn **cấu hình được** (`app.privacy.purge-after-hours`, đề xuất mặc định **168 = 7 ngày**, xem 2.4); (b) lễ tân/admin **tạm hoãn xóa** (legal hold) một đơn khi có khiếu nại, kèm lý do; (c) chỉ đưa vào hàng chờ khi **folio đã đóng, số dư 0** |
| 4   | **Có những dữ liệu luật buộc giữ**                                                                                                                                                               | Không xóa mù. **Khai báo lưu trú** đi theo quy tắc riêng BR-LEGAL-08 (đã có job). **Chứng từ thanh toán** giữ số tiền/ngày/mã nhưng ẩn danh người trả. Bảng 3.3 ghi rõ từng cột                                                                           |
| 5   | **Quyền yêu cầu xóa vẫn tồn tại theo luật.** Ví dụ khách muốn xóa **tài khoản**, hoặc đơn còn chưa tới hạn                                                                                       | **Giữ UC05** cho việc xóa **tài khoản** (thông tin đăng nhập, hồ sơ CCCD, consent). Dữ liệu trên các đơn đã kết thúc thì job tự lo, UC05 không cần xử lý nữa. Khách không có tài khoản cần gấp thì liên hệ lễ tân, **admin** bấm "Xóa ngay" (mục 8)       |

### 2.3. Đối chiếu với ví dụ A đặt hộ B

| Bước                                                          | Kết quả                                                                                                                         |
| ------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------- |
| A (có tài khoản) đặt phòng cho B, nhập họ tên/email/SĐT của B | `dat_phong.nguoi_dung_id = A`, `contact_* = B`                                                                                  |
| B check-in, lễ tân nhập CCCD của B + khai báo lưu trú         | `id_number_encrypted = CCCD của B`, `khai_bao_luu_tru` = B (và người đi cùng)                                                   |
| B check-out, folio đóng                                       | Đơn vào hàng chờ, `due_at = check-out + 7 ngày`. Email cảm ơn và thông báo chính sách gửi tới **email của B** (`contact_email`) |
| Sau 7 ngày                                                    | Job xóa `contact_*`, CCCD, ghi chú **trên đơn này**. Khai báo lưu trú giữ tới khi đủ điều kiện BR-LEGAL-08                      |
| Tài khoản A                                                   | **Không đổi.** A vẫn thấy đơn trong lịch sử, nhưng tên khách hiện `Khách đã ẩn danh`                                            |

### 2.4. Căn cứ pháp lý (đối chiếu `00_Policy/`)

> **Lưu ý về tên file trong `00_Policy/`:** `Luat_Bao_ve_du_lieu_ca_nhan.md` thực chất là **NĐ 356/2025/NĐ-CP**, còn `Nghi_dinh_Bao_ve_du_lieu_ca_nhan.md` là **NĐ 13/2023/NĐ-CP**. Thư mục **chưa có** Luật Bảo vệ dữ liệu cá nhân số 91/2025/QH15 và Luật Kế toán. Nhóm nên đổi tên file cho đúng và bổ sung 2 văn bản này để đối chiếu đầy đủ.

#### a) Thời hạn xóa: 72 giờ lấy từ đâu?

| Văn bản     | Điều khoản                | Nội dung                                                                                                                           | Áp dụng cho ý tưởng này?                                                                                                                                                               |
| ----------- | ------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| NĐ 13/2023  | Điều 16 khoản 5           | Xóa dữ liệu **trong 72 giờ sau khi có yêu cầu** của chủ thể dữ liệu                                                                | **Không.** (1) Áp dụng cho xóa _theo yêu cầu_, không phải tự động xóa; (2) NĐ 13/2023 đã **hết hiệu lực từ 01/01/2026**                                                                |
| NĐ 13/2023  | Điều 16 khoản 7 điểm a, b | Xóa không thể khôi phục khi **đã hoàn thành mục đích xử lý** hoặc **việc lưu trữ không còn cần thiết**                             | Đây là **gốc của ý tưởng** (xóa khi dịch vụ đã xong). Văn bản đã hết hiệu lực, nhưng đây là nguyên tắc chung của bảo vệ dữ liệu; cần đối chiếu điều khoản tương ứng trong Luật 91/2025 |
| NĐ 356/2025 | Điều 42 khoản 2           | NĐ 13/2023 **hết hiệu lực** kể từ ngày NĐ 356 có hiệu lực (01/01/2026)                                                             | Con số 72h không còn căn cứ                                                                                                                                                            |
| NĐ 356/2025 | Điều 5 khoản 4            | Khi có **yêu cầu xóa**: phản hồi trong **02 ngày làm việc**, thực hiện trong **20 ngày** (gia hạn tối đa 1 lần, không quá 20 ngày) | Áp dụng cho **UC05 (xóa tài khoản theo yêu cầu)**, không phải cho job tự động                                                                                                          |
| NĐ 356/2025 | Điều 9 khoản 2 điểm c     | Phải **xây dựng chính sách lưu trữ, xóa, hủy dữ liệu cá nhân** phù hợp, đúng quy định                                              | Doanh nghiệp **tự đặt thời hạn** và công bố trong chính sách. Điều khoản nằm trong ngữ cảnh xử lý dữ liệu lớn, nhưng là thực hành nên áp dụng chung                                    |

**Kết luận:** pháp luật không cho sẵn một con số cho việc tự động xóa sau khi dịch vụ kết thúc. Thời hạn do resort **tự quyết**, miễn là: (1) đủ ngắn, không giữ dữ liệu lâu hơn mục đích; (2) có lý do nghiệp vụ; (3) **công bố trong Chính sách bảo mật**; (4) thực hiện đúng như đã công bố.

> **Hệ quả cho code hiện tại:** BR-LEGAL-03 / UC05 đang dùng SLA **72 giờ** (`app.data-retention.erasure-sla-hours: 72`) theo NĐ 13/2023 cũ. Theo NĐ 356/2025 là **phản hồi 02 ngày làm việc + thực hiện trong 20 ngày**. Để 72h vẫn hợp lệ, vì nhanh hơn mức tối đa luật cho phép, nhưng tài liệu Business Rules nên sửa lại căn cứ.

#### b) Đề xuất thời hạn: **7 ngày** sau khi đơn kết thúc

| Việc có thể phát sinh sau khi đơn kết thúc                                                                               | Cần dữ liệu gì                                         | Thời gian thường gặp                   |
| ------------------------------------------------------------------------------------------------------------------------ | ------------------------------------------------------ | -------------------------------------- |
| Phát hiện phụ phí / hư hỏng / minibar sau khi trả phòng                                                                  | Liên hệ khách (SĐT, email)                             | 1–3 ngày                               |
| Đồ thất lạc, khách gọi lại                                                                                               | SĐT, họ tên để đối chiếu                               | Vài ngày                               |
| Đối soát giao dịch chuyển khoản (SePay, ngân hàng)                                                                       | Mã đơn ↔ giao dịch (vẫn giữ được kể cả khi đã ẩn danh) | 1–3 ngày làm việc                      |
| Khiếu nại về chất lượng dịch vụ (Luật Du lịch Điều 11 khoản 6: khách có quyền khiếu nại)                                 | Liên hệ khách                                          | Không cố định, xử lý bằng **Tạm hoãn** |
| Sự cố bảo hiểm tour (Luật Du lịch Điều 37 khoản 1 điểm đ: mua bảo hiểm cho khách trong thời gian thực hiện chương trình) | Họ tên người tham gia                                  | Khi có sự cố, xử lý bằng **Tạm hoãn**  |

| Phương án            | Ưu điểm                                                               | Nhược điểm                                                                                                 |
| -------------------- | --------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| 72 giờ               | Bảo vệ dữ liệu mạnh nhất                                              | Rơi vào cuối tuần / lễ thì gần như không còn thời gian xử lý phụ phí, đồ thất lạc; không có căn cứ pháp lý |
| **7 ngày (đề xuất)** | Phủ trọn một tuần, kể cả cuối tuần; vẫn ngắn; dễ giải thích với khách | Giữ lâu hơn 72h                                                                                            |
| 30 ngày              | Khớp quy tắc BR-LEGAL-08 hiện có (ảnh CCCD, khai báo lưu trú)         | Giữ lâu hơn mức cần cho mục đích dịch vụ                                                                   |

→ **Đề xuất 7 ngày (168 giờ)**, cấu hình qua `app.privacy.purge-after-hours`. Trường hợp cần giữ lâu hơn (khiếu nại, bảo hiểm, tranh chấp) thì dùng **Tạm hoãn** cho từng đơn, không kéo dài cho tất cả.

#### c) Danh sách khách tour (họ tên, SĐT, email)

| Văn bản           | Điều khoản             | Nội dung                                                                                                             | Kết luận                                                                                                  |
| ----------------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| Luật Du lịch 2017 | Điều 37 khoản 1 điểm h | Doanh nghiệp lữ hành _"thực hiện chế độ báo cáo, thống kê, kế toán, lưu giữ hồ sơ theo quy định của pháp luật"_      | **Không** quy định giữ danh sách khách có họ tên trong bao lâu, mà dẫn sang luật khác (kế toán)           |
| Luật Du lịch 2017 | Điều 43 khoản 3        | Đại lý lữ hành _"lập và lưu giữ hồ sơ về chương trình du lịch đã bán cho khách du lịch theo quy định của pháp luật"_ | Áp dụng cho **đại lý lữ hành**; là hồ sơ chương trình đã bán, không nói phải giữ thông tin liên hệ khách  |
| Luật Du lịch 2017 | Điều 53 khoản 2 điểm e | Cơ sở lưu trú _"thực hiện chế độ báo cáo, thống kê, kế toán theo quy định của pháp luật"_                            | Thống kê = số liệu tổng hợp (lượt khách, doanh thu), không cần danh tính                                  |
| Luật Du lịch 2017 | Điều 37 khoản 1 điểm đ | Mua bảo hiểm cho khách trong thời gian thực hiện chương trình                                                        | Cần danh sách người tham gia **trong thời gian tour**; sau tour chỉ cần khi có sự cố, xử lý bằng Tạm hoãn |

**Kết luận cho tour:**

- **Xóa** `contact_name` (ẩn danh), `contact_email`, `contact_phone`, `special_requests` theo cùng thời hạn 7 ngày sau khi tour COMPLETED / NO_SHOW / CANCELLED.
- **Giữ** lịch khởi hành, số người, đơn giá, tổng tiền, trạng thái, mã vé (báo cáo, thống kê) và chứng từ thanh toán (kế toán).
- Hệ thống có lưu **danh sách người tham gia** (`khach_tham_gia_tour`: họ tên, SĐT, ngày sinh — UC16). Bảng này cũng được xóa theo cùng thời hạn: họ tên đổi thành `Khách 1`, `Khách 2`…, SĐT và ngày sinh về `NULL`; **giữ** số người và kết quả điểm danh.

#### d) Khai báo lưu trú (Luật Cư trú)

| Văn bản          | Điều khoản               | Nội dung                                                                                                                                                                                                                                                             |
| ---------------- | ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Luật Cư trú 2020 | Điều 30 khoản 1, 3, 4, 5 | Cơ sở lưu trú du lịch **thông báo lưu trú** với cơ quan đăng ký cư trú (họ tên, số định danh / hộ chiếu, lý do, thời gian, địa chỉ lưu trú) **trước 23 giờ** ngày bắt đầu lưu trú; việc thông báo được ghi vào **sổ tiếp nhận lưu trú** (của cơ quan đăng ký cư trú) |

**Kết luận:** luật buộc **gửi** thông tin cho công an đúng hạn, **không** quy định cơ sở lưu trú phải giữ bản sao bao lâu sau đó. Vì vậy:

- Không được xóa `khai_bao_luu_tru` **trước khi đã thông báo** (`exported_at` còn NULL).
- Sau khi đã thông báo, thời hạn giữ là **chính sách nội bộ**. BR-LEGAL-08 hiện đặt 30 ngày sau check-out. Nhóm có thể giữ nguyên (an toàn khi công an cần đối chiếu) hoặc rút về cùng 7 ngày cho thống nhất.

---

## 3. Thiết kế

### 3.1. Khi nào đơn vào hàng chờ

| Loại                            | Trạng thái kích hoạt                                 | Thời điểm bắt đầu đếm thời hạn | Điều kiện thêm                            |
| ------------------------------- | ---------------------------------------------------- | ------------------------------ | ----------------------------------------- |
| Đặt phòng                       | `CHECKED_OUT`                                        | Lúc check-out                  | Folio `CLOSED`, số dư = 0                 |
| Đặt phòng                       | `NO_SHOW`                                            | Lúc đánh dấu no-show           | Không có folio đang mở                    |
| Đặt phòng                       | `CANCELLED` (hết hạn / khách bỏ đơn chưa thanh toán) | Lúc hủy                        | Không có thanh toán `SUCCEEDED`           |
| Tour                            | `COMPLETED`                                          | Lúc HDV hoàn tất chuyến        | Không phải Charge-to-Room chưa quyết toán |
| Tour                            | `NO_SHOW`                                            | Lúc HDV đánh dấu               | Như trên                                  |
| Tour                            | `CANCELLED`                                          | Lúc hủy                        | Không có thanh toán `SUCCEEDED`           |
| Đặt bàn (tùy chọn, giai đoạn 2) | `COMPLETED` / `NO_SHOW` / `CANCELLED`                | Lúc chuyển trạng thái          | —                                         |

> Đơn đang **CONFIRMED / CHECKED_IN** không bao giờ bị xóa, vì dịch vụ còn đang diễn ra.

### 3.2. Vòng đời một mục trong hàng chờ

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED: Đơn sang trạng thái kết thúc (enqueue, due_at = now + 7 ngày)
    SCHEDULED --> ON_HOLD: Lễ tân / Quản lý / Admin tạm hoãn (khiếu nại, tra soát) + lý do
    ON_HOLD --> SCHEDULED: Gỡ hoãn (due_at = max(due_at cũ, now + 24h))
    SCHEDULED --> PURGED: Job chạy khi now >= due_at
    SCHEDULED --> PURGED: Admin "Xóa ngay" (khách yêu cầu)
    PURGED --> [*]
```

- **Job** `PersonalDataPurgeScheduler`: chạy mỗi giờ, lấy các mục `SCHEDULED` có `due_at <= now`, xóa từng đơn trong **transaction riêng** (một đơn lỗi không chặn đơn khác), ghi audit.
- **Idempotent:** đơn đã xóa thì bỏ qua. Enqueue lần hai cho cùng đơn không tạo mục trùng (UNIQUE `target_type + target_id`).
- Ngay **trước khi xóa** kiểm tra lại: đơn vẫn ở trạng thái kết thúc, folio vẫn đóng (đề phòng lễ tân mở lại folio).

### 3.3. Xóa gì, giữ gì (theo đơn)

| Bảng / cột                                                                       | Hành động                                                                                                                 | Căn cứ                                                               |
| -------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------- |
| `dat_phong.contact_name`                                                         | → `Khách đã ẩn danh` (hoặc `Anonymous_<6 ký tự mã đơn>`)                                                                  | Giữ dòng đơn để thống kê/đối soát                                    |
| `dat_phong.contact_email`, `contact_phone`, `special_request`                    | → `NULL`                                                                                                                  | Hết mục đích sử dụng                                                 |
| `dat_phong.id_number_encrypted`, `id_number_hash`, `id_number_raw`               | → `NULL`                                                                                                                  | CCCD người đặt                                                       |
| `dat_phong`: ngày ở, số khách, hạng phòng, tổng tiền, trạng thái, `booking_code` | **Giữ**                                                                                                                   | Không định danh được người; cần cho báo cáo công suất, doanh thu     |
| `khai_bao_luu_tru` của đơn                                                       | **Không xóa ở job này.** Giữ tới khi đã khai báo công an **và** quá 30 ngày sau check-out, job BR-LEGAL-08 hiện có sẽ xóa | Luật Cư trú                                                          |
| `dat_tour.contact_name`                                                          | → ẩn danh                                                                                                                 |                                                                      |
| `dat_tour.contact_email`, `contact_phone`, `special_requests`, `attendance_note` | → `NULL`                                                                                                                  | `special_requests` có thể chứa thông tin sức khỏe                    |
| `khach_tham_gia_tour.full_name` / `phone`, `date_of_birth`                       | → `Khách <thứ tự>` / `NULL`                                                                                               | Giữ số người + kết quả điểm danh                                     |
| `nhat_ky_thong_bao.recipient` (email/SMS đã gửi cho đơn, khớp `payload.bookingCode`) | → `[đã xóa]`                                                                                                          | Địa chỉ người nhận là dữ liệu cá nhân                                |
| `dat_tour`: lịch khởi hành, số người, đơn giá, trạng thái, `qr_ticket_code`      | **Giữ**                                                                                                                   | Báo cáo tour, số khách đã phục vụ                                    |
| `thanh_toan.gateway_response` (JSON SePay)                                       | → `NULL`                                                                                                                  | Chứa số tài khoản / nội dung chuyển khoản của người trả              |
| `thanh_toan`: số tiền, mã thanh toán, mã giao dịch, thời gian                    | **Giữ**                                                                                                                   | Chứng từ kế toán                                                     |
| `hoa_don`, `giao_dich_so_khach`                                                  | **Giữ** (không chứa họ tên khách)                                                                                         | Chứng từ kế toán                                                     |
| `don_mon.note` gắn với đơn phòng                                                 | → `NULL`                                                                                                                  | Có thể chứa dị ứng (sức khỏe)                                        |
| `nguoi_dung` (tài khoản người đặt)                                               | **Không đổi**                                                                                                             | Xóa theo đơn, không theo tài khoản                                   |
| `ho_so_khach` (CCCD lưu trong tài khoản)                                         | **Không đổi** ở job này                                                                                                   | Thuộc tài khoản; xóa qua UC05 (xóa tài khoản) hoặc BR-LEGAL-08 (ảnh) |
| `danh_gia` (review)                                                              | **Không đổi**                                                                                                             | Gắn với tài khoản, khách tự đăng công khai                           |

> **Tour:** đã đối chiếu Luật Du lịch 2017 (mục 2.4c). Không có điều khoản buộc giữ họ tên / SĐT / email khách tour, nên xóa theo cùng thời hạn; chỉ giữ số liệu tổng hợp và chứng từ.

### 3.4. Xử lý sau khi đã xóa

- **Tra cứu đơn** (`/booking-lookup`) bằng mã đơn + email sẽ **không còn tìm thấy** (email đã xóa). Hiển thị thông báo chung "Không tìm thấy đơn", không tiết lộ rằng đơn đã bị xóa dữ liệu.
- **"Đặt chỗ của tôi"** (tài khoản A) vẫn liệt kê đơn, tên khách hiện `Khách đã ẩn danh`, kèm badge "Dữ liệu cá nhân đã xóa theo chính sách".
- **Admin** thấy đơn với các trường liên hệ trống và nhãn "Đã xóa dữ liệu cá nhân lúc …".

---

## 4. Thay đổi dữ liệu (đề xuất)

### 4.1. Bảng mới: hàng chờ xóa

```sql
CREATE TABLE hang_cho_xoa_du_lieu (
    id            CHAR(36)   NOT NULL DEFAULT (UUID()),
    target_type   ENUM('DAT_PHONG','DAT_TOUR','DAT_BAN') NOT NULL,
    target_id     CHAR(36)   NOT NULL,
    trigger_status VARCHAR(20) NOT NULL,          -- CHECKED_OUT / COMPLETED / NO_SHOW / CANCELLED
    enqueued_at   DATETIME   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    due_at        DATETIME   NOT NULL,            -- enqueued_at + purge-after-hours
    status        ENUM('SCHEDULED','ON_HOLD','PURGED') NOT NULL DEFAULT 'SCHEDULED',
    hold_reason   VARCHAR(255) NULL,
    held_by       CHAR(36)     NULL,
    purged_at     DATETIME     NULL,
    attempts      TINYINT      NOT NULL DEFAULT 0,
    last_error    VARCHAR(255) NULL,
    CONSTRAINT pk_hcxdl PRIMARY KEY (id),
    CONSTRAINT uq_hcxdl_target UNIQUE (target_type, target_id),
    CONSTRAINT fk_hcxdl_held_by FOREIGN KEY (held_by) REFERENCES nguoi_dung (id) ON DELETE SET NULL
) ENGINE = InnoDB;

CREATE INDEX ix_hcxdl_due ON hang_cho_xoa_du_lieu (status, due_at);
```

Dùng bảng riêng (thay vì thêm cột vào `dat_phong` / `dat_tour`) vì admin cần **một màn hình** xem mọi đơn sắp bị xóa, hoãn / gỡ hoãn / xóa ngay; đồng thời không phải sửa nhiều bảng nghiệp vụ.

### 4.2. Cột phụ trên đơn (tùy chọn)

`dat_phong.pii_purged_at`, `dat_tour.pii_purged_at` (DATETIME NULL), để màn hình đơn biết ngay đơn đã bị xóa dữ liệu mà không cần join hàng chờ.

### 4.3. Cấu hình

```yaml
app:
  privacy:
    purge-after-hours: 168 # 7 ngày từ lúc đơn kết thúc tới lúc xóa dữ liệu cá nhân (mục 2.4b)
    purge-job-cron: "0 15 * * * *" # mỗi giờ, phút 15
```

---

## 5. Thay đổi code (gợi ý vị trí)

| Vị trí                                                                                      | Thay đổi                                                                                                                                                                     |
| ------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `entity/HangChoXoaDuLieu.java`, `repository/HangChoXoaDuLieuRepository.java`                | Mới                                                                                                                                                                          |
| `service/privacy/PersonalDataPurgeService.java`                                             | `enqueue(type, id, status)`, `purgeBooking(type, id)` (đúng bảng 3.3), `hold(id, reason)`, `release(id)`, `purgeNow(id)`                                                     |
| `scheduler/PersonalDataPurgeScheduler.java`                                                 | Job mỗi giờ: lấy mục đến hạn, gọi `purgeBooking` trong transaction riêng, ghi audit                                                                                          |
| `DatPhongServiceImpl.checkOutLuuTru`                                                        | Sau khi check-out và folio đóng → `enqueue(DAT_PHONG, id, CHECKED_OUT)`                                                                                                      |
| `DatPhongServiceImpl.danhDauNoShow`, `huyDoQuaHanThanhToan`                                 | `enqueue(…, NO_SHOW / CANCELLED)`                                                                                                                                            |
| `TourServiceImpl.hoanThanhChuyenDi`, `huongDanVienCapNhatTrangThai`, `huyDoQuaHanThanhToan` | `enqueue(DAT_TOUR, …)`                                                                                                                                                       |
| `FolioServiceImpl` (lúc đóng folio)                                                         | Nếu đơn đã CHECKED_OUT mà chưa có trong hàng chờ thì enqueue lúc này (trường hợp check-out trước, quyết toán sau)                                                            |
| `DataAnonymizationService.anonymize(userId)` (UC05)                                         | Rút gọn: chỉ xóa **tài khoản** + hồ sơ CCCD + consent + đơn **đang chờ thanh toán**. Đơn đã kết thúc giao cho hàng chờ (có thể `purgeNow` luôn)                              |
| `AuditAction`                                                                               | Thêm `PERSONAL_DATA_PURGE_SCHEDULED`, `PERSONAL_DATA_PURGED`, `PERSONAL_DATA_PURGE_HELD`, `PERSONAL_DATA_PURGE_RELEASED` (cột `action` là VARCHAR, không cần migrate)        |
| `controller/AdminPrivacyController.java`                                                    | `GET /api/admin/hang-cho-xoa` (lọc trạng thái, sắp tới hạn), `POST /{id}/hoan`, `POST /{id}/go-hoan` (RECEPTIONIST / MANAGER / ADMIN), `POST /{id}/xoa-ngay` (**chỉ ADMIN**) |

**Không làm** trong job này: xóa `khai_bao_luu_tru` (job BR-LEGAL-08 lo), xóa tài khoản (UC05 lo).

---

## 6. Email sau khi check-out

> Phần email do thành viên khác phụ trách, **chỉ mô tả điểm tích hợp**, chưa code.

- **Thời điểm:** cùng lúc enqueue (check-out / tour hoàn tất). Gửi tới `contact_email` của **đơn** (người sử dụng dịch vụ, tức B trong ví dụ đặt hộ), không gửi tới email tài khoản người đặt.
- **Nội dung gợi ý:** cảm ơn đã sử dụng dịch vụ; thông báo theo chính sách bảo vệ dữ liệu cá nhân, các thông tin cá nhân của đơn `#mã` sẽ được xóa khỏi hệ thống **sau 7 ngày (vào lúc `due_at`)**; nếu có khiếu nại cần giữ hồ sơ, liên hệ lễ tân trước thời điểm đó; thông tin khai báo lưu trú được lưu theo quy định Luật Cư trú.
- **Điểm móc nối:** `PersonalDataPurgeService.enqueue` phát một sự kiện (ví dụ `BookingPurgeScheduledEvent(type, id, dueAt)`). Module email lắng nghe sự kiện và gửi, nên hai phần không phụ thuộc trực tiếp và **không xung đột code**.
- **Phải gửi email trước khi xóa**, vì sau `due_at` thì `contact_email` đã bị xóa.

---

## 7. Giao diện (phác thảo)

| Nơi                                                     | Thay đổi                                                                                                                                                                                                |
| ------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Admin → Xóa dữ liệu cá nhân**, tab "Tự động xóa theo đơn" (dùng chung trang `/admin/yeu-cau-du-lieu` với tab UC05) | Bảng: mã đơn, loại, trạng thái kích hoạt, `due_at` (đếm ngược), trạng thái hàng chờ. Nút **Tạm hoãn** (bắt nhập lý do) và **Gỡ hoãn** cho Lễ tân / Quản lý / Admin; nút **Xóa ngay** chỉ hiện với Admin |
| **Admin → Chi tiết đơn**                                | Nhãn "Dữ liệu cá nhân sẽ bị xóa lúc …" hoặc "Đã xóa lúc …"                                                                                                                                              |
| **Khách → Đặt chỗ của tôi**                             | Đơn đã xóa: badge "Dữ liệu cá nhân đã xóa theo chính sách"                                                                                                                                              |
| **Profile → Quyền riêng tư**                            | Đổi nội dung giải thích: dữ liệu trên đơn tự xóa 7 ngày sau khi hoàn tất; nút "Yêu cầu xóa dữ liệu" đổi thành **"Xóa tài khoản"** (UC05)                                                                |
| **Trang Chính sách bảo mật** (`privacyPolicy.constant`) | Bổ sung điều khoản thời hạn lưu trữ (7 ngày sau khi đơn kết thúc), danh sách dữ liệu được giữ theo luật, và quyền yêu cầu xóa sớm                                                                       |

---

## 8. Trường hợp biên

| Tình huống                                  | Xử lý                                                                                                                                                                                    |
| ------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Check-out nhưng folio còn dư nợ             | Chưa enqueue; enqueue khi folio đóng                                                                                                                                                     |
| Khách khiếu nại sau check-out               | Lễ tân (hoặc Quản lý / Admin) bấm **Tạm hoãn** trước `due_at`; xử lý xong thì **Gỡ hoãn**                                                                                                |
| Khách (kể cả không tài khoản) muốn xóa ngay | Lễ tân xác minh (mã đơn + giấy tờ khớp đơn) → bấm **Yêu cầu xóa ngay**, bắt buộc ghi cách xác minh → đơn được gắn cờ, **không đổi trạng thái** (vẫn đếm ngược) → **Admin** thấy ở bộ lọc "Khách yêu cầu xóa ngay" và bấm **Xóa ngay**. Admin chưa xử lý thì tới hạn job vẫn xóa. Admin không đồng ý (vd đang tranh chấp) thì **Tạm hoãn** kèm lý do — tạm hoãn tự bỏ cờ yêu cầu (NĐ 356/2025 Điều 5 khoản 4: thực hiện trong 20 ngày) |
| Một khách có nhiều đơn                      | Mỗi đơn có đồng hồ 7 ngày riêng theo thời điểm kết thúc của đơn đó                                                                                                                       |
| Tour **Charge-to-Room** gắn với đơn phòng   | Xóa dữ liệu tour khi tour kết thúc; folio thuộc đơn phòng, đã xử lý ở dòng đơn phòng                                                                                                     |
| A xóa tài khoản khi đơn đặt hộ B còn đang ở | UC05 đã chặn nếu còn booking CONFIRMED/CHECKED_IN. Sau khi B check-out, đơn vào hàng chờ như thường                                                                                      |
| Job lỗi giữa chừng                          | Mỗi đơn chạy transaction riêng; tăng `attempts` + ghi `last_error`; lần chạy sau thử lại; quá 5 lần thì cảnh báo admin                                                                   |
| Đơn đã bị UC05 ẩn danh trước đó             | `purgeBooking` idempotent: trường đã NULL thì bỏ qua, đánh dấu `PURGED`                                                                                                                  |
| Dữ liệu demo trong `hotel_management.sql`   | Đơn CHECKED_OUT / CANCELLED / NO_SHOW mẫu nên có sẵn dòng hàng chờ (một dòng còn hạn, một dòng ON_HOLD) để demo màn admin                                                                |

---

## 9. So sánh với bản thiết kế cũ (yêu cầu xóa theo chủ thể)

|                       | Bản cũ (khách gửi yêu cầu)                                 | Bản mới (tự động theo đơn)                            |
| --------------------- | ---------------------------------------------------------- | ----------------------------------------------------- |
| Khách không tài khoản | Cần trang public + OTP                                     | **Tự động**, không cần làm gì                         |
| Đặt hộ (A cho B)      | Cần cờ `booked_on_behalf`, xác minh B, luồng A khởi tạo hộ | **Tự nhiên đúng**: xóa theo đơn                       |
| Admin                 | Duyệt từng yêu cầu                                         | Chỉ xử lý ngoại lệ (hoãn / xóa ngay)                  |
| Khối lượng code       | Lớn (OTP, 2 bảng mới, nhiều API public)                    | Nhỏ (1 bảng, 1 service, 1 job, 1 màn admin)           |
| Rủi ro                | Dò email/SĐT qua API public                                | Xóa quá sớm khi có khiếu nại (giảm bằng **Tạm hoãn**) |

Các luồng S2/S3 (OTP, trang public yêu cầu xóa) của bản cũ **bỏ**. Cờ `booked_on_behalf` **không bắt buộc** nữa, nhưng vẫn hữu ích nếu sau này muốn hiển thị "đặt hộ" cho lễ tân.

---

## 10. Lộ trình & điểm cần nhóm chốt

**Giai đoạn 1 (đủ demo):** bảng hàng chờ, `PersonalDataPurgeService` + job; enqueue ở check-out phòng / hoàn tất tour / hủy / no-show; màn admin danh sách + Tạm hoãn / Xóa ngay; cập nhật nội dung Profile và Chính sách bảo mật.
**Giai đoạn 2:** sự kiện cho module email gửi thư sau check-out; rút gọn UC05 còn xóa tài khoản; đặt bàn nhà hàng.

**Đã chốt (16/10/2026):**

| #   | Điểm                                               | Quyết định                                                                                                   |
| --- | -------------------------------------------------- | ------------------------------------------------------------------------------------------------------------ |
| 1   | Thời hạn mặc định                                  | **7 ngày (168 giờ)**, cấu hình được. 72h không còn căn cứ pháp lý (mục 2.4a, 2.4b)                           |
| 2   | Đơn CANCELLED do hết hạn thanh toán / khách bỏ đơn | **Vẫn đưa vào hàng chờ**, cùng thời hạn như các đơn khác                                                     |
| 3   | Danh sách khách tour (họ tên, SĐT, email)          | **Xóa theo cùng chính sách**, vì Luật Du lịch không buộc giữ; chỉ giữ số liệu tổng hợp + chứng từ (mục 2.4c) |
| 4   | Phân quyền                                         | **Tạm hoãn / Gỡ hoãn:** RECEPTIONIST, MANAGER, ADMIN · **Xóa ngay:** chỉ ADMIN                               |

**Còn để ngỏ:**

- Thời hạn giữ `khai_bao_luu_tru` sau khi đã thông báo công an: giữ 30 ngày như BR-LEGAL-08 hay rút về 7 ngày (mục 2.4d).
- Bổ sung Luật BVDLCN 91/2025 và Luật Kế toán vào `00_Policy/`; đổi tên 2 file nghị định cho đúng.
- Sửa căn cứ SLA 72h của UC05 trong Business Rules sang NĐ 356/2025 (02 ngày làm việc + 20 ngày).

---

## 11. Đã triển khai (giai đoạn 1 — 20/10/2026)

### 11.1. Khác so với đề xuất ở mục 5

| Đề xuất                                                                  | Thực tế                                                                                                                                                                                                                                                                      | Lý do                                                                                                                                                                 |
| ------------------------------------------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Gọi `enqueue(...)` ở từng chỗ đổi trạng thái (check-out, no-show, hủy…) | **Job quét đối soát**: mỗi lượt `INSERT IGNORE … SELECT` các đơn đã kết thúc chưa có trong hàng chờ. Đơn `CHECKED_OUT` còn folio `OPEN` thì chưa vào; folio đóng thì lượt sau tự vào | Không phải sửa `DatPhongServiceImpl` / `TourServiceImpl` / `FolioServiceImpl` (nhiều thành viên cùng sửa, dễ conflict) và không sót luồng mới. Lệch thời điểm bắt đầu đếm ≤ 1 giờ so với 7 ngày |
| Cột `dat_phong.pii_purged_at`, `dat_tour.pii_purged_at`                  | **Chưa làm**                                                                                                                                                                                                                                                                 | Màn hàng chờ đã có `purged_at`; badge "đã xóa" ở "Đặt chỗ của tôi" để giai đoạn 2                                                                                     |
| Bảng hàng chờ                                                            | Thêm `held_at`, `purged_by` (NULL = job tự động) và CHECK `ON_HOLD` phải có lý do                                                                                                                                                                                           | Màn admin hiển thị ai hoãn / ai xóa, lúc nào                                                                                                                         |
| Xóa ngay đơn đang `ON_HOLD`                                              | **Không cho**, phải gỡ hoãn trước (409)                                                                                                                                                                                                                                      | Đơn hoãn vì đang tranh chấp, xóa ngay sẽ mất bằng chứng                                                                                                              |
| Lễ tân chuyển yêu cầu xóa ngay cho Admin (mục 8)                         | Cột `purge_requested_at`, `purge_requested_by`, `purge_request_note` — **cờ**, không thêm status. API `POST /{id}/yeu-cau-xoa-ngay {note}` (RECEPTIONIST, MANAGER, ADMIN); danh sách lọc `requested=true`; thống kê `purgeRequested`; audit `PERSONAL_DATA_PURGE_REQUESTED` | Không phải sửa job / truy vấn tới hạn; đơn không bao giờ kẹt nếu admin quên. Ghi chú xác minh bắt buộc để không ai chỉ biết mã đơn mà xóa được dữ liệu người khác |

### 11.2. Danh sách file

| Phần                    | File                                                                                                                                                                              |
| ----------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Database                | `hotel_management.sql`: bảng `hang_cho_xoa_du_lieu`; seed 3 dòng demo (BK-DEMO-005 đang đếm ngược, BK-DEMO-006 đã xóa, BK-DEMO-007 tạm hoãn); kiểm tra `invalid_purged_bookings` |
| Backend — dữ liệu       | `PurgeTargetType`, `PurgeQueueStatus`, `HangChoXoaDuLieu`, `HangChoXoaDuLieuRepository`                                                                                          |
| Backend — nghiệp vụ     | `service/privacy/PersonalDataPurgeService` (quét, xóa theo bảng 3.3, hoãn / gỡ hoãn / xóa ngay), `scheduler/PersonalDataPurgeScheduler`                                         |
| Backend — API           | `AdminPrivacyController` `/api/admin/hang-cho-xoa` (GET, `/thong-ke`, `/{id}/hoan`, `/{id}/go-hoan`, `/{id}/xoa-ngay`); DTO `TamHoanXoaRequest`, `HangChoXoaResponse`, `HangChoXoaThongKeResponse` |
| Backend — khác          | `AuditAction` + 4 hằng `PERSONAL_DATA_PURGE_*`; `application.yml` `app.privacy.*`; `.env.example` (tùy chọn)                                                                      |
| Frontend                | Gộp vào trang có sẵn `page/admin/YeuCauDuLieuPage.tsx` (`/admin/yeu-cau-du-lieu`, menu "Xóa Dữ liệu (NĐ 356)") thành 2 tab: **Tự động xóa theo đơn** (`components/admin/privacy/PurgeQueueTab.tsx`, lễ tân trở lên) và **Yêu cầu xóa tài khoản** (UC05, chỉ MANAGER/ADMIN thấy); `services/hangChoXoaService.ts`; nội dung `privacyPolicy.constant.ts` (mục 3, 5) và `PrivacySection.tsx` |

### 11.3. Cấu hình & demo

```yaml
app.privacy.purge-after-hours: ${PRIVACY_PURGE_AFTER_HOURS:168}     # 7 ngày
app.privacy.purge-job-cron: ${PRIVACY_PURGE_JOB_CRON:0 15 * * * *}  # phút 15 mỗi giờ
```

Demo nhanh: đặt `PRIVACY_PURGE_AFTER_HOURS=0` và `PRIVACY_PURGE_JOB_CRON=*/20 * * * * *` trong `backend/.env` → đơn vừa kết thúc bị xóa sau ≤ 20 giây. **Trả về mặc định trước khi nộp.**

### 11.4. Đã kiểm thử (DB tạm, app thật)

- Job: đơn tour `COMPLETED` vào hàng chờ và bị xóa (liên hệ, người tham gia, JSON SePay, người nhận email); đơn đang hoãn / chưa tới hạn / đang `CONFIRMED` không bị đụng.
- Đơn `CHECKED_OUT` còn folio `OPEN` → **không** vào hàng chờ; đóng folio → lượt sau vào và bị xóa.
- API (24/24): 401 khi chưa đăng nhập; GUEST, FNB_STAFF → 403; lễ tân hoãn / gỡ hoãn được, xóa ngay → 403; admin xóa ngay được; xóa đơn đang hoãn / xóa lại / hoãn đơn đã xóa → 409; gỡ hoãn đảm bảo còn ≥ 24 giờ; response không chứa email; tra cứu đơn đã xóa → 404 chung; tài khoản người đặt vẫn đăng nhập được.

Kịch bản test đầy đủ (hàng chờ, xóa tài khoản UC05, danh sách tài khoản): [09_Data_Erasure_Test_Plan.md](09_Data_Erasure_Test_Plan.md).

### 11.5. Giai đoạn 2 (chưa làm)

- Điểm móc cho module email (mục 6): phát sự kiện trong `PersonalDataPurgeService.enqueueEndedBookings` — cần đổi câu `INSERT … SELECT` sang lấy danh sách id vừa thêm.
- Rút gọn UC05 còn xóa tài khoản; đặt bàn nhà hàng (`DAT_BAN` đã có trong enum, job chưa quét).
- Badge "Dữ liệu cá nhân đã xóa" ở "Đặt chỗ của tôi" và chi tiết đơn admin.
