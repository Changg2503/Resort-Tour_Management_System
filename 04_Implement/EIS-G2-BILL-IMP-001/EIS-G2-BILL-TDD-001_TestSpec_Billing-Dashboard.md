# TEST-DRIVEN DEVELOPMENT SPECIFICATION
# Đặc tả Kiểm thử — Module 5: Hóa đơn tổng hợp, Thanh toán, Dashboard & Night Audit

**Document ID:** `EIS-G2-BILL-TDD-001`
**Version:** `1.0`
**Date:** `2026-09-30`
**Status:** `Draft`
**Standard:** ISO/IEC/IEEE 29119-3:2021
**Author:** `[Tên] — Backend Developer / Tester`
**Reviewed by:** `[ ] [Tech Lead] — Pending`
**DPO Sign-off:** `[ ] Pending` *(TC-UC24-01, TC-UC24-04)*
**Approved by:** `[ ] Pending`
**Classification:** `Internal`
**Template:** [PHASE-4_Test-Spec.md](../../00_Policy/PHASE-4_Test-Spec.md)

**References:**
- [EIS-G2-BILL-IMP-001](EIS-G2-BILL-IMP-001_TDS_Billing-Dashboard.md) — Technical Specification gốc
- [EIS-G2-CORE-TDD-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) — Khung test dùng chung
- [EIS-G2-ROOM-TDD-001](../EIS-G2-ROOM-IMP-001/EIS-G2-ROOM-TDD-001_TestSpec_Room-FrontDesk.md) — TC-UC09-08, 12, 17 (chốt chặn, mở Folio, đóng Folio)
- UC20–UC24, Screen_Flow BF-05, BF-06

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên] | Khởi tạo — TDD cho UC20–UC24 |

---

## 0. Đọc nhanh

| Chỉ số | Giá trị |
|---|---|
| Tổng số test case | 29 |
| Trường hợp A | 25 — module chưa có Service, mọi test đều đỏ tự nhiên |
| Trường hợp B | 3 — kiểm thành phần DB có sẵn (`sp_night_audit`, trigger Folio) |
| Hoãn | 1 (timeout cổng thanh toán) |
| Đây là module **TDD thuần**: viết test trước, rồi mới tạo class | |

---

## 1. Thông tin Module

| Field | Value |
|-------|-------|
| **Feature / Gap ID** | `G1` … `G13` trong TDS §2 |
| **Module** | `M5 — Folio & Invoicing, Payments, Night Audit, Reporting` |
| **Spec gốc** | `EIS-G2-BILL-IMP-001` |
| **Priority** | 🔴 P0 (UC20, UC21) · 🟡 P2 (UC22–UC24) |
| **Data Classification** | `Financial` + `Sensitive-PII` |
| **Compliance Scope** | Luật Kế toán; NĐ 15/2022 (VAT 8%); Luật Cư trú 2020 |
| **Upstream Dependencies** | M2 (Folio, dòng cọc, check-out); M3, M4 (dòng FNB, TOUR) |
| **Downstream Consumers** | Ban quản lý, Công an phường |

### 1.1. AI Generation Context (CASE 2.0)

| Field | Value |
|-------|-------|
| **AI Assisted?** | `Yes` |
| **Constraint Source** | `EIS-G2-BILL-IMP-001 §17`, ADR-010, ADR-011, ADR-012 |
| **Constraints Injected** | C1 tính từ Folio; C2 append-only; C3 không trả một phần; C4 gọi `sp_night_audit`; C5 làm tròn từng bước; C6 audit khi giải mã |
| **Model** | `Claude — claude-fable-5-1` |
| **Trust Level** | `T2 → T3 (pending Red Gate)` |

---

## 2. Logic Issues Resolved

| # | Spec gốc | Thực tế | Fix áp dụng trong test |
|---|---|---|---|
| L1 | `UNPAID` | `InvoiceStatus.ISSUED` | Assert `ISSUED` |
| L2 | UC20: VAT chỉ trên tiền phòng | BR-BIZ-40: trên tổng | Oracle theo BR-BIZ-40 |
| L3 | Thứ tự phí phục vụ và VAT chưa được BA chốt | TDS chọn: VAT trên (tổng + phí phục vụ) | Fixture số liệu theo lựa chọn này; nếu BA đổi, chỉ sửa bảng kỳ vọng TC-UC20-02 |
| L4 | RTM TC-UC09-10 check-out → `COMPLETED` | `CHECKED_OUT` | Assert `CHECKED_OUT` |
| L5 | Doanh thu USALI chỉ từ Folio | Thêm `FNB_DIRECT`, `TOUR_DIRECT` | TC-UC23-03 |
| L6 | Actor "Night Auditor" | Không có vai trò này | Dùng `MANAGER`, `ADMIN` |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
M5 bao gồm:
├── Unit (Mockito)
│   ├── HoaDonServiceImpl       UC20 (tính toán thuần — phần quan trọng nhất)
│   ├── ThanhToanServiceImpl    UC21
│   ├── NightAuditServiceImpl   UC23 (bắt lỗi SQLSTATE)
│   └── BaoCaoServiceImpl       UC22, UC23 (ADR, RevPAR), UC24 (cấu trúc file)
├── Security / Web: HoaDonController, NightAuditController, BaoCaoController
└── Integration (Testcontainers MySQL)
    ├── sp_night_audit: ghi đêm phòng, chốt số liệu, chặn chạy lại
    ├── Trigger trg_hd_paid_immutable (MỚI)
    ├── v_doanh_thu_theo_nguon (đã sửa theo L8 của TDS)
    └── Luồng BF-05 đầy đủ M2 → M3 → M4 → M5
```

### TDS-02 — Test Basis

| Source | Items Derived |
|---|---|
| UC20 Main Flow, BR20-1/2 | Gộp 100%, USALI |
| UC21 Main Flow | Phương thức, tiền thừa, email, check-out |
| UC22 Main Flow, BR22-1 | Công thức occupancy |
| UC23 Main Flow bước 3–5 | USALI, Night Audit, ADR, RevPAR |
| UC24, BR24-1/2 | Sheet Excel, PDF |
| BR-BIZ-39…48, BR-LEGAL-05/12, BR-DATA-02/03/06, BR-TECH-02/03 | TDS §2 |
| ADR-010, 011, 012 | Nguồn số liệu, thư viện, bất biến |

### TDS-03 — Test Conditions

| Condition ID | Test Condition | Coverage Item | Test Cases |
|---|---|---|---|
| BILL-COND-01 | Hóa đơn đủ khoản, đúng công thức | `lapHoaDonTongHop` | TC-UC20-01, 02, 03, 04, 07 |
| BILL-COND-02 | Điều kiện lập hóa đơn | `lapHoaDonTongHop` | TC-UC20-05, 06 |
| BILL-COND-03 | Thanh toán đúng, không trùng, không một phần | `thanhToanHoaDon` | TC-UC21-02…05, 08, 10 |
| BILL-COND-04 | Bất biến sau khi trả | Trigger, API | TC-UC21-01 |
| BILL-COND-05 | Thanh toán kết thúc lưu trú | `thanhToanHoaDon` → M2 | TC-UC21-09, 11 |
| BILL-COND-06 | Night Audit | `sp_night_audit`, `dongNgay` | TC-UC22-02, 03; TC-UC23-02 |
| BILL-COND-07 | Chỉ số KPI | `congSuat`, `doanhThu` | TC-UC22-01; TC-UC23-01, 03, 04 |
| BILL-COND-08 | File báo cáo | `xuatExcel`, `xuatPdf`, `xuatDanhSachTamTru` | TC-UC24-01…04 |

### TDS-04 — Test Techniques

| Technique | Applied To | Rationale |
|---|---|---|
| Equivalence Partitioning | Folio: chỉ phòng / phòng + F&B / đủ 3 nguồn / có dòng hoàn tour | Mỗi lớp thử một nhánh gộp |
| Boundary Value | Tiền khách đưa = tổng − 0,01 / = tổng / > tổng | BR-BIZ-43 |
| State Transition | `InvoiceStatus`, `ngay_lam_viec.status` | TDS §6.3 |
| Error Guessing | Gửi thanh toán hai lần; sửa hóa đơn PAID bằng SQL; chạy Night Audit hai lần | BR-TECH-02, BR-BIZ-42, 46 |

### TDS-05 — Test Data Requirements

| Fixture ID | Type | Value | Mục đích |
|---|---|---|---|
| `FX-M5-01` | Folio | `sk-01` OPEN của `dp-002` (CHECKED_IN, 2 đêm × 2.800.000, phòng 301) | Folio chuẩn |
| `FX-M5-02` | Dòng Folio | `ROOM_NIGHT` 2.800.000 × 2; `FOOD_ORDER` 1.200.000; `TOUR_BOOKING` 1.600.000; `PAYMENT` CREDIT 1.680.000 | Số liệu ví dụ TDS §9.2 |
| `FX-M5-03` | Dòng Folio | Thêm `TOUR_BOOKING` DEBIT 800.000 và `TOUR_BOOKING` REFUND CREDIT 800.000 (tour đã hủy) | Kiểm dòng đối ứng |
| `FX-M5-04` | Kết quả mock | `tongTheoNguon(sk-01)` trả `[["ROOM_NIGHT", 5600000.00], ["FOOD_ORDER", 1200000.00], ["TOUR_BOOKING", 1600000.00], ["PAYMENT", -1680000.00]]` | Unit test không cần DB |
| `FX-M5-05` | DB seed | 30 phòng `IN_SERVICE`, 2 phòng `OUT_OF_ORDER`, 21 lượt đang ở | Occupancy 70% |
| `FX-M5-06` | DB seed | `thanh_toan` `FNB_DIRECT` 500.000 `SUCCEEDED` ngày 02/10 | Doanh thu trực tiếp |
| `FX-M5-07` | DB seed | 3 `khai_bao_luu_tru` ngày 02/10, CCCD mã hóa bằng khóa test | Báo cáo tạm trú |

---

## 4. Test Case Specification

### Khung class test

```java
/** @trace UC20 | EIS-G2-BILL-TDD-001 */
@ExtendWith(MockitoExtension.class)
class HoaDonServiceImplTest {
    @Mock DatPhongRepository datPhongRepository;
    @Mock SoKhachRepository soKhachRepository;
    @Mock GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock HoaDonRepository hoaDonRepository;          // MỚI
    @Mock NgayLamViecRepository ngayLamViecRepository; // MỚI
    @Mock NguoiDungRepository nguoiDungRepository;
    @InjectMocks HoaDonServiceImpl service;           // MỚI

    /** FX-M5-04: kết quả tongTheoNguon dạng List<Object[]> */
    static List<Object[]> folioMau() {
        return List.of(
                new Object[]{"ROOM_NIGHT",   new BigDecimal("5600000.00")},
                new Object[]{"FOOD_ORDER",   new BigDecimal("1200000.00")},
                new Object[]{"TOUR_BOOKING", new BigDecimal("1600000.00")},
                new Object[]{"PAYMENT",      new BigDecimal("-1680000.00")});
    }
}
```

> `HoaDonServiceImpl`, `HoaDonRepository`, `NgayLamViecRepository` chưa tồn tại → test không biên dịch. Đó là Red hợp lệ của trường hợp A. Tạo stub §5.1 để test biên dịch được và đỏ ở bước assert.

---

## 4.1. UC20 — Hóa đơn tổng hợp

### TC-UC20-01 — Hóa đơn gộp đủ 3 nguồn, tách đúng nhóm USALI

**Severity:** `CRITICAL` · **Condition Ref:** `BILL-COND-01`
**Feature Under Test:** `HoaDonServiceImpl.lapHoaDonTongHop()`
**TDD Phase:** 🔴 A
**Oracle Source:** `BR-BIZ-39`, `BR-BIZ-44`, ADR-010

```java
@Test
@DisplayName("TC-UC20-01 | BR-BIZ-39 | Hóa đơn gộp 100% khoản trong Folio, tách theo nguồn")
void TC_UC20_01_lapHoaDon_gopDuBaNguon() {
    // Arrange: booking CHECKED_IN + Folio OPEN + dòng Folio theo FX-M5-04
    arrangeBookingVaFolioMo("dp-002", "sk-01");
    when(giaoDichSoKhachRepository.tongTheoNguon("sk-01")).thenReturn(folioMau());

    HoaDonResponse hd = service.lapHoaDonTongHop("dp-002", "letan01@test.local");

    // Oracle: ADR-010 bảng ánh xạ source_ref_type -> nhóm
    assertThat(hd.getRoomSubtotal()).isEqualByComparingTo("5600000.00");
    assertThat(hd.getFnbSubtotal()).isEqualByComparingTo("1200000.00");
    assertThat(hd.getTourSubtotal()).isEqualByComparingTo("1600000.00");
    assertThat(hd.getDepositApplied()).isEqualByComparingTo("1680000.00");
    assertThat(hd.getStatus()).isEqualTo(InvoiceStatus.ISSUED);
}
```

**Expected Result (FAIL):** Không biên dịch / stub ném `UnsupportedOperationException`.
**Current Status:** 🔴 Not written

---

### TC-UC20-02 — Phí phục vụ 5%, VAT 8%, làm tròn từng bước

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-40`, TDS L3, L4, §9.2

| Chỉ tiêu | Công thức | Kỳ vọng |
|---|---|---|
| Tổng trước thuế | 5.600.000 + 1.200.000 + 1.600.000 | 8.400.000,00 |
| Phí phục vụ | 8.400.000 × 5% | 420.000,00 |
| VAT | (8.400.000 + 420.000) × 8% | 705.600,00 |
| Trừ cọc | | 1.680.000,00 |
| **Tổng phải trả** | | **7.845.600,00** |

**Case làm tròn:** Tổng trước thuế 1.000.001,00 → phí phục vụ `50000.05`, VAT `(1050001.05 × 8%) = 84000.084` → **`84000.08`** (HALF_UP ở bước VAT, không làm tròn một lần ở cuối).
**Test Steps:** Như TC-UC20-01; verify thêm `insertFolioTransaction(sk-01, "SERVICE_CHARGE", "DEBIT", 420000.00, ..., "MANUAL", <hoaDonId>, ...)` và tương tự cho `"VAT"`.
**Current Status:** 🔴 Not written

---

### TC-UC20-03 — Cọc được trừ tự động

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-41`
**Test Steps:**
1. Case a: `FX-M5-04` → `depositApplied = 1680000.00`.
2. Case b: Folio không có dòng `PAYMENT` (khách walk-in chưa cọc) → `depositApplied = 0.00`, tổng = 9.525.600,00.

**Current Status:** 🔴 Not written

---

### TC-UC20-04 — Mọi số tiền có đúng 2 chữ số thập phân

**Severity:** `MEDIUM` · **Oracle Source:** `BR-DATA-02`
**Test Steps:** Với mọi trường tiền của `HoaDonResponse`, `scale() == 2`.
**Current Status:** 🔴 Not written

---

### TC-UC20-05 — Dòng Folio phải gắn Folio hợp lệ (không mồ côi)

**Severity:** `HIGH` · **Oracle Source:** `BR-DATA-06`
**TDD Phase:** 🟢 B — dùng chung TC-UC14-02 của M3 (FK `fk_gdsk_so_khach`)
**Current Status:** 🔴 Not written

---

### TC-UC20-06 — Chỉ lập hóa đơn cho khách đang ở, Folio đang mở; không lập trùng

**Severity:** `HIGH` · **Oracle Source:** UC20 Precondition, TDS §6.3 Invariant

| Case | Booking | Folio | Hóa đơn ISSUED sẵn | Kỳ vọng |
|---|---|---|---|---|
| a | `CONFIRMED` | — | — | 409 `BILL-001` |
| b | `CHECKED_IN` | Không có | — | 409 `BILL-002` |
| c | `CHECKED_IN` | `OPEN` | Có | Trả hóa đơn cũ, **không** tạo mới, không ghi thêm dòng VAT |
| d | `CHECKED_IN` | `OPEN` | Không | Tạo mới |

**Current Status:** 🔴 Not written

---

### TC-UC20-07 — Bổ sung đêm phòng chưa được Night Audit ghi

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-39` ("không được bỏ sót"), UC20 `room_charge = giá × số đêm`
**Test File:** `integration/HoaDonIT.java`
**Test Steps:**
1. Booking check-in 01/10, check-out 03/10 (2 đêm), Night Audit chỉ chạy đêm 01/10.
2. Ngày 03/10 lập hóa đơn.

**Expected Result (PASS):** Có dòng `ROOM_NIGHT` cho đêm 02/10 được ghi thêm; `roomSubtotal = 5.600.000`. Không có dòng trùng đêm 01/10.
**Current Status:** 🔴 Not written

---

## 4.2. UC21 — Thanh toán

### TC-UC21-01 — Hóa đơn PAID không sửa được (SECURITY / INTEGRITY)

**Severity:** `CRITICAL` · **OWASP:** `A08:2021` · **Oracle Source:** `BR-BIZ-42`, ADR-012
**Test File:** `integration/HoaDonImmutableIT.java`
**TDD Phase:** 🔴 A (trigger chưa có)

**Test Steps (Attack Simulation):**
1. Tạo hóa đơn, thanh toán → `PAID`.
2. `UPDATE hoa_don SET total_amount = 1 WHERE id = ?`.
3. `DELETE FROM hoa_don WHERE id = ?`.
4. Gọi `POST /api/hoa-don/{id}/thanh-toan` lần nữa với key khác.

**Expected Result (PASS):** Bước 2, 3 bị trigger chặn (`SQLSTATE 45000`); bước 4 trả 409 `BILL-004`.
**Current Status:** 🔴 Not written

---

### TC-UC21-02 — Chấp nhận các phương thức hợp lệ

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-43`

| `method` | Kỳ vọng |
|---|---|
| `CASH`, `CARD`, `BANK_TRANSFER` | 200 |
| `VNPAY` | 200 `INITIATED` (chờ webhook) |
| `"BITCOIN"` | 400 (không deserialize được enum) |

**Current Status:** 🔴 Not written

---

### TC-UC21-03 — Số tiền DECIMAL(15,2)

Cùng kiểu TC-UC07-06 cho `thanh_toan.amount`. Trường hợp B.

---

### TC-UC21-04 — Ghi thời điểm thanh toán

**Severity:** `MEDIUM` · **Oracle Source:** `BR-DATA-03`
**Test Steps:** Sau thanh toán CASH: `thanh_toan.paid_at` và `hoa_don.paid_at` bằng thời điểm Clock.
**Current Status:** 🔴 Not written

---

### TC-UC21-05 — Gửi lại cùng Idempotency-Key không tạo giao dịch thứ hai

**Severity:** `CRITICAL` · **Oracle Source:** `BR-TECH-02`
**Test Steps:** Gọi `thanhToanHoaDon` hai lần cùng `"key-1"`.
**Expected Result (PASS):** Lần 2 trả cùng `paymentCode`; `thanhToanRepository.save` và `insertFolioTransaction(PAYMENT)` chỉ được gọi 1 lần.
**Current Status:** 🔴 Not written

---

### TC-UC21-06 — Webhook sai chữ ký

Dùng chung **TC-UC07-10** (M2) cho `payment_scope = FINAL_INVOICE`.

---

### TC-UC21-07 — Timeout cổng thanh toán

⏸ Hoãn, cùng lý do TC-UC07-11.

---

### TC-UC21-08 — Không chấp nhận thanh toán một phần

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-43` ("Không chấp nhận thanh toán một phần")
**Technique:** Boundary Value (tổng 7.845.600,00)

| `soTienKhachDua` | Kỳ vọng |
|---|---|
| 7.845.599,99 | 400 `BILL-003`; hóa đơn vẫn `ISSUED` |
| 7.845.600,00 | 200, tiền thừa 0,00 |
| 8.000.000,00 | 200, tiền thừa 154.400,00 |

**Current Status:** 🔴 Not written

---

### TC-UC21-09 — Thanh toán xong thì hoàn tất check-out

**Severity:** `CRITICAL` · **Oracle Source:** UC21 bước 7, Postcondition; TDS L9
**Test File:** `integration/CheckoutFlowIT.java` (luồng BF-05 đầy đủ)

**Test Steps:** Seed như Gherkin §13 của TDS → lập hóa đơn → thanh toán 8.000.000 CASH.

**Expected Result (PASS):**

| Kiểm tra | Giá trị |
|---|---|
| `hoa_don.status` | `PAID` |
| `v_so_du_folio.balance` | `0.00` |
| `so_khach.status` | `CLOSED` |
| `dat_phong.status` | `CHECKED_OUT` |
| `phong.housekeeping_status` | `DIRTY` |

**Expected Result (FAIL):** Hóa đơn `PAID` nhưng đơn vẫn `CHECKED_IN`; hoặc check-out bị M2 chặn vì balance ≠ 0 do quên ghi dòng `PAYMENT`.
**Current Status:** 🔴 Not written

---

### TC-UC21-10 — Tiền thừa khi trả tiền mặt

Bao gồm trong TC-UC21-08 (hàng 3). Tách riêng để truy vết UC21 bước 4.

---

### TC-UC21-11 — Gửi hóa đơn điện tử qua email

**Severity:** `LOW` · **Oracle Source:** UC21 bước 6
**Test Steps:** Sau thanh toán thành công, có 1 dòng `nhat_ky_thong_bao` `template_code = INVOICE`, `recipient` = email liên hệ của đơn.
**Current Status:** 🔴 Not written

---

## 4.3. UC22, UC23 — Dashboard & Night Audit

### TC-UC22-01 — Công thức tỷ lệ lấp đầy loại trừ phòng bảo trì

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-45`
**Test Steps:** Seed `FX-M5-05`; chạy Night Audit ngày 02/10.
**Expected Result (PASS):** `rooms_available = 30` (không tính 2 phòng `OUT_OF_ORDER`), `rooms_sold = 21`, `occupancy_rate = 70.00`.
**TDD Phase:** 🟢 B cho phần procedure — mutation: sửa procedure đếm cả phòng `OUT_OF_ORDER`; 🔴 A cho API `/api/bao-cao/cong-suat`
**Current Status:** 🔴 Not written

---

### TC-UC22-02 — Night Audit ghi tiền phòng từng đêm và chốt ngày

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-46`
**Test File:** `integration/NightAuditIT.java`
**TDD Phase:** 🟢 B cho procedure (mutation: xóa khối INSERT tiền phòng); 🔴 A cho `NightAuditService`

**Expected Result (PASS):** Mỗi lượt đang ở có đúng 1 dòng `ROOM_NIGHT` `business_date = 02/10`; `ngay_lam_viec(02/10).status = CLOSED`; tồn tại `ngay_lam_viec(03/10)` `OPEN`.
**Current Status:** 🔴 Not written

---

### TC-UC22-03 — Không đóng một ngày hai lần

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-46`, TDS §10 `BILL-006`
**TDD Phase:** 🟢 B (procedure đã chặn) + 🔴 A (Service chuyển thành 409)
**Test Steps:** Gọi `dongNgay(02/10)` hai lần.
**Expected Result (PASS):** Lần 2 trả `CommonException` 409; số dòng `ROOM_NIGHT` không tăng.
**Current Status:** 🔴 Not written

---

### TC-UC23-01 — Doanh thu tách đúng 3 nguồn USALI

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-44`
**Test Steps:** Folio có ROOM 5.600.000, FNB 1.200.000, TOUR 1.600.000 và một dòng TOUR REFUND −800.000 (`FX-M5-03`) → `doanhThu()` trả Rooms 5.600.000, F&B 1.200.000, Minor Operated 1.600.000 (đã trừ hoàn).
**Implementation Note:** Dòng `REFUND` có `transaction_type = 'REFUND'` nên view hiện tại **không** trừ vào doanh thu tour. Test này lộ sai lệch đó. Cách sửa đã ghi trong TDS §5.2: phân loại theo `source_ref_type`.
**Current Status:** 🔴 Not written

---

### TC-UC23-02 — Dashboard dùng số liệu đã chốt sau Night Audit

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-46`, RTM TC-UC23-02
**Test Steps:** Sau khi đóng ngày 02/10, thêm một dòng FNB có `business_date = 02/10` (giả lập ghi trễ). Dashboard ngày 02/10 vẫn trả số đã chốt trong `ngay_lam_viec`.
**Current Status:** 🔴 Not written

---

### TC-UC23-03 — Doanh thu thanh toán trực tiếp được cộng

**Severity:** `HIGH` · **Oracle Source:** TDS L8
**Test Steps:** Seed `FX-M5-06` → F&B ngày 02/10 = FNB Folio + 500.000.
**Current Status:** 🔴 Not written

---

### TC-UC23-04 — ADR và RevPAR

**Severity:** `MEDIUM` · **Oracle Source:** UC23 bước 5

| room_revenue | rooms_sold | rooms_available | ADR | RevPAR |
|---|---|---|---|---|
| 58.800.000 | 21 | 30 | 2.800.000,00 | 1.960.000,00 |
| 0 | 0 | 30 | 0,00 (không chia cho 0) | 0,00 |
| 0 | 0 | 0 | 0,00 | 0,00 |

**Current Status:** 🔴 Not written

---

## 4.4. UC24 — Xuất báo cáo

### TC-UC24-01 — Danh sách tạm trú đủ trường, đánh dấu đã xuất

**Severity:** `CRITICAL` · **Legal:** Luật Cư trú 2020, TT 55/2021 · **Oracle Source:** `BR-LEGAL-12`, `BR-LEGAL-11`
**Feature Under Test:** `BaoCaoTamTruService.xuatDanhSachTamTru()`
**Test Steps:** Seed `FX-M5-07`; xuất ngày 02/10; đọc file.
**Expected Result (PASS):** 3 dòng, mỗi dòng có Họ tên, Ngày sinh, Giới tính, Loại giấy tờ, Số giấy tờ (đã giải mã đúng), Quốc tịch, Địa chỉ thường trú, Số phòng. `exported_at` của 3 bản ghi khác NULL.
**Current Status:** 🔴 Not written

---

### TC-UC24-02 — File Excel có đủ 5 sheet

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-47`, UC24 BR24-1
**Test Steps:** `byte[] f = baoCaoService.xuatExcel(...)`; mở bằng `new XSSFWorkbook(new ByteArrayInputStream(f))` (Apache POI, ADR-011).
**Expected Result (PASS):** Tên sheet đúng thứ tự: `Summary`, `Rooms Revenue`, `F&B Revenue`, `Tour Revenue`, `Invoice List`.
**Current Status:** 🔴 Not written

---

### TC-UC24-03 — File PDF có logo, tên người ký, thời điểm xuất

**Severity:** `LOW` · **Oracle Source:** `BR-BIZ-48`, UC24 BR24-2
**Test Steps:** Xuất PDF; dùng trình đọc văn bản của thư viện PDF để lấy text trang 1.
**Expected Result (PASS):** Text chứa họ tên Manager và chuỗi thời điểm xuất định dạng `dd/MM/yyyy HH:mm`. Logo kiểm thủ công.
**Implementation Note:** Nếu OpenPDF không có sẵn công cụ trích text phù hợp, kiểm tra thủ công và ghi biên bản. Không thêm thư viện thứ ba chỉ để test mà chưa có ADR.
**Current Status:** 🔴 Not written

---

### TC-UC24-04 — Chỉ MANAGER, ADMIN xuất được; mỗi CCCD giải mã có audit (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021`, `A09:2021` · **Legal:** NĐ 356/2025
**Oracle Source:** `BR-LEGAL-05`, `BR-LEGAL-06`, `BR-LEGAL-12`

| Vai trò gọi `GET /api/bao-cao/tam-tru` | Kỳ vọng |
|---|---|
| RECEPTIONIST, FNB_STAFF, TOUR_GUIDE, GUEST | 403 |
| MANAGER, ADMIN | 200 |

**Test Steps bổ sung:** Sau lần gọi thành công với 3 bản ghi → bảng `nhat_ky_kiem_toan` có 3 dòng `EXPORT_RESIDENCE_REPORT` với `nguoi_dung_id` = người xuất.
**Current Status:** 🔴 Not written

---

## 5. Red-Green-Refactor Tracker

| TC ID | Test File | Case | 🔴 RED | 🟢 GREEN | 🔵 REFACTOR |
|---|---|---|---|---|---|
| TC-UC20-01…04, 06 | `service/impl/HoaDonServiceImplTest` | A | `[ ]` | | Tách `TinhHoaDon` thành lớp thuần nếu method dài |
| TC-UC20-05 | = TC-UC14-02 | B | — | | |
| TC-UC20-07 | `integration/HoaDonIT` | A | `[ ]` | | |
| TC-UC21-01 | `integration/HoaDonImmutableIT` | A | `[ ]` | | |
| TC-UC21-02, 04, 05, 08, 10, 11 | `service/impl/ThanhToanServiceImplTest` | A | `[ ]` | | |
| TC-UC21-09 | `integration/CheckoutFlowIT` | A | `[ ]` | | |
| TC-UC22-01…03 | `integration/NightAuditIT`, `service/impl/NightAuditServiceImplTest` | A + B | `[ ]` | | |
| TC-UC23-01…04 | `service/impl/BaoCaoServiceImplTest`, `integration/DoanhThuIT` | A | `[ ]` | | |
| TC-UC24-01…04 | `service/impl/BaoCaoTamTruServiceImplTest`, `controller/BaoCaoControllerSecurityTest` | A | `[ ]` | | |

### 5.1. Red Gate Protocol (GATE-2)

Stub cho các service MỚI:

```java
@Service
public class HoaDonServiceImpl implements HoaDonService {
    public HoaDonResponse lapHoaDonTongHop(String datPhongId, String u) { throw new UnsupportedOperationException("Red Phase stub"); }
    public HoaDonResponse layHoaDon(String id) { throw new UnsupportedOperationException("Red Phase stub"); }
    public HoaDonResponse huyHoaDon(String id, String lyDo, String u) { throw new UnsupportedOperationException("Red Phase stub"); }
}
// Tương tự cho ThanhToanServiceImpl, NightAuditServiceImpl, BaoCaoServiceImpl, BaoCaoTamTruServiceImpl
```

| TC ID | Stub / Mutation | Expected | Actual |
|---|---|---|---|
| Nhóm A (25 TC) | Stub ném lỗi | 🔴 | ☐ |
| TC-UC22-01 (procedure) | Procedure đếm cả `OUT_OF_ORDER` | 🔴 | ☐ |
| TC-UC22-02 (procedure) | Xóa khối INSERT tiền phòng | 🔴 | ☐ |
| TC-UC22-03 (procedure) | Xóa khối SIGNAL khi `CLOSED` | 🔴 | ☐ |

**Red Gate Evidence:** Log `07_Reports/red-gate/EIS-G2-BILL-TDD-001.log`

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [ ] `EIS-G2-BILL-IMP-001` đã review; BA xác nhận L3 (thứ tự phí phục vụ và VAT)
- [ ] ADR-010, 011, 012 `Accepted`
- [ ] M2 đã merge TC-UC09-12, TC-UC09-17 (mở Folio, ghi cọc, đóng Folio)
- [ ] `pom.xml` đã thêm Apache POI, OpenPDF (cho UC24)

### Exit Criteria (DoD)

- [ ] `.\mvnw.cmd -Dtest="HoaDon*Test,ThanhToan*Test,NightAudit*Test,BaoCao*Test" test` xanh
- [ ] `CheckoutFlowIT`, `NightAuditIT`, `HoaDonImmutableIT` xanh
- [ ] 4 truy vấn đối soát TDS §14 trả 0 dòng
- [ ] Coverage ≥ 80% dòng cho mọi Service M5

**Exit Criteria bổ sung — CASE 2.0:** Red Gate · `test-compile` sạch · Props Isolation · Oracle comment trên mọi `isEqualByComparingTo`.

---

## 7. Rollback Plan

```powershell
git revert <commit-hash>
mysql -u root -p hotel_management < backup_truoc_night_audit.sql
```

---

## 8. CASE 2.0 Anti-Pattern Detection

| AP-ID | Anti-Pattern | Check | Gate |
|---|---|---|---|
| AP-AI-001 | Unconstrained Generation | ☑ | G-0 |
| AP-AI-002 | Green-from-Birth | ☐ 3 TC procedure chờ mutation | G-2 ★ |
| AP-AI-003 | Implicit Decision | ☑ ADR-010, 011, 012; L3 chờ BA | G-1 |
| AP-AI-004 | Layer Violation | ☑ | G-4 |
| AP-AI-005 | Hallucinated Contract | ☑ Chữ ký `insertFolioTransaction` (9 tham số, `BigDecimal`, `LocalDate`) đã đối chiếu; `NgayLamViec` khóa `LocalDate` đã xác minh; class MỚI đánh dấu rõ | G-3 |

| AP detected | TC ID | Mô tả | Fix action | Fixed? |
|---|---|---|---|---|
| Phát hiện thêm khi thiết kế test | TC-UC23-01 | View `v_doanh_thu_theo_nguon` và `sp_night_audit` lọc theo `transaction_type` nên bỏ qua dòng `REFUND` của tour đã hủy | Đã cập nhật TDS §5.2: phân loại theo `source_ref_type` | ☑ trong tài liệu, ☐ trong code |

---

## 9. Đề xuất bổ sung RTM

| Mã mới | UC | BR / Nguồn | Mô tả |
|---|---|---|---|
| TC-UC20-06 | UC20 | UC20 Precondition | Điều kiện lập, không trùng |
| TC-UC20-07 | UC20 | BR-BIZ-39 | Bổ sung đêm thiếu |
| TC-UC21-08 | UC21 | BR-BIZ-43 | Không trả một phần |
| TC-UC21-09 | UC21 | UC21 bước 7 | Thanh toán → check-out |
| TC-UC21-10 | UC21 | UC21 bước 4 | Tiền thừa |
| TC-UC21-11 | UC21 | UC21 bước 6 | Email hóa đơn |
| TC-UC22-03 | UC22 | BR-BIZ-46 | Không đóng ngày 2 lần |
| TC-UC23-03 | UC23 | BR-BIZ-44, L8 | Doanh thu trực tiếp |
| TC-UC23-04 | UC23 | UC23 bước 5 | ADR, RevPAR |
| TC-UC24-04 | UC24 | BR-LEGAL-05, 06 | Quyền xuất + audit |

---

*TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol.*
