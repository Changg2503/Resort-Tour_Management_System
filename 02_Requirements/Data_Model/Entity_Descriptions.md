# MÔ TẢ CHI TIẾT CÁC THỰC THỂ DỮ LIỆU (ENTITY DESCRIPTIONS)

## Dự án: PhucNguyen Resort & Tour Hub (SWP391-HOS-02)

Tài liệu này cung cấp bản đặc tả chi tiết toàn bộ **33 thực thể dữ liệu (Data Entities)** được định nghĩa trong lược đồ cơ sở dữ liệu `05_Development/database/hotel_management.sql`. Mỗi thực thể được mô tả nhất quán theo chuẩn phân tích thiết kế dữ liệu doanh nghiệp.

---

## MỤC LỤC DANH SÁCH 33 THỰC THỂ

| Phân hệ (Module)              | Tên Bảng (Physical Table) | Tên Thực Thể Nghiệp Vụ (Logical Entity)       |
| :---------------------------- | :------------------------ | :-------------------------------------------- |
| **Module 1: Auth & Privacy**  | `nguoi_dung`              | Tài khoản Người dùng                          |
|                               | `vai_tro`                 | Danh mục Vai trò Hệ thống                     |
|                               | `nguoi_dung_vai_tro`      | Phân quyền Người dùng - Vai trò               |
|                               | `ho_so_khach`             | Hồ sơ Cá nhân Nhạy cảm (PII Encrypted)        |
|                               | `dong_y_du_lieu`          | Bản ghi Đồng ý Tường minh (Consent Log)       |
|                               | `yeu_cau_du_lieu`         | Yêu cầu Quyền Dữ liệu Cá nhân (Data Requests) |
| **Module 2: Rooms & PMS**     | `hang_phong`              | Danh mục Hạng phòng (Room Category)           |
|                               | `anh_hang_phong`          | Bộ sưu tập Hình ảnh Hạng phòng                |
|                               | `phong`                   | Buồng phòng Vật lý Thực tế (Physical Rooms)   |
|                               | `gia_phong_theo_ngay`     | Bảng Giá phòng Biến động theo Ngày            |
|                               | `ton_kho_phong`           | Tồn kho Buồng phòng Hàng ngày                 |
|                               | `dat_phong`               | Đơn Đặt phòng Tổng quát (Room Booking)        |
|                               | `chi_tiet_dat_phong`      | Chi tiết Đặt phòng & Gán số phòng             |
|                               | `khai_bao_luu_tru`        | Hồ sơ Khai báo Tạm trú Công an                |
| **Module 3: Restaurant POS**  | `nhom_mon_an`             | Nhóm Thực đơn Ẩm thực                         |
|                               | `mon_an`                  | Món ăn & Đồ uống (Menu Item)                  |
|                               | `ban_an`                  | Danh mục Bàn ăn Nhà hàng                      |
|                               | `dat_ban`                 | Đơn Đặt bàn Nhà hàng Trực tuyến               |
|                               | `don_mon`                 | Đơn Gọi món (F&B Order / KOT Header)          |
|                               | `chi_tiet_don_mon`        | Chi tiết Món trong Order (KOT Item)           |
|                               | `lich_su_trang_thai_don`  | Nhật ký Chuyển trạng thái Đơn món             |
| **Module 4: Tour Operations** | `tour`                    | Danh mục Chương trình Tour                    |
|                               | `anh_tour`                | Hình ảnh Khám phá Tour                        |
|                               | `lich_khoi_hanh_tour`     | Lịch Khởi hành & Điều phối Sĩ số              |
|                               | `dat_tour`                | Đơn Đặt Tour & Vé Du lịch Điện tử             |
|                               | `danh_gia`                | Đánh giá & Chấm điểm 5 Sao Trải nghiệm        |
| **Module 5: Master Billing**  | `ngay_lam_viec`           | Ngày Làm việc Kế toán (Night Audit)           |
|                               | `so_khach`                | Sổ Chi tiêu Phòng (Master Folio)              |
|                               | `giao_dich_so_khach`      | Giao dịch Chi tiêu & Cấn trừ Folio            |
|                               | `hoa_don`                 | Hóa đơn Hợp nhất (Consolidated Invoice)       |
|                               | `chi_tiet_hoa_don`        | Chi tiết Dòng Hóa đơn Hợp nhất                |
|                               | `thanh_toan`              | Giao dịch Thanh toán Tài chính                |
|                               | `nhat_ky_thong_bao`       | Nhật ký Thông báo Giao dịch (Email/SMS)       |

---

## PHẦN 1 — MODULE 1: TÀI KHOẢN, HỒ SƠ & BẢO MẬT DỮ LIỆU CÁ NHÂN

### 1. `nguoi_dung` (Tài khoản Người dùng)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                       |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Quản lý thông tin tài khoản đăng nhập, định danh cơ bản, thông tin liên lạc và trạng thái hoạt động của mọi chủ thể trong hệ thống (Khách lưu trú, Lễ tân, Nhân viên F&B, Hướng dẫn viên, Quản trị viên). Bảng này được tách biệt có chủ đích khỏi dữ liệu định danh nhạy cảm (CCCD/Hộ chiếu) nhằm tuân thủ nguyên tắc Privacy by Design của Luật BVDLCN 91/2025/QH15 và NĐ 356/2025/NĐ-CP. |
| **Key business attributes**     | `email` (địa chỉ thư điện tử xác thực và đăng nhập), `password_hash` (chuỗi mã hóa băm mật khẩu chuẩn BCrypt với cost $\ge 12$), `full_name` (họ và tên giao dịch), `phone` (số điện thoại liên hệ), `status` (trạng thái tài khoản), `email_verified_at` (thời điểm xác minh hòm thư), `anonymized_at` (thời điểm ẩn danh hóa dữ liệu cá nhân theo yêu cầu xóa).                           |
| **Business identity**           | Surrogate Key:`id` (UUID v4 CHAR(36)); Natural Key: `email` (UNIQUE constraint chống trùng lặp).                                                                                                                                                                                                                                                                                            |
| **Status / lifecycle**          | `PENDING_VERIFICATION` (Chờ kích hoạt email qua liên kết OTP) $\to$ `ACTIVE` (Tài khoản hoạt động đầy đủ quyền) $\to$ `LOCKED` (Khóa tạm thời 15 phút sau 5 lần nhập sai pass, hoặc khóa vĩnh viễn sau 10 lần) $\to$ `ANONYMIZED` (Đã ẩn danh hóa theo Điều 5 NĐ 356/2025).                                                                                                                 |
| **Relationships & Constraints** | 1:1 với`ho_so_khach` (ON DELETE CASCADE), 1:N với `nguoi_dung_vai_tro` (ON DELETE CASCADE), 1:N với `dong_y_du_lieu`, 1:N với `yeu_cau_du_lieu`, 1:N với các bảng giao dịch nghiệp vụ (`dat_phong`, `dat_tour`, `dat_ban`, `don_mon`, `danh_gia`).                                                                                                                                          |

---

### 2. `vai_tro` (Danh mục Vai trò Hệ thống)

| Attributes                      | Value                                                                                                                                                                                          |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu trữ danh mục các nhóm quyền hạn và vai trò chuẩn tắc trong hệ sinh thái quản trị resort, phục vụ cơ chế kiểm soát truy cập dựa trên vai trò (Role-Based Access Control - RBAC).            |
| **Key business attributes**     | `code` (mã định danh vai trò chuẩn hóa dạng chữ in hoa), `name` (tên hiển thị thân thiện của vai trò bằng tiếng Việt), `description` (phạm vi trách nhiệm và giới hạn thẩm quyền của vai trò). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `code` (UNIQUE: `GUEST`, `RECEPTIONIST`, `FNB_STAFF`, `TOUR_GUIDE`, `MANAGER`, `ADMIN`).                                                      |
| **Status / lifecycle**          | Thực thể danh mục nền tảng (Reference Master Data), tồn tại tĩnh theo vòng đời ứng dụng; việc thêm mới/thay đổi đòi hỏi can thiệp migration hệ thống.                                          |
| **Relationships & Constraints** | 1:N với`nguoi_dung_vai_tro` (ON DELETE RESTRICT - nghiêm cấm xóa vai trò nếu đang có nhân sự nắm giữ).                                                                                         |

---

### 3. `nguoi_dung_vai_tro` (Phân quyền Người dùng - Vai trò)

| Attributes                      | Value                                                                                                                                                                               |
| :------------------------------ | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Thực thể liên kết (Junction Table) giải quyết quan hệ nhiều-nhiều (N:N) giữa người dùng và vai trò; quản lý thời điểm cấp phát quyền hạn nhằm phục vụ kiểm toán bảo mật.            |
| **Key business attributes**     | `nguoi_dung_id` (mã tham chiếu tài khoản), `vai_tro_id` (mã tham chiếu vai trò được cấp), `assigned_at` (nhãn thời gian cấp quyền phục vụ Audit Log theo `BR-LEGAL-05`).            |
| **Business identity**           | Composite Primary Key:`(nguoi_dung_id, vai_tro_id)`.                                                                                                                                |
| **Status / lifecycle**          | Tạo mới khi Admin phân quyền hoặc Guest đăng ký thành công$\to$ Bị xóa khi thu hồi quyền hạn nhân sự.                                                                               |
| **Relationships & Constraints** | FK tới`nguoi_dung` (ON DELETE CASCADE), FK tới `vai_tro` (ON DELETE RESTRICT). Tuân thủ quy tắc `BR-BIZ-05`: Mỗi nhân sự tại một thời điểm chỉ đảm nhận 1 vai trò tác nghiệp chính. |

---

### 4. `ho_so_khach` (Hồ sơ Cá nhân Nhạy cảm - PII Encrypted)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                        |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu trữ hồ sơ nhân thân và tài liệu nhận dạng khách hàng (CCCD, Hộ chiếu, ngày sinh, quốc tịch, ảnh chụp giấy tờ). Toàn bộ số định danh được mã hóa AES-256 đối xứng ở tầng ứng dụng trước khi ghi xuống cơ sở dữ liệu để tuân thủ Điều 4 NĐ 356/2025/NĐ-CP.                                                                                                                                                                 |
| **Key business attributes**     | `id_type` (loại giấy tờ), `id_number_encrypted` (chuỗi nhị phân VARBINARY chứa số định danh đã mã hóa AES-256-GCM), `id_number_hash` (mã băm một chiều SHA-256 phục vụ đối soát tìm kiếm chính xác mà không cần giải mã), `date_of_birth` (ngày sinh), `gender` (giới tính), `nationality` (quốc tịch), `permanent_address` (địa chỉ thường trú), `id_document_image_url` (đường dẫn lưu trữ an toàn ảnh chụp tài liệu gốc). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Quan hệ định danh 1:1 duy nhất thông qua `nguoi_dung_id` (UNIQUE constraint).                                                                                                                                                                                                                                                                                                            |
| **Status / lifecycle**          | Khởi tạo khi khách hoàn tất hồ sơ hoặc Check-in$\to$ Cập nhật thông tin định danh $\to$ Tự động xóa file scan sau 30 ngày kể từ checkout (`BR-LEGAL-08`) $\to$ Xóa triệt để bản ghi khi khách thực thi Quyền được xóa dữ liệu (Right to Deletion).                                                                                                                                                                           |
| **Relationships & Constraints** | FK duy nhất tới`nguoi_dung(id)` (ON DELETE CASCADE). Che mờ tự động khi hiển thị cho nhân viên lễ tân (`****1234`).                                                                                                                                                                                                                                                                                                          |

---

### 5. `dong_y_du_lieu` (Bản ghi Đồng ý Tường minh - Consent Log)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                 |
| :------------------------------ | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu vết lịch sử chấp thuận có giá trị pháp lý của người dùng đối với các điều khoản xử lý dữ liệu cá nhân theo yêu cầu bắt buộc của Điều 6 Nghị định 356/2025/NĐ-CP.                                                                                                                                                                                                  |
| **Key business attributes**     | `consent_type` (loại điều khoản chấp thuận: Điều khoản dịch vụ, Chính sách NĐ 356, Xử lý dữ liệu định danh), `is_granted` (trạng thái: 1 = Đồng ý, 0 = Thu hồi), `granted_at` (thời điểm ghi nhận), `ip_address` (địa chỉ IP của thiết bị gửi request), `user_agent` (thông tin định danh trình duyệt), `consent_text_version` (phiên bản văn bản pháp lý đã đồng ý). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                                                                                                                                   |
| **Status / lifecycle**          | Bất biến (Append-Only log). Không được phép cập nhật (`UPDATE`) dữ liệu; khi khách thu hồi sự đồng ý, một bản ghi mới có `is_granted = 0` được tạo ra.                                                                                                                                                                                                                |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (ON DELETE CASCADE). Dữ liệu log được bảo quản tối thiểu 5 năm theo quy định kiểm toán an ninh mạng.                                                                                                                                                                                                                                           |

---

### 6. `yeu_cau_du_lieu` (Yêu cầu Quyền Dữ liệu Cá nhân)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                            |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý toàn bộ quy trình tiếp nhận, theo dõi tiến độ và phê duyệt các quyền của chủ thể dữ liệu theo Điều 5 NĐ 356/2025 (Quyền xuất dữ liệu, sửa đổi thông tin, hạn chế xử lý và đặc biệt là Quyền được xóa dữ liệu - Right to Deletion trong vòng 72 giờ).                                                                                                     |
| **Key business attributes**     | `request_type` (loại quyền yêu cầu: Xóa dữ liệu, Trích xuất dữ liệu, Chỉnh sửa, Giới hạn xử lý), `status` (trạng thái giải quyết), `requested_at` (thời điểm gửi yêu cầu), `processed_at` (mốc hoàn thành thực tế), `processed_by` (ID quản trị viên phê duyệt), `rejection_reason` (lý do từ chối nếu không hợp lệ), `audit_note` (ghi chú kiểm toán kỹ thuật). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                                                                                                                              |
| **Status / lifecycle**          | `PENDING` (Khách gửi yêu cầu) $\to$ `IN_PROGRESS` (Admin đang thẩm tra điều kiện nợ/booking) $\to$ `COMPLETED` (Đã xử lý ẩn danh hóa trong vòng $\le 72$ giờ) hoặc `REJECTED` (Bác bỏ do vi phạm quy tắc còn công nợ chưa trả).                                                                                                                                  |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (ON DELETE RESTRICT để lưu trữ bằng chứng kiểm toán kể cả khi tài khoản đã bị ẩn danh).                                                                                                                                                                                                                                                   |

---

## PHẦN 2 — MODULE 2: HẠNG PHÒNG, PHÒNG VẬT LÝ, TỒN KHO & ĐẶT PHÒNG (PMS)

### 7. `hang_phong` (Danh mục Hạng phòng - Room Category)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                              |
| :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Đại diện cho gói sản phẩm lưu trú thương mại bán ra thị trường (ví dụ: Deluxe Hướng Biển, Biệt Thự Vườn Tổng Thống), quản lý sức chứa tiêu chuẩn và đơn giá cơ sở.                                                                                                                                                 |
| **Key business attributes**     | `code` (mã sản phẩm hạng phòng duy nhất), `name` (tên hiển thị tiếp thị), `standard_occupancy` (số lượng khách tiêu chuẩn), `max_occupancy` (sức chứa tối đa cho phép), `base_price_per_night` (giá niêm yết tiêu chuẩn lưu kiểu `DECIMAL(15,2)`), `area_sqm` (diện tích m²), `is_active` (trạng thái kinh doanh). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `code` (UNIQUE).                                                                                                                                                                                                                                                  |
| **Status / lifecycle**          | Khởi tạo$\to$ Đang mở bán (`is_active = TRUE`) $\to$ Tạm dừng kinh doanh (`is_active = FALSE`). Tuân thủ `BR-BIZ-09`: Không được xóa danh mục nếu đang có booking active.                                                                                                                                          |
| **Relationships & Constraints** | 1:N với`anh_hang_phong` (CASCADE), 1:N với `phong` (RESTRICT), 1:N với `gia_phong_theo_ngay` (CASCADE), 1:N với `ton_kho_phong` (CASCADE), 1:N với `chi_tiet_dat_phong` (RESTRICT).                                                                                                                                |

---

### 8. `anh_hang_phong` (Bộ sưu tập Hình ảnh Hạng phòng)

| Attributes                      | Value                                                                                                                                                                                    |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu trữ danh sách ảnh chụp thực tế chất lượng cao của từng hạng phòng nhằm đáp ứng quy tắc`BR-BIZ-08` (mọi listing trước khi publish bắt buộc phải có ít nhất $\ge 1$ ảnh).              |
| **Key business attributes**     | `image_url` (đường dẫn CDN lưu trữ ảnh đã tối ưu hóa), `is_primary` (cờ đánh dấu ảnh đại diện chính của phòng), `display_order` (thứ tự sắp xếp slider), `caption` (chú thích góc chụp). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                      |
| **Status / lifecycle**          | Quản lý theo vòng đời của hạng phòng cha.                                                                                                                                                |
| **Relationships & Constraints** | FK tới`hang_phong(id)` (ON DELETE CASCADE). Kiểm tra định dạng upload thực tế $\le 5$MB (`BR-TECH-07`).                                                                                  |

---

### 9. `phong` (Buồng phòng Vật lý Thực tế - Physical Rooms)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                        |
| :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Đại diện cho tài sản buồng phòng cụ thể trong khuôn viên resort (ví dụ: Phòng 102, Villa V201), quản lý vị trí tầng và đồng bộ trạng thái giữa bộ phận Lễ tân và Buồng phòng (Housekeeping).                                                                                                                 |
| **Key business attributes**     | `room_number` (số hiệu phòng vật lý thực tế), `floor` (tầng), `physical_status` (trạng thái vận hành tiếp tân: Sẵn sàng, Có khách, Đang bảo trì, Hỏng hóc), `hk_status` (trạng thái vệ sinh buồng phòng: Sạch, Bẩn, Đang kiểm tra), `note` (ghi chú buồng phòng).                                            |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `room_number` (UNIQUE).                                                                                                                                                                                                                                     |
| **Status / lifecycle**          | **Physical Status:** `AVAILABLE` $\to$ `OCCUPIED` (khi Check-in) $\to$ `AVAILABLE` (khi Check-out) / `MAINTENANCE` (bảo trì cấm gán phòng).**Housekeeping Status:** `CLEAN` $\to$ `DIRTY` (ngay sau khi khách trả phòng) $\to$ `INSPECTING` (đang kiểm tra dọn dẹp) $\to$ `CLEAN` (Housekeeping nghiệm thu). |
| **Relationships & Constraints** | FK tới`hang_phong(id)` (ON DELETE RESTRICT). Tuân thủ quy tắc `BR-BIZ-18`: Chỉ được phép Check-in vào phòng có `hk_status = CLEAN` và `physical_status = AVAILABLE`.                                                                                                                                         |

---

### 10. `gia_phong_theo_ngay` (Bảng Giá phòng Biến động theo Ngày)

| Attributes                      | Value                                                                                                                                                                     |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Hỗ trợ chính sách giá linh động (Dynamic Pricing), cho phép quản lý cấu hình giá phòng chi tiết theo từng ngày lễ tết, mùa cao điểm/thấp điểm hoặc cuối tuần.             |
| **Key business attributes**     | `apply_date` (ngày áp dụng giá cụ thể), `price` (đơn giá phòng áp dụng thực tế `DECIMAL(15,2)`), `is_weekend` (cờ cuối tuần), `is_holiday` (cờ ngày lễ/sự kiện đặc biệt). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Composite Unique: `(hang_phong_id, apply_date)`.                                                                                      |
| **Status / lifecycle**          | Khởi tạo theo kế hoạch doanh thu năm$\to$ Được hệ thống tìm kiếm phòng (`UC06`) truy vấn ưu tiên trước khi lấy giá gốc.                                                   |
| **Relationships & Constraints** | FK tới`hang_phong(id)` (ON DELETE CASCADE). Giá trị `price` bắt buộc $> 0$ theo `BR-BIZ-07`.                                                                              |

---

### 11. `ton_kho_phong` (Tồn kho Buồng phòng Hàng ngày)

| Attributes                      | Value                                                                                                                                                                                                                                                                                              |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Bảng hạch toán kho buồng phòng phục vụ tính toán số lượng phòng trống theo thời gian thực và thực thi cơ chế khóa giữ phòng tạm thời trong 15 phút.                                                                                                                                                |
| **Key business attributes**     | `inventory_date` (ngày theo dõi tồn kho), `total_rooms` (tổng số phòng biên chế thuộc hạng này), `booked_rooms` (số phòng đã được xác nhận thanh toán cọc `CONFIRMED`), `held_rooms` (số phòng đang bị tạm khóa 15 phút chờ thanh toán qua Gateway), `out_of_order_rooms` (số phòng hỏng/bảo trì). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Composite Unique: `(hang_phong_id, inventory_date)`.                                                                                                                                                                                                           |
| **Status / lifecycle**          | Tự động sinh hàng ngày hoặc trước 365 ngày qua Scheduled Job. Khi khách thanh toán cọc thành công:`held_rooms` giảm 1, `booked_rooms` tăng 1. Khi timeout 15 phút: `held_rooms` giảm 1, nhả kho về trạng thái trống (`BR-BIZ-12`, `BR-BIZ-13`).                                                    |
| **Relationships & Constraints** | FK tới`hang_phong(id)` (ON DELETE CASCADE). Ràng buộc số học: $\text{Phòng khả dụng} = \text{total\_rooms} - \text{booked\_rooms} - \text{held\_rooms} - \text{out\_of\_order\_rooms} \ge 0$.                                                                                                      |

---

### 12. `dat_phong` (Đơn Đặt phòng Tổng quát - Room Booking Header)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                 |
| :------------------------------ | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu trữ thông tin giao dịch tổng thể của một hợp đồng đặt phòng nghỉ dưỡng, quản lý điều kiện thời gian lưu trú, tổng số tiền hợp đồng, tiền cọc bảo đảm và hạn giữ phòng.                                                                                                                                                                                                                                            |
| **Key business attributes**     | `booking_code` (mã đặt phòng 8-16 ký tự thân thiện gửi cho khách), `check_in_date` (ngày nhận phòng dự kiến), `check_out_date` (ngày trả phòng dự kiến), `total_nights` (số đêm lưu trú), `subtotal_amount` (tổng tiền trước thuế), `tax_amount` (tiền thuế VAT), `total_amount` (tổng chi phí hợp đồng), `deposit_amount` (tiền đặt cọc tối thiểu 50%), `hold_expires_at` (thời điểm hết hạn tạm giữ phòng 15 phút). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `booking_code` (UNIQUE).                                                                                                                                                                                                                                                                                                                                            |
| **Status / lifecycle**          | `PENDING_PAYMENT` (Chờ đặt cọc trong 15 phút) $\to$ `CONFIRMED` (Đã nhận cọc 50% qua Gateway) $\to$ `CHECKED_IN` (Đã nhận phòng thực tế) $\to$ `CHECKED_OUT` (Đã thanh toán hết và trả phòng) / `CANCELLED` (Hủy booking hoàn cọc theo `BR-BIZ-14` hoặc hủy mất cọc) / `NO_SHOW` (Khách không đến nhận phòng).                                                                                                        |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (ON DELETE RESTRICT), 1:N với `chi_tiet_dat_phong` (CASCADE), 1:1 với `so_khach` (Master Folio), 1:N với `khai_bao_luu_tru`, 1:N với `thanh_toan`.                                                                                                                                                                                                                                             |

---

### 13. `chi_tiet_dat_phong` (Chi tiết Đặt phòng & Gán số phòng Vật lý)

| Attributes                      | Value                                                                                                                                                                                                                             |
| :------------------------------ | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý chi tiết từng buồng phòng được đặt trong một đơn booking (hỗ trợ trường hợp 1 khách đặt nhiều phòng cùng lúc), đồng thời liên kết số phòng vật lý thực tế được gán tại thời điểm Check-in.                                |
| **Key business attributes**     | `room_rate_per_night` (đơn giá phòng áp dụng theo đêm), `nights_count` (số đêm), `total_room_amount` (tổng tiền phòng), `actual_check_in_at` (thời điểm nhận phòng thực tế), `actual_check_out_at` (thời điểm rời phòng thực tế). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                               |
| **Status / lifecycle**          | Giai đoạn đặt phòng:`phong_id = NULL` (chỉ chọn hạng phòng) $\to$ Giai đoạn Check-in: Bắt buộc gán `phong_id` vật lý hợp lệ theo `BR-BIZ-22`.                                                                                     |
| **Relationships & Constraints** | FK tới`dat_phong(id)` (ON DELETE CASCADE), FK tới `hang_phong(id)` (RESTRICT), FK tới `phong(id)` (RESTRICT). Là điểm liên kết quyết định để khách sử dụng dịch vụ Room Service (`don_mon.chi_tiet_dat_phong_id`).                |

---

### 14. `khai_bao_luu_tru` (Hồ sơ Khai báo Tạm trú Pháp định)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                                                         |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Lưu trữ đầy đủ 6 trường thông tin nhân thân bắt buộc của từng khách lưu trú tại thời điểm Check-in theo quy định của Luật Cư trú 2020 và Thông tư 55/2021/TT-BCA, hỗ trợ xuất báo cáo truyền dữ liệu lên cơ quan Công an trước 23h hàng ngày.                                                                                                                                                                                                                 |
| **Key business attributes**     | `full_name` (họ và tên đầy đủ), `date_of_birth` (ngày tháng năm sinh), `gender` (giới tính), `nationality` (quốc tịch), `id_type` (CCCD hoặc Passport), `id_number_encrypted` (số định danh mã hóa AES-256), `id_number_hash` (mã băm tra cứu nhanh), `permanent_address` (địa chỉ thường trú), `declared_at` (mốc thời gian khai báo tiếp nhận), `police_export_status` (trạng thái xuất báo cáo nộp Công an), `sync_reference_code` (mã biên nhận điện tử). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                                                                                                                                                                                                                           |
| **Status / lifecycle**          | `NOT_EXPORTED` (Vừa check-in xong) $\to$ `EXPORTED` (Đã xuất nộp Công an thành công trong ngày) $\to$ `ERROR` (Lỗi truyền file cần xuất lại).                                                                                                                                                                                                                                                                                                                 |
| **Relationships & Constraints** | FK tới`dat_phong(id)` (RESTRICT), FK tới `chi_tiet_dat_phong(id)` (RESTRICT). Bắt buộc lưu trữ tối thiểu $\ge 2$ năm trong hệ thống theo quy định pháp luật (`BR-LEGAL-13`).                                                                                                                                                                                                                                                                                  |

---

## PHẦN 3 — MODULE 3: ĐIỂM BÁN HÀNG ẨM THỰC (POS), BÀN ĂN & ĐƠN MÓN BẾP (KOT)

### 15. `nhom_mon_an` (Nhóm Thực đơn Ẩm thực)

| Attributes                      | Value                                                                                                                                                            |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Phân loại cơ cấu menu ẩm thực nhà hàng và Room Service theo nhóm nghiệp vụ chuyên biệt (ví dụ: Khai vị, Món chính, Món tráng miệng, Đồ uống, Rượu vang cao cấp). |
| **Key business attributes**     | `code` (mã danh mục duy nhất), `name` (tên hiển thị danh mục), `display_order` (thứ tự hiển thị trên thực đơn), `is_active` (trạng thái phục vụ).                |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `code` (UNIQUE).                                                                                                |
| **Status / lifecycle**          | Danh mục nền tảng; cho phép bật/tắt hiển thị linh hoạt theo ca làm việc của nhà hàng.                                                                            |
| **Relationships & Constraints** | 1:N với`mon_an` (ON DELETE RESTRICT - không được xóa nhóm thực đơn nếu còn món ăn trực thuộc).                                                                   |

---

### 16. `mon_an` (Món ăn & Đồ uống - Menu Item)

| Attributes                      | Value                                                                                                                                                                                                                                                   |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Đại diện cho từng sản phẩm đồ ăn, thức uống cụ thể trong menu, quản lý đơn giá bán, thời gian chế biến dự kiến và quyền phục vụ tận phòng (Room Service).                                                                                               |
| **Key business attributes**     | `code` (mã món ăn), `name` (tên món ăn), `unit_price` (đơn giá bán chuẩn VND `DECIMAL(15,2)`), `status` (trạng thái kho bếp), `is_room_service_available` (cờ cho phép gọi lên phòng), `preparation_time_minutes` (thời gian chuẩn bị dự kiến của bếp). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `code` (UNIQUE).                                                                                                                                                                                       |
| **Status / lifecycle**          | `AVAILABLE` (Đang sẵn sàng phục vụ) $\to$ `SOLD_OUT` (Hết nguyên liệu, tự động ẩn khỏi menu khách theo `BR-BIZ-30`) $\to$ `DISCONTINUED` (Ngừng phục vụ vĩnh viễn).                                                                                     |
| **Relationships & Constraints** | FK tới`nhom_mon_an(id)` (RESTRICT), 1:N với `chi_tiet_don_mon` (RESTRICT). Giá bán bắt buộc $> 0$ (`BR-BIZ-07`).                                                                                                                                        |

---

### 17. `ban_an` (Danh mục Bàn ăn Nhà hàng)

| Attributes                      | Value                                                                                                                                                                                       |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Quản lý mặt bằng vật lý các vị trí bàn ăn trong khu ẩm thực resort, hỗ trợ phân loại theo khu vực cảnh quan (Trong nhà, Ban công ngoài trời, Bờ biển, Phòng VIP).                           |
| **Key business attributes**     | `table_number` (số hiệu bàn ăn thực tế), `seating_capacity` (số ghế ngồi tối đa), `location_zone` (khu vực không gian bàn ăn), `status` (trạng thái bàn), `is_active` (trạng thái sử dụng). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `table_number` (UNIQUE).                                                                                                                   |
| **Status / lifecycle**          | `AVAILABLE` (Bàn trống) $\to$ `RESERVED` (Đã có khách đặt trước qua app) $\to$ `OCCUPIED` (Khách đang ngồi ăn thực tế) $\to$ `OUT_OF_SERVICE` (Bảo trì, dọn dẹp).                           |
| **Relationships & Constraints** | 1:N với`dat_ban` (RESTRICT), 1:N với `don_mon` (RESTRICT khi ăn tại chỗ).                                                                                                                   |

---

### 18. `dat_ban` (Đơn Đặt bàn Nhà hàng Trực tuyến)

| Attributes                      | Value                                                                                                                                                                                              |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý việc đặt trước bàn ăn của khách hàng, tích hợp cơ chế chống đặt trùng lặp (Strict Concurrency Lock theo`BR-BIZ-26`) cho cùng một bàn trong cùng một khung thời gian.                       |
| **Key business attributes**     | `reservation_code` (mã đặt bàn điện tử), `reservation_time` (thời điểm hẹn đến ăn), `party_size` (số lượng người đi cùng), `special_requests` (yêu cầu trang trí, chế độ ăn kiêng, bàn view biển). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `reservation_code` (UNIQUE).                                                                                                                     |
| **Status / lifecycle**          | `PENDING` $\to$ `CONFIRMED` $\to$ `SEATED` (Khách đến ngồi bàn) $\to$ `COMPLETED` (Ăn xong) / `CANCELLED` (Khách báo hủy trước 1 giờ) / `NO_SHOW` (Quá 30 phút không đến).                         |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (RESTRICT), FK tới `ban_an(id)` (RESTRICT). Đặt bàn trước tối thiểu 2 giờ theo `BR-BIZ-26`.                                                                                 |

---

### 19. `don_mon` (Đơn Gọi món F&B - KOT Header)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                            |
| :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Thực thể quản lý một order ăn uống hoàn chỉnh: phân luồng ăn tại bàn (Dine-in), gọi mang về (Takeaway) hoặc gọi lên phòng (Room Service), đóng vai trò phiếu giao dịch gốc để hạch toán vào hóa đơn hoặc ghi nợ vào phòng lưu trú.                                                                                                               |
| **Key business attributes**     | `order_code` (mã đơn món duy nhất), `order_type` (loại đơn phục vụ), `delivery_room_number` (số phòng nhận đồ ăn nếu là Room Service), `subtotal_amount` (tiền món trước thuế), `service_charge_amount` (phí phục vụ 5% hoặc phụ thu 15% ban đêm theo `BR-BIZ-24`), `tax_amount` (thuế VAT 8%), `total_amount` (tổng tiền thanh toán của order). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `order_code` (UNIQUE).                                                                                                                                                                                                                                                                         |
| **Status / lifecycle**          | `PENDING` (Chờ bếp tiếp nhận) $\to$ `CONFIRMED` $\to$ `PREPARING` (Bếp đang nấu - Khóa hủy món theo `BR-BIZ-28`) $\to$ `READY` (Món đã nấu xong) $\to$ `DELIVERED` (Đã giao tận phòng/bàn) $\to$ `BILLED` (Đã thanh toán hoặc ghi nợ Folio thành công) / `CANCELLED` (Hủy order).                                                                |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (RESTRICT), FK tới `ban_an(id)` (NULL nếu Room Service), FK tới `chi_tiet_dat_phong(id)` (bắt buộc có giá trị khi chọn Charge to Room theo `BR-BIZ-23` và `BR-BIZ-27`).                                                                                                                                                   |

---

### 20. `chi_tiet_don_mon` (Chi tiết Món trong Order - KOT Line Item)

| Attributes                      | Value                                                                                                                                                                                                                                |
| :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý từng món ăn cụ thể trong đơn gọi món, đồng bộ trạng thái chế biến điện tử trên màn hình hiển thị nhà bếp (Kitchen Display System - KDS) qua giao thức thời gian thực WebSocket.                                              |
| **Key business attributes**     | `quantity` (số lượng đĩa/phần ăn $\ge 1$), `unit_price` (đơn giá tại thời điểm gọi món), `subtotal_amount` (thành tiền), `note` (yêu cầu chế biến riêng: không cay, ít đường...), `kot_status` (trạng thái phiếu chế biến từng món). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                  |
| **Status / lifecycle**          | `WAITING` (Chờ bếp nhận) $\to$ `COOKING` (Đầu bếp đang nấu) $\to$ `READY` (Nấu xong báo phục vụ) $\to$ `SERVED` (Đã phục vụ khách) / `CANCELLED` (Hủy món trước khi nấu).                                                            |
| **Relationships & Constraints** | FK tới`don_mon(id)` (ON DELETE CASCADE), FK tới `mon_an(id)` (ON DELETE RESTRICT). Tuân thủ quy tắc `BR-BIZ-28`: Một KOT bắt buộc phải có ít nhất $\ge 1$ item.                                                                      |

---

### 21. `lich_su_trang_thai_don` (Nhật ký Chuyển trạng thái Đơn món)

| Attributes                      | Value                                                                                                                                                                                    |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu vết lịch sử chuyển dịch trạng thái của đơn gọi món nhằm giám sát chất lượng dịch vụ (SLA thời gian nấu và giao đồ ăn) và phục vụ điều tra sai sót.                                   |
| **Key business attributes**     | `from_status` (trạng thái trước), `to_status` (trạng thái mới), `changed_by` (ID nhân viên thao tác), `changed_at` (thời điểm ghi nhận), `reason` (lý do chuyển đổi hoặc lý do hủy món). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                      |
| **Status / lifecycle**          | Bất biến (Append-Only audit log).                                                                                                                                                        |
| **Relationships & Constraints** | FK tới`don_mon(id)` (ON DELETE CASCADE). Ghi nhận chính xác mốc thời gian theo `BR-BIZ-29`.                                                                                              |

---

## PHẦN 4 — MODULE 4: TOUR DU LỊCH, LỊCH KHỞI HÀNH, ĐẶT TOUR & ĐÁNH GIÁ 5 SAO

### 22. `tour` (Danh mục Chương trình Tour Du Lịch)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                             |
| :------------------------------ | :---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Đại diện cho các gói tour trải nghiệm danh lam thắng cảnh, văn hóa, lữ hành địa phương do resort tổ chức, cấu hình điều kiện an toàn và chính sách bảo hiểm bắt buộc theo Luật Du lịch 2017.                                                                                                                                                                                                                                                                                                                                                                      |
| **Key business attributes**     | `code` (mã chương trình tour duy nhất), `title` (tiêu đề tour), `slug` (đường dẫn URL SEO), `duration_days` / `duration_hours` (thời lượng chuyến đi), `base_price_adult` / `base_price_child` (giá vé người lớn / trẻ em `DECIMAL(15,2)`), `max_participants` (sức chứa tối đa đoàn tour), `min_participants` (số lượng khách tối thiểu để chạy tour), `safety_warning` (cảnh báo rủi ro an toàn bắt buộc), `insurance_policy_info` (hợp đồng bảo hiểm du lịch bắt buộc theo `BR-LEGAL-16`), `refund_policy_info` (chính sách hoàn hủy tour theo `BR-LEGAL-18`). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `code` (UNIQUE).                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
| **Status / lifecycle**          | `DRAFT` (Đang soạn thảo) $\to$ `ACTIVE` (Mở bán công khai) $\to$ `SUSPENDED` (Tạm dừng do thời tiết xấu theo `BR-TECH-06`) $\to$ `ARCHIVED` (Lưu trữ).                                                                                                                                                                                                                                                                                                                                                                                                            |
| **Relationships & Constraints** | 1:N với`anh_tour` (CASCADE), 1:N với `lich_khoi_hanh_tour` (RESTRICT). Tuân thủ quy định tối đa 25-40 khách/HDV theo `BR-LEGAL-19`.                                                                                                                                                                                                                                                                                                                                                                                                                               |

---

### 23. `anh_tour` (Bộ sưu tập Hình ảnh Khám phá Tour)

| Attributes                      | Value                                                                                                                                           |
| :------------------------------ | :---------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu trữ hình ảnh phong cảnh, lộ trình thực tế của các tour du lịch phục vụ trình chiếu trực quan cho khách hàng trước khi ra quyết định đặt vé. |
| **Key business attributes**     | `image_url` (đường dẫn ảnh CDN), `is_cover` (cờ ảnh bìa đại diện), `display_order` (thứ tự hiển thị), `caption` (mô tả điểm đến tham quan).     |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                             |
| **Status / lifecycle**          | Quản lý theo vòng đời của bản ghi Tour cha.                                                                                                     |
| **Relationships & Constraints** | FK tới`tour(id)` (ON DELETE CASCADE). Bắt buộc tối thiểu $\ge 1$ ảnh trước khi publish (`BR-BIZ-08`).                                           |

---

### 24. `lich_khoi_hanh_tour` (Lịch Khởi hành & Điều phối Sĩ số Tour)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                            |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý các chuyến đi khởi hành cụ thể theo ngày giờ thực tế, điều phối số chỗ trống (available slots) và chỉ định Hướng dẫn viên có thẻ hành nghề phụ trách đoàn.                                                                                                                                               |
| **Key business attributes**     | `departure_code` (mã chuyến đi duy nhất), `departure_time` (giờ xuất phát), `return_time` (giờ kết thúc dự kiến), `available_slots` (số chỗ còn nhận khách), `booked_slots` (số vé đã xuất), `status` (trạng thái chuyến đi), `cancellation_reason` (lý do hủy nếu không đủ khách tối thiểu hoặc thời tiết xấu). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Natural Key: `departure_code` (UNIQUE).                                                                                                                                                                                                                                      |
| **Status / lifecycle**          | `OPEN` (Đang mở bán vé) $\to$ `GUARANTEED` (Đủ số khách tối thiểu $Min \ge 5$, chắc chắn khởi hành) $\to$ `COMPLETED` (Tour đã hoàn thành) / `CANCELLED` (Hủy tour do thời tiết hoặc không đủ khách). Khóa danh sách (Manifest) trước giờ đi 2 giờ theo `BR-BIZ-34`.                                             |
| **Relationships & Constraints** | FK tới`tour(id)` (RESTRICT), FK tới `nguoi_dung(tour_guide_id)` (RESTRICT - HDV bắt buộc có chứng chỉ nghề nghiệp theo `BR-LEGAL-17`). Khóa số chỗ đồng thời chống over-booking (`BR-BIZ-31`).                                                                                                                   |

---

### 25. `dat_tour` (Đơn Đặt Tour & Vé Du Lịch Điện Tử)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                    |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Đại diện cho giao dịch mua vé tour của khách hàng, tích hợp vé điện tử chứa mã QR Code, danh sách hành khách đoàn để xuất bảo hiểm du lịch và là căn cứ để Tour Guide điểm danh lên xe/tàu.                                                                                                                                                                                                              |
| **Key business attributes**     | `booking_code` (mã giao dịch đặt tour), `adult_tickets` / `child_tickets` / `total_tickets` (số lượng vé), `total_amount` (tổng tiền thanh toán 100% giá trị theo `BR-BIZ-33`), `qr_ticket_code` (chuỗi mã hóa vé điện tử QR Code), `insurance_declared` (cờ xác nhận đã khai báo thông tin mua bảo hiểm lữ hành), `passenger_manifest_json` (danh sách JSON Họ tên, ngày sinh của từng người tham gia). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `booking_code` (UNIQUE); Ticket Key: `qr_ticket_code` (UNIQUE).                                                                                                                                                                                                                                                                                        |
| **Status / lifecycle**          | `PENDING_PAYMENT` $\to$ `CONFIRMED` (Đã thanh toán đủ 100%, sinh QR Code) $\to$ `CHECKED_IN` (HDV đã quét mã QR điểm danh khách lên xe) $\to$ `COMPLETED` (Chuyến đi kết thúc tốt đẹp) / `CANCELLED` / `REFUNDED` (Hoàn tiền theo chính sách).                                                                                                                                                           |
| **Relationships & Constraints** | FK tới`lich_khoi_hanh_tour(id)` (RESTRICT), FK tới `nguoi_dung(id)` (RESTRICT).                                                                                                                                                                                                                                                                                                                          |

---

### 26. `danh_gia` (Đánh giá & Chấm điểm Trải nghiệm 5 Sao)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                  |
| :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Thu thập đánh giá, nhận xét và chấm điểm của khách hàng sau khi đã trải nghiệm thực tế dịch vụ phòng nghỉ hoặc tour du lịch; hỗ trợ quy trình kiểm duyệt chất lượng nội dung trước khi xuất bản công khai.                                                                                                                                             |
| **Key business attributes**     | `review_target_type` (đối tượng đánh giá: Nghỉ dưỡng resort, Tour trải nghiệm, Nhà hàng), `target_id` (mã tham chiếu đơn đặt phòng hoặc đặt tour), `rating` (điểm chấm từ 1 đến 5 sao), `title` (tiêu đề bài review), `comment` (nội dung cảm nhận), `images_json` (danh sách URL ảnh chụp thực tế), `moderation_note` (ghi chú kiểm duyệt của Admin). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                                                                                                                    |
| **Status / lifecycle**          | `PENDING_MODERATION` (Vừa gửi, chờ duyệt chống spam/từ ngữ thô tục theo `BR-BIZ-37`) $\to$ `APPROVED` (Hiển thị công khai) $\to$ `REJECTED` (Ẩn nội dung vi phạm tiêu chuẩn cộng đồng).                                                                                                                                                                |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (RESTRICT). Tuân thủ quy tắc `BR-BIZ-35`: Chỉ được đánh giá sau khi đã Check-out phòng hoặc hoàn thành tour (`COMPLETED`), thời hạn tối đa trong vòng 30 ngày (`BR-BIZ-38`).                                                                                                                                                    |

---

## PHẦN 5 — MODULE 5: HỒ SƠ TÀI KHOẢN PHÒNG (MASTER FOLIO), HÓA ĐƠN HỢP NHẤT, THANH TOÁN & NIGHT AUDIT

### 27. `ngay_lam_viec` (Ngày Làm việc Kế toán - Night Audit)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                    |
| :------------------------------ | :----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý chu kỳ kế toán hàng ngày (Business Date) của resort theo tiêu chuẩn kiểm toán đêm (Night Audit), chốt doanh thu và phục vụ việc phân loại doanh thu độc lập theo chuẩn quốc tế**USALI** (Rooms, F&B, Tour, Khác).                                                                                                                                                                                                |
| **Key business attributes**     | `business_date` (ngày làm việc kế toán duy nhất), `status` (trạng thái ca ngày), `opened_at` / `closed_at` (thời điểm mở/đóng ca), `total_room_revenue` (doanh thu tiền phòng thuần), `total_fnb_revenue` (doanh thu ẩm thực nhà hàng & room service), `total_tour_revenue` (doanh thu dịch vụ tour), `total_tax_amount` (thuế VAT đã hạch toán), `total_collected_amount` (tổng tiền mặt/thẻ/chuyển khoản đã thực thu). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `business_date` (UNIQUE).                                                                                                                                                                                                                                                                                                                                              |
| **Status / lifecycle**          | `OPEN` (Đang trong ngày giao dịch) $\to$ `CLOSING` (Đang chạy batch job khóa sổ lúc 23:59:59) $\to$ `CLOSED` (Đã khóa sổ bất biến, roll-over sang ngày mới theo `BR-BIZ-46`).                                                                                                                                                                                                                                            |
| **Relationships & Constraints** | 1:N với`giao_dich_so_khach` (RESTRICT). Dữ liệu sau khi `CLOSED` trở thành căn cứ bất biến cho các báo cáo tài chính quản trị (`UC22`, `UC23`, `UC24`).                                                                                                                                                                                                                                                                  |

---

### 28. `so_khach` (Sổ Chi tiêu Phòng - Master Folio)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                            |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Là "trái tim hạch toán tài chính" của khách lưu trú trong toàn bộ kỳ nghỉ. Quản lý một tài khoản nợ duy nhất gắn với phòng, tiếp nhận các khoản tiền cọc (Credit) và mọi chi tiêu phát sinh (Debit: Ăn uống, giặt ủi, tour, minibar), đồng thời kiểm soát Hạn mức nợ phòng (Credit Limit$\le 5,000,000$ VND).                                                                    |
| **Key business attributes**     | `folio_number` (mã số hồ sơ thanh toán duy nhất), `total_debits` (tổng số tiền dịch vụ khách đã sử dụng), `total_credits` (tổng tiền cọc và thanh toán tạm ứng của khách), `balance_amount` (số dư nợ hiện tại: $\text{Balance} = \text{total\_debits} - \text{total\_credits}$), `credit_limit` (hạn mức tín dụng cho phép nợ tối đa, mặc định 5,000,000 VNĐ theo `BR-BIZ-27`). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `folio_number` (UNIQUE).                                                                                                                                                                                                                                                                                                       |
| **Status / lifecycle**          | `ACTIVE` (Khởi tạo khi Check-in, cho phép ghi nợ) $\to$ `SETTLING` (Đang đối soát trả phòng tại quầy) $\to$ `CLOSED` (Số dư đã cân bằng về $0.00$ VNĐ và đóng sổ) / `SUSPENDED` (Tạm khóa nợ do vượt credit limit). Chốt chặn sống còn `BR-BIZ-19`: Cấm Check-out nếu `balance_amount != 0.00`.                                                                                  |
| **Relationships & Constraints** | FK tới`dat_phong(id)` (RESTRICT - bảo toàn hồ sơ kế toán 5 năm), FK tới `nguoi_dung(id)` (RESTRICT), 1:N với `giao_dich_so_khach`, 1:N với `hoa_don`, 1:N với `thanh_toan`.                                                                                                                                                                                                      |

---

### 29. `giao_dich_so_khach` (Giao dịch Chi tiêu & Cấn trừ Folio)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                     |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Bảng ghi sổ cái chi tiết (Ledger Line Items) của Master Folio; ghi nhận mọi phát sinh tăng nợ (Debit: Tiền phòng từng đêm, hóa đơn ăn uống KOT, dịch vụ giặt ủi, tour nợ phòng) hoặc giảm nợ (Credit: Tiền cọc 50%, thanh toán quẹt thẻ, hoàn cọc).                                                                                                                                                                       |
| **Key business attributes**     | `transaction_type` (loại nghiệp vụ phát sinh), `reference_type` (loại chứng từ gốc tham chiếu: Đơn booking, Đêm phòng Night audit, Đơn F&B order, Tour), `reference_id` (UUID của chứng từ gốc liên kết), `amount` (số tiền giao dịch `DECIMAL(15,2)`), `is_debit` (1 = Tăng nợ khách, 0 = Giảm nợ khách/Thanh toán), `description` (nội dung diễn giải chi tiết dòng hóa đơn), `posted_at` (thời điểm hạch toán vào sổ). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                                                                                                                                                                                       |
| **Status / lifecycle**          | Bất biến (Append-Only ledger). Tuyệt đối không xóa/sửa; mọi điều chỉnh phải dùng dòng giao dịch đối ứng mang giá trị âm hoặc giao dịch`REFUND`/`ADJUSTMENT`.                                                                                                                                                                                                                                                              |
| **Relationships & Constraints** | FK tới`so_khach(id)` (RESTRICT), FK tới `ngay_lam_viec(id)` (RESTRICT để đối soát theo ngày kế toán). Đáp ứng quy tắc `BR-DATA-06` (mọi dòng Folio đều có chứng từ gốc hợp lệ, cấm orphan record).                                                                                                                                                                                                                        |

---

### 30. `hoa_don` (Hóa đơn Hợp nhất - Consolidated Invoice)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                   |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| **Purpose**                     | Đại diện cho văn bản Hóa đơn tài chính tổng hợp được xuất tại thời điểm Check-out trả phòng (`UC20`), gộp toàn bộ 100% các dòng chi tiêu từ Master Folio (`BR-BIZ-39`), tự động cấn trừ tiền cọc (`BR-BIZ-41`), tính thuế GTGT và đồng bộ với cổng Hóa đơn điện tử có mã của cơ quan Thuế.                                                                                                                                                                                                                                                              |
| **Key business attributes**     | `invoice_number` (mã số hóa đơn tài chính chuẩn), `invoice_date` (ngày xuất hóa đơn), `total_before_tax` (tổng tiền dịch vụ chưa thuế), `service_charge_rate` / `service_charge_amount` (tỷ lệ 5% và số tiền phí phục vụ), `tax_rate` / `tax_amount` (thuế suất 8% và tiền thuế GTGT theo `BR-BIZ-40`), `deposit_deducted` (số tiền cọc được khấu trừ tự động), `final_amount` (số tiền thực tế thu thêm hoặc hoàn trả cho khách), `einvoice_lookup_code` (mã số tra cứu hóa đơn điện tử CQT cấp), `einvoice_sync_status` (trạng thái đồng bộ hóa đơn). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Legal Key: `invoice_number` (UNIQUE).                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| **Status / lifecycle**          | `DRAFT` (Lễ tân đang xem xét đối soát tại quầy) $\to$ `ISSUED` (Đã xuất hóa đơn chính thức) $\to$ `PAID` (Khách đã thanh toán đủ tiền) $\to$ **IMMUTABLE (Bất biến hoàn toàn theo `BR-BIZ-42`)** / `CANCELLED` (Hủy hóa đơn sai sót qua biên bản điều chỉnh).                                                                                                                                                                                                                                                                                           |
| **Relationships & Constraints** | FK tới`so_khach(id)` (RESTRICT), FK tới `dat_phong(id)` (RESTRICT), FK tới `nguoi_dung(id)` (RESTRICT). Tuân thủ Luật Kế toán 2015: Lưu trữ tối thiểu $\ge 5$ năm (`BR-LEGAL-08`).                                                                                                                                                                                                                                                                                                                                                                      |

---

### 31. `chi_tiet_hoa_don` (Chi tiết Dòng Hóa đơn Hợp nhất)

| Attributes                      | Value                                                                                                                                                                                                                                                    |
| :------------------------------ | :------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Chứa danh sách các dòng dịch vụ chi tiết xuất hiện trên bản in hóa đơn VAT (tách riêng nhóm Tiền phòng, Nhóm Ẩm thực nhà hàng, Nhóm Tour lữ hành và Các dịch vụ tiện ích khác).                                                                          |
| **Key business attributes**     | `service_category` (nhóm doanh thu theo chuẩn USALI: `ROOM`, `FNB`, `TOUR`, `OTHER`), `description` (tên dịch vụ chi tiết), `quantity` (số lượng/số đêm), `unit_price` (đơn giá), `amount` (thành tiền), `tax_rate` / `tax_amount` (thuế GTGT của dòng). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                      |
| **Status / lifecycle**          | Gắn liền với vòng đời của Hóa đơn cha.                                                                                                                                                                                                                   |
| **Relationships & Constraints** | FK tới`hoa_don(id)` (ON DELETE CASCADE). Mọi con số lưu kiểu `DECIMAL(15,2)` theo `BR-DATA-02`.                                                                                                                                                          |

---

### 32. `thanh_toan` (Giao dịch Thanh toán Tài chính - Payment Transaction)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                |
| :------------------------------ | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Lưu trữ toàn bộ các giao dịch dòng tiền thực tế chạy qua hệ thống: tiền cọc online qua Payment Gateway, thanh toán quyết toán Folio tại quầy lễ tân, mua tour trực tuyến, hoặc ăn uống thanh toán ngay; quản lý mã`Idempotency-Key` chống trừ tiền 2 lần.                                                                                                                                                                                                                                                                                                                                            |
| **Key business attributes**     | `payment_code` (mã giao dịch thu chi duy nhất), `payment_type` (loại thanh toán: Đặt cọc 50%, Quyết toán Folio trả phòng, Mua tour trực tiếp, Ăn uống trực tiếp), `payment_method` (phương thức: Tiền mặt, Thẻ ngân hàng POS, Thẻ nội địa ATM, Chuyển khoản QR, Ví điện tử), `gateway_provider` (đơn vị cung cấp cổng: VNPay, Stripe, ZaloPay...), `transaction_reference` (mã tham chiếu giao dịch từ phía ngân hàng/cổng), `idempotency_key` (khóa chống trùng lặp request theo `BR-TECH-02`), `amount` (số tiền giao dịch `DECIMAL(15,2)`), `payment_timestamp` (thời điểm thanh toán chính xác). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)); Business Key: `payment_code` (UNIQUE); Anti-Duplicate Key: `idempotency_key` (UNIQUE).                                                                                                                                                                                                                                                                                                                                                                                                                                                                           |
| **Status / lifecycle**          | `PENDING` (Đang chờ xử lý từ cổng) $\to$ `SUCCESS` (Giao dịch thành công, xác thực chữ ký HMAC-SHA256 theo `BR-TECH-03`) $\to$ `FAILED` (Thất bại/Hết hạn timeout 30s theo `BR-TECH-05`) / `REFUNDED` (Hoàn tiền cho khách theo chính sách hủy phòng/tour).                                                                                                                                                                                                                                                                                                                                          |
| **Relationships & Constraints** | FK tới`so_khach(id)` (NULL nếu thanh toán trực tiếp không qua Folio), FK tới `hoa_don(id)`, FK tới `dat_phong(id)`, FK tới `dat_tour(id)`.                                                                                                                                                                                                                                                                                                                                                                                                                                                           |

---

### 33. `nhat_ky_thong_bao` (Nhật ký Thông báo Giao dịch - Email/SMS Log)

| Attributes                      | Value                                                                                                                                                                                                                                                                                                                                                                       |
| :------------------------------ | :-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Purpose**                     | Quản lý việc gửi và lưu vết trạng thái chuyển phát các thông điệp giao tiếp tự động với khách hàng (Email xác nhận đặt phòng kèm chính sách cọc, Email gửi vé tour có mã QR, SMS OTP xác thực tài khoản).                                                                                                                                                                   |
| **Key business attributes**     | `channel` (kênh liên lạc: `EMAIL`, `SMS`, `IN_APP`), `template_code` (mã mẫu thông báo), `recipient` (địa chỉ email hoặc số điện thoại người nhận), `title` (tiêu đề thư/tin nhắn), `content` (nội dung chi tiết), `status` (trạng thái gửi), `sent_at` (thời điểm gửi thành công), `failure_reason` (nguyên nhân lỗi nếu thất bại), `retry_count` (số lần đã thử gửi lại). |
| **Business identity**           | Surrogate Key:`id` (UUID CHAR(36)).                                                                                                                                                                                                                                                                                                                                         |
| **Status / lifecycle**          | `PENDING` $\to$ `SENT` (Đã chuyển phát thành công) / `FAILED` (Gửi thất bại sau 3 lần retry).                                                                                                                                                                                                                                                                               |
| **Relationships & Constraints** | FK tới`nguoi_dung(id)` (RESTRICT).                                                                                                                                                                                                                                                                                                                                          |
