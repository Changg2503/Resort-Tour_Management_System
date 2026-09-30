# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0
# Đặc tả Kỹ thuật — Module 5: Hóa đơn tổng hợp, Thanh toán, Dashboard & Night Audit

| Field | Value |
|-------|-------|
| **Document ID** | `EIS-G2-BILL-IMP-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Draft` |
| **Document Owner** | `[Thành viên phụ trách Module 5]` |
| **Author** | `[Tên] — Backend Developer` |
| **Reviewed by** | `[Tech Lead]` |
| **DPO Sign-off** | `[ ] Pending` *(UC24 xuất danh sách tạm trú có số CCCD đầy đủ gửi Công an)* |
| **Approved by** | `[Giảng viên hướng dẫn]` |
| **Last Review** | `2026-09-30` |
| **Based on EDS** | `v2.0` — [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md) |
| **Tuân thủ** | [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md), [EIS-G2-CORE-IMP-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-BILL-TDD-001](EIS-G2-BILL-TDD-001_TestSpec_Billing-Dashboard.md) |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên — Backend] | Tạo tài liệu, đối chiếu UC20–UC24 với code hiện tại |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh-cho-người-không-chuyên-code) · 1. [Tổng quan](#1-tổng-quan-module) · 2. [Truy vết](#2-ma-trận-truy-vết-traceability-matrix) · 3. [ADR](#3-architecture-decision-records-adr) · 4. [NFR](#4-non-functional-requirements--sla) · 5. [Static](#5-static-modeling-mô-hình-tĩnh) · 6. [Dynamic](#6-dynamic-modeling-mô-hình-động) · 7. [Events](#7-domain-event-catalog) · 8. [Interface](#8-interface-specification-đặc-tả-giao-diện) · 9. [API](#9-api-specification) · 10. [Mã lỗi](#10-bảng-mã-lỗi-error-codes) · 11. [Triển khai](#11-quy-trình-triển-khai-step-by-step) · 12. [Rollback](#12-rollback--incident-runbook) · 13. [Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết) · 14. [Xác minh](#14-phương-pháp-xác-minh) · 15. [Mẫu API](#15-mẫu-thử-thực-tế-api-verification-samples) · 16. [Phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix) · 17. [AI Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> Module 5 là **phòng kế toán**: gom mọi khoản khách đã dùng (phòng, ăn uống, tour) thành một hóa đơn khi trả phòng, thu tiền, đóng sổ cuối ngày, xem tỷ lệ lấp đầy, doanh thu, và xuất báo cáo Excel/PDF, danh sách tạm trú gửi Công an.

**Tình trạng:** Module này **chưa có code Java xử lý nghiệp vụ**. Tuy vậy cơ sở dữ liệu đã chuẩn bị rất tốt:

| Đã có trong DB | Tác dụng |
|---|---|
| Bảng `so_khach`, `giao_dich_so_khach` (chỉ được thêm, không sửa, không xóa) | Sổ ghi nợ của khách |
| View `v_so_du_folio` | Số dư nợ của từng khách |
| Bảng `hoa_don`, `chi_tiet_hoa_don`, `thanh_toan` | Hóa đơn và thanh toán |
| Stored procedure `sp_night_audit` | Đóng sổ cuối ngày, tự tính tiền phòng, tỷ lệ lấp đầy, doanh thu |
| View `v_doanh_thu_theo_nguon` | Doanh thu tách theo chuẩn USALI (Phòng / Ăn uống / Tour) |

Việc cần làm là viết lớp Java gọi đúng các thành phần trên, cộng với phần xuất file.

> ⚠️ **Phụ thuộc:** Module 5 chỉ chạy được khi Module 2 đã mở Folio và ghi tiền cọc vào Folio lúc check-in (EIS-G2-ROOM-IMP-001, Chặng M2-5).

---

## 1. Tổng quan Module

| Field | Value |
|-------|-------|
| **Module Name** | `M5 — Consolidated Billing & Dashboards` |
| **Bounded Context** | `Folio & Invoicing`, `Payments`, `Night Audit`, `Reporting` |
| **Data Classification** | `Financial` + `Sensitive-PII` (báo cáo tạm trú) |
| **Compliance Scope** | Luật Kế toán 2015 (lưu 5 năm, không sửa chứng từ) · NĐ 15/2022/NĐ-CP (VAT 8%) · Luật Cư trú 2020 (báo cáo tạm trú) · USALI |
| **Upstream Dependencies** | M2 (Folio, cọc, check-out), M3 (dòng FNB), M4 (dòng TOUR), CORE (`EncryptionService` cho UC24) |
| **Downstream Consumers** | Ban quản lý (dashboard, báo cáo), Cơ quan Công an (danh sách tạm trú) |

### 1.1. Use Case trong phạm vi

| UC | Tên | Actor | Priority |
|---|---|---|---|
| UC20 | Tạo hóa đơn tổng hợp | Receptionist (gọi từ UC09 check-out) | 🔴 |
| UC21 | Xử lý thanh toán hóa đơn | Receptionist, Payment Gateway, Email | 🔴 |
| UC22 | Dashboard tỷ lệ lấp đầy | Admin, Manager | 🟡 |
| UC23 | Doanh thu USALI & Night Audit | Admin, Manager | 🟡 |
| UC24 | Xuất báo cáo tài chính & tạm trú | Admin, Manager | 🟡 |

### 1.2. Thành phần hiện có

| Tầng | Thành phần | Trạng thái |
|---|---|---|
| Entity | `SoKhach`, `GiaoDichSoKhach` (`@Immutable`), `HoaDon`, `ChiTietHoaDon`, `ThanhToan`, `NgayLamViec` | ✅ Có, ánh xạ đúng schema |
| Enum | `InvoiceStatus` (DRAFT, ISSUED, PAID, VOID), `TransactionType`, `Direction`, `SourceRefType`, `PaymentScope`, `PaymentMethod`, `PaymentStatus`, `LineGroup`, `OpenClosedStatus` | ✅ |
| Repository | `SoKhachRepository`, `GiaoDichSoKhachRepository` | ✅ Có. ❌ Chưa có `HoaDonRepository`, `ThanhToanRepository`, `NgayLamViecRepository` |
| Service, Controller | — | ❌ Chưa có |
| DB | `sp_night_audit`, `v_so_du_folio`, `v_doanh_thu_theo_nguon`, trigger append-only Folio | ✅ |
| Frontend | `admin/Dashboard.tsx` tự tính số liệu từ danh sách phòng; `admin/RestaurantBillingPage.tsx` | 🟡 Không có API báo cáo thật |
| Thư viện xuất file | — | ❌ `pom.xml` chưa có thư viện Excel, PDF |

---

## 2. Ma trận Truy vết (Traceability Matrix)

### 2.1. UC20 — Hóa đơn tổng hợp

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-BIZ-39** | Gộp 100% khoản trong Folio | `HoaDonServiceImpl.lapHoaDonTongHop()` cộng theo `source_ref_type` | ❌ | G1 | TC-UC20-01 |
| BR-BIZ-39 | Đêm phòng chưa được Night Audit ghi phải được bổ sung | `lapHoaDonTongHop()` ghi dòng `ROOM` còn thiếu | ❌ | G2 | TC-UC20-07 |
| BR-BIZ-40 | VAT 8% trên tổng trước thuế; phí phục vụ 5% | `hoa_don.vat_rate`, `service_charge_rate` | ❌ | G1 | TC-UC20-02 |
| BR-BIZ-41 | Tự trừ tiền cọc | Dòng `PAYMENT` `CREDIT` ghi lúc check-in (M2) | ❌ | G3 | TC-UC20-03 |
| BR-DATA-02 | DECIMAL(15,2) | Entity `BigDecimal`, làm tròn `HALF_UP` | ✅ kiểu cột | — | TC-UC20-04 |
| BR-DATA-06 | Mọi dòng có chứng từ và booking hợp lệ | FK + `source_ref_id` | ✅ DB | — | TC-UC20-05 |
| UC20 Precondition | Booking `CHECKED_IN`, Folio `OPEN` | `lapHoaDonTongHop()` | ❌ | G1 | TC-UC20-06 |
| BR-BIZ-44 | Hóa đơn phân loại theo nguồn USALI | `chi_tiet_hoa_don.line_group` ROOM/FNB/TOUR | ❌ | G1 | TC-UC20-01 |

### 2.2. UC21 — Thanh toán

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-BIZ-42** | Hóa đơn `PAID` bất biến; điều chỉnh bằng Credit Note, chỉ Admin | Không có API sửa + trigger DB *(MỚI)* | ❌ | G4 | TC-UC21-01 |
| BR-BIZ-43 | Tiền mặt, thẻ, chuyển khoản; **không trả một phần** | `ThanhToanServiceImpl.thanhToanHoaDon()` | ❌ | G5 | TC-UC21-02, TC-UC21-08 |
| BR-DATA-02 | DECIMAL | `thanh_toan.amount` | ✅ | — | TC-UC21-03 |
| BR-DATA-03 | Ghi `paid_at` | `ThanhToan.paidAt`, `HoaDon.paidAt` | ❌ | G5 | TC-UC21-04 |
| BR-TECH-02 | Idempotency | `thanh_toan.payment_code` UNIQUE | ❌ | G5 | TC-UC21-05 |
| BR-TECH-03 | Webhook có chữ ký | Dùng chung `SePayWebhookController` (M2 ADR-007) | ❌ | — | TC-UC21-06 |
| BR-TECH-05 | Timeout 30 giây | Như M2 TC-UC07-11 | ⏸ | — | TC-UC21-07 |
| UC21 bước 7 | Thanh toán xong thì check-out | Gọi `DatPhongService.checkOutLuuTru()` trong cùng transaction | ❌ | G6 | TC-UC21-09 |
| UC21 bước 4 | Tiền mặt: tính tiền thừa | `ThanhToanResponse.tienThua` | ❌ | G5 | TC-UC21-10 |
| UC21 bước 6 | Gửi hóa đơn điện tử | `nhat_ky_thong_bao` `INVOICE` | ❌ | G7 | TC-UC21-11 |

### 2.3. UC22, UC23 — Dashboard & Night Audit

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| BR-BIZ-45 | Occupancy = phòng có khách / phòng hoạt động × 100, trừ phòng bảo trì | `BaoCaoService.congSuat()` đọc `ngay_lam_viec` + tính hôm nay | ❌ FE tự tính từ danh sách phòng | G8 | TC-UC22-01 |
| BR-BIZ-46 | Night Audit: tổng kết, sang ngày, tự ghi tiền phòng | `NightAuditService.dongNgay()` → `CALL sp_night_audit` | ❌ Procedure có, Java chưa gọi | G9 | TC-UC22-02 |
| — | Không đóng ngày hai lần | `sp_night_audit` SIGNAL khi `CLOSED` | ✅ DB | — | TC-UC22-03 |
| BR-BIZ-44 | Doanh thu USALI tách 3 nguồn | `BaoCaoService.doanhThu()` đọc `v_doanh_thu_theo_nguon` | ❌ | G10 | TC-UC23-01 |
| BR-BIZ-46 | Dashboard lấy số liệu đã chốt sau Night Audit | Đọc `ngay_lam_viec` status `CLOSED` | ❌ | G10 | TC-UC23-02 |
| BR-BIZ-44 | Doanh thu thanh toán trực tiếp (không qua Folio) phải được tính | Cộng `thanh_toan` `FNB_DIRECT`, `TOUR_DIRECT` (L8) | ❌ View hiện chỉ đọc Folio | G11 | TC-UC23-03 |
| UC23 bước 5 | ADR, RevPAR | ADR = doanh thu phòng / phòng bán; RevPAR = doanh thu phòng / phòng hoạt động | ❌ | G10 | TC-UC23-04 |

### 2.4. UC24 — Xuất báo cáo

| Requirement ID | Mô tả | Thành phần Code (đích) | Hiện trạng | Gap | TC |
|---|---|---|---|---|---|
| **BR-LEGAL-12** | Xuất danh sách tạm trú hằng ngày gửi Công an | `BaoCaoTamTruService.xuat(ngay)` giải mã CCCD, đánh dấu `exported_at` | ❌ | G12 | TC-UC24-01, TC-UC24-04 |
| BR-BIZ-47 | Excel ≥ 5 sheet: Summary, Rooms Revenue, F&B Revenue, Tour Revenue, Invoice List | `XuatExcelService` *(MỚI)* | ❌ Chưa có thư viện | G13 | TC-UC24-02 |
| BR-BIZ-48 | PDF có logo, tên Manager ký duyệt, thời điểm xuất | `XuatPdfService` *(MỚI)* | ❌ | G13 | TC-UC24-03 |
| BR-LEGAL-05 | Audit khi giải mã CCCD để xuất | `AuditLogService` | ❌ | G12 | TC-UC24-04 |

### 2.5. Logic Issues

| # | Nguồn A | Nguồn B | Quyết định |
|---|---|---|---|
| L1 | UC20: `Invoice.status = UNPAID` | Enum `InvoiceStatus`: `DRAFT`, `ISSUED`, `PAID`, `VOID` | `ISSUED` = chưa thanh toán. `DRAFT` chỉ dùng nội bộ trong lúc tính |
| L2 | UC20: `taxes = room_charge × VAT%` (chỉ tiền phòng) | BR-BIZ-40: VAT trên **tổng doanh thu** trước thuế | Theo BR-BIZ-40 |
| L3 | Business_Rules không nêu phí phục vụ | Schema `service_charge_rate` mặc định 5.00; RTM TC-UC20-02: "phí phục vụ 5%" | Áp dụng 5%, đọc từ cột của hóa đơn. Thứ tự: phí phục vụ tính trên tổng trước thuế; VAT tính trên (tổng + phí phục vụ). **BA xác nhận thứ tự** |
| L4 | RTM: VAT "8% hoặc 10%" | BR-BIZ-40 mặc định 8%; schema mặc định 8.00 | 8%, cấu hình được |
| L5 | UC23 bước 3: `Invoice.status = CLOSED / PAID` | Enum không có `CLOSED` | Chỉ `PAID` |
| L6 | UC23 bước 5: chốt ca 23:59 | Stored procedure nhận ngày bất kỳ | Có cả hai: nút "Night Audit" cho Admin và job `@Scheduled` 23:59 gọi cùng method |
| L7 | UC22/23/24 actor: "Night Auditor", "Kế toán", "Giám đốc" | Bảng `vai_tro` không có các vai trò này | Ánh xạ sang `MANAGER`, `ADMIN` |
| L8 | `v_doanh_thu_theo_nguon` chỉ đọc Folio | Khách vãng lai ăn uống, đặt tour trả tiền trực tiếp không qua Folio | Doanh thu = Folio (ROOM/FNB/TOUR) + `thanh_toan` `FNB_DIRECT`, `TOUR_DIRECT` `SUCCEEDED` theo ngày `paid_at` |
| L9 | UC21 bước 7 "mở khóa check-out" | BR-BIZ-19 ở M2 chặn check-out khi nợ | Thanh toán đủ → số dư Folio = 0 → gọi `checkOutLuuTru()` trong cùng transaction |
| L10 | BR-BIZ-42: Credit Note | Schema không có bảng Credit Note | Giai đoạn 1: hóa đơn `PAID` không sửa được (trigger). Điều chỉnh: Admin tạo `VOID` hóa đơn + dòng `ADJUSTMENT` Folio + hóa đơn mới, có audit. Bảng Credit Note riêng để sau (P2) |

---

## 3. Architecture Decision Records (ADR)

### ADR-010 — Tính hóa đơn từ Folio, không từ các bảng nghiệp vụ

| Field | Value |
|-------|-------|
| **Status** | `Proposed` |
| **Date** | `2026-09-30` |

#### Bối cảnh
Có hai cách lấy số liệu hóa đơn: (A) đọc thẳng `dat_phong`, `don_mon`, `dat_tour`; (B) đọc `giao_dich_so_khach`.

#### Quyết định
Chọn **B**. Folio là nguồn sự thật duy nhất, đã có dòng đối ứng khi hủy tour, khi void món. Đọc bảng nghiệp vụ dễ tính trùng hoặc sót khoản đã hoàn. Hóa đơn = nhóm các dòng Folio theo `source_ref_type`:

| `source_ref_type` | `line_group` hóa đơn | Cột tổng |
|---|---|---|
| `ROOM_NIGHT` | `ROOM` | `room_subtotal` |
| `FOOD_ORDER` | `FNB` | `fnb_subtotal` |
| `TOUR_BOOKING` | `TOUR` | `tour_subtotal` |
| `PAYMENT` (loại `PAYMENT` `CREDIT`) | — | `deposit_applied` |
| `MANUAL` | `OTHER` | Cộng vào tổng trước thuế |

Khi phát hành, ghi thêm 2 dòng Folio `SERVICE_CHARGE` và `VAT` (`DEBIT`, `source_ref_type = MANUAL`, `source_ref_id = hoa_don.id`). Nhờ vậy `v_so_du_folio.balance` đúng bằng số khách phải trả.

### ADR-011 — Thư viện xuất Excel và PDF

| Phương án | Ưu | Nhược |
|---|---|---|
| Apache POI (`poi-ooxml`) cho Excel | Chuẩn thực tế trong Java, hỗ trợ nhiều sheet | Thư viện nặng |
| OpenPDF (`com.github.librepdf:openpdf`) cho PDF | Giấy phép LGPL/MPL, API đơn giản, chèn ảnh logo được | Ít tính năng layout nâng cao |
| Xuất CSV thay Excel | Không cần thư viện | Không đáp ứng yêu cầu "nhiều sheet" của BR-BIZ-47 |

**Quyết định:** Apache POI + OpenPDF. Phiên bản chọn khi thêm vào `pom.xml`, ghi lại trong CHANGELOG.

### ADR-012 — Hóa đơn đã thanh toán bất biến ở tầng DB

Thêm trigger chặn UPDATE trên `hoa_don` khi `OLD.status = 'PAID'`, trừ khi chuyển sang `VOID` bởi quy trình điều chỉnh (L10). Giống cơ chế `trg_gdsk_no_update` đã có.

---

## 4. Non-Functional Requirements & SLA

| Category | Requirement | Target | Measurement | Basis |
|---|---|---|---|---|
| Accuracy | Tổng hóa đơn = tổng dòng Folio + phí + VAT − cọc | Sai số 0 đồng | TC-UC20-01, 02, 03 | BR-BIZ-39..41 |
| Integrity | Hóa đơn `PAID` không đổi | 100% | Trigger + TC-UC21-01 | BR-BIZ-42 |
| Idempotency | Thanh toán lặp lại | 0 giao dịch trùng | TC-UC21-05 | BR-TECH-02 |
| Latency | Night Audit 50 phòng | `< 5 giây` | Đo thời gian gọi procedure | BR-BIZ-46 |
| Latency | Xuất Excel 1 tháng | `< 10 giây` | Đo | UC24 |
| Retention | Hóa đơn, thanh toán, Folio | ≥ 5 năm, không xóa | Không có API xóa; FK `RESTRICT` | Luật Kế toán, BR-LEGAL-08 |

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram

```plantuml
@startuml M5_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA
class SoKhach <<Entity>> { folioNumber, status: OpenClosedStatus, openedAt, closedAt }
class GiaoDichSoKhach <<Entity, @Immutable>> { transactionType, direction, amount, signedAmount, sourceRefType, sourceRefId, businessDate }
class HoaDon <<Entity>> { invoiceNumber, roomSubtotal, fnbSubtotal, tourSubtotal, serviceChargeRate, serviceCharge, vatRate, vatAmount, depositApplied, totalAmount, status: InvoiceStatus, issuedAt, paidAt }
class ChiTietHoaDon <<Entity>> { lineGroup: LineGroup, description, quantity, unitPrice, lineTotal }
class ThanhToan <<Entity>> { paymentCode, paymentScope, method, amount, status, paidAt }
class NgayLamViec <<Entity>> { businessDate, status, roomsAvailable, roomsSold, occupancyRate, roomRevenue, fnbRevenue, tourRevenue }

interface HoaDonService <<MỚI>>
interface ThanhToanService <<MỚI>>
interface NightAuditService <<MỚI>>
interface BaoCaoService <<MỚI>>
interface BaoCaoTamTruService <<MỚI>>

SoKhach "1" *-- "*" GiaoDichSoKhach
SoKhach "1" -- "*" HoaDon
HoaDon "1" *-- "*" ChiTietHoaDon
HoaDon "1" -- "*" ThanhToan
HoaDonService ..> GiaoDichSoKhach : đọc + ghi SERVICE_CHARGE/VAT
ThanhToanService ..> HoaDon
ThanhToanService ..> DatPhongService : checkOutLuuTru (M2)
NightAuditService ..> NgayLamViec : CALL sp_night_audit
BaoCaoTamTruService ..> EncryptionService
BaoCaoTamTruService ..> AuditLogService
@enduml
```

### 5.2. Data Structure

Bảng hiện có: `ngay_lam_viec` (615), `so_khach` (634), `giao_dich_so_khach` (654), `hoa_don` (688), `chi_tiet_hoa_don` (713), `thanh_toan` (731); view `v_so_du_folio` (820), `v_doanh_thu_theo_nguon` (849); procedure `sp_night_audit` (1010).

**Thay đổi MỚI (ADR-012):**

```sql
-- [BR-BIZ-42] Hóa đơn đã thanh toán không được sửa, chỉ được chuyển VOID theo quy trình điều chỉnh
DELIMITER $$
CREATE TRIGGER trg_hd_paid_immutable
    BEFORE UPDATE ON hoa_don
    FOR EACH ROW
BEGIN
    IF OLD.status = 'PAID' AND NOT (NEW.status = 'VOID'
        AND NEW.total_amount = OLD.total_amount
        AND NEW.invoice_number = OLD.invoice_number) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Hoa don da thanh toan khong duoc sua.';
    END IF;
END$$
CREATE TRIGGER trg_hd_no_delete
    BEFORE DELETE ON hoa_don
    FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Khong duoc xoa hoa don.';
END$$
DELIMITER ;
```

**Sửa view doanh thu theo L8:**

> ⚠️ **Phát hiện khi thiết kế TC-UC23-01:** view gốc lọc theo `transaction_type IN ('ROOM','FNB','TOUR')`. Khi hủy tour đã ghi nợ, `TourServiceImpl.cancelBooking()` ghi dòng `transaction_type = 'REFUND'`, `source_ref_type = 'TOUR_BOOKING'`. Dòng này **không** bị trừ khỏi doanh thu tour, làm doanh thu bị thổi phồng. View mới phân loại theo `source_ref_type`.

```sql
-- [BR-BIZ-44] Phân loại theo nguồn chứng từ (gồm cả dòng hoàn/đối ứng) và cộng doanh thu thanh toán trực tiếp
CREATE OR REPLACE VIEW v_doanh_thu_theo_nguon AS
SELECT business_date, revenue_center, SUM(revenue) AS revenue FROM (
    SELECT g.business_date,
           CASE g.source_ref_type WHEN 'ROOM_NIGHT' THEN 'Rooms' WHEN 'FOOD_ORDER' THEN 'Food & Beverage'
                                  WHEN 'TOUR_BOOKING' THEN 'Minor Operated Departments' END AS revenue_center,
           g.signed_amount AS revenue
    FROM giao_dich_so_khach g WHERE g.source_ref_type IN ('ROOM_NIGHT','FOOD_ORDER','TOUR_BOOKING')
    UNION ALL
    SELECT DATE(t.paid_at),
           CASE t.payment_scope WHEN 'FNB_DIRECT' THEN 'Food & Beverage'
                                WHEN 'TOUR_DIRECT' THEN 'Minor Operated Departments' END,
           t.amount
    FROM thanh_toan t WHERE t.payment_scope IN ('FNB_DIRECT','TOUR_DIRECT') AND t.status = 'SUCCEEDED'
) x GROUP BY business_date, revenue_center;
```

> ⚠️ `sp_night_audit` cũng tính `room_revenue`, `fnb_revenue`, `tour_revenue` theo `transaction_type` và chỉ từ Folio. Phải sửa procedure cùng lúc (phân loại theo `source_ref_type`, cộng `FNB_DIRECT`, `TOUR_DIRECT`) để Dashboard và báo cáo khớp nhau.

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence — UC09 → UC20 → UC21 (Check-out đầy đủ, đích)

```plantuml
@startuml M5_Checkout
actor "Lễ tân" as R
participant HoaDonServiceImpl as H
participant ThanhToanServiceImpl as T
participant DatPhongServiceImpl as D
database MySQL as DB

R -> H : lapHoaDonTongHop(datPhongId)
H -> DB : booking CHECKED_IN? Folio OPEN?
H -> DB : bổ sung dòng ROOM cho các đêm chưa ghi (G2)
H -> DB : SUM signed_amount GROUP BY source_ref_type
H -> H : subtotal = room + fnb + tour + other\nservice = subtotal × 5%\nvat = (subtotal + service) × 8%\ndeposit = SUM(PAYMENT CREDIT)\ntotal = subtotal + service + vat − deposit
H -> DB : INSERT hoa_don (ISSUED) + chi_tiet_hoa_don
H -> DB : INSERT Folio SERVICE_CHARGE, VAT (DEBIT)
H --> R : hóa đơn, số phải trả = v_so_du_folio.balance
R -> T : thanhToanHoaDon(hoaDonId, CASH, soTienKhachDua, idempotencyKey)
T -> T : số tiền ≥ total? (BR-BIZ-43 không trả một phần)
T -> DB : INSERT thanh_toan (FINAL_INVOICE, SUCCEEDED, paid_at)
T -> DB : INSERT Folio PAYMENT CREDIT = total
T -> DB : hoa_don PAID, paid_at
T -> D : checkOutLuuTru(datPhongId)  (balance = 0 → qua chốt chặn BR-BIZ-19)
T -> DB : queue email INVOICE
T --> R : 200, tiền thừa
@enduml
```

### 6.2. Sequence — UC23 Night Audit

```plantuml
@startuml M5_NightAudit
actor "Admin" as A
participant NightAuditServiceImpl as N
database MySQL as DB
A -> N : dongNgay(businessDate, adminId)
N -> DB : ngày đang OPEN?
N -> DB : CALL sp_night_audit(businessDate, adminId)
note right : Procedure không tự START TRANSACTION,\nnên gọi được trong @Transactional của Spring
alt SQLSTATE 45000 (đã đóng)
  N --> A : 409 "Ngày làm việc đã được đóng trước đó"
else OK
  N -> DB : SELECT * FROM ngay_lam_viec WHERE business_date = ?
  N --> A : occupancy, room/fnb/tour revenue, ADR, RevPAR
end
@enduml
```

### 6.3. State Machine

**Hóa đơn (`hoa_don.status`):**

```plantuml
@startuml InvoiceStatus
[*] --> DRAFT : đang tính (nội bộ, cùng transaction)
DRAFT --> ISSUED : phát hành, ghi SERVICE_CHARGE + VAT vào Folio
ISSUED --> PAID : thanh toán đủ
ISSUED --> VOID : phát sinh thêm khoản trước khi trả → hủy, lập lại
PAID --> VOID : chỉ ADMIN, quy trình điều chỉnh (L10)
@enduml
```

**Ngày làm việc (`ngay_lam_viec.status`):** `OPEN → CLOSED` (một chiều; procedure tự mở ngày kế tiếp).

> **⚠️ Invariant:**
> - Mỗi Folio có tối đa **một** hóa đơn `ISSUED` tại một thời điểm.
> - Hóa đơn `PAID` ⇒ `v_so_du_folio.balance = 0` của Folio đó.
> - Không có dòng `ROOM_NIGHT` trùng `(source_ref_id, business_date)` — procedure đã dùng `NOT EXISTS`, Java khi bổ sung đêm thiếu cũng phải kiểm tra như vậy.

---

## 7. Domain Event Catalog

| Event Name | Trigger | Publisher | Subscriber | Cơ chế |
|---|---|---|---|---|
| `InvoiceIssued` | Phát hành hóa đơn | `HoaDonServiceImpl` | Màn hình Checkout | Response |
| `InvoicePaid` | Thanh toán đủ | `ThanhToanServiceImpl` | M2 check-out; Email `INVOICE`; M4 mời đánh giá phòng | Gọi đồng bộ + `nhat_ky_thong_bao` |
| `BusinessDayClosed` | Night Audit | `NightAuditServiceImpl` | Dashboard; M3/M4 dùng ngày làm việc mới | `ngay_lam_viec` |
| `ResidenceReportExported` | Xuất tạm trú | `BaoCaoTamTruServiceImpl` | Audit log | `nhat_ky_kiem_toan` |

---

## 8. Interface Specification (Đặc tả Giao diện)

> Toàn bộ là **MỚI**.

```java
// service/HoaDonService.java  @version 1.0
/** @trace UC20 | BR-BIZ-39, BR-BIZ-40, BR-BIZ-41, BR-BIZ-44 | TC-UC20-01..07 */
public interface HoaDonService {
    /** @throws CommonException 409 nếu booking không CHECKED_IN hoặc Folio không OPEN
     *  @throws CommonException 409 nếu Folio đã có hóa đơn ISSUED (trả về hóa đơn đó thay vì tạo mới) */
    HoaDonResponse lapHoaDonTongHop(String datPhongId, String receptionistUsername);
    HoaDonResponse layHoaDon(String hoaDonId);
    /** Chỉ ADMIN. @trace BR-BIZ-42, L10 */
    HoaDonResponse huyHoaDon(String hoaDonId, String lyDo, String adminUsername);
}

// service/ThanhToanService.java  @version 1.0
/** @trace UC21 | BR-BIZ-42, BR-BIZ-43, BR-DATA-03, BR-TECH-02 | TC-UC21-01..11 */
public interface ThanhToanService {
    ThanhToanResponse thanhToanHoaDon(String hoaDonId, ThanhToanHoaDonRequest request,
                                      String idempotencyKey, String receptionistUsername);
}

// service/NightAuditService.java  @version 1.0
/** @trace UC22, UC23 | BR-BIZ-45, BR-BIZ-46 | TC-UC22-02, 03 */
public interface NightAuditService {
    NgayLamViecResponse dongNgay(LocalDate businessDate, String adminUsername);
    LocalDate layNgayLamViecDangMo();
}

// service/BaoCaoService.java  @version 1.0
/** @trace UC22, UC23 | BR-BIZ-44, BR-BIZ-45 | TC-UC22-01, TC-UC23-01..04 */
public interface BaoCaoService {
    List<CongSuatNgayResponse> congSuat(LocalDate tu, LocalDate den);
    DoanhThuUsaliResponse doanhThu(LocalDate tu, LocalDate den);   // gồm ADR, RevPAR
    byte[] xuatExcel(LocalDate tu, LocalDate den);                 // BR-BIZ-47
    byte[] xuatPdf(LocalDate tu, LocalDate den, String managerUsername);  // BR-BIZ-48
}

// service/BaoCaoTamTruService.java  @version 1.0
/** @trace UC24 | BR-LEGAL-12, BR-LEGAL-05 | TC-UC24-01, 04 */
public interface BaoCaoTamTruService {
    byte[] xuatDanhSachTamTru(LocalDate ngay, String nguoiXuatUsername);
}
```

**Repository MỚI:**

```java
public interface HoaDonRepository extends JpaRepository<HoaDon, String> {
    Optional<HoaDon> findFirstBySoKhach_IdAndStatus(String soKhachId, InvoiceStatus status);
    List<HoaDon> findByStatusAndPaidAtBetween(InvoiceStatus status, LocalDateTime tu, LocalDateTime den);
}
public interface NgayLamViecRepository extends JpaRepository<NgayLamViec, LocalDate> {
    Optional<NgayLamViec> findFirstByStatusOrderByBusinessDateAsc(OpenClosedStatus status);
    List<NgayLamViec> findByBusinessDateBetweenOrderByBusinessDateAsc(LocalDate tu, LocalDate den);
}
// GiaoDichSoKhachRepository — thêm
@Query(value = """
        SELECT source_ref_type AS nguon, COALESCE(SUM(signed_amount), 0) AS tong
          FROM giao_dich_so_khach WHERE so_khach_id = :soKhachId GROUP BY source_ref_type
        """, nativeQuery = true)
List<Object[]> tongTheoNguon(@Param("soKhachId") String soKhachId);
```

> Đã xác minh: `NgayLamViec` có `@Id private LocalDate businessDate`, nên ID của repository là `LocalDate`. `HoaDon`, `ThanhToan`, `NgayLamViec` đều có `@Builder`.

---

## 9. API Specification

### 9.1. Endpoints Table

| Method | Path | Auth | Roles | Idempotent? |
|---|---|---|---|---|
| `POST` | `/api/hoa-don/dat-phong/{datPhongId}` | JWT | RECEPTIONIST, MANAGER, ADMIN | Yes (trả hóa đơn ISSUED sẵn có) |
| `GET` | `/api/hoa-don/{id}` | JWT | RECEPTIONIST, MANAGER, ADMIN; khách chủ đơn | Yes |
| `POST` | `/api/hoa-don/{id}/thanh-toan` | JWT + `Idempotency-Key` | RECEPTIONIST, MANAGER, ADMIN | Yes |
| `POST` | `/api/hoa-don/{id}/huy` | JWT | ADMIN | Yes |
| `POST` | `/api/night-audit?ngay=` | JWT | MANAGER, ADMIN | No (lần 2 → 409) |
| `GET` | `/api/bao-cao/cong-suat?tu=&den=` | JWT | MANAGER, ADMIN | Yes |
| `GET` | `/api/bao-cao/doanh-thu?tu=&den=` | JWT | MANAGER, ADMIN | Yes |
| `GET` | `/api/bao-cao/xuat-excel?tu=&den=` | JWT | MANAGER, ADMIN | Yes |
| `GET` | `/api/bao-cao/xuat-pdf?tu=&den=` | JWT | MANAGER, ADMIN | Yes |
| `GET` | `/api/bao-cao/tam-tru?ngay=` | JWT | MANAGER, ADMIN | Yes |

### 9.2. Request / Response Schemas

#### `POST /api/hoa-don/dat-phong/{datPhongId}` → 200

```json
{ "code": 200, "msg": "Thành công", "data": {
  "invoiceNumber": "INV-20261003-0001", "status": "ISSUED",
  "roomSubtotal": 5600000.00, "fnbSubtotal": 1200000.00, "tourSubtotal": 1600000.00,
  "serviceChargeRate": 5.00, "serviceCharge": 420000.00,
  "vatRate": 8.00, "vatAmount": 705600.00,
  "depositApplied": 1680000.00, "totalAmount": 7845600.00,
  "lines": [ { "lineGroup": "ROOM", "description": "Tiền phòng đêm 01/10/2026 - phòng 301", "lineTotal": 2800000.00 } ] } }
```

> Ví dụ tính: tổng trước thuế 8.400.000; phí phục vụ 5% = 420.000; VAT 8% × 8.820.000 = 705.600; trừ cọc 1.680.000 → 7.845.600.

#### `POST /api/hoa-don/{id}/thanh-toan`

```http
Idempotency-Key: 9b2d...
```
```json
{ "method": "CASH", "soTienKhachDua": 8000000.00 }
```
**200:** `{ "code": 200, "data": { "paymentCode": "PAY-9b2d...", "status": "SUCCEEDED", "tienThua": 154400.00, "bookingStatus": "CHECKED_OUT" } }`
**400:** `{ "code": 400, "msg": "Không chấp nhận thanh toán một phần. Số tiền cần thanh toán: 7.845.600 ₫" }`

#### `POST /api/night-audit?ngay=2026-10-02` → 200

```json
{ "code": 200, "data": { "businessDate": "2026-10-02", "status": "CLOSED", "roomsAvailable": 30, "roomsSold": 21,
  "occupancyRate": 70.00, "roomRevenue": 58800000.00, "fnbRevenue": 9500000.00, "tourRevenue": 12800000.00,
  "adr": 2800000.00, "revPar": 1960000.00 } }
```

---

## 10. Bảng mã lỗi (Error Codes)

| Code | HTTP | Message (VI) | Trigger |
|---|---|---|---|
| `BILL-001` | 409 | Chỉ lập hóa đơn cho khách đang lưu trú | Booking không `CHECKED_IN` |
| `BILL-002` | 409 | Không tìm thấy Folio đang mở | Folio không `OPEN` |
| `BILL-003` | 400 | Không chấp nhận thanh toán một phần | BR-BIZ-43 |
| `BILL-004` | 409 | Hóa đơn đã thanh toán, không thể thay đổi | BR-BIZ-42 |
| `BILL-005` | 400 | Phương thức thanh toán không hợp lệ | Ngoài `PaymentMethod` |
| `BILL-006` | 409 | Ngày làm việc đã được đóng trước đó | `sp_night_audit` SQLSTATE 45000 |
| `BILL-007` | 400 | Khoảng thời gian báo cáo không hợp lệ | `tu > den` hoặc quá 366 ngày |
| `BILL-008` | 403 | Chỉ Admin được hủy hóa đơn | L10 |

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] M2 Chặng M2-5, M2-6 đã merge (mở Folio, ghi cọc, chốt chặn check-out)
- [ ] ADR-010, 011, 012 `Accepted`; BA xác nhận L3 (thứ tự phí phục vụ và VAT)
- [ ] Bản ghi `ngay_lam_viec` cho ngày hiện tại: `INSERT IGNORE INTO ngay_lam_viec (business_date) VALUES (CURDATE());`

### 11.3. Implementation Steps

#### Chặng M5-1 — Repository + `NightAuditService` (dễ nhất, có sẵn procedure)

```java
// [BR-BIZ-46] Gọi procedure có sẵn; bắt SQLSTATE 45000 thành 409
entityManager.createStoredProcedureQuery("sp_night_audit")
        .registerStoredProcedureParameter(1, LocalDate.class, ParameterMode.IN)
        .registerStoredProcedureParameter(2, String.class, ParameterMode.IN)
        .setParameter(1, businessDate)
        .setParameter(2, adminId)
        .execute();
```

#### Chặng M5-2 — `HoaDonService` (ADR-010)

Làm tròn mọi phép tính `setScale(2, RoundingMode.HALF_UP)` tại **mỗi** bước (phí phục vụ, VAT) rồi mới cộng, để số trên hóa đơn in ra khớp từng dòng.

#### Chặng M5-3 — `ThanhToanService` + gọi check-out M2

#### Chặng M5-4 — `BaoCaoService` (UC22, UC23), sửa view và procedure theo L8

#### Chặng M5-5 — Xuất Excel, PDF (ADR-011), danh sách tạm trú (BR-LEGAL-12)

```java
// [BR-LEGAL-12] Giải mã CCCD chỉ trong lúc xuất file cho Công an
// [BR-LEGAL-05] Mỗi dòng giải mã phải có audit
String soGiayTo = encryptionService.decrypt(kb.getIdNumberEncrypted());
auditLogService.ghiNhan("EXPORT_RESIDENCE_REPORT", "khai_bao_luu_tru", kb.getId());
```

#### Chặng M5-6 — Nối Dashboard frontend với API thật; trigger `hoa_don` (ADR-012)

### 11.4. Deployment Checklist

- [ ] Chạy trọn BF-05 trên dữ liệu seed: check-in → gọi món → đặt tour ghi nợ → Night Audit 2 đêm → lập hóa đơn → thanh toán → check-out
- [ ] §14 truy vấn đối soát trả 0 dòng
- [ ] File Excel mở được bằng Microsoft Excel, đủ 5 sheet

---

## 12. Rollback & Incident Runbook

| Điều kiện | Ngưỡng | Hành động |
|---|---|---|
| Hóa đơn tính sai | Bất kỳ | Không sửa hóa đơn. Admin `VOID` (nếu chưa `PAID`) và lập lại; nếu đã `PAID` theo L10 |
| Night Audit chạy nhầm ngày | Bất kỳ | Không có đường tự động mở lại ngày. Khôi phục DB từ backup trước lần chạy, có biên bản |
| Xuất nhầm danh sách tạm trú | Bất kỳ | Kiểm tra `nhat_ky_kiem_toan`, báo DPO nhóm |

```bash
git revert <commit-hash>
mysql -u root -p hotel_management < backup_truoc_night_audit.sql
```

> ⚠️ Backup **trước mỗi lần** chạy Night Audit trong giai đoạn thử nghiệm.

---

## 13. Kịch bản Kiểm thử Chi tiết

> Chi tiết: [EIS-G2-BILL-TDD-001](EIS-G2-BILL-TDD-001_TestSpec_Billing-Dashboard.md).

```gherkin
Feature: UC20 + UC21 Check-out tổng hợp
  Scenario: TC-UC21-09 Trả đủ tiền thì trả phòng thành công
    Given test data classification: SYNTHETIC
    And đơn "BK1" CHECKED_IN, Folio có: ROOM 5.600.000, FNB 1.200.000, TOUR 1.600.000, cọc CREDIT 1.680.000
    When lễ tân lập hóa đơn
    Then totalAmount = 7.845.600,00
    When lễ tân thu tiền mặt 8.000.000
    Then hóa đơn PAID, tiền thừa 154.400
    And v_so_du_folio.balance = 0
    And dat_phong.status = CHECKED_OUT, so_khach.status = CLOSED
```

| Nhóm | Số TC | Mã |
|---|---|---|
| UC20 | 7 | TC-UC20-01 … 07 |
| UC21 | 11 | TC-UC21-01 … 11 |
| UC22 | 3 | TC-UC22-01 … 03 |
| UC23 | 4 | TC-UC23-01 … 04 |
| UC24 | 4 | TC-UC24-01 … 04 |

---

## 14. Phương pháp Xác minh

```sql
-- Hóa đơn PAID thì Folio phải về 0 (kỳ vọng 0 dòng)
SELECT hd.invoice_number, v.balance FROM hoa_don hd JOIN v_so_du_folio v ON v.so_khach_id = hd.so_khach_id
WHERE hd.status = 'PAID' AND v.balance <> 0;

-- Tổng hóa đơn khớp công thức (kỳ vọng 0 dòng)
SELECT invoice_number FROM hoa_don
WHERE status IN ('ISSUED','PAID')
  AND total_amount <> room_subtotal + fnb_subtotal + tour_subtotal + service_charge + vat_amount - deposit_applied;

-- Night Audit không ghi trùng đêm phòng (kỳ vọng 0 dòng)
SELECT source_ref_id, business_date, COUNT(*) FROM giao_dich_so_khach
WHERE source_ref_type = 'ROOM_NIGHT' GROUP BY source_ref_id, business_date HAVING COUNT(*) > 1;

-- Công thức occupancy (BR-BIZ-45)
SELECT business_date, rooms_sold, rooms_available, occupancy_rate,
       ROUND(rooms_sold * 100.0 / NULLIF(rooms_available,0), 2) AS kiem_tra
FROM ngay_lam_viec WHERE status = 'CLOSED';
```

---

## 15. Mẫu thử thực tế (API Verification Samples)

```bash
# Lập hóa đơn
curl -i -X POST http://localhost:8080/api/hoa-don/dat-phong/<datPhongId> -H "Authorization: Bearer <token-le-tan>"

# Thanh toán
curl -i -X POST http://localhost:8080/api/hoa-don/<id>/thanh-toan -H "Authorization: Bearer <token-le-tan>" \
  -H "Idempotency-Key: $(uuidgen)" -H "Content-Type: application/json" -d '{"method":"CASH","soTienKhachDua":8000000}'

# Night Audit
curl -i -X POST "http://localhost:8080/api/night-audit?ngay=2026-10-02" -H "Authorization: Bearer <token-admin>"

# Xuất Excel
curl -o baocao.xlsx "http://localhost:8080/api/bao-cao/xuat-excel?tu=2026-10-01&den=2026-10-31" -H "Authorization: Bearer <token-admin>"
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

| Endpoint | Anonymous | GUEST | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
|---|---|---|---|---|---|---|---|
| `POST /api/hoa-don/dat-phong/{id}` | ❌ | ❌ | ✅ | ❌ | ❌ | ✅ | ✅ |
| `GET /api/hoa-don/{id}` | ❌ | ✅ Own | ✅ | ❌ | ❌ | ✅ | ✅ |
| `POST /api/hoa-don/{id}/thanh-toan` | ❌ | ❌ | ✅ | ❌ | ❌ | ✅ | ✅ |
| `POST /api/hoa-don/{id}/huy` | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ |
| `POST /api/night-audit` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |
| `/api/bao-cao/**` (trừ tạm trú) | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |
| `GET /api/bao-cao/tam-tru` | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ | ✅ |

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| # | Constraint | Source | Last Verified |
|---|---|---|---|
| C1 | Hóa đơn tính từ `giao_dich_so_khach` nhóm theo `source_ref_type`; không đọc thẳng `don_mon`, `dat_tour` | ADR-010 | 2026-09-30 |
| C2 | Folio chỉ thêm dòng qua `insertFolioTransaction(...)`; không UPDATE/DELETE | Trigger append-only | 2026-09-30 |
| C3 | Không thanh toán một phần; số tiền ≥ `totalAmount`; `payment_code` = `Idempotency-Key` | BR-BIZ-43, BR-TECH-02 | 2026-09-30 |
| C4 | Night Audit gọi `sp_night_audit`; không viết lại logic trong Java | BR-BIZ-46 | 2026-09-30 |
| C5 | Phí phục vụ, VAT làm tròn `setScale(2, HALF_UP)` từng bước; tỷ lệ đọc từ cột hóa đơn | BR-BIZ-40, BR-DATA-02, L3 | 2026-09-30 |
| C6 | Giải mã CCCD chỉ trong `BaoCaoTamTruService`, mỗi bản ghi một dòng audit | BR-LEGAL-12, BR-LEGAL-05 | 2026-09-30 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: M5 BILL]
Theo EIS-G2-BILL-IMP-001, ADR-001, ADR-010, ADR-011, ADR-012:

1. Hóa đơn: SUM(signed_amount) theo source_ref_type của Folio: ROOM_NIGHT->room, FOOD_ORDER->fnb, TOUR_BOOKING->tour,
   PAYMENT(CREDIT)->deposit, MANUAL->other. service = subtotal*rate; vat = (subtotal+service)*vatRate; mỗi bước setScale(2, HALF_UP).
2. Khi phát hành: ghi Folio SERVICE_CHARGE và VAT (DEBIT, source MANUAL, ref hoa_don.id).
3. Thanh toán: amount >= totalAmount (không trả một phần); thanh_toan FINAL_INVOICE SUCCEEDED; Folio PAYMENT CREDIT;
   hoa_don PAID; gọi datPhongService.checkOutLuuTru trong cùng @Transactional.
4. Night Audit: CALL sp_night_audit(?, ?) qua EntityManager; SQLSTATE 45000 -> CommonException(409).
5. Enum dùng đúng: InvoiceStatus {DRAFT, ISSUED, PAID, VOID}; không có UNPAID, CLOSED.
6. UC24 tạm trú: encryptionService.decrypt + auditLogService.ghiNhan cho từng dòng; set exported_at.
7. Gắn "@trace UCxx | BR-xxx | TC-UCxx-yy".

[CONTEXT BLOCK]
- Bounded Context: Folio & Invoicing, Payments, Night Audit, Reporting
- Data Classification: Financial + Sensitive-PII
- Interfaces: §8 | Error codes: §10 | Auth matrix: §16

[TASK BLOCK]
Implement {Chặng M5-x}. Tests phải cover TC tương ứng trong EIS-G2-BILL-TDD-001.
```

### 17.3. Constraint Quality Checklist

- [x] Traceable · [x] Không generic · [x] ≥ 3 constraint · [x] Tham chiếu §8, §16

### 17.4. Anti-Pattern Detection

| AP-ID | Dấu hiệu | Hành động |
|---|---|---|
| AP-AI-001 | Tính hóa đơn bằng cách đọc `don_mon.total_amount` | Reject — vi phạm C1 |
| AP-AI-003 | Tự viết lại Night Audit bằng Java | Reject — C4 |
| AP-AI-005 | `InvoiceStatus.UNPAID` | Reject — không tồn tại |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
