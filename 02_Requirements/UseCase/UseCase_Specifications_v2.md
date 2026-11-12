# USE CASE SPECIFICATION — PHUCNGUYEN RESORT & TOUR HUB

**Dự án:** SWP391-HOS-02 — PhucNguyen Resort & Tour Hub  
**Phương pháp:** Use Case Modeling theo chuẩn UML 2.5.1 (Fully-Dressed Format)  
**Tác giả:** Senior Business Analyst & Solution Architect  
**Ngày cập nhật:** 11/11/2026  
**Version:** 3.0 (Đồng bộ với mã nguồn thực tế: bổ sung chức năng đã code, thay UC22–UC24 bằng chức năng thật, gộp role MANAGER vào actor Admin, chuẩn hóa External Systems: SePay VietQR / Gmail SMTP / OpenWeather. Bản 2.2 được giữ tại `UseCase_Specifications.md`)

> **Quy ước đọc tài liệu:**
> - **Actor (Tác nhân):** Thực thể nằm ngoài hệ thống tương tác với UC. Áp dụng chuẩn kế thừa UML: `Customer <|- Guest`.
> - **Precondition:** Điều kiện phải đúng TRƯỚC khi UC bắt đầu
> - **Postcondition:** Trạng thái hệ thống SAU KHI UC hoàn thành thành công
> - **Main Flow:** Luồng thực thi chính (Happy Path)
> - **Alternative Flow (AF):** Luồng thay thế hợp lệ
> - **Exception Flow (EF):** Luồng lỗi / ngoại lệ cần xử lý

---

## 0. HỆ THỐNG TÁC NHÂN (ACTOR MODELING & HIERARCHY — UML 2.5.1)

| Nhóm Tác nhân | Tác nhân (Actor) | Vai trò & Trách nhiệm nghiệp vụ chính | Mô hình hóa UML |
| :--- | :--- | :--- | :--- |
| **Human Actors** | **Guest** (Khách vãng lai) | Khách truy cập ẩn danh (chưa đăng nhập): Tìm kiếm phòng trống, xem danh mục tour/menu, xem thời tiết, xem đánh giá tour công khai, đăng ký tài khoản, **đặt phòng / đặt tour / đặt bàn và thanh toán 100% qua SePay không cần tài khoản (PAY-08)**, tra cứu đơn bằng mã booking + email. | Base Actor |
| | **Customer** (Khách thành viên, role `GUEST`) | Khách đã đăng ký & đăng nhập. Ngoài quyền của Guest: quản lý hồ sơ, consent & giấy tờ tùy thân, xem lịch sử đặt chỗ (phòng/tour/bàn), sửa booking khi còn PENDING, tự check-out, gọi món (room service / dine-in), đặt tour gắn với kỳ lưu trú, viết/sửa/xóa đánh giá tour, yêu cầu xóa dữ liệu NĐ 356. | Kế thừa `Customer <\|- Guest` |
| | **Receptionist** (Lễ tân, role `RECEPTIONIST`) | Quản lý tiền sảnh: tạo walk-in booking, xác nhận/sửa booking, Check-In (kiểm tra CCCD, gán phòng vật lý, mở Folio), đổi phòng, đánh dấu no-show, cập nhật trạng thái phòng, Khai báo lưu trú (CRUD, xuất file, đánh dấu đã báo CA), Check-Out & settle Folio (hóa đơn tổng hợp), thu tiền tại quầy, xem hồ sơ/giấy tờ khách, theo dõi hàng chờ xóa dữ liệu cá nhân. | Front-Desk Staff |
| | **F&B Staff** (Nhân viên F&B/Bếp, role `FNB_STAFF`) | Vận hành nhà hàng/bếp: màn hình bếp real-time (SSE), duyệt/từ chối món (kèm lý do), cập nhật trạng thái KOT, xem khách đang lưu trú (room service), quản lý đặt bàn (trạng thái, gán/đổi bàn, no-show), xem & thu tiền hóa đơn bàn (tiền mặt/thẻ/chuyển khoản SePay), ghi nợ đơn món/hóa đơn bàn vào Folio phòng, post charge vào Folio. | Service Staff |
| | **Tour Guide** (Hướng dẫn viên, role `TOUR_GUIDE`) | Quản lý tour thực địa: xem lịch khởi hành được phân công, xem manifest, điểm danh Có mặt / Vắng mặt kèm ghi chú, đóng danh sách điểm danh (chuyến → DEPARTED), xác nhận hoàn tất tour (mở quyền đánh giá), cập nhật thông tin booking của khách. | Service Staff |
| | **Admin** (Quản trị, role `ADMIN` và `MANAGER`) | Quản trị toàn diện: tài khoản nhân viên & vai trò, Master Data (hạng phòng + ảnh, phòng, món & nhóm món, bàn ăn, tour & lịch khởi hành, phân công HDV), kiểm duyệt đánh giá tour, cập nhật trạng thái booking tour, xem dashboard tổng quan. **Chỉ role ADMIN:** duyệt/từ chối yêu cầu xóa dữ liệu (72h NĐ 356), xóa ngay trong hàng chờ, xem giấy tờ tùy thân khách. Role `MANAGER` có mọi quyền còn lại. | System Manager |
| **External Systems** | **Payment Gateway API (SePay VietQR)** | Thanh toán trước 100% cho đặt phòng / đặt tour / đặt bàn và chuyển khoản hóa đơn F&B; hệ thống tạo mã QR, SePay gọi Webhook (xác thực API key) trả kết quả giao dịch. Thanh toán quá hạn giữ chỗ bị Scheduler tự hủy. | Secondary System |
| | **Email Service API (Gmail SMTP)** | Gửi email xác thực tài khoản, đặt lại mật khẩu, xác nhận booking phòng / bàn / tour sau khi thanh toán thành công. (Không có SMS.) | Secondary System |
| | **Weather API (OpenWeather)** | Cung cấp thời tiết hiện tại tại Đà Nẵng cho widget trang chủ & trang tour (có cache). (Không có Google Maps.) | Secondary System |
| **System Actor** | **Scheduler** (tác vụ định kỳ) | Tự hủy thanh toán/booking quá hạn giữ chỗ (mỗi 60s), tự đóng danh sách điểm danh quá hạn, tự chuyển chuyến sang DEPARTED, purge dữ liệu cá nhân sau lưu trú, xóa ảnh CCCD & khai báo lưu trú sau 30 ngày. | Time-triggered |

---

# MODULE 1 — AUTH, PROFILES & MASTER DATA

---

## UC01: Đăng ký tài khoản & Đăng nhập bảo mật

| Thuộc tính | Nội dung |
| :--- | :--- |
| **Use Case ID** | UC01 |
| **Use Case Name** | Đăng ký tài khoản & Đăng nhập bảo mật |
| **Actor(s)** | Guest (Primary - Đăng ký), Customer / Staff / Admin (Primary - Đăng nhập), Email Service API (Secondary) |
| **Module** | Module 1 — Auth, Profiles & Master Data |
| **Priority** | 🔴 Critical |
| **Precondition** | Người dùng chưa có tài khoản (Đăng ký) hoặc đã có tài khoản (Đăng nhập) |
| **Postcondition (Success)** | Người dùng có Session Token / JWT hợp lệ, truy cập được hệ thống đúng Role |
| **Postcondition (Failure)** | Hệ thống hiển thị lỗi; không cấp token |

### Main Flow — Đăng ký (Registration):

1. Guest truy cập trang `/register`.
2. Guest nhập: Họ tên, Email, Mật khẩu, Số điện thoại, Quốc tịch.
3. Hệ thống xác thực định dạng dữ liệu (validation).
4. Hệ thống kiểm tra Email chưa tồn tại trong DB.
5. Hệ thống tạo bản ghi User với `status = UNVERIFIED`, hash mật khẩu bằng **bcrypt**.
6. Hệ thống gọi **Email Service API (Gmail SMTP)** gửi Email kích hoạt chứa link xác thực (token TTL = 24 giờ).
7. Guest nhấn link xác thực trong Email.
8. Hệ thống cập nhật `status = VERIFIED`, hiển thị thông báo thành công.

### Main Flow — Đăng nhập (Login):

1. Guest truy cập trang `/login`.
2. Guest nhập Email và Mật khẩu.
3. Hệ thống xác thực Email tồn tại và `status = VERIFIED`.
4. Hệ thống so sánh mật khẩu với hash trong DB (bcrypt compare).
5. Hệ thống cấp JWT Access Token (TTL = 15 phút) + Refresh Token (TTL = 7 ngày).
6. Hệ thống ghi lại log đăng nhập (IP, Timestamp).
7. Guest được redirect đến trang chủ hệ thống.

### Alternative Flows:

| AF     | Điểm kích hoạt                    | Hành động                                      |
| :----- | :-------------------------------- | :--------------------------------------------- |
| AF01-A | Bước 4 (Login): Nhập sai mật khẩu | Hiển thị lỗi chung; đếm số lần sai (max 5 lần) |
| AF01-B | Đăng nhập bằng Google OAuth       | Xác thực qua Google, tạo tài khoản nếu chưa có |

### Exception Flows:

| EF     | Điều kiện                        | Xử lý                                                           |
| :----- | :------------------------------- | :-------------------------------------------------------------- |
| EF01-A | Email đã tồn tại khi đăng ký     | Hiển thị lỗi "Email đã được sử dụng"                            |
| EF01-B | Đăng nhập sai mật khẩu ≥ 5 lần   | Khóa tài khoản 15 phút, gửi Email cảnh báo                      |
| EF01-C | Email Service API không phản hồi | Retry 3 lần; log lỗi; hiển thị "Email xác nhận sẽ được gửi lại" |

### Business Rules:

- BR01-1: Mật khẩu tối thiểu 8 ký tự, chứa chữ hoa, chữ thường và số.
- BR01-2: Token JWT phải được signed bằng thuật toán RS256.
- BR01-3: Thông tin đăng nhập phải được truyền qua HTTPS (TLS 1.3).

---

## UC02: Quản lý Profile & Upload ID/Passport

| Thuộc tính                  | Nội dung                                                                     |
| :-------------------------- | :--------------------------------------------------------------------------- |
| **Use Case ID**             | UC02                                                                         |
| **Use Case Name**           | Quản lý Profile & Upload ID/Passport                                         |
| **Actor(s)**                | Customer (Primary)                                                           |
| **Module**                  | Module 1 — Auth, Profiles & Master Data                                      |
| **Priority**                | 🔴 Critical (Tuân thủ Nghị định 356/2025/NĐ-CP)                              |
| **Precondition**            | Customer đã đăng nhập thành công (UC01 hoàn thành)                           |
| **Postcondition (Success)** | Thông tin cá nhân được cập nhật; Passport/CCCD đã được mã hóa AES-256 lưu DB |

### Main Flow:

1. Guest truy cập `/profile/edit`.
2. Hệ thống hiển thị form với dữ liệu hiện tại và **Consent Banner** (Nghị định 356/2025, Điều 6).
3. Guest đọc và tích chọn **"Tôi đồng ý cho hệ thống xử lý thông tin định danh của tôi"**.
4. Guest cập nhật thông tin: Họ tên, Ngày sinh, Quốc tịch, Số CCCD/Passport.
5. Guest upload ảnh CCCD/Passport (định dạng JPG/PNG/PDF, tối đa 5MB).
6. Hệ thống xác thực file (kiểm tra MIME type, quét virus).
7. Hệ thống mã hóa số CCCD/Passport bằng **AES-256-GCM** trước khi lưu DB.
8. Hệ thống lưu ảnh CCCD/Passport dưới dạng encrypted blob vào secure storage.
9. Hệ thống ghi audit log: `[UserID, action=UPDATE_PROFILE, timestamp, ip]`.
10. Hệ thống hiển thị thông báo cập nhật thành công.

### Alternative Flows:

| AF     | Điểm kích hoạt                | Hành động                                                       |
| :----- | :---------------------------- | :-------------------------------------------------------------- |
| AF02-A | Guest không tích chọn consent | Hệ thống không cho phép lưu thông tin nhạy cảm; chỉ lưu tên/SĐT |

### Exception Flows:

| EF     | Điều kiện                 | Xử lý                                   |
| :----- | :------------------------ | :-------------------------------------- |
| EF02-A | File upload vượt quá 5MB  | Hiển thị lỗi "File quá lớn, tối đa 5MB" |
| EF02-B | File không đúng định dạng | Hiển thị lỗi định dạng; từ chối upload  |

### Business Rules:

- BR02-1: **Tuân thủ NĐ 356/2025, Điều 4 (Dữ liệu Nhạy cảm):** Số Passport, CCCD là dữ liệu nhạy cảm, phải mã hóa AES-256.
- BR02-2: **Tuân thủ NĐ 356/2025, Điều 6 (Đồng ý Tường minh):** Phải có explicit consent trước khi thu thập dữ liệu định danh.
- BR02-3: Audit trail phải được giữ ≥ 5 năm theo quy định lưu trữ.

---

## UC03: Quản lý Tài khoản & Phân quyền Staff

| Thuộc tính                  | Nội dung                                                 |
| :-------------------------- | :------------------------------------------------------- |
| **Use Case ID**             | UC03                                                     |
| **Use Case Name**           | Quản lý Tài khoản & Phân quyền Staff                     |
| **Actor(s)**                | Admin (Primary — role ADMIN / MANAGER)                         |
| **Module**                  | Module 1 — Auth, Profiles & Master Data                  |
| **Priority**                | 🔴 Critical                                              |
| **Precondition**            | Admin đã đăng nhập với Role = ADMIN                      |
| **Postcondition (Success)** | Tài khoản nhân viên được tạo/cập nhật với Role chính xác |

### Main Flow (Tạo tài khoản Staff mới):

1. Admin truy cập `/admin/staff/new`.
2. Admin nhập: Họ tên, Email, Số điện thoại, và chọn Role từ danh sách: `[RECEPTIONIST | FB_STAFF | TOUR_GUIDE | MANAGER]`.
3. Hệ thống tạo tài khoản với mật khẩu tạm thời (random 12 ký tự).
4. Hệ thống gửi Email cấp tài khoản (Email + mật khẩu tạm thời) đến nhân viên.
5. Nhân viên đăng nhập lần đầu, hệ thống bắt buộc đổi mật khẩu.
6. Admin xem danh sách nhân viên và trạng thái tài khoản trong `/admin/staff`.

### Business Rules:

- BR03-1: Một tài khoản chỉ có thể có **1 Role duy nhất** tại một thời điểm.
- BR03-2: Admin không thể tự xóa tài khoản của chính mình.
- BR03-3: Role MANAGER có quyền xem Dashboard nhưng không có quyền tạo Admin khác.

---

## UC04: Quản lý Master Data (Phòng, Menu, Tour Catalog)

| Thuộc tính                  | Nội dung                                                   |
| :-------------------------- | :--------------------------------------------------------- |
| **Use Case ID**             | UC04                                                       |
| **Use Case Name**           | Quản lý Master Data                                        |
| **Actor(s)**                | Admin (Primary — role ADMIN / MANAGER)                           |
| **Module**                  | Module 1 — Auth, Profiles & Master Data                    |
| **Priority**                | 🟠 High                                                    |
| **Precondition**            | Admin đã đăng nhập với Role = ADMIN hoặc MANAGER           |
| **Postcondition (Success)** | Danh mục phòng/menu/tour được cập nhật và có hiệu lực ngay |

### Main Flow (CRUD Room Categories):

1. Admin chọn menu "Master Data → Quản lý Phòng".
2. Admin thực hiện: Thêm / Sửa / Xóa loại phòng với thông tin: Tên loại, Mô tả, Giá/đêm, Capacity, Tiện nghi, Upload ảnh.
3. Hệ thống resize và lưu ảnh vào CDN/S3.
4. Hệ thống cập nhật catalog; thay đổi hiệu lực ngay cho giao diện Guest.

### Sub-flows (tương tự cho Menu và Tour):

- **Menu Management:** Thêm/sửa/xóa món ăn: Tên, Mô tả, Giá, Danh mục (Khai vị/Chính/Tráng miệng), Ảnh, Trạng thái `[AVAILABLE | SOLD_OUT | HIDDEN]`.
- **Tour Catalog Management:** Thêm/sửa/xóa tour: Tên tour, Mô tả, Hành trình (Itinerary), Giá/người, Số lượng tối đa, Cảnh báo An toàn (Bắt buộc theo Luật Du lịch 2017), Chính sách hoàn tiền, Ảnh.

### Business Rules:

- BR04-1: Không thể xóa loại phòng đang có booking đang hoạt động.
- BR04-2: Ảnh tour phải đi kèm **Cảnh báo an toàn bắt buộc** theo Luật Du lịch 2017 Ch.VI.
- BR04-3: Giá phòng/tour phải > 0, lưu bằng kiểu `DECIMAL(15,2)`.

---

## UC05: Thực thi "Right to Deletion" (Quyền xóa dữ liệu cá nhân)

| Thuộc tính                  | Nội dung                                                                                              |
| :-------------------------- | :---------------------------------------------------------------------------------------------------- |
| **Use Case ID**             | UC05                                                                                                  |
| **Use Case Name**           | Thực thi Right to Deletion                                                                            |
| **Actor(s)**                | Customer (Primary - Yêu cầu xóa), Admin (Secondary — chỉ role ADMIN duyệt/từ chối; Receptionist/Manager theo dõi hàng chờ), Scheduler (purge) |
| **Module**                  | Module 1 — Auth, Profiles & Master Data                                                               |
| **Priority**                | 🔴 Critical (Pháp lý: Nghị định 356/2025, Điều 5)                                                     |
| **Precondition**            | Customer đã đăng nhập; Không còn booking nào đang hoạt động (`status = CHECKED_OUT` hoặc `CANCELLED`) |
| **Postcondition (Success)** | Toàn bộ dữ liệu nhạy cảm bị xóa / anonymize; Account bị deactivate                                    |

### Main Flow:

1. Guest truy cập `/profile/privacy` và nhấn nút **"Yêu cầu Xóa Dữ liệu của tôi"**.
2. Hệ thống hiển thị dialog xác nhận: "Hành động này không thể hoàn tác. Tất cả dữ liệu cá nhân nhạy cảm sẽ bị xóa vĩnh viễn."
3. Guest nhập mật khẩu để xác nhận.
4. Hệ thống kiểm tra: Guest không có booking đang hoạt động (`CONFIRMED` hoặc `CHECKED_IN`).
5. Hệ thống tạo yêu cầu `Deletion_Request` với `status = PENDING`.
6. Admin nhận thông báo và xét duyệt yêu cầu trong 72 giờ (theo quy định).
7. Sau khi Admin duyệt, hệ thống:
   - Xóa: CCCD/Passport number, ảnh định danh, Payment card info.
   - Anonymize: Tên → "Anonymous User [ID]", Email → hashed, SĐT → `null`.
   - Xóa Refresh Token.
   - Cập nhật `account_status = DELETED`.
8. Hệ thống gửi Email xác nhận hoàn thành xóa dữ liệu đến Guest.

### Exception Flows:

| EF     | Điều kiện                          | Xử lý                                                                        |
| :----- | :--------------------------------- | :--------------------------------------------------------------------------- |
| EF05-A | Guest còn booking đang hoạt động   | Chặn yêu cầu; hiển thị "Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu" |
| EF05-B | Admin không xét duyệt trong 72 giờ | Hệ thống tự động escalate; gửi cảnh báo tuân thủ pháp lý                     |

### Business Rules:

- BR05-1: **NĐ 356/2025, Điều 5:** Hệ thống phải thực thi yêu cầu xóa trong vòng **72 giờ** kể từ khi được duyệt.
- BR05-2: Dữ liệu tài chính (hóa đơn, giao dịch) được giữ lại dưới dạng **anonymized records** để phục vụ báo cáo kế toán (theo luật kế toán 5 năm), KHÔNG xóa hoàn toàn.

---

# MODULE 2 — ROOM RESERVATION & FRONT DESK

---

## UC06: Tìm kiếm phòng trống

| Thuộc tính                  | Nội dung                                                |
| :-------------------------- | :------------------------------------------------------ |
| **Use Case ID**             | UC06                                                    |
| **Use Case Name**           | Tìm kiếm phòng trống                                    |
| **Actor(s)**                | Guest (Primary), Customer (Kế thừa)                     |
| **Module**                  | Module 2 — Room Reservation & Front Desk                |
| **Priority**                | 🟠 High                                                 |
| **Precondition**            | Khách có thể tìm kiếm không cần đăng nhập (Browse mode) |
| **Postcondition (Success)** | Hiển thị danh sách phòng còn trống theo tiêu chí lọc    |

### Main Flow:

1. Guest nhập tiêu chí tìm kiếm: Ngày nhận phòng (Check-in Date), Ngày trả phòng (Check-out Date), Số lượng khách.
2. Guest chọn thêm bộ lọc tùy chọn: Loại phòng, Khoảng giá, Tiện nghi.
3. Hệ thống thực thi truy vấn DB với **Concurrency-safe locking** để kiểm tra availability.
4. Hệ thống trả về danh sách phòng còn trống: Ảnh, Tên loại phòng, Mô tả tiện nghi, Giá/đêm, Tổng giá dự tính.
5. Guest xem chi tiết từng loại phòng (click vào thẻ phòng).

### Business Rules:

- BR06-1: Check-in date phải ≥ ngày hiện tại + 1 ngày.
- BR06-2: Check-out date phải > Check-in date.
- BR06-3: Số khách tối thiểu = 1, tối đa = capacity của loại phòng đó.

---

## UC07: Đặt phòng & Thanh toán trước 100%

| Thuộc tính                  | Nội dung                                                                                  |
| :-------------------------- | :---------------------------------------------------------------------------------------- |
| **Use Case ID**             | UC07                                                                                      |
| **Use Case Name**           | Đặt phòng & Thanh toán trước 100%                                                           |
| **Actor(s)**                | Guest / Customer (Primary — không bắt buộc đăng nhập), Payment Gateway SePay (Secondary), Email Service (Secondary), Scheduler (auto-cancel) |
| **Module**                  | Module 2 — Room Reservation & Front Desk                                                  |
| **Priority**                | 🔴 Critical                                                                               |
| **«include»**               | UC01 (Xác thực), UC06 (Tìm kiếm phòng)                                                    |
| **«extend»**                | UC07-EX1 (Bỏ đơn chưa thanh toán)                                       |
| **Precondition**            | Customer đã đăng nhập; Phòng còn available trong khoảng thời gian được chọn               |
| **Postcondition (Success)** | Booking được tạo với `status = CONFIRMED`; Đã thanh toán đủ 100%; Email xác nhận được gửi |

### Main Flow:

1. Guest chọn phòng từ kết quả UC06 và nhấn **"Đặt ngay"**.
2. Hệ thống yêu cầu Guest đăng nhập nếu chưa (redirect UC01).
3. Hệ thống **giữ phòng** 8 phút bằng một lệnh UPDATE nguyên tử trên tồn kho để tránh double-booking.
4. Hệ thống hiển thị trang xác nhận đặt phòng: Thông tin phòng, Ngày check-in/out, Số đêm, Tổng tiền phải thanh toán (100% tổng giá trị, đã gồm VAT), chính sách: không hủy, không hoàn tiền sau khi thanh toán.
5. Guest xem lại và nhấn **"Xác nhận đặt phòng"**.
6. Hệ thống khởi tạo phiên thanh toán với **Payment Gateway API (SePay VietQR)** (mã thanh toán + mã QR).
7. Guest quét mã VietQR và chuyển khoản đủ 100% với nội dung là mã thanh toán.
8. Payment Gateway API trả về kết quả giao dịch (Webhook callback).
9. Hệ thống nhận webhook xác nhận `payment_status = SUCCESS`:
   - Tạo bản ghi `Booking` với `status = CONFIRMED`.
   - Lưu mã giao dịch SePay (`gateway_txn_id`), số tiền đã trả = 100% tổng tiền.
   - Tạo bản ghi `Guest_Folio` trống liên kết với Booking.
   - Giải phóng lock phòng (lock đã được confirm → phòng chuyển sang `BOOKED`).
10. Hệ thống gọi **Email/SMS API** gửi xác nhận booking kèm thông tin đặt phòng.

### Alternative Flows:

| AF     | Điểm kích hoạt                              | Hành động                           |
| :----- | :------------------------------------------ | :---------------------------------- |
| AF07-A | Guest bỏ đơn khi chưa thanh toán | «extend» → UC07-EX1: Hủy đơn, trả phòng ngay |
| AF07-B | Đơn đã thanh toán | Không hỗ trợ hủy, đổi, hoàn tiền (kể cả No-show) |

### Exception Flows:

| EF     | Điều kiện                                   | Xử lý                                                           |
| :----- | :------------------------------------------ | :-------------------------------------------------------------- |
| EF07-A | Payment Gateway trả về FAILED               | Hủy lock phòng; hiển thị lỗi thanh toán; đề xuất thử lại        |
| EF07-B | Hết 8 phút giữ chỗ mà chưa nhận đủ tiền | Hệ thống tự hủy đơn, trả phòng; khách đặt lại |
| EF07-C | Webhook không nhận được trong 5 phút        | Trigger job kiểm tra trạng thái giao dịch với Gateway API       |

### Business Rules:

- BR07-1: **Strict Concurrency:** Dùng DB transaction + SELECT FOR UPDATE để lock phòng, tránh tuyệt đối double-booking.
- BR07-2: Thanh toán trước 100% tổng giá trị booking; không nhận cọc, không thanh toán một phần (BR-BIZ-14).
- BR07-3: **Chính sách hủy:** Đơn đã thanh toán không hủy, không đổi, không hoàn tiền (kể cả No-show); chỉ đơn chưa thanh toán mới được bỏ (BR-BIZ-15, BR-BIZ-16).

---

## UC08: Xem Dashboard Đến/Đi hàng ngày

| Thuộc tính                  | Nội dung                                                                     |
| :-------------------------- | :--------------------------------------------------------------------------- |
| **Use Case ID**             | UC08                                                                         |
| **Use Case Name**           | Xem Dashboard Đến/Đi hàng ngày                                               |
| **Actor(s)**                | Receptionist (Primary)                                                       |
| **Module**                  | Module 2 — Room Reservation & Front Desk                                     |
| **Priority**                | 🟠 High                                                                      |
| **Precondition**            | Receptionist đã đăng nhập với Role = RECEPTIONIST                            |
| **Postcondition (Success)** | Dashboard hiển thị đầy đủ danh sách Arrivals, Departures, và In-House guests |

### Main Flow:

1. Receptionist truy cập `/dashboard/front-desk`.
2. Hệ thống tự động lọc và hiển thị:
   - **Expected Arrivals (Khách đến hôm nay):** Danh sách booking `status = CONFIRMED`, `check_in_date = TODAY`.
   - **Expected Departures (Khách đi hôm nay):** Danh sách booking `status = CHECKED_IN`, `check_out_date = TODAY`.
   - **In-House Guests (Đang lưu trú):** Tất cả booking `status = CHECKED_IN`.
3. Receptionist có thể click vào từng khách để xem chi tiết booking và Folio.
4. Dashboard tự động refresh mỗi 2 phút (hoặc Receptionist nhấn Refresh).

---

## UC09: Thực hiện Check-In & Check-Out

| Thuộc tính        | Nội dung                                                                  |
| :---------------- | :------------------------------------------------------------------------ |
| **Use Case ID**   | UC09                                                                      |
| **Use Case Name** | Thực hiện Check-In & Check-Out                                            |
| **Actor(s)**      | Receptionist (Primary), Customer / Guest (Secondary)                      |
| **Module**        | Module 2 — Room Reservation & Front Desk                                  |
| **Priority**      | 🔴 Critical                                                               |
| **«include»**     | UC08 (Dashboard), UC10 (Trạng thái phòng), UC20 (Check-out Master Folio)  |
| **«extend»**      | UC09-EX1 (Chặn check-out do nợ Folio), UC09-EX2 (Khai báo tạm trú Công an), UC09-EX3 (Walk-in Room Booking) |

### Main Flow — Check-In:

1. Receptionist tìm booking của khách qua mã đặt phòng hoặc tên (hoặc tạo booking walk-in tại quầy nếu là khách vãng lai «extend» UC09-EX3).
2. Hệ thống hiển thị thông tin booking: Loại phòng, Ngày check-in/out, số tiền đã thanh toán trước 100%.
3. Receptionist xác minh danh tính khách (đối chiếu CCCD/Passport).
4. Hệ thống thực thi **«include» Collect & Encrypt Stored Information**: Thu thập và mã hóa số CCCD/Passport bằng AES-256-GCM theo NĐ 356/2025 và xuất dữ liệu khai báo tạm trú Công an («extend» UC09-EX2).
5. Receptionist thực thi **«include» Assign Room & Key**: Chọn số phòng vật lý sẵn sàng (`VACANT/CLEAN`) và bàn giao khóa phòng.
6. Hệ thống thực thi **«include» Open Guest Folio**: Kích hoạt Master Folio với hạn mức tín dụng 5,000,000 VNĐ để ghi nhận các chi phí phát sinh trong kỳ lưu trú.
7. Receptionist nhấn **"Xác nhận Check-In"**.
8. Hệ thống cập nhật `Booking.status = CHECKED_IN`, lưu `physical_room_number`, `actual_checkin_time`.
9. Hệ thống cập nhật trạng thái phòng vật lý → `OCCUPIED/CLEAN`.
10. Hệ thống in (hoặc hiển thị) phiếu Check-in và mã QR tiện ích cho khách.

### Main Flow — Check-Out:

1. Receptionist tìm booking của khách khi khách đến quầy làm thủ tục trả phòng.
2. Hệ thống thực thi **«include» Check Folio Balance**: Kiểm tra số dư Master Folio. Nếu còn bất kỳ khoản F&B, minibar, hoặc Tour chưa thanh toán → kích hoạt chốt chặn «extend» UC09-EX1 (Chặn check-out nếu số dư Folio khác 0 theo quy tắc `BR-BIZ-19`).
3. Hệ thống tự động kích hoạt **«include» Generate Final Invoice (UC20)**: Gom toàn bộ dịch vụ phát sinh; tiền phòng đã trả trước 100% được ghi Có trong Folio.
4. Receptionist xác nhận Hóa đơn tổng hợp với khách.
5. Receptionist kích hoạt **UC21: Xử lý thanh toán** (tiền mặt / POS quầy / QR động).
6. Sau khi thanh toán thành công (Folio Balance = 0):
   - Đóng Master Folio (`status = CLOSED`).
   - Cập nhật `Booking.status = CHECKED_OUT`.
   - Cập nhật trạng thái phòng vật lý `Room.status = VACANT/DIRTY` sẵn sàng cho ca dọn phòng.
   - Hệ thống tự động gửi email Hóa đơn điện tử VAT có mã xác thực và trigger mời khách đánh giá dịch vụ (UC18).

### Exception Flows:

| EF     | Điều kiện                                          | Xử lý                                                     |
| :----- | :------------------------------------------------- | :-------------------------------------------------------- |
| EF09-A | Phòng vật lý đang bảo trì                          | Danh sách phòng chỉ hiển thị phòng AVAILABLE/CLEAN        |
| EF09-B | Guest có nợ F&B/Tour chưa thanh toán khi check-out | Chặn hoàn toàn; buộc phải thanh toán hoặc gộp vào Invoice |

### Business Rules:

- BR09-1: **Consolidated Billing Constraint:** Hệ thống PHẢI chặn check-out nếu `Guest_Folio` còn `unpaid_items > 0`.
- BR09-2: **Luật Cư trú 2020, Thông tư 55/2021/TT-BCA:** Check-in phải thu thập đủ: Họ tên, DOB, Số CCCD/Passport, Quốc tịch để xuất báo cáo công an.

---

## UC10: Cập nhật Trạng thái Phòng vật lý

| Thuộc tính                  | Nội dung                                                         |
| :-------------------------- | :--------------------------------------------------------------- |
| **Use Case ID**             | UC10                                                             |
| **Use Case Name**           | Cập nhật Trạng thái Phòng vật lý                                 |
| **Actor(s)**                | Receptionist (Primary), Housekeeping / F&B Staff (Secondary)     |
| **Module**                  | Module 2 — Room Reservation & Front Desk                         |
| **Priority**                | 🟡 Medium                                                        |
| **Precondition**            | Receptionist hoặc Nhân viên buồng phòng đã đăng nhập             |
| **Postcondition (Success)** | Trạng thái phòng vật lý được cập nhật đúng                       |

### Room Status State Machine:

```
VACANT/CLEAN ──(Check-In)──→ OCCUPIED/CLEAN ──(Guest Stay)──→ OCCUPIED/DIRTY
                                                                      │
VACANT/CLEAN ←──(Housekeeping Done)── VACANT/DIRTY ←──(Check-Out)────┘
                                              │
                                   MAINTENANCE ←──(Phòng hỏng/sự cố)
```

### Business Rules:

- BR10-1: Phòng chỉ có thể được chọn để Check-in khi status = `VACANT/CLEAN`.
- BR10-2: Phòng trạng thái `MAINTENANCE` không hiển thị trong danh sách đặt phòng của Guest.

---

# MODULE 3 — RESTAURANT POS & ROOM SERVICE

---

## UC11: Đặt món ăn giao về phòng (Room Service)

| Thuộc tính                  | Nội dung                                                                               |
| :-------------------------- | :------------------------------------------------------------------------------------- |
| **Use Case ID**             | UC11                                                                                   |
| **Use Case Name**           | Đặt món ăn giao về phòng (Room Service)                                                |
| **Actor(s)**                | Customer (Primary — đã đăng nhập; room service khi đang lưu trú, dine-in tại bàn), F&B Staff (xử lý)  |
| **Module**                  | Module 3 — Restaurant POS & Room Service                                               |
| **Priority**                | 🟠 High                                                                                |
| **«include»**               | UC01 (Xác thực + Kiểm tra đang checked-in)                                             |
| **«extend»**                | UC14 (Charge to Room Folio)                                                            |
| **Precondition**            | Customer đã Check-in (`Booking.status = CHECKED_IN`)                                   |
| **Postcondition (Success)** | KOT (Kitchen Order Ticket) được tạo với `status = PENDING`; Nhà bếp nhận được thông báo |

### Main Flow:

1. Guest mở ứng dụng và truy cập **"Room Service Menu"**.
2. Hệ thống xác thực: Guest đang có booking `status = CHECKED_IN` → lấy `room_number`.
3. Hệ thống hiển thị Menu theo danh mục (Khai vị / Chính / Tráng miệng / Đồ uống).
4. Guest thêm món vào giỏ hàng và ghi ghi chú đặc biệt (dị ứng thực phẩm, yêu cầu riêng).
5. Guest xem lại đơn hàng và nhấn **"Đặt món"**.
6. Hệ thống tạo bản ghi `KOT` với `status = PENDING`, liên kết `room_number`, `booking_id`, `guest_id`.
7. Hệ thống gửi thông báo real-time (WebSocket) đến màn hình Bếp/Kitchen Dashboard.
8. Hệ thống hiển thị xác nhận đặt món và thời gian dự kiến phục vụ.

### Business Rules:

- BR11-1: Room Service chỉ khả dụng 24/7 (Theo TCVN 4391:2015 tiêu chuẩn 5 sao).
- BR11-2: Hệ thống phải hiển thị các món có `status = AVAILABLE`; ẩn `SOLD_OUT`.

---

## UC12: Đặt bàn nhà hàng

| Thuộc tính                  | Nội dung                                                           |
| :-------------------------- | :----------------------------------------------------------------- |
| **Use Case ID**             | UC12                                                               |
| **Use Case Name**           | Đặt bàn nhà hàng                                                   |
| **Actor(s)**                | Guest / Customer (Primary — không bắt buộc đăng nhập), F&B Staff (Quản lý đặt bàn), Email Service (Secondary) |
| **Module**                  | Module 3 — Restaurant POS & Room Service                           |
| **Priority**                | 🟡 Medium                                                          |
| **Precondition**            | Người dùng truy cập form đặt bàn (hoặc đăng nhập nếu là Customer)  |
| **Postcondition (Success)** | Đặt bàn được xác nhận; Email/SMS xác nhận được gửi                 |

### Main Flow:

1. Guest truy cập **"Reserve a Table"**.
2. Guest chọn: Ngày, Giờ (time slot), Số lượng người.
3. Hệ thống kiểm tra bàn còn trống cho time slot đó (chống double-booking bàn).
4. Guest xác nhận đặt bàn.
5. Hệ thống tạo `Table_Reservation` với `status = CONFIRMED`.
6. Hệ thống gửi Email/SMS xác nhận.

### Business Rules:

- BR12-1: Không thể đặt bàn cho quá khứ.
- BR12-2: **Strict Concurrency:** Áp dụng Lock cho time slot khi xác nhận đặt bàn.

---

## UC13: Quản lý KOT — Kitchen Order Ticket

| Thuộc tính                  | Nội dung                                                                  |
| :-------------------------- | :------------------------------------------------------------------------ |
| **Use Case ID**             | UC13                                                                      |
| **Use Case Name**           | Quản lý KOT (Kitchen Order Ticket)                                        |
| **Actor(s)**                | F&B Staff (Primary)                                                       |
| **Module**                  | Module 3 — Restaurant POS & Room Service                                  |
| **Priority**                | 🔴 Critical                                                               |
| **«extend»**                | UC14 (Ghi nợ vào phòng - Charge to Room Folio), Từ chối đơn kèm lý do     |
| **Precondition**            | F&B Staff đã đăng nhập với Role = FB_STAFF; Có KOT với status = PENDING   |
| **Postcondition (Success)** | KOT status được cập nhật đúng theo luồng nghiệp vụ                        |

### KOT Status Flow:

```
PENDING → COOKING → DELIVERED
   │                     │
   └── CANCELLED ────────┘ (chỉ khi Guest hủy trước khi COOKING)
```

### Main Flow:

1. Staff mở Kitchen Dashboard tại `/staff/kitchen`.
2. Hệ thống hiển thị real-time danh sách KOT theo thứ tự ưu tiên thời gian.
3. Staff xác nhận bắt đầu chế biến → Nhấn **"Start Cooking"** → `KOT.status = COOKING`.
4. Sau khi chế biến xong, Staff nhấn **"Delivered"** → `KOT.status = DELIVERED`.
5. Nếu Guest yêu cầu ghi nợ vào phòng → «extend» UC14.

### Business Rules:

- BR13-1: KOT không thể chuyển ngược từ `COOKING` về `PENDING`.
- BR13-2: Thời gian chuẩn bị trung bình phải được ghi nhận để phân tích hiệu suất bếp.

---

## UC14: Ghi nợ tiền ăn vào hóa đơn phòng (Charge to Room / Folio Integration)

| Thuộc tính                  | Nội dung                                                             |
| :-------------------------- | :------------------------------------------------------------------- |
| **Use Case ID**             | UC14                                                                 |
| **Use Case Name**           | Ghi nợ tiền ăn vào hóa đơn phòng (Charge to Room)                    |
| **Actor(s)**                | F&B Staff (Primary), Customer (Trigger - yêu cầu Charge to Room)     |
| **Module**                  | Module 3 — Restaurant POS & Room Service                             |
| **Priority**                | 🔴 Critical                                                          |
| **Precondition**            | KOT `status = DELIVERED`; Customer đang có booking `CHECKED_IN`      |
| **Postcondition (Success)** | Chi phí F&B được ghi vào `Guest_Folio`, hiển thị trong Room Bill      |

### Main Flow:

1. Sau khi KOT `status = DELIVERED`, Guest yêu cầu "Charge to Room" (thay vì thanh toán ngay).
2. Staff xác nhận thao tác trên hệ thống.
3. Hệ thống tạo bản ghi trong `Guest_Folio`:
   ```
   Guest_Folio {
     folio_id: [UUID],
     booking_id: [Room Booking ID],
     item_type: "F&B",
     reference_id: [KOT ID],
     amount: [total_order_amount],
     status: "UNPAID",
     charged_at: [timestamp]
   }
   ```
4. Hệ thống cập nhật KOT thêm trường `folio_charged = true`.
5. Hệ thống hiển thị xác nhận ghi nợ thành công cho Staff.

### Business Rules:

- BR14-1: Chỉ Guest đang `CHECKED_IN` mới được Charge to Room.
- BR14-2: Sau khi Charge to Room, khoản nợ này PHẢI được tổng hợp vào UC20 (Consolidated Invoice) khi Check-out.

---

# MODULE 4 — TOUR BOOKING & FEEDBACK

---

## UC15: Duyệt Tour & Xem Thời tiết/Bản đồ

| Thuộc tính                  | Nội dung                                                                  |
| :-------------------------- | :------------------------------------------------------------------------ |
| **Use Case ID**             | UC15                                                                      |
| **Use Case Name**           | Duyệt Tour & Xem Thời tiết/Bản đồ                                         |
| **Actor(s)**                | Guest (Primary), Customer (Kế thừa), OpenWeather API (Secondary) |
| **Module**                  | Module 4 — Tour Booking & Feedback                                        |
| **Priority**                | 🟡 Medium                                                                 |
| **Precondition**            | Tour catalog đã được Admin khởi tạo (UC04)                                |
| **Postcondition (Success)** | Người dùng xem được thông tin tour đầy đủ kèm thời tiết và bản đồ         |

### Main Flow:

1. Guest truy cập `/tours`.
2. Hệ thống tải danh sách tour từ DB (catalog từ UC04).
3. Guest chọn một tour để xem chi tiết.
4. Hệ thống gọi **OpenWeather API** (`GET /api/weather/current`, có cache) lấy thời tiết hiện tại tại Đà Nẵng.
5. Hệ thống hiển thị trang chi tiết tour: Mô tả, Lịch khởi hành, Giá/người, Số chỗ còn, Đánh giá công khai, Thời tiết hiện tại.

### Business Rules:

- BR15-1: **Luật Du lịch 2017, Chương VI:** Trang chi tiết tour PHẢI hiển thị Cảnh báo an toàn, thông tin bảo hiểm.
- BR15-2: Nếu API thời tiết/bản đồ timeout, hiển thị thông báo "Dữ liệu tạm thời không khả dụng" thay vì crash.

---

## UC16: Đặt Tour du lịch

| Thuộc tính                  | Nội dung                                                            |
| :-------------------------- | :------------------------------------------------------------------ |
| **Use Case ID**             | UC16                                                                |
| **Use Case Name**           | Đặt Tour du lịch                                                    |
| **Actor(s)**                | Guest / Customer (Primary — không bắt buộc đăng nhập; Customer có thể gắn kỳ lưu trú), Email Service (Secondary), Payment Gateway SePay (Secondary) |
| **Module**                  | Module 4 — Tour Booking & Feedback                                  |
| **Priority**                | 🟠 High                                                             |
| **«include»**               | UC01 (Xác thực), UC15 (Duyệt Tour)                                  |
| **Precondition**            | Customer đã đăng nhập; Tour còn chỗ (`available_slots > 0`)         |
| **Postcondition (Success)** | `TourBooking.status = CONFIRMED`; **lịch trình tour và thông tin liên hệ của Hướng dẫn viên được phân công** được gửi cho khách qua Email/SMS (tour **không** phát hành vé QR) |

### Main Flow:

1. Guest chọn tour và nhấn **"Book Now"** từ trang UC15.
2. Hệ thống yêu cầu đăng nhập nếu chưa (UC01).
3. Guest chọn ngày tour và nhập số lượng người tham gia.
4. Hệ thống kiểm tra `available_slots ≥ participants_count`.
5. Hệ thống hiển thị tóm tắt: Tên tour, Ngày, Số người, Tổng giá.
6. Guest xác nhận và thanh toán (hoặc Charge to Room nếu đang `CHECKED_IN`).
7. Hệ thống tạo `TourBooking` với `status = CONFIRMED`.
8. Hệ thống cập nhật `available_slots -= participants_count`.
9. Hệ thống gọi Email/SMS API gửi cho Guest **lịch trình tour** (tên tour, ngày giờ khởi hành, thời lượng, điểm hẹn, nội dung lịch trình) kèm **thông tin liên hệ của Hướng dẫn viên được phân công** (họ tên, số điện thoại, email).

### Alternative Flow:

**AF16-A — Chuyến đi chưa phân công Hướng dẫn viên tại thời điểm xác nhận**

- 9a. Hệ thống vẫn gửi lịch trình tour, phần thông tin Hướng dẫn viên ghi rõ *"sẽ được thông báo trước ngày khởi hành"*.
- 9b. Khách tra cứu lại thông tin Hướng dẫn viên ở mục **Dịch vụ đã đặt của tôi → Xem lịch trình** sau khi Quản trị viên phân công (UC04).

### Business Rules:

- BR16-1: Chống double-booking slot: Dùng DB transaction khi trừ `available_slots`.
- BR16-2: Guest đang CHECKED_IN có thể Charge tour cost vào Room Folio.
- BR16-3: **Tour không áp dụng vé QR.** Điểm danh đoàn khách do Hướng dẫn viên thực hiện trên danh sách đoàn khách (UC17), không quét mã vé. Email xác nhận vì vậy gửi lịch trình tour và thông tin liên hệ Hướng dẫn viên thay cho mã QR. Quy định này thay thế phần sinh/gửi QR Code của BR-BIZ-33; phần "khách thanh toán 100% giá trị tour" của BR-BIZ-33 vẫn giữ nguyên.
- BR16-4: Thông tin Hướng dẫn viên gửi cho khách gồm họ tên, số điện thoại và email (BR-LEGAL-17 — khách có quyền biết Hướng dẫn viên của mình trước khi khởi hành). Chuyến chưa phân công thì để trống và thông báo bổ sung sau.

---

## UC17: Xem Danh sách Điểm danh Tour (Manifest)

| Thuộc tính                  | Nội dung                                                                                                                                                                                                                     |
| :-------------------------- | :--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Use Case ID**             | UC17                                                                                                                                                                                                                         |
| **Use Case Name**           | Xem Danh sách Điểm danh Tour (Manifest)                                                                                                                                                                                      |
| **Actor(s)**                | Hướng dẫn viên (tác nhân chính); Quản trị viên (tác nhân phụ — theo dõi trạng thái và thời gian thực tế của chuyến đi, hủy chuyến không có khách Có mặt); Hệ thống — tác vụ định kỳ (tác nhân phụ — tự đóng danh sách điểm danh khi quá hạn); Dịch vụ Email (tác nhân phụ) |
| **Module**                  | Module 4 — Tour Booking & Feedback                                                                                                                                                                                           |
| **Priority**                | 🟡 Medium                                                                                                                                                                                                                    |
| **«extend»**                | UC18-EX2 (Mời khách đánh giá sau khi tour hoàn thành)                                                                                                                                                                        |
| **Precondition**            | Hướng dẫn viên đã đăng nhập với vai trò `TOUR_GUIDE`; có chuyến đi được phân công cho Hướng dẫn viên (`lich_khoi_hanh_tour.guide_id`) đang ở trạng thái `SCHEDULED` hoặc `FULL`                                             |
| **Postcondition (Success)** | HDV xem được thông tin tour và danh sách đoàn khách; mọi đơn đặt tour hợp lệ của chuyến đi đã được điểm danh (`COMPLETED` / `NO_SHOW`); chuyến đi chuyển sang `DEPARTED` (lưu `actual_departure_at`) rồi `COMPLETED` (lưu `actual_completion_at`); Quản trị viên xem được trạng thái và thời gian thực tế; khách có mặt nhận lời mời đánh giá |

### Sơ đồ trạng thái chuyến đi:

```
Chờ khởi hành (SCHEDULED / FULL) ──(HDV đóng danh sách điểm danh, hoặc hệ thống tự đóng khi quá hạn)──→ Đã khởi hành (DEPARTED) ──(HDV kết thúc tour)──→ Đã hoàn thành (COMPLETED)
        │            [điều kiện: ≥ 1 khách Có mặt]                         ghi actual_departure_at                         ghi actual_completion_at
        └──(Quản trị viên hủy chuyến — VD: quá hạn điểm danh mà không có khách Có mặt)──→ Đã hủy (CANCELLED)
```

### Sơ đồ trạng thái điểm danh của từng đơn đặt tour:

```
Đã xác nhận (CONFIRMED) ──(Có mặt)───→ Có mặt (COMPLETED)
          └──────────────(Vắng mặt)──→ Vắng mặt (NO_SHOW)
(HDV được đổi qua lại Có mặt ↔ Vắng mặt cho tới khi đóng danh sách điểm danh hoặc hết hạn điểm danh;
 khi hệ thống tự đóng danh sách, đơn còn CONFIRMED được ghi nhận NO_SHOW)
```

| Trạng thái trong CSDL                | Nhãn hiển thị cho HDV và Quản trị viên |
| :----------------------------------- | :------------------------------------- |
| `SCHEDULED` / `FULL`                 | Chờ khởi hành / Đã đủ chỗ              |
| `DEPARTED` + `actual_departure_at`   | **Đã khởi hành** lúc giờ:phút          |
| `COMPLETED` + `actual_completion_at` | **Đã hoàn thành** lúc giờ:phút         |
| `CANCELLED`                          | Đã hủy                                 |

### Main Flow:

**A. Xem lịch trình, thông tin tour và danh sách đoàn khách**

1. Hướng dẫn viên truy cập `/guide/my-tours` để xem **lịch trình tour được phân công**.
2. Hệ thống hiển thị các chuyến đi được phân công cho Hướng dẫn viên đang đăng nhập (BR-BIZ-34) theo bộ lọc **Hôm nay / Ngày mai / 30 ngày tới / Chọn ngày**; mỗi chuyến gồm Ngày và giờ khởi hành, Tên tour, Số khách, Trạng thái.
3. Hướng dẫn viên bấm vào **tên tour** để mở trang chi tiết tour (`/tours/{tourId}`) và xem thông tin tour: Mô tả, Lịch trình, Thời lượng, Điểm hẹn, Cảnh báo an toàn, Thông tin bảo hiểm, Chính sách hoàn tiền, Bản đồ.
3a. Hướng dẫn viên chọn một chuyến để mở **danh sách đoàn khách**. Trước ngày khởi hành, danh sách chỉ để xem (BR17-11).
4. Hệ thống hiển thị danh sách đoàn khách gồm các đơn đặt tour đã xác nhận (`CONFIRMED`) và các đơn đã điểm danh (`COMPLETED` / `NO_SHOW`): Mã đơn, Tên khách, Số điện thoại, Số người, Phòng đang ở, Thông tin bảo hiểm, **Ghi chú của khách khi đặt tour** (`dat_tour.special_requests` — hiển thị đầy đủ, không cắt chữ), Ghi chú điểm danh của HDV (`dat_tour.attendance_note`), Trạng thái điểm danh; kèm thanh tiến độ **"Đã điểm danh x/y đơn"**.

**B. Điểm danh khách** (mở từ 00:00 ngày khởi hành đến giờ khởi hành + 30 phút — BR17-11, BR17-12)

4a. Từ ngày khởi hành, hệ thống hiển thị **hạn điểm danh** (giờ khởi hành + 30 phút) và thời gian còn lại trên thẻ chuyến đi và trong danh sách đoàn khách.

5. Hướng dẫn viên điểm danh từng đơn bằng cách bấm **"Có mặt"** hoặc **"Vắng mặt"**.
6. Hệ thống cập nhật `dat_tour.status`: Có mặt → `COMPLETED`; Vắng mặt → `NO_SHOW`; cập nhật thanh tiến độ.
7. (Không bắt buộc) Hướng dẫn viên nhập ghi chú điểm danh cho đơn (VD: "Khách đến trễ 10 phút", "Đi 3/4 người") → hệ thống lưu vào `dat_tour.attendance_note`.

**C. Đóng danh sách điểm danh và khởi hành**

8. Khi **tất cả** đơn của chuyến đã được điểm danh **và có ít nhất 1 đơn Có mặt** (BR17-13), hệ thống kích hoạt nút **"Đóng danh sách điểm danh & Khởi hành"**. Chuyến không có đơn nào, hoặc tất cả đơn đều Vắng mặt, thì nút không được kích hoạt (EF17-I).
9. Hướng dẫn viên bấm nút; hệ thống hiển thị hộp xác nhận tóm tắt: số đơn / số khách có mặt, số đơn vắng mặt, kèm cảnh báo *"Sau khi đóng, không thể sửa kết quả điểm danh"*.
10. Hướng dẫn viên xác nhận. Hệ thống thực hiện trong **cùng một giao dịch CSDL**:
    - Khóa điểm danh của chuyến đi (danh sách đoàn khách chuyển sang chế độ chỉ xem).
    - Cập nhật `lich_khoi_hanh_tour.status = DEPARTED`.
    - Ghi `lich_khoi_hanh_tour.actual_departure_at` = thời điểm hiện tại theo giờ máy chủ.
11. Màn hình quản lý lịch khởi hành của Quản trị viên (`/admin/tours`) hiển thị chuyến đi ở trạng thái **"Đã khởi hành"** kèm **thời gian khởi hành thực tế**.

**D. Kết thúc tour**

12. Khi kết thúc hành trình, Hướng dẫn viên mở lại chuyến đi (đang ở trạng thái Đã khởi hành) và bấm **"Kết thúc tour"**.
13. Hệ thống hiển thị hộp xác nhận; Hướng dẫn viên đồng ý.
14. Hệ thống cập nhật `lich_khoi_hanh_tour.status = COMPLETED` và ghi `actual_completion_at` = thời điểm hiện tại theo giờ máy chủ.
15. Màn hình của Quản trị viên hiển thị chuyến đi **"Đã hoàn thành"** kèm **thời gian hoàn thành thực tế** và thời lượng thực tế của tour (`actual_completion_at − actual_departure_at`).
16. Hệ thống «extend» **UC18-EX2**: gửi email mời đánh giá chất lượng tour cho các đơn Có mặt (`COMPLETED`); không gửi cho đơn Vắng mặt (`NO_SHOW`).

### Alternative Flows:

| AF     | Điểm kích hoạt                                         | Hành động                                                                                                          |
| :----- | :----------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------- |
| AF17-A | HDV điểm danh nhầm (bước 5–6), danh sách chưa đóng      | Cho phép đổi lại Có mặt ↔ Vắng mặt; thanh tiến độ cập nhật theo                                                    |
| AF17-B | HDV mở chuyến đã khởi hành hoặc đã hoàn thành           | Hiển thị danh sách đoàn khách ở chế độ chỉ xem: kết quả điểm danh, ghi chú của khách, ghi chú HDV, thời gian thực tế |
| AF17-C | HDV mở danh sách đoàn khách trước ngày khởi hành        | Hiển thị danh sách ở chế độ chỉ xem kèm thông báo *"Điểm danh và cập nhật tour mở từ 00:00 ngày khởi hành"* |
| AF17-D | HDV bấm **"Có mặt tất cả"** (bước 5)                     | Đánh dấu Có mặt cho mọi đơn chưa điểm danh sau khi xác nhận; HDV vẫn đổi được từng đơn trước khi đóng danh sách |
| AF17-E | HDV lọc / tìm kiếm trong danh sách đoàn khách           | Lọc theo Tất cả / Chưa điểm danh / Có mặt / Vắng mặt; tìm theo tên, số điện thoại, mã đơn, số phòng |
| AF17-F | Quá giờ khởi hành + 30 phút mà HDV chưa đóng danh sách, chuyến có **≥ 1 khách Có mặt** | Tác vụ định kỳ của hệ thống (chạy mỗi phút) tự đóng danh sách trong cùng một giao dịch: đơn chưa điểm danh → Vắng mặt (`NO_SHOW`); chuyến → `DEPARTED`; `actual_departure_at` = hạn điểm danh; ghi nhật ký kiểm toán với người thực hiện là Hệ thống. Sau đó HDV tiếp tục bước 12 (Kết thúc tour) |
| AF17-G | Quá giờ khởi hành + 30 phút, chuyến **không có khách Có mặt** | Hệ thống giữ nguyên trạng thái chuyến; HDV và Quản trị viên thấy cảnh báo *"Quá hạn điểm danh — không có khách Có mặt"*; Quản trị viên hủy các booking còn lại (nếu có) rồi chuyển lịch sang **Đã hủy** |

### Exception Flows:

| EF     | Điều kiện                                                          | Xử lý                                                                                                              |
| :----- | :----------------------------------------------------------------- | :----------------------------------------------------------------------------------------------------------------- |
| EF17-A | HDV truy cập hoặc thao tác trên chuyến không được phân công cho mình | Hệ thống trả mã lỗi 403 (không có quyền) theo BR-BIZ-34; không trả dữ liệu danh sách đoàn khách                  |
| EF17-B | Đóng danh sách khi còn đơn chưa điểm danh                          | Chặn thao tác; thông báo *"Còn N đơn chưa điểm danh"* và làm nổi bật các dòng đó                                   |
| EF17-C | Điểm danh hoặc sửa ghi chú điểm danh sau khi đã đóng danh sách     | Hệ thống trả mã lỗi 409 (xung đột trạng thái) — *"Danh sách điểm danh đã đóng"*; không thay đổi dữ liệu           |
| EF17-D | Bấm "Kết thúc tour" khi chuyến chưa ở trạng thái Đã khởi hành      | Chặn thao tác; thông báo *"Phải đóng danh sách điểm danh trước khi kết thúc tour"*                                 |
| EF17-E | Chuyến đi đã bị hủy (`CANCELLED`)                                   | Không cho điểm danh, đóng danh sách hay kết thúc tour; danh sách đoàn khách ở chế độ chỉ xem                       |
| EF17-F | Thao tác bị gửi trùng (bấm 2 lần hoặc 2 thiết bị cùng lúc)          | Chỉ chuyển trạng thái khi chuyến đang ở trạng thái hợp lệ (cập nhật có điều kiện); lần gửi sau báo "Đã cập nhật trước đó", **không ghi đè** thời gian thực tế |
| EF17-G | Điểm danh, ghi chú, đóng danh sách hoặc kết thúc tour trước 00:00 ngày khởi hành | Hệ thống trả mã lỗi 409 — *"Chưa đến ngày khởi hành. Điểm danh và cập nhật tour được mở từ 00:00 ngày khởi hành"*; không thay đổi dữ liệu |
| EF17-H | HDV điểm danh, ghi chú điểm danh hoặc đóng danh sách sau giờ khởi hành + 30 phút | Hệ thống trả mã lỗi 409 — *"Đã quá hạn điểm danh (giờ:phút ngày). Danh sách điểm danh được đóng sau giờ khởi hành 30 phút"*; không thay đổi dữ liệu; danh sách đoàn khách chuyển sang chế độ chỉ xem |
| EF17-I | HDV đóng danh sách khi chuyến không có khách Có mặt (không có đơn, hoặc tất cả Vắng mặt) | Hệ thống trả mã lỗi 409 — *"Không thể khởi hành: chuyến đi chưa có khách nào Có mặt. Vui lòng liên hệ Quản trị viên để hủy chuyến"*; chuyến giữ nguyên trạng thái |

### Business Rules:

- BR17-1: Chỉ Hướng dẫn viên được phân công cho chuyến mới được xem danh sách đoàn khách, điểm danh, đóng danh sách và kết thúc tour (BR-BIZ-34) — kiểm tra bắt buộc ở tầng API.
- BR17-2: HDV điểm danh thủ công bằng nút **Có mặt** / **Vắng mặt**; không dùng quét mã QR.
- BR17-3: Chỉ được **đóng danh sách điểm danh** khi mọi đơn hợp lệ của chuyến đã được điểm danh (`COMPLETED` hoặc `NO_SHOW`).
- BR17-4: Sau khi đóng danh sách, kết quả điểm danh và ghi chú điểm danh bị **khóa** (chỉ xem).
- BR17-5: Thứ tự trạng thái chuyến đi bắt buộc: Chờ khởi hành → Đã khởi hành → Đã hoàn thành; không được bỏ bước hoặc quay ngược.
- BR17-6: `actual_departure_at` và `actual_completion_at` do **máy chủ** ghi tự động (múi giờ Asia/Ho_Chi_Minh) và chỉ ghi **một lần**; HDV không nhập tay, Quản trị viên chỉ xem.
- BR17-7: HDV xem được đầy đủ **ghi chú của khách khi đặt tour** (`special_requests`) nhưng không được sửa; HDV chỉ ghi `attendance_note` (tối đa 500 ký tự).
- BR17-8: Danh sách đoàn khách không hiển thị số CCCD/Hộ chiếu của khách (BR-LEGAL-06).
- BR17-9: Khi tour hoàn thành, chỉ đơn Có mặt (`COMPLETED`) được mời đánh giá (BR-BIZ-35).
- BR17-10: Thao tác đóng danh sách điểm danh và kết thúc tour được ghi nhật ký kiểm toán (`nhat_ky_kiem_toan`: người thực hiện, thời điểm, chuyến đi) (BR-LEGAL-05).
- BR17-11: Trước ngày khởi hành, HDV chỉ **xem** thông tin tour và danh sách đoàn khách. Điểm danh, ghi chú điểm danh, đóng danh sách và kết thúc tour chỉ mở từ **00:00 ngày khởi hành** (múi giờ Asia/Ho_Chi_Minh) — kiểm tra bắt buộc ở tầng API.
- BR17-12: **Hạn điểm danh** = ngày giờ khởi hành + **30 phút** (lịch chưa nhập giờ khởi hành: 23:59 ngày khởi hành). Sau hạn này HDV không được điểm danh, sửa ghi chú điểm danh hay đóng danh sách (kiểm tra ở tầng API); hệ thống tự đóng danh sách theo AF17-F — đơn chưa điểm danh được ghi nhận Vắng mặt, `actual_departure_at` = hạn điểm danh.
- BR17-13: Chuyến đi chỉ được chuyển sang **Đã khởi hành** khi có **ít nhất 1 đơn Có mặt** (`COMPLETED`) — áp dụng cho cả HDV đóng danh sách và hệ thống tự đóng. Chuyến không có khách Có mặt giữ nguyên trạng thái để Quản trị viên hủy chuyến (AF17-G). Áp dụng thay cho quy ước cũ "chuyến không có đơn nào được đóng danh sách ngay".

---

## UC18: Gửi Đánh giá & Rating 5 sao

| Thuộc tính                  | Nội dung                                                                 |
| :-------------------------- | :----------------------------------------------------------------------- |
| **Use Case ID**             | UC18                                                                     |
| **Use Case Name**           | Gửi Đánh giá & Rating 5 sao                                              |
| **Actor(s)**                | Customer (Primary)                                                       |
| **Module**                  | Module 4 — Tour Booking & Feedback                                       |
| **Priority**                | 🟡 Medium                                                                |
| **«extend»**                | UC18-EX1 (Trigger sau check-out); UC18-EX2 (Trigger sau kết thúc tour)   |
| **Precondition**            | Customer đã Check-out HOẶC vừa hoàn thành tour                           |
| **Postcondition (Success)** | Review được lưu với `status = PENDING_MODERATION`; chờ Admin duyệt (UC19) |

### Main Flow:

1. Guest nhận thông báo Email/SMS mời đánh giá (triggered từ UC09 hoặc UC17).
2. Guest click link và truy cập trang review.
3. Guest chọn Rating (1-5 sao) và nhập nội dung review văn bản.
4. Guest nhấn **"Gửi đánh giá"**.
5. Hệ thống lưu `Review` với `status = PENDING_MODERATION`.
6. Hệ thống thông báo cho Admin có review mới cần kiểm duyệt (UC19).

---

## UC19: Kiểm duyệt Đánh giá

| Thuộc tính                  | Nội dung                                                       |
| :-------------------------- | :------------------------------------------------------------- |
| **Use Case ID**             | UC19                                                           |
| **Use Case Name**           | Kiểm duyệt Đánh giá của Khách                                  |
| **Actor(s)**                | Admin (Primary — role ADMIN / MANAGER)                               |
| **Module**                  | Module 4 — Tour Booking & Feedback                             |
| **Priority**                | 🟡 Medium                                                      |
| **Precondition**            | Admin đăng nhập; Có review với`status = PENDING_MODERATION`    |
| **Postcondition (Success)** | Review được cập nhật`APPROVED` (hiển thị public) hoặc `HIDDEN` |

### Main Flow:

1. Admin vào `/admin/reviews`.
2. Hệ thống liệt kê reviews theo thứ tự thời gian, ưu tiên `PENDING_MODERATION`.
3. Admin đọc nội dung review.
4. Admin nhấn **"Duyệt"** → `status = APPROVED` → Hiển thị trên trang public.
   HOẶC Admin nhấn **"Ẩn"** → `status = HIDDEN` → Không hiển thị, có thể ẩn kèm lý do.

---

# MODULE 5 — CONSOLIDATED BILLING & DASHBOARDS

---

## UC20: Tạo Hóa đơn Tổng hợp (Consolidated Invoice)

| Thuộc tính                  | Nội dung                                                             |
| :-------------------------- | :------------------------------------------------------------------- |
| **Use Case ID**             | UC20                                                                 |
| **Use Case Name**           | Tạo Hóa đơn Tổng hợp                                                 |
| **Actor(s)**                | Receptionist (Primary — khởi tạo via UC09 Check-out)                 |
| **Module**                  | Module 5 — Consolidated Billing & Dashboards                         |
| **Priority**                | 🔴 Critical                                                          |
| **«include»**               | Được gọi tự động bởi UC09 khi bắt đầu quy trình Check-out            |
| **Precondition**            | `Booking.status = CHECKED_IN`; Receptionist đang thực hiện Check-out |
| **Postcondition (Success)** | `Invoice` được tạo với đủ các khoản mục; `status = UNPAID`           |

### Main Flow:

1. Hệ thống (triggered từ UC09) tự động truy vấn `Guest_Folio` theo `booking_id`.
2. Hệ thống tổng hợp tất cả các khoản:
   ```
   Invoice = {
     room_charge:  [Giá phòng/đêm × số đêm],
     fnb_charges:  [SUM của tất cả UNPAID F&B KOTs trong Folio],
     tour_charges: [SUM của tất cả UNPAID Tour Bookings trong Folio],
     taxes:        [room_charge × VAT%],
     subtotal:     room_charge + fnb_charges + tour_charges + taxes,
     prepaid:      [Tiền phòng đã trả trước 100% khi UC07],
     total_due:    subtotal - prepaid
   }
   ```
3. Hệ thống tạo bản ghi `Invoice` với `status = UNPAID`.
4. Hệ thống hiển thị Hóa đơn tổng hợp cho Receptionist xem và xác nhận với Guest.

### Business Rules:

- BR20-1: **Consolidated Billing Constraint:** Invoice PHẢI chứa TẤT CẢ các khoản từ Guest_Folio. Không được bỏ sót.
- BR20-2: Invoice phải tuân thủ chuẩn **USALI** phân loại doanh thu theo nguồn.

---

## UC21: Xử lý Thanh toán Hóa đơn Tổng hợp

| Thuộc tính                  | Nội dung                                                                           |
| :-------------------------- | :--------------------------------------------------------------------------------- |
| **Use Case ID**             | UC21                                                                               |
| **Use Case Name**           | Xử lý Thanh toán Hóa đơn Tổng hợp                                                  |
| **Actor(s)**                | Receptionist (Primary), Payment Gateway SePay (Secondary), Email Service (Secondary) |
| **Module**                  | Module 5 — Consolidated Billing & Dashboards                                       |
| **Priority**                | 🔴 Critical                                                                        |
| **«include»**               | Payment Gateway API, Email/SMS API                                                 |
| **Precondition**            | `Invoice.status = UNPAID`; Hóa đơn tổng hợp đã được tạo (UC20)                     |
| **Postcondition (Success)** | `Invoice.status = PAID`; `Booking.status = CHECKED_OUT`; Phòng → VACANT/DIRTY      |

### Main Flow:

1. Receptionist xem Hóa đơn tổng hợp từ UC20.
2. Receptionist chọn phương thức thanh toán: **Tiền mặt** hoặc **Thẻ tín dụng/Debit**.
3. **Thanh toán bằng Thẻ:** Hệ thống gọi Payment Gateway API; xử lý giao dịch; nhận Webhook xác nhận.
4. **Thanh toán bằng Tiền mặt:** Receptionist nhập số tiền nhận; hệ thống tính tiền thừa.
5. Hệ thống cập nhật `Invoice.status = PAID`, ghi `payment_method`, `payment_timestamp`.
6. Hệ thống gọi Email/SMS API gửi **Hóa đơn điện tử (Digital Invoice)** cho Guest.
7. Hệ thống mở khóa check-out: `Booking.status = CHECKED_OUT`.

---

## UC22: Khai báo Lưu trú (Residence Declaration)

| Thuộc tính                  | Nội dung                                                                                   |
| :-------------------------- | :----------------------------------------------------------------------------------------- |
| **Use Case ID**             | UC22                                                                                       |
| **Use Case Name**           | Khai báo Lưu trú (CRUD, xuất file, đánh dấu đã báo Cơ quan Công an)                        |
| **Actor(s)**                | Receptionist (Primary — role RECEPTIONIST / MANAGER / ADMIN), Scheduler (xóa sau 30 ngày)  |
| **Module**                  | Module 2 — Room Reservation & Front Desk                                                   |
| **Priority**                | 🔴 Critical (tuân thủ Luật Cư trú 2020, TT 55/2021/TT-BCA)                                 |
| **«include» từ**            | UC09 Check-In                                                                              |
| **Precondition**            | Booking đã CHECKED_IN; khách có giấy tờ tùy thân hợp lệ                                    |
| **Postcondition (Success)** | Bản khai lưu trú được lưu, có thể xuất file và đánh dấu `DA_KHAI_BAO`                      |
| **API / Màn hình**          | `/api/khai-bao-luu-tru/**` — màn `/admin/khai-bao-luu-tru`                                |

### Main Flow:

1. Khi Check-In (UC09), hệ thống tạo bản khai lưu trú cho từng khách từ dữ liệu CCCD đã kiểm tra.
2. Lễ tân mở **Khai báo lưu trú**, xem danh sách / bảng tổng hợp theo ngày, sửa hoặc bổ sung bản khai.
3. Lễ tân nhấn **Xuất file** → hệ thống sinh file khai báo theo mẫu để nộp cho Cơ quan Công an (thủ công, ngoài hệ thống).
4. Sau khi nộp, lễ tân chọn các bản khai và **Đánh dấu đã khai báo**.
5. Scheduler (02:00 hằng ngày) xóa bản khai đã báo cáo sau 30 ngày kể từ check-out.

### Business Rules:

- BR22-1: Chỉ RECEPTIONIST / MANAGER / ADMIN truy cập được chức năng này.
- BR22-2: Bản khai chưa đánh dấu đã khai báo không bị xóa tự động.
- BR22-3: Hệ thống **không** gọi API của Cơ quan Công an; việc nộp file là thủ công.

---

## UC23: Đặt phòng tại quầy (Walk-in Booking)

| Thuộc tính                  | Nội dung                                                                        |
| :-------------------------- | :------------------------------------------------------------------------------ |
| **Use Case ID**             | UC23                                                                            |
| **Use Case Name**           | Tạo / sửa đặt phòng tại quầy cho khách vãng lai                                 |
| **Actor(s)**                | Receptionist (Primary — role RECEPTIONIST / MANAGER / ADMIN)                    |
| **Module**                  | Module 2 — Room Reservation & Front Desk                                        |
| **Priority**                | 🟠 High                                                                         |
| **«extend»**                | UC09 Check-In có thể được thực hiện ngay sau khi tạo walk-in booking            |
| **Precondition**            | Lễ tân đã đăng nhập; còn phòng trống của hạng phòng được chọn                   |
| **Postcondition (Success)** | Booking được tạo với nguồn WALK_IN, thanh toán tại quầy, sẵn sàng check-in     |
| **API / Màn hình**          | `POST /api/dat-phong/admin/walk-in`, `PUT /api/dat-phong/admin/{id}` — màn `/admin/dat-phong-tai-quay` |

### Main Flow:

1. Lễ tân mở **Đặt phòng & Check-in** → **Đặt phòng tại quầy**.
2. Nhập thông tin khách (họ tên, SĐT, email, CCCD), chọn hạng phòng, ngày đến/đi, số khách.
3. Hệ thống kiểm tra tồn kho phòng theo ngày và tính giá.
4. Lễ tân xác nhận; hệ thống tạo booking và Folio, ghi nhận thanh toán tại quầy.
5. Lễ tân có thể tiếp tục Check-In ngay (UC09).

### Alternative Flow:

- AF1: Sửa booking đã tạo tại quầy (`?editBookingId=`) khi chưa check-in.

---

## UC24: Tra cứu đơn đặt chỗ (Booking Lookup)

| Thuộc tính                  | Nội dung                                                                    |
| :-------------------------- | :-------------------------------------------------------------------------- |
| **Use Case ID**             | UC24                                                                        |
| **Use Case Name**           | Tra cứu đơn bằng mã đặt chỗ + email (không cần đăng nhập)                   |
| **Actor(s)**                | Guest (Primary), Customer (Kế thừa)                                         |
| **Module**                  | Module 2 — Room Reservation & Front Desk                                    |
| **Priority**                | 🟠 High                                                                     |
| **Precondition**            | Khách có mã đặt chỗ và email đã dùng khi đặt                                |
| **Postcondition (Success)** | Hiển thị trạng thái booking (phòng / tour / bàn) và trạng thái thanh toán   |
| **API / Màn hình**          | `POST /api/tra-cuu-don` — màn `/booking-lookup`                              |

### Main Flow:

1. Khách mở **Tra cứu đơn** từ header, footer, trang thanh toán hoặc modal đặt tour.
2. Nhập mã đặt chỗ và email.
3. Hệ thống đối chiếu; nếu khớp, hiển thị thông tin đơn, trạng thái thanh toán và hướng dẫn tiếp theo (thanh toán lại nếu còn hạn, liên hệ lễ tân…).

### Exception Flow:

- EF1: Mã hoặc email không khớp → "Không tìm thấy đơn".
- EF2: Dữ liệu cá nhân của đơn đã bị ẩn danh theo NĐ 356 → hiển thị thông báo đã ẩn danh.

---

# PHỤ LỤC A — CHỨC NĂNG NGOÀI PHẠM VI (CÓ TRONG BẢN 2.2, KHÔNG CÓ TRONG MÃ NGUỒN)

| Mục | Tình trạng |
| :--- | :--- |
| Dashboard Occupancy Rate (UC22 cũ) | Chưa code; chỉ có dashboard tổng quan `/api/tong-quan` |
| USALI Revenue Dashboard & Night Audit (UC23 cũ) | Chưa code |
| Xuất báo cáo tài chính Excel/PDF (UC24 cũ) | Chưa code; chỉ có xuất file khai báo lưu trú |
| Hủy đặt phòng & hoàn tiền (UC07-EX1/EX2, quy tắc 48h) | Chưa code; chỉ hủy giao dịch chưa thanh toán và auto-cancel |
| Đánh giá phòng sau check-out (UC18-EX1) | Chưa code; chỉ có đánh giá tour |
| Lễ tân nhận order room service qua điện thoại | Không có chức năng riêng |
| SMS, SendGrid, Google Maps, VNPay, Stripe | Không tích hợp |

---

# TÓM TẮT THỐNG KÊ USE CASE

| Tiêu chí | Số lượng | Chi tiết |
| :--- | :---: | :--- |
| **Tổng số Use Cases** | **24** | Phân bổ xuyên suốt 5 Modules |
| UC Priority 🔴 Critical | 12 | Nghiệp vụ cốt lõi và tuân thủ pháp lý bắt buộc |
| UC Priority 🟠 High | 8 | Tính năng nghiệp vụ quan trọng |
| UC Priority 🟡 Medium | 4 | Đánh giá và cấu hình |
| Tổng quan hệ «include» | 12 | Ràng buộc nghiệp vụ tiên quyết |
| Tổng quan hệ «extend» | 10 | Các nhánh rẽ nghiệp vụ có điều kiện |
| **Số Tác nhân Con người (Human Actors)** | **6** | Guest, Customer, Receptionist, F&B Staff, Tour Guide, Admin |
| **Quan hệ Kế thừa Tác nhân** | 1 | `Customer <\|- Guest` (Khách đăng nhập kế thừa Khách vãng lai) |
| **Số Hệ thống Ngoài (External Systems)** | **3** | Payment Gateway (SePay VietQR), Email Service (Gmail SMTP), Weather API (OpenWeather) |
| **System Actor** | **1** | Scheduler (auto-cancel, auto-close điểm danh, purge dữ liệu) |
| **Role kỹ thuật** | 6 | GUEST, RECEPTIONIST, FNB_STAFF, TOUR_GUIDE, MANAGER, ADMIN (MANAGER + ADMIN = actor Admin) |

---

_Tài liệu v3.0 đồng bộ với mã nguồn tại `05_Development` (backend controllers + frontend routes) và các sơ đồ `UseCase/UC_*_v2.drawio`, `Context/Context_Diagram_v2.drawio`._
