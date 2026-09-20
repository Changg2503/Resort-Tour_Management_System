# PHÂN TÍCH RTM THÀNH 5 MAIN BUSINESS FLOWS (LUỒNG NGHIỆP VỤ CỐT LÕI)
## Dự án: PhucNguyen Resort & Tour Hub (SWP391-HOS-02)

| Thuộc tính | Chi tiết |
| :--- | :--- |
| **Hệ thống** | PhucNguyen Resort & Tour Hub Enterprise Information System |
| **Mã môn / Dự án** | SWP391-HOS-02 / ISP392 |
| **Tài liệu nguồn** | `Requirements_Traceability_Matrix.md`, `Business_Rules.md`, `UseCase_Specifications.md`, `Context_Analysis.md` |
| **Vai trò thiết kế** | Senior Solution Architect & Senior Business Analyst |
| **Tiêu chuẩn áp dụng** | UML 2.5.1, BPMN 2.0, NĐ 356/2025/NĐ-CP, Luật Cư trú 2020, Chuẩn tài chính khách sạn USALI |
| **Trạng thái** | Production Ready / Approved for Development & QA Execution |

---

## 1. TỔNG QUAN VÀ CHIẾN LƯỢC PHÂN RÃ LUỒNG NGHIỆP VỤ

### 1.1 Mục tiêu phân rã
Requirements Traceability Matrix (RTM) quản lý chi tiết **25 Use Cases**, **65 Business Rules + 6 UC25 supplemental rules** cùng **hàng trăm Test Cases**. Để đội ngũ phát triển (Frontend/Backend) và QA không bị phân mảnh khi triển khai theo từng chức năng đơn lẻ, RTM được tổng hợp thành **5 Luồng Nghiệp Vụ Cốt Lõi (Main Business Flows)** chạy xuyên suốt toàn bộ vòng đời phục vụ của khách (Guest Lifecycle):

```mermaid
graph LR
    F1["<b>FLOW 1:</b><br>Onboarding, Tìm kiếm<br>& Đặt phòng Đặt cọc"] --> F2["<b>FLOW 2:</b><br>Đón tiếp, Check-in<br>& Khai báo Tạm trú"]
    F2 --> F3["<b>FLOW 3:</b><br>Room Service, F&B,<br>Seating & Ghi nợ Folio"]
    F2 --> F4["<b>FLOW 4:</b><br>Đặt Tour, Manifest<br>& Đánh giá Trải nghiệm"]
    F3 --> F5["<b>FLOW 5:</b><br>Quyết toán Master Folio,<br>Check-out & Báo cáo USALI"]
    F4 --> F5
    F5 -.->|"Quyền xóa dữ liệu NĐ 356"| F1
    
    style F1 fill:#e1f5fe,stroke:#0288d1,stroke-width:2px;
    style F2 fill:#e8f5e9,stroke:#388e3c,stroke-width:2px;
    style F3 fill:#fff3e0,stroke:#f57c00,stroke-width:2px;
    style F4 fill:#f3e5f5,stroke:#7b1fa2,stroke-width:2px;
    style F5 fill:#ffebee,stroke:#d32f2f,stroke-width:2px;
```

---

## 2. CHI TIẾT 5 MAIN BUSINESS FLOWS

---

### 🌊 FLOW 1: GUEST ONBOARDING, ROOM SEARCH & GUARANTEED RESERVATION FLOW
*(Luồng Khách Đăng ký, Duyệt Phòng Trống & Đặt Phòng Có Đặt Cọc Bảo Đảm)*

#### 1. Mục tiêu nghiệp vụ (Business Objective)
Cho phép khách hàng vãng lai tiếp cận hệ thống, tìm kiếm phòng nghỉ theo thời gian thực với tính khả dụng chính xác 100%, bảo mật danh tính, thực hiện giữ phòng (holding lock) và thanh toán đặt cọc 50% qua cổng thanh toán trực tuyến nhằm bảo đảm booking hợp lệ.

#### 2. Phạm vi Use Cases & Business Rules
* **Use Cases phụ trách:** 
  * `UC01`: Đăng ký & Đăng nhập bảo mật
  * `UC02`: Quản lý Profile & Upload ID/Passport (Explicit Consent)
  * `UC06`: Tìm kiếm Phòng Trống
  * `UC07`: Đặt Phòng & Thanh Toán Đặt Cọc (Core UC)
* **Business Rules chi phối trực tiếp:**
  * `BR-LEGAL-01`, `BR-LEGAL-02`, `BR-LEGAL-07`: Thu thập consent rõ ràng, mã hóa dữ liệu nhạy cảm AES-256-GCM, bắt buộc HTTPS/TLS 1.3.
  * `BR-BIZ-01` đến `BR-BIZ-04`: Chuẩn mật khẩu BCrypt (cost $\ge$ 12), Rate limit lockout sau 5 lần sai, JWT Access 15m/Refresh 7d HttpOnly Cookie, xác thực Email bắt buộc trước khi giao dịch tài chính.
  * `BR-BIZ-11`: Tìm phòng theo khoảng thời gian thực tế, loại trừ phòng `OUT_OF_SERVICE` / `OCCUPIED`.
  * `BR-BIZ-12` (CRITICAL): Tạm giữ phòng tối đa **15 phút** (`PENDING_PAYMENT`). Hết 15 phút không thanh toán tự động nhả phòng về kho trống.
  * `BR-BIZ-13`: Bắt buộc đặt cọc tối thiểu **50%** tổng giá trị booking phòng.
  * `BR-BIZ-14`: Chính sách hoàn hủy: Miễn phí trước 48h (hoàn 100% cọc); phạt 50% cọc nếu hủy trong 24h-48h; không hoàn cọc nếu hủy dưới 24h.
  * `BR-DATA-02`, `BR-DATA-05`, `BR-DATA-08`: UUID v4, trạng thái Booking hữu hạn (`PENDING` $\to$ `CONFIRMED` $\to$ `CHECKED_IN` $\to$ `COMPLETED` / `CANCELLED`), ràng buộc toàn vẹn số tiền cọc.
  * `BR-TECH-01`, `BR-TECH-02`, `BR-TECH-03`, `BR-TECH-05`: Rate limit 100 req/min/IP, Khóa đồng thời (Optimistic Lock với `@Version`), Idempotency Key cho request thanh toán, Webhook bảo mật bằng chữ ký SHA256 HMAC.
* **Test Cases liên đới:** `TC-UC01-01` $\to$ `TC-UC01-08`, `TC-UC02-01` $\to$ `TC-UC02-06`, `TC-UC06-01` $\to$ `TC-UC06-04`, `TC-UC07-01` $\to$ `TC-UC07-09`.

#### 3. Tác nhân tham gia (Actors)
* **Chính (Primary):** Guest (Khách hàng)
* **Thứ cấp (Secondary/External):** Cổng thanh toán (VNPay / ZaloPay / Stripe Gateway), Mail Server (SMTP/SendGrid thông báo xác nhận cọc).

#### 4. Kịch bản vận hành chi tiết (Step-by-Step Sequence)
1. **Bước 1 (Search):** Khách chọn ngày Check-in, Check-out, số lượng người lớn/trẻ em và loại phòng mong muốn. Hệ thống truy vấn DB lọc các phòng có trạng thái khả dụng và không bị overlap bất kỳ booking nào (`UC06`).
2. **Bước 2 (Select & Lock):** Khách chọn phòng ưng ý và ấn "Đặt phòng". Hệ thống kích hoạt khóa hàng (Optimistic Lock) và tạo bản ghi Booking với trạng thái `PENDING_PAYMENT`, sinh bộ đếm ngược 15 phút (`BR-BIZ-12`, `UC07`).
3. **Bước 3 (Identity & Consent):** Khách điền thông tin người đặt hoặc đăng nhập (`UC01`). Hệ thống yêu cầu tick chọn "Đồng ý xử lý dữ liệu cá nhân theo NĐ 356/2025" (`BR-LEGAL-02`).
4. **Bước 4 (Payment Redirect):** Hệ thống tính toán chính xác số tiền cọc (50% tổng bill) kèm `Idempotency-Key` gửi sang Payment Gateway, điều hướng khách sang trang thanh toán bảo mật.
5. **Bước 5 (Webhook & Confirmation):** 
   * **Happy Path:** Khách thanh toán thành công $\to$ Gateway trả IPN Webhook về Server $\to$ Server verify chữ ký HMAC $\to$ Chuyển trạng thái Booking thành `CONFIRMED` $\to$ Sinh mã đặt phòng 8 ký tự alphanumeric $\to$ Bắn email xác nhận đính kèm chính sách nhận phòng.
   * **Timeout/Cancel Path:** Sau 15 phút không nhận được webhook thanh toán thành công $\to$ Background Job (Spring Scheduler/Quartz) quét và cập nhật Booking sang `EXPIRED`, nhả phòng về kho trống ngay lập tức.

---

### 🌊 FLOW 2: GUEST ARRIVAL, RECEPTION CHECK-IN & STATUTORY STAY DECLARATION FLOW
*(Luồng Đón Tiếp Tại Quầy Lễ Tân, Check-In, Kích Hoạt Folio & Khai Báo Tạm Trú Pháp Định)*

#### 1. Mục tiêu nghiệp vụ (Business Objective)
Quản lý chu trình khách đặt chân đến resort: đối soát booking, kiểm tra điều kiện buồng phòng thực tế, xác thực danh tính căn cước/hộ chiếu, gán số phòng vật lý, kích hoạt tài khoản thanh toán phòng (Master Folio) và trích xuất dữ liệu khai báo tạm trú chuyển tiếp cơ quan công an theo đúng Luật Cư trú 2020.

#### 2. Phạm vi Use Cases & Business Rules
* **Use Cases phụ trách:** 
  * `UC08`: Dashboard Khách Đến / Đi hàng ngày
  * `UC09`: Check-In Khách & Khai Báo Tạm Trú (Core UC)
  * `UC10`: Cập nhật Trạng thái Phòng Vật lý
  * `UC02`: Quản lý Profile & Đối chiếu CCCD/Passport gốc
* **Business Rules chi phối trực tiếp:**
  * `BR-LEGAL-11` (CRITICAL): Bắt buộc thu thập đủ 6 thông tin nhân thân: Họ tên, Ngày sinh, Giới tính, Số CCCD/Passport, Quốc tịch, Địa chỉ thường trú. Thiếu 1 trường $\to$ Chặn nút Check-in.
  * `BR-LEGAL-12`, `BR-LEGAL-13`, `BR-LEGAL-14`, `BR-LEGAL-15`: Phân luồng khách nội địa (CCCD) và khách ngoại quốc (Passport). Xuất báo cáo khai báo tạm trú trước 23h hàng ngày gửi Công an xã/phường (thông qua VNeID/file chuẩn). Dữ liệu lưu trữ tối thiểu 2 năm.
  * `BR-LEGAL-05`, `BR-LEGAL-06`: Nhân viên lễ tân chỉ được xem masked CCCD (`****1234`), ghi log toàn bộ truy vết thao tác.
  * `BR-BIZ-17`: Giờ Check-in tiêu chuẩn là 14:00. Check-in sớm trước 06:00 tính 100% tiền ngày; từ 06:00 - 12:00 tính 50% phụ thu.
  * `BR-BIZ-18`: Chỉ được gán và Check-in vào phòng vật lý có trạng thái buồng phòng là `CLEAN` hoặc `INSPECTED` (được Housekeeping duyệt). Tuyệt đối cấm check-in vào phòng `DIRTY` hoặc `OUT_OF_SERVICE`.
  * `BR-BIZ-19` (Giai đoạn khởi tạo): Khởi tạo một Master Folio duy nhất gắn với mã phòng và khách chính (`Guest_ID`), có số dư ban đầu ghi nhận số tiền cọc đã đóng (`DEPOSIT_CREDIT`).
  * `BR-BIZ-20`, `BR-BIZ-21`: Quản lý state transition buồng phòng: `AVAILABLE` $\to$ `OCCUPIED`.
* **Test Cases liên đới:** `TC-UC08-01` $\to$ `TC-UC08-03`, `TC-UC09-01` $\to$ `TC-UC09-07`, `TC-UC10-01` $\to$ `TC-UC10-04`.

#### 3. Tác nhân tham gia (Actors)
* **Chính (Primary):** Receptionist (Lễ tân), Guest (Khách lưu trú)
* **Hỗ trợ (Supporting):** Housekeeping Staff (Nhân viên buồng phòng)
* **Thứ cấp (Secondary/External):** Hệ thống Khai báo Lưu trú Công an (Cơ quan Nhà nước).

#### 4. Kịch bản vận hành chi tiết (Step-by-Step Sequence)
1. **Bước 1 (Arrival Monitoring):** Lễ tân theo dõi `UC08` (Dashboard Đến/Đi) lọc danh sách booking `CONFIRMED` dự kiến đến trong ngày (`Expected Arrivals`).
2. **Bước 2 (Room Verification):** Lễ tân kiểm tra bảng trạng thái buồng phòng (`UC10`). Nếu phòng đã được Housekeeping dọn sạch và chuyển sang `CLEAN` / `INSPECTED`, lễ tân tiến hành gán số phòng vật lý (ví dụ: Villa V102) cho booking.
3. **Bước 3 (ID Verification & Early Check-in check):** Khách xuất trình CCCD/Passport. Lễ tân quét/nhập thông tin định danh vào `UC09`. Nếu khách đến trước 14:00, hệ thống tự động cảnh báo và tính phụ thu Early Check-in theo `BR-BIZ-17`.
4. **Bước 4 (Enforce Legal Compliance):** Hệ thống kiểm tra tính đầy đủ của 6 trường pháp định (`BR-LEGAL-11`). Nếu thiếu $\to$ báo lỗi đỏ, khóa hành động Check-in. Nếu đủ $\to$ thông tin được mã hóa AES-256-GCM đưa vào DB.
5. **Bước 5 (Folio Activation & Key Handover):** Lễ tân ấn "Hoàn tất Check-In":
   * Trạng thái Booking chuyển thành `CHECKED_IN`.
   * Trạng thái phòng vật lý V102 chuyển thành `OCCUPIED`.
   * Hệ thống tự động tạo Master Folio cho V102, ghi nhận khoản Credit bằng đúng số tiền cọc đã trả tại Flow 1.
   * Giao chìa khóa/thẻ phòng cho khách.
6. **Bước 6 (Statutory Export):** Định kỳ 21h00-22h30 hàng ngày, Lễ tân trưởng xuất báo cáo Khai báo Lưu trú (`UC24` / `BR-LEGAL-12`) để nộp cho cơ quan công an sở tại.

---

### 🌊 FLOW 3: IN-STAY POINT OF SALE, ROOM SERVICE & ATOMIC FOLIO CHARGING FLOW
*(Luồng Sử Dụng Dịch Vụ Ẩm Thực Tại Chỗ, Room Service KOT & Tích Hợp Ghi Nợ Phòng)*

#### 1. Mục tiêu nghiệp vụ (Business Objective)
Cung cấp dịch vụ ẩm thực nhà hàng và Room Service cao cấp cho khách đang lưu trú tại resort; quản lý đặt bàn, tiếp đón, xếp chỗ, đổi bàn, hoàn tất bữa ăn và xử lý no-show; vận hành luồng phiếu chế biến nhà bếp điện tử (Kitchen Order Ticket - KOT); và quan trọng nhất là cơ chế tích hợp cho phép tính toàn bộ chi phí đồ ăn, thức uống, minibar trực tiếp vào hóa đơn tiền phòng (Charge to Room Folio) với hạn mức tín dụng được kiểm soát tự động.

#### 2. Phạm vi Use Cases & Business Rules
* **Use Cases phụ trách:**
  * `UC11`: Đặt Món Ăn Room Service (Qua App/Web Portal)
  * `UC12`: Đặt Bàn Nhà Hàng
  * `UC13`: Quản lý KOT (Kitchen Order Ticket - Bếp & Quầy Bar)
  * `UC14`: Charge to Room Folio Integration (Core UC)
  * `UC25`: Quản lý Đặt Bàn & Seating (Hostess Board, Seat Guest, Complete, No-Show)
* **Business Rules chi phối trực tiếp:**
  * `BR-BIZ-23` (CRITICAL): Chỉ tài khoản khách có phòng đang ở trạng thái **`CHECKED_IN`** mới được kích hoạt tính năng Room Service và Charge to Room. Khách vãng lai hoặc booking đã Checkout bị chặn hoàn toàn.
  * `BR-BIZ-24`: Phí dịch vụ Room Service ban đêm (22:00 - 06:00) tự động cộng phụ thu 15% vào giá niêm yết.
  * `BR-BIZ-25`: Trạng thái KOT bắt buộc chuyển đổi theo quy chuẩn 1 chiều: `RECEIVED` $\to$ `PREPARING` $\to$ `READY` $\to$ `DELIVERED` $\to$ `BILLED`. Không được nhảy cóc bước.
  * `BR-BIZ-26`: Đặt bàn nhà hàng phải trước ít nhất 2 giờ; hủy bàn trước 1 giờ không mất phí.
  * `BR-BIZ-26A` đến `BR-BIZ-26E`: Hostess Board mặc định theo ngày hiện tại; state machine đặt bàn `CONFIRMED` $\to$ `SEATED` $\to$ `COMPLETED` hoặc `CANCELLED` / `NO_SHOW`; no-show sau 30 phút; đổi bàn phải kiểm tra slot trống và sức chứa; walk-in phải tạo reservation record.
  * `BR-BIZ-27` (CRITICAL): Hạn mức ghi nợ phòng (**Room Credit Limit**): Mặc định là 5,000,000 VNĐ. Nếu tổng dư nợ các dịch vụ chưa thanh toán vượt quá Credit Limit, hệ thống lập tức từ chối lệnh Charge to Room và yêu cầu khách thanh toán ngay tại quầy POS hoặc đặt cọc bổ sung.
  * `BR-BIZ-28`: Khi KOT đã chuyển sang `PREPARING` trở đi, khách không được phép tự ý hủy món (trừ khi có sự can thiệp của Quản lý F&B).
  * `BR-DATA-02`, `BR-DATA-06`: Tính nguyên tử (Atomicity) của giao dịch: Ghi nhận giao dịch vào Folio và trừ tồn kho nguyên liệu/minibar phải nằm trong cùng một Database Transaction. Nếu một bên fail, rollback toàn bộ.
  * `BR-DATA-05A`: Ràng buộc unique active table slot `uq_dat_ban_slot` bảo vệ tuyệt đối việc không có 2 lượt đặt bàn hoạt động trùng `ban_an_id`, `reservation_date`, `slot_start`.
  * `BR-TECH-04`: Giao tiếp Realtime giữa POS $\to$ Màn hình Bếp (Kitchen Display System - KDS) qua WebSocket/STOMP với độ trễ $< 500ms$.
* **Test Cases liên đới:** `TC-UC11-01` $\to$ `TC-UC11-05`, `TC-UC12-01` $\to$ `TC-UC12-04`, `TC-UC25-01` $\to$ `TC-UC25-07`, `TC-UC13-01` $\to$ `TC-UC13-05`, `TC-UC14-01` $\to$ `TC-UC14-04`.

#### 3. Tác nhân tham gia (Actors)
* **Chính (Primary):** Guest (Khách `CHECKED_IN`), Service Staff (Nhân viên phục vụ F&B/POS), Hostess/F&B Staff (xếp bàn)
* **Hỗ trợ (Supporting):** Kitchen Staff / Chef (Đầu bếp quầy Bar), Receptionist (Quản lý hạn mức nợ).

#### 4. Kịch bản vận hành chi tiết (Step-by-Step Sequence)
1. **Bước 1 (Table Arrival & Seating):** F&B Staff mở `Table Reservation & Hostess Board` (`UC25`). Hệ thống mặc định lọc các lượt đặt bàn trong ngày, sắp xếp theo `slot_start`. Khi khách đến, nhân viên tìm theo tên/SĐT/mã đặt bàn, xác nhận `party_size`, bàn được gán và chuyển trạng thái `CONFIRMED` $\to$ `SEATED`.
2. **Bước 2 (No-Show / Table Change Handling):** Nếu khách không đến sau 30 phút kể từ `slot_start`, nhân viên đánh dấu `NO_SHOW` và hệ thống giải phóng `active_slot`. Nếu khách muốn đổi bàn, hệ thống chỉ cho phép chọn bàn trống trong cùng slot và có `capacity >= party_size`.
3. **Bước 3 (Menu Browsing & Order):** Khách tại phòng V102 quét mã QR hoặc mở app, chọn menu Room Service (`UC11`). Hệ thống kiểm tra Session: Khách thỏa mãn điều kiện `CHECKED_IN` tại V102 (`BR-BIZ-23`).
4. **Bước 4 (Payment Option Selection):** Khách chọn hình thức "Ghi nợ vào hóa đơn phòng (Charge to Room)" (`UC14`).
5. **Bước 5 (Credit Limit & Folio Validation):** 
   * Service API gọi sang Module Billing kiểm tra: Phòng V102 có Master Folio active không?
   * Tính toán: $\text{Current Outstanding} + \text{New Order Amount} \le 5,000,000 \text{ VNĐ}$ (`BR-BIZ-27`).
   * Nếu hợp lệ $\to$ Chấp thuận giao dịch; nếu vượt hạn mức $\to$ Báo lỗi "Vượt hạn mức nợ phòng, vui lòng thanh toán trực tiếp".
6. **Bước 6 (KOT Dispatch):** Đơn hàng được đẩy tức thời qua WebSocket xuống màn hình bếp (`UC13`, `BR-TECH-04`). KOT chuyển trạng thái `RECEIVED` $\to$ `PREPARING`.
7. **Bước 7 (Cooking, Delivery & Table Completion):** Khi bếp hoàn thành, ấn `READY`. Nhân viên giao đồ ăn/phục vụ tại bàn, khách ký nhận điện tử trên POS Tablet $\to$ KOT chuyển `DELIVERED`. Khi khách rời bàn, F&B Staff chuyển reservation `SEATED` $\to$ `COMPLETED`.
8. **Bước 8 (Atomic Folio Posting):** Hệ thống ghi nhận một dòng `Debit Entry` (Ví dụ: `+450,000 VNĐ - In-room Dining`) vào Master Folio của V102 kèm mã KOT tham chiếu. Số dư nợ phòng tăng lên tương ứng (`BR-DATA-06`).

---

### 🌊 FLOW 4: TOUR DISCOVERY, GROUP BOOKING, MANIFEST DISPATCH & POST-TRIP REVIEW FLOW
*(Luồng Khám Phá Tour Du Lịch, Đặt Tour Đoàn, Điều Phối Danh Sách Manifest & Đánh Giá Chất Lượng)*

#### 1. Mục tiêu nghiệp vụ (Business Objective)
Mở rộng doanh thu ngoài buồng phòng thông qua hệ thống Tour lữ hành trải nghiệm địa phương: cung cấp thông tin trực quan kèm thời tiết và bản đồ số; xử lý đặt tour với bảo hiểm du lịch bắt buộc theo Luật Du lịch 2017; tự động tạo danh sách hành khách (Manifest) cho Hướng dẫn viên; và kiểm soát đánh giá chất lượng khép kín sau tour.

#### 2. Phạm vi Use Cases & Business Rules
* **Use Cases phụ trách:**
  * `UC15`: Duyệt Tour & Xem Thời Tiết / Bản Đồ Số
  * `UC16`: Đặt Tour Du Lịch & Mua Bảo Hiểm (Core UC)
  * `UC17`: Xem & Điểm Danh Manifest Danh Sách Khách Đi Tour
  * `UC18`: Gửi Đánh Giá & Chấm Điểm 5 Sao
  * `UC19`: Kiểm Duyệt Đánh Giá (Admin Review Moderation)
* **Business Rules chi phối trực tiếp:**
  * `BR-LEGAL-16`, `BR-LEGAL-17` (CRITICAL): Bắt buộc đính kèm Hợp đồng Du lịch điện tử và **Bảo hiểm Du lịch bắt buộc** (theo Điều 15 Luật Du lịch 2017). Mọi thành viên trong booking tour phải cung cấp Họ tên + Năm sinh/CCCD để mua gói bảo hiểm.
  * `BR-LEGAL-18`: Tour Guide phụ trách đoàn bắt buộc phải có Thẻ Hướng dẫn viên du lịch còn hiệu lực được lưu trong Master Data.
  * `BR-LEGAL-19`: Tối đa 25 khách / 1 Hướng dẫn viên cho các tour mạo hiểm/địa hình đồi núi; tối đa 40 khách cho tour di tích/thành phố.
  * `BR-BIZ-31`, `BR-BIZ-32`: Giới hạn số chỗ (Slot Limit): Tour chỉ khởi hành khi đạt số lượng tối thiểu ($Min \ge 5$). Chặn đặt vé khi số chỗ còn lại $= 0$.
  * `BR-BIZ-33`: Đặt tour du lịch bắt buộc **thanh toán 100% giá trị tour** tại thời điểm booking xác nhận.
  * `BR-BIZ-34`: Hạn chốt danh sách Manifest: Hệ thống tự động đóng sổ danh sách trước giờ khởi hành 2 giờ; sau thời điểm này không được thêm/bớt khách.
  * `BR-BIZ-35` đến `BR-BIZ-38`: Chỉ tài khoản đã hoàn thành tour (`TOUR_COMPLETED`) mới được gửi đánh giá rating 5 sao. Nội dung đánh giá phải qua bộ lọc kiểm duyệt từ khóa thô tục/spam (`UC19`) trước khi hiển thị công khai.
  * `BR-TECH-06`: Tích hợp OpenWeatherMap API cache dữ liệu 30 phút và Leaflet/Mapbox hiển thị lộ trình tour.
* **Test Cases liên đới:** `TC-UC15-01` $\to$ `TC-UC15-04`, `TC-UC16-01` $\to$ `TC-UC16-06`, `TC-UC17-01` $\to$ `TC-UC17-04`, `TC-UC18-01` $\to$ `TC-UC18-05`, `TC-UC19-01` $\to$ `TC-UC19-03`.

#### 3. Tác nhân tham gia (Actors)
* **Chính (Primary):** Guest (Khách đặt tour), Tour Guide (Hướng dẫn viên du lịch)
* **Hỗ trợ (Supporting):** Admin / Tour Manager (Quản lý duyệt review và phân bổ tour)
* **Thứ cấp (Secondary/External):** Cổng thời tiết (OpenWeather API), Bảo hiểm Lữ hành (Bảo Việt / PVI API).

#### 4. Kịch bản vận hành chi tiết (Step-by-Step Sequence)
1. **Bước 1 (Browse & Route Check):** Khách truy cập danh mục Tour (`UC15`), xem lộ trình tương tác trên bản đồ, điểm tham quan và dự báo thời tiết thời gian thực tại điểm đến (`BR-TECH-06`).
2. **Bước 2 (Booking & Insurance Registration):** Khách chọn ngày đi và số lượng vé (`UC16`). Hệ thống yêu cầu nhập danh sách tên và năm sinh của từng người tham gia để xuất bảo hiểm du lịch (`BR-LEGAL-16`).
3. **Bước 3 (Slot Locking & Full Payment):** Hệ thống kiểm tra số slot khả dụng (`BR-BIZ-31`). Nếu còn chỗ $\to$ Khóa chỗ tạm thời và yêu cầu thanh toán 100% qua Gateway hoặc ghi nợ Folio (nếu là khách đang lưu trú và còn credit limit).
4. **Bước 4 (Manifest Generation):** Khi thanh toán hoàn tất, vé điện tử QR Code được gửi cho khách. Đến trước 2 giờ khởi hành, hệ thống khóa sổ và tự động tổng hợp **Passenger Manifest** đẩy vào tài khoản của Hướng dẫn viên được chỉ định (`UC17`, `BR-BIZ-34`).
5. **Bước 5 (Tour Dispatch & Attendance):** Hướng dẫn viên sử dụng Mobile Web quét mã QR điểm danh khách lên xe/tàu và thực hiện tour theo đúng quy chuẩn an toàn.
6. **Bước 6 (Trip Completion & Feedback):** Khi kết thúc hành trình, HDV cập nhật trạng thái `COMPLETED`. Hệ thống kích hoạt quyền đánh giá cho khách (`UC18`). Khách gửi review kèm ảnh $\to$ Hệ thống lọc auto-moderation từ khóa nhạy cảm $\to$ Admin kiểm duyệt lần cuối (`UC19`) trước khi publish lên trang chi tiết tour.

---

### 🌊 FLOW 5: GUEST DEPARTURE, MASTER FOLIO SETTLEMENT, FISCAL INVOICING & USALI ANALYTICS FLOW
*(Luồng Quyết Toán Master Folio, Check-Out Trả Phòng, Xuất Hóa Đơn Điện Tử, Báo Cáo Doanh Thu USALI & Xóa Dữ Liệu NĐ 356)*

#### 1. Mục tiêu nghiệp vụ (Business Objective)
Hoàn tất toàn bộ nghĩa vụ tài chính của khách lưu trú: tổng hợp mọi chi phí phát sinh trong kỳ nghỉ (Tiền phòng, Nhà hàng, Room Service, Minibar, Phụ thu, Giặt ủi) cấn trừ với số tiền cọc ban đầu; xử lý thanh toán đa phương thức; xuất hóa đơn giá trị gia tăng hợp lệ; giải phóng buồng phòng cho buồng phòng dọn dẹp; cung cấp dữ liệu báo cáo quản trị doanh thu chuẩn quốc tế (USALI) và xử lý quyền xóa dữ liệu cá nhân theo Nghị định 356/2025.

#### 2. Phạm vi Use Cases & Business Rules
* **Use Cases phụ trách:**
  * `UC09`: Check-Out Khách & Giải phóng phòng
  * `UC20`: Tạo Hóa Đơn Tổng Hợp Master Folio (Core UC)
  * `UC21`: Xử Lý Thanh Toán Hóa Đơn Tổng Hợp (Core UC)
  * `UC22`: Dashboard Tỷ Lệ Lấp Đầy Phòng (Occupancy & RevPAR)
  * `UC23`: Dashboard Doanh Thu Theo Nguồn Chuẩn USALI
  * `UC24`: Xuất Báo Cáo Tài Chính & Thống Kê (Excel / PDF)
  * `UC05`: Quyền Được Xóa Dữ Liệu (Right to Deletion - NĐ 356/2025)
* **Business Rules chi phối trực tiếp:**
  * `BR-BIZ-19` (CRITICAL GATEKEEPER): **Không được phép hoàn tất Check-Out nếu số dư Master Folio khác 0** ($\text{Folio Balance} \neq 0$). Nếu còn dư nợ $\to$ Bắt buộc thanh toán; nếu thừa tiền cọc $\to$ Bắt buộc hoàn tiền (Refund).
  * `BR-BIZ-39`: Master Folio phải thể hiện chi tiết từng dòng: Ngày giờ, Loại dịch vụ (Room/Food/Tour), Mã chứng từ gốc (Booking ID/KOT ID), Số tiền trước thuế, VAT (8% hoặc 10%), Phí dịch vụ (5%), và Tổng cộng.
  * `BR-BIZ-40`: Công thức cấn trừ đặt cọc: $\text{Số tiền thực thu/chi} = \text{Tổng chi phí tích lũy} - \text{Tiền cọc đã trả tại Flow 1}$.
  * `BR-BIZ-41`, `BR-BIZ-42`: Hỗ trợ thanh toán phân tách (Split Bill) và đa hình thức (Tiền mặt, Thẻ tín dụng POS quầy, Chuyển khoản QR tĩnh/động).
  * `BR-BIZ-43`: Tự động đồng bộ với hệ thống Hóa đơn điện tử (E-Invoice) có mã của cơ quan Thuế ngay sau khi Folio chuyển trạng thái `CLOSED`.
  * `BR-BIZ-44`, `BR-BIZ-45`, `BR-BIZ-46`: Báo cáo quản trị doanh thu tuân thủ nghiêm ngặt chuẩn **USALI (Uniform System of Accounts for the Lodging Industry)**: Tách riêng Doanh thu Buồng phòng (Rooms Dept), Doanh thu Ẩm thực (F&B Dept), Doanh thu Tour (Tour Dept) và Doanh thu khác. Tính toán tự động các chỉ số khách sạn then chốt: **ADR (Average Daily Rate)**, **RevPAR (Revenue Per Available Room)**, **Occupancy Rate (%)**.
  * `BR-LEGAL-03`, `BR-LEGAL-04`, `BR-LEGAL-08`: Tuân thủ Quyền Xóa Dữ Liệu NĐ 356/2025: Xóa thông tin cá nhân trong 72h theo yêu cầu nhưng **giữ lại chứng từ tài chính hóa đơn tối thiểu 5 năm** theo Luật Kế toán thông qua kỹ thuật **Anonymization** (ẩn danh hóa tên $\to$ `Anonymous_XXXX`, hash email, ẩn số điện thoại).
  * `BR-DATA-03`, `BR-DATA-04`: Toàn vẹn giao dịch tài chính: Một khi Folio đã `CLOSED` và xuất hóa đơn, dữ liệu trở thành **Read-Only / Immutable**, cấm cập nhật trực tiếp (nếu sai sót phải làm hóa đơn điều chỉnh/hủy theo quy định thuế).
* **Test Cases liên đới:** `TC-UC09-06` $\to$ `TC-UC09-07`, `TC-UC20-01` $\to$ `TC-UC20-06`, `TC-UC21-01` $\to$ `TC-UC21-06`, `TC-UC22-01` $\to$ `TC-UC22-04`, `TC-UC23-01` $\to$ `TC-UC23-04`, `TC-UC24-01` $\to$ `TC-UC24-04`, `TC-UC05-01` $\to$ `TC-UC05-06`.

#### 3. Tác nhân tham gia (Actors)
* **Chính (Primary):** Receptionist (Lễ tân thu ngân), Guest (Khách trả phòng)
* **Hỗ trợ (Supporting):** General Manager / Financial Accountant (Kế toán & Ban giám đốc)
* **Thứ cấp (Secondary/External):** Cổng Hóa đơn điện tử Thuế (M-Invoice / Viettel Invoice), Cổng thanh toán POS quầy.

#### 4. Kịch bản vận hành chi tiết (Step-by-Step Sequence)
1. **Bước 1 (Departure & Minibar Check):** Khách báo trả phòng tại quầy lễ tân. Lễ tân kích hoạt kiểm phòng qua hệ thống. Housekeeping kiểm tra minibar, đồ uống tiêu hao và gửi xác nhận qua ứng dụng di động (`UC10`).
2. **Bước 2 (Master Folio Aggregation):** Lễ tân mở `UC20` (Tạo Hóa đơn Tổng hợp). Hệ thống gom toàn bộ các giao dịch phát sinh từ Flow 1 (Deposit), Flow 3 (KOT Room Service, Ăn uống nhà hàng), các dịch vụ tour nếu có đưa vào Folio, tự động tính thuế VAT 8%-10% và phí phục vụ 5% (`BR-BIZ-39`).
3. **Bước 3 (Settlement & Balance Clearing):**
   * Hệ thống hiển thị số dư ròng: $\text{Balance} = \text{Total Charges} - \text{Deposit}$.
   * Khách chọn thanh toán bằng thẻ/tiền mặt/QR code (`UC21`). 
   * Lễ tân quẹt thẻ thành công $\to$ Hệ thống ghi nhận Transaction Credit $\to$ Số dư Folio trở về $0.00$ VNĐ (`BR-BIZ-19`).
4. **Bước 4 (Closing & Check-Out Finalization):** 
   * Lễ tân đóng Folio (`CLOSED`). Hệ thống tự động đẩy dữ liệu sang cổng E-Invoice cấp mã tra cứu hóa đơn cho khách (`BR-BIZ-43`).
   * Lễ tân nhấn "Hoàn tất Check-Out" trên `UC09`: Booking chuyển thành `COMPLETED`, phòng vật lý V102 chuyển trạng thái sang `DIRTY` sẵn sàng cho ca dọn phòng tiếp theo.
5. **Bước 5 (Executive Reporting & USALI Ingestion):** Cuối ngày/cuối tháng, hệ thống tự động bóc tách doanh thu từ các Folio đã đóng đưa vào Data Warehouse theo chuẩn USALI (`UC22`, `UC23`, `UC24`). Giám đốc xem dashboard Occupancy, ADR, RevPAR theo thời gian thực.
6. **Bước 6 (Post-Stay Privacy / Right to Deletion):** Nếu khách gửi yêu cầu xóa dữ liệu (`UC05`), Admin phê duyệt trong 72h: Hệ thống tiến hành Anonymize thông tin cá nhân khách hàng nhưng lưu giữ chứng từ tài chính bất biến theo Luật Kế toán (`BR-LEGAL-03`, `BR-LEGAL-04`).

---

## 3. MA TRẬN PHỦ SÓNG TOÀN DIỆN: 5 FLOWS x 25 USE CASES x 65 BUSINESS RULES + UC25 SUPPLEMENTAL RULES

Bảng đối chiếu chứng minh **100% Use Cases và Business Rules** trong RTM đã được bao phủ chặt chẽ trong 5 Main Flows:

| Use Case ID | Tên Use Case | Phân bổ Main Flow | Vai trò trong Luồng | Business Rules chi phối chính |
| :--- | :--- | :---: | :--- | :--- |
| **UC01** | Đăng ký & Đăng nhập bảo mật | **Flow 1** | Identity Onboarding | BR-BIZ-01, BR-BIZ-02, BR-BIZ-03, BR-BIZ-04, BR-LEGAL-07, BR-TECH-01 |
| **UC02** | Quản lý Profile & Upload ID | **Flow 1, Flow 2** | PII & Consent Processing | BR-LEGAL-01, BR-LEGAL-02, BR-LEGAL-05, BR-LEGAL-06, BR-TECH-07 |
| **UC03** | Phân quyền Quản trị Staff | *Cross-cutting (1-5)* | RBAC Enforcement | BR-BIZ-05, BR-BIZ-06, BR-LEGAL-05, BR-LEGAL-06 |
| **UC04** | Quản lý Master Data | *Cross-cutting (1, 3, 4)* | Cấu hình giá, phòng, tour | BR-BIZ-07, BR-BIZ-08, BR-BIZ-09, BR-LEGAL-16 |
| **UC05** | Right to Deletion NĐ 356 | **Flow 5** | Quyền riêng tư sau Checkout | BR-LEGAL-03, BR-LEGAL-04, BR-LEGAL-05, BR-LEGAL-08, BR-BIZ-10 |
| **UC06** | Tìm kiếm Phòng Trống | **Flow 1** | Inventory Discovery | BR-BIZ-11, BR-BIZ-21, BR-TECH-01 |
| **UC07** | Đặt Phòng & Thanh Toán Cọc | **Flow 1** | **Core Flow 1 Engine** | BR-BIZ-12, BR-BIZ-13, BR-BIZ-14, BR-BIZ-15, BR-BIZ-16, BR-TECH-02, 03, 05 |
| **UC08** | Dashboard Đến/Đi Hàng Ngày | **Flow 2** | Arrival Dispatching | BR-LEGAL-06, BR-LEGAL-07 |
| **UC09** | Check-In & Check-Out | **Flow 2, Flow 5** | **Core Lifecycle Engine** | BR-LEGAL-11, 12, 13, 14, 15, BR-BIZ-17, 18, 19, 22 |
| **UC10** | Trạng thái Phòng Vật Lý | **Flow 2, Flow 5** | Housekeeping Coordination | BR-BIZ-18, BR-BIZ-20, BR-BIZ-21 |
| **UC11** | Đặt Món Ăn Room Service | **Flow 3** | In-house Ordering | BR-BIZ-23, BR-BIZ-24, BR-BIZ-28, BR-BIZ-30 |
| **UC12** | Đặt Bàn Nhà Hàng | **Flow 3** | Restaurant Reservation | BR-BIZ-26, BR-DATA-05 |
| **UC13** | Quản lý KOT (Bếp/Bar) | **Flow 3** | Kitchen Execution | BR-BIZ-25, BR-BIZ-28, BR-BIZ-29, BR-TECH-04 |
| **UC14** | Charge to Room Folio | **Flow 3** | **Core Flow 3 Engine** | BR-BIZ-23, BR-BIZ-27, BR-DATA-02, BR-DATA-06 |
| **UC25** | Quản lý Đặt Bàn & Seating | **Flow 3** | Hostess Board & Table Lifecycle | BR-BIZ-26, BR-BIZ-26A, BR-BIZ-26B, BR-BIZ-26C, BR-BIZ-26D, BR-BIZ-26E, BR-DATA-05A |
| **UC15** | Duyệt Tour & Thời Tiết/Bản Đồ | **Flow 4** | Tour Catalog Discovery | BR-LEGAL-16, BR-LEGAL-17, BR-TECH-05, BR-TECH-06 |
| **UC16** | Đặt Tour Du Lịch | **Flow 4** | **Core Flow 4 Engine** | BR-LEGAL-16, 17, 18, 19, BR-BIZ-31, 32, 33, BR-TECH-02 |
| **UC17** | Manifest Danh Sách Tour | **Flow 4** | HDV Dispatching | BR-BIZ-34, BR-LEGAL-06, BR-LEGAL-18 |
| **UC18** | Gửi Đánh Giá 5 Sao | **Flow 4** | Verified Feedback | BR-BIZ-35, BR-BIZ-36, BR-BIZ-37, BR-BIZ-38 |
| **UC19** | Kiểm Duyệt Đánh Giá | **Flow 4** | Quality Moderation | BR-BIZ-37, BR-LEGAL-07 |
| **UC20** | Tạo Hóa Đơn Tổng Hợp (Folio) | **Flow 5** | **Core Flow 5 Billing Engine** | BR-BIZ-19, BR-BIZ-39, BR-BIZ-40, BR-BIZ-41, BR-DATA-06 |
| **UC21** | Xử Lý Thanh Toán Hóa Đơn | **Flow 5** | Payment & Reconciliation | BR-BIZ-42, BR-BIZ-43, BR-DATA-02, BR-DATA-03, BR-TECH-02 |
| **UC22** | Dashboard Tỷ Lệ Lấp Đầy | **Flow 5** | Executive Occupancy KPI | BR-BIZ-45, BR-BIZ-46 |
| **UC23** | Dashboard Doanh Thu USALI | **Flow 5** | Financial Analytics | BR-BIZ-44, BR-BIZ-46 |
| **UC24** | Xuất Báo Cáo Thuế & Tài Chính| **Flow 2, Flow 5** | Legal & Accounting Output | BR-LEGAL-12, BR-BIZ-47, BR-BIZ-48 |

---

## 4. CÁC ĐIỂM NGHẼN KỸ THUẬT & GIẢI PHÁP KIẾN TRÚC (ARCHITECTURAL GATES)

### 4.1 Điểm giao thoa (Inter-Flow Gatekeepers)
1. **Gate 1 (Flow 1 $\to$ Flow 2): Trạng thái Booking `CONFIRMED` & Ghi nhận tiền cọc**
   * *Ràng buộc:* Lễ tân chỉ được làm thủ tục Check-in khi booking đã được xác nhận tiền cọc 50% (`BR-BIZ-13`). Không cho phép Check-in "khống" booking ở trạng thái `PENDING_PAYMENT`.
2. **Gate 2 (Flow 2 $\to$ Flow 3): Kích hoạt Master Folio & Trạng thái phòng `OCCUPIED`**
   * *Ràng buộc:* Dịch vụ Room Service và POS chỉ cho phép chọn phương thức "Charge to Room" nếu phòng đó có trạng thái `CHECKED_IN` / `OCCUPIED` và tổng dư nợ hiện tại chưa chạm trần hạn mức 5,000,000 VNĐ (`BR-BIZ-27`).
   * *Ràng buộc UC25:* Bàn nhà hàng chỉ được giữ như một active slot khi reservation còn ở trạng thái `CONFIRMED` hoặc `SEATED`; các trạng thái `CANCELLED`, `NO_SHOW`, `COMPLETED` phải giải phóng slot để tránh nghẽn công suất phục vụ.
3. **Gate 3 (Flow 3 & Flow 4 $\to$ Flow 5): Toàn vẹn giao dịch nợ (Debit Entry)**
   * *Ràng buộc:* Mọi khoản phát sinh từ nhà hàng (KOT) và tour du lịch (nếu nợ phòng) phải có UUID liên kết chặt chẽ vào Master Folio của phòng trước khi khách tiến hành thanh toán trả phòng.
4. **Gate 4 (Flow 5 $\to$ Exit): Folio Zero-Balance Enforcement**
   * *Ràng buộc:* Tuyệt đối không hoàn tất Check-Out nếu số dư Folio khác 0.00 VNĐ (`BR-BIZ-19`). Phòng không thể chuyển sang `DIRTY` / `AVAILABLE` nếu khách chưa thanh toán đủ hoặc chưa được lễ tân xác nhận hoàn tiền cọc thừa.

### 4.2 Chiến lược xử lý đồng thời & Toàn vẹn dữ liệu (Concurrency & Data Integrity)
* **Khóa phòng (Room Inventory Concurrency):** Dùng cơ chế **Optimistic Locking** (`@Version` trong Spring Data JPA) kết hợp bộ nhớ đệm phân tán Redis để giữ chỗ trong 15 phút. Nếu 2 khách cùng click thanh toán 1 phòng vào cùng 1 thời điểm miligiây, transaction thứ hai sẽ nhận ngoại lệ `OptimisticLockException` và hệ thống trả về thông báo phòng vừa được khách khác giữ chỗ.
* **Ghi nợ Folio (Folio Atomic Transactions):** Áp dụng **Pessimistic Write Lock (`SELECT ... FOR UPDATE`)** trên bản ghi `MasterFolio` khi nhân viên POS bấm "Charge to Room" để đảm bảo tính toán Credit Limit tuyệt đối không bị race condition khi khách vừa ăn nhà hàng vừa order minibar cùng một lúc.
* **Bảo vệ dữ liệu cá nhân (NĐ 356/2025):** Tách riêng bảng `guest_sensitive_profiles` lưu CCCD/Passport được mã hóa mức cột (Column-level encryption) bằng khóa AES-256 đối xứng do AWS KMS / HashiCorp Vault quản lý.

---

## 5. KẾT LUẬN & HƯỚNG DẪN BÀN GIAO CHO DEV & QA

* **Dành cho Backend Engineer:** Căn cứ 5 Main Flows để thiết kế State Machine (`BookingStateMachine`, `FolioStateMachine`, `KOTStateMachine`), xây dựng các Service Layer đúng ranh giới giao dịch (Transactional Boundaries) và tuân thủ các Gatekeeper giữa các luồng.
* **Dành cho Frontend Engineer:** Tổ chức UI/UX theo đúng User Journey của 5 Flows: Màn hình tìm kiếm & cọc phòng (F1), Màn hình Lễ tân Check-in/Khai báo (F2), Web Portal gọi món Room Service (F3), Cổng đặt Tour & Đánh giá (F4), Màn hình Billing Quyết toán Folio (F5).
* **Dành cho QA / Tester:** Tạo các kịch bản End-to-End Test (E2E Integration Test) chạy xuyên suốt từ Flow 1 đến Flow 5 (Ví dụ: Đặt phòng cọc 50% $\to$ Check-in nhận phòng $\to$ Gọi món KOT nợ phòng $\to$ Đặt tour $\to$ Check-out cấn trừ tiền cọc $\to$ Xuất hóa đơn VAT $\to$ Yêu cầu xóa dữ liệu NĐ 356).
