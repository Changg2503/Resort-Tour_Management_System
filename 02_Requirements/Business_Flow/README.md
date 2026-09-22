# HỆ THỐNG BUSINESS FLOW PROCESS DIAGRAMS (6 MAIN BUSINESS FLOWS)

## Dự án: PhucNguyen Resort & Tour Hub (SWP391-HOS-02 / ISP392)

| Thông tin | Chi tiết |
| :--- | :--- |
| **Thư mục** | `02_Requirements/Business_Flow/` |
| **Định dạng** | Draw.io XML (`.drawio`) tương thích VS Code Draw.io Integration & app.diagrams.net |
| **Tiêu chuẩn** | BPMN 2.0 Activity & Swimlane Process Diagrams |
| **Căn cứ phân tích** | `SWP391-HOS-02.md`, `Context_Diagram.drawio`, `Context_Analysis.md`, `ISP392_G2_SRS.docx.md` |

---

## 1. DANH SÁCH 6 MAIN BUSINESS FLOWS (BF01 — BF06)

| Mã Luồng | File Diagram | Tên Luồng Nghiệp Vụ | Actors Tham Gia | Use Cases & Ràng Buộc Trọng Tâm |
| :---: | :--- | :--- | :--- | :--- |
| **BF-01** | [BF01_Booking.drawio](./BF01_Booking.drawio) | **Online Room Booking** (Đặt phòng & Thanh toán đặt cọc trực tuyến) | Customer, System, Payment Gateway, Email Service | Search rooms, Lock RoomType (Transaction), Deposit payment, Booking code email |
| **BF-02** | [BF02_Checkin.drawio](./BF02_Checkin.drawio) | **Check-In & Statutory Stay Declaration** (Đón tiếp, Check-in, Khai báo tạm trú) | Receptionist, Customer, System, Công an (QLHC) | Walk-in / Reservation, ID/Passport AES encryption, Room VACANT_CLEAN, Open Folio |
| **BF-03** | [BF03_Food_Order_KOT_ChargeToRoom.drawio](./BF03_Food_Order_KOT_ChargeToRoom.drawio) | **Food Order, KOT & Charge-to-Room** (Đặt món ăn, KOT & Ghi nợ phòng) | In-House Customer, F&B Staff, Kitchen KDS, Folio Engine | Room service / Dine-in, KOT lifecycle (Pending -> Cooking -> Delivered), Folio integration |
| **BF-04** | [BF4_Booking tour, Manifest & Attendance.drawio](./BF4_Booking%20tour,%20Manifest%20&%20Attendance.drawio) | **Tour Booking, Manifest & Attendance** (Đặt tour, Manifest & Điểm danh) | Customer, Tour Guide, Tour Manager, External APIs | Browse tour, Weather API, Seat capacity, QR ticket, Guide manifest attendance |
| **BF-05** | [BF5_Check-Out & Consolidated Invoice.drawio](./BF5_Check-Out%20&%20Consolidated%20Invoice.drawio) | **Check-Out & Consolidated Invoice** (Quyết toán Master Folio & Check-Out) | Receptionist, Customer, Housekeeping, Billing Engine | Folio aggregation, Adjust/Surcharge/Discount, Folio Balance = 0, Room VACANT_DIRTY |
| **BF-06** | [BF6_ Night Audit & Reporting.drawio](./BF6_%20Night%20Audit%20&%20Reporting.drawio) | **Night Audit & Reporting** (Đóng ngày kinh doanh & Báo cáo USALI) | Administrator / Manager, Night Audit Engine, Ledger | Daily closing, Post room nights, Close Business Date, USALI revenue breakdown, Export report |

---

## 2. HƯỚNG DẪN MỞ & XEM SƠ ĐỒ

1. **Xem trực tiếp trong IDE (VS Code / Antigravity):**
   * Cài đặt extension **Draw.io Integration** (tác giả Henning Dieterichs).
   * Click trực tiếp vào bất kỳ file `.drawio` nào ở bảng trên để hiển thị giao diện đồ họa tương tác.
2. **Xem trực tuyến:**
   * Truy cập [https://app.diagrams.net/](https://app.diagrams.net/)
   * Chọn `Open Existing Diagram` $\to$ chọn file `.drawio` tương ứng để xem và chỉnh sửa.
