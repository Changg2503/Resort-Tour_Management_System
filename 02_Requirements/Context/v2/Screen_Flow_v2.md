# Screen Flow v2 (đối chiếu với code frontend, 11/2026)

Nguồn: `05_Development/frontend/src/App.tsx`, `configs/path.ts`, `constants/sidebar.constants.ts`. File vẽ: `ScreenFlow_v2.drawio`.

Quy ước màu: xanh lá = không cần đăng nhập, đỏ = cần đăng nhập, xanh dương = khu quản trị.

## 1. Màn hình cần THÊM

### Xanh lá (public)
| Màn | Route | Vào từ |
|---|---|---|
| Forgot Password | `/forgot-password` | Login |
| Verify Email | `/verify-email` | Register (link trong mail) → Login |
| Booking Lookup (Tra cứu đơn) | `/booking-lookup` | Header, Footer, Booking Payment, Tour booking modal |
| Terms of Use | `/terms-of-use` | Footer, Register, Booking Payment |
| Privacy Policy | `/privacy-policy` | Footer, Register, Booking Payment |
| 403 Forbidden / 404 Not Found | `/403`, `*` | RequireAuth / route lạ (có thể gộp 1 box) |

### Đỏ (cần đăng nhập)
| Màn | Route | Guard |
|---|---|---|
| Change Password | `/change-password` | RequireAuth (bắt buộc khi `mustChangePassword`) |
| My Assigned Tours (Lịch dẫn tour) | `/guide/my-tours` | TOUR_GUIDE, vào từ user dropdown |

### Xanh dương (admin)
| Màn | Route | Role |
|---|---|---|
| Kitchen Dashboard (Bếp & Nhà hàng) | `/admin/kitchen` | FNB_STAFF, MANAGER, ADMIN |
| Table Reservations (Quản lý đặt bàn) | `/admin/table-reservations` | FNB_STAFF, MANAGER, ADMIN |
| Restaurant Billing (Thanh toán F&B) | `/admin/restaurant-billing` | FNB_STAFF, MANAGER, ADMIN |
| Room Types (Hạng phòng) | `/admin/hang-phong` | RECEPTIONIST, MANAGER, ADMIN |
| Physical Rooms (Phòng vật lý) | `/admin/phong` | RECEPTIONIST, MANAGER, ADMIN |
| Walk-in Booking (Đặt phòng tại quầy) | `/admin/dat-phong-tai-quay` | từ Room Bookings |
| Check-in Online Booking | `/admin/checkin-booking-online` | từ Room Bookings |
| Residence Declaration (Khai báo lưu trú) | `/admin/khai-bao-luu-tru` | RECEPTIONIST, MANAGER, ADMIN |
| Tour Reviews (Đánh giá Tour) | `/admin/tour-reviews` | MANAGER, ADMIN, TOUR_GUIDE, RECEPTIONIST |

## 2. Màn hình cần SỬA / GỘP / XÓA
| Hiện tại trong drawio | Sửa thành | Lý do |
|---|---|---|
| Login (đỏ) | Login (**xanh lá**) | truy cập không cần đăng nhập |
| Weather forecast (vàng) | Xóa khỏi flow (hoặc ghi chú "widget trong Home") | không phải màn hình, không có route |
| Booking Room Form | Gộp vào Room Detail | form đặt phòng nằm trong `/rooms/:id`, không có route riêng |
| Payment (Sepay) + Confirm | Gộp thành **Booking Payment** `/booking/payment` (có trạng thái success) | 1 trang, `/checkout` chỉ là redirect |
| Booking Tour Form | Gộp vào Tour Detail (modal đặt tour + thanh toán Sepay trong modal) | không có route riêng |
| Reservation Page / Menu Page / Restaurant Page | Giữ, đổi tên theo route: Restaurant `/restaurant`, Restaurant Menu `/restaurant/menu`, Restaurant Reservation `/restaurant/reservation` | khớp code |
| Manager System Page + Dashboard | Gộp thành **Admin Home** `/admin` | `/admin/dashboard` không tồn tại |
| Manage Room | Tách thành Room Types + Physical Rooms | 2 trang riêng |
| Room Bookings | Đổi thành **Room Bookings & Check-in** `/admin/dat-phong` | tên menu hiện tại |
| Checkin | Thay bằng Check-in Online Booking + Walk-in Booking (2 trang con của Room Bookings) | |
| Checkout | Gộp vào Folio (checkout thực hiện trong `/admin/folio`) | không có route |
| Restaurant Bookings & Order | Tách thành Kitchen / Table Reservations / Restaurant Billing | 3 trang riêng |
| My Booking Page | Đổi tên "My Bookings" `/my-bookings`, link từ Booking Payment success + Home | |
| Edge Home → Login (đỏ, lạ) | Login từ Header; sau login staff → Admin Home, khách → Home, `mustChangePassword` → Change Password | redirect thực tế |
| Register → Login | Register → Verify Email → Login | |

## 3. Screen flow cuối (Mermaid)

```mermaid
flowchart TB
  classDef pub fill:#d5e8d4,stroke:#82b366
  classDef auth fill:#f8cecc,stroke:#b85450
  classDef admin fill:#dae8fc,stroke:#6c8ebf

  %% ===== PUBLIC =====
  Home["Home /"]:::pub
  Rooms["Rooms /rooms"]:::pub
  RoomDetail["Room Detail /rooms/:id<br/>(Booking form)"]:::pub
  BookingPayment["Booking Payment /booking/payment<br/>(Sepay/VNPay → Success)"]:::pub
  Tours["Tours /tours"]:::pub
  TourDetail["Tour Detail /tours/:id<br/>(Booking modal + Sepay)"]:::pub
  Restaurant["Restaurant /restaurant"]:::pub
  Menu["Restaurant Menu /restaurant/menu"]:::pub
  Reservation["Restaurant Reservation /restaurant/reservation"]:::pub
  Lookup["Booking Lookup /booking-lookup"]:::pub
  About["About /about-me"]:::pub
  Terms["Terms of Use /terms-of-use"]:::pub
  Privacy["Privacy Policy /privacy-policy"]:::pub
  Login["Login /login"]:::pub
  Register["Register /register"]:::pub
  Verify["Verify Email /verify-email"]:::pub
  Forgot["Forgot Password /forgot-password"]:::pub
  Err["403 / 404"]:::pub

  %% ===== LOGGED IN =====
  Profile["Profile /profile"]:::auth
  MyBookings["My Bookings /my-bookings"]:::auth
  ChangePw["Change Password /change-password"]:::auth
  MyTours["My Assigned Tours /guide/my-tours<br/>(TOUR_GUIDE)"]:::auth

  %% ===== ADMIN =====
  AdminHome["Admin Home /admin"]:::admin
  RoomTypes["Room Types /admin/hang-phong"]:::admin
  Phong["Physical Rooms /admin/phong"]:::admin
  DatPhong["Room Bookings & Check-in /admin/dat-phong"]:::admin
  WalkIn["Walk-in Booking /admin/dat-phong-tai-quay"]:::admin
  CheckinOnline["Check-in Online Booking /admin/checkin-booking-online"]:::admin
  LuuTru["Residence Declaration /admin/khai-bao-luu-tru"]:::admin
  Folio["Folio & Checkout /admin/folio"]:::admin
  Kitchen["Kitchen Dashboard /admin/kitchen"]:::admin
  TableRes["Table Reservations /admin/table-reservations"]:::admin
  FnbBill["Restaurant Billing /admin/restaurant-billing"]:::admin
  RestMgmt["Manage Restaurant & Menu /admin/restaurant"]:::admin
  TourMgmt["Manage Tours /admin/tours"]:::admin
  TourBook["Tour Bookings /admin/tour-bookings"]:::admin
  TourReview["Tour Reviews /admin/tour-reviews"]:::admin
  Accounts["Manage Accounts /admin/tai-khoan"]:::admin
  DataReq["Data Deletion Requests (NĐ 356) /admin/yeu-cau-du-lieu"]:::admin

  %% public nav
  Home --> Rooms --> RoomDetail --> BookingPayment --> MyBookings
  BookingPayment --> Lookup
  Home --> Tours --> TourDetail
  TourDetail --> Lookup
  Home --> Restaurant --> Menu --> Reservation
  Restaurant --> Reservation
  Home --> About
  Home --> Lookup
  Home --> Terms
  Home --> Privacy
  Home --> Login
  Home --> Register --> Verify --> Login
  Login --> Forgot --> Login
  Register --> Terms
  Register --> Privacy
  Login -. khách .-> Home
  Login -. staff .-> AdminHome
  Login -. mustChangePassword .-> ChangePw --> Login

  %% logged in
  Home --> Profile --> ChangePw
  Home --> MyBookings --> TourDetail
  Profile --> MyTours --> TourDetail

  %% admin
  AdminHome --> RoomTypes
  AdminHome --> Phong
  AdminHome --> DatPhong --> WalkIn --> DatPhong
  DatPhong --> CheckinOnline --> DatPhong
  AdminHome --> LuuTru
  AdminHome --> Folio
  AdminHome --> Kitchen
  AdminHome --> TableRes
  AdminHome --> FnbBill
  AdminHome --> RestMgmt
  AdminHome --> TourMgmt
  AdminHome --> TourBook
  AdminHome --> TourReview
  AdminHome --> Accounts
  AdminHome --> DataReq
  AdminHome -. "← Trở về trang khách" .-> Home
  Home -. route lạ / sai role .-> Err
```

