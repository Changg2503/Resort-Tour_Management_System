# Conceptual ERD & Data Dictionary — PhucNguyen Resort & Tour Hub

**Dự án:** SWP391-HOS-02 — PhucNguyen Resort & Tour Hub  
**Tác giả:** Senior Business Analyst  
**Ngày:** 21/09/2026  
**Version:** 1.0  
**Công cụ ERD:** PlantUML (file: `Conceptual_ERD.puml`)  
**Mức độ:** Conceptual — Entity + Attribute (không bao gồm kiểu dữ liệu)

---

> **Mục đích tài liệu này:**  
> Cung cấp cái nhìn nghiệp vụ về các đối tượng cốt lõi của hệ thống (WHAT — "cái gì"), không đi vào chi tiết kỹ thuật triển khai (HOW). Phục vụ làm nền tảng cho thiết kế DB vật lý và giao tiếp giữa BA ↔ Dev ↔ QA.

---

## 1. Danh sách Entity (Tổng quan)

| # | Entity | Module | Mô tả nghiệp vụ ngắn gọn |
|---|--------|--------|--------------------------|
| 1 | USER | M1 — Auth | Tài khoản hệ thống (khách & nhân viên) |
| 2 | GUEST_PROFILE | M1 — Auth | Hồ sơ cá nhân & giấy tờ định danh mã hoá |
| 3 | DELETION_REQUEST | M1 — Auth | Yêu cầu xoá dữ liệu theo NĐ 356/2025 |
| 4 | ROOM_CATEGORY | M1 — MasterData | Loại phòng (Deluxe, Suite,...) |
| 5 | PHYSICAL_ROOM | M1 — MasterData | Phòng vật lý cụ thể trong resort |
| 6 | MENU_ITEM | M1 — MasterData | Món ăn trong thực đơn nhà hàng |
| 7 | TOUR_CATALOG | M1 — MasterData | Danh mục tour du lịch do Admin quản lý |
| 8 | ROOM_BOOKING | M2 — Reservation | Đặt phòng của khách (vòng đời đầy đủ) |
| 9 | PAYMENT_TRANSACTION | M2 — Reservation | Giao dịch thanh toán qua cổng/tiền mặt |
| 10 | KOT | M3 — POS | Kitchen Order Ticket — phiếu gọi món |
| 11 | KOT_LINE_ITEM | M3 — POS | Dòng chi tiết từng món trong KOT |
| 12 | TABLE_RESERVATION | M3 — POS | Đặt bàn nhà hàng |
| 13 | RESTAURANT_TABLE | M3 — POS | Bàn vật lý tại nhà hàng |
| 14 | TOUR_BOOKING | M4 — Tour | Đặt tour của khách |
| 15 | TOUR_MANIFEST | M4 — Tour | Danh sách điểm danh khách tham gia tour |
| 16 | REVIEW | M4 — Tour | Đánh giá & xếp hạng sao của khách |
| 17 | GUEST_FOLIO | M5 — Billing | Sổ ghi nợ tổng hợp trong kỳ lưu trú |
| 18 | CONSOLIDATED_INVOICE | M5 — Billing | Hóa đơn tổng hợp tại thời điểm check-out |
| 19 | AUDIT_LOG | M1 — Auth | Nhật ký hoạt động tuân thủ bảo mật |

---

## 2. Data Dictionary (Từ điển dữ liệu nghiệp vụ)

---

### 2.1 USER — Tài khoản Hệ thống

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| user_id | Định danh duy nhất của tài khoản | Tự sinh — UUID |
| full_name | Họ và tên đầy đủ | Bắt buộc |
| email | Địa chỉ email đăng nhập | Duy nhất trong hệ thống |
| phone_number | Số điện thoại liên hệ | Tùy chọn |
| nationality | Quốc tịch | Bắt buộc khi đăng ký |
| password_hash | Mật khẩu đã được mã hoá | Bcrypt — không lưu plain text |
| role | Vai trò của tài khoản | GUEST / RECEPTIONIST / FB_STAFF / TOUR_GUIDE / MANAGER / ADMIN — 1 role duy nhất (BR03-1) |
| account_status | Trạng thái kích hoạt | UNVERIFIED → VERIFIED → DELETED |
| consent_given | Đã đồng ý thu thập dữ liệu nhạy cảm | Boolean — Bắt buộc trước khi upload CCCD (BR02-2) |
| created_at | Thời điểm tạo tài khoản | Tự động ghi |
| last_login_at | Lần đăng nhập cuối | Tự động cập nhật |

---

### 2.2 GUEST_PROFILE — Hồ sơ Khách & Định danh

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| profile_id | Định danh hồ sơ | UUID, 1-1 với USER |
| date_of_birth | Ngày sinh | Tuân thủ Luật Cư trú 2020 — bắt buộc khi check-in |
| id_passport_number | Số CCCD / Hộ chiếu | Mã hoá AES-256-GCM (BR02-1); bắt buộc khi check-in |
| id_document_image | Ảnh mặt trước/sau CCCD hoặc hộ chiếu | Encrypted blob; tối đa 5MB; JPG/PNG/PDF |
| consent_timestamp | Thời điểm khách xác nhận đồng ý | Ghi nhận theo NĐ 356/2025 Điều 6 |
| data_deletion_requested | Khách đã yêu cầu xoá dữ liệu | Boolean |

---

### 2.3 DELETION_REQUEST — Yêu cầu Xoá Dữ liệu (GDPR / NĐ 356)

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| request_id | Định danh yêu cầu | UUID |
| request_status | Trạng thái xét duyệt | PENDING → APPROVED / REJECTED |
| requested_at | Thời điểm khách gửi yêu cầu | Tự động ghi |
| reviewed_at | Thời điểm Admin xét duyệt | Phải trong vòng 72 giờ (BR05-1) |
| reviewed_by | Tài khoản Admin xét duyệt | FK → USER (role=ADMIN) |

---

### 2.4 ROOM_CATEGORY — Loại Phòng

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| category_id | Định danh loại phòng | UUID |
| category_name | Tên loại phòng | VD: Deluxe Ocean View, Suite, Villa |
| description | Mô tả tiện nghi & đặc điểm | Markdown/HTML |
| price_per_night | Giá niêm yết mỗi đêm | Phải > 0 (BR04-3) |
| capacity | Số khách tối đa có thể ở | Số nguyên dương |
| amenities | Danh sách tiện nghi | VD: WiFi, Bồn tắm, Ban công biển |
| image_url | Ảnh đại diện loại phòng | Lưu trên CDN/S3 |

---

### 2.5 PHYSICAL_ROOM — Phòng Vật lý

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| room_id | Định danh phòng vật lý | UUID |
| room_number | Số phòng hiển thị | VD: 101, 202A |
| floor | Tầng | Số nguyên |
| room_status | Trạng thái hiện tại của phòng | VACANT_CLEAN → OCCUPIED_CLEAN → OCCUPIED_DIRTY → VACANT_DIRTY → MAINTENANCE (BR10-1, BR10-2) |

**State Machine:**
```
VACANT/CLEAN ──(Check-In)──→ OCCUPIED/CLEAN ──(Guest Stay)──→ OCCUPIED/DIRTY
                                                                      │
VACANT/CLEAN ←──(Housekeeping)── VACANT/DIRTY ←──(Check-Out)────────┘
                                        │
                             MAINTENANCE ←──(Sự cố/Bảo trì)
```

---

### 2.6 MENU_ITEM — Món ăn trong Thực đơn

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| item_id | Định danh món ăn | UUID |
| item_name | Tên món | VD: Phở bò, Bít tết Wagyu |
| description | Mô tả nguyên liệu, hương vị | Hiển thị cho khách |
| price | Đơn giá | Phải > 0 |
| category | Danh mục trong thực đơn | APPETIZER / MAIN / DESSERT / BEVERAGE |
| item_status | Tình trạng phục vụ | AVAILABLE / SOLD_OUT / HIDDEN (BR11-2) |
| image_url | Ảnh món ăn | CDN |

---

### 2.7 TOUR_CATALOG — Danh mục Tour Du lịch

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| tour_id | Định danh tour | UUID |
| tour_name | Tên tour | VD: Khám phá đảo Cát Bà, Trekking Bạch Mã |
| description | Mô tả tổng quan | Marketing copy |
| itinerary | Lịch trình chi tiết theo giờ | Bắt buộc theo Luật Du lịch 2017 |
| price_per_person | Giá mỗi người tham gia | Phải > 0 (BR04-3) |
| max_capacity | Sức chứa tối đa | Số nguyên dương |
| available_slots | Số chỗ còn lại hiện tại | Tự động giảm khi có booking |
| safety_warning | Cảnh báo an toàn bắt buộc | **Bắt buộc** theo Luật Du lịch 2017 Ch.VI (BR04-2) |
| refund_policy | Chính sách hoàn tiền | Mô tả văn bản |
| insurance_info | Thông tin bảo hiểm | Bắt buộc hiển thị |
| image_url | Ảnh đại diện | CDN |

---

### 2.8 ROOM_BOOKING — Đặt Phòng

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| booking_id | Định danh đặt phòng | UUID — mã xác nhận đặt phòng |
| check_in_date | Ngày nhận phòng dự kiến | ≥ ngày hiện tại + 1 (BR06-1) |
| check_out_date | Ngày trả phòng dự kiến | > check_in_date (BR06-2) |
| num_guests | Số khách thực tế | ≥ 1 và ≤ capacity loại phòng (BR06-3) |
| num_nights | Số đêm lưu trú | Tự tính = check_out - check_in |
| total_price | Tổng giá trị booking | Giá/đêm × số đêm |
| deposit_amount | Tiền cọc đã thanh toán | 30% tổng giá (BR07-2) |
| booking_status | Trạng thái vòng đời booking | CONFIRMED → CHECKED_IN → CHECKED_OUT / CANCELLED |
| deposit_transaction_id | ID giao dịch cọc từ Payment Gateway | Tham chiếu ngoài |
| actual_checkin_time | Thời gian check-in thực tế | Ghi khi Receptionist xác nhận (UC09) |
| actual_checkout_time | Thời gian check-out thực tế | Ghi khi thanh toán xong (UC21) |
| physical_room_number | Số phòng vật lý được phân công | Chọn bởi Receptionist khi check-in |
| created_at | Thời điểm đặt phòng | Tự động |

---

### 2.9 PAYMENT_TRANSACTION — Giao dịch Thanh toán

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| transaction_id | Định danh giao dịch | UUID |
| gateway_reference | Mã giao dịch từ cổng thanh toán | Từ Stripe / VNPay |
| amount | Số tiền giao dịch | > 0 |
| payment_method | Hình thức thanh toán | STRIPE / VNPAY / CASH / CREDIT_CARD |
| transaction_type | Loại giao dịch | DEPOSIT / FINAL_PAYMENT / REFUND |
| transaction_status | Kết quả xử lý | SUCCESS / FAILED / PENDING |
| processed_at | Thời điểm giao dịch hoàn tất | Từ Webhook callback |

---

### 2.10 KOT — Kitchen Order Ticket (Phiếu Gọi Món)

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| kot_id | Định danh phiếu gọi món | UUID |
| order_status | Trạng thái chế biến | PENDING → COOKING → DELIVERED / CANCELLED (BR13-1: không lùi trạng thái) |
| total_amount | Tổng tiền của đơn hàng | SUM của các line item |
| special_notes | Ghi chú đặc biệt (dị ứng, yêu cầu riêng) | Free text |
| folio_charged | Đã ghi vào phòng chưa | Boolean — true khi Charge to Room (UC14) |
| ordered_at | Thời điểm đặt món | Tự động |
| delivered_at | Thời điểm giao món thành công | Ghi khi Staff cập nhật DELIVERED |

---

### 2.11 KOT_LINE_ITEM — Dòng Chi tiết Món

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| line_item_id | Định danh dòng | UUID |
| quantity | Số lượng món | ≥ 1 |
| unit_price | Đơn giá tại thời điểm gọi | Snapshot giá — không thay đổi theo menu sau này |
| subtotal | Thành tiền dòng | quantity × unit_price |
| special_note | Ghi chú riêng cho món này | VD: "Không hành", "Thêm phô mai" |

---

### 2.12 TABLE_RESERVATION — Đặt Bàn Nhà hàng

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| reservation_id | Định danh đặt bàn | UUID |
| reservation_date | Ngày đặt bàn | Không thể là quá khứ (BR12-1) |
| time_slot | Khung giờ đặt bàn | VD: 18:00-20:00 |
| party_size | Số người trong nhóm | ≥ 1 và ≤ sức chứa bàn |
| reservation_status | Trạng thái | CONFIRMED / CANCELLED / COMPLETED |
| created_at | Thời điểm đặt bàn | Tự động |

---

### 2.13 RESTAURANT_TABLE — Bàn Vật lý

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| table_id | Định danh bàn | UUID |
| table_number | Số hiệu bàn hiển thị | VD: T01, B-12 |
| seating_capacity | Số ghế | Số nguyên dương |
| table_location | Vị trí / khu vực | VD: Terrace, Indoor, Poolside |
| is_available | Bàn có đang trống không | Boolean — dùng để chống double-booking (BR12-2) |

---

### 2.14 TOUR_BOOKING — Đặt Tour

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| tour_booking_id | Định danh đặt tour | UUID |
| tour_date | Ngày diễn ra tour | Phải còn available_slots (BR16-1) |
| num_participants | Số người tham gia | ≥ 1; ≤ available_slots |
| total_cost | Tổng chi phí | price_per_person × num_participants |
| booking_status | Trạng thái | CONFIRMED / CANCELLED / COMPLETED |
| qr_ticket_code | Mã QR vé tour | Gửi qua Email/SMS sau khi confirm |
| folio_charged | Ghi vào phòng chưa | Boolean — Guest CHECKED_IN có thể Charge to Room (BR16-2) |
| created_at | Thời điểm đặt | Tự động |

---

### 2.15 TOUR_MANIFEST — Danh sách Điểm danh Tour

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| manifest_id | Định danh manifest | UUID |
| tour_date | Ngày tour | = tour_date của các booking |
| manifest_status | Trạng thái điểm danh | OPEN → CLOSED |
| closed_at | Thời điểm Guide đóng manifest | Trigger gửi thông báo mời review (UC18) |

---

### 2.16 REVIEW — Đánh giá & Xếp hạng

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| review_id | Định danh đánh giá | UUID |
| rating_stars | Số sao đánh giá | 1 → 5 |
| review_text | Nội dung đánh giá văn bản | Free text |
| review_type | Đối tượng đánh giá | STAY (sau check-out) / TOUR (sau kết thúc tour) |
| review_status | Trạng thái kiểm duyệt | PENDING_MODERATION → APPROVED / HIDDEN |
| submitted_at | Thời điểm gửi đánh giá | Tự động |
| moderated_at | Thời điểm Admin duyệt | Admin UC19 |
| moderation_reason | Lý do ẩn (nếu HIDDEN) | Free text |

---

### 2.17 GUEST_FOLIO — Sổ Ghi Nợ Tổng hợp

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| folio_id | Định danh dòng folio | UUID |
| item_type | Loại khoản phát sinh | FB (F&B) / TOUR / ROOM / OTHER |
| reference_id | ID của KOT hoặc TOUR_BOOKING gốc | Tham chiếu đến giao dịch nguồn |
| amount | Số tiền khoản phát sinh | > 0 |
| folio_status | Trạng thái thanh toán | UNPAID → PAID / WAIVED |
| charged_at | Thời điểm ghi vào folio | Tự động |

> **Quy tắc nghiệp vụ chính:** Hệ thống phải chặn check-out nếu còn bất kỳ dòng nào có `folio_status = UNPAID` (BR09-1).

---

### 2.18 CONSOLIDATED_INVOICE — Hóa đơn Tổng hợp

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| invoice_id | Định danh hóa đơn | UUID |
| room_charge | Tiền phòng (chưa trừ cọc) | Giá/đêm × số đêm |
| fnb_charges | Tổng phí F&B từ folio | SUM tất cả KOT Charge to Room |
| tour_charges | Tổng phí tour từ folio | SUM tất cả Tour Charge to Room |
| taxes | Thuế VAT | room_charge × VAT% |
| subtotal | Tổng cộng trước khi trừ cọc | room + fnb + tour + taxes |
| deposit_paid | Tiền cọc đã thanh toán lúc đặt phòng | Từ PAYMENT_TRANSACTION loại DEPOSIT |
| total_due | Số tiền còn phải thu | subtotal − deposit_paid |
| invoice_status | Trạng thái thanh toán | UNPAID → PAID |
| payment_method | Hình thức thanh toán cuối | CASH / CREDIT_CARD / DEBIT_CARD |
| payment_timestamp | Thời điểm thanh toán | Ghi khi UC21 hoàn tất |
| issued_at | Thời điểm xuất hóa đơn | Tự động khi UC20 tạo |

> **Chuẩn USALI:** Hóa đơn phải phân loại doanh thu thành 3 nhóm: Rooms Revenue / F&B Revenue / Minor Operated Departments (Tours) — BR20-2.

---

### 2.19 AUDIT_LOG — Nhật ký Kiểm toán

| Thuộc tính | Mô tả nghiệp vụ | Giá trị / Ràng buộc nghiệp vụ |
|---|---|---|
| log_id | Định danh log | UUID |
| action_type | Loại hành động | LOGIN / UPDATE_PROFILE / DATA_DELETION / ROLE_CHANGE / ... |
| ip_address | Địa chỉ IP thực hiện hành động | IPv4/IPv6 |
| timestamp | Thời điểm | Tự động — không thể chỉnh sửa |
| details | Chi tiết bổ sung | JSON payload |

> **Yêu cầu lưu trữ:** Audit log phải được giữ ≥ 5 năm theo BR02-3 (NĐ 356/2025).

---

## 3. Sơ đồ Quan hệ Tổng hợp (ERD Conceptual — xem file .puml)

> File PlantUML: [`Conceptual_ERD.puml`](./Conceptual_ERD.puml)  
> Render tại: [PlantUML Online Server](https://www.plantuml.com/plantuml/uml/) hoặc plugin VS Code `PlantUML`

### 3.1 Quan hệ chính theo Module

| Quan hệ | Từ | Đến | Kiểu | Mô tả |
|---|---|---|---|---|
| has profile | USER | GUEST_PROFILE | 1–0..1 | Khách mới chưa có profile cho đến khi cập nhật |
| makes booking | USER | ROOM_BOOKING | 1–0..* | Một khách có thể đặt nhiều phòng |
| booked as | ROOM_CATEGORY | ROOM_BOOKING | 1–0..* | Loại phòng có nhiều lượt đặt |
| assigned to | PHYSICAL_ROOM | ROOM_BOOKING | 1–0..* | Phòng vật lý được gán khi check-in |
| accumulates | ROOM_BOOKING | GUEST_FOLIO | 1–0..* | Một booking sinh ra nhiều dòng folio |
| generates | ROOM_BOOKING | CONSOLIDATED_INVOICE | 1–0..1 | Một booking, một hóa đơn tổng |
| contains | KOT | KOT_LINE_ITEM | 1–1..* | KOT phải có ít nhất 1 dòng món |
| charged to | KOT | GUEST_FOLIO | 1–0..* | KOT được Charge to Room vào Folio |
| books tour | USER | TOUR_BOOKING | 1–0..* | Khách đặt nhiều tour |
| settled via | CONSOLIDATED_INVOICE | PAYMENT_TRANSACTION | 1–0..* | Hóa đơn có thể thanh toán nhiều lần (chia nhỏ) |

---

## 4. Value Domains (Miền giá trị nghiệp vụ)

| Domain | Các giá trị hợp lệ | Áp dụng cho |
|---|---|---|
| **Booking Status** | CONFIRMED / CHECKED_IN / CHECKED_OUT / CANCELLED | ROOM_BOOKING, TOUR_BOOKING |
| **Room Status** | VACANT_CLEAN / OCCUPIED_CLEAN / OCCUPIED_DIRTY / VACANT_DIRTY / MAINTENANCE | PHYSICAL_ROOM |
| **KOT Status** | PENDING / COOKING / DELIVERED / CANCELLED | KOT |
| **Payment Method** | STRIPE / VNPAY / CASH / CREDIT_CARD / DEBIT_CARD | PAYMENT_TRANSACTION, CONSOLIDATED_INVOICE |
| **User Role** | GUEST / RECEPTIONIST / FB_STAFF / TOUR_GUIDE / MANAGER / ADMIN | USER |
| **Account Status** | UNVERIFIED / VERIFIED / DELETED | USER |
| **Review Status** | PENDING_MODERATION / APPROVED / HIDDEN | REVIEW |
| **Review Type** | STAY / TOUR | REVIEW |
| **Folio Status** | UNPAID / PAID / WAIVED | GUEST_FOLIO |
| **Invoice Status** | UNPAID / PAID | CONSOLIDATED_INVOICE |
| **Menu Item Status** | AVAILABLE / SOLD_OUT / HIDDEN | MENU_ITEM |
| **Deletion Request Status** | PENDING / APPROVED / REJECTED | DELETION_REQUEST |
| **Manifest Status** | OPEN / CLOSED | TOUR_MANIFEST |

---

## 5. Tuân thủ Pháp lý — Mapping Entity

| Quy định | Điều khoản | Entity bị ảnh hưởng | Ràng buộc |
|---|---|---|---|
| NĐ 356/2025 Điều 4 | Dữ liệu nhạy cảm | GUEST_PROFILE | Mã hoá AES-256 cho id_passport_number |
| NĐ 356/2025 Điều 5 | Quyền xoá dữ liệu | DELETION_REQUEST, USER | Xử lý trong 72 giờ |
| NĐ 356/2025 Điều 6 | Đồng ý tường minh | USER (consent_given), GUEST_PROFILE | Phải có consent trước khi upload |
| Luật Cư trú 2020 | Khai báo tạm trú | GUEST_PROFILE, ROOM_BOOKING | Thu thập DOB, ID, Nationality |
| Luật Du lịch 2017 Ch.VI | An toàn & bảo hiểm | TOUR_CATALOG | safety_warning + insurance_info bắt buộc |
| TCVN 4391:2015 | 5 sao — Room Service 24/7 | KOT, MENU_ITEM | Room Service phải luôn khả dụng |
| USALI | Phân loại doanh thu | CONSOLIDATED_INVOICE | room_charge / fnb_charges / tour_charges |
| Luật Kế toán (5 năm) | Lưu trữ tài chính | AUDIT_LOG, CONSOLIDATED_INVOICE | Không được xoá hoàn toàn — anonymize only |

---

_Tài liệu này được tạo bởi Senior BA — SWP391-HOS-02 | PhucNguyen Resort & Tour Hub_  
_ERD PlantUML: `Conceptual_ERD.puml` | Ngày: 21/09/2026_
