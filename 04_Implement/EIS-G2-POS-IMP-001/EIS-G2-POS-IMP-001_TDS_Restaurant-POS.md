# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0

# Đặc tả Kỹ thuật — Module 3: Nhà hàng, Room Service, Bếp KOT & Charge to Room

| Field                             | Value                                                                                                                                                                                                     |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Document ID**             | `EIS-G2-POS-IMP-001`                                                                                                                                                                                    |
| **Version**                 | `1.2`                                                                                                                                                                                                   |
| **Date**                    | `2026-11-11`                                                                                                                                                                                            |
| **Status**                  | `Draft`                                                                                                                                                                                                 |
| **Document Owner**          | `[Thành viên phụ trách Module 3]`                                                                                                                                                                   |
| **Author**                  | `[Tên] — Backend Developer`                                                                                                                                                                           |
| **Reviewed by**             | `[Tech Lead]`                                                                                                                                                                                           |
| **DPO Sign-off**            | `[ ] Not required` *(module không xử lý CCCD; chỉ tên, SĐT liên hệ đặt bàn)*                                                                                                               |
| **Approved by**             | `[Giảng viên hướng dẫn]`                                                                                                                                                                           |
| **Last Review**             | `2026-11-11`                                                                                                                                                                                            |
| **Based on EDS**            | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md)                                                                                                                                               |
| **Tuân thủ**              | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-POS-TDD-001](EIS-G2-POS-TDD-001_TestSpec_Restaurant-POS.md)                                                                                                                                        |

---

## CHANGELOG

| Ngày      | Người thực hiện | Nội dung thay đổi                                          |
| ---------- | ------------------- | ------------------------------------------------------------- |
| 2026-09-30 | [Tên — Backend]   | Tạo tài liệu, đối chiếu UC11–UC14 với code hiện tại |
| 2026-10-13 | Codex — Audit     | Đồng bộ TDS với source Module 3; bổ sung bằng chứng file/dòng, trạng thái và kết quả quality gate |
| 2026-11-11 | Codex — Audit     | Đồng bộ luồng đặt bàn xác nhận trực tiếp, best-fit/locking, thanh toán phiên bàn, Room Service/My Dining và bằng chứng test hiện hành |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code) · 1. [Tổng quan](#1-tổng-quan-module) · 2. [Truy vết](#2-ma-trận-truy-vết-traceability-matrix) · 3. [ADR](#3-architecture-decision-records-adr) · 4. [NFR](#4-non-functional-requirements--sla) · 5. [Static](#5-static-modeling-mô-hình-tĩnh) · 6. [Dynamic](#6-dynamic-modeling-mô-hình-động) · 7. [Events](#7-domain-event-catalog) · 8. [Interface](#8-interface-specification-đặc-tả-giao-diện) · 9. [API](#9-api-specification) · 10. [Mã lỗi](#10-bảng-mã-lỗi-error-codes) · 11. [Triển khai](#11-quy-trình-triển-khai-step-by-step) · 12. [Rollback](#12-rollback--incident-runbook) · 13. [Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết) · 14. [Xác minh](#14-phương-pháp-xác-minh) · 15. [Mẫu API](#15-mẫu-thử-thực-tế-api-verification-samples) · 16. [Phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix) · 17. [AI Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 3 là **nhà hàng và bếp**: khách đang ở gọi món về phòng, khách đặt bàn, bếp nhận phiếu món (KOT) theo thời gian thực, và tiền ăn được "ghi nợ vào phòng" để trả một lần khi check-out.

Module 3 hiện cung cấp luồng F&B hoàn chỉnh theo source: catalog/CRUD bàn và thực đơn; đặt bàn công khai được tự động gán bàn best-fit và xác nhận ngay; vận hành phiên bàn; KOT Dine-in/Room Service; KDS realtime; hóa đơn phiên; thanh toán CASH/CARD/VietQR hoặc ghi nợ Folio; My Dining và trang ẩm thực Hải Vân/Sơn Trà.

| Use Case                  | Đã có | Còn thiếu quan trọng nhất |
| ------------------------- | -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| UC11 Gọi món về phòng | Khách dùng booking của chính mình; nhân viên tìm phòng đang lưu trú và tạo KOT độc lập theo phòng; backend xác minh `CHECKED_IN`/phòng vật lý | SSE có code và test service, chưa có phép đo SLA end-to-end |
| UC12 Đặt bàn | Guest không đăng nhập hoặc có tài khoản đều dùng `POST /api/dat-ban`; hệ thống khóa danh sách ứng viên, chọn bàn nhỏ nhất phù hợp và trả `CONFIRMED` | Hủy đặt bàn của khách không nằm trong contract hiện hành; nhân viên vận hành hủy/no-show/đổi bàn |
| UC13 Bếp KOT | `PENDING → PREPARING → SERVED`, hoặc `PENDING → CANCELLED` kèm lý do; lọc/tìm kiếm/phân trang, SSE; DINE_IN gắn `DatBan` | UI KDS không còn bộ lọc ngày; backend vẫn nhận `orderedDate` nhưng frontend không gửi |
| UC14 Thanh toán F&B | Hóa đơn phiên tổng hợp nhiều KOT; CASH/CARD thành công ngay, BANK_TRANSFER tạo/reuse VietQR, DINE_IN có thể ghi Folio; hoàn thành bàn chỉ sau tất toán hoặc tổng 0 | Không tự động chuyển phiên sang `COMPLETED`; nhân viên chủ động hoàn thành bàn |

Phạm vi trên phản ánh source tại `HEAD 9a2685245c28fa938bab3f4c8d6da3f05833347e`. Bằng chứng lớp/method/API nằm ở §1.2, §2 và §9; kết quả chạy test ngày 2026-11-11 nằm ở §14.

Tổng hợp 36 dòng chức năng trong ma trận §2: `DONE/IMPLEMENTED 34`, `PARTIAL 0`, `NOT DONE 0`, `BLOCKED 0`, `NEEDS VERIFICATION 2` (hai SLA realtime/SSE cần đo runtime).

---

## 1. Tổng quan Module

| Field                           | Value                                                                               |
| ------------------------------- | ----------------------------------------------------------------------------------- |
| **Module Name**           | `M3 — Restaurant POS & Room Service`                                             |
| **Bounded Context**       | `Food & Beverage`, `Kitchen Display`, `Folio Posting (F&B)`                   |
| **Data Classification**   | `Internal` + `PII nhẹ` (tên, SĐT đặt bàn) + `Financial` (ghi nợ Folio) |
| **Compliance Scope**      | TCVN 4391:2015 (Room Service 24/7) · Luật Kế toán (Folio append-only)           |
| **Upstream Dependencies** | M2: booking`CHECKED_IN` và Folio `OPEN` · M1: catalog món ăn · CORE        |
| **Downstream Consumers**  | M5: dòng`FNB` trong `giao_dich_so_khach` → hóa đơn, doanh thu USALI F&B    |

### 1.1. Use Case trong phạm vi

| UC   | Tên                    | Actor chính               | Priority |
| ---- | ----------------------- | -------------------------- | -------- |
| UC11 | Đặt món Room Service | Customer (CHECKED_IN)      | 🟠       |
| UC12 | Đặt bàn nhà hàng   | Customer, Guest, F&B Staff | 🟡       |
| UC13 | Quản lý KOT           | F&B Staff                  | 🔴       |
| UC14 | Charge to Room Folio    | F&B Staff                  | 🔴       |

### 1.2. Thành phần code hiện có

| Tầng | File | Ghi chú |
| -------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Controller | `BanAnController`, `MonAnController` | **DONE:** CRUD bàn/nhóm/món cho `MANAGER/ADMIN`; public menu chỉ đọc. Bằng chứng: `BanAnController.java:47-83`, `MonAnController.java:33-112`. |
| Service | `BanAnServiceImpl`, `MonAnServiceImpl` | **DONE:** create/update/delete có chặn xóa khi đã có lịch sử; bằng chứng `BanAnServiceImpl.java:99-160`, `MonAnServiceImpl.java:54-225`. |
| Controller | `DatBanController` | `POST /api/dat-ban` public; staff list/status/change-table; xem và thanh toán hóa đơn phiên bằng direct payment hoặc Folio. Bằng chứng `DatBanController.java:38-147`, `SecurityConfig.java:150-162`. |
| Service | `DatBanServiceImpl` | Khóa ứng viên theo cùng thứ tự, best-fit theo capacity/table number, kiểm overlap qua nửa đêm, lưu `CONFIRMED`; nhận khách sớm tối đa 30 phút, no-show sau 30 phút, chặn hoàn thành khi chưa tất toán. Bằng chứng `DatBanServiceImpl.java:72-133,172-279,281-338`. |
| Controller/Service | `DonMonController`, `DonMonServiceImpl` | Room Service cho khách hoặc staff, DINE_IN theo phiên `SEATED`, KDS lọc/tìm kiếm/phân trang/SSE, hủy KOT `PENDING` cần lý do, chặn gọi thêm sau thanh toán. Bằng chứng `DonMonController.java:51-136`, `DonMonServiceImpl.java:78-84,103-225,240-403`. |
| Repository/Entity/DB | `DonMon.datBan`, `DonMonRepository.findInvoiceOrdersByDatBanId`, `hotel_management.sql` | **DONE:** KOT DINE_IN liên kết `DatBan` bằng `dat_ban_id`, FK `ON DELETE RESTRICT`, index. Bằng chứng `DonMon.java:37-40`, `DonMonRepository.java:217-226`, SQL `468-501`. |
| Service/API | `HoaDonPhienBanServiceImpl`, `GET/POST /api/dat-ban/{id}/invoice/**` | Tổng hợp giá snapshot, tính `UNPAID/PENDING_TRANSFER/PAID/CHARGED_TO_ROOM`; CASH/CARD thu ngay, BANK_TRANSFER tạo/reuse QR, DINE_IN ghi từng KOT vào Folio, khóa `dat_ban` trước khi thu để chống lặp. Bằng chứng `HoaDonPhienBanServiceImpl.java:72-185,201-279,294-365`. |
| Frontend | `ReservationBoard`, `KitchenDashboard`, `RestaurantBillingPage`, `RestaurantManagementPage`, `SessionInvoicePaymentPanel` | Quản lý phiên/KOT/CRUD; thanh toán hợp nhất Dine-in và Room Service; chọn CASH/CARD/VietQR/Folio, tìm phòng đang lưu trú và cảnh báo lệch thông tin. Bằng chứng `RestaurantBillingPage.tsx:103-177`, `SessionInvoicePaymentPanel.tsx:151-613`. |
| My Dining/Landing | `DiningBookingsTab`, `RestaurantLandingPage` | My Dining tải song song đặt bàn/đơn món theo JWT, phân trang và tải lại; landing chỉ hiển thị Hải Vân (trong nhà) và Sơn Trà (ngoài trời/bãi biển). |
| Security | `SecurityConfig`, `@PreAuthorize`, `RateLimitFilter` | Guest được GET menu/zones và POST đặt bàn; API staff/KDS/billing yêu cầu `FNB_STAFF/MANAGER/ADMIN`; POST public bị rate limit. Bằng chứng `SecurityConfig.java:142-162`, `DatBanController.java:56-147`, `RateLimitFilterDatBanTest.java`. |
| Runtime | Maven/ESLint/TypeScript | 73 test Module 3 PASS, gồm 6 integration test MySQL; full Maven FAIL do 8 lỗi M2; full lint FAIL do 3 lỗi tour; TypeScript compile qua nhưng Vite bị chặn bởi native Tailwind/`spawn EPERM`. Xem §14. |

---

## 2. Ma trận Truy vết (Traceability Matrix)

### 2.1. UC11 — Room Service

| Requirement ID      | Mô tả                                                   | Thành phần Code                                    | Hiện trạng                                            | Gap | TC         |
| ------------------- | --------------------------------------------------------- | ---------------------------------------------------- | ------------------------------------------------------- | --- | ---------- |
| **BR-BIZ-23** | Chỉ khách `CHECKED_IN` gọi room service, kiểm ở API | `DonMonServiceImpl.resolveCheckedInBooking()` (`:374-390`) | **DONE** — lọc cả status và người dùng; test hiện có chỉ phủ nhánh không có booking (`DonMonServiceImplTest.java:155`) | — | TC-UC11-01 |
| BR-BIZ-24 | Room service 24/7 | `placeOrder()` (`:94-195`) | **DONE** — không có điều kiện giờ; chưa có test theo Clock | — | TC-UC11-02 |
| BR-BIZ-28 | KOT ≥ 1 món | `validateBaseRequest()` (`:340-352`) | **DONE** — backend chặn rỗng; FE chặn tại `MenuOrderPanel.tsx:113-116`; chưa có automated TC tương ứng | — | TC-UC11-03 |
| BR-BIZ-30 | Món `SOLD_OUT` tự ẩn | `MonAnServiceImpl.getAvailableItems()` (`:119-130`) | **DONE** — dùng `is_available=false`; lúc đặt kiểm lại tại `DonMonServiceImpl.java:153-158` | — | TC-UC11-04, 06 |
| BR-TECH-04 | Bếp nhận KOT < 3 giây | `KotRealtimeServiceImpl` + `publishOrderCreated()` (`DonMonServiceImpl.java:191`) | **NEEDS VERIFICATION** — code phát SSE ngay, nhưng chưa đo end-to-end/SLA | G1 | TC-UC11-05 |
| — | Món không khả dụng bị từ chối lúc đặt | `DonMonServiceImpl.java:147-158` | **DONE** — trả 404/400 trước khi lưu | — | TC-UC11-06 |
| BR-LEGAL-06 | Không gọi món vào phòng của người khác | `findModule3BookingByIdAndStatusAndUser` (`:378-382`) | **DONE** — truy vấn có `nguoiDungId`; chưa có security test | — | TC-UC11-07 |
| UC11 staff | Nhân viên chọn đúng phòng vật lý đang lưu trú | `getRoomServiceStays()`; `resolveStaffRoomServiceStay()` | **IMPLEMENTED** — trả từng phòng đã `actual_check_in`, chưa `actual_check_out`; KOT lưu `dat_phong_id` và note `Giao phòng {roomNumber}` | — | TC-UC11-08 |

### 2.2. UC12 — Đặt bàn

| Requirement ID      | Mô tả                                  | Thành phần Code                                                | Hiện trạng                                                                                                          | Gap | TC                     |
| ------------------- | ---------------------------------------- | ---------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- | --- | ---------------------- |
| **BR-BIZ-26** | Không double-booking bàn | `findAllocationCandidatesForUpdate`; `findOccupiedTableIds`; `changeTable()` | **IMPLEMENTED** — create khóa toàn bộ ứng viên theo thứ tự best-fit; change-table khóa cả phiên và bàn đích; query overlap xử lý qua nửa đêm | — | TC-UC12-01, 04, 09, 10 |
| BR-DATA-05 | UUID | `BaseEntity`; SQL `dat_ban.id CHAR(36) DEFAULT UUID()` | **IMPLEMENTED** trong entity/schema; test Module 3 chưa có assertion sinh UUID tự động | — | TC-UC12-02 |
| UC12 BR12-1 | Không đặt bàn cho quá khứ | `validateRequest()` (`DatBanServiceImpl.java:297-337`) | **DONE** — so với `LocalDateTime.now()`; chưa inject Clock/test boundary | — | TC-UC12-03 |
| UC12 hủy | Nhân viên hủy `CONFIRMED` kèm lý do | `updateReservationStatus()`; `DatBanController` role staff | **IMPLEMENTED** — không còn endpoint hủy của Guest trong contract; lý do được nối vào note, giới hạn 300 ký tự | — | TC-UC12-05 |
| UC12 Actor | Guest chưa đăng nhập đặt được | `SecurityConfig.java:158`; `TableReservationPanel` | **IMPLEMENTED** — POST public, principal có thể null; số điện thoại bắt buộc với khách, email tùy chọn; rate limit áp dụng | — | TC-UC12-06 |
| CORE §10 | Không còn bàn phù hợp trả 409 | `createReservation()` | **IMPLEMENTED** — trả 409 khi không có ứng viên hoặc tất cả overlap; `saveAndFlush` chạy trong transaction đã khóa ứng viên | — | TC-UC12-01, 04 |
| UC12 vận hành | Nhân viên đặt hộ / Walk-in | `ReservationBoard.createReservationFromTable()` gọi API chung | **IMPLEMENTED** bằng luồng chung; backend vẫn tự chọn best-fit theo zone/capacity, không có endpoint Walk-in riêng | — | TC-UC12-08 |
| UC12 lifecycle | `CONFIRMED → SEATED → COMPLETED`; `CONFIRMED → CANCELLED/NO_SHOW` | `ALLOWED_TRANSITIONS`; `canCompleteSession()` | **IMPLEMENTED** — enum/schema/FE không còn `PENDING`; hoàn thành chỉ khi đã tất toán hoặc tổng bằng 0 | — | TC-UC12-05, 11 |
| UC12 paging | Danh sách staff theo khoảng ngày/trạng thái/từ khóa | `findStaffReservationsPage`; controller `page/size` | **IMPLEMENTED** — server page tối đa 50; UI tải các page để sắp thứ tự vận hành rồi phân trang 9 dòng | — | TC-UC12-07 |

### 2.3. UC13 — KOT

| Requirement ID | Mô tả                                       | Thành phần Code                                 | Hiện trạng                                                  | Gap | TC         |
| -------------- | --------------------------------------------- | ------------------------------------------------- | ------------------------------------------------------------- | --- | ---------- |
| BR-BIZ-25 | KOT một chiều, không quay lại | `ALLOWED_TRANSITIONS` (`DonMonServiceImpl.java:70-76`) | **DONE** — `PENDING → PREPARING/CANCELLED`, `PREPARING → SERVED` | — | TC-UC13-01 |
| BR-BIZ-28 | ≥ 1 món cả FE và BE | `validateBaseRequest()`; `MenuOrderPanel.tsx:113-116` | **DONE** — hai tầng đều chặn giỏ rỗng; automated TC chưa viết | — | TC-UC13-02 |
| BR-BIZ-29 | Ghi mốc thời gian mỗi chuyển trạng thái | `statusHistory` + `servedAt` (`DonMonServiceImpl.java:284-294`) | **DONE** — lịch sử có `changed_at`; không có cột riêng cooking-start | — | TC-UC13-03 |
| BR-TECH-04 | Cập nhật realtime | `publishOrderUpdated()` (`:297`), `KitchenDashboard.tsx:181-199` | **NEEDS VERIFICATION** — SSE/polling code có, SLA runtime chưa đo | G9 | TC-UC13-04 |
| UC13 KOT Flow | Nhân viên hủy KOT khi còn `PENDING` | `updateStatus(..., CANCELLED, reason, actor)` | **IMPLEMENTED** — endpoint chỉ role staff; bắt buộc lý do, giữ note giao phòng và ghi lịch sử | — | TC-UC13-05 |
| UC13 sau tất toán | Không gọi thêm món sau `PAID/CHARGED_TO_ROOM` | `hoaDonPhienBanService.isSessionSettled(datBan)` trong `placeOrder()` | **IMPLEMENTED** — trả 409 trước khi tạo KOT | — | TC-UC13-06 |
| Liên kết phiên | KOT DINE_IN bắt buộc đúng `DatBan` SEATED/bàn/khung giờ | `DonMonServiceImpl.java:112-143`; `DonMon.datBan` | **DONE** — khóa reservation và bàn; nhiều KOT/phiên được phép | — | TC-UC13-07…11 |
| Hóa đơn phiên | Tổng hợp KOT theo `datBanId`, loại CANCELLED, giá snapshot | `HoaDonPhienBanServiceImpl.java:33-104` | **DONE** — không phụ thuộc bảng `hoa_don_phien_ban` | — | TC-UC13-12…14 |
| Phân trang KDS | Lọc status/type/keyword/page | `DonMonRepository.findKitchenOrdersPage`; `KitchenDashboard` | **DONE** — server-side page, size tối đa 100 | — | — |

### 2.4. UC14 — Charge to Room

| Requirement ID      | Mô tả                                                             | Thành phần Code                                  | Hiện trạng                                                               | Gap | TC         |
| ------------------- | ------------------------------------------------------------------- | -------------------------------------------------- | -------------------------------------------------------------------------- | --- | ---------- |
| **BR-BIZ-27** | Chỉ booking `CHECKED_IN` được ghi nợ | `chargeToRoom()` (`DonMonServiceImpl.java:303-337`) | **DONE** cho Room Service; trả 400 khi không checked-in | — | TC-UC14-01 |
| UC14 hoàn thành bàn | Chỉ hoàn thành khi tất toán hoặc không phát sinh phí | `canCompleteSession()` + `DatBanServiceImpl.updateReservationStatus()` | **IMPLEMENTED** — không tự chuyển `COMPLETED` sau thanh toán | — | TC-UC14-07 |
| BR-DATA-06 | Mọi dòng Folio gắn booking hợp lệ | FK `giao_dich_so_khach.so_khach_id`; `SoKhach.dat_phong_id UNIQUE` | **DONE** ở schema; chưa integration test | — | TC-UC14-02 |
| BR-DATA-02 | DECIMAL(15,2) | SQL `don_mon.total_amount`, `giao_dich_so_khach.amount` | **DONE** ở schema/entity; chưa precision test | — | TC-UC14-03 |
| UC14 | Không thanh toán/ghi nợ hai lần | `khoaPhienCoTheThanhToan()`; `assertConNo()`; lock payment code | **IMPLEMENTED** — khóa `dat_ban` trước khi tải snapshot, từ chối `PAID/CHARGED_TO_ROOM`; tiền vừa về trong lúc thu tại quầy trả 409 | — | TC-UC14-04, 09 |
| UC09 bước 6 | Folio của booking `CHECKED_IN` | `autoCreateFolioForCheckedInBooking(datPhong)` | **IMPLEMENTED** trong luồng ghi nợ; `DatPhong` chỉ được nhận khi `CHECKED_IN` | — | TC-UC14-01, 05 |
| BR-BIZ-27 | DINE_IN ghi nợ phòng | `HoaDonPhienBanServiceImpl.ghiNoPhong()` | **IMPLEMENTED** — chọn `datPhongId` đang `CHECKED_IN`, tạo/lấy Folio và ghi từng KOT chưa charge | — | TC-UC14-06 |
| UC14 QR | VietQR SePay cho phiên bàn | `thanhToan(..., BANK_TRANSFER)` | **IMPLEMENTED** — reuse QR còn hạn/cùng số tiền; hủy QR cũ khi đổi số tiền hoặc thu tại quầy | — | TC-UC14-08, 09 |
| Screen_Flow#25 | Thanh toán trực tiếp F&B/phiên bàn | `POST /invoice/payment`; `SessionInvoicePaymentPanel` | **IMPLEMENTED** — CASH/CARD/BANK_TRANSFER, trạng thái tính từ `thanh_toan` scope `FNB_DIRECT`; phiên vẫn `SEATED` sau khi thu | — | TC-UC14-10 |
| UC20 | Hóa đơn lưu trú nhận dòng FNB | `giao_dich_so_khach` + Folio | **IMPLEMENTED** cho ghi nợ DINE_IN/Room Service; giao dịch append-only dùng `source_ref_type=FOOD_ORDER` | — | TC-UC14-05, 06 |

### 2.5. Logic Issues

| #  | Nguồn A                                                                 | Nguồn B                                                                       | Quyết định                                                                                                                                                         |
| -- | ------------------------------------------------------------------------ | ------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| L1 | UC13:`PENDING → COOKING → DELIVERED`                                 | Schema, enum`OrderStatus`: `PENDING → PREPARING → SERVED`, `CANCELLED` | Dùng enum thật. Giao diện hiển thị "Chờ nấu / Đang nấu / Đã phục vụ"                                                                                     |
| L2 | RTM TC-UC13-01:`RECEIVED → PREPARING → READY → DELIVERED → BILLED` | Như trên                                                                     | Như trên.`BILLED` thể hiện bằng việc có dòng Folio (`folioCharged = true`)                                                                                |
| L3 | UC04, BR-BIZ-30: trạng thái`AVAILABLE/SOLD_OUT/HIDDEN`               | `mon_an.is_available`; nhóm món `is_active`                              | `SOLD_OUT` = `is_available = 0`. `HIDDEN` = nhóm `is_active = 0`                                                                                             |
| L4 | UC12 Actor: Guest đặt bàn không cần đăng nhập | `SecurityConfig` permit POST `/api/dat-ban`; FE cho tạo public | Chốt theo source hiện tại: anonymous được tạo, hệ thống tự gán bàn và xác nhận; thao tác vận hành chỉ staff. |
| L5 | BR-BIZ-29: cột`cooking_started_at`, `delivered_at`                  | Schema dùng bảng`lich_su_trang_thai_don`                                   | Chấp nhận thiết kế schema, lấy mốc từ lịch sử                                                                                                                |
| L6 | Bản cũ ghi DINE_IN không thể ghi nợ | `HoaDonPhienBanServiceImpl.ghiNoPhong()` hiện ghi từng KOT DINE_IN vào Folio | Mô tả đúng luồng hóa đơn phiên và chống ghi lặp theo `FOOD_ORDER`. |
| L7 | Bản cũ coi `chargeToRoom` lúc tạo KOT là quyết định duy nhất | Thanh toán phiên bàn cho phép chọn Folio tại thời điểm tất toán | Phân biệt Room Service KOT-level và DINE_IN session-level. |
| L8 | Bản cũ mô tả hạn mức cố định 5.000.000 ₫ | Không có nguồn requirement/code hiện hành cho hạn mức này | Loại khỏi phạm vi hiện hành, không mô tả thành chức năng. |
| L9 | Bản cũ kết luận M2 không mở Folio | `autoCreateFolioForCheckedInBooking` được dùng khi check-in và khi ghi nợ | Sửa theo code; test Module 3 xác minh service gọi tạo/lấy Folio. |
| L10 | TDS cũ ghi “không cần thay đổi schema” | Source SQL hiện có `dat_ban.preferred_zone`, `don_mon.dat_ban_id`, FK/index | Sửa mô hình/API theo schema thật; 6 repository integration test đã chạy trên MySQL 8.0.46. |

---

## 3. Architecture Decision Records (ADR)

| ADR                   | Áp dụng                                                                                                             |
| --------------------- | --------------------------------------------------------------------------------------------------------------------- |
| ADR-001               | Toàn bộ. Module đã tuân thủ tốt: Controller mỏng, BR trong Service                                            |
| ADR-003 (chưa viết) | M3 đang dùng`BaseResponse` + `ResponseEntity.status(code)` — **đề xuất làm mẫu chuẩn cho ADR-003** |

### ADR-008 — Khóa hàng `ban_an` khi đặt bàn

| Field            | Value          |
| ---------------- | -------------- |
| **Status** | `Implemented` |
| **Date**   | `2026-11-11` |

#### Bối cảnh

`createReservation()` đọc danh sách bàn bận rồi mới INSERT. Hai request đồng thời cho cùng bàn, giờ chồng nhau nhưng `slot_start` khác nhau (ví dụ 18:00–20:00 và 18:30–20:30) đều qua được bước đọc. UNIQUE `uq_dat_ban_slot` không chặn vì `slot_start` khác.

#### Các phương án

| Phương án                                                             | Ưu                                                 | Nhược                                         |
| ------------------------------------------------------------------------ | --------------------------------------------------- | ----------------------------------------------- |
| A.`SELECT ... FOR UPDATE` trên dòng `ban_an` trước khi kiểm tra | Tuần tự hóa theo từng bàn; không đổi schema | Giữ khóa trong transaction đặt bàn (ngắn) |
| B. Chia khung giờ cố định 30 phút, UNIQUE theo từng ô             | Chặn ở DB                                         | Đổi schema lớn; UI phải đổi               |

#### Quyết định

Source dùng phương án **A**: `findAllocationCandidatesForUpdate()` khóa danh sách ứng viên theo capacity/table number trước khi kiểm overlap; `changeTable()` khóa phiên và bàn đích. `DatBanRepositoryIntegrationTest` xác minh overlap cùng ngày/qua nửa đêm; test reflection xác minh `PESSIMISTIC_WRITE`. Chưa có stress test nhiều thread, vì vậy tài liệu không khẳng định khả năng chịu tải tuyệt đối.

---

## 4. Non-Functional Requirements & SLA

| Category     | Requirement                                             | Target                               | Measurement                                                                 | Basis           |
| ------------ | ------------------------------------------------------- | ------------------------------------ | --------------------------------------------------------------------------- | --------------- |
| Latency | KOT mới xuất hiện trên màn hình bếp | `< 3 giây` | **NEEDS VERIFICATION:** chưa có đo end-to-end; chỉ có publish SSE đồng bộ trong request | BR-TECH-04 |
| Availability | Kênh SSE | 99.5% | **NEEDS VERIFICATION:** emitter in-memory, không metric/uptime test | BR-TECH-04 |
| Concurrency | Nhiều request cùng bàn, giờ chồng nhau | Không gán trùng trong transaction | Khóa pessimistic ứng viên/bàn đích; integration test overlap PASS, chưa stress test nhiều thread | BR-BIZ-26 |
| Integrity | Folio append-only | Trigger `trg_gdsk_no_update/delete` | Source SQL có trigger; service chỉ insert giao dịch | Luật Kế toán |
| Payment idempotency | Một phiên không bị thu/ghi nợ hai lần | `PAID/CHARGED_TO_ROOM` bị từ chối | Khóa phiên và payment code; unit test race tiền về/thu tại quầy PASS | UC14 |

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram

```plantuml
@startuml M3_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA

class DonMon <<Entity>> {
  orderCode: String
  orderType: OrderType
  status: OrderStatus
  chargeToRoom: Boolean
  totalAmount: BigDecimal
  orderedAt: LocalDateTime
  servedAt: LocalDateTime
  datBan: DatBan [0..1]
}

class ChiTietDonMon <<Entity>> {
  quantity: Integer
  unitPrice: BigDecimal
  note: String
}

class LichSuTrangThaiDon <<Entity>> {
  fromStatus: OrderStatus
  toStatus: OrderStatus
  changedAt: LocalDateTime
}

class DatBan <<Entity>> {
  reservationDate: LocalDate
  slotStart: LocalTime
  slotEnd: LocalTime
  partySize: Integer
  status: TableReservationStatus
  preferredZone: String
  banAn: BanAn [1]
}

class BanAn <<Entity>> {
  tableNumber: String
  capacity: Integer
  zone: String
  isActive: Boolean
}

class MonAn <<Entity>> {
  price: BigDecimal
  prepMinutes: Integer
  isAvailable: Boolean
}

class DatPhong <<Entity>>

class GiaoDichSoKhach <<Entity, @Immutable>>

interface DonMonService {
  placeOrder(DonMonRequest, String nguoiDungId, boolean staffOrder)
  getKitchenOrders(OrderStatus)
  updateStatus(String id, OrderStatus, String nguoiDungId)
  chargeToRoom(String id, String nguoiDungId)
  getBillingOrders(...)
}

interface HoaDonPhienBanService {
  getInvoice(String datBanId)
  thanhToan(String datBanId, PaymentMethod, String actorId)
  ghiNoPhong(String datBanId, String datPhongId, String actorId)
  canCompleteSession(DatBan)
}

interface KotRealtimeService {
  subscribe()
  publishOrderCreated()
  publishOrderUpdated()
}

DonMon "1" *-- "1..*" ChiTietDonMon
ChiTietDonMon "*" --> "1" MonAn
DonMon "1" *-- "*" LichSuTrangThaiDon
DonMon "*" --> "0..1" DatPhong
DonMon "*" --> "0..1" BanAn
DonMon "*" --> "0..1" DatBan
DatBan "*" --> "0..1" BanAn
DonMonService ..> KotRealtimeService
DonMonService ..> GiaoDichSoKhach : insertFolioTransaction
HoaDonPhienBanService ..> DatBan
HoaDonPhienBanService ..> DonMon : aggregate
@enduml
```

### 5.2. Data Structure

Bảng nguồn hiện có: `nhom_mon_an` (SQL `392`), `mon_an` (`401`), `ban_an` (`421`), `dat_ban` (`437`), `don_mon` (`468`), `chi_tiet_don_mon` (`503`), `lich_su_trang_thai_don` (`519`), `so_khach` (`687`), `giao_dich_so_khach` (`707`), `hoa_don` (`741`), `thanh_toan` (`784`).

Schema source và MySQL test runtime dùng `dat_ban.status ENUM('CONFIRMED','SEATED','COMPLETED','CANCELLED','NO_SHOW')`, `ban_an_id NOT NULL`, `dat_phong_id` tùy chọn, `preferred_zone`, cùng `don_mon.dat_ban_id` có FK/index. `DatBanRepositoryIntegrationTest` đã chạy trên MySQL 8.0.46 ngày 2026-11-11.

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence — UC11 + UC13 + UC14 (Happy Path đích)

```plantuml
@startuml M3_Flow
actor "Khách phòng 302" as G
actor "Bếp" as K
participant DonMonServiceImpl as S
participant KotRealtimeService as RT
database MySQL as DB

G -> S : placeOrder(ROOM_SERVICE, items)
S -> DB : booking CHECKED_IN của chính khách? (BR-BIZ-23)
S -> DB : món is_available? (BR-BIZ-30)
S -> DB : INSERT don_mon PENDING + chi_tiet
S -> RT : publishOrderCreated  (< 3s, BR-TECH-04)
RT --> K : SSE event
K -> S : updateStatus(PREPARING)
S -> DB : lich_su_trang_thai_don (PENDING→PREPARING)
K -> S : updateStatus(SERVED)
S -> DB : served_at, lịch sử
K -> S : chargeToRoom(id)
S -> DB : booking CHECKED_IN? (BR-BIZ-27)
S -> DB : khóa DatBan; lấy các KOT DINE_IN chưa ghi nợ
S -> DB : booking CHECKED_IN?; lấy/tạo Folio OPEN
S -> DB : INSERT từng giao_dich_so_khach (FNB, DEBIT, FOOD_ORDER)
S -> DB : đánh dấu folioCharged cho từng KOT
@enduml
```

### 6.2. Sequence — Error Path: Folio chưa mở

```plantuml
@startuml M3_Error
participant DonMonServiceImpl as S
database MySQL as DB
S -> DB : datPhong.status = CHECKED_IN?
DB --> S : false
S --> "Thu ngân F&B" : 400 "Chỉ có thể ghi nợ vào phòng đang CHECKED_IN"
note right : Nếu hợp lệ nhưng chưa có Folio OPEN,\nHoaDonPhienBanService gọi autoCreateFolio.
@enduml
```

### 6.3. State Machine

**KOT (`don_mon.status`)** — đã đúng trong code:

```plantuml
@startuml OrderStatus
[*] --> PENDING
PENDING --> PREPARING : Bếp bắt đầu nấu
PENDING --> CANCELLED : Staff hủy qua updateStatus
PREPARING --> SERVED : Phục vụ xong
  SERVED --> [*]
  CANCELLED --> [*]
  note right of SERVED : Terminal trong source hiện tại.
@enduml
```

**Đặt bàn (`dat_ban.status`)** — source hiện tự xác nhận và gán bàn:

```plantuml
@startuml TableReservation
[*] --> CONFIRMED : khách/nhân viên tạo; hệ thống gán best-fit
CONFIRMED --> SEATED : Khách đến
CONFIRMED --> CANCELLED : Nhân viên hủy
CONFIRMED --> NO_SHOW : Quá giờ + thời gian ân hạn
SEATED --> COMPLETED
@enduml
```

> **⚠️ Invariant:**
>
> - Một `don_mon` có tối đa **một** dòng `giao_dich_so_khach` loại `FOOD_ORDER` không bị đối ứng.
> - `charge_to_room = 1` thì `dat_phong_id` khác NULL (`ck_dm_charge_to_room`).
> - Hai `dat_ban` đang hiệu lực của cùng một bàn không có khung giờ chồng nhau.
> - Mọi đặt bàn mới được gán bàn và lưu `CONFIRMED`; `SEATED` luôn được coi là đang chiếm bàn, kể cả ngoài cửa sổ đặt.

---

## 7. Domain Event Catalog

### 7.1. Events Published

| Event Name             | Trigger               | Publisher             | Subscriber                           | Cơ chế                         | Async? |
| ---------------------- | --------------------- | --------------------- | ------------------------------------ | -------------------------------- | ------ |
| `OrderCreated`       | `placeOrder`        | `DonMonServiceImpl` | Màn hình bếp                      | SSE`KotRealtimeService`        | Yes    |
| `OrderStatusChanged` | `updateStatus`      | `DonMonServiceImpl` | Màn hình bếp, phục vụ           | SSE                              | Yes    |
| `FnbChargedToRoom` | `chargeToRoom` | `DonMonServiceImpl` | Folio/UC20 | Dòng `giao_dich_so_khach` | No |
| `TableReserved` | `createReservation` | `DatBanServiceImpl` | Khách đặt bàn | `BookingEmailService.sendTableReservationConfirmation` | Yes |

### 7.2. Events Consumed

| Event Name           | Source | Handler          | Action                                            |
| -------------------- | ------ | ---------------- | ------------------------------------------------- |
| `GuestCheckedIn` | M2 | `FolioService.autoCreateFolioForCheckedInBooking` | Tạo Folio `OPEN`; luồng F&B còn tự tạo khi cần |
| `NightAuditClosed` | M5 | — | Không thuộc hợp đồng Module 3 hiện tại; giao dịch F&B dùng ngày hệ thống |

---

## 8. Interface Specification (Đặc tả Giao diện)

### 8.1. `DonMonService`

```java
// service/DonMonService.java
// @version hiện tại — đối chiếu 2026-11-11
/** @trace UC11, UC13, UC14 | EIS-G2-POS-IMP-001 */
public interface DonMonService {
    BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId, boolean staffOrder);
    BaseResponse<Page<DonMonResponse>> getKitchenOrders(OrderStatus status, OrderType orderType, String keyword, LocalDate orderedDate, int page, int size);
    BaseResponse<Page<DonMonResponse>> getBillingOrders(OrderType orderType, Boolean folioCharged, String keyword, int page, int size);
    BaseResponse<List<RoomServiceStayResponse>> getRoomServiceStays();
    BaseResponse<Page<MyDiningOrderResponse>> getMyDiningOrders(String nguoiDungId, int page, int size);
    BaseResponse<DonMonResponse> updateStatus(String id, OrderStatus targetStatus, String cancellationReason, String nguoiDungId);
    BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId);
}
```

Interface trên phản ánh các thao tác KOT hiện được controller sử dụng; hủy KOT là chuyển `PENDING → CANCELLED` qua `updateStatus` và bắt buộc lý do.

### 8.2. `DatBanService` — thay đổi nội dung

```java
BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId, boolean staffRequest);
BaseResponse<Page<DatBanResponse>> getStaffReservations(LocalDate fromDate, LocalDate toDate, TableReservationStatus status, String keyword, Pageable pageable);
BaseResponse<Page<MyDiningReservationResponse>> getMyReservations(String nguoiDungId, Pageable pageable);
BaseResponse<DatBanResponse> updateReservationStatus(String id, TableReservationStatus targetStatus, String cancellationReason);
BaseResponse<DatBanResponse> changeTable(String id, String banAnId);
```

### 8.3. Repository — bổ sung

```java
// BanAnRepository — khóa các bàn ứng viên khi tự phân bổ và khóa bàn đích khi đổi bàn
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT b FROM BanAn b WHERE b.id = :id")
Optional<BanAn> findByIdForUpdate(@Param("id") String id);

// DonMonRepository — hiện có: tổng hợp KOT theo phiên bàn
List<DonMon> findInvoiceOrdersByDatBanId(String datBanId);
```

Hóa đơn phiên bàn dùng `DonMonRepository.findInvoiceOrdersByDatBanId`; ghi nợ khóa phiên đặt bàn trước khi chọn các KOT chưa ghi Folio.

---

## 9. API Specification

### 9.1. Endpoints Table

| Method    | Path                                                        | Auth              | Roles                           | Idempotent?               | Trạng thái                                 |
| --------- | ----------------------------------------------------------- | ----------------- | ------------------------------- | ------------------------- | -------------------------------------------- |
| `GET`   | `/api/mon-an`, `/api/mon-an/nhom`, `/api/mon-an/{id}` | Public            | —                              | Yes                       | Hiện có                                    |
| `GET` | `/api/ban-an`, `/api/ban-an/kha-dung` | Public | — | Yes | Hiện có; phục vụ chọn/xem bàn và vùng |
| `GET/POST/PUT/DELETE` | `/api/ban-an/admin`, `/api/ban-an`, `/api/ban-an/{id}` | JWT | MANAGER, ADMIN | Tùy method | CRUD hiện có |
| `GET/POST/PUT/DELETE` | `/api/mon-an/admin/**` | JWT | MANAGER, ADMIN | Tùy method | CRUD nhóm/món hiện có |
| `POST`  | `/api/don-mon`                                            | JWT               | GUEST (CHECKED_IN) / FNB_STAFF+ | No                        | Hiện có                                    |
| `GET` | `/api/don-mon/billing` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Hiện có; phân trang đơn SERVED |
| `GET`   | `/api/don-mon/kitchen`, `/kitchen/stream`               | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Hiện có                                    |
| `PATCH` | `/api/don-mon/{id}/status`                                | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |
| `POST`  | `/api/don-mon/{id}/charge-to-room`                        | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Ghi một KOT Room Service đã phục vụ vào Folio |
| `GET` | `/api/don-mon/room-service/stays` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Danh sách lượt lưu trú/phòng vật lý đã xác minh |
| `GET` | `/api/don-mon/my` | JWT | GUEST | Yes | Đơn của tài khoản hiện tại, có phân trang |
| `POST` | `/api/dat-ban` | Public | Anonymous hoặc tài khoản bất kỳ; staff được nhận diện theo role | No | Tự gán bàn best-fit và trả `CONFIRMED` |
| `GET` | `/api/dat-ban/my` | JWT | GUEST | Yes | Đặt bàn của tài khoản hiện tại |
| `GET` | `/api/dat-ban/staff` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Lọc khoảng ngày/trạng thái/từ khóa, có phân trang |
| `PATCH` | `/api/dat-ban/{id}/status`, `/{id}/table`               | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |
| `GET` | `/api/dat-ban/{datBanId}/invoice` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Tổng hợp KOT và trạng thái thanh toán theo phiên |
| `POST` | `/api/dat-ban/{datBanId}/invoice/payment` | JWT | FNB_STAFF, MANAGER, ADMIN | Theo khóa phiên/mã thanh toán | CASH, CARD hoặc BANK_TRANSFER/VietQR |
| `POST` | `/api/dat-ban/{datBanId}/invoice/charge-to-room` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes theo các KOT chưa ghi | Ghi toàn bộ KOT DINE_IN chưa ghi vào Folio |

### 9.2. Request / Response Schemas

#### `POST /api/don-mon`

```json
{ "orderType": "ROOM_SERVICE", "bookingCode": "BK12345678", "chargeToRoom": true,
  "note": "Không hành", "items": [ { "monAnId": "…", "quantity": 2, "note": "ít cay" } ] }
```

**201:**

```json
{ "code": 201, "msg": "Dat mon thanh cong",
  "data": { "orderCode": "KOT-261013-001", "status": "PENDING", "totalAmount": 450000.00,
            "roomNumber": "302", "datBanId": null, "items": [] } }
```

> KOT DINE_IN phải gửi cả `banAnId` và `datBanId`; service khóa và xác minh phiên `SEATED`, đúng bàn, đúng cửa sổ phục vụ và chưa tất toán.

#### `POST /api/don-mon/{id}/charge-to-room`

**200:** `{ "code": 200, "data": { "orderCode": "…", "folioCharged": true } }`
**400 hiện có:** đơn không phải Room Service, chưa `SERVED`, không gắn booking, booking không `CHECKED_IN`, hoặc đã ghi nợ; Folio được lấy/tạo từ lượt lưu trú hợp lệ.

#### `POST /api/dat-ban`

```json
{ "preferredZone": "Terrace", "reservationDate": "2026-10-15", "slotStart": "18:00",
  "partySize": 4, "contactName": "Khách Test", "contactPhone": "0900000001" }
```

**201 public/staff:** service khóa danh sách ứng viên, chọn bàn có sức chứa nhỏ nhất phù hợp (ưu tiên vùng nếu có), trả `CONFIRMED`, gắn `banAnId/tableNumber` và `slotEnd = slotStart + 2 giờ`. Staff có thể bỏ số điện thoại; khách phải cung cấp.
**409:** không còn bàn phù hợp hoặc bàn đã bị chiếm; **400:** thời gian bắt đầu không lớn hơn hiện tại.

---

## 10. Bảng mã lỗi (Error Codes)

| Code        | HTTP | Message (VI)                                                                        | Trigger         | Hiện trạng           |
| ----------- | ---- | ----------------------------------------------------------------------------------- | --------------- | ---------------------- |
| `POS-001` | 400 | Room Service chỉ áp dụng cho booking đang lưu trú của tài khoản hiện tại | BR-BIZ-23 | **DONE**, message không dấu |
| `POS-002` | 400  | Danh sách món không được để trống                                          | BR-BIZ-28       | ✅                     |
| `POS-003` | 400  | Món ăn hiện không khả dụng                                                    | BR-BIZ-30       | ✅                     |
| `POS-004` | 422 | Không thể chuyển trạng thái từ {A} sang {B} | BR-BIZ-25 | **DONE**, message không dấu |
| `POS-005` | 409 | Bàn không khả dụng trong khung giờ này | BR-BIZ-26 | **DONE**; khóa ứng viên + unique active slot, có MySQL integration test |
| `POS-006` | 400 | Thời gian bắt đầu phải lớn hơn thời gian hiện tại | BR12-1 | **DONE** |
| `POS-007` | 400  | Khách hiện không có lượt lưu trú đang check-in                             | BR-BIZ-27       | ✅                     |
| `POS-008` | 400  | Đơn đã được ghi nợ vào phòng trước đó                                 | Chống trùng   | ✅                     |
| `POS-009` | 400  | Không tìm thấy hóa đơn lưu trú đang mở                                    | Folio chưa mở | ✅                     |
| `POS-010` | 409 | Phiên đã thanh toán/ghi nợ hoặc có thanh toán chuyển khoản vừa thành công | Thanh toán phiên | **DONE** |
| `POS-011` | 422 | Không thể hoàn tất phiên khi hóa đơn chưa được tất toán | Vòng đời phiên | **DONE** |
| `POS-012` | 409 | Phiên đặt bàn chưa sẵn sàng/bàn không thuộc phiên | Liên kết KOT–DatBan | **DONE** |
| `POS-013` | 422 | Phiên đặt bàn không còn hiệu lực | Hóa đơn phiên | **DONE** |

> Mã `POS-*` là mã tài liệu, chưa được trả trong payload. Message hiện trộn có dấu/không dấu: `DatBanServiceImpl` phần lớn có dấu nhưng còn một số chuỗi không dấu; `DonMonServiceImpl` phần lớn không dấu. Đây là gap tài liệu/UI, không được coi là đã chuẩn hóa.

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [x] Schema hiện hành có liên kết `dat_ban`–`ban_an`–`dat_phong`, `don_mon`–`dat_ban` và thanh toán `FNB_DIRECT`.
- [x] Security cho phép public xem thực đơn/bàn/vùng và tạo đặt bàn; thao tác vận hành/thu ngân yêu cầu FNB_STAFF, MANAGER hoặc ADMIN.
- [x] M2 cung cấp booking `CHECKED_IN` và Folio; service hóa đơn phiên có cơ chế lấy/tự tạo Folio khi ghi nợ.
- [x] MySQL integration test xác minh truy vấn khóa/phát hiện giao nhau của đặt bàn.

### 11.3. Implementation Steps

#### Chặng M3-1 — UC12 chặn quá khứ và khóa bàn

**DONE:** `validateRequest` chặn quá khứ; tạo mới khóa các bàn ứng viên và chọn best-fit; đổi bàn khóa cả phiên và bàn đích; schema có khóa unique cho active slot.

#### Chặng M3-2 — UC12 quyền hủy

**DONE theo hợp đồng vận hành hiện tại:** staff cập nhật `CONFIRMED → CANCELLED/NO_SHOW`, phải lưu lý do khi hủy. Luồng tạo public không cung cấp endpoint khách tự hủy.

#### Chặng M3-3 — UC14 mở rộng Charge to Room

**DONE:** hỗ trợ cả KOT Room Service riêng lẻ và hóa đơn tổng hợp DINE_IN theo phiên bàn; kiểm tra booking `CHECKED_IN`, lấy/tạo Folio OPEN, ghi từng KOT chưa ghi và chống ghi trùng.

#### Chặng M3-4 — UC13 khách hủy, Admin void; UC11 thời gian dự kiến; sửa thông báo có dấu

**DONE trong phạm vi source hiện tại:** KOT đi theo `PENDING → PREPARING → SERVED` hoặc staff hủy `PENDING → CANCELLED` kèm lý do; SSE phát sự kiện tạo/đổi trạng thái; màn bếp lọc, tìm kiếm và phân trang.

#### Chặng M3-5 — Thanh toán trực tiếp F&B (G18)

**DONE:** màn thanh toán F&B thống nhất Dine-in/Room Service; hóa đơn phiên hỗ trợ CASH/CARD tức thời, BANK_TRANSFER/VietQR có tạo/tái sử dụng QR và đối soát cạnh tranh, hoặc Charge to Room.

### 11.4. Deployment Checklist

- [ ] Smoke test trình duyệt/DB runtime cho luồng check-in → gọi món → phục vụ → thanh toán/ghi Folio → hoàn tất phiên.
- [ ] Đo thực tế SLA SSE dưới 3 giây trên mạng LAN demo.
- [x] Test backend Module 3 mục tiêu: 73/73 PASS ngày 2026-11-11.
- [x] TypeScript compile PASS; [ ] Vite bundle bị chặn bởi native Tailwind/spawn EPERM; [ ] full ESLint còn 3 lỗi ở module Tour ngoài M3.

---

## 12. Rollback & Incident Runbook

| Điều kiện                  | Ngưỡng      | Hành động                                                                                                             |
| ----------------------------- | ------------- | ------------------------------------------------------------------------------------------------------------------------ |
| Ghi nợ sai số tiền         | Bất kỳ      | **Không** xóa dòng Folio (trigger chặn). Ghi dòng `ADJUSTMENT`/`REFUND` đối ứng có `reversal_of_id` |
| SSE mất kết nối liên tục | > 5 lần/giờ | Bếp tải lại trang; kiểm tra timeout proxy                                                                            |

```bash
git revert <commit-hash>
```

---

## 13. Kịch bản Kiểm thử Chi tiết

> Chi tiết: [EIS-G2-POS-TDD-001](EIS-G2-POS-TDD-001_TestSpec_Restaurant-POS.md).

```gherkin
Feature: UC14 Ghi nợ vào phòng
  Scenario: TC-UC14-05 Luồng đầy đủ sau khi M2 mở Folio
    Given test data classification: SYNTHETIC
    And đơn phòng "BK1" vừa check-in qua API M2 (Folio OPEN, số dư 0)
    And khách gọi món ROOM_SERVICE 450.000 ₫, bếp đã SERVED
    When nhân viên F&B gọi charge-to-room
    Then trả 200, folioCharged = true
    And v_so_du_folio.balance của "BK1" = 450.000

Feature: UC12 Không đặt bàn trùng
  Scenario: TC-UC12-04 Khung giờ chồng lấn, start khác nhau
    Given bàn "T01" trống ngày 2026-10-05
    When đồng thời đặt 18:00–20:00 và 18:30–20:30 cho "T01"
    Then đúng 1 đơn thành công
```

| Nhóm | Số TC | Mã |
| ----- | ------ | ---------------- |
| UC11 | 8 | TC-UC11-01 … 08 |
| UC12 | 11 | TC-UC12-01 … 11 |
| UC13 | 14 | TC-UC13-01 … 14 |
| UC14 | 10 | TC-UC14-01 … 10 |

Tổng 43 TC trong TDD đồng bộ: `PASS 27`, `FAIL 0`, `NOT RUN 0`, `NOT WRITTEN 16`, `BLOCKED 0`. PASS chỉ gán khi có method test tương ứng trong lệnh Maven Module 3 đã chạy thành công; xem TDD §4–§5.

---

## 14. Phương pháp Xác minh

**Bằng chứng chạy ngày 2026-11-11 trên worktree trước khi sửa tài liệu:**

- Maven mục tiêu 8 lớp test Module 3: **PASS 73/73**, 0 failure/error/skip.
- Maven toàn backend: **FAIL**, 336 test, 2 failure, 6 error, 5 skipped; cả 8 lỗi/error thuộc `DatPhongServiceImplTest` (Module 2), không thuộc Module 3.
- ESLint riêng 14 file frontend Module 3: **PASS**, exit code 0.
- `npm run lint`: **FAIL 3 error**, đều ở `components/tour/ReviewModal.tsx` và `ReviewSection.tsx`; không có lỗi file Module 3.
- `npm run build`: bước `tsc -b` **PASS**; Vite **FAIL** do không nạp được `@tailwindcss/oxide-win32-x64-msvc` và `spawn EPERM` của môi trường, không phải lỗi TypeScript Module 3.
- Smoke API/UI/SSE runtime: **NOT RUN**. `git diff --check` được chạy lại sau khi đồng bộ hai tài liệu.

```sql
-- Mỗi đơn chỉ ghi nợ một lần (kỳ vọng 0 dòng; service có guard, DB chưa có UNIQUE)
SELECT source_ref_id, COUNT(*) FROM giao_dich_so_khach
WHERE source_ref_type = 'FOOD_ORDER' AND reversal_of_id IS NULL
GROUP BY source_ref_id HAVING COUNT(*) > 1;

-- Không có hai đặt bàn chồng giờ trên cùng bàn (kỳ vọng 0 dòng)
SELECT a.id, b.id FROM dat_ban a JOIN dat_ban b
  ON a.ban_an_id = b.ban_an_id AND a.reservation_date = b.reservation_date AND a.id < b.id
WHERE a.status NOT IN ('CANCELLED','NO_SHOW') AND b.status NOT IN ('CANCELLED','NO_SHOW')
  AND a.slot_start < b.slot_end AND a.slot_end > b.slot_start;

-- Mốc thời gian KOT cho KPI bếp (BR-BIZ-29)
SELECT dm.order_code, l.from_status, l.to_status, l.changed_at
FROM don_mon dm JOIN lich_su_trang_thai_don l ON l.don_mon_id = dm.id
ORDER BY dm.order_code, l.changed_at;
```

---

## 15. Mẫu thử thực tế (API Verification Samples)

```bash
# Bếp nghe SSE
curl -N http://localhost:8080/api/don-mon/kitchen/stream -H "Authorization: Bearer <token-fnb>"

# Khách gọi món
curl -i -X POST http://localhost:8080/api/don-mon -H "Authorization: Bearer <token-khach>" \
  -H "Content-Type: application/json" \
  -d '{"orderType":"ROOM_SERVICE","chargeToRoom":true,"items":[{"monAnId":"<id>","quantity":1}]}'

# Bếp chuyển trạng thái
curl -i -X PATCH http://localhost:8080/api/don-mon/<id>/status -H "Authorization: Bearer <token-fnb>" \
  -H "Content-Type: application/json" -d '{"status":"PREPARING"}'

# Đặt bàn public quá khứ → 400
curl -i -X POST http://localhost:8080/api/dat-ban \
  -H "Content-Type: application/json" \
  -d '{"preferredZone":"Terrace","reservationDate":"2020-01-01","slotStart":"18:00","partySize":2,"contactName":"A","contactPhone":"0900000001"}'
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint                                                           | Anonymous | GUEST             | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
| ------------------------------------------------------------------ | --------- | ----------------- | ------------ | --------- | ---------- | ------- | ----- |
| `GET /api/mon-an/**`                                             | ✅        | ✅                | ✅           | ✅        | ✅         | ✅      | ✅    |
| `POST /api/don-mon` (ROOM_SERVICE)                               | ❌        | ✅ CHECKED_IN Own | ❌           | ✅        | ❌         | ✅      | ✅    |
| `POST /api/don-mon` (DINE_IN)                                    | ❌        | ✅ bàn SEATED    | ❌           | ✅        | ❌         | ✅      | ✅    |
| `/api/don-mon/kitchen/**`, `/{id}/status`, `/charge-to-room` | ❌        | ❌                | ❌           | ✅        | ❌         | ✅      | ✅    |
| `POST /api/dat-ban` | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `/api/dat-ban/staff/**`, `/{id}/status`, `/{id}/table`       | ❌        | ❌                | ❌           | ✅        | ❌         | ✅      | ✅    |
| `GET/POST /api/dat-ban/{id}/invoice/**` | ❌ | ❌ | ❌ | ✅ | ❌ | ✅ | ✅ |
| CRUD `/api/ban-an`, `/api/mon-an/admin/**` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| #  | Constraint                                                                                                                                             | Source              | Last Verified |
| -- | ------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------- | ------------- |
| C1 | Trạng thái KOT dùng`OrderStatus` (`PENDING`, `PREPARING`, `SERVED`, `CANCELLED`). Không thêm `COOKING`, `DELIVERED`, `BILLED`     | L1, L2              | 2026-09-30    |
| C2 | Ghi Folio bằng`giaoDichSoKhachRepository.insertFolioTransaction(...)`. Sửa sai bằng dòng đối ứng. KHÔNG UPDATE/DELETE `giao_dich_so_khach` | Trigger append-only | 2026-09-30    |
| C3 | Ghi nợ hỗ trợ KOT `ROOM_SERVICE` riêng lẻ và hóa đơn phiên `DINE_IN`: booking `CHECKED_IN`, Folio OPEN được lấy/tạo, mỗi KOT chỉ ghi một lần | Code audit | 2026-11-11 |
| C4 | Tạo đặt bàn khóa danh sách ứng viên, tự gán best-fit và lưu `CONFIRMED`; đổi bàn khóa phiên và bàn đích; mọi create chặn thời điểm không lớn hơn hiện tại | ADR-008 audit | 2026-11-11 |
| C5 | Giữ mẫu`ResponseEntity.status(response.getCode()).body(response)` đang dùng trong M3                                                             | ADR-003 đề xuất  | 2026-09-30    |
| C6 | Message backend hiện có cả chuỗi có dấu/không dấu; tài liệu phải ghi đúng payload thực tế | Code audit | 2026-11-11 |
| C7 | KOT DINE_IN phải có `datBanId` và `banAnId`, phiên `SEATED`, đúng bàn và trong khung giờ; hóa đơn phiên tổng hợp từ giá snapshot | Code audit | 2026-11-11 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M3 POS]
Theo EIS-G2-POS-IMP-001, ADR-001, ADR-008:

1. OrderStatus: PENDING -> PREPARING -> SERVED; PENDING -> CANCELLED. Dùng ALLOWED_TRANSITIONS hiện có.
2. Folio append-only: insertFolioTransaction(soKhachId, "FNB", "DEBIT", amount, desc, "FOOD_ORDER", donMonId, businessDate, actorId).
3. chargeToRoom hỗ trợ ROOM_SERVICE riêng lẻ và DINE_IN theo phiên: CHECKED_IN + Folio OPEN (lấy/tạo) + KOT chưa ghi.
4. createReservation: public/staff đều tự phân bổ best-fit và trả CONFIRMED; khóa ứng viên khi tạo và khóa phiên/bàn đích khi đổi.
5. Trả BaseResponse với code đúng và Controller dùng ResponseEntity.status(code).
6. DINE_IN phải gắn datBanId + banAnId của phiên SEATED; invoice đọc bằng datBanId và giá snapshot.

[CONTEXT BLOCK]
- Bounded Context: F&B, Kitchen Display, Folio Posting
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16

[TASK BLOCK]
Implement {Chặng M3-x}. Tests phải cover TC tương ứng trong EIS-G2-POS-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [x] Traceable · [x] Không generic · [x] ≥ 3 constraint · [x] Tham chiếu §8, §16

### 17.4. Anti-Pattern Detection

| AP-ID     | Dấu hiệu                                                      | Hành động                                  |
| --------- | --------------------------------------------------------------- | --------------------------------------------- |
| AP-AI-001 | Dùng`giaoDichSoKhachRepository.save(...)` rồi sửa bản ghi | Reject — entity`@Immutable`, trigger chặn |
| AP-AI-003 | Tự chia khung giờ 30 phút cho đặt bàn                     | Reject — trái ADR-008                       |
| AP-AI-005 | Gọi`OrderStatus.COOKING`                                     | Reject — không tồn tại                    |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
