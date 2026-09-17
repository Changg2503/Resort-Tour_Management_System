# Main Flow Specification

**Document Code:** MF-SWP391-HOS-02  
**Project:** PhucNguyen Resort & Tour Hub (Integrated Hospitality Management System)  
**Version:** 1.0  
**Date:** 2026-09-16  
**Source:** Phân tích từ BR-SWP391-HOS-02 & UCS-SWP391-HOS-02  

---

## Tổng quan

Dựa trên phân tích 21 Business Rules và 24 Use Cases, hệ thống được tổ chức thành **5 Main Flow** tương ứng với 5 Module. Mỗi flow mô tả luồng nghiệp vụ chính (happy path), các business rules áp dụng tại từng bước, và các luồng ngoại lệ (exception flows).

---

## Main Flow 1: Authentication, Profile & Master Data Management

**Module:** M1 – Auth, Profiles & Master Data  
**Primary Actor:** Guest, Admin  
**Related UC:** UC01, UC02, UC03, UC04, UC05  
**Related BR:** BR-14, BR-15, BR-16, BR-19  

### 1.1. Flow: Guest Registration & Login (UC01)

```
[Start] → Guest truy cập trang Register
      → Nhập Email, Password, Họ tên
      → System gửi email xác thực qua Email/SMS API
      → Guest xác nhận email
      → Tài khoản được kích hoạt
      → Guest đăng nhập → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest nhập thông tin đăng ký | — |
| 2 | System validate email unique | — |
| 3 | System gửi verification email | External: Email/SMS API |
| 4 | Guest verify email → account activated | — |
| 5 | Guest login với email + password | — |

**Exception Flow:**
- E1.1: Email đã tồn tại → Thông báo lỗi, yêu cầu email khác
- E1.2: Email verification hết hạn → Cho phép gửi lại
- E1.3: Sai mật khẩu → Thông báo lỗi, giới hạn số lần thử

---

### 1.2. Flow: Profile & ID/Passport Upload (UC02)

```
[Start] → Guest truy cập Profile
      → Cập nhật thông tin cá nhân
      → Chọn upload ID/Passport
      → ⚠️ System hiển thị Consent Form (BR-15)
      → Guest tick checkbox đồng ý
      → System ghi nhận consent_timestamp
      → 🔒 System mã hóa dữ liệu nhạy cảm (BR-14)
      → Lưu vào database (encrypted) → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest mở trang Profile | — |
| 2 | Guest upload ảnh ID/Passport | — |
| 3 | System hiển thị explicit consent form | **BR-15**: Explicit Consent (Decree 356/2025, Art. 6) |
| 4 | Guest đồng ý → system ghi `consent_given=true`, `consent_timestamp` | **BR-15** |
| 5 | System encrypt passport_number, id_number bằng AES-256 | **BR-14**: Personal Data Encryption (Decree 356/2025, Art. 4) |
| 6 | Lưu encrypted data vào `Guest_Profile` | **BR-14** |

**Exception Flow:**
- E2.1: Guest không tick consent → Upload bị block, dữ liệu không lưu
- E2.2: File upload không hợp lệ (quá lớn, sai định dạng) → Thông báo lỗi

---

### 1.3. Flow: Right to Deletion (UC05)

```
[Start] → Guest (đã checkout) truy cập Profile
      → Nhấn nút "Request Data Deletion"
      → System xác nhận Guest không còn booking active
      → System anonymize PII (thay thế bằng hash)
      → Giữ lại transaction data cho kế toán (BR-16)
      → Thông báo thành công → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest yêu cầu xóa dữ liệu | **BR-16**: Right to Deletion (Decree 356/2025, Art. 5) |
| 2 | System validate: không còn booking active | **BR-16** |
| 3 | System anonymize: thay PII bằng hash | **BR-16** |
| 4 | Transaction data giữ nguyên (cho audit) | **BR-16** |

**Exception Flow:**
- E3.1: Guest vẫn còn booking active hoặc chưa checkout → Block request

---

### 1.4. Flow: Admin Master Data Management (UC03, UC04)

```
[Start] → Admin đăng nhập
      → Quản lý Staff accounts (CRUD + assign role)
      → Quản lý Room Categories / Menu / Tour Catalogs (CRUD + image upload)
      → Master data phải phản ánh chuẩn 5-star (BR-19) → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Admin CRUD staff accounts + assign roles | — |
| 2 | Admin CRUD Room Categories (tên, giá, tiện ích, ảnh) | **BR-19**: TCVN 4391:2015 (5-star standard) |
| 3 | Admin CRUD Restaurant Menu (món, giá, category, ảnh) | **BR-19** |
| 4 | Admin CRUD Tour Catalogs (itinerary, giá, safety, insurance) | **BR-13, BR-19** |

---

## Main Flow 2: Room Reservation & Front Desk Operations

**Module:** M2 – Room Reservation & Front Desk (CORE 1)  
**Primary Actor:** Guest, Receptionist  
**Related UC:** UC06, UC07, UC08, UC09, UC10  
**Related BR:** BR-01, BR-03, BR-04, BR-08, BR-09, BR-10  

### 2.1. Flow: Room Search & Booking (UC06 → UC07)

```
[Start] → Guest chọn ngày check-in, check-out, số khách, loại phòng
      → System tìm phòng available (loại trừ booked rooms - BR-01)
      → Hiển thị danh sách phòng trống + giá
      → Guest chọn phòng → xác nhận booking
      → ⚠️ System kiểm tra double-booking lần cuối (BR-01)
      → System tính tổng tiền + deposit
      → Guest thanh toán deposit qua Payment Gateway
      → 💳 Payment Gateway trả kết quả
      → System ghi nhận booking + gửi confirmation email
      → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest nhập tiêu chí tìm kiếm | — |
| 2 | System query rooms, loại trừ overlapping bookings | **BR-01**: Double-Booking Prevention (Room) |
| 3 | Guest chọn phòng và xác nhận | — |
| 4 | System re-validate concurrency (pessimistic lock) | **BR-01**: Strict Concurrency |
| 5 | System tính deposit amount | — |
| 6 | Guest thanh toán qua Payment Gateway | External: Payment Gateway API |
| 7 | Payment success → booking confirmed | — |
| 8 | System gửi confirmation email + receipt | External: Email/SMS API |

**Exception Flow:**
- E4.1: Phòng vừa bị book bởi người khác (race condition) → Thông báo "Room no longer available"
- E4.2: Payment failed → Booking không được tạo, yêu cầu thử lại
- E4.3: Guest hủy booking > 48h trước check-in → Hoàn 100% deposit (**BR-03**)
- E4.4: Guest hủy booking ≤ 48h trước check-in → Không hoàn tiền (**BR-03**)

---

### 2.2. Flow: Check-In Process (UC08 → UC09)

```
[Start] → Receptionist mở Daily Dashboard (UC08)
      → Xem danh sách khách đến hôm nay
      → Tìm booking của Guest
      → Xác minh ID/Passport
      → ⚠️ Nhập mandatory fields: Full Name, DOB, ID Number, Nationality (BR-10)
      → System allocate physical room number
      → System cập nhật room status: Vacant/Clean → Occupied/Clean (BR-08)
      → Guest nhận key → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Receptionist xem dashboard arrivals | **BR-09**: Guest Cycle (Pre-arrival → Arrival) |
| 2 | Tìm booking trong hệ thống | — |
| 3 | Xác minh và nhập ID/Passport info | **BR-10**: Mandatory Fields (Luật Cư trú 2020) |
| 4 | Validate: Full Name, DOB, ID Number, Nationality NOT NULL | **BR-10** |
| 5 | Allocate physical room number | — |
| 6 | Room status transition: `Vacant/Clean` → `Occupied/Clean` | **BR-08**: Room State Machine |

**Exception Flow:**
- E5.1: Thiếu trường bắt buộc (VD: Nationality) → Block check-in
- E5.2: Không có phòng vật lý available (maintenance) → Suggest upgrade hoặc reassign

---

### 2.3. Flow: Check-Out Process (UC09 → UC20 → UC21)

```
[Start] → Receptionist khởi tạo check-out
      → ⚠️ System kiểm tra unpaid charges (BR-04)
        ├─ Unpaid Food Orders? → Block, thông báo settle trước
        ├─ Unpaid Tour Bookings? → Block, thông báo settle trước
        └─ All settled → Continue
      → Trigger UC20: Generate Consolidated Invoice
      → Trigger UC21: Process Final Payment
      → System cập nhật room status: Occupied → Vacant/Dirty (BR-08)
      → [End]
```

*(Chi tiết UC20, UC21 xem tại Main Flow 5)*

---

### 2.4. Flow: Room Status Management (UC10)

```
[Start] → Receptionist cập nhật trạng thái phòng
      → System validate state transition hợp lệ (BR-08)
      → Cập nhật database → [End]
```

**Valid Transitions (BR-08):**
```
Vacant/Clean ──────→ Occupied/Clean    (Check-in)
Occupied/Clean ────→ Occupied/Dirty    (During stay)
Occupied/Dirty ────→ Vacant/Dirty      (Check-out)
Vacant/Dirty ──────→ Vacant/Clean      (Housekeeping done)
Any ───────────────→ Maintenance       (Special case)
Maintenance ───────→ Vacant/Clean      (Maintenance done)
```

**Exception Flow:**
- E6.1: Invalid transition (VD: Occupied → Vacant/Clean) → Rejected

---

## Main Flow 3: Restaurant POS & Room Service

**Module:** M3 – Restaurant POS & Room Service (CORE 2)  
**Primary Actor:** Guest (checked-in), F&B Staff  
**Related UC:** UC11, UC12, UC13, UC14  
**Related BR:** BR-02, BR-04, BR-05, BR-11, BR-12  

### 3.1. Flow: Room Service Order (UC11 → UC13 → UC14)

```
[Start] → Guest (checked-in) browse menu trên hệ thống
      → ⚠️ System validate Guest đang checked-in (BR-12)
      → Guest chọn món + đặt giao tới phòng
      → System tạo KOT record: status = Pending (BR-11)
      → 🍳 Kitchen Dashboard nhận order real-time
      → F&B Staff cập nhật: Pending → Cooking (BR-11)
      → F&B Staff cập nhật: Cooking → Delivered (BR-11)
      → F&B Staff chọn "Charge to Room" (UC14)
      → ⚠️ System validate room = Occupied (BR-05)
      → System link Food_Order_ID → Room_Booking_ID trong Guest_Folio (BR-05)
      → Chi phí được gắn vào consolidated bill → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest browse menu | — |
| 2 | System validate Guest is checked-in | **BR-12**: Room Service Eligibility |
| 3 | Guest đặt món → giao tới phòng | — |
| 4 | System tạo KOT record, status = `Pending` | **BR-11**: KOT State Tracking |
| 5 | Kitchen dashboard hiển thị order | **BR-11** |
| 6 | Staff update: `Pending` → `Cooking` | **BR-11** |
| 7 | Staff update: `Cooking` → `Delivered` | **BR-11** |
| 8 | Staff chọn "Charge to Room" | **BR-05**: Charge-to-Room |
| 9 | System validate room is Occupied by this Guest | **BR-05** |
| 10 | System create record in `Guest_Folio` table | **BR-05**: Folio Integration |

**Exception Flow:**
- E7.1: Guest chưa checked-in → Không cho phép room service (**BR-12**)
- E7.2: Room không ở trạng thái Occupied → Charge to Room bị rejected (**BR-05**)

---

### 3.2. Flow: Table Reservation (UC12)

```
[Start] → Guest chọn ngày, giờ, số lượng khách
      → ⚠️ System kiểm tra table availability (BR-02)
      → Không có conflict → Xác nhận đặt bàn
      → System gửi confirmation → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest nhập date, time, party size | — |
| 2 | System kiểm tra overlapping reservations | **BR-02**: Double-Booking Prevention (Table) |
| 3 | No conflict → confirm reservation | **BR-02** |

**Exception Flow:**
- E8.1: Bàn bị trùng lịch → Thông báo chọn thời gian khác (**BR-02**)

---

## Main Flow 4: Tour Booking & Feedback

**Module:** M4 – Tour Booking & Feedback  
**Primary Actor:** Guest, Tour Guide, Admin  
**Related UC:** UC15, UC16, UC17, UC18, UC19  
**Related BR:** BR-04, BR-06, BR-13, BR-20, BR-21  

### 4.1. Flow: Tour Browsing & Booking (UC15 → UC16)

```
[Start] → Guest browse danh sách Tours
      → Xem itinerary + ⚠️ safety warnings + insurance info (BR-13)
      → Xem weather forecast qua Weather API
      → Xem map location qua Map API
      → Guest chọn tour + ngày + số người tham gia
      → System kiểm tra available slots
      → Booking confirmed
      → System gửi QR code ticket qua Email API
      → Tour cost gắn vào Guest's consolidated bill (BR-06) → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest browse tour catalog | — |
| 2 | System hiển thị safety warnings, insurance, refund policy | **BR-13**: Tour Safety & Legal (Luật Du lịch 2017) |
| 3 | System gọi Weather API cho outdoor tours | External: Weather/Map API |
| 4 | Guest chọn tour, date, participants | — |
| 5 | System validate available slots | — |
| 6 | Booking confirmed → QR ticket gửi qua email | External: Email/SMS API |
| 7 | Tour cost linked vào consolidated bill | **BR-06**: Invoice Calculation |

**Exception Flow:**
- E9.1: Tour hết chỗ → Suggest ngày khác
- E9.2: Tour thiếu safety/insurance info → Không được hiển thị cho Guest (**BR-13**)

---

### 4.2. Flow: Tour Guide – View Manifest (UC17)

```
[Start] → Tour Guide đăng nhập
      → Xem danh sách tours được assign hôm nay
      → Xem attendee manifest (tên, số người, liên hệ)
      → [End]
```

---

### 4.3. Flow: Guest Review & Admin Moderation (UC18 → UC19)

```
[Start] → Guest (đã checkout hoặc hoàn thành tour)
      → ⚠️ System validate: đã checkout hoặc tour completed (BR-20)
      → Guest submit 5-star rating + written review
      → Review hiển thị trên public portal
      → Admin xem review → quyết định Hide/Display (BR-21)
      → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Guest mở form review | — |
| 2 | System validate eligibility (post-checkout/tour) | **BR-20**: Review Eligibility |
| 3 | Guest submit rating + review | — |
| 4 | Admin moderate: Hide hoặc Display | **BR-21**: Review Moderation |

**Exception Flow:**
- E10.1: Guest chưa checkout/hoàn thành tour → Không cho submit review (**BR-20**)

---

## Main Flow 5: Consolidated Billing & Dashboards

**Module:** M5 – Consolidated Billing & Dashboards (Integrator)  
**Primary Actor:** Receptionist, Admin/Manager  
**Related UC:** UC20, UC21, UC22, UC23, UC24  
**Related BR:** BR-04, BR-05, BR-06, BR-07, BR-17, BR-18  

### 5.1. Flow: Generate Consolidated Invoice (UC20)

```
[Start] → Receptionist khởi tạo check-out cho Guest
      → ⚠️ System kiểm tra Consolidated Billing Constraint (BR-04):
        │   Query tất cả Food_Order (status=Unpaid) linked to Room_Booking_ID
        │   Query tất cả Tour_Booking (status=Unpaid) linked to Room_Booking_ID
        │   Nếu còn unpaid → BLOCK check-out
        └─ Tất cả settled → Continue
      → System tính Consolidated Invoice (BR-06):
        │   Room Cost (số đêm × giá phòng)
        │ + Σ Unpaid Food Orders (từ Guest_Folio - BR-05)
        │ + Σ Unpaid Tour Bookings
        │ − Deposit Already Paid
        └─ = Final Amount Due
      → System generate invoice document
      → [End → chuyển sang UC21]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Receptionist request check-out | — |
| 2 | System query unpaid food orders (via Guest_Folio) | **BR-04**: Consolidated Billing Constraint |
| 3 | System query unpaid tour bookings | **BR-04** |
| 4 | All charges accounted → proceed | **BR-04** |
| 5 | Calculate: Room + Food + Tours − Deposit | **BR-06**: Invoice Calculation |
| 6 | Aggregate charges from Guest_Folio | **BR-05**: Charge-to-Room Integration |
| 7 | Generate invoice document | — |

**Exception Flow:**
- E11.1: Còn unpaid food orders → Block, hiển thị danh sách charges chưa settle
- E11.2: Còn unpaid tour bookings → Block, hiển thị danh sách charges chưa settle

---

### 5.2. Flow: Process Final Payment (UC21)

```
[Start] → Receptionist nhận Consolidated Invoice từ UC20
      → Hiển thị tổng tiền cho Guest
      → Guest chọn phương thức thanh toán (Cash / Credit)
      → Nếu Credit → 💳 gọi Payment Gateway API
      → Payment success → System mark Invoice = "Paid" (BR-07)
      → System chuyển Booking status = "Completed"
      → System cập nhật room: Occupied → Vacant/Dirty (BR-08)
      → System gửi digital invoice qua Email API
      → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Hiển thị consolidated invoice | — |
| 2 | Guest chọn Cash hoặc Credit | — |
| 3 | Credit → Payment Gateway xử lý | External: Payment Gateway API |
| 4 | Payment confirmed → Invoice status = "Paid" | **BR-07**: Final Payment Processing |
| 5 | Booking status = "Completed" | **BR-07** |
| 6 | Room status transition: Occupied → Vacant/Dirty | **BR-08**: Room State Machine |
| 7 | Gửi e-invoice cho Guest | External: Email/SMS API |

**Exception Flow:**
- E12.1: Credit payment failed → Cho phép thử lại hoặc chuyển sang Cash
- E12.2: Chưa thanh toán → Không cho phép hoàn tất check-out (**BR-07**)

---

### 5.3. Flow: Management Dashboards & Reporting (UC22, UC23, UC24)

```
[Start] → Manager đăng nhập
      → Xem Occupancy Dashboard:
        │   Tính Room Occupancy Rate (%) tháng hiện tại
        │   Data từ Night Audit / Daily Closing (BR-18)
      → Xem Revenue Dashboard:
        │   ⚠️ Phân loại theo USALI (BR-17):
        │     ├─ Rooms Revenue
        │     ├─ F&B Revenue
        │     └─ Minor Operated Departments (Tours)
      → Export Monthly Report → Excel hoặc PDF
      → [End]
```

| Step | Action | Business Rule |
|---|---|---|
| 1 | Manager xem Occupancy Dashboard | **BR-18**: Night Audit / Daily Closing |
| 2 | System tính occupancy rate (%) | **BR-18** |
| 3 | Manager xem Revenue Dashboard | **BR-17**: USALI Revenue Categorization |
| 4 | Revenue phân loại: Rooms / F&B / Tours | **BR-17** |
| 5 | Manager export report (Excel/PDF) | **BR-17, BR-18** |

---

## Appendix: Main Flow Cross-Reference Summary

| Main Flow | Module | Use Cases | Business Rules | External APIs | Actor |
|---|---|---|---|---|---|
| **MF-1**: Auth & Master Data | M1 | UC01–UC05 | BR-13, BR-14, BR-15, BR-16, BR-19 | Email/SMS | Guest, Admin |
| **MF-2**: Room & Front Desk | M2 | UC06–UC10 | BR-01, BR-03, BR-04, BR-08, BR-09, BR-10 | Payment, Email/SMS | Guest, Receptionist |
| **MF-3**: Restaurant POS | M3 | UC11–UC14 | BR-02, BR-04, BR-05, BR-11, BR-12 | — | Guest, F&B Staff |
| **MF-4**: Tour & Feedback | M4 | UC15–UC19 | BR-04, BR-06, BR-13, BR-20, BR-21 | Weather/Map, Email/SMS | Guest, Tour Guide, Admin |
| **MF-5**: Billing & Dashboard | M5 | UC20–UC24 | BR-04, BR-05, BR-06, BR-07, BR-08, BR-17, BR-18 | Payment, Email/SMS | Receptionist, Manager |
