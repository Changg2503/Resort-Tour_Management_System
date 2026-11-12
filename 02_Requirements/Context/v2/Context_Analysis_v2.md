# PHÂN TÍCH ACTOR, USE CASE & CONTEXT DIAGRAM — PHIÊN BẢN ĐỒNG BỘ VỚI MÃ NGUỒN (v2)

**Dự án:** PhucNguyen Resort & Tour Hub — SWP391-HOS-02 / ISP392
**Ngày cập nhật:** 11/11/2026
**Căn cứ:** `05_Development/backend/.../controller/*.java` + `SecurityConfig.java` (quyền thật), `05_Development/frontend/src/App.tsx` (màn hình thật), `UseCase/UseCase_Specifications_v2.md`, `UseCase/UC_*_v2.drawio`, `Context/Context_Diagram_v2.drawio`, `Context/ScreenFlow_v2.drawio`.
**Bản cũ:** `Context_Analysis.md` (v1, theo spec ban đầu) được giữ nguyên để đối chiếu.

> Tài liệu này thay thế các mục 2, 5, 6, 7, 9, 10 của bản v1. Các mục 1, 3 (6 Business Flows), 4 (Business Rules), 8 (Module integration) của v1 vẫn còn hiệu lực.

---

## 1. NHỮNG ĐIỂM LỆCH ĐÃ SỬA SO VỚI BẢN v1

| # | Vấn đề ở v1 | Thực tế trong code | Cách xử lý ở v2 |
| :-: | :--- | :--- | :--- |
| 1 | Không có actor cho role `MANAGER` | Role MANAGER có mọi quyền của ADMIN trừ duyệt xóa dữ liệu, xóa ngay, xem CCCD | **Gộp vào actor Admin**, ghi chú 3 quyền chỉ ADMIN |
| 2 | Payment Gateway "SePay / VNPay / Stripe" | Chỉ SePay VietQR + webhook | Đổi thành **SePay VietQR** |
| 3 | Email "Gmail SMTP / SendGrid", "Email/SMS Twilio" | Gmail SMTP, không SMS | **Gmail SMTP** |
| 4 | "OpenWeather / Google Maps" | Chỉ OpenWeather current weather | **OpenWeather** |
| 5 | Cơ quan Công an là external entity | Chỉ xuất file thủ công, không gọi API | Không vẽ entity; thể hiện qua luồng Receptionist ↔ System "Residence declaration file" |
| 6 | UC07/UC12/UC16 yêu cầu đăng nhập | Đặt phòng/tour/bàn + thanh toán + tra cứu đơn đều public (PAY-08) | **Guest** có đầy đủ luồng đặt & thanh toán |
| 7 | UC22 Occupancy, UC23 USALI/Night Audit, UC24 Export financial report | Không có code | Thay bằng **UC22 Khai báo lưu trú, UC23 Walk-in booking, UC24 Tra cứu đơn**; UC cũ chuyển sang Phụ lục A (ngoài phạm vi) |
| 8 | Hủy đặt phòng & hoàn tiền 48h, review phòng sau check-out | Không có code | Ngoài phạm vi; chỉ có hủy giao dịch chưa thanh toán + auto-cancel, review tour |
| 9 | Thiếu: xác nhận booking, đổi phòng, no-show, kiểm tra CCCD, hàng chờ xóa dữ liệu, quản lý bàn ăn, lịch khởi hành & phân công HDV, đóng danh sách điểm danh, tự check-out, sửa booking PENDING | Có code | Bổ sung vào UC diagram v2 và Context Diagram v2 |
| 10 | Link tới `PhucNguyen_UseCase_Diagram.drawio`, `PhucNguyen_Resort_Context_Diagram.drawio`, `SWP391-HOS-02_*.md` | File không tồn tại | Trỏ về file thật (mục 6) |
| 11 | `UC_F&B.drawio` chứa 2 phiên bản chồng nhau; `UC_Customer/Receptionist.drawio` là PlantUML nhúng | — | 6 file `UC_*_v2.drawio` cùng một format shape draw.io |

---

## 2. ACTORS (TÁC NHÂN) & QUAN HỆ KẾ THỪA

### A. Human Actors

| Actor | Role kỹ thuật | Hành vi chính (theo code) |
| :--- | :--- | :--- |
| **Guest** | *(không đăng nhập)* | Xem trang chủ, phòng, tour, nhà hàng/menu, thời tiết, đánh giá tour công khai; đăng ký & xác thực email; **đặt phòng / đặt tour / đặt bàn và thanh toán 100% qua SePay QR không cần tài khoản**; tra cứu đơn bằng mã + email. |
| **Customer** `<|- Guest` | `GUEST` | Đăng nhập, quên/đổi mật khẩu; hồ sơ, consent, upload CCCD; lịch sử đặt chỗ; sửa booking PENDING; tự check-out; gọi món (room service / dine-in); đặt tour gắn kỳ lưu trú; viết/sửa/xóa đánh giá tour; yêu cầu xóa dữ liệu NĐ 356 và theo dõi trạng thái. |
| **Receptionist** | `RECEPTIONIST` | Dashboard tổng quan; walk-in booking; xác nhận/sửa booking; check-in (kiểm CCCD, gán phòng, mở folio); đổi phòng; no-show; trạng thái phòng; khai báo lưu trú (CRUD, xuất file, đánh dấu đã báo CA); folio (xem, post charge, settle) & check-out; thu tiền tại quầy; xem hồ sơ/giấy tờ khách; theo dõi hàng chờ xóa dữ liệu (hoãn / gỡ hoãn / yêu cầu xóa ngay). |
| **F&B Staff** | `FNB_STAFF` | Màn hình bếp real-time (SSE); duyệt/từ chối món kèm lý do; cập nhật trạng thái KOT; xem khách đang lưu trú; quản lý đặt bàn (trạng thái, gán/đổi bàn, no-show); hóa đơn bàn & thu tiền (tiền mặt/thẻ/chuyển khoản); charge-to-room; post charge vào folio. |
| **Tour Guide** | `TOUR_GUIDE` | Lịch khởi hành được phân công; manifest; điểm danh + ghi chú; đóng danh sách điểm danh (→ DEPARTED); hoàn tất tour; cập nhật booking của khách. |
| **Admin** | `ADMIN`, `MANAGER` | Tài khoản nhân viên & vai trò; Master Data (hạng phòng + ảnh, phòng, món & nhóm món, bàn ăn, tour & lịch khởi hành, phân công HDV); kiểm duyệt đánh giá tour; trạng thái booking tour; dashboard tổng quan; xem danh sách yêu cầu xóa dữ liệu. **Chỉ `ADMIN`:** duyệt/từ chối yêu cầu xóa dữ liệu, xóa ngay trong hàng chờ, xem giấy tờ tùy thân khách. |

### B. External Systems

| Hệ thống | Luồng |
| :--- | :--- |
| **Payment Gateway — SePay VietQR** | System → SePay: yêu cầu thanh toán (QR). SePay → System: webhook kết quả giao dịch (API key). |
| **Email Service — Gmail SMTP** | System → Email: nội dung email (xác thực, đặt lại mật khẩu, xác nhận booking phòng/bàn/tour). |
| **Weather API — OpenWeather** | System → API: tọa độ. API → System: thời tiết hiện tại (cache). |

### C. System Actor

| Actor | Tác vụ |
| :--- | :--- |
| **Scheduler** | `PaymentExpiryScheduler` (60s): hủy thanh toán/booking quá hạn, trả phòng/chỗ. `TourDepartureScheduler`: chuyển chuyến sang DEPARTED, tự đóng điểm danh quá hạn. `PersonalDataPurgeScheduler`: đưa booking đã xong vào hàng chờ và purge. `DataRetentionScheduler` (02:00): xóa ảnh CCCD & khai báo lưu trú sau 30 ngày, cảnh báo yêu cầu xóa quá 72h. |

### D. Generalization

```
Guest
  └── Customer (GUEST)
Staff (phải đăng nhập, vào /admin)
  ├── Receptionist (RECEPTIONIST)
  ├── F&B Staff (FNB_STAFF)
  ├── Tour Guide (TOUR_GUIDE)
  └── Admin (ADMIN, MANAGER)   — MANAGER = Admin trừ 3 quyền privacy
```

---

## 3. CONTEXT DIAGRAM v2 (DFD LEVEL 0)

File vẽ: [`Context_Diagram_v2.drawio`](./Context_Diagram_v2.drawio) — 6 human actor, 3 external system, 59 luồng, mọi mũi tên là đường vuông góc.

```mermaid
graph TD
    classDef system fill:#FFE599,stroke:#B09000,stroke-width:3px,color:#000;
    classDef guest fill:#FFFFFF,stroke:#000,color:#000;
    classDef cust fill:#d5e8d4,stroke:#82b366,color:#000;
    classDef staff fill:#ffe6cc,stroke:#d79b00,color:#000;
    classDef admin fill:#f8cecc,stroke:#b85450,color:#000;
    classDef ext fill:#dae8fc,stroke:#6c8ebf,color:#000;

    SYS[PhucNguyen Resort & Tour Hub]:::system
    GUEST[Guest]:::guest
    CUST[Customer]:::cust
    RECEP[Receptionist]:::staff
    FNB[F&B Staff]:::staff
    GUIDE[Tour Guide]:::staff
    ADMIN[Admin]:::admin
    PAY[Payment Gateway<br/>SePay VietQR]:::ext
    MAIL[Email Service<br/>Gmail SMTP]:::ext
    WEATHER[Weather API<br/>OpenWeather]:::ext

    CUST -.->|kế thừa| GUEST

    GUEST -->|Register account / Room-Tour-Table booking request / Payment SePay QR / Booking lookup| SYS
    SYS -->|Room-Tour-Restaurant info / Weather / Public tour reviews / Booking confirmation| GUEST

    CUST -->|Profile, consent & ID / Edit pending booking / Self check-out / Food order / Tour review / Deletion request| SYS
    SYS -->|Booking history / Email notice / Deletion request status| CUST

    RECEP -->|Walk-in booking / Booking confirm / Check-in / Room change & No-show / Room status / Residence declaration data / Folio settle & Check-out / Purge-queue action| SYS
    SYS -->|Booking list / Room status list / Folio & consolidated invoice / Outstanding-charge alert / Residence declaration file| RECEP

    FNB -->|Accept-Reject order / KOT status / Table status & assignment / Table bill payment / Charge to room folio| SYS
    SYS -->|Live KOT queue / Table reservation list / Billing list & in-house stays| FNB

    GUIDE -->|Attendance & note / Close attendance list / Tour completion| SYS
    SYS -->|Assigned departures / Participant manifest| GUIDE

    ADMIN -->|Room type & room / Menu & table / Tour & departure / Guide assignment / Staff accounts / Review moderation / Deletion approval / Immediate purge| SYS
    SYS -->|Dashboard overview / Deletion request list / Guest ID documents| ADMIN

    SYS -->|Payment request QR| PAY
    PAY -->|Webhook transaction result| SYS
    SYS -->|Email content| MAIL
    SYS -->|Coordinates| WEATHER
    WEATHER -->|Current weather| SYS
```

---

## 4. DANH SÁCH USE CASE v2 & MAPPING SANG CODE

| UC | Tên (v2) | Actor chính | API backend | Màn hình frontend |
| :-- | :--- | :--- | :--- | :--- |
| UC01 | Đăng ký, xác thực email, đăng nhập, quên/đổi mật khẩu | Guest / all | `/api/auth/**`, `/api/user/me/change-password` | `/register`, `/verify-email`, `/login`, `/forgot-password`, `/change-password` |
| UC02 | Quản lý hồ sơ, consent & giấy tờ | Customer | `/api/user/me`, `/api/me/ho-so/**` | `/profile` |
| UC03 | Quản lý tài khoản nhân viên & vai trò | Admin | `/api/admin/staff/**`, `/api/admin/roles` | `/admin/tai-khoan` |
| UC04 | Master data: hạng phòng, phòng, món/nhóm món, bàn, tour & lịch khởi hành, phân công HDV | Admin | `/api/hang-phong`, `/api/phong`, `/api/mon-an/admin/**`, `/api/ban-an`, `/api/admin/tours/**`, `/api/admin/tour-departures/**`, `/api/admin/tour-guides` | `/admin/hang-phong`, `/admin/phong`, `/admin/restaurant`, `/admin/tours` |
| UC05 | Yêu cầu xóa dữ liệu & hàng chờ xóa tự động | Customer; Admin duyệt; Receptionist theo dõi; Scheduler | `/api/yeu-cau-du-lieu/**`, `/api/admin/hang-cho-xoa/**` | `/profile`, `/admin/yeu-cau-du-lieu` |
| UC06 | Tìm phòng trống | Guest | `POST /api/hang-phong/filter` | `/rooms` |
| UC07 | Đặt phòng & thanh toán 100% SePay (không cần tài khoản) | Guest / Customer | `POST /api/dat-phong`, `/api/thanh-toan/**`, webhook `/api/webhooks/sepay` | `/rooms/:id`, `/booking/payment` |
| UC08 | Dashboard tổng quan vận hành | Staff | `GET /api/tong-quan` | `/admin` |
| UC09 | Xác nhận booking, check-in, đổi phòng, no-show, check-out (kể cả tự check-out) | Receptionist; Customer | `/api/dat-phong/admin/{id}/xac-nhan|check-in|kiem-tra-cccd|doi-phong|no-show|check-out`, `/api/dat-phong/{id}/check-out-guest` | `/admin/dat-phong`, `/admin/checkin-booking-online`, `/my-bookings` |
| UC10 | Trạng thái phòng vật lý | Receptionist | `PATCH /api/phong/{id}/trang-thai` | `/admin/phong` |
| UC11 | Gọi món (room service / dine-in) | Customer | `/api/don-mon`, `/api/don-mon/my` | `/restaurant/menu` |
| UC12 | Đặt bàn (không cần tài khoản) & quản lý đặt bàn | Guest / Customer; F&B | `/api/dat-ban/**` | `/restaurant/reservation`, `/admin/table-reservations` |
| UC13 | Màn hình bếp / KOT real-time | F&B | `/api/don-mon/kitchen`, `/kitchen/stream`, `PATCH /{id}/status` | `/admin/kitchen` |
| UC14 | Thanh toán F&B & ghi nợ vào folio | F&B | `/api/don-mon/billing`, `/{id}/charge-to-room`, `/api/dat-ban/{id}/invoice/**`, `/api/folio/admin/{id}/post-charge` | `/admin/restaurant-billing` |
| UC15 | Duyệt tour & xem thời tiết | Guest | `GET /api/tours`, `/api/tours/{id}`, `/api/weather/current` | `/tours`, `/tours/:id` |
| UC16 | Đặt tour & thanh toán SePay (không cần tài khoản) | Guest / Customer | `POST /api/dat-tour`, `/api/dat-tour/phong-luu-tru` | `/tours/:id` (modal) |
| UC17 | Manifest, điểm danh, đóng danh sách, hoàn tất tour | Tour Guide; Scheduler | `/api/guide/**`, `/api/dat-tour/{id}/participants/{pid}/attendance`, `/attendance-note` | `/guide/my-tours` |
| UC18 | Đánh giá tour (viết/sửa/xóa) | Customer | `/api/danh-gia/**`, `GET /api/tours/{id}/danh-gia` | `/tours/:id`, `/my-bookings` |
| UC19 | Kiểm duyệt đánh giá | Admin | `/api/admin/danh-gia/**` | `/admin/tour-reviews` |
| UC20 | Folio: xem, post charge, settle | Receptionist (settle), F&B (post) | `/api/folio/**` | `/admin/folio` |
| UC21 | Thu tiền tại quầy / xác nhận thanh toán | Receptionist | `POST /api/folio/admin/{id}/settle`, `/api/thanh-toan/sepay` | `/admin/folio` |
| UC22 | **Khai báo lưu trú** (CRUD, xuất file, đánh dấu đã báo CA) | Receptionist | `/api/khai-bao-luu-tru/**` | `/admin/khai-bao-luu-tru` |
| UC23 | **Walk-in booking tại quầy** | Receptionist | `POST /api/dat-phong/admin/walk-in`, `PUT /api/dat-phong/admin/{id}` | `/admin/dat-phong-tai-quay` |
| UC24 | **Tra cứu đơn** bằng mã + email | Guest | `POST /api/tra-cuu-don` | `/booking-lookup` |

---

## 5. QUAN HỆ USE CASE (UML 2.5.1)

### 5.1 «include»

| Base UC | → | Included UC | Lý do |
| :--- | :-: | :--- | :--- |
| UC07 Đặt phòng | → | UC06 Tìm phòng trống | Phải có phòng khả dụng |
| UC07 / UC12 / UC16 | → | Online payment (SePay QR) | Thanh toán 100% trước khi giữ chỗ |
| UC07 / UC12 / UC16 | → | Send confirmation email | Gửi sau khi webhook xác nhận |
| UC15 Duyệt tour | → | Get current weather | Widget thời tiết |
| UC09 Check-in | → | Verify guest ID (CCCD) | `kiem-tra-cccd` |
| UC09 Check-in | → | Assign physical room, Open guest folio | Bắt buộc khi check-in |
| UC09 Check-in | → | UC22 Khai báo lưu trú | Luật Cư trú 2020 |
| UC09 Check-out | → | Generate consolidated invoice, Check folio balance, UC21 | Folio phải về 0 |
| UC14 Charge to room | → | Post charge to folio | Ghi nợ vào folio |
| UC05 Yêu cầu xóa dữ liệu | → | Purge personal data (Scheduler) | Thực thi sau khi duyệt |
| UC04 Manage tours | → | Assign tour guide | Lịch khởi hành phải có HDV |
| UC17 Mark completed | → | Unlock customer reviews | Chỉ review sau khi tour COMPLETED |

### 5.2 «extend»

| Base UC | ← | Extending UC | Điều kiện |
| :--- | :-: | :--- | :--- |
| UC07 Đặt phòng | ← | Cancel unpaid payment / auto-cancel | Khách hủy khi chưa trả, hoặc quá hạn giữ chỗ (Scheduler) |
| UC02 Hồ sơ | ← | UC05 Yêu cầu xóa dữ liệu | Khách chủ động yêu cầu |
| UC23 Walk-in booking | ← | UC09 Check-in | Check-in ngay sau khi tạo |
| UC09 Check-in | ← | View guest profile & ID documents | Lễ tân cần đối chiếu |
| UC14 Collect F&B payment | ← | Cash/Card, Bank transfer (SePay), Charge to room | Theo lựa chọn của khách |
| UC17 Manifest | ← | Take attendance → Close attendance list | HDV điểm danh rồi đóng danh sách |
| Close attendance list | ← | Auto-close after deadline (Scheduler) | Quá hạn 30 phút (BR17-12) |
| UC03 Staff accounts | ← | Reset password / lock account | Theo yêu cầu |
| UC04 Room types | ← | Manage room type images | Khi cần cập nhật ảnh |

### 5.3 Đã loại bỏ so với v1

UC07-EX1/EX2 (hủy & hoàn tiền 48h), UC18-EX1 (review sau check-out phòng), UC22/UC23/UC24 cũ, include "UC11 → UC01 phải là khách đã check-in" (code cho phép dine-in), include "UC07/UC16 → UC01 Login" (đặt không cần tài khoản).

---

## 6. FILE LIÊN QUAN

| Tài nguyên | Đường dẫn |
| :--- | :--- |
| Context Diagram v2 | [`Context/Context_Diagram_v2.drawio`](./Context_Diagram_v2.drawio) |
| Screen Flow v2 | [`Context/ScreenFlow_v2.drawio`](./ScreenFlow_v2.drawio), [`Context/Screen_Flow_v2.md`](./Screen_Flow_v2.md) |
| Use Case Diagrams v2 | [`UseCase/UC_Guest_v2.drawio`](../UseCase/UC_Guest_v2.drawio), [`UC_Customer_v2.drawio`](../UseCase/UC_Customer_v2.drawio), [`UC_Receptionist_v2.drawio`](../UseCase/UC_Receptionist_v2.drawio), [`UC_FnB_v2.drawio`](../UseCase/UC_FnB_v2.drawio), [`UC_TourGuide_v2.drawio`](../UseCase/UC_TourGuide_v2.drawio), [`UC_Admin_v2.drawio`](../UseCase/UC_Admin_v2.drawio) |
| Use Case Specifications v3.0 | [`UseCase/UseCase_Specifications_v2.md`](../UseCase/UseCase_Specifications_v2.md) |
| Business Rules | [`Context/Business_Rules.md`](./Business_Rules.md) |
| Business Flows BF01–BF06 | [`Business_Flow/`](../Business_Flow/) |
| Spec gốc của giảng viên | [`Context/SWP391-HOS-02.md`](./SWP391-HOS-02.md) |
| Tích hợp bên thứ ba (SePay, OpenWeather) | [`04_Implement/02_Third_Party_Integrations.md`](../../04_Implement/02_Third_Party_Integrations.md) |

---

## 7. GHI CHÚ KỸ THUẬT CẦN THEO DÕI (ngoài phạm vi tài liệu)

- Route guard ở frontend lỏng hơn sidebar: `FNB_STAFF` / `TOUR_GUIDE` gõ URL vẫn mở được trang phòng/folio vì `App.tsx` chỉ có guard ngoài cho `/admin`. Backend vẫn chặn đúng theo `@PreAuthorize`.
- `configs/path.ts` còn hằng chết `ADMIN_DASHBOARD`, `ADMIN_TRANSACTIONS`, `NOT_FOUND`.
- `PaymentMethod` enum còn `VNPAY`, `STRIPE` nhưng không có tích hợp.
- Mục 5.3 Background Job trong SRS còn ghi "Night Audit"; scheduler thật là 4 job ở mục 2.C.
