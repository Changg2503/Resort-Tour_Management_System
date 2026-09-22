# USE CASE SPECIFICATION — PHUCNGUYEN RESORT & TOUR HUB

**Dự án:** SWP391-HOS-02 — PhucNguyen Resort & Tour Hub  
**Phương pháp:** Use Case Modeling theo chuẩn UML 2.5.1 (Fully-Dressed Format)  
**Tác giả:** Senior Business Analyst & Solution Architect  
**Ngày cập nhật:** 22/09/2026  
**Version:** 2.0 (Đồng bộ hóa 6 Human Actors, 3 External Systems & 6 Business Flows)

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
| **Human Actors** | **Guest** (Khách vãng lai) | Khách truy cập ẩn danh (chưa đăng nhập): Tìm kiếm phòng trống, xem danh mục tour/menu, xem thời tiết, tra cứu mã booking, đăng ký tài khoản. | Base Actor |
| | **Customer** (Khách thành viên) | Khách đã đăng ký & đăng nhập. Thực hiện các giao dịch cá nhân & tài chính: Đặt phòng, cọc 50%, gọi món Room Service, nợ Folio, đặt tour, gửi review, quản lý hồ sơ CCCD, yêu cầu xóa dữ liệu NĐ 356. | Kế thừa `Customer <\|- Guest` |
| | **Receptionist** (Lễ tân) | Quản lý tiền sảnh (Front Desk): Check-In, gán phòng vật lý, mã hóa CCCD/Passport AES-256, kích hoạt Master Folio, tiếp nhận walk-in booking, Check-Out, thu ngân cấn trừ nợ Folio, xuất hóa đơn VAT điện tử. | Front-Desk Staff |
| | **F&B Staff** (Nhân viên F&B/Bếp) | Vận hành nhà hàng/bếp: Tiếp nhận order queue, duyệt/từ chối món (kèm lý do), cập nhật trạng thái chế biến (Cooking/Delivered), quản lý đặt bàn, quẹt nợ hóa đơn phòng (Charge to Room Folio). | Service Staff |
| | **Tour Guide** (Hướng dẫn viên) | Quản lý tour thực địa: Xem lịch trình được phân công, xem danh sách đoàn khách (Passenger Manifest), quét mã QR điểm danh, xác nhận hoàn tất tour. | Service Staff |
| | **Admin** (Quản trị & Night Auditor) | Quản trị toàn diện: Phân quyền nhân viên (RBAC), quản lý Master Data (phòng, menu, tour), duyệt xóa dữ liệu trong 72h theo NĐ 356, kiểm duyệt review, chốt ca đêm (Night Audit - Daily Closing), xem dashboard USALI và xuất báo cáo. | System Manager |
| **External Systems** | **Payment Gateway API** | Cổng thanh toán trực tuyến (VNPay / SePay Sandbox): Xử lý tiền cọc và thanh toán hóa đơn tổng hợp qua Webhook IPN an toàn (HMAC SHA256). | Secondary System |
| | **Email Service API** | Mail Server (SendGrid / Gmail SMTP): Gửi email kích hoạt tài khoản OTP, xác nhận booking phòng, vé tour QR Code, và hóa đơn điện tử PDF. | Secondary System |
| | **Weather & Map API** | Cổng tích hợp thời tiết & bản đồ (OpenWeather / Google Maps): Cung cấp dự báo thời tiết 7 ngày cảnh báo an toàn tour biển đảo và bản đồ số resort. | Secondary System |
| **Legal Entity** | **Cơ quan Công an** | Tiếp nhận dữ liệu khai báo tạm trú trích xuất từ hệ thống theo đúng quy định của Luật Cư trú 2020 và Thông tư 55/2021/TT-BCA. | Legal Observer |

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
6. Hệ thống gọi **Email Service API (SendGrid)** gửi Email kích hoạt chứa link xác thực (token TTL = 24 giờ).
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
| **Actor(s)**                | System Manager / Admin (Primary)                         |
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
| **Actor(s)**                | System Manager / Admin (Primary)                           |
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
| **Actor(s)**                | Customer (Primary - Yêu cầu xóa), System Manager / Admin (Secondary - Xét duyệt & thực thi trong 72h) |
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

## UC07: Đặt phòng & Thanh toán tiền cọc

| Thuộc tính                  | Nội dung                                                                                  |
| :-------------------------- | :---------------------------------------------------------------------------------------- |
| **Use Case ID**             | UC07                                                                                      |
| **Use Case Name**           | Đặt phòng & Thanh toán tiền cọc                                                           |
| **Actor(s)**                | Customer (Primary), Payment Gateway API (Secondary), Email/SMS API (Secondary)            |
| **Module**                  | Module 2 — Room Reservation & Front Desk                                                  |
| **Priority**                | 🔴 Critical                                                                               |
| **«include»**               | UC01 (Xác thực), UC06 (Tìm kiếm phòng)                                                    |
| **«extend»**                | UC07-EX1 (Hủy & Hoàn cọc), UC07-EX2 (Hủy không hoàn)                                      |
| **Precondition**            | Customer đã đăng nhập; Phòng còn available trong khoảng thời gian được chọn               |
| **Postcondition (Success)** | Booking được tạo với `status = CONFIRMED`; Cọc được thanh toán; Email xác nhận được gửi |

### Main Flow:

1. Guest chọn phòng từ kết quả UC06 và nhấn **"Đặt ngay"**.
2. Hệ thống yêu cầu Guest đăng nhập nếu chưa (redirect UC01).
3. Hệ thống **LOCK** phòng trong 10 phút (Pessimistic Lock) để tránh double-booking.
4. Hệ thống hiển thị trang xác nhận đặt phòng: Thông tin phòng, Ngày check-in/out, Số đêm, Tổng tiền, Tiền cọc (30% tổng giá trị).
5. Guest xem lại và nhấn **"Xác nhận & Thanh toán cọc"**.
6. Hệ thống khởi tạo phiên thanh toán với **Payment Gateway API (Stripe/VNPay)**.
7. Guest nhập thông tin thẻ/ví điện tử và xác nhận thanh toán.
8. Payment Gateway API trả về kết quả giao dịch (Webhook callback).
9. Hệ thống nhận webhook xác nhận `payment_status = SUCCESS`:
   - Tạo bản ghi `Booking` với `status = CONFIRMED`.
   - Lưu `deposit_transaction_id` từ Payment Gateway.
   - Tạo bản ghi `Guest_Folio` trống liên kết với Booking.
   - Giải phóng lock phòng (lock đã được confirm → phòng chuyển sang `BOOKED`).
10. Hệ thống gọi **Email/SMS API** gửi xác nhận booking kèm thông tin đặt phòng.

### Alternative Flows:

| AF     | Điểm kích hoạt                              | Hành động                           |
| :----- | :------------------------------------------ | :---------------------------------- |
| AF07-A | Guest hủy đặt phòng > 48 giờ trước check-in | «extend» → UC07-EX1: Hoàn 100% cọc  |
| AF07-B | Guest hủy đặt phòng ≤ 48 giờ trước check-in | «extend» → UC07-EX2: Không hoàn cọc |

### Exception Flows:

| EF     | Điều kiện                                   | Xử lý                                                           |
| :----- | :------------------------------------------ | :-------------------------------------------------------------- |
| EF07-A | Payment Gateway trả về FAILED               | Hủy lock phòng; hiển thị lỗi thanh toán; đề xuất thử lại        |
| EF07-B | Lock hết hạn 10 phút (người khác đặt trước) | Thông báo "Phòng vừa được đặt bởi người khác"; redirect về UC06 |
| EF07-C | Webhook không nhận được trong 5 phút        | Trigger job kiểm tra trạng thái giao dịch với Gateway API       |

### Business Rules:

- BR07-1: **Strict Concurrency:** Dùng DB transaction + SELECT FOR UPDATE để lock phòng, tránh tuyệt đối double-booking.
- BR07-2: Tiền cọc = 30% tổng giá trị booking (có thể cấu hình trong Admin).
- BR07-3: **Chính sách hủy:** Hoàn 100% nếu hủy trước > 48 giờ; 0% nếu hủy trong 48 giờ.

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
2. Hệ thống hiển thị thông tin booking: Loại phòng, Ngày check-in/out, Tiền cọc 50% đã thanh toán.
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
3. Hệ thống tự động kích hoạt **«include» Generate Final Invoice (UC20)**: Gom toàn bộ tiền phòng còn lại + dịch vụ phát sinh, cấn trừ tiền cọc 50%.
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
| **Actor(s)**                | Customer (Primary - Checked-in), Receptionist (Secondary - nhận order qua điện thoại)  |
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
| **Actor(s)**                | Customer (Primary), Guest (Primary), F&B Staff (Quản lý đặt bàn)   |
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
| **Actor(s)**                | Guest (Primary), Customer (Kế thừa), OpenWeather API (Secondary), Google Maps API (Secondary) |
| **Module**                  | Module 4 — Tour Booking & Feedback                                        |
| **Priority**                | 🟡 Medium                                                                 |
| **Precondition**            | Tour catalog đã được Admin khởi tạo (UC04)                                |
| **Postcondition (Success)** | Người dùng xem được thông tin tour đầy đủ kèm thời tiết và bản đồ         |

### Main Flow:

1. Guest truy cập `/tours`.
2. Hệ thống tải danh sách tour từ DB (catalog từ UC04).
3. Guest chọn một tour để xem chi tiết.
4. Hệ thống song song gọi:
   - **OpenWeather API**: Lấy dự báo thời tiết 7 ngày cho địa điểm tour.
   - **Google Maps API**: Load bản đồ tương tác với route/waypoints của tour.
5. Hệ thống hiển thị trang chi tiết tour: Mô tả, Lịch trình, Giá/người, Số chỗ còn, **Cảnh báo an toàn bắt buộc**, Chính sách hoàn tiền, Thời tiết dự báo, Bản đồ.

### Business Rules:

- BR15-1: **Luật Du lịch 2017, Chương VI:** Trang chi tiết tour PHẢI hiển thị Cảnh báo an toàn, thông tin bảo hiểm.
- BR15-2: Nếu API thời tiết/bản đồ timeout, hiển thị thông báo "Dữ liệu tạm thời không khả dụng" thay vì crash.

---

## UC16: Đặt Tour du lịch

| Thuộc tính                  | Nội dung                                                            |
| :-------------------------- | :------------------------------------------------------------------ |
| **Use Case ID**             | UC16                                                                |
| **Use Case Name**           | Đặt Tour du lịch                                                    |
| **Actor(s)**                | Customer (Primary), Email/SMS API (Secondary), Payment Gateway (Secondary) |
| **Module**                  | Module 4 — Tour Booking & Feedback                                  |
| **Priority**                | 🟠 High                                                             |
| **«include»**               | UC01 (Xác thực), UC15 (Duyệt Tour)                                  |
| **Precondition**            | Customer đã đăng nhập; Tour còn chỗ (`available_slots > 0`)         |
| **Postcondition (Success)** | `TourBooking.status = CONFIRMED`; QR vé tour được gửi qua Email/SMS |

### Main Flow:

1. Guest chọn tour và nhấn **"Book Now"** từ trang UC15.
2. Hệ thống yêu cầu đăng nhập nếu chưa (UC01).
3. Guest chọn ngày tour và nhập số lượng người tham gia.
4. Hệ thống kiểm tra `available_slots ≥ participants_count`.
5. Hệ thống hiển thị tóm tắt: Tên tour, Ngày, Số người, Tổng giá.
6. Guest xác nhận và thanh toán (hoặc Charge to Room nếu đang `CHECKED_IN`).
7. Hệ thống tạo `TourBooking` với `status = CONFIRMED`.
8. Hệ thống cập nhật `available_slots -= participants_count`.
9. Hệ thống gọi Email/SMS API gửi **QR Code vé tour** cho Guest.

### Business Rules:

- BR16-1: Chống double-booking slot: Dùng DB transaction khi trừ `available_slots`.
- BR16-2: Guest đang CHECKED_IN có thể Charge tour cost vào Room Folio.

---

## UC17: Xem Danh sách Điểm danh Tour (Manifest)

| Thuộc tính                  | Nội dung                                                                      |
| :-------------------------- | :---------------------------------------------------------------------------- |
| **Use Case ID**             | UC17                                                                          |
| **Use Case Name**           | Xem Danh sách Điểm danh Tour (Manifest)                                       |
| **Actor(s)**                | Tour Guide (Primary)                                                          |
| **Module**                  | Module 4 — Tour Booking & Feedback                                            |
| **Priority**                | 🟡 Medium                                                                     |
| **Precondition**            | Tour Guide đã đăng nhập với Role = TOUR_GUIDE; Hôm nay có tour được phân công |
| **Postcondition (Success)** | Tour Guide xem được danh sách đầy đủ, hoàn tất điểm danh và kết thúc tour     |

### Main Flow:

1. Tour Guide truy cập `/guide/my-tours` để xem **Lịch trình tour được phân công (View assigned tour schedule)**.
2. Hệ thống lọc các tour `tour_date = TODAY` được phân công cho Guide này.
3. Guide chọn tour cụ thể để mở **Danh sách đoàn khách (View tour guest manifest)**.
4. Hệ thống hiển thị Manifest: STT, Tên khách, Số người, Phòng đang ở, Trạng thái đặt vé, Thông tin bảo hiểm và Ghi chú đặc biệt.
5. **Điểm danh khách (Take attendance):** Guide thực hiện quét mã QR vé tour của khách trên điện thoại hoặc tích chọn điểm danh thủ công.
6. Hệ thống cập nhật trạng thái `attended = true` cho khách tương ứng.
7. Sau khi hoàn thành hành trình tour, Guide nhấn **"Mark tour as completed" (Đóng Manifest & Xác nhận hoàn tất)**.
8. Hệ thống trigger tự động gửi email/SMS mời khách tham gia đánh giá chất lượng tour (UC18-EX2).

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
| **Actor(s)**                | System Manager / Admin (Primary)                               |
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
     room_charge:  [Giá phòng/đêm × số đêm - Cọc đã trả],
     fnb_charges:  [SUM của tất cả UNPAID F&B KOTs trong Folio],
     tour_charges: [SUM của tất cả UNPAID Tour Bookings trong Folio],
     taxes:        [room_charge × VAT%],
     subtotal:     room_charge + fnb_charges + tour_charges + taxes,
     deposit_paid: [Số tiền cọc đã trả khi UC07],
     total_due:    subtotal - deposit_paid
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
| **Actor(s)**                | Receptionist (Primary), Payment Gateway API (Secondary), Email/SMS API (Secondary) |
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

## UC22: Dashboard Tỷ lệ Lấp đầy Phòng (Occupancy Rate)

| Thuộc tính        | Nội dung                                                       |
| :---------------- | :------------------------------------------------------------- |
| **Use Case ID**   | UC22                                                           |
| **Use Case Name** | Dashboard Tỷ lệ Lấp đầy Phòng (%)                              |
| **Actor(s)**      | System Manager / Admin (Primary)                               |
| **Module**        | Module 5 — Consolidated Billing & Dashboards                   |
| **Priority**      | 🟡 Medium                                                      |
| **Precondition**  | Admin đăng nhập với Role = ADMIN hoặc MANAGER                  |
| **Postcondition** | Dashboard hiển thị biểu đồ Occupancy Rate theo ngày/tuần/tháng |

### Main Flow:

1. Admin truy cập `/dashboard/occupancy`.
2. Admin chọn khoảng thời gian xem (tuần / tháng / quý).
3. Hệ thống tính: `Occupancy_Rate = (Số phòng CHECKED_IN / Tổng số phòng) × 100%` cho từng ngày.
4. Hệ thống render biểu đồ đường / cột.
5. Hệ thống hiển thị số liệu tổng hợp: Trung bình tháng, Ngày cao điểm, Ngày thấp điểm.

### Business Rules:

- BR22-1: Occupancy Rate là chỉ số KPI cốt lõi theo chuẩn AHLEI Guest Cycle.

---

## UC23: Dashboard Doanh thu theo Nguồn & Night Audit (USALI Revenue Dashboard)

| Thuộc tính        | Nội dung                                                                 |
| :---------------- | :----------------------------------------------------------------------- |
| **Use Case ID**   | UC23                                                                     |
| **Use Case Name** | Dashboard Doanh thu theo Nguồn & Night Audit                             |
| **Actor(s)**      | System Manager / Admin / Night Auditor (Primary)                         |
| **Module**        | Module 5 — Consolidated Billing & Dashboards                             |
| **Priority**      | 🟡 Medium                                                                |
| **Precondition**  | Admin đăng nhập; Có Invoice với `status = PAID` trong kỳ được chọn        |
| **Postcondition** | Dashboard hiển thị breakdown doanh thu theo chuẩn USALI và chốt số liệu ca |

### Main Flow:

1. Admin truy cập `/dashboard/revenue`.
2. Admin chọn kỳ báo cáo (tháng/quý/năm).
3. Hệ thống truy vấn tất cả `Invoice.status = CLOSED / PAID` trong kỳ.
4. Hệ thống phân loại theo chuẩn tài chính khách sạn quốc tế **USALI**:
   - **Rooms Revenue:** Doanh thu Buồng phòng từ tất cả Folio đã đóng.
   - **Food & Beverage Revenue:** Doanh thu Ẩm thực nhà hàng & Room service.
   - **Minor Operated Departments:** Doanh thu Tour du lịch và dịch vụ phụ trợ.
5. **Thực thi Kiểm toán đêm (Night Audit — Daily Closing):**
   - Chốt ca đêm vào lúc 23:59 hàng ngày.
   - Cân đối doanh thu thực tế so với tiền mặt/thẻ đã thanh toán.
   - Tự động tính toán các chỉ số kinh doanh then chốt: **ADR (Average Daily Rate)**, **RevPAR (Revenue Per Available Room)**, **Occupancy Rate (%)**.
   - Khóa sổ ngày kinh doanh (Day Closing Lock) để đảm bảo tính bất biến của sổ sách tài chính.
6. Hệ thống render biểu đồ cơ cấu doanh thu và xu hướng tăng trưởng.

---

## UC24: Xuất Báo cáo Tài chính & Khai báo Tạm trú (Excel/PDF)

| Thuộc tính                  | Nội dung                                                                  |
| :-------------------------- | :------------------------------------------------------------------------ |
| **Use Case ID**             | UC24                                                                      |
| **Use Case Name**           | Xuất Báo cáo Tài chính & Khai báo Tạm trú                                 |
| **Actor(s)**                | System Manager / Admin (Primary)                                          |
| **Module**                  | Module 5 — Consolidated Billing & Dashboards                              |
| **Priority**                | 🟡 Medium                                                                 |
| **«extend»**                | Được kích hoạt từ UC22 hoặc UC23 khi Admin yêu cầu xuất file              |
| **Precondition**            | Admin đăng nhập; Đang xem Dashboard UC22 hoặc UC23                        |
| **Postcondition (Success)** | File Excel/PDF báo cáo tài chính hoặc file tạm trú được download thành công |

### Main Flow:

1. Admin nhấn **"Xuất báo cáo"** từ Dashboard.
2. Admin chọn định dạng: **Excel (.xlsx)** hoặc **PDF**.
3. Admin chọn kỳ báo cáo.
4. Hệ thống tổng hợp dữ liệu và sinh file.
5. File được download về máy Admin.

### Business Rules:

- BR24-1: File Excel phải có ít nhất các sheet: Summary, Rooms Revenue, F&B Revenue, Tour Revenue, Invoice List.
- BR24-2: File PDF phải có Logo khách sạn, chữ ký điện tử của Manager.

---

# TÓM TẮT THỐNG KÊ USE CASE

| Tiêu chí | Số lượng | Chi tiết |
| :--- | :---: | :--- |
| **Tổng số Use Cases** | **24** | Phân bổ xuyên suốt 5 Modules |
| UC Priority 🔴 Critical | 11 | Nghiệp vụ cốt lõi và tuân thủ pháp lý bắt buộc |
| UC Priority 🟠 High | 6 | Tính năng nghiệp vụ quan trọng |
| UC Priority 🟡 Medium | 7 | Báo cáo, đánh giá và cấu hình |
| Tổng quan hệ «include» | 12 | Ràng buộc nghiệp vụ tiên quyết |
| Tổng quan hệ «extend» | 10 | Các nhánh rẽ nghiệp vụ có điều kiện |
| **Số Tác nhân Con người (Human Actors)** | **6** | Guest, Customer, Receptionist, F&B Staff, Tour Guide, Admin |
| **Quan hệ Kế thừa Tác nhân** | 1 | `Customer <\|- Guest` (Khách đăng nhập kế thừa Khách vãng lai) |
| **Số Hệ thống Ngoài (External Systems)** | **3** | Payment Gateway (VNPay/SePay), Email Service (SendGrid), Weather API |
| **Thực thể Pháp lý (Legal Observer)** | **1** | Cơ quan Công an (Khai báo tạm trú Luật Cư trú 2020) |

---

_Tài liệu này là kết quả phân tích Use Case theo chuẩn UML 2.5.1 (Fully-Dressed Format) cho dự án PhucNguyen Resort & Tour Hub — SWP391-HOS-02, đồng bộ 100% với 6 Business Flows (BF01–BF06) và sơ đồ Use Case tổng thể._
