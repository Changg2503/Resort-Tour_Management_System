# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0

# Đặc tả Kỹ thuật — Module 3: Nhà hàng, Room Service, Bếp KOT & Charge to Room

| Field                             | Value                                                                                                                                                                                                     |
| --------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Document ID**             | `EIS-G2-POS-IMP-001`                                                                                                                                                                                    |
| **Version**                 | `1.1`                                                                                                                                                                                                   |
| **Date**                    | `2026-10-13`                                                                                                                                                                                            |
| **Status**                  | `Draft`                                                                                                                                                                                                 |
| **Document Owner**          | `[Thành viên phụ trách Module 3]`                                                                                                                                                                   |
| **Author**                  | `[Tên] — Backend Developer`                                                                                                                                                                           |
| **Reviewed by**             | `[Tech Lead]`                                                                                                                                                                                           |
| **DPO Sign-off**            | `[ ] Not required` *(module không xử lý CCCD; chỉ tên, SĐT liên hệ đặt bàn)*                                                                                                               |
| **Approved by**             | `[Giảng viên hướng dẫn]`                                                                                                                                                                           |
| **Last Review**             | `2026-10-13`                                                                                                                                                                                            |
| **Based on EDS**            | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md)                                                                                                                                               |
| **Tuân thủ**              | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-POS-TDD-001](EIS-G2-POS-TDD-001_TestSpec_Restaurant-POS.md)                                                                                                                                        |

---

## CHANGELOG

| Ngày      | Người thực hiện | Nội dung thay đổi                                          |
| ---------- | ------------------- | ------------------------------------------------------------- |
| 2026-09-30 | [Tên — Backend]   | Tạo tài liệu, đối chiếu UC11–UC14 với code hiện tại |
| 2026-10-13 | Codex — Audit     | Đồng bộ TDS với source Module 3; bổ sung bằng chứng file/dòng, trạng thái và kết quả quality gate |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code) · 1. [Tổng quan](#1-tổng-quan-module) · 2. [Truy vết](#2-ma-trận-truy-vết-traceability-matrix) · 3. [ADR](#3-architecture-decision-records-adr) · 4. [NFR](#4-non-functional-requirements--sla) · 5. [Static](#5-static-modeling-mô-hình-tĩnh) · 6. [Dynamic](#6-dynamic-modeling-mô-hình-động) · 7. [Events](#7-domain-event-catalog) · 8. [Interface](#8-interface-specification-đặc-tả-giao-diện) · 9. [API](#9-api-specification) · 10. [Mã lỗi](#10-bảng-mã-lỗi-error-codes) · 11. [Triển khai](#11-quy-trình-triển-khai-step-by-step) · 12. [Rollback](#12-rollback--incident-runbook) · 13. [Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết) · 14. [Xác minh](#14-phương-pháp-xác-minh) · 15. [Mẫu API](#15-mẫu-thử-thực-tế-api-verification-samples) · 16. [Phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix) · 17. [AI Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 3 là **nhà hàng và bếp**: khách đang ở gọi món về phòng, khách đặt bàn, bếp nhận phiếu món (KOT) theo thời gian thực, và tiền ăn được "ghi nợ vào phòng" để trả một lần khi check-out.

Source hiện có đủ nền tảng menu/bàn, đặt bàn chờ xác nhận, KOT tại bàn gắn phiên, KDS/SSE và hóa đơn tổng hợp theo phiên. Tuy nhiên thanh toán trực tiếp, mở rộng Charge to Room và kiểm thử UC11–UC14 vẫn chưa hoàn tất.

| Use Case                  | Đã có | Còn thiếu quan trọng nhất |
| ------------------------- | -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ |
| UC11 Gọi món về phòng | Kiểm tra booking `CHECKED_IN`, menu khả dụng, KOT và SSE | Chưa trả thời gian dự kiến; chưa có test chuyên biệt cho hầu hết rule UC11 |
| UC12 Đặt bàn | Khách đăng nhập tạo `PENDING`; staff xác nhận/gán bàn; vòng đời và phân trang | Anonymous Guest bị cả FE/BE chặn; staff-create/đổi bàn chưa khóa `ban_an`; chưa có API Walk-in riêng |
| UC13 Bếp KOT | `PENDING → PREPARING → SERVED`, SSE, phân trang; DINE_IN gắn `DatBan` | Chưa có hủy của chủ đơn/Admin void; SLA `< 3 giây` chưa đo runtime |
| UC14 Ghi nợ vào phòng | Room Service `SERVED` ghi một dòng FNB vào Folio `OPEN`; M2 đã có code mở Folio | Chỉ hỗ trợ `ROOM_SERVICE`, chưa hạn mức, chưa lấy ngày làm việc, chưa có test tích hợp |

**Tổng kiểm kê 27 chức năng:** `DONE 13` · `PARTIAL 7` · `NOT DONE 3` · `BLOCKED 1` · `NEEDS VERIFICATION 3`. Bằng chứng chi tiết nằm ở §1.2 và §2; trạng thái phản ánh source tại `HEAD d18ea87c4a5b36daf725d3e3e9417b98377631b5` cùng thay đổi sẵn ở `RestaurantMenuPage.tsx`.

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
| Controller | `DatBanController` | **DONE:** staff list/pending/confirm/status/change-table/invoice có role F&B; **PARTIAL:** create và cancel không có `@PreAuthorize`. Bằng chứng `DatBanController.java:35-126`. |
| Service | `DatBanServiceImpl` | **DONE:** guest tạo `PENDING`, staff tạo `CONFIRMED`, xác nhận, vòng đời và phân trang. **PARTIAL:** staff booking dùng luồng chung thay API Walk-in riêng; create/change-table không khóa bàn. Bằng chứng `DatBanServiceImpl.java:40-50,66-133,181-293`. |
| Controller/Service | `DonMonController`, `DonMonServiceImpl` | **DONE:** Room Service, DINE_IN, KDS phân trang, state machine, SSE, Charge to Room cơ bản. **PARTIAL:** thiếu guest cancel/Admin void; Charge to Room chỉ nhận Room Service. Bằng chứng `DonMonController.java:39-113`, `DonMonServiceImpl.java:70-76,94-195,201-337`. |
| Repository/Entity/DB | `DonMon.datBan`, `DonMonRepository.findInvoiceOrdersByDatBanId`, `hotel_management.sql` | **DONE:** KOT DINE_IN liên kết `DatBan` bằng `dat_ban_id`, FK `ON DELETE RESTRICT`, index. Bằng chứng `DonMon.java:37-40`, `DonMonRepository.java:217-226`, SQL `468-501`. |
| Service/API | `HoaDonPhienBanServiceImpl`, `GET /api/dat-ban/{datBanId}/invoice` | **DONE:** tổng hợp nhiều KOT theo phiên, bỏ KOT hủy, dùng giá snapshot. **PARTIAL:** field `id/invoiceNumber/status` luôn `null`; chưa phát hành/thanh toán. Bằng chứng `HoaDonPhienBanServiceImpl.java:33-68`, `DatBanController.java:119-126`. |
| Frontend | `ReservationBoard`, `KitchenDashboard`, `RestaurantBillingPage`, `RestaurantManagementPage` | **DONE:** quản lý đặt bàn/KOT/CRUD và một bảng F&B hợp nhất; **PARTIAL:** nút thanh toán phiên chỉ mở modal, không có API. Bằng chứng `ReservationBoard.tsx:205-487,622-706`, `RestaurantBillingPage.tsx:95-173,227-239`. |
| Security | `SecurityConfig` + `@PreAuthorize` | **PARTIAL:** backend bảo vệ staff API, nhưng `GET /api/ban-an/**` và `POST /api/dat-ban` không public nên lệch actor Guest; frontend outer admin route cho cả `RECEPTIONIST/TOUR_GUIDE` rồi backend mới trả 403. Bằng chứng `SecurityConfig.java:141-157`, `App.tsx:87-94`. |
| Dependency Folio | `DatPhongServiceImpl`, `FolioServiceImpl` | **NEEDS VERIFICATION:** check-in đã gọi tạo Folio `OPEN`, bác bỏ nhận định cũ “luôn thất bại”; exception bị `catch (Exception ignored)`, chưa có integration test. Bằng chứng `DatPhongServiceImpl.java:298-308`, `FolioServiceImpl.java:42-76`. |
| Runtime | Maven/ESLint/TypeScript | **NEEDS VERIFICATION:** unit test 17/17 PASS; lint riêng M3 PASS; chưa smoke API/UI/SSE/DB. Full lint/build fail do file ngoài M3, xem §14. |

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
| UC11 bước 8 | Hiển thị thời gian dự kiến phục vụ | `mon_an.prep_minutes`; `DonMonResponse` | **NOT DONE** — response không có field dự kiến | G2 | TC-UC11-08 |

### 2.2. UC12 — Đặt bàn

| Requirement ID      | Mô tả                                  | Thành phần Code                                                | Hiện trạng                                                                                                          | Gap | TC                     |
| ------------------- | ---------------------------------------- | ---------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- | --- | ---------------------- |
| **BR-BIZ-26** | Không double-booking bàn | `findOccupiedTableIds`; `confirmReservation()` khóa `ban_an` | **PARTIAL** — confirm PENDING khóa bàn (`DatBanServiceImpl.java:233`), nhưng staff create và `changeTable()` không khóa; UNIQUE chỉ chặn cùng `slot_start` | G3 | TC-UC12-01, 04 |
| BR-DATA-05 | UUID | `BaseEntity.java:13-17`; SQL `dat_ban.id CHAR(36) DEFAULT UUID()` | **NEEDS VERIFICATION** — code/schema đúng, chưa có persistence test UUID | G4 | TC-UC12-02 |
| UC12 BR12-1 | Không đặt bàn cho quá khứ | `validateRequest()` (`DatBanServiceImpl.java:297-337`) | **DONE** — so với `LocalDateTime.now()`; chưa inject Clock/test boundary | — | TC-UC12-03 |
| BR-LEGAL-06 | Chỉ chủ đơn hủy được | `cancelReservation()` (`:140-160`) | **PARTIAL** — kiểm owner khi có owner; guest PENDING không có nút hủy ở FE, đơn owner-null không có cơ chế mã tra cứu | G5 | TC-UC12-05 |
| UC12 Actor | Guest chưa đăng nhập đặt được | `SecurityConfig.java:141-157`; `TableReservationPanel.tsx:137` | **NOT DONE** — source hiện yêu cầu đăng nhập ở cả FE và BE, lệch requirement | G6 | TC-UC12-06 |
| CORE §10 | Trùng UNIQUE trả 409, không 500 | `BaseResponse.error(409)` trước insert | **PARTIAL** — nhánh kiểm tra trả 409; race tại DB chưa có handler/test tích hợp | G7 | TC-CORE-03 |
| UC12 vận hành | Nhân viên đặt hộ / Walk-in | `ReservationBoard.tsx:418-487` gọi API create chung | **PARTIAL** — đặt hộ tại quầy có UI và tạo `CONFIRMED`; không có endpoint/flag Walk-in riêng | G8 | TC-UC12-07…11 |
| UC12 lifecycle | `PENDING → CONFIRMED → SEATED → COMPLETED` | `DatBanServiceImpl.java:40-50,192-253` | **DONE** — confirm là method riêng; không cho PENDING nhảy SEATED | — | TC-UC12-09…11 |
| UC12 paging | Danh sách ngày/trạng thái và PENDING toàn ngày | `DatBanRepository.java:48-91`; controller `:61-87` | **DONE** — Spring `Page`, size giới hạn 1..50 | — | TC-UC12-07 |

### 2.3. UC13 — KOT

| Requirement ID | Mô tả                                       | Thành phần Code                                 | Hiện trạng                                                  | Gap | TC         |
| -------------- | --------------------------------------------- | ------------------------------------------------- | ------------------------------------------------------------- | --- | ---------- |
| BR-BIZ-25 | KOT một chiều, không quay lại | `ALLOWED_TRANSITIONS` (`DonMonServiceImpl.java:70-76`) | **DONE** — `PENDING → PREPARING/CANCELLED`, `PREPARING → SERVED` | — | TC-UC13-01 |
| BR-BIZ-28 | ≥ 1 món cả FE và BE | `validateBaseRequest()`; `MenuOrderPanel.tsx:113-116` | **DONE** — hai tầng đều chặn giỏ rỗng; automated TC chưa viết | — | TC-UC13-02 |
| BR-BIZ-29 | Ghi mốc thời gian mỗi chuyển trạng thái | `statusHistory` + `servedAt` (`DonMonServiceImpl.java:284-294`) | **DONE** — lịch sử có `changed_at`; không có cột riêng cooking-start | — | TC-UC13-03 |
| BR-TECH-04 | Cập nhật realtime | `publishOrderUpdated()` (`:297`), `KitchenDashboard.tsx:181-199` | **NEEDS VERIFICATION** — SSE/polling code có, SLA runtime chưa đo | G9 | TC-UC13-04 |
| UC13 KOT Flow | Khách hủy khi còn `PENDING` | Không có endpoint/service owner-cancel | **NOT DONE** — chỉ staff endpoint status | G10 | TC-UC13-05 |
| BR-BIZ-25 | KOT `SERVED` chỉ Admin void kèm lý do | Không có `voidDonMon()` | **NOT DONE** | G11 | TC-UC13-06 |
| Liên kết phiên | KOT DINE_IN bắt buộc đúng `DatBan` SEATED/bàn/khung giờ | `DonMonServiceImpl.java:112-143`; `DonMon.datBan` | **DONE** — khóa reservation và bàn; nhiều KOT/phiên được phép | — | TC-UC13-07…11 |
| Hóa đơn phiên | Tổng hợp KOT theo `datBanId`, loại CANCELLED, giá snapshot | `HoaDonPhienBanServiceImpl.java:33-104` | **DONE** — không phụ thuộc bảng `hoa_don_phien_ban` | — | TC-UC13-12…14 |
| Phân trang KDS | Lọc status/type/keyword/page | `DonMonRepository.findKitchenOrdersPage`; `KitchenDashboard` | **DONE** — server-side page, size tối đa 100 | — | — |

### 2.4. UC14 — Charge to Room

| Requirement ID      | Mô tả                                                             | Thành phần Code                                  | Hiện trạng                                                               | Gap | TC         |
| ------------------- | ------------------------------------------------------------------- | -------------------------------------------------- | -------------------------------------------------------------------------- | --- | ---------- |
| **BR-BIZ-27** | Chỉ booking `CHECKED_IN` được ghi nợ | `chargeToRoom()` (`DonMonServiceImpl.java:303-337`) | **DONE** cho Room Service; trả 400 khi không checked-in | — | TC-UC14-01 |
| BR-BIZ-27 (RTM) | Hạn mức ghi nợ mặc định 5.000.000 ₫ | Không có config/query balance trong M3 | **NOT DONE** | G12 | TC-UC14-07 |
| BR-DATA-06 | Mọi dòng Folio gắn booking hợp lệ | FK `giao_dich_so_khach.so_khach_id`; `SoKhach.dat_phong_id UNIQUE` | **DONE** ở schema; chưa integration test | — | TC-UC14-02 |
| BR-DATA-02 | DECIMAL(15,2) | SQL `don_mon.total_amount`, `giao_dich_so_khach.amount` | **DONE** ở schema/entity; chưa precision test | — | TC-UC14-03 |
| UC14 | Không ghi nợ 2 lần cùng một đơn | `existsBySourceRefTypeAndSourceRefId` (`DonMonServiceImpl.java:320`) | **DONE** ở service; DB chưa có unique constraint nguồn | G13 | TC-UC14-04 |
| UC09 bước 6 | Folio phải đang mở | M2 gọi `autoCreateFolioForCheckedInBooking()` | **NEEDS VERIFICATION** — dependency đã có code, nhưng M2 nuốt mọi exception và không có flow IT | G14 | TC-UC14-05 |
| BR-BIZ-27 | Khách đang ở ăn tại nhà hàng DINE_IN ghi nợ | `chargeToRoom()` | **NOT DONE** — service từ chối mọi loại khác `ROOM_SERVICE` tại `:308-310` | G15 | TC-UC14-06 |
| UC14 bước 1 | Quyết định ghi nợ sau khi phục vụ | `chargeToRoom()` | **PARTIAL** — endpoint gọi sau `SERVED`, nhưng đơn phải đã chọn `chargeToRoom=true` lúc đặt | G16 | TC-UC14-08 |
| M5 Night Audit | `business_date` theo ngày làm việc đang mở | `insertFolioTransaction(..., LocalDate.now(), ...)` | **BLOCKED** bởi ngày làm việc M5; code hiện dùng ngày hệ thống | G17 | TC-UC14-09 |
| Screen_Flow#25 | Thanh toán trực tiếp F&B/phiên bàn | UI có nút; schema có `FNB_DIRECT` | **NOT DONE** — không có API/service; UI ghi rõ không giả lập (`RestaurantBillingPage.tsx:239`) | G18 | TC-UC14-10 |
| UC20 | Hóa đơn lưu trú tổng hợp nhận dòng FNB | `giao_dich_so_khach` + Folio UI/service | **PARTIAL** — có dòng FNB append-only và màn Folio, chưa có IT từ M3 tới invoice/check-out | G19 | TC-UC14-05 |

### 2.5. Logic Issues

| #  | Nguồn A                                                                 | Nguồn B                                                                       | Quyết định                                                                                                                                                         |
| -- | ------------------------------------------------------------------------ | ------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| L1 | UC13:`PENDING → COOKING → DELIVERED`                                 | Schema, enum`OrderStatus`: `PENDING → PREPARING → SERVED`, `CANCELLED` | Dùng enum thật. Giao diện hiển thị "Chờ nấu / Đang nấu / Đã phục vụ"                                                                                     |
| L2 | RTM TC-UC13-01:`RECEIVED → PREPARING → READY → DELIVERED → BILLED` | Như trên                                                                     | Như trên.`BILLED` thể hiện bằng việc có dòng Folio (`folioCharged = true`)                                                                                |
| L3 | UC04, BR-BIZ-30: trạng thái`AVAILABLE/SOLD_OUT/HIDDEN`               | `mon_an.is_available`; nhóm món `is_active`                              | `SOLD_OUT` = `is_available = 0`. `HIDDEN` = nhóm `is_active = 0`                                                                                             |
| L4 | UC12 Actor: Guest đặt bàn không cần đăng nhập | `SecurityConfig` và FE bắt đăng nhập | Ghi nhận gap, không sửa SecurityConfig theo phạm vi audit. Cần BA/Security chốt anonymous + cơ chế hủy an toàn. |
| L5 | BR-BIZ-29: cột`cooking_started_at`, `delivered_at`                  | Schema dùng bảng`lich_su_trang_thai_don`                                   | Chấp nhận thiết kế schema, lấy mốc từ lịch sử                                                                                                                |
| L6 | Code chỉ `ROOM_SERVICE` ghi nợ | BR-BIZ-27 không loại DINE_IN của khách đang ở | Giữ là gap chưa triển khai; không mô tả như code hiện có. |
| L7 | Code yêu cầu cờ `chargeToRoom` từ lúc đặt | UC14 bước 1 quyết định sau phục vụ | Giữ là gap; endpoint hiện không tự đặt cờ. |
| L8 | RTM nêu hạn mức 5.000.000 ₫ | Business_Rules BR-BIZ-27 không nêu con số | Chưa triển khai; cần BA xác nhận nguồn chuẩn trước khi code/test. |
| L9 | TDS cũ kết luận M2 không mở Folio | `DatPhongServiceImpl` hiện gọi `FolioService.autoCreateFolioForCheckedInBooking` | Sửa nhận định: dependency đã có code nhưng cần IT vì exception đang bị bỏ qua. |
| L10 | TDS cũ ghi “không cần thay đổi schema” | Source SQL hiện có `dat_ban.preferred_zone`, `don_mon.dat_ban_id`, FK/index | Sửa mô hình và API theo schema thật; runtime DB chưa được đối chiếu trực tiếp. |

---

## 3. Architecture Decision Records (ADR)

| ADR                   | Áp dụng                                                                                                             |
| --------------------- | --------------------------------------------------------------------------------------------------------------------- |
| ADR-001               | Toàn bộ. Module đã tuân thủ tốt: Controller mỏng, BR trong Service                                            |
| ADR-003 (chưa viết) | M3 đang dùng`BaseResponse` + `ResponseEntity.status(code)` — **đề xuất làm mẫu chuẩn cho ADR-003** |

### ADR-008 — Khóa hàng `ban_an` khi đặt bàn

| Field            | Value          |
| ---------------- | -------------- |
| **Status** | `Partially implemented` |
| **Date**   | `2026-10-13` |

#### Bối cảnh

`createReservation()` đọc danh sách bàn bận rồi mới INSERT. Hai request đồng thời cho cùng bàn, giờ chồng nhau nhưng `slot_start` khác nhau (ví dụ 18:00–20:00 và 18:30–20:30) đều qua được bước đọc. UNIQUE `uq_dat_ban_slot` không chặn vì `slot_start` khác.

#### Các phương án

| Phương án                                                             | Ưu                                                 | Nhược                                         |
| ------------------------------------------------------------------------ | --------------------------------------------------- | ----------------------------------------------- |
| A.`SELECT ... FOR UPDATE` trên dòng `ban_an` trước khi kiểm tra | Tuần tự hóa theo từng bàn; không đổi schema | Giữ khóa trong transaction đặt bàn (ngắn) |
| B. Chia khung giờ cố định 30 phút, UNIQUE theo từng ô             | Chặn ở DB                                         | Đổi schema lớn; UI phải đổi               |

#### Quyết định

Source đã có phương án **A** qua `BanAnRepository.findByIdForUpdate()` (`BanAnRepository.java:17-20`) và dùng khi xác nhận PENDING (`DatBanServiceImpl.java:233`). Chưa áp dụng cho staff create trực tiếp và đổi bàn (`:80`, `:277` vẫn `findById`), nên concurrency chỉ **PARTIAL**; chưa có integration test nhiều transaction.

---

## 4. Non-Functional Requirements & SLA

| Category     | Requirement                                             | Target                               | Measurement                                                                 | Basis           |
| ------------ | ------------------------------------------------------- | ------------------------------------ | --------------------------------------------------------------------------- | --------------- |
| Latency | KOT mới xuất hiện trên màn hình bếp | `< 3 giây` | **NEEDS VERIFICATION:** chưa có đo end-to-end; chỉ có publish SSE đồng bộ trong request | BR-TECH-04 |
| Availability | Kênh SSE | 99.5% | **NEEDS VERIFICATION:** emitter in-memory, không metric/uptime test | BR-TECH-04 |
| Concurrency | Nhiều request cùng bàn, giờ chồng nhau | Đúng 1 thành công | **PARTIAL:** lock chỉ ở confirm; TC concurrency chưa viết | BR-BIZ-26 |
| Integrity | Folio append-only | Trigger `trg_gdsk_no_update/delete` | **DONE trong source SQL**, chưa chạy integration DB | Luật Kế toán |
| Credit | Tổng ghi nợ F&B + Tour chưa thanh toán ≤ hạn mức | 5.000.000 ₫ nếu BA xác nhận | **NOT DONE:** không config/query/check | RTM, L8 |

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
  banAn: BanAn [0..1]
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

Schema source đã có `dat_ban.status PENDING`, `ban_an_id NULL`, `preferred_zone`, và `don_mon.dat_ban_id` với FK/index. Đây là sửa nhận định cũ “không đổi schema”. Audit không kết nối MySQL runtime nên trạng thái runtime DB là **NEEDS VERIFICATION**.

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
S -> DB : đã ghi nợ đơn này chưa?
S -> DB : Folio OPEN? (đã có code M2 tạo khi check-in; cần IT)
S -> DB : INSERT giao_dich_so_khach (FNB, DEBIT, business_date = LocalDate.now hiện tại)
note right of S : Chưa kiểm hạn mức; chưa dùng ngày làm việc OPEN
@enduml
```

### 6.2. Sequence — Error Path: Folio chưa mở

```plantuml
@startuml M3_Error
participant DonMonServiceImpl as S
database MySQL as DB
S -> DB : soKhachRepository.findByDatPhong_IdAndStatus(id, OPEN)
DB --> S : empty
S --> "Bếp" : 400 "Không tìm thấy hóa đơn lưu trú đang mở cho khách"
note right : Không còn kết luận "luôn xảy ra".\nM2 đã gọi tạo Folio nhưng đang nuốt exception; cần integration test.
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
note right of SERVED : Terminal trong source hiện tại.\nGuest cancel và Admin void là gap chưa triển khai.
@enduml
```

**Đặt bàn (`dat_ban.status`)** — source hiện phân nhánh guest/staff:

```plantuml
@startuml TableReservation
[*] --> PENDING : khách gửi yêu cầu
[*] --> CONFIRMED : nhân viên đặt hộ
PENDING --> CONFIRMED : nhân viên gán bàn
PENDING --> CANCELLED
CONFIRMED --> SEATED : Khách đến
CONFIRMED --> CANCELLED : Khách/nhân viên hủy
CONFIRMED --> NO_SHOW : Quá giờ + thời gian ân hạn
SEATED --> COMPLETED
@enduml
```

> **⚠️ Invariant:**
>
> - Một `don_mon` có tối đa **một** dòng `giao_dich_so_khach` loại `FOOD_ORDER` không bị đối ứng.
> - `charge_to_room = 1` thì `dat_phong_id` khác NULL (`ck_dm_charge_to_room`).
> - Hai `dat_ban` đang hiệu lực của cùng một bàn không có khung giờ chồng nhau.
> - `PENDING` chưa gán bàn không chiếm bàn; chỉ `CONFIRMED` và `SEATED` được query availability coi là đang chiếm (`BanAnServiceImpl.java:23-26`).

---

## 7. Domain Event Catalog

### 7.1. Events Published

| Event Name             | Trigger               | Publisher             | Subscriber                           | Cơ chế                         | Async? |
| ---------------------- | --------------------- | --------------------- | ------------------------------------ | -------------------------------- | ------ |
| `OrderCreated`       | `placeOrder`        | `DonMonServiceImpl` | Màn hình bếp                      | SSE`KotRealtimeService`        | Yes    |
| `OrderStatusChanged` | `updateStatus`      | `DonMonServiceImpl` | Màn hình bếp, phục vụ           | SSE                              | Yes    |
| `FnbChargedToRoom` | `chargeToRoom` | `DonMonServiceImpl` | Folio/UC20 | Dòng `giao_dich_so_khach` | No |
| `TableReserved` | `createReservation` | — | Email/SMS xác nhận | **NOT DONE:** không có publisher/notification trong `DatBanServiceImpl` | — |

### 7.2. Events Consumed

| Event Name           | Source | Handler          | Action                                            |
| -------------------- | ------ | ---------------- | ------------------------------------------------- |
| `GuestCheckedIn` | M2 | `FolioService.autoCreateFolioForCheckedInBooking` | Tạo Folio `OPEN`; **NEEDS VERIFICATION** do exception bị bỏ qua |
| `NightAuditClosed` | M5 | — | **BLOCKED/NOT IMPLEMENTED:** `chargeToRoom` vẫn dùng `LocalDate.now()` |

---

## 8. Interface Specification (Đặc tả Giao diện)

### 8.1. `DonMonService`

```java
// service/DonMonService.java
// @version hiện tại — đối chiếu 2026-10-13
/** @trace UC11, UC13, UC14 | EIS-G2-POS-IMP-001 */
public interface DonMonService {
    BaseResponse<DonMonResponse> placeOrder(DonMonRequest request, String nguoiDungId, boolean staffOrder);
    BaseResponse<Page<DonMonResponse>> getKitchenOrders(OrderStatus status, OrderType orderType, String keyword, int page, int size);
    BaseResponse<Page<DonMonResponse>> getBillingOrders(OrderType orderType, Boolean folioCharged, String keyword, int page, int size);
    BaseResponse<DonMonResponse> updateStatus(String id, OrderStatus targetStatus, String nguoiDungId);
    BaseResponse<DonMonResponse> chargeToRoom(String id, String nguoiDungId);
}
```

`huyDonCuaKhach()` và `voidDonMon()` trong bản TDS cũ **không tồn tại trong source**; giữ dưới dạng gap G10/G11, không mô tả là interface hiện có.

### 8.2. `DatBanService` — thay đổi nội dung

```java
BaseResponse<DatBanResponse> createReservation(DatBanRequest request, String nguoiDungId, boolean staffRequest);
BaseResponse<DatBanResponse> cancelReservation(String id, String nguoiDungId);
BaseResponse<Page<DatBanResponse>> getStaffReservations(LocalDate date, TableReservationStatus status, String keyword, Pageable pageable);
BaseResponse<Page<DatBanResponse>> getPendingReservations(int page, int size);
BaseResponse<DatBanResponse> updateReservationStatus(String id, TableReservationStatus targetStatus);
BaseResponse<DatBanResponse> confirmReservation(String id, String banAnId);
BaseResponse<DatBanResponse> changeTable(String id, String banAnId);
```

### 8.3. Repository — bổ sung

```java
// BanAnRepository — hiện có; đang dùng tại confirmReservation
@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT b FROM BanAn b WHERE b.id = :id")
Optional<BanAn> findByIdForUpdate(@Param("id") String id);

// DonMonRepository — hiện có: tổng hợp KOT theo phiên bàn
List<DonMon> findInvoiceOrdersByDatBanId(String datBanId);
```

Query `laySoDuTheoFolio()` trong bản cũ **không tồn tại**; hạn mức vẫn NOT DONE.

---

## 9. API Specification

### 9.1. Endpoints Table

| Method    | Path                                                        | Auth              | Roles                           | Idempotent?               | Trạng thái                                 |
| --------- | ----------------------------------------------------------- | ----------------- | ------------------------------- | ------------------------- | -------------------------------------------- |
| `GET`   | `/api/mon-an`, `/api/mon-an/nhom`, `/api/mon-an/{id}` | Public            | —                              | Yes                       | Hiện có                                    |
| `GET` | `/api/ban-an`, `/api/ban-an/kha-dung` | JWT hiện tại | authenticated | Yes | Hiện có; lệch public reservation flow |
| `GET/POST/PUT/DELETE` | `/api/ban-an/admin`, `/api/ban-an`, `/api/ban-an/{id}` | JWT | MANAGER, ADMIN | Tùy method | CRUD hiện có |
| `GET/POST/PUT/DELETE` | `/api/mon-an/admin/**` | JWT | MANAGER, ADMIN | Tùy method | CRUD nhóm/món hiện có |
| `POST`  | `/api/don-mon`                                            | JWT               | GUEST (CHECKED_IN) / FNB_STAFF+ | No                        | Hiện có                                    |
| `GET` | `/api/don-mon/billing` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Hiện có; phân trang đơn SERVED |
| `GET`   | `/api/don-mon/kitchen`, `/kitchen/stream`               | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Hiện có                                    |
| `PATCH` | `/api/don-mon/{id}/status`                                | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |
| `POST`  | `/api/don-mon/{id}/charge-to-room`                        | JWT               | FNB_STAFF, MANAGER, ADMIN       | Yes                       | Hiện có — ĐỔI nội dung                 |
| `PATCH` | `/api/don-mon/{id}/huy` | — | — | — | NOT DONE |
| `POST` | `/api/don-mon/{id}/void` | — | — | — | NOT DONE |
| `POST` | `/api/don-mon/{id}/thanh-toan` | — | — | — | NOT DONE |
| `POST` | `/api/dat-ban` | JWT hiện tại | authenticated; service phân staff/guest | No | Hiện có; anonymous bị chặn |
| `PATCH` | `/api/dat-ban/{id}/cancel`                                | JWT               | Chủ đơn / FNB_STAFF+         | Yes                       | Hiện có — ĐỔI                           |
| `GET` | `/api/dat-ban/staff`, `/api/dat-ban/staff/pending` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Hiện có; phân trang |
| `PATCH` | `/api/dat-ban/{id}/confirm` | JWT | FNB_STAFF, MANAGER, ADMIN | No | Hiện có; PENDING → CONFIRMED và gán bàn |
| `PATCH` | `/api/dat-ban/{id}/status`, `/{id}/table`               | JWT               | FNB_STAFF, MANAGER, ADMIN       | No                        | Hiện có                                    |
| `GET` | `/api/dat-ban/{datBanId}/invoice` | JWT | FNB_STAFF, MANAGER, ADMIN | Yes | Tổng hợp KOT theo phiên; chưa thanh toán |
| `POST` | `/api/dat-ban/staff/walk-in` | — | — | — | Không tồn tại; staff dùng `POST /api/dat-ban` chung |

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

> Source hiện chưa có `duKienPhucVuPhut`; đây là gap G2. KOT DINE_IN phải gửi cả `banAnId` và `datBanId`.

#### `POST /api/don-mon/{id}/charge-to-room`

**200:** `{ "code": 200, "data": { "orderCode": "…", "folioCharged": true } }`
**400 hiện có:** đơn không phải Room Service, chưa `SERVED`, không gắn booking/Folio `OPEN`, booking không `CHECKED_IN`, hoặc đã ghi nợ. Hạn mức chưa được kiểm tra.

#### `POST /api/dat-ban`

```json
{ "preferredZone": "Terrace", "reservationDate": "2026-10-15", "slotStart": "18:00",
  "partySize": 4, "contactName": "Khách Test", "contactPhone": "0900000001" }
```

**201 guest đã đăng nhập:** trả `PENDING`, `banAnId/tableNumber = null`, `preferredZone` giữ nguyên, `slotEnd = slotStart + 2 giờ`.
**201 staff:** request có `banAnId`, trả `CONFIRMED`.
**409:** không còn bàn phù hợp hoặc bàn đã bị chiếm; **400:** thời gian bắt đầu không lớn hơn hiện tại.

---

## 10. Bảng mã lỗi (Error Codes)

| Code        | HTTP | Message (VI)                                                                        | Trigger         | Hiện trạng           |
| ----------- | ---- | ----------------------------------------------------------------------------------- | --------------- | ---------------------- |
| `POS-001` | 400 | Room Service chỉ áp dụng cho booking đang lưu trú của tài khoản hiện tại | BR-BIZ-23 | **DONE**, message không dấu |
| `POS-002` | 400  | Danh sách món không được để trống                                          | BR-BIZ-28       | ✅                     |
| `POS-003` | 400  | Món ăn hiện không khả dụng                                                    | BR-BIZ-30       | ✅                     |
| `POS-004` | 422 | Không thể chuyển trạng thái từ {A} sang {B} | BR-BIZ-25 | **DONE**, message không dấu |
| `POS-005` | 409 | Bàn không khả dụng trong khung giờ này | BR-BIZ-26 | **DONE** ở validation; race DB chưa xác minh |
| `POS-006` | 400 | Thời gian bắt đầu phải lớn hơn thời gian hiện tại | BR12-1 | **DONE** |
| `POS-007` | 400  | Khách hiện không có lượt lưu trú đang check-in                             | BR-BIZ-27       | ✅                     |
| `POS-008` | 400  | Đơn đã được ghi nợ vào phòng trước đó                                 | Chống trùng   | ✅                     |
| `POS-009` | 400  | Không tìm thấy hóa đơn lưu trú đang mở                                    | Folio chưa mở | ✅                     |
| `POS-010` | 400 | Vượt hạn mức ghi nợ phòng | L8 | **NOT DONE** |
| `POS-011` | 403 | Bạn không có quyền hủy đặt bàn này | BR-LEGAL-06 | **PARTIAL** |
| `POS-012` | 409 | Phiên đặt bàn chưa sẵn sàng/bàn không thuộc phiên | Liên kết KOT–DatBan | **DONE** |
| `POS-013` | 422 | Phiên đặt bàn không còn hiệu lực | Hóa đơn phiên | **DONE** |

> Mã `POS-*` là mã tài liệu, chưa được trả trong payload. Message hiện trộn có dấu/không dấu: `DatBanServiceImpl` phần lớn có dấu nhưng còn một số chuỗi không dấu; `DonMonServiceImpl` phần lớn không dấu. Đây là gap tài liệu/UI, không được coi là đã chuẩn hóa.

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [x] Source M2 có gọi mở Folio khi check-in (`DatPhongServiceImpl.java:305`)
- [ ] Integration test chứng minh Folio thực sự được tạo; hiện exception bị bỏ qua
- [ ] BA/Security xác nhận anonymous UC12, DINE_IN charge-to-room và hạn mức 5.000.000 ₫
- [ ] Handler 409 cho race/unique constraint và test DB thật

### 11.3. Implementation Steps

#### Chặng M3-1 — UC12 chặn quá khứ và khóa bàn

Chặn quá khứ đã **DONE** tại `validateRequest`. Khóa bàn mới **PARTIAL**: confirm PENDING dùng `findByIdForUpdate`, staff create/change-table vẫn dùng `findById`. Không thay source trong đợt audit.

#### Chặng M3-2 — UC12 quyền hủy

Owner check đã có một phần. Anonymous flow chưa có mã tra cứu; `cancelReservation` không nhận cờ staff và endpoint chỉ dựa global authentication. Trạng thái **PARTIAL**.

#### Chặng M3-3 — UC14 mở rộng Charge to Room

Chưa triển khai mở rộng. Source chỉ chấp nhận `ROOM_SERVICE`, yêu cầu cờ đã chọn từ lúc đặt, không kiểm hạn mức và dùng `LocalDate.now()`.

#### Chặng M3-4 — UC13 khách hủy, Admin void; UC11 thời gian dự kiến; sửa thông báo có dấu

**NOT DONE:** không có method/endpoint tương ứng; `DonMonResponse` chưa có thời gian dự kiến; message còn trộn có/không dấu.

#### Chặng M3-5 — Thanh toán trực tiếp F&B (G18)

**NOT DONE:** schema hỗ trợ `FNB_DIRECT`/`don_mon_id`, nhưng backend không có API/service. Màn F&B chỉ hiển thị chi tiết và cảnh báo không giả lập thanh toán.

### 11.4. Deployment Checklist

- [ ] Luồng BF-03 chạy hết trên DB runtime: check-in → Folio OPEN → gọi món → phục vụ → dòng FNB → invoice/check-out
- [ ] Màn hình bếp nhận KOT dưới 3 giây trên mạng LAN demo
- [x] Unit test Module 3: 17/17 PASS ngày 2026-10-13
- [x] ESLint riêng file Module 3: PASS; [ ] full lint/build toàn frontend (đang lỗi ngoài M3)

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

Tổng 43 TC trong TDD đồng bộ: `PASS 15`, `FAIL 0`, `NOT RUN 0`, `NOT WRITTEN 27`, `BLOCKED 1`. PASS chỉ gán cho method test đã chạy trong Maven; xem TDD §4–§5.

---

## 14. Phương pháp Xác minh

**Bằng chứng chạy ngày 2026-10-13 trên worktree trước khi sửa tài liệu:**

- `05_Development/backend/.\mvnw.cmd test`: **PASS**, 17 test invocation, 0 failure/error/skip (`DatBanServiceImplTest` 6, `DonMonServiceImplTest` 8, `HoaDonPhienBanServiceImplTest` 3).
- `npx eslint` riêng toàn bộ file frontend Module 3: **PASS**.
- `npm run lint`: **FAIL** — 7 error + 1 warning ở room/room-type/tour/Folio ngoài Module 3; không có file M3 trong danh sách lỗi.
- `npm run build`: **FAIL** trước Vite do TypeScript ở `CheckInDrawer.tsx` và năm file `components/admin/accommodation-booking/WalkIn*`; không có file M3 trong danh sách lỗi.
- `git diff --check` trước sửa: **PASS**. Smoke API/UI/SSE/MySQL runtime: **NOT RUN**.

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

# Đặt bàn quá khứ → 400 (source hiện yêu cầu JWT)
curl -i -X POST http://localhost:8080/api/dat-ban -H "Authorization: Bearer <token>" \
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
| `PATCH /api/don-mon/{id}/huy` | — | — | — | — | — | — | — *(không tồn tại)* |
| `/api/don-mon/kitchen/**`, `/{id}/status`, `/charge-to-room` | ❌        | ❌                | ❌           | ✅        | ❌         | ✅      | ✅    |
| `POST /api/don-mon/{id}/void` | — | — | — | — | — | — | — *(không tồn tại)* |
| `POST /api/dat-ban` | ❌ hiện tại | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `PATCH /api/dat-ban/{id}/cancel` | ❌ | ✅ Own | ✅ authenticated nhưng service không xét role | ✅ | ✅ authenticated nhưng service không xét role | ✅ | ✅ |
| `/api/dat-ban/staff/**`, `/{id}/status`, `/{id}/table`       | ❌        | ❌                | ❌           | ✅        | ❌         | ✅      | ✅    |
| `GET /api/dat-ban/{id}/invoice` | ❌ | ❌ | ❌ | ✅ | ❌ | ✅ | ✅ |
| CRUD `/api/ban-an`, `/api/mon-an/admin/**` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| #  | Constraint                                                                                                                                             | Source              | Last Verified |
| -- | ------------------------------------------------------------------------------------------------------------------------------------------------------ | ------------------- | ------------- |
| C1 | Trạng thái KOT dùng`OrderStatus` (`PENDING`, `PREPARING`, `SERVED`, `CANCELLED`). Không thêm `COOKING`, `DELIVERED`, `BILLED`     | L1, L2              | 2026-09-30    |
| C2 | Ghi Folio bằng`giaoDichSoKhachRepository.insertFolioTransaction(...)`. Sửa sai bằng dòng đối ứng. KHÔNG UPDATE/DELETE `giao_dich_so_khach` | Trigger append-only | 2026-09-30    |
| C3 | Hiện tại ghi nợ chỉ cho `ROOM_SERVICE`: booking `CHECKED_IN`, Folio `OPEN`, cờ `chargeToRoom=true`, chưa có dòng FOOD_ORDER; **chưa kiểm hạn mức** | Code audit | 2026-10-13 |
| C4 | Confirm PENDING khóa `ban_an`; staff create/change-table chưa khóa. Mọi create chặn thời điểm không lớn hơn hiện tại | ADR-008 audit | 2026-10-13 |
| C5 | Giữ mẫu`ResponseEntity.status(response.getCode()).body(response)` đang dùng trong M3                                                             | ADR-003 đề xuất  | 2026-09-30    |
| C6 | Mục tiêu message tiếng Việt có dấu; source hiện còn chuỗi không dấu, không được mô tả là hoàn tất | Screen_Flow §5.4 | 2026-10-13 |
| C7 | KOT DINE_IN phải có `datBanId` và `banAnId`, phiên `SEATED`, đúng bàn và trong khung giờ; hóa đơn phiên tổng hợp từ giá snapshot | Code audit | 2026-10-13 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M3 POS]
Theo EIS-G2-POS-IMP-001, ADR-001, ADR-008:

1. OrderStatus: PENDING -> PREPARING -> SERVED; PENDING -> CANCELLED. Dùng ALLOWED_TRANSITIONS hiện có.
2. Folio append-only: insertFolioTransaction(soKhachId, "FNB", "DEBIT", amount, desc, "FOOD_ORDER", donMonId, businessDate, actorId).
3. chargeToRoom hiện chỉ hỗ trợ ROOM_SERVICE: CHECKED_IN + Folio OPEN + chargeToRoom=true + chưa ghi. Hạn mức/DINE_IN là gap, không được tự coi là đã có.
4. createReservation: guest -> PENDING không gán bàn; staff -> CONFIRMED. Confirm PENDING khóa ban_an; staff create/change-table còn gap concurrency.
5. Trả BaseResponse với code đúng và Controller dùng ResponseEntity.status(code).
6. DINE_IN phải gắn datBanId + banAnId của phiên SEATED; invoice đọc bằng datBanId và giá snapshot.

[CONTEXT BLOCK]
- Bounded Context: F&B, Kitchen Display, Folio Posting
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16

[TASK BLOCK]
Implement {Chặng M3-x}. Tests phải cover TC tương ứng trong EIS-G2-POS-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [ ] Traceable · [x] Không generic · [x] ≥ 3 constraint · [x] Tham chiếu §8, §16

### 17.4. Anti-Pattern Detection

| AP-ID     | Dấu hiệu                                                      | Hành động                                  |
| --------- | --------------------------------------------------------------- | --------------------------------------------- |
| AP-AI-001 | Dùng`giaoDichSoKhachRepository.save(...)` rồi sửa bản ghi | Reject — entity`@Immutable`, trigger chặn |
| AP-AI-003 | Tự chia khung giờ 30 phút cho đặt bàn                     | Reject — trái ADR-008                       |
| AP-AI-005 | Gọi`OrderStatus.COOKING`                                     | Reject — không tồn tại                    |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
