# BUSINESS RULES REGISTER — PHUCNGUYEN RESORT & TOUR HUB
**Dự án:** SWP391-HOS-02 — PhucNguyen Resort & Tour Hub  
**Vai trò tác giả:** Business Analyst (BA Agent)  
**Phương pháp:** Use Case Modeling — Business Rules Elicitation  
**Nguồn tham chiếu:** UC Specifications, Project Specification, Luật pháp Việt Nam  
**Ngày lập:** 16/09/2026 | **Version:** 1.0  

---

> [!IMPORTANT]
> Tài liệu này được tạo bởi **BA Agent** song song với quá trình vẽ Use Case Diagram.  
> Tất cả Business Rules phải được **Review bởi Tech Lead và Legal Advisor** trước khi đưa vào thiết kế DB và code.

---

## CẤU TRÚC PHÂN LOẠI BUSINESS RULES

Business Rules được phân loại theo **4 nhóm chính** theo chuẩn phân tích nghiệp vụ:

| Nhóm | Loại | Mô tả |
| :--- | :--- | :--- |
| **BR-LEGAL** | Pháp lý & Tuân thủ | Quy định pháp luật bắt buộc áp dụng |
| **BR-BIZ** | Nghiệp vụ Kinh doanh | Quy tắc vận hành của resort |
| **BR-DATA** | Toàn vẹn Dữ liệu | Ràng buộc tính nhất quán trong DB |
| **BR-TECH** | Kỹ thuật | Yêu cầu kỹ thuật mang tính nghiệp vụ |

---

## PHẦN I — BUSINESS RULES PHÁP LÝ (BR-LEGAL)

### BR-LEGAL-01 đến BR-LEGAL-10: Nghị định 356/2025/NĐ-CP — Bảo vệ Dữ liệu Cá nhân

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-LEGAL-01** | Xử lý Dữ liệu Nhạy cảm (Điều 4) | Số Passport, CCCD, thông tin thanh toán là **dữ liệu nhạy cảm**. Phải mã hóa **AES-256-GCM** trước khi lưu DB. Không được lưu plaintext bất kỳ dưới dạng nào. | UC02 | 🔴 Critical |
| **BR-LEGAL-02** | Đồng ý Tường minh (Điều 6) | Hệ thống phải thu thập **explicit consent (đồng ý tường minh)** từ Guest trước khi xử lý dữ liệu định danh. Consent phải được ghi log với timestamp và IP. Không có consent → không được lưu dữ liệu nhạy cảm. | UC02 | 🔴 Critical |
| **BR-LEGAL-03** | Quyền Xóa Dữ liệu (Điều 5) | Guest có quyền yêu cầu xóa dữ liệu cá nhân sau khi hoàn tất lưu trú. Hệ thống **BẮT BUỘC** xử lý yêu cầu trong vòng **72 giờ** kể từ khi Admin phê duyệt. | UC05 | 🔴 Critical |
| **BR-LEGAL-04** | Anonymization thay vì xóa hoàn toàn | Dữ liệu tài chính (Invoice, Transaction) không thể xóa hoàn toàn vì tuân thủ Luật Kế toán (5 năm). Thực hiện **anonymization**: tên → `Anonymous_[ID]`, email → hash SHA-256, SĐT → NULL. | UC05 | 🔴 Critical |
| **BR-LEGAL-05** | Audit Log bắt buộc | Mọi thao tác trên dữ liệu nhạy cảm (Create/Read/Update/Delete) phải ghi **Audit Log** gồm: `[UserID, Role, Action, Target_Record_ID, Timestamp, IP_Address]`. Log phải lưu ≥ 5 năm. | UC02, UC03, UC05 | 🔴 Critical |
| **BR-LEGAL-06** | Giới hạn truy cập dữ liệu (Principle of Least Privilege) | Chỉ Admin và Receptionist được xem số CCCD/Passport (dạng masked: `****1234`). Service Staff và Tour Guide không được xem. Hệ thống phải enforce ở tầng API, không chỉ UI. | UC02, UC03 | 🔴 Critical |
| **BR-LEGAL-07** | Mã hóa truyền tải | Tất cả API endpoints chứa dữ liệu cá nhân phải dùng **HTTPS/TLS 1.3**. Không cho phép HTTP fallback. | UC01–UC24 | 🔴 Critical |
| **BR-LEGAL-08** | Retention Policy | Dữ liệu booking, folio, invoice phải giữ tối thiểu **5 năm** (Luật Kế toán 2015). Dữ liệu hành vi (Log truy cập) giữ **2 năm**. Dữ liệu nhạy cảm (Passport scan) xóa sau 30 ngày kể từ check-out nếu Guest không có yêu cầu giữ. | UC05 | 🟠 High |
| **BR-LEGAL-09** | Thông báo Vi phạm Dữ liệu | Nếu phát hiện data breach, hệ thống phải thông báo cho cơ quan có thẩm quyền trong vòng **72 giờ** (NĐ 356/2025, Điều 24). | System-wide | 🔴 Critical |
| **BR-LEGAL-10** | Không chuyển giao dữ liệu ra nước ngoài | Dữ liệu cá nhân của Guest Việt Nam không được lưu trữ hoặc xử lý trên server đặt ngoài lãnh thổ Việt Nam (NĐ 356/2025, Điều 25). Điều này ảnh hưởng đến lựa chọn cloud provider. | System-wide | 🟠 High |

---

### BR-LEGAL-11 đến BR-LEGAL-15: Luật Cư trú 2020 & Thông tư 55/2021/TT-BCA

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-LEGAL-11** | Thu thập thông tin Khai báo Tạm trú | Tại thời điểm Check-in, Receptionist BẮT BUỘC thu thập và xác minh đủ: Họ tên đầy đủ, Ngày sinh, Giới tính, Số CCCD/Passport, Quốc tịch, Địa chỉ thường trú. **Không được Check-in nếu thiếu bất kỳ trường nào.** | UC09 | 🔴 Critical |
| **BR-LEGAL-12** | Xuất báo cáo Tạm trú hàng ngày | Admin/Manager phải có khả năng xuất **Danh sách Khai báo Tạm trú** theo định dạng yêu cầu của Công an phường/xã vào cuối mỗi ngày. Báo cáo phải bao gồm: tất cả Guest check-in trong ngày, thông tin định danh đầy đủ. | UC09, UC24 | 🔴 Critical |
| **BR-LEGAL-13** | Lưu trữ thông tin Tạm trú | Dữ liệu khai báo tạm trú phải lưu tối thiểu **2 năm** theo quy định. | UC09 | 🟠 High |
| **BR-LEGAL-14** | Phân biệt Khách trong nước / Quốc tế | Hệ thống phải phân loại khách theo quốc tịch (VN/Nước ngoài). Quy trình check-in cho khách nước ngoài yêu cầu Passport (không chấp nhận CCCD). | UC09 | 🟠 High |
| **BR-LEGAL-15** | Khai báo Tạm trú Online (nếu có) | Nếu resort tích hợp với hệ thống khai báo tạm trú điện tử của Bộ Công An, dữ liệu phải được đẩy trong vòng **24 giờ** kể từ khi khách check-in. | UC09 | 🟡 Medium |

---

### BR-LEGAL-16 đến BR-LEGAL-19: Luật Du lịch 2017 — Tour Operations

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-LEGAL-16** | Cảnh báo An toàn bắt buộc (Chương VI) | Mỗi tour/hoạt động ngoài trời **BẮT BUỘC** hiển thị: (1) Cảnh báo rủi ro an toàn, (2) Thông tin bảo hiểm đi kèm, (3) Chính sách hoàn tiền cụ thể. Không đủ 3 thông tin này → Không được đăng bán tour. | UC04, UC15 | 🔴 Critical |
| **BR-LEGAL-17** | Thông tin Hướng dẫn viên | Tour phải ghi rõ thông tin HDV được phân công (Tên, số thẻ HDV). Khách có quyền biết HDV của mình trước khi khởi hành. | UC15, UC16 | 🟠 High |
| **BR-LEGAL-18** | Chính sách Hoàn tiền Tour | Chính sách hoàn tiền của từng tour phải được hiển thị rõ ràng bằng tiếng Việt VÀ tiếng Anh. Guest phải xác nhận đã đọc chính sách này trước khi thanh toán. | UC16 | 🔴 Critical |
| **BR-LEGAL-19** | Giới hạn Số lượng Khách | Mỗi tour có số lượng tối đa khách tham gia. Hệ thống phải enforce: `participants ≤ max_capacity`. Không được override bởi Staff (chỉ Admin có quyền tăng capacity sau khi đánh giá an toàn). | UC16 | 🟠 High |

---

## PHẦN II — BUSINESS RULES NGHIỆP VỤ (BR-BIZ)

### BR-BIZ-01 đến BR-BIZ-10: Module 1 — Auth & Master Data

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-BIZ-01** | Mật khẩu mạnh | Mật khẩu: tối thiểu 8 ký tự, phải chứa ≥ 1 chữ hoa, ≥ 1 chữ thường, ≥ 1 số. Lưu dưới dạng bcrypt hash (cost factor ≥ 12). **Không bao giờ lưu plaintext password.** | UC01 | 🔴 Critical |
| **BR-BIZ-02** | Khóa tài khoản sau 5 lần sai | Sau 5 lần đăng nhập sai liên tiếp → Khóa tài khoản 15 phút + Gửi Email cảnh báo. Sau lần thứ 10 → Khóa vĩnh viễn, yêu cầu Admin mở khóa. | UC01 | 🟠 High |
| **BR-BIZ-03** | JWT Token Lifecycle | Access Token TTL = 15 phút. Refresh Token TTL = 7 ngày. Refresh Token phải lưu trong HttpOnly Cookie (không LocalStorage). Sau logout, phải invalidate Refresh Token. | UC01 | 🔴 Critical |
| **BR-BIZ-04** | Email xác thực bắt buộc | Tài khoản chưa xác thực Email (`status = UNVERIFIED`) không được đặt phòng, đặt tour, hoặc thanh toán. Chỉ có thể xem thông tin. | UC01 | 🟠 High |
| **BR-BIZ-05** | Một tài khoản = Một Role | Mỗi tài khoản Staff chỉ có **1 Role duy nhất** tại một thời điểm. Không có Role nhiều vai (trừ MANAGER có thể là cả ADMIN). | UC03 | 🟠 High |
| **BR-BIZ-06** | Admin không tự xóa mình | Admin không thể deactivate hoặc xóa chính tài khoản của mình qua giao diện. Cần có ít nhất 2 Admin active trước khi xóa 1 Admin. | UC03 | 🟡 Medium |
| **BR-BIZ-07** | Giá phòng không âm | Giá phòng, giá món ăn, giá tour phải > 0 và lưu kiểu `DECIMAL(15,2)`. Không cho phép giá = 0 (trừ trường hợp Admin cấu hình đặc biệt có log). | UC04 | 🟠 High |
| **BR-BIZ-08** | Ảnh bắt buộc cho Master Data | Mỗi loại phòng, món ăn, tour phải có ít nhất 1 ảnh. Không cho phép publish listing không có ảnh. | UC04 | 🟡 Medium |
| **BR-BIZ-09** | Không xóa Master Data đang hoạt động | Không được xóa loại phòng đang có booking `CONFIRMED/CHECKED_IN`. Không được xóa món ăn đang có KOT `PENDING/COOKING`. Không được xóa tour đang có booking `CONFIRMED`. | UC04 | 🔴 Critical |
| **BR-BIZ-10** | Right to Deletion chỉ sau check-out | Guest chỉ được yêu cầu xóa dữ liệu khi **không còn booking nào** với status `CONFIRMED` hoặc `CHECKED_IN`. | UC05 | 🔴 Critical |

---

### BR-BIZ-11 đến BR-BIZ-22: Module 2 — Room Reservation & Front Desk

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-BIZ-11** | Ngày Check-in hợp lệ | Check-in date phải ≥ ngày hiện tại. Check-out date phải > Check-in date. Số đêm tối thiểu = 1. Số đêm tối đa = 30 (có thể cấu hình). | UC06, UC07 | 🟠 High |
| **BR-BIZ-12** | **STRICT CONCURRENCY — Chống Double-Booking Phòng** | ⚠️ **Rule quan trọng nhất của Module 2.** Một phòng vật lý (physical room) hoặc loại phòng không được phép bị đặt bởi 2 khách cho cùng khoảng thời gian chồng lấp. Triển khai bằng: `SELECT FOR UPDATE` trong DB transaction khi confirm booking. | UC07 | 🔴 Critical |
| **BR-BIZ-13** | Lock phòng 10 phút khi đang thanh toán | Từ khi Guest click "Xác nhận đặt" đến khi nhận Webhook thanh toán, hệ thống LOCK phòng 10 phút. Sau 10 phút nếu không có xác nhận thanh toán → tự động release lock. | UC07 | 🔴 Critical |
| **BR-BIZ-14** | Tiền cọc = 30% tổng giá trị | Khi đặt phòng, Guest bắt buộc đặt cọc 30% tổng giá trị booking (có thể cấu hình). Chỉ sau khi cọc thành công, booking mới có `status = CONFIRMED`. | UC07 | 🟠 High |
| **BR-BIZ-15** | Chính sách Hoàn cọc > 48 giờ | Hủy đặt phòng trước > 48 giờ so với check-in date → Hoàn **100%** tiền cọc trong vòng 5-7 ngày làm việc. Thời điểm hủy được tính theo múi giờ UTC+7. | UC07 | 🔴 Critical |
| **BR-BIZ-16** | Chính sách KHÔNG Hoàn cọc ≤ 48 giờ | Hủy đặt phòng trong vòng 48 giờ hoặc ít hơn trước check-in date → **Không hoàn cọc**. Hệ thống gửi Email xác nhận chính sách này tại thời điểm Guest đặt phòng (phải có consent). | UC07 | 🔴 Critical |
| **BR-BIZ-17** | Check-in chỉ từ 14:00 | Thời gian check-in tiêu chuẩn từ **14:00** (có thể cấu hình). Early check-in phụ thuộc vào tình trạng phòng. Hệ thống hiển thị giờ check-in tiêu chuẩn trên trang xác nhận booking. | UC09 | 🟡 Medium |
| **BR-BIZ-18** | Check-out trước 12:00 | Thời gian check-out tiêu chuẩn trước **12:00** (có thể cấu hình). Late check-out có thể áp dụng phụ phí (cần cấu hình Admin). | UC09 | 🟡 Medium |
| **BR-BIZ-19** | **Consolidated Billing Gate — Chặn Check-out** | ⚠️ **Business Rule nghiệp vụ quan trọng nhất.** Receptionist **KHÔNG THỂ** hoàn tất Check-out nếu Guest còn BẤT KỲ khoản nợ nào chưa thanh toán trong Guest_Folio (F&B orders, Tour bookings). Hệ thống phải validate và chặn ở cả tầng UI và API. | UC09 | 🔴 Critical |
| **BR-BIZ-20** | Room Status Machine bắt buộc | Trạng thái phòng phải tuân theo state machine: `VACANT_CLEAN` → `OCCUPIED_CLEAN` → `OCCUPIED_DIRTY` → `VACANT_DIRTY` → (Housekeeping) → `VACANT_CLEAN`. Không được bỏ qua bước trung gian. | UC10 | 🟠 High |
| **BR-BIZ-21** | Phòng MAINTENANCE không được đặt | Phòng có `status = MAINTENANCE` không hiển thị trong danh sách tìm kiếm của Guest và không được Receptionist chọn khi Check-in. | UC10 | 🟠 High |
| **BR-BIZ-22** | Gán phòng vật lý khi Check-in | Khi Check-in, Receptionist PHẢI gán số phòng vật lý cụ thể (VD: 201, 302) cho booking. Không thể check-in mà không có số phòng. | UC09 | 🔴 Critical |

---

### BR-BIZ-23 đến BR-BIZ-30: Module 3 — Restaurant POS & Room Service

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-BIZ-23** | Room Service chỉ cho Guest đang CHECKED_IN | Chức năng đặt món giao phòng (Room Service) chỉ khả dụng cho Guest có booking `status = CHECKED_IN`. Hệ thống kiểm tra ở tầng API trước khi hiển thị menu. | UC11 | 🔴 Critical |
| **BR-BIZ-24** | Room Service 24/7 (Chuẩn 5 sao TCVN 4391:2015) | Resort 5 sao theo chuẩn TCVN 4391:2015 phải cung cấp Room Service 24/7. Hệ thống không được giới hạn giờ đặt món (nhưng menu có thể khác theo ca). | UC11 | 🟡 Medium |
| **BR-BIZ-25** | KOT không rollback trạng thái | KOT đã chuyển sang `COOKING` không được rollback về `PENDING`. KOT đã `DELIVERED` không được chỉnh sửa (chỉ Admin mới có quyền void với lý do đặc biệt). | UC13 | 🟠 High |
| **BR-BIZ-26** | **STRICT CONCURRENCY — Chống Double-Booking Bàn** | Tương tự phòng, bàn ăn không thể bị đặt bởi 2 nhóm khách cho cùng time slot. Triển khai bằng DB lock khi confirm đặt bàn. | UC12 | 🔴 Critical |
| **BR-BIZ-27** | Charge to Room chỉ với Checked-in Guest | Chỉ Guest có booking `CHECKED_IN` được phép Charge to Room. Guest vãng lai ăn tại nhà hàng (không ở phòng) phải thanh toán ngay tại quầy. | UC14 | 🔴 Critical |
| **BR-BIZ-28** | KOT phải có ít nhất 1 item | Không thể tạo KOT rỗng (không có món nào). Validation ở cả frontend và backend. | UC11 | 🟡 Medium |
| **BR-BIZ-29** | Ghi nhận thời gian KOT | Hệ thống phải ghi timestamp cho mỗi transition của KOT: `created_at`, `cooking_started_at`, `delivered_at`. Dùng để phân tích KPI bếp. | UC13 | 🟡 Medium |
| **BR-BIZ-30** | Menu SOLD_OUT tự động ẩn | Món ăn có `status = SOLD_OUT` tự động ẩn khỏi menu hiển thị cho Guest. Staff mới được thấy trong kitchen view. | UC11 | 🟡 Medium |

### BR-BIZ-26A đến BR-BIZ-26E: Bổ sung UC25 — Manage Table Reservations & Seating

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-BIZ-26A** | Hostess Board mặc định theo ngày hiện tại | Khi F&B Staff mở `Table Reservation & Hostess Board`, hệ thống phải mặc định lọc theo `reservation_date = today` và sắp xếp theo `slot_start` để phục vụ tiếp đón trong ngày. | UC25 | 🟠 High |
| **BR-BIZ-26B** | Table Reservation State Machine | Vòng đời đặt bàn phải đi theo luồng hợp lệ: `CONFIRMED` → `SEATED` → `COMPLETED`; hoặc `CONFIRMED` → `CANCELLED` / `NO_SHOW`. Không được chuyển trạng thái nhảy cóc nếu không có quyền quản lý. | UC25 | 🔴 Critical |
| **BR-BIZ-26C** | No-Show Policy 30 phút | Bàn đặt trước chỉ được giữ tối đa 30 phút sau `slot_start`. Sau thời điểm này, F&B Staff được phép đánh dấu `NO_SHOW` và hệ thống phải giải phóng slot để nhận khách khác. | UC25 | 🟠 High |
| **BR-BIZ-26D** | Đổi bàn phải kiểm tra sức chứa và slot trống | Khi đổi bàn, hệ thống phải chỉ cho phép chọn bàn mới còn trống trong cùng `slot_start` - `slot_end` và có `capacity >= party_size`. | UC25 | 🟠 High |
| **BR-BIZ-26E** | Walk-in phải tạo reservation record | Với khách vãng lai không đặt trước, F&B Staff phải tạo nhanh một bản ghi đặt bàn trước khi chuyển bàn sang `SEATED`, để dữ liệu vận hành và báo cáo không bị mất dấu. | UC25 | 🟡 Medium |

---

### BR-BIZ-31 đến BR-BIZ-38: Module 4 — Tour Booking & Feedback

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-BIZ-31** | **STRICT CONCURRENCY — Chống Over-booking Tour** | `available_slots` phải được trừ trong DB transaction để tránh tình huống 2 Guest cùng đặt slot cuối cùng. Sử dụng `UPDATE ... WHERE available_slots >= participants_count`. | UC16 | 🔴 Critical |
| **BR-BIZ-32** | Không đặt Tour quá khứ | Guest không thể đặt tour cho ngày đã qua hoặc ngày hiện tại (với tour khởi hành trong < 2 giờ). | UC16 | 🟠 High |
| **BR-BIZ-33** | QR Code vé Tour | Sau khi đặt tour thành công, hệ thống tạo QR Code duy nhất cho từng booking tour và gửi qua Email/SMS. QR Code phải chứa: `TourBookingID`, `TourDate`, `ParticipantCount`, chữ ký số. | UC16 | 🟠 High |
| **BR-BIZ-34** | Tour Guide chỉ xem Manifest của mình | Tour Guide chỉ được xem danh sách khách của các tour được phân công cho mình trong ngày. Không được xem tour của Guide khác. Enforce ở tầng API. | UC17 | 🔴 Critical |
| **BR-BIZ-35** | Review chỉ sau trải nghiệm | Guest chỉ có thể gửi review/rating sau khi: (a) Check-out thành công HOẶC (b) Hoàn thành tour (Tour Guide đóng Manifest). Không cho phép review trước khi trải nghiệm. | UC18 | 🟠 High |
| **BR-BIZ-36** | Mỗi booking = Một review | Guest chỉ được gửi **1 review** cho mỗi lần ở phòng và **1 review** cho mỗi lần đặt tour. Không được gửi review trùng lặp. | UC18 | 🟡 Medium |
| **BR-BIZ-37** | Review pending trước khi public | Review của Guest có `status = PENDING_MODERATION`. Chỉ sau khi Admin duyệt (`status = APPROVED`) mới hiển thị trên trang public. | UC18, UC19 | 🟠 High |
| **BR-BIZ-38** | Thời hạn gửi Review | Guest có tối đa **30 ngày** sau check-out hoặc kết thúc tour để gửi review. Sau 30 ngày, link review hết hạn. | UC18 | 🟡 Medium |

---

### BR-BIZ-39 đến BR-BIZ-48: Module 5 — Consolidated Billing & Dashboards

| ID | Tên Rule | Nội dung chi tiết | UC Liên quan | Mức độ |
| :--- | :--- | :--- | :--- | :---: |
| **BR-BIZ-39** | **Consolidated Invoice = Tổng hợp BẮT BUỘC** | Hóa đơn tổng hợp phải bao gồm **100% các khoản phát sinh** trong Guest_Folio: Room Charges + F&B Charges + Tour Charges + Thuế VAT. Không được phép bỏ sót bất kỳ khoản nào. Đây là nghiệp vụ then chốt nhất của Module 5. | UC20 | 🔴 Critical |
| **BR-BIZ-40** | Tính Thuế VAT | VAT được tính trên tổng doanh thu trước thuế theo tỷ lệ quy định (mặc định 8% VAT theo Nghị định 15/2022/NĐ-CP đối với dịch vụ lưu trú và du lịch). Admin có thể cấu hình tỷ lệ VAT. | UC20 | 🔴 Critical |
| **BR-BIZ-41** | Tiền cọc được khấu trừ vào Invoice | Số tiền cọc đã thanh toán khi đặt phòng (UC07) phải được **tự động khấu trừ** vào Consolidated Invoice khi check-out. Guest chỉ trả phần chênh lệch. | UC20 | 🔴 Critical |
| **BR-BIZ-42** | Invoice Immutable sau khi Paid | Sau khi Invoice có `status = PAID`, **không được phép** chỉnh sửa bất kỳ trường nào. Nếu cần điều chỉnh, phải tạo Credit Note (phiếu điều chỉnh) riêng. Chỉ Admin mới có quyền tạo Credit Note. | UC21 | 🔴 Critical |
| **BR-BIZ-43** | Phương thức thanh toán | Hệ thống chấp nhận: (1) Tiền mặt (VND), (2) Thẻ tín dụng/ghi nợ qua Payment Gateway, (3) Chuyển khoản (với mã xác nhận). Không chấp nhận thanh toán một phần (partial payment) trừ khi Admin cấu hình đặc biệt. | UC21 | 🟠 High |
| **BR-BIZ-44** | USALI Revenue Classification | Doanh thu phải phân loại đúng theo chuẩn USALI: **Rooms Revenue** (tiền phòng thuần), **Food & Beverage Revenue** (doanh thu F&B), **Minor Operated Departments** (doanh thu tour/hoạt động). Không được gộp chung. | UC23 | 🟠 High |
| **BR-BIZ-45** | Occupancy Rate Calculation | `Occupancy_Rate (%) = (Số phòng đang CHECKED_IN / Tổng số phòng active) × 100`. Phòng `MAINTENANCE` không tính vào tổng số phòng active. | UC22 | 🟡 Medium |
| **BR-BIZ-46** | Night Audit / Daily Closing | Hệ thống phải có chức năng "Đóng sổ ngày" (Night Audit): (1) Tổng kết doanh thu ngày, (2) Roll-over sang ngày mới, (3) Tự động post room charges vào Guest Folio cho mỗi đêm. | UC22, UC23 | 🟡 Medium |
| **BR-BIZ-47** | Báo cáo Excel phải có đủ Sheet | File Excel xuất ra phải có tối thiểu: Sheet "Summary", Sheet "Rooms Revenue", Sheet "F&B Revenue", Sheet "Tour Revenue", Sheet "Invoice List". | UC24 | 🟡 Medium |
| **BR-BIZ-48** | PDF Report có chữ ký điện tử | File PDF báo cáo tài chính phải có Logo resort, tên Manager ký duyệt, và timestamp xuất báo cáo. | UC24 | 🟡 Medium |

---

## PHẦN III — BUSINESS RULES TOÀN VẸN DỮ LIỆU (BR-DATA)

| ID | Tên Rule | Nội dung chi tiết | Áp dụng tại |
| :--- | :--- | :--- | :--- |
| **BR-DATA-01** | Khóa ngoại toàn vẹn | Mọi quan hệ FK trong DB phải có `ON DELETE RESTRICT` (không xóa cascade) để tránh mất dữ liệu quan trọng. | DB Schema |
| **BR-DATA-02** | Dữ liệu tiền tệ | Mọi giá trị tiền tệ (giá phòng, tiền cọc, tổng hóa đơn...) lưu kiểu `DECIMAL(15,2)`. **Không dùng FLOAT hay DOUBLE** để tránh sai số làm tròn. | DB Schema |
| **BR-DATA-03** | Timestamp bắt buộc | Mọi bảng trong DB phải có `created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` và `updated_at TIMESTAMP NOT NULL ON UPDATE CURRENT_TIMESTAMP`. | DB Schema |
| **BR-DATA-04** | Soft Delete thay vì Hard Delete | Dữ liệu nghiệp vụ (Booking, KOT, Invoice, Review) không được xóa vật lý (hard delete). Dùng cột `deleted_at` hoặc `is_deleted = TRUE` để soft delete. | DB Schema |
| **BR-DATA-05** | UUID cho Primary Key | Dùng **UUID v4** làm Primary Key cho các bảng nghiệp vụ chính (User, Booking, Invoice, KOT, TourBooking). Tránh sequential integer ID để bảo mật (prevent enumeration attack). | DB Schema |
| **BR-DATA-06** | Guest_Folio phải linked với Booking | Mỗi bản ghi trong `Guest_Folio` BẮT BUỘC có `booking_id` hợp lệ. Không cho phép Folio item "mồ côi" (orphan records). | DB Schema |
| **BR-DATA-07** | Unique constraint Email | `users.email` phải có `UNIQUE INDEX`. Một email chỉ được đăng ký 1 tài khoản. | DB Schema |
| **BR-DATA-08** | Booking status transitions hợp lệ | `Booking.status` chỉ được chuyển theo luồng: `PENDING_PAYMENT` → `CONFIRMED` → `CHECKED_IN` → `CHECKED_OUT`. Hoặc `CONFIRMED` → `CANCELLED`. Không được nhảy cóc (VD: `PENDING` → `CHECKED_OUT`). | Business Logic |
| **BR-DATA-05A** | Unique active table slot | Bảng đặt bàn phải có ràng buộc tương đương `uq_dat_ban_slot UNIQUE (ban_an_id, reservation_date, slot_start, active_slot)` để đảm bảo không có 2 lượt đặt hoạt động (`active_slot = 'Y'`) trùng bàn và trùng khung giờ. Khi `CANCELLED`, `NO_SHOW`, `COMPLETED`, `active_slot` phải được giải phóng. | UC12, UC25 |

---

## PHẦN IV — BUSINESS RULES KỸ THUẬT (BR-TECH)

| ID | Tên Rule | Nội dung chi tiết | Áp dụng tại |
| :--- | :--- | :--- | :--- |
| **BR-TECH-01** | API Rate Limiting | Public API endpoints (search, login): tối đa **100 requests/minute/IP**. Booking API: **10 requests/minute/User**. Vượt quá → HTTP 429 Too Many Requests. | API Gateway |
| **BR-TECH-02** | Idempotent Payment | Mỗi yêu cầu thanh toán phải có `idempotency_key` duy nhất để tránh charge double nếu client retry. Payment Gateway phải trả cùng kết quả cho cùng idempotency_key. | UC07, UC21 |
| **BR-TECH-03** | Webhook Security | Webhook từ Payment Gateway phải được xác thực bằng **HMAC-SHA256 signature** (Stripe-Signature / VNPay checksum). Bỏ qua webhook không có chữ ký hợp lệ. | UC07, UC21 |
| **BR-TECH-04** | Real-time KOT bằng WebSocket | Kitchen Dashboard phải nhận thông báo KOT mới trong vòng **< 3 giây** từ khi Guest đặt món. Dùng WebSocket hoặc Server-Sent Events (SSE). SLA: 99.5% uptime cho real-time channel. | UC11, UC13 |
| **BR-TECH-05** | API timeout cho External Services | OpenWeather API: timeout 3 giây. Google Maps: timeout 5 giây. Payment Gateway: timeout 30 giây. Nếu timeout → hiển thị thông báo lỗi thân thiện, không crash app. | UC15, UC07, UC21 |
| **BR-TECH-06** | Graceful Degradation | Nếu Weather/Map API không khả dụng, trang Tour vẫn hiển thị thông tin tour. Chỉ ẩn widget thời tiết/bản đồ và hiển thị thông báo "Tính năng tạm thời không khả dụng". | UC15 |
| **BR-TECH-07** | Image Validation | File ảnh upload phải: (1) Kiểm tra MIME type thực tế (không tin header client), (2) Giới hạn 5MB, (3) Chỉ chấp nhận JPG/PNG/WEBP/PDF. Resize ảnh phòng/tour về max 2048x1536 pixels. | UC02, UC04 |
| **BR-TECH-08** | Logging & Monitoring | Mọi request đến API phải ghi log: `[timestamp, method, path, user_id, status_code, response_time_ms]`. Error rate > 5% trong 5 phút → Alert cho Dev team. | System-wide |

---

## PHẦN V — BẢNG TÓM TẮT BUSINESS RULES THEO ĐỘ ƯU TIÊN

### 5.1 Business Rules Mức 🔴 Critical — PHẢI triển khai trước khi launch

| # | BR ID | Mô tả ngắn |
| :---: | :--- | :--- |
| 1 | BR-LEGAL-01 | Mã hóa AES-256 dữ liệu nhạy cảm (Passport/CCCD) |
| 2 | BR-LEGAL-02 | Đồng ý tường minh (Explicit Consent) trước thu thập dữ liệu |
| 3 | BR-LEGAL-03 | Xử lý Right to Deletion trong 72 giờ |
| 4 | BR-LEGAL-05 | Audit Log bắt buộc cho mọi thao tác dữ liệu nhạy cảm |
| 5 | BR-LEGAL-07 | HTTPS/TLS 1.3 bắt buộc cho mọi endpoints |
| 6 | BR-LEGAL-11 | Thu thập đủ thông tin khai báo tạm trú khi Check-in |
| 7 | BR-LEGAL-16 | Hiển thị cảnh báo an toàn bắt buộc cho Tour |
| 8 | BR-LEGAL-18 | Chính sách hoàn tiền tour phải rõ ràng, có consent |
| 9 | BR-BIZ-01 | Mật khẩu bcrypt, không lưu plaintext |
| 10 | BR-BIZ-12 | **Strict Concurrency — Chống Double-Booking Phòng** |
| 11 | BR-BIZ-13 | Lock phòng 10 phút trong quá trình thanh toán |
| 12 | BR-BIZ-14 | Tiền cọc 30% bắt buộc khi đặt phòng |
| 13 | BR-BIZ-15 | Hoàn 100% cọc nếu hủy > 48 giờ |
| 14 | BR-BIZ-16 | Không hoàn cọc nếu hủy ≤ 48 giờ |
| 15 | BR-BIZ-19 | **Consolidated Billing Gate — Chặn Check-out khi còn nợ** |
| 16 | BR-BIZ-22 | Bắt buộc gán số phòng vật lý khi Check-in |
| 17 | BR-BIZ-23 | Room Service chỉ cho Guest đang CHECKED_IN |
| 18 | BR-BIZ-26 | **Strict Concurrency — Chống Double-Booking Bàn ăn** |
| 19 | BR-BIZ-27 | Charge to Room chỉ cho Guest CHECKED_IN |
| 20 | BR-BIZ-26B | Table Reservation State Machine cho UC25 |
| 21 | BR-DATA-05A | Unique active table slot cho UC12/UC25 |
| 22 | BR-BIZ-31 | **Strict Concurrency — Chống Over-booking Tour** |
| 23 | BR-BIZ-34 | Tour Guide chỉ xem manifest tour của mình |
| 24 | BR-BIZ-39 | Consolidated Invoice phải gộp 100% khoản phát sinh |
| 25 | BR-BIZ-40 | Tính thuế VAT đúng quy định |
| 26 | BR-BIZ-41 | Khấu trừ tiền cọc tự động vào Invoice |
| 27 | BR-BIZ-42 | Invoice Immutable sau khi Paid |
| 28 | BR-BIZ-09 | Không xóa Master Data đang active |
| 29 | BR-BIZ-10 | Right to Deletion chỉ sau khi không còn booking active |
| 30 | BR-DATA-05 | UUID cho PK — bảo mật enumeration |
| 31 | BR-TECH-02 | Idempotent Payment (tránh charge double) |
| 32 | BR-TECH-03 | Webhook HMAC-SHA256 validation |

---

### 5.2 Ma trận Risk — Business Rules theo Xác suất & Tác động

| Business Rule | Xác suất xảy ra | Tác động nếu vi phạm | Risk Level |
| :--- | :---: | :---: | :---: |
| BR-BIZ-12 (Double-Booking Phòng) | Cao | Nghiêm trọng (mất uy tín, bồi thường) | 🔴 **CRITICAL** |
| BR-BIZ-19 (Check-out Gate) | Trung bình | Nghiêm trọng (thất thoát doanh thu) | 🔴 **CRITICAL** |
| BR-LEGAL-02 (Explicit Consent) | Cao | Nghiêm trọng (phạt pháp lý NĐ 356) | 🔴 **CRITICAL** |
| BR-BIZ-26B (Table Seating State Machine) | Trung bình | Cao (sai trạng thái bàn, mất slot, phục vụ nhầm khách) | 🔴 **CRITICAL** |
| BR-BIZ-31 (Tour Over-booking) | Trung bình | Cao (khách không có chỗ, refund) | 🟠 **HIGH** |
| BR-LEGAL-03 (Right to Deletion 72h) | Thấp | Nghiêm trọng (vi phạm pháp lý) | 🟠 **HIGH** |
| BR-TECH-02 (Idempotent Payment) | Thấp | Nghiêm trọng (charge double) | 🟠 **HIGH** |
| BR-BIZ-26 (Double-Booking Bàn) | Trung bình | Trung bình (trải nghiệm khách xấu) | 🟡 **MEDIUM** |

---

## PHẦN VI — TRACEABILITY MATRIX (Mối liên hệ BR ↔ UC)

| Business Rule | UC01 | UC02 | UC03 | UC04 | UC05 | UC06 | UC07 | UC08 | UC09 | UC10 | UC11 | UC12 | UC13 | UC14 | UC15 | UC16 | UC17 | UC18 | UC19 | UC20 | UC21 | UC22 | UC23 | UC24 |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| BR-LEGAL-01 | | ✅ | | | ✅ | | | | | | | | | | | | | | | | | | | |
| BR-LEGAL-02 | | ✅ | | | ✅ | | | | | | | | | | | | | | | | | | | |
| BR-LEGAL-03 | | | | | ✅ | | | | | | | | | | | | | | | | | | | |
| BR-LEGAL-11 | | | | | | | | | ✅ | | | | | | | | | | | | | | | |
| BR-LEGAL-16 | | | | ✅ | | | | | | | | | | | ✅ | | | | | | | | | |
| BR-BIZ-01 | ✅ | | | | | | | | | | | | | | | | | | | | | | | |
| BR-BIZ-12 | | | | | | | ✅ | | | | | | | | | | | | | | | | | |
| BR-BIZ-14 | | | | | | | ✅ | | | | | | | | | | | | | | | | | |
| BR-BIZ-15 | | | | | | | ✅ | | | | | | | | | | | | | | | | | |
| BR-BIZ-19 | | | | | | | | | ✅ | | | | | | | | | | | ✅ | | | | |
| BR-BIZ-23 | | | | | | | | | | | ✅ | | | | | | | | | | | | | |
| BR-BIZ-31 | | | | | | | | | | | | | | | | ✅ | | | | | | | | |
| BR-BIZ-39 | | | | | | | | | | | | | | | | | | | | ✅ | | | | |
| BR-BIZ-42 | | | | | | | | | | | | | | | | | | | | | ✅ | | | |
| BR-BIZ-44 | | | | | | | | | | | | | | | | | | | | | | | ✅ | |

### 6.1 Bổ sung Traceability cho UC25

| Business Rule | UC25 | Ghi chú |
| :--- | :---: | :--- |
| BR-BIZ-26 | ✅ | Kế thừa rule chống double-booking bàn từ UC12 |
| BR-BIZ-26A | ✅ | Hostess Board mặc định lọc theo ngày hiện tại |
| BR-BIZ-26B | ✅ | State machine `CONFIRMED` → `SEATED` → `COMPLETED` / `CANCELLED` / `NO_SHOW` |
| BR-BIZ-26C | ✅ | No-show sau 30 phút và giải phóng slot |
| BR-BIZ-26D | ✅ | Đổi bàn phải kiểm tra slot trống và sức chứa |
| BR-BIZ-26E | ✅ | Walk-in phải có reservation record |
| BR-DATA-05A | ✅ | Unique active slot ở DB để bảo vệ concurrency |

---

## PHỤ LỤC — THUẬT NGỮ NGHIỆP VỤ (GLOSSARY)

| Thuật ngữ | Định nghĩa |
| :--- | :--- |
| **PMS** | Property Management System — Hệ thống quản lý khách sạn/resort |
| **POS** | Point of Sale — Hệ thống quản lý điểm bán hàng (nhà hàng) |
| **KOT** | Kitchen Order Ticket — Phiếu đặt món bếp, chuẩn nghiệp vụ F&B |
| **Guest Folio** | Hồ sơ chi phí tổng hợp của khách trong suốt kỳ lưu trú |
| **Charge to Room** | Thao tác ghi nợ chi phí F&B/Tour vào Guest Folio thay vì thanh toán ngay |
| **Consolidated Invoice** | Hóa đơn gộp = Tổng tất cả chi phí (Phòng + F&B + Tour) khi check-out |
| **USALI** | Uniform System of Accounts for the Lodging Industry — Chuẩn kế toán khách sạn quốc tế |
| **AHLEI** | American Hotel & Lodging Educational Institute — Tiêu chuẩn giáo dục nghiệp vụ lưu trú |
| **Night Audit** | Quy trình đóng sổ cuối ngày, roll-over business date |
| **Occupancy Rate** | Tỷ lệ lấp đầy phòng = (Phòng đang được thuê / Tổng phòng) × 100% |
| **Double-Booking** | Tình trạng 1 phòng/bàn bị đặt bởi 2 khách trong cùng thời gian |
| **Explicit Consent** | Đồng ý tường minh — Guest chủ động chọn "Tôi đồng ý" trước khi hệ thống thu thập dữ liệu nhạy cảm |
| **Anonymization** | Kỹ thuật che giấu thông tin cá nhân trong khi giữ lại dữ liệu thống kê |
| **Right to Deletion** | Quyền của người dùng yêu cầu xóa dữ liệu cá nhân (Điều 5, NĐ 356/2025) |
| **TCVN 4391:2015** | Tiêu chuẩn Việt Nam về phân loại và yêu cầu cho khách sạn 4-5 sao |

---

*Tài liệu Business Rules Register này được tạo bởi **BA Agent** theo phương pháp Use Case Modeling, song song với quá trình vẽ Use Case Diagram. Mọi Business Rules phải được review và sign-off bởi Tech Lead và Product Owner trước khi triển khai.*

**Tổng số Business Rules đã xác định: 65 rules nền + 6 UC25 supplemental rules (bao gồm 2 supplemental Critical, 3 High, 1 Medium)**
