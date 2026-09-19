# USE CASE SPECIFICATION

| Thông tin | Chi tiết |
|---|---|
| **Mã tài liệu** | SWP391-HOS-02-UCS |
| **Dự án** | PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System) |
| **Mã dự án** | SWP391-HOS-02 |
| **Phiên bản** | 1.0 |
| **Ngày tạo** | 2026-09-16 |
| **Tài liệu tham chiếu** | SWP391-HOS-02 (Project Specification), ContextDiagram-SWP391-HOS-02.drawio |

---

## 1. Tổng quan Actors

| Actor ID | Actor Name | Mô tả | Loại |
|---|---|---|---|
| ACT-01 | Guest (Customer) | Người dùng cuối: đăng ký tài khoản, đặt phòng, đặt bàn ăn, đặt tour, xem hoá đơn tổng hợp | Primary |
| ACT-02 | Receptionist (Front Desk) | Nhân viên lễ tân: quản lý check-in/check-out, xác minh khách, xử lý thanh toán cuối | Primary |
| ACT-03 | Service Staff (F&B / Tour Guide) | Nhân viên phục vụ: cập nhật trạng thái order, quản lý danh sách tour | Primary |
| ACT-04 | System Manager (Admin) | Quản trị viên: quản lý dữ liệu chính (phòng, menu, tour, nhân viên), xem dashboard | Primary |
| ACT-05 | Payment Gateway (Stripe / VNPay) | Hệ thống thanh toán trực tuyến | External System |
| ACT-06 | Email/SMS Service (SendGrid / Twilio) | Dịch vụ gửi email/SMS thông báo | External System |
| ACT-07 | Weather/Map API (OpenWeather / Google Maps) | API thời tiết và bản đồ | External System |

---

## 2. Tổng quan Use Cases

| UC ID | Use Case Name | Module | Primary Actor | Secondary Actor(s) |
|---|---|---|---|---|
| UC01 | Register, Verify Email & Login | M1 | Guest | Email/SMS Service |
| UC02 | Manage Profile & Upload ID/Passport | M1 | Guest | — |
| UC03 | Manage Staff Accounts & Assign Roles | M1 | Admin | — |
| UC04 | Manage Master Data (CRUD) | M1 | Admin | — |
| UC05 | Request Personal Data Deletion | M1 | Guest | — |
| UC06 | Search Available Rooms | M2 | Guest | — |
| UC07 | Book Room & Pay Deposit | M2 | Guest | Payment Gateway, Email/SMS |
| UC08 | View Daily Arrival/Departure Dashboard | M2 | Receptionist | — |
| UC09 | Perform Check-In / Check-Out | M2 | Receptionist | — |
| UC10 | Update Room Status | M2 | Receptionist | — |
| UC11 | Browse Menu & Place Food Order | M3 | Guest | — |
| UC12 | Reserve Dining Table | M3 | Guest | — |
| UC13 | View & Update Food Order Status (KOT) | M3 | Service Staff (F&B) | — |
| UC14 | Charge Meal to Guest Room Bill | M3 | Service Staff (F&B) | — |
| UC25 | Manage Table Reservations & Seating | M3 | Service Staff (F&B) | — |
| UC15 | Browse Tours, Itineraries & Weather | M4 | Guest | Weather/Map API |
| UC16 | Book Tour | M4 | Guest | — |
| UC17 | View Tour Manifest (Attendee List) | M4 | Service Staff (Tour Guide) | — |
| UC18 | Submit Rating & Review | M4 | Guest | — |
| UC19 | Moderate Guest Reviews | M4 | Admin | — |
| UC20 | Generate Consolidated Invoice | M5 | Receptionist | — |
| UC21 | Process Final Payment | M5 | Receptionist | Payment Gateway |
| UC22 | View Room Occupancy Dashboard | M5 | Admin (Manager) | — |
| UC23 | View Revenue Dashboard | M5 | Admin (Manager) | — |
| UC24 | Export Monthly Financial Report | M5 | Admin (Manager) | — |

---

## 3. Use Case Relationships (Include / Extend)

| Relationship | Base Use Case | Related Use Case | Mô tả |
|---|---|---|---|
| «include» | UC09 (Check-Out) | UC20 (Generate Consolidated Invoice) | Khi thực hiện Check-Out, hệ thống BẮT BUỘC phải tạo hoá đơn tổng hợp |
| «include» | UC07 (Book Room & Pay Deposit) | Process Online Payment (Payment Gateway) | Đặt phòng luôn yêu cầu thanh toán đặt cọc qua cổng thanh toán |
| «include» | UC21 (Process Final Payment) | Process Payment (Payment Gateway) | Thanh toán cuối luôn yêu cầu xử lý qua cổng thanh toán |
| «include» | UC01 (Register) | Send Email Verification (Email/SMS) | Đăng ký luôn gửi email xác thực |
| «extend» | UC02 (Manage Profile) | UC05 (Request Data Deletion) | Xoá dữ liệu là hành động tuỳ chọn mở rộng từ quản lý hồ sơ |
| «extend» | UC11 (Place Food Order) | UC14 (Charge to Room) | Tính vào phòng là tuỳ chọn khi khách đã check-in |

---

## 4. Chi tiết Use Case Specification

---

### MODULE 1: AUTH, PROFILES & MASTER DATA

---

#### UC01: Register, Verify Email & Login

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC01 |
| **Module** | M1 – Auth, Profiles & Master Data |
| **Primary Actor** | Guest (Customer) |
| **Secondary Actor** | Email/SMS Service (SendGrid / Twilio) |
| **Mô tả** | Guest đăng ký tài khoản mới, xác thực email và đăng nhập vào hệ thống |
| **Trigger** | Guest truy cập trang đăng ký hoặc đăng nhập |
| **Preconditions** | Hệ thống đang hoạt động và có kết nối Internet |
| **Postconditions (Success)** | Tài khoản Guest được tạo, email đã xác thực, Guest đăng nhập thành công |

**Main Success Scenario (Basic Flow):**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Chọn "Register" trên trang chủ |
| 2 | System | Hiển thị form đăng ký (Full Name, Email, Password, Phone) |
| 3 | Guest | Điền thông tin và nhấn "Register" |
| 4 | System | Validate dữ liệu đầu vào (email format, password strength ≥ 8 ký tự) |
| 5 | System | Tạo tài khoản với trạng thái "Pending Verification" |
| 6 | System | Gửi email xác thực chứa link/OTP qua Email/SMS Service «include» |
| 7 | Guest | Mở email và click link xác thực hoặc nhập OTP |
| 8 | System | Xác thực token/OTP, cập nhật trạng thái tài khoản thành "Active" |
| 9 | System | Chuyển hướng Guest đến trang Login |
| 10 | Guest | Nhập Email và Password, nhấn "Login" |
| 11 | System | Xác thực credentials, tạo session/JWT token |
| 12 | System | Chuyển hướng Guest đến Dashboard cá nhân |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF01-1 | Email đã tồn tại (Bước 4) | System hiển thị thông báo "Email already registered", gợi ý "Forgot Password?" |
| AF01-2 | Guest chọn "Forgot Password" | System gửi email reset password qua Email/SMS Service, Guest tạo password mới |
| AF01-3 | Guest đăng nhập bằng Social Login (Google/Facebook) | System xác thực qua OAuth 2.0, tự động tạo/liên kết tài khoản |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF01-1 | Email/SMS Service không khả dụng (Bước 6) | System thông báo lỗi, cho phép retry sau 60 giây |
| EF01-2 | Link xác thực hết hạn (Bước 7) | System thông báo "Link expired", cho phép resend verification email |
| EF01-3 | Sai credentials 5 lần liên tiếp (Bước 11) | System khoá tài khoản tạm thời 15 phút |

**Business Rules:**
- Password phải có tối thiểu 8 ký tự, bao gồm chữ hoa, chữ thường và số
- Link xác thực có hiệu lực trong 24 giờ
- Tuân thủ Decree 356/2025 về thu thập explicit consent khi đăng ký

---

#### UC02: Manage Profile & Upload ID/Passport

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC02 |
| **Module** | M1 – Auth, Profiles & Master Data |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest quản lý thông tin cá nhân và upload giấy tờ tuỳ thân (CMND/Passport) |
| **Trigger** | Guest truy cập trang Profile |
| **Preconditions** | Guest đã đăng nhập thành công |
| **Postconditions (Success)** | Thông tin profile được cập nhật, giấy tờ được lưu trữ mã hoá |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Chọn "My Profile" từ menu |
| 2 | System | Hiển thị thông tin profile hiện tại |
| 3 | Guest | Cập nhật thông tin (Full Name, Phone, Address, DOB, Nationality) |
| 4 | Guest | Upload ảnh CMND/Passport |
| 5 | System | Hiển thị popup yêu cầu **Explicit Consent** (Decree 356/2025, Article 6) |
| 6 | Guest | Đọc và tick đồng ý điều khoản xử lý dữ liệu nhạy cảm |
| 7 | System | Validate file upload (format: JPG/PNG/PDF, max 5MB) |
| 8 | System | Mã hoá (encrypt) ảnh giấy tờ và lưu trữ an toàn |
| 9 | System | Hiển thị thông báo "Profile updated successfully" |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF02-1 | Guest từ chối consent (Bước 6) | System không lưu ảnh giấy tờ, thông báo "ID upload requires consent" |
| AF02-2 | Guest chỉ cập nhật info, không upload ID | System lưu thông tin cơ bản, bỏ qua bước 4-8 |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF02-1 | File upload vượt quá dung lượng (Bước 7) | System thông báo "File size exceeds 5MB limit" |
| EF02-2 | File upload sai định dạng (Bước 7) | System thông báo "Invalid file format. Accepted: JPG, PNG, PDF" |

**Business Rules:**
- Decree 356/2025, Article 4: Dữ liệu CMND/Passport là dữ liệu nhạy cảm (Sensitive Data)
- Decree 356/2025, Article 6: Phải có Explicit Consent trước khi thu thập dữ liệu nhạy cảm
- Dữ liệu giấy tờ phải được mã hoá (encryption at rest)
- «extend» UC05: Guest có thể yêu cầu xoá dữ liệu từ màn hình Profile

---

#### UC03: Manage Staff Accounts & Assign Roles

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC03 |
| **Module** | M1 – Auth, Profiles & Master Data |
| **Primary Actor** | System Manager (Admin) |
| **Mô tả** | Admin quản lý (CRUD) tài khoản nhân viên và phân quyền vai trò |
| **Trigger** | Admin truy cập trang Staff Management |
| **Preconditions** | Admin đã đăng nhập với role "Manager/Admin" |
| **Postconditions (Success)** | Tài khoản nhân viên được tạo/sửa/xoá, role được gán đúng |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Admin | Chọn "Staff Management" từ Admin Dashboard |
| 2 | System | Hiển thị danh sách nhân viên (Name, Email, Role, Status) |
| 3 | Admin | Chọn "Create New Staff Account" |
| 4 | System | Hiển thị form: Full Name, Email, Phone, Role (Receptionist / F&B Staff / Tour Guide / Manager) |
| 5 | Admin | Điền thông tin và gán Role, nhấn "Save" |
| 6 | System | Validate dữ liệu, tạo tài khoản với temporary password |
| 7 | System | Gửi email thông báo tài khoản và temporary password cho nhân viên |
| 8 | System | Cập nhật danh sách nhân viên và hiển thị thông báo thành công |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF03-1 | Admin chọn "Edit" một nhân viên (Bước 3) | System hiển thị form chỉnh sửa, Admin thay đổi thông tin/role |
| AF03-2 | Admin chọn "Deactivate" một nhân viên (Bước 3) | System đổi trạng thái thành "Inactive", vô hiệu hoá quyền đăng nhập |
| AF03-3 | Admin tìm kiếm/lọc nhân viên theo role | System lọc danh sách theo tiêu chí |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF03-1 | Email nhân viên đã tồn tại (Bước 6) | System thông báo "Email already exists in the system" |

---

#### UC04: Manage Master Data (CRUD)

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC04 |
| **Module** | M1 – Auth, Profiles & Master Data |
| **Primary Actor** | System Manager (Admin) |
| **Mô tả** | Admin quản lý dữ liệu chính: Room Categories, Restaurant Menus, Tour Catalogs (CRUD với upload hình ảnh) |
| **Trigger** | Admin truy cập trang Master Data Management |
| **Preconditions** | Admin đã đăng nhập với role "Manager/Admin" |
| **Postconditions (Success)** | Dữ liệu chính được tạo/cập nhật/xoá thành công |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Admin | Chọn loại master data cần quản lý (Room Categories / Menu Items / Tour Catalogs) |
| 2 | System | Hiển thị danh sách items hiện có với phân trang |
| 3 | Admin | Chọn "Create New" |
| 4 | System | Hiển thị form nhập liệu tương ứng: |
| | | **Room Category**: Name, Description, Max Guests, Price/Night, Amenities, Images |
| | | **Menu Item**: Name, Category (Appetizer/Main/Dessert/Drink), Price, Description, Images |
| | | **Tour Catalog**: Title, Itinerary, Duration, Price/Person, Max Participants, Safety Warnings, Insurance Info, Location, Images |
| 5 | Admin | Điền thông tin, upload hình ảnh và nhấn "Save" |
| 6 | System | Validate dữ liệu, lưu vào database |
| 7 | System | Hiển thị thông báo "Item created successfully" |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF04-1 | Admin chọn "Edit" (Bước 3) | System hiển thị form chỉnh sửa với dữ liệu hiện tại |
| AF04-2 | Admin chọn "Delete" (Bước 3) | System yêu cầu xác nhận, thực hiện soft-delete (đánh dấu Inactive) |
| AF04-3 | Admin quản lý Tour Catalog | System bắt buộc nhập Safety Warnings, Insurance Info, Refund Policy (Luật Du lịch 2017) |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF04-1 | Upload ảnh thất bại | System thông báo lỗi, cho phép retry |
| EF04-2 | Dữ liệu bắt buộc bị thiếu | System highlight các trường bắt buộc chưa điền |

**Business Rules:**
- TCVN 4391:2015: Hệ thống resort 5 sao phải hỗ trợ Room Service 24/7, Spa, multiple F&B outlets
- Luật Du lịch 2017, Chương VI: Tour phải hiển thị cảnh báo an toàn, bảo hiểm, chính sách hoàn tiền

---

#### UC05: Request Personal Data Deletion

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC05 |
| **Module** | M1 – Auth, Profiles & Master Data |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest thực thi "Quyền được xoá" (Right to Deletion) – yêu cầu hệ thống xoá/ẩn danh hoá dữ liệu cá nhân sau khi kết thúc lưu trú |
| **Trigger** | Guest nhấn nút "Request Data Deletion" trong Profile |
| **Preconditions** | Guest đã đăng nhập; Guest đã check-out và không còn booking/charge chưa thanh toán |
| **Postconditions (Success)** | Dữ liệu cá nhân Guest được ẩn danh hoá (anonymized); dữ liệu giao dịch được giữ lại ở dạng ẩn danh phục vụ kế toán |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Truy cập "My Profile" → nhấn "Request Data Deletion" |
| 2 | System | Hiển thị thông tin chi tiết: dữ liệu nào sẽ bị xoá, dữ liệu nào được giữ lại (ẩn danh) |
| 3 | System | Yêu cầu Guest xác nhận bằng cách nhập lại password |
| 4 | Guest | Nhập password xác nhận và nhấn "Confirm Deletion" |
| 5 | System | Kiểm tra Guest không còn booking/charge chưa thanh toán |
| 6 | System | Ẩn danh hoá dữ liệu cá nhân (Name → "Anonymous", Email → hash, xoá ảnh ID/Passport) |
| 7 | System | Giữ lại dữ liệu giao dịch (invoice, payment) ở dạng ẩn danh |
| 8 | System | Gửi email xác nhận "Data deletion completed" |
| 9 | System | Đăng xuất Guest và vô hiệu hoá tài khoản |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF05-1 | Guest huỷ yêu cầu (Bước 3) | System quay lại trang Profile, không xoá dữ liệu |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF05-1 | Guest còn booking/charge chưa thanh toán (Bước 5) | System thông báo "Cannot delete data: Outstanding charges exist. Please settle all charges first." |
| EF05-2 | Password xác nhận sai (Bước 4) | System thông báo "Incorrect password", cho phép retry 3 lần |

**Business Rules:**
- Decree 356/2025, Article 5: Guest có quyền yêu cầu xoá dữ liệu cá nhân
- Dữ liệu tài chính/kế toán được giữ lại ở dạng ẩn danh theo quy định pháp luật kế toán

---

### MODULE 2: ROOM RESERVATION & FRONT DESK (CORE 1)

---

#### UC06: Search Available Rooms

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC06 |
| **Module** | M2 – Room Reservation & Front Desk |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest tìm kiếm phòng trống theo ngày nhận/trả phòng, số khách, loại phòng |
| **Trigger** | Guest truy cập trang "Search Rooms" hoặc nhập tiêu chí tìm kiếm trên trang chủ |
| **Preconditions** | Không yêu cầu đăng nhập (public) |
| **Postconditions (Success)** | Danh sách phòng trống phù hợp được hiển thị |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Nhập tiêu chí: Check-in Date, Check-out Date, Number of Guests, Room Type (tuỳ chọn) |
| 2 | Guest | Nhấn "Search" |
| 3 | System | Validate input (check-in < check-out, dates trong tương lai, guests > 0) |
| 4 | System | Truy vấn database: tìm Room Categories có phòng trống cho date range, đủ sức chứa |
| 5 | System | Hiển thị kết quả: Room Category, Price/Night, Total Price, Amenities, Images, Availability count |
| 6 | Guest | Xem chi tiết từng loại phòng, so sánh giá |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF06-1 | Không có phòng trống cho tiêu chí (Bước 4) | System thông báo "No rooms available", gợi ý thay đổi date range hoặc room type |
| AF06-2 | Guest lọc/sắp xếp kết quả (Bước 5) | System cho phép sort theo Price (Low-High, High-Low), filter theo Amenities |

**Business Rules:**
- Hệ thống phải đảm bảo **Strict Concurrency**: phòng đã booked cho date range chồng lấn phải bị loại khỏi kết quả
- Giá hiển thị phải bao gồm thuế VAT (nếu áp dụng)

---

#### UC07: Book Room & Pay Deposit

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC07 |
| **Module** | M2 – Room Reservation & Front Desk |
| **Primary Actor** | Guest (Customer) |
| **Secondary Actor** | Payment Gateway (Stripe/VNPay), Email/SMS Service |
| **Mô tả** | Guest đặt phòng và thanh toán đặt cọc trực tuyến |
| **Trigger** | Guest chọn "Book Now" trên kết quả tìm kiếm phòng |
| **Preconditions** | Guest đã đăng nhập; Phòng còn trống cho date range được chọn |
| **Postconditions (Success)** | Booking được tạo (status: Confirmed); Deposit đã thanh toán; Email xác nhận được gửi |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Chọn Room Category và nhấn "Book Now" |
| 2 | System | Hiển thị trang Booking Summary: Room Category, Check-in/out Dates, Total Nights, Price Breakdown, Deposit Amount |
| 3 | Guest | Xác nhận thông tin, chọn số lượng phòng |
| 4 | System | **Re-validate availability** (concurrency check – double-booking prevention) |
| 5 | System | Tạo booking record tạm (status: "Pending Payment") |
| 6 | System | Redirect Guest đến Payment Gateway «include» |
| 7 | Guest | Nhập thông tin thanh toán (Card/E-wallet) trên Payment Gateway |
| 8 | Payment Gateway | Xử lý thanh toán deposit, trả kết quả về System |
| 9 | System | Nhận payment confirmation, cập nhật booking status → "Confirmed" |
| 10 | System | Gửi Booking Confirmation Email (chứa Booking ID, QR Code) qua Email/SMS Service |
| 11 | System | Hiển thị trang "Booking Confirmed" với chi tiết |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF07-1 | Guest huỷ booking trước khi thanh toán (Bước 3) | System xoá booking tạm, quay lại trang tìm kiếm |
| AF07-2 | Guest huỷ booking > 48h trước check-in | System hoàn tiền 100% deposit qua Payment Gateway |
| AF07-3 | Guest huỷ booking ≤ 48h trước check-in | System thông báo "No refund available per cancellation policy" |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF07-1 | Phòng đã hết trong lúc Guest thanh toán (Bước 4) | System thông báo "Room no longer available", gợi ý phòng khác |
| EF07-2 | Thanh toán thất bại (Bước 8) | System thông báo "Payment failed", cho phép retry hoặc đổi phương thức |
| EF07-3 | Payment Gateway timeout (Bước 8) | System giữ booking Pending 15 phút, sau đó auto-cancel |

**Business Rules:**
- **BR-01 (Concurrency):** Phải kiểm tra double-booking ngay trước khi tạo booking → sử dụng database locking
- **BR-03 (Cancellation):** Hoàn tiền 100% nếu huỷ > 48h trước check-in; 0% nếu ≤ 48h
- Deposit = một phần tổng giá phòng (configurable bởi Admin)

---

#### UC08: View Daily Arrival/Departure Dashboard

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC08 |
| **Module** | M2 – Room Reservation & Front Desk |
| **Primary Actor** | Receptionist (Front Desk) |
| **Mô tả** | Receptionist xem dashboard tổng quan khách đến/đi trong ngày |
| **Trigger** | Receptionist đăng nhập và truy cập Front Desk Dashboard |
| **Preconditions** | Receptionist đã đăng nhập với role "Receptionist" |
| **Postconditions (Success)** | Dashboard hiển thị danh sách arrivals và departures của ngày |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Receptionist | Truy cập "Front Desk Dashboard" |
| 2 | System | Hiển thị dashboard với 2 panel: **Expected Arrivals** (bookings có check-in = today) và **Expected Departures** (bookings có check-out = today) |
| 3 | System | Mỗi item hiển thị: Guest Name, Room Category, Booking ID, Status (Confirmed/Checked-In), Contact Info |
| 4 | Receptionist | Xem chi tiết từng booking, lọc theo trạng thái |
| 5 | Receptionist | Có thể click vào booking để thực hiện Check-In (→ UC09) |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF08-1 | Receptionist chọn ngày khác (Bước 2) | System cập nhật dashboard theo ngày được chọn |
| AF08-2 | Không có arrivals/departures cho ngày (Bước 2) | System hiển thị "No arrivals/departures for this date" |

---

#### UC09: Perform Check-In / Check-Out

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC09 |
| **Module** | M2 – Room Reservation & Front Desk |
| **Primary Actor** | Receptionist (Front Desk) |
| **Mô tả** | Receptionist thực hiện check-in (gán phòng vật lý) cho Guest khi đến và check-out khi Guest rời |
| **Trigger** | Guest đến quầy lễ tân để check-in hoặc check-out |
| **Preconditions** | **Check-In:** Booking status = "Confirmed", deposit đã thanh toán. **Check-Out:** Booking status = "Checked-In" |
| **Postconditions** | **Check-In:** Guest được gán phòng cụ thể, booking status → "Checked-In". **Check-Out:** Guest trả phòng, hoá đơn tổng hợp được tạo, booking status → "Checked-Out" |

**Main Success Scenario – CHECK-IN:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Receptionist | Tìm booking bằng Booking ID hoặc Guest Name |
| 2 | System | Hiển thị chi tiết booking |
| 3 | Receptionist | Xác minh danh tính Guest (CMND/Passport) |
| 4 | System | Thu thập thông tin bắt buộc cho khai báo tạm trú: Full Name, DOB, ID/Passport Number, Nationality (Circular 55/2021/TT-BCA) |
| 5 | Receptionist | Chọn phòng vật lý cụ thể (Room Number) từ danh sách phòng trống của Room Category đã đặt |
| 6 | System | Gán phòng vật lý cho Guest, cập nhật: Booking status → "Checked-In", Room status → "Occupied" |
| 7 | System | Tạo Guest Folio (bảng tổng hợp chi phí) |
| 8 | System | Hiển thị thông báo "Check-In successful. Room [Number] assigned." |

**Main Success Scenario – CHECK-OUT:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Receptionist | Tìm booking đang Checked-In bằng Room Number hoặc Guest Name |
| 2 | System | Kiểm tra tất cả charges chưa thanh toán (Food Orders, Tour Bookings) |
| 3 | System | «include» UC20: Tự động tạo Consolidated Invoice |
| 4 | System | Hiển thị Consolidated Invoice (Room Cost + Food Orders + Tour Bookings) |
| 5 | Receptionist | Xác nhận invoice với Guest |
| 6 | Receptionist | Thực hiện thanh toán cuối (→ UC21) |
| 7 | System | Cập nhật: Booking status → "Checked-Out", Room status → "Needs Cleaning" |
| 8 | System | Gửi Digital Invoice qua email cho Guest |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF09-1 | Guest check-in sớm (trước 14:00) | Receptionist kiểm tra phòng sẵn có, có thể cho phép early check-in hoặc giữ hành lý |
| AF09-2 | Guest check-out muộn (sau 12:00) | System tính phụ phí late check-out, thêm vào invoice |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF09-1 | Guest còn charges chưa thanh toán khi check-out (Bước 2) | System không cho phép check-out, hiển thị danh sách charges cần thanh toán (BR-02) |
| EF09-2 | Không có phòng vật lý trống của loại đã đặt (Bước 5) | Receptionist upgrade Guest sang Room Category cao hơn (nếu có) |

**Business Rules:**
- **BR-02 (Consolidated Billing):** Guest KHÔNG THỂ check-out khi còn food orders hoặc tour bookings chưa thanh toán
- **Luật Cư trú 2020 & Circular 55/2021:** Check-in phải thu thập Full Name, DOB, ID/Passport, Nationality để khai báo tạm trú
- **AHLEI Guest Cycle:** Room state: Vacant/Clean → Occupied/Clean → Occupied/Dirty → Vacant/Dirty → Vacant/Clean

---

#### UC10: Update Room Status

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC10 |
| **Module** | M2 – Room Reservation & Front Desk |
| **Primary Actor** | Receptionist (Front Desk) |
| **Mô tả** | Receptionist cập nhật trạng thái phòng vật lý |
| **Trigger** | Receptionist cần thay đổi trạng thái phòng (sau housekeeping, bảo trì, v.v.) |
| **Preconditions** | Receptionist đã đăng nhập |
| **Postconditions (Success)** | Trạng thái phòng được cập nhật chính xác |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Receptionist | Truy cập "Room Status Board" |
| 2 | System | Hiển thị floor plan / grid tất cả phòng với trạng thái hiện tại (mã màu) |
| 3 | Receptionist | Chọn một phòng cụ thể |
| 4 | System | Hiển thị chi tiết phòng và dropdown trạng thái |
| 5 | Receptionist | Chọn trạng thái mới: Available (Vacant/Clean) / Occupied / Needs Cleaning / Under Maintenance |
| 6 | System | Validate chuyển trạng thái hợp lệ (state machine) |
| 7 | System | Cập nhật trạng thái và timestamp |

**Business Rules:**
- Room State Machine (AHLEI): `Vacant/Clean` → `Occupied` → `Needs Cleaning` → `Vacant/Clean`; bất kỳ → `Under Maintenance` → `Vacant/Clean`
- Phòng "Under Maintenance" không hiển thị trong kết quả tìm kiếm (UC06)

---

### MODULE 3: RESTAURANT POS & ROOM SERVICE (CORE 2)

---

#### UC11: Browse Menu & Place Food Order

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC11 |
| **Module** | M3 – Restaurant POS & Room Service |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest (đã check-in) duyệt menu nhà hàng và đặt đồ ăn giao đến phòng |
| **Trigger** | Guest truy cập "Room Service" hoặc "Restaurant Menu" |
| **Preconditions** | Guest đã check-in (Booking status = "Checked-In") |
| **Postconditions (Success)** | Food order được tạo, KOT record được sinh ra với status "Pending" |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Truy cập "Room Service Menu" từ trong phòng (web portal) |
| 2 | System | Hiển thị menu nhà hàng theo category (Appetizer, Main Course, Dessert, Drinks), kèm ảnh, giá, mô tả |
| 3 | Guest | Chọn món ăn, điều chỉnh số lượng, thêm ghi chú đặc biệt (dị ứng, preferences) |
| 4 | Guest | Xem giỏ hàng (Cart) với tổng tiền |
| 5 | Guest | Nhấn "Place Order", chọn phương thức: "Deliver to Room" hoặc "Dine-in" |
| 6 | System | Tạo Food Order record + KOT (Kitchen Order Ticket) với status = "Pending" |
| 7 | System | Hiển thị "Order placed successfully. Order #[ID]. Estimated delivery: [time]" |
| 8 | System | Đẩy thông báo real-time đến Kitchen Dashboard (UC13) |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF11-1 | Guest chọn "Dine-in" (Bước 5) | System yêu cầu chọn thời gian và bàn (hoặc liên kết UC12) |
| AF11-2 | Menu item hết hàng (out of stock) (Bước 3) | System hiển thị "Currently unavailable", không cho phép thêm vào cart |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF11-1 | Guest chưa check-in | System thông báo "Room Service is only available for checked-in guests" |

**Business Rules:**
- KOT workflow (Reference 6): Order → Pending → Preparing → Served
- Mỗi food order phải liên kết với Room Booking ID của Guest (Charge-to-Room concept)
- «extend» UC14: Cost có thể tính vào room bill

---

#### UC12: Reserve Dining Table

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC12 |
| **Module** | M3 – Restaurant POS & Room Service |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest đặt bàn ăn tại nhà hàng cho ngày, giờ và số lượng khách cụ thể |
| **Trigger** | Guest truy cập "Reserve Table" |
| **Preconditions** | Guest đã đăng nhập |
| **Postconditions (Success)** | Table reservation được tạo thành công |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Chọn "Reserve Table" |
| 2 | System | Hiển thị form: Date, Time Slot, Party Size |
| 3 | Guest | Chọn ngày, giờ, số khách |
| 4 | System | Kiểm tra bàn trống phù hợp (capacity ≥ party size, không trùng time slot) |
| 5 | System | Hiển thị danh sách bàn khả dụng |
| 6 | Guest | Chọn bàn và nhấn "Confirm Reservation" |
| 7 | System | Tạo reservation record, hiển thị confirmation |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF12-1 | Không có bàn trống (Bước 4) | System thông báo "No tables available", gợi ý time slot khác |
| AF12-2 | Guest huỷ reservation | System cập nhật trạng thái reservation → "Cancelled" |

**Business Rules:**
- **BR-01 (Concurrency):** Một bàn KHÔNG THỂ được đặt bởi 2 Guest cho cùng time slot

---

#### UC13: View & Update Food Order Status (KOT)

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC13 |
| **Module** | M3 – Restaurant POS & Room Service |
| **Primary Actor** | Service Staff (F&B) |
| **Mô tả** | F&B Staff xem danh sách real-time food orders và cập nhật trạng thái KOT |
| **Trigger** | F&B Staff truy cập Kitchen Dashboard |
| **Preconditions** | F&B Staff đã đăng nhập với role "F&B Staff" |
| **Postconditions (Success)** | Trạng thái KOT được cập nhật, Guest được thông báo |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | F&B Staff | Truy cập "Kitchen Dashboard" |
| 2 | System | Hiển thị danh sách real-time food orders, sắp xếp theo thời gian (mới nhất trên cùng), grouped by status |
| 3 | System | Mỗi order hiển thị: Order #, Room Number, Items, Quantity, Special Notes, Status, Time Elapsed |
| 4 | F&B Staff | Chọn một order có status "Pending" |
| 5 | F&B Staff | Cập nhật status → "Cooking" (bắt đầu chế biến) |
| 6 | System | Cập nhật KOT record, gửi notification real-time cho Guest |
| 7 | F&B Staff | Khi hoàn thành, cập nhật status → "Delivered" |
| 8 | System | Cập nhật KOT record, ghi nhận thời gian hoàn thành |

**Business Rules:**
- KOT State Machine: `Pending` → `Cooking` → `Delivered`; hoặc `Pending` → `Cancelled`
- Dashboard phải cập nhật real-time (WebSocket/SSE)

---

#### UC14: Charge Meal to Guest Room Bill

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC14 |
| **Module** | M3 – Restaurant POS & Room Service |
| **Primary Actor** | Service Staff (F&B) |
| **Mô tả** | F&B Staff tính chi phí bữa ăn vào hoá đơn phòng của Guest (Charge-to-Room / Folio Integration) |
| **Trigger** | Food order được giao thành công (status = "Delivered") |
| **Preconditions** | Guest đã check-in; Food order status = "Delivered" |
| **Postconditions (Success)** | Chi phí food order được gắn vào Guest Folio (liên kết Food_Order_ID → Room_Booking_ID) |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | F&B Staff | Trên Kitchen Dashboard, chọn order đã Delivered |
| 2 | System | Hiển thị chi tiết order: Items, Total Amount, Guest Room Number |
| 3 | F&B Staff | Nhấn "Charge to Room" |
| 4 | System | Xác minh Guest đang check-in tại phòng tương ứng |
| 5 | System | Tạo record trong Guest Folio: liên kết Food_Order_ID với Room_Booking_ID |
| 6 | System | Đánh dấu Food Order payment_method = "Charge to Room", payment_status = "Pending" |
| 7 | System | Hiển thị "Charged [Amount] to Room [Number] successfully" |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF14-1 | Guest đã check-out (Bước 4) | System thông báo "Guest has checked out. Cannot charge to room. Process direct payment." |

**Business Rules:**
- Charge-to-Room concept (Reference 7): Guest Folio table phải liên kết Food_Order_ID với Room_Booking_ID
- Khoản charge này sẽ xuất hiện trong Consolidated Invoice khi check-out (UC20)

---

#### UC25: Manage Table Reservations & Seating

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC25 |
| **Module** | M3 – Restaurant POS & Room Service |
| **Primary Actor** | Service Staff (F&B / Hostess) |
| **Secondary Actor(s)** | Guest (Customer) |
| **Mô tả** | F&B Staff theo dõi danh sách đặt bàn theo ngày/khung giờ, tiếp đón và xếp chỗ cho khách (`CONFIRMED` $\rightarrow$ `SEATED`), giải phóng bàn sau khi dùng bữa xong (`SEATED` $\rightarrow$ `COMPLETED`), hoặc xử lý khách vắng mặt (`NO_SHOW`) / hủy đặt (`CANCELLED`) |
| **Trigger** | F&B Staff mở "Table Reservation Board" tại quầy lễ tân nhà hàng hoặc khách đến nhận bàn |
| **Preconditions** | F&B Staff đã đăng nhập vào hệ thống với role `Service Staff` (F&B) |
| **Postconditions (Success)** | Trạng thái đặt bàn trong bảng `dat_ban` được cập nhật chính xác (`SEATED`, `COMPLETED`, `CANCELLED`, `NO_SHOW`); cột sinh `active_slot` tự động quản lý việc giữ chỗ hoặc giải phóng bàn cho hệ thống |

**Main Success Scenario – PHẦN A: TIẾP ĐÓN & XẾP BÀN (GUEST ARRIVAL & SEATING):**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | F&B Staff | Mở màn hình "Table Reservation & Hostess Board" |
| 2 | System | Hiển thị danh sách các lượt đặt bàn trong ngày, mặc định lọc theo ngày hiện tại (`reservation_date = today`) và sắp xếp theo khung giờ (`slot_start`) |
| 3 | F&B Staff | Khách đến nhà hàng xưng tên (`contact_name`) hoặc cung cấp số điện thoại (`contact_phone`) |
| 4 | F&B Staff | Tìm kiếm lượt đặt bàn trên danh sách theo Tên / SĐT / Mã đặt bàn |
| 5 | System | Hiển thị chi tiết lượt đặt bàn: Khách hàng, số khách (`party_size`), bàn ăn được chỉ định (`ban_an_id`, `table_number`, `zone`), khung giờ (`slot_start` - `slot_end`), ghi chú (`note`), và thông tin phòng (`dat_phong_id` nếu là khách lưu trú) |
| 6 | F&B Staff | Hướng dẫn khách đến bàn ăn tương ứng và nhấn nút **"Seat Guest / Vào bàn"** |
| 7 | System | Kiểm tra tính hợp lệ và cập nhật trạng thái đặt bàn: `status` chuyển từ `CONFIRMED` $\rightarrow$ `SEATED` |
| 8 | System | Ghi nhận thời gian khách vào bàn thực tế và cập nhật sơ đồ bàn ăn hiển thị bàn ở trạng thái "Đang phục vụ / Occupied" |

**Main Success Scenario – PHẦN B: HOÀN TẤT BỮA ĂN & GIẢI PHÓNG BÀN (TABLE RELEASE):**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | F&B Staff | Khách hoàn tất bữa ăn và rời khỏi nhà hàng |
| 2 | F&B Staff | Chọn lượt đặt bàn đang ở trạng thái `SEATED` trên sơ đồ bàn ăn |
| 3 | F&B Staff | Nhấn nút **"Complete / Hoàn tất & Trả bàn"** |
| 4 | System | Cập nhật `dat_ban.status` chuyển từ `SEATED` $\rightarrow$ `COMPLETED` |
| 5 | System | Cập nhật trạng thái bàn trên sơ đồ sang "Cần dọn dẹp / Sẵn sàng" để đón lượt khách tiếp theo |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF25-1 | **Khách vắng mặt (No-Show):** Quá 30 phút kể từ `slot_start` mà khách không đến và không liên lạc được | F&B Staff chọn lượt đặt bàn và nhấn **"Mark as No-Show"**. System cập nhật `status = 'NO_SHOW'`. Cột sinh `active_slot` tự động chuyển thành `NULL`, giải phóng slot bàn và cho phép khách khác đặt lại bàn này (thỏa mãn `uq_dat_ban_slot`) |
| AF25-2 | **Khách hủy đặt bàn trước:** Khách gọi điện đến nhà hàng yêu cầu hủy đặt bàn | F&B Staff xác minh thông tin và chọn **"Cancel Reservation"**. System cập nhật `status = 'CANCELLED'`. Cột sinh `active_slot` tự động chuyển thành `NULL`, bàn được giải phóng ngay lập tức |
| AF25-3 | **Điều chuyển / Đổi bàn ăn (Table Change):** Khách muốn đổi sang bàn khác (ví dụ: đổi từ khu vực Indoor sang Terrace/Poolside) | F&B Staff chọn đổi bàn; System kiểm tra các bàn trống trong cùng khung giờ `slot_start` - `slot_end` có sức chứa phù hợp (`capacity >= party_size`); F&B Staff chọn bàn mới và nhấn xác nhận; System cập nhật `ban_an_id` mới |
| AF25-4 | **Tiếp đón khách vãng lai (Walk-in Guests):** Khách đến trực tiếp không đặt trước | F&B Staff kiểm tra danh sách bàn trống trong khung giờ hiện tại; Tạo nhanh một bản ghi `dat_ban` với thông tin khách và chuyển thẳng sang trạng thái `SEATED` |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF25-1 | Bàn được chỉ định vẫn chưa sẵn sàng (khách ca trước rời muộn hoặc đang dọn dẹp) | System hiển thị cảnh báo; F&B Staff có thể mời khách ngồi tạm tại quầy Bar/Lounge trong lúc hoàn tất bàn hoặc thực hiện điều chuyển sang bàn trống tương đương (AF25-3) |
| EF25-2 | Số lượng khách thực tế vượt quá sức chứa bàn (`actual guests > ban_an.capacity`) | F&B Staff thực hiện ghép bàn phụ hoặc điều chuyển cả đoàn sang bàn có sức chứa lớn hơn trên hệ thống |

**Business Rules:**
- **BR-01 (Strict Table Concurrency):** Ràng buộc `uq_dat_ban_slot UNIQUE (ban_an_id, reservation_date, slot_start, active_slot)` đảm bảo tuyệt đối không có 2 lượt đặt hoạt động (`active_slot = 'Y'`) trùng bàn và trùng khung giờ.
- **Reservation Lifecycle State Machine:** 
  - Vòng đời thành công: `CONFIRMED` $\rightarrow$ `SEATED` $\rightarrow$ `COMPLETED`.
  - Vòng đời hủy/không đến: `CONFIRMED` $\rightarrow$ `CANCELLED` hoặc `NO_SHOW`.
- **No-Show Policy:** Bàn được bảo lưu tối đa 30 phút sau thời gian bắt đầu (`slot_start`). Sau 30 phút nhân viên có quyền đánh dấu `NO_SHOW` để đón khách vãng lai.
- **Folio Cross-Check:** Nếu đơn đặt bàn có liên kết `dat_phong_id` (khách lưu trú tại resort), hệ thống hỗ trợ nhân viên đối soát số phòng khi khách gọi món ăn (phục vụ liên kết trực tiếp với UC14 Charge to Room).

---

### MODULE 4: TOUR BOOKING & FEEDBACK SYSTEM

---

#### UC15: Browse Tours, Itineraries & Weather

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC15 |
| **Module** | M4 – Tour Booking & Feedback |
| **Primary Actor** | Guest (Customer) |
| **Secondary Actor** | Weather/Map API (OpenWeather / Google Maps) |
| **Mô tả** | Guest duyệt danh sách tour/activity, xem lịch trình, dự báo thời tiết và bản đồ |
| **Trigger** | Guest truy cập "Tours & Activities" |
| **Preconditions** | Không yêu cầu đăng nhập (public) |
| **Postconditions (Success)** | Guest xem được thông tin tour kèm dự báo thời tiết |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Truy cập "Tours & Activities" |
| 2 | System | Hiển thị danh sách tours với: Title, Duration, Price/Person, Thumbnail, Rating |
| 3 | Guest | Chọn một tour để xem chi tiết |
| 4 | System | Hiển thị: Itinerary, Safety Warnings, Insurance Info, Refund Policy, Images |
| 5 | System | Gọi Weather/Map API «include»: hiển thị dự báo thời tiết 7 ngày tại location tour |
| 6 | System | Hiển thị bản đồ tương tác (Google Maps) với location tour |
| 7 | Guest | Xem reviews/ratings từ Guest khác (nếu có) |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF15-1 | Guest lọc tour theo category, price range, date | System lọc và hiển thị kết quả phù hợp |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF15-1 | Weather/Map API không khả dụng (Bước 5) | System hiển thị "Weather data temporarily unavailable", vẫn cho phép xem tour |

**Business Rules:**
- Luật Du lịch 2017, Chương VI: Tour phải hiển thị Safety Warnings, Insurance Inclusions, Refund Policy

---

#### UC16: Book Tour

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC16 |
| **Module** | M4 – Tour Booking & Feedback |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest đặt tour cho ngày cụ thể và chỉ định số người tham gia |
| **Trigger** | Guest nhấn "Book This Tour" trên trang chi tiết tour |
| **Preconditions** | Guest đã đăng nhập; Tour còn chỗ cho ngày được chọn |
| **Postconditions (Success)** | Tour booking được tạo; chi phí được gắn vào Guest Folio (nếu đã check-in) |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Nhấn "Book This Tour" |
| 2 | System | Hiển thị form: Tour Date, Number of Participants |
| 3 | Guest | Chọn ngày, nhập số người tham gia |
| 4 | System | Kiểm tra: remaining slots ≥ số người yêu cầu |
| 5 | System | Hiển thị Booking Summary: Tour Name, Date, Participants, Total Price |
| 6 | Guest | Xác nhận và nhấn "Confirm Booking" |
| 7 | System | Tạo Tour Booking record |
| 8 | System | Nếu Guest đã check-in: gắn tour cost vào Guest Folio (Charge-to-Room) |
| 9 | System | Gửi QR Code Ticket qua Email/SMS |
| 10 | System | Hiển thị "Tour booked successfully" |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF16-1 | Tour đã đầy cho ngày đó (Bước 4) | System thông báo "Tour fully booked", gợi ý ngày khác |
| AF16-2 | Guest chưa check-in | System yêu cầu thanh toán trực tiếp thay vì Charge-to-Room |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF16-1 | Tour bị huỷ bởi Admin | System thông báo khách, xử lý hoàn tiền |

---

#### UC17: View Tour Manifest (Attendee List)

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC17 |
| **Module** | M4 – Tour Booking & Feedback |
| **Primary Actor** | Service Staff (Tour Guide) |
| **Mô tả** | Tour Guide xem danh sách khách tham gia cho tour được gán hôm nay |
| **Trigger** | Tour Guide truy cập "My Tours Today" |
| **Preconditions** | Tour Guide đã đăng nhập; có tour được gán cho ngày hôm nay |
| **Postconditions (Success)** | Tour Guide xem được danh sách đầy đủ attendees |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Tour Guide | Truy cập "My Tours Today" |
| 2 | System | Hiển thị danh sách tours được gán cho hôm nay |
| 3 | Tour Guide | Chọn một tour cụ thể |
| 4 | System | Hiển thị Tour Manifest: Tour Name, Time, Location, và danh sách Attendees (Guest Name, Room Number, Number of Participants, Contact, QR Ticket Status) |
| 5 | Tour Guide | Có thể đánh dấu attendance (check-in khách) |

---

#### UC18: Submit Rating & Review

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC18 |
| **Module** | M4 – Tour Booking & Feedback |
| **Primary Actor** | Guest (Customer) |
| **Mô tả** | Guest gửi đánh giá (5-star rating + written review) sau khi check-out hoặc hoàn thành tour |
| **Trigger** | Guest truy cập "My Bookings" và chọn "Write a Review" |
| **Preconditions** | Guest đã check-out hoặc đã hoàn thành tour |
| **Postconditions (Success)** | Review được lưu, hiển thị trên public portal (chờ moderation) |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Guest | Truy cập "My Bookings" → chọn booking/tour đã hoàn thành |
| 2 | System | Hiển thị form review: Star Rating (1-5), Written Review (text area), Optional Photos |
| 3 | Guest | Chọn rating, viết review, upload ảnh (tuỳ chọn) |
| 4 | Guest | Nhấn "Submit Review" |
| 5 | System | Validate (rating: 1-5, review text: min 10 chars, max 2000 chars) |
| 6 | System | Lưu review với status = "Visible" (hiển thị mặc định) |
| 7 | System | Hiển thị "Thank you for your review!" |

**Alternative Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| AF18-1 | Guest đã review rồi | System hiển thị review hiện tại, cho phép "Edit Review" |

---

#### UC19: Moderate Guest Reviews

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC19 |
| **Module** | M4 – Tour Booking & Feedback |
| **Primary Actor** | System Manager (Admin) |
| **Mô tả** | Admin kiểm duyệt reviews của Guest (Ẩn/Hiện) trên public portal |
| **Trigger** | Admin truy cập "Review Management" |
| **Preconditions** | Admin đã đăng nhập với role "Manager/Admin" |
| **Postconditions (Success)** | Trạng thái review được cập nhật (Visible/Hidden) |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Admin | Truy cập "Review Management" |
| 2 | System | Hiển thị danh sách reviews: Guest Name, Rating, Review Text, Date, Status (Visible/Hidden) |
| 3 | Admin | Lọc reviews (theo rating, date, status, service type) |
| 4 | Admin | Chọn một review |
| 5 | Admin | Nhấn "Hide" hoặc "Display" |
| 6 | System | Cập nhật trạng thái review |
| 7 | System | Review bị ẩn không còn hiển thị trên public portal |

---

### MODULE 5: CONSOLIDATED BILLING & DASHBOARDS

---

#### UC20: Generate Consolidated Invoice

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC20 |
| **Module** | M5 – Consolidated Billing & Dashboards |
| **Primary Actor** | Receptionist (Front Desk) |
| **Mô tả** | Hệ thống tự động tạo Hoá đơn Tổng hợp khi Check-Out, tổng hợp: Room Cost + Food Orders + Tour Bookings |
| **Trigger** | «include» từ UC09 (Check-Out) hoặc Receptionist yêu cầu xem Preview Invoice |
| **Preconditions** | Guest đang Checked-In; có Guest Folio record |
| **Postconditions (Success)** | Consolidated Invoice được tạo với đầy đủ line items |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | System | Nhận trigger từ UC09 (Check-Out) |
| 2 | System | Truy vấn Guest Folio: tổng hợp tất cả charges liên quan đến Room_Booking_ID |
| 3 | System | Tính toán các line items: |
| | | **Room Charges**: Room Category × Number of Nights × Price/Night |
| | | **F&B Charges**: Tổng hợp tất cả Food Orders chưa thanh toán (Charge-to-Room) |
| | | **Tour Charges**: Tổng hợp tất cả Tour Bookings chưa thanh toán |
| | | **Other Charges**: Late check-out fee, minibar, v.v. (nếu có) |
| 4 | System | Trừ Deposit đã thanh toán |
| 5 | System | Tính thuế VAT và tổng cuối (Grand Total) |
| 6 | System | Tạo Invoice record với trạng thái "Unpaid" |
| 7 | System | Hiển thị Consolidated Invoice cho Receptionist |

**Business Rules:**
- **BR-02:** Guest KHÔNG THỂ check-out nếu còn charges chưa settle
- **USALI (Reference 8):** Phân loại revenue: Rooms Revenue, F&B Revenue, Minor Operated Departments (Tours)
- Invoice phải hiển thị rõ từng line item để Guest xác nhận

---

#### UC21: Process Final Payment

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC21 |
| **Module** | M5 – Consolidated Billing & Dashboards |
| **Primary Actor** | Receptionist (Front Desk) |
| **Secondary Actor** | Payment Gateway (Stripe / VNPay) |
| **Mô tả** | Receptionist xử lý thanh toán cuối cho Consolidated Invoice |
| **Trigger** | UC20 đã tạo xong Consolidated Invoice |
| **Preconditions** | Consolidated Invoice tồn tại với status = "Unpaid" |
| **Postconditions (Success)** | Invoice status → "Paid"; Digital Invoice gửi cho Guest |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Receptionist | Xem Consolidated Invoice (từ UC20) |
| 2 | Receptionist | Chọn phương thức thanh toán: Cash / Credit Card / E-wallet |
| 3a | *(Cash)* | Receptionist nhận tiền mặt, nhấn "Mark as Paid" |
| 3b | *(Credit/E-wallet)* | System redirect đến Payment Gateway «include» để xử lý |
| 4 | System | Nhận payment confirmation |
| 5 | System | Cập nhật Invoice status → "Paid", ghi nhận payment method và timestamp |
| 6 | System | Cập nhật tất cả Food Orders và Tour Bookings liên quan → payment_status = "Paid" |
| 7 | System | Gửi Digital Invoice cho Guest qua Email |

**Exception Flows:**

| ID | Điều kiện | Hành động |
|---|---|---|
| EF21-1 | Thanh toán thẻ thất bại (Bước 3b) | System thông báo lỗi, cho phép retry hoặc đổi phương thức |
| EF21-2 | Guest dispute một charge | Receptionist điều chỉnh invoice, áp dụng discount nếu cần, resubmit |

---

#### UC22: View Room Occupancy Dashboard

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC22 |
| **Module** | M5 – Consolidated Billing & Dashboards |
| **Primary Actor** | System Manager (Admin / Manager) |
| **Mô tả** | Manager xem dashboard trực quan thể hiện "Room Occupancy Rate" (%) trong tháng hiện tại |
| **Trigger** | Manager truy cập "Management Dashboard" |
| **Preconditions** | Manager đã đăng nhập với role "Manager/Admin" |
| **Postconditions (Success)** | Dashboard hiển thị biểu đồ occupancy rate |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Manager | Truy cập "Occupancy Dashboard" |
| 2 | System | Truy vấn: (Số phòng Occupied / Tổng số phòng) × 100% cho mỗi ngày trong tháng |
| 3 | System | Hiển thị biểu đồ: Line chart theo ngày, Bar chart theo Room Category |
| 4 | System | Hiển thị KPIs: Average Occupancy Rate, Peak Day, Lowest Day |
| 5 | Manager | Có thể lọc theo tháng, Room Category |

**Business Rules:**
- Night Audit Process (Reference 9): Occupancy rate được tính cuối mỗi ngày
- Công thức: Occupancy Rate = (Rooms Sold / Rooms Available) × 100%

---

#### UC23: View Revenue Dashboard

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC23 |
| **Module** | M5 – Consolidated Billing & Dashboards |
| **Primary Actor** | System Manager (Admin / Manager) |
| **Mô tả** | Manager xem dashboard phân tích doanh thu theo nguồn: Rooms vs. F&B vs. Tours |
| **Trigger** | Manager truy cập "Revenue Dashboard" |
| **Preconditions** | Manager đã đăng nhập với role "Manager/Admin" |
| **Postconditions (Success)** | Dashboard hiển thị biểu đồ phân tích doanh thu |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Manager | Truy cập "Revenue Dashboard" |
| 2 | System | Truy vấn tổng doanh thu từ invoices đã "Paid", phân loại theo operating department |
| 3 | System | Hiển thị: |
| | | **Pie Chart**: Tỷ lệ doanh thu Rooms / F&B / Tours |
| | | **Bar Chart**: Doanh thu theo tháng, grouped by source |
| | | **Line Chart**: Xu hướng doanh thu theo thời gian |
| 4 | System | Hiển thị KPIs: Total Revenue, Revenue per Available Room (RevPAR), Average Daily Rate (ADR) |
| 5 | Manager | Lọc theo date range, department |

**Business Rules:**
- USALI (Reference 8): Phân loại đúng theo Operating Departments: Rooms Revenue, F&B Revenue, Minor Operated Departments (Tours/Activities)

---

#### UC24: Export Monthly Financial Report

| Thuộc tính | Chi tiết |
|---|---|
| **UC ID** | UC24 |
| **Module** | M5 – Consolidated Billing & Dashboards |
| **Primary Actor** | System Manager (Admin / Manager) |
| **Mô tả** | Manager xuất báo cáo tài chính hàng tháng sang định dạng Excel hoặc PDF |
| **Trigger** | Manager nhấn "Export Report" trên Dashboard |
| **Preconditions** | Manager đã đăng nhập; Dữ liệu revenue tồn tại cho tháng được chọn |
| **Postconditions (Success)** | File báo cáo (Excel/PDF) được tải xuống thành công |

**Main Success Scenario:**

| Bước | Actor | Hành động |
|---|---|---|
| 1 | Manager | Truy cập Dashboard (UC22 hoặc UC23) |
| 2 | Manager | Chọn tháng/period cần xuất báo cáo |
| 3 | Manager | Chọn format: Excel (.xlsx) hoặc PDF |
| 4 | Manager | Nhấn "Export Report" |
| 5 | System | Generate report với các sections: |
| | | **Summary**: Total Revenue, Occupancy Rate, ADR, RevPAR |
| | | **Room Revenue Detail**: By category, by day |
| | | **F&B Revenue Detail**: By outlet, by category |
| | | **Tour Revenue Detail**: By tour type |
| | | **Outstanding Charges**: Unpaid invoices (nếu có) |
| 6 | System | Trigger download file cho Manager |
| 7 | System | Hiển thị "Report exported successfully" |

**Business Rules:**
- Night Audit (Reference 9): Daily closing finalizes dữ liệu trước khi xuất báo cáo
- Report phải tuân thủ chuẩn USALI

---

## 5. Traceability Matrix (Use Case → Business Rules)

| Business Rule | Mã | Áp dụng cho UC |
|---|---|---|
| Double-Booking Prevention | BR-01 | UC06, UC07, UC12 |
| Consolidated Billing Constraint | BR-02 | UC09, UC14, UC20, UC21 |
| Cancellation Policy (48h) | BR-03 | UC07 |
| Decree 356/2025 (Data Protection) | BR-04 | UC01, UC02, UC05 |
| Luật Cư trú 2020 / Circular 55/2021 | BR-05 | UC09 |
| Luật Du lịch 2017 | BR-06 | UC04, UC15 |
| AHLEI Guest Cycle | BR-07 | UC09, UC10 |
| KOT Workflow | BR-08 | UC11, UC13 |
| Charge-to-Room (Folio) | BR-09 | UC14, UC20 |
| USALI Revenue Classification | BR-10 | UC20, UC22, UC23, UC24 |
| Night Audit Process | BR-11 | UC22, UC24 |
| TCVN 4391:2015 (Resort Standards) | BR-12 | UC04 (Master Data) |

---

## 6. Non-Functional Requirements (Cross-cutting)

| NFR ID | Yêu cầu | Áp dụng cho UC |
|---|---|---|
| NFR-01 | **Performance**: Trang search phải trả kết quả trong ≤ 3 giây | UC06 |
| NFR-02 | **Concurrency**: Database phải hỗ trợ pessimistic/optimistic locking cho booking | UC07, UC12 |
| NFR-03 | **Security**: Dữ liệu nhạy cảm (Passport) phải được mã hoá AES-256 | UC02, UC05 |
| NFR-04 | **Availability**: Payment Gateway timeout = 30 giây, retry tối đa 3 lần | UC07, UC21 |
| NFR-05 | **Real-time**: Kitchen Dashboard phải cập nhật real-time (< 2 giây latency) | UC13 |
| NFR-06 | **Usability**: Responsive design, hỗ trợ mobile browser | Tất cả |
| NFR-07 | **Audit Trail**: Mọi thao tác CRUD và financial transaction phải ghi log | Tất cả |

---

*— Hết tài liệu —*
*Document Code: SWP391-HOS-02-UCS | Version 1.0*
