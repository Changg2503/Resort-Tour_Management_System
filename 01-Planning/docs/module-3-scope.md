# Module 3 Scope

## Use cases

- UC11 - Browse Menu & Place Food Order: guest da check-in xem menu, them mon vao cart, dat room service hoac dine-in; tao `don_mon`/KOT trang thai `PENDING`.
- UC12 - Reserve Dining Table: guest dat ban theo ngay, khung gio, so khach; kiem tra ban trong va tao `dat_ban`.
- UC13 - View & Update Food Order Status (KOT): F&B staff xem Kitchen Dashboard real-time va cap nhat `PENDING -> PREPARING -> SERVED` hoac `CANCELLED`.
- UC14 - Charge Meal to Guest Room Bill: F&B staff day don da `SERVED` vao folio cua booking dang check-in; lien ket food order voi room booking.
- UC25 - Manage Table Reservations & Seating: F&B staff quan ly hostess board, seat guest, complete, no-show, cancel, doi ban, walk-in.

## Existing entity/database can reuse

- Menu: `NhomMonAn`, `MonAn`.
- Table reservation: `BanAn`, `DatBan`, `TableReservationStatus`.
- Food order/KOT: `DonMon`, `ChiTietDonMon`, `LichSuTrangThaiDon`, `OrderStatus`, `OrderType`.
- Room/guest link: `DatPhong`, `ChiTietDatPhong`, `NguoiDung`, `HoSoKhach`.
- Folio/billing/payment: `SoKhach`, `GiaoDichSoKhach`, `HoaDon`, `ChiTietHoaDon`, `ThanhToan`, enums `PaymentStatus`, `PaymentMethod`, `PaymentScope`, `SourceRefType`, `TransactionType`, `Direction`.
- Database support: tables `nhom_mon_an`, `mon_an`, `ban_an`, `dat_ban`, `don_mon`, `chi_tiet_don_mon`, `lich_su_trang_thai_don`, `so_khach`, `giao_dich_so_khach`; procedure `sp_post_don_mon_vao_folio`.

## Expected API/screens

- Guest menu/order screen for UC11, likely public-authenticated route under guest area.
- Guest table reservation screen for UC12.
- F&B Kitchen Dashboard for UC13.
- Charge-to-room action/workflow for UC14.
- Table Reservation & Hostess Board for UC25.
- Backend APIs expected later for menu, table availability/reservation, order creation, KOT status update, charge-to-room, hostess board.

## Module integrations only

- Room booking/check-in/check-out logic belongs to front office modules; Module 3 should read/validate/integrate, not rewrite it.
- Consolidated invoice and final payment belong to Module 5; Module 3 only posts or exposes F&B charges for UC20/UC21.
- Admin master data for restaurant menu may overlap UC04; Module 3 should not take over admin CRUD unless agreed.
- Revenue dashboard belongs to Module 5; Module 3 should preserve F&B categorization data only.
