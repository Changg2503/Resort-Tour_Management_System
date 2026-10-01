# TEST-DRIVEN DEVELOPMENT SPECIFICATION
# Đặc tả Kiểm thử — Module 3: Nhà hàng, Room Service, Bếp KOT & Charge to Room

**Document ID:** `EIS-G2-POS-TDD-001`
**Version:** `1.0`
**Date:** `2026-09-30`
**Status:** `Draft`
**Standard:** ISO/IEC/IEEE 29119-3:2021
**Author:** `[Tên] — Backend Developer / Tester`
**Reviewed by:** `[ ] [Tech Lead] — Pending`
**DPO Sign-off:** `[ ] Not required`
**Approved by:** `[ ] Pending`
**Classification:** `Internal`
**Template:** [PHASE-4_Test-Spec.md](../../00_Policy/PHASE-4_Test-Spec.md)

**References:**
- [EIS-G2-POS-IMP-001](EIS-G2-POS-IMP-001_TDS_Restaurant-POS.md) — Technical Specification gốc
- [EIS-G2-CORE-TDD-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) — Khung test dùng chung
- [EIS-G2-ROOM-TDD-001](../EIS-G2-ROOM-IMP-001/EIS-G2-ROOM-TDD-001_TestSpec_Room-FrontDesk.md) — TC-UC09-12 (mở Folio) là điều kiện tiên quyết của UC14
- UC11–UC14, Screen_Flow BF-03

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên] | Khởi tạo — TDD cho UC11–UC14 |

---

## 0. Đọc nhanh

| Chỉ số | Giá trị |
|---|---|
| Tổng số test case | 30 |
| Trường hợp A (đỏ tự nhiên) | 14 |
| Trường hợp B (code đã đúng, cần mutation check) | 16 |
| Ghi chú | M3 có tỷ lệ trường hợp B cao nhất vì code đã tốt. Mục tiêu chính của TDD ở đây là **khóa lại hành vi đúng** để không ai sửa hỏng |

---

## 1. Thông tin Module

| Field | Value |
|-------|-------|
| **Feature / Gap ID** | `G1` … `G14` trong TDS §2 |
| **Module** | `M3 — Food & Beverage, Kitchen Display, Folio Posting` |
| **Spec gốc** | `EIS-G2-POS-IMP-001` |
| **Priority** | 🔴 P0 (UC14 phụ thuộc M2, BR-BIZ-26) · 🟠 P1 (UC11, UC13) · 🟡 P2 (UC12 quyền, thông báo có dấu) |
| **Data Classification** | `Internal` + `Financial` |
| **Compliance Scope** | TCVN 4391:2015; Luật Kế toán (Folio append-only) |
| **Upstream Dependencies** | M2 TC-UC09-12 (Folio `OPEN`); CORE TC-CORE-03 (409) |
| **Downstream Consumers** | M5 (dòng `FNB` trong Folio) |

### 1.1. AI Generation Context (CASE 2.0)

| Field | Value |
|-------|-------|
| **AI Assisted?** | `Yes` |
| **Constraint Source** | `EIS-G2-POS-IMP-001 §17`, ADR-001, ADR-008 |
| **Constraints Injected** | C1 enum `OrderStatus`; C2 Folio append-only; C3 điều kiện ghi nợ; C4 khóa `ban_an`; C5 `ResponseEntity.status(code)` |
| **Model** | `Claude — claude-fable-5-1` |
| **Trust Level** | `T2 → T3 (pending Red Gate)` |

---

## 2. Logic Issues Resolved

| # | Spec gốc | Thực tế | Fix áp dụng trong test |
|---|---|---|---|
| L1 | UC13 `COOKING/DELIVERED`; RTM `RECEIVED/READY/BILLED` | `OrderStatus`: `PENDING/PREPARING/SERVED/CANCELLED` | Assert enum thật |
| L2 | `SOLD_OUT` | `mon_an.is_available = 0` | Fixture đặt `isAvailable = false` |
| L3 | BR-BIZ-29 cột mốc thời gian riêng | Bảng `lich_su_trang_thai_don` | Assert số dòng lịch sử và `toStatus` |
| L4 | Chỉ `ROOM_SERVICE` ghi nợ | BR-BIZ-27 cho phép khách đang ở | TC-UC14-06 kỳ vọng `DINE_IN` gắn booking ghi nợ được |
| L5 | Cờ `chargeToRoom` chọn lúc đặt | UC14 bước 1 chọn sau khi phục vụ | TC-UC14-08 kỳ vọng ghi nợ được dù lúc đặt chọn `false` |
| L6 | Hạn mức 5.000.000 ₫ không có trong Business_Rules | UC09, RTM có | Test đọc từ cấu hình; fixture dùng 5.000.000 |
| L7 | `DonMonServiceImpl` dùng `@PersistenceContext EntityManager` (field) + constructor Lombok | `@InjectMocks` dùng constructor thì **không** tiêm field | Test gán thủ công: `ReflectionTestUtils.setField(service, "entityManager", entityManager)` |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
M3 bao gồm:
├── Unit (Mockito)
│   ├── DonMonServiceImpl     UC11, UC13, UC14
│   ├── DatBanServiceImpl     UC12
│   └── MonAnServiceImpl      UC11 (ẩn món)
├── Security / Web (MockMvc)
│   └── DonMonController, DatBanController
└── Integration (Testcontainers MySQL)
    ├── Luồng M2 check-in → M3 gọi món → ghi nợ → v_so_du_folio
    ├── Đặt bàn đồng thời (ADR-008)
    └── Trigger append-only khi cố sửa dòng FNB
```

### TDS-02 — Test Basis

| Source | Items Derived |
|---|---|
| UC11 Main Flow, BR11-1/2 | CHECKED_IN, 24/7, món khả dụng |
| UC12 Main Flow, BR12-1/2 | Không quá khứ, khóa khung giờ |
| UC13 KOT Status Flow, BR13-1/2 | Một chiều, mốc thời gian |
| UC14 Main Flow, BR14-1/2 | CHECKED_IN, tổng hợp vào UC20 |
| BR-BIZ-23…30, BR-TECH-04, BR-DATA-02/05/06 | TDS §2 |
| ADR-008 | Khóa `ban_an` |

### TDS-03 — Test Conditions

| Condition ID | Test Condition | Coverage Item | Test Cases |
|---|---|---|---|
| POS-COND-01 | Chỉ khách đang ở, đúng phòng mình | `placeOrder`, `resolveCheckedInBooking` | TC-UC11-01, 07 |
| POS-COND-02 | Đơn hợp lệ: ≥ 1 món, món khả dụng | `validateBaseRequest`, `placeOrder` | TC-UC11-03, 04, 06; TC-UC13-02 |
| POS-COND-03 | Realtime | `KotRealtimeService` | TC-UC11-05; TC-UC13-04 |
| POS-COND-04 | Trạng thái KOT một chiều, có lịch sử | `updateStatus` | TC-UC13-01, 03 |
| POS-COND-05 | Hủy và void | `huyDonCuaKhach`, `voidDonMon` | TC-UC13-05, 06 |
| POS-COND-06 | Đặt bàn không trùng, không quá khứ | `createReservation` | TC-UC12-01, 03, 04 |
| POS-COND-07 | Quyền hủy đặt bàn, quyền khách vãng lai | `cancelReservation`, `SecurityConfig` | TC-UC12-05, 06 |
| POS-COND-08 | Điều kiện ghi nợ | `chargeToRoom` | TC-UC14-01, 04, 05, 06, 07, 08 |
| POS-COND-09 | Toàn vẹn dữ liệu tiền | Schema | TC-UC14-02, 03, 09 |

### TDS-04 — Test Techniques

| Technique | Applied To | Rationale |
|---|---|---|
| State Transition | `OrderStatus` 4 × 4 | Phủ mọi cặp chuyển trạng thái |
| Boundary Value | Hạn mức: dư nợ + đơn = 5.000.000 / 5.000.000,01 | L6 |
| Boundary Value | Đặt bàn: `slotStart` = now − 1 phút / now + 1 phút | BR12-1 |
| Concurrency | 10 luồng đặt cùng bàn, giờ chồng | BR-BIZ-26 |
| Error Guessing | Đặt món vào `datPhongId` của người khác; hủy đặt bàn không có chủ | BR-LEGAL-06 |

### TDS-05 — Test Data Requirements

| Fixture ID | Type | Value / Logic | Mục đích |
|---|---|---|---|
| `FX-M3-01` | Entity | `MonAn` `ma-01`, giá `150000.00`, `isAvailable = true`, nhóm `isActive = true`, `prepMinutes = 20` | Món chuẩn |
| `FX-M3-02` | Entity | `MonAn` `ma-02`, `isAvailable = false` | Món hết |
| `FX-M3-03` | Projection | Mock `DatPhongRepository.Module3BookingInfo`: `getId() = "dp-002"`, `getBookingCode() = "BKdp-002"`, `getStatus() = "CHECKED_IN"` | Booking đang ở |
| `FX-M3-04` | Entity | `DonMon` `dm-01`, `ROOM_SERVICE`, `SERVED`, `chargeToRoom = true`, `datPhong` = reference `dp-002`, `totalAmount = 450000.00` | Đơn chờ ghi nợ |
| `FX-M3-05` | Entity | `SoKhach` `sk-01`, `OPEN`, gắn `dp-002` | Folio mở |
| `FX-M3-06` | Entity | `BanAn` `T01`, `capacity = 4`, `isActive = true` | Bàn chuẩn |
| `FX-M3-07` | Clock | 2026-10-05 17:00 giờ VN | Thời gian cố định |
| `FX-M3-08` | Config | `app.folio.credit-limit = 5000000` | Hạn mức |

---

## 4. Test Case Specification

### Props Isolation Boilerplate

```java
public static MonAn monAn(String id, String gia, boolean conHang) {
    NhomMonAn nhom = NhomMonAn.builder().name("Món chính").isActive(true).build();
    MonAn m = MonAn.builder().code(id.toUpperCase()).name("Món " + id).price(new BigDecimal(gia))
            .isAvailable(conHang).nhomMonAn(nhom).prepMinutes(20).build();
    m.setId(id);
    return m;
}

public static DatPhongRepository.Module3BookingInfo bookingDangO(String id) {
    DatPhongRepository.Module3BookingInfo info = mock(DatPhongRepository.Module3BookingInfo.class);
    lenient().when(info.getId()).thenReturn(id);
    lenient().when(info.getBookingCode()).thenReturn("BK" + id);
    lenient().when(info.getStatus()).thenReturn("CHECKED_IN");
    return info;
}
```

> Đã xác minh ngày 2026-09-30: `MonAn`, `NhomMonAn`, `DonMon`, `DonMonItemRequest` đều có `@Builder`. `Module3BookingInfo` là interface lồng trong `DatPhongRepository` với 3 getter `getId()`, `getBookingCode()`, `getStatus()` — mock được trực tiếp.

### Khung class test

```java
/** @trace UC11, UC13, UC14 | EIS-G2-POS-TDD-001 */
@ExtendWith(MockitoExtension.class)
class DonMonServiceImplTest {
    @Mock DonMonRepository donMonRepository;
    @Mock MonAnRepository monAnRepository;
    @Mock DatPhongRepository datPhongRepository;
    @Mock DatBanRepository datBanRepository;
    @Mock BanAnRepository banAnRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock SoKhachRepository soKhachRepository;
    @Mock GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock KotRealtimeService kotRealtimeService;
    @Mock EntityManager entityManager;
    @InjectMocks DonMonServiceImpl service;

    @BeforeEach
    void injectEntityManager() {
        // L7: field @PersistenceContext không được @InjectMocks tiêm khi đã dùng constructor
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }
}
```

---

## 4.1. UC11 — Room Service

### TC-UC11-01 — Khách không có booking CHECKED_IN không gọi được room service

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-23` · **Condition Ref:** `POS-COND-01`
**Feature Under Test:** `DonMonServiceImpl.placeOrder()`
**TDD Phase:** 🟢 trường hợp B — mutation: trong `resolveCheckedInBooking` thay `BookingStatus.CHECKED_IN.name()` bằng `null`

```java
@Test
@DisplayName("TC-UC11-01 | BR-BIZ-23 | Không CHECKED_IN thì không gọi room service")
void TC_UC11_01_roomService_khongCheckedIn_biChan() {
    DonMonRequest req = DonMonRequest.builder().orderType(OrderType.ROOM_SERVICE)
            .items(List.of(DonMonItemRequest.builder().monAnId("ma-01").quantity(1).build())).build();
    when(datPhongRepository.findModule3LatestBookingByUserAndStatus("u-001", "CHECKED_IN"))
            .thenReturn(Optional.empty());

    BaseResponse<DonMonResponse> res = service.placeOrder(req, "u-001", false);

    assertThat(res.getCode()).isEqualTo(400);                                   // Oracle: BR-BIZ-23
    verify(donMonRepository, never()).save(any());
    verify(kotRealtimeService, never()).publishOrderCreated(any());
}
```

**Expected Result (PASS):** 400, không lưu, không đẩy lên bếp.
**Current Status:** 🔴 Not written

---

### TC-UC11-02 — Room service không bị giới hạn giờ

**Severity:** `LOW` · **Oracle Source:** `BR-BIZ-24`
**TDD Phase:** 🟢 trường hợp B — mutation: thêm tạm điều kiện chặn sau 22:00
**Test Steps:** Đặt Clock lần lượt 03:00 và 23:30; `placeOrder` hợp lệ đều trả 201.
**Implementation Note:** Test chỉ có ý nghĩa sau khi Service nhận `Clock`. Nếu chưa, đánh dấu ⏸.
**Current Status:** 🔴 Not written

---

### TC-UC11-03 — Đơn rỗng bị từ chối

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-28`
**TDD Phase:** 🟢 B — mutation: xóa kiểm `getItems().isEmpty()`
**Test Steps:** `items = List.of()` → `code = 400`, message "Danh sách món không được để trống".
**Current Status:** 🔴 Not written

---

### TC-UC11-04 — Món hết hàng không xuất hiện trên menu khách

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-30`, L2
**Feature Under Test:** `MonAnServiceImpl.getAvailableItems()`, `getAvailableItemDetail()`
**TDD Phase:** 🟢 B — mutation: đổi sang `monAnRepository.findAll(pageable)`
**Test Steps:** `getAvailableItemDetail("ma-02")` với repo trả `Optional.empty()` → `code = 404`. Verify service gọi đúng method `findByIdAndIsAvailableTrueAndNhomMonAn_IsActiveTrue`.
**Current Status:** 🔴 Not written

---

### TC-UC11-05 — KOT mới được đẩy lên bếp ngay trong request

**Severity:** `HIGH` · **Oracle Source:** `BR-TECH-04`
**TDD Phase:** 🟢 B — mutation: xóa dòng `kotRealtimeService.publishOrderCreated(response)`
**Test Steps:** `placeOrder` hợp lệ → `verify(kotRealtimeService, times(1)).publishOrderCreated(argThat(o -> o.getStatus() == OrderStatus.PENDING))`.
**Implementation Note:** Đo < 3 giây end-to-end là kiểm thử thủ công trên màn hình bếp (TDS §11.4).
**Current Status:** 🔴 Not written

---

### TC-UC11-06 — Đặt món hết hàng bị từ chối

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-30`
**TDD Phase:** 🟢 B — mutation: xóa kiểm `getIsAvailable()`
**Test Steps:** Item `ma-02` (`FX-M3-02`) → `code = 400`.
**Current Status:** 🔴 Not written

---

### TC-UC11-07 — Không gọi món vào booking của người khác (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021` · **CWE:** `CWE-639`
**Oracle Source:** `BR-LEGAL-06`, `BR-BIZ-23`
**TDD Phase:** 🟢 B — mutation: đổi `findModule3BookingByIdAndStatusAndUser` sang truy vấn không lọc user
**Test Steps:** `u-002` gửi `datPhongId = "dp-002"` (của `u-001`); repo trả `Optional.empty()` cho bộ ba (`dp-002`, `CHECKED_IN`, `u-002`) → 400.
**Current Status:** 🔴 Not written

---

### TC-UC11-08 — Response có thời gian dự kiến phục vụ

**Severity:** `LOW` · **Oracle Source:** UC11 bước 8
**TDD Phase:** 🔴 A (G1)
**Test Steps:** Đơn gồm món `prepMinutes = 20` và `35` → `duKienPhucVuPhut = 35`.
**Current Status:** 🔴 Not written

---

## 4.2. UC12 — Đặt bàn

### TC-UC12-01 — Không đặt trùng đúng khung giờ

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-26`
**Feature Under Test:** `DatBanServiceImpl.createReservation()`
**TDD Phase:** 🟢 B — mutation: bỏ `if (!banAnService.isTableAvailable(...))`
**Test Steps:** `isTableAvailable` trả `false` → `code = 409`; `saveAndFlush` không được gọi.
**Current Status:** 🔴 Not written

---

### TC-UC12-02 — Mã đặt bàn là UUID

Cùng kiểu TC-UC01-05 cho `dat_ban.id`. Trường hợp B.

---

### TC-UC12-03 — Không đặt bàn cho thời điểm đã qua

**Severity:** `HIGH` · **Oracle Source:** UC12 BR12-1
**TDD Phase:** 🔴 A (G3)
**Technique:** Boundary Value với `FX-M3-07` (17:00 ngày 05/10)

| reservationDate | slotStart | Kỳ vọng |
|---|---|---|
| 2026-10-04 | 18:00 | 400 `POS-006` |
| 2026-10-05 | 16:59 | 400 |
| 2026-10-05 | 17:01 | 201 |

**Current Status:** 🔴 Not written

---

### TC-UC12-04 — Hai request đồng thời, giờ chồng nhau, `slot_start` khác nhau

**Severity:** `CRITICAL` · **CWE:** `CWE-362`
**Feature Under Test:** `createReservation()` + `BanAnRepository.findByIdForUpdate()` *(MỚI)*
**Test File:** `integration/DatBanConcurrencyIT.java`
**TDD Phase:** 🔴 A (G2)
**Oracle Source:** `BR-BIZ-26`, ADR-008

**Test Steps:**
1. 10 luồng, một nửa đặt `T01` 18:00–20:00, một nửa đặt `T01` 18:30–20:30, cùng ngày.
2. Đếm đơn `CONFIRMED` của `T01`.

**Expected Result (PASS):** Đúng 1.
**Expected Result (FAIL):** 2 đơn (một mỗi khung) — UNIQUE không chặn vì `slot_start` khác.
**Current Status:** 🔴 Not written

---

### TC-UC12-05 — Đặt bàn không có chủ chỉ nhân viên hủy được (SECURITY)

**Severity:** `HIGH` · **OWASP:** `A01:2021`
**Oracle Source:** `BR-LEGAL-06`, L4 của TDS
**TDD Phase:** 🔴 A (G4)

| `datBan.nguoiDung` | Người gọi | Kỳ vọng |
|---|---|---|
| `null` | GUEST `u-002` | 403 |
| `null` | FNB_STAFF | 200 |
| `u-001` | `u-002` | 403 (đã đúng) |
| `u-001` | `u-001` | 200 |

**Current Status:** 🔴 Not written

---

### TC-UC12-06 — Khách chưa đăng nhập đặt bàn được

**Severity:** `MEDIUM` · **Oracle Source:** UC12 Actor, L4
**Feature Under Test:** `SecurityConfig`
**TDD Phase:** 🔴 A (G5) — **chờ BA xác nhận L4**
**Test Steps:** `POST /api/dat-ban` không token → 201.
**Current Status:** 🔴 Not written

---

## 4.3. UC13 — KOT

### TC-UC13-01 — Luồng trạng thái một chiều

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-25`, UC13 BR13-1, L1
**Feature Under Test:** `updateStatus()`
**Technique:** State Transition
**TDD Phase:** 🟢 B — mutation: thêm `PENDING` vào danh sách cho phép của `PREPARING`

```java
@ParameterizedTest
@CsvSource({
    "PENDING,PREPARING,200", "PENDING,CANCELLED,200", "PENDING,SERVED,422",
    "PREPARING,SERVED,200",  "PREPARING,PENDING,422", "PREPARING,CANCELLED,422",
    "SERVED,PENDING,422",    "SERVED,CANCELLED,422",  "CANCELLED,PENDING,422"
})
@DisplayName("TC-UC13-01 | BR-BIZ-25 | KOT chỉ đi một chiều")
void TC_UC13_01_updateStatus_mayTrangThai(OrderStatus tu, OrderStatus sang, int ma) {
    DonMon dm = DonMon.builder().orderCode("FO1").orderType(OrderType.ROOM_SERVICE).status(tu).build();
    dm.setId("dm-01");
    when(donMonRepository.findById("dm-01")).thenReturn(Optional.of(dm));
    lenient().when(donMonRepository.save(any())).thenAnswer(i -> i.getArgument(0));

    BaseResponse<DonMonResponse> res = service.updateStatus("dm-01", sang, "fnb-01");

    assertThat(res.getCode()).isEqualTo(ma);                                    // Oracle: BR-BIZ-25
}
```

**Current Status:** 🔴 Not written

---

### TC-UC13-02 — KOT ≥ 1 món ở cả FE và BE

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-28`
**BE:** = TC-UC11-03. **FE:** kiểm thử thủ công nút "Đặt món" bị mờ khi giỏ trống (chưa có framework test FE, xem CORE-TDD §0.1).
**Current Status:** 🔴 Not written

---

### TC-UC13-03 — Mỗi lần chuyển trạng thái ghi một dòng lịch sử

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-29`, L3
**TDD Phase:** 🟢 B — mutation: xóa `getStatusHistory().add(...)`
**Test Steps:** `PENDING → PREPARING → SERVED` → `statusHistory` có 2 phần tử, `toStatus` lần lượt `PREPARING`, `SERVED`; `servedAt` khác null.
**Current Status:** 🔴 Not written

---

### TC-UC13-04 — Cập nhật trạng thái được đẩy realtime

**Severity:** `MEDIUM` · **Oracle Source:** `BR-TECH-04`
**TDD Phase:** 🟢 B — mutation: xóa `publishOrderUpdated`
**Test Steps:** `verify(kotRealtimeService).publishOrderUpdated(any())` sau `updateStatus` hợp lệ; `never()` khi chuyển không hợp lệ.
**Current Status:** 🔴 Not written

---

### TC-UC13-05 — Khách tự hủy khi đơn còn PENDING

**Severity:** `MEDIUM` · **Oracle Source:** UC13 KOT Status Flow ("chỉ khi Guest hủy trước khi COOKING")
**Feature Under Test:** `huyDonCuaKhach()` *(MỚI)*
**TDD Phase:** 🔴 A (G6)

| Status | Người gọi | Kỳ vọng |
|---|---|---|
| `PENDING` | Chủ đơn | 200, `CANCELLED`, có dòng lịch sử |
| `PREPARING` | Chủ đơn | 422 |
| `PENDING` | Người khác | 403 |

**Current Status:** 🔴 Not written

---

### TC-UC13-06 — Chỉ ADMIN void đơn SERVED, kèm lý do, ghi đối ứng Folio

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-25` ("chỉ Admin mới có quyền void với lý do đặc biệt")
**Feature Under Test:** `voidDonMon()` *(MỚI)*
**TDD Phase:** 🔴 A (G7)

**Expected Result (PASS):** Đơn đã ghi nợ → gọi `insertFolioTransaction` với `transactionType = "ADJUSTMENT"` hoặc `"REFUND"`, `direction = "CREDIT"`, cùng số tiền. Lý do rỗng → 400. FNB_STAFF gọi → 403.
**Current Status:** 🔴 Not written

---

## 4.4. UC14 — Charge to Room

### TC-UC14-01 — Chỉ booking CHECKED_IN được ghi nợ

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-27`
**TDD Phase:** 🟢 B — mutation: bỏ điều kiện `CHECKED_IN.equals(bookingInfo.getStatus())`

```java
@Test
@DisplayName("TC-UC14-01 | BR-BIZ-27 | Booking đã CHECKED_OUT thì không ghi nợ")
void TC_UC14_01_chargeToRoom_bookingDaCheckout_biChan() {
    DonMon dm = donMonServed("dm-01", "dp-002");          // helper tạo FX-M3-04
    DatPhongRepository.Module3BookingInfo info = Fixtures.bookingDangO("dp-002");
    when(info.getStatus()).thenReturn("CHECKED_OUT");
    when(donMonRepository.findById("dm-01")).thenReturn(Optional.of(dm));
    when(datPhongRepository.findModule3BookingInfoById("dp-002")).thenReturn(Optional.of(info));

    BaseResponse<DonMonResponse> res = service.chargeToRoom("dm-01", "fnb-01");

    assertThat(res.getCode()).isEqualTo(400);                                   // Oracle: BR-BIZ-27
    verify(giaoDichSoKhachRepository, never()).insertFolioTransaction(
            any(), any(), any(), any(), any(), any(), any(), any(), any());
}
```

> Đã xác minh: `resolveDatPhongId()` chỉ trả `donMon.getDatPhong().getId()`, nên helper `donMonServed` chỉ cần gán một `DatPhong` có `id = "dp-002"`. Không stub `entityManager` ở test này, vì stub thừa sẽ làm Mockito strict stubs báo `UnnecessaryStubbingException`.

**Current Status:** 🔴 Not written

---

### TC-UC14-02 — Không có dòng Folio mồ côi

**Severity:** `HIGH` · **Oracle Source:** `BR-DATA-06`
**Test File:** `integration/FolioIntegrityIT.java`
**TDD Phase:** 🟢 B — mutation: chạy trên schema bỏ FK `fk_gdsk_so_khach`
**Test Steps:** INSERT `giao_dich_so_khach` với `so_khach_id` không tồn tại → `DataIntegrityViolationException`.
**Current Status:** 🔴 Not written

---

### TC-UC14-03 — Số tiền ghi nợ DECIMAL(15,2)

Cùng kiểu TC-UC07-06 cho `giao_dich_so_khach.amount`, `don_mon.total_amount`. Trường hợp B.

---

### TC-UC14-04 — Không ghi nợ hai lần cùng một đơn

**Severity:** `HIGH` · **Oracle Source:** UC14, TDS §6.3 Invariant
**TDD Phase:** 🟢 B — mutation: xóa kiểm `existsBySourceRefTypeAndSourceRefId`
**Test Steps:** `existsBySourceRefTypeAndSourceRefId(FOOD_ORDER, "dm-01")` trả `true` → 400, không gọi `insertFolioTransaction`.
**Current Status:** 🔴 Not written

---

### TC-UC14-05 — Luồng đầy đủ: check-in M2 → gọi món → ghi nợ → số dư Folio

**Severity:** `CRITICAL` · **Oracle Source:** Screen_Flow BF-03, UC09 bước 6, UC14
**Test File:** `integration/ChargeToRoomFlowIT.java`
**TDD Phase:** 🔴 A — phụ thuộc M2 G21 (hiện check-in không mở Folio)

**Test Steps:**
1. Tạo booking `CONFIRMED`, gọi API check-in của M2 (không seed `so_khach` tay).
2. Khách `POST /api/don-mon` ROOM_SERVICE 450.000.
3. Bếp `PREPARING` → `SERVED`.
4. `POST /api/don-mon/{id}/charge-to-room`.
5. `SELECT balance FROM v_so_du_folio WHERE dat_phong_id = ?`.

**Expected Result (PASS):** Bước 4 trả 200; `balance = 450000.00`.
**Expected Result (FAIL):** Bước 4 trả 400 "Khong tim thay hoa don luu tru dang mo cho khach".
**Current Status:** 🔴 Not written

---

### TC-UC14-06 — Khách đang ở ăn tại nhà hàng cũng ghi nợ được

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-27`, L4
**TDD Phase:** 🔴 A (G10)
**Test Steps:** Đơn `DINE_IN`, `SERVED`, `datPhong` = booking `CHECKED_IN` → 200 và có dòng Folio. Đơn `DINE_IN` không có `datPhong` → 400 "Khách vãng lai phải thanh toán tại quầy".
**Current Status:** 🔴 Not written

---

### TC-UC14-07 — Vượt hạn mức ghi nợ bị từ chối

**Severity:** `HIGH` · **Oracle Source:** UC09 bước 6, RTM TC-UC14-01, L6
**TDD Phase:** 🔴 A (G8)
**Technique:** Boundary Value

| Dư nợ Folio hiện tại | Đơn | Kỳ vọng |
|---|---|---|
| 4.550.000,00 | 450.000,00 | 200 (= 5.000.000) |
| 4.550.000,01 | 450.000,00 | 400 `POS-010` |

**Current Status:** 🔴 Not written

---

### TC-UC14-08 — Quyết định ghi nợ sau khi phục vụ

**Severity:** `MEDIUM` · **Oracle Source:** UC14 bước 1, L5
**TDD Phase:** 🔴 A (G11)
**Test Steps:** Đơn ROOM_SERVICE `chargeToRoom = false` lúc đặt, `SERVED`, booking `CHECKED_IN` → gọi charge-to-room → 200; `donMon.getChargeToRoom()` thành `true`.
**Current Status:** 🔴 Not written

---

### TC-UC14-09 — `business_date` lấy theo ngày làm việc đang mở

**Severity:** `MEDIUM` · **Oracle Source:** M5 BR-BIZ-46, TDS G12
**TDD Phase:** 🔴 A — phụ thuộc M5 `NgayLamViecRepository`
**Test Steps:** `ngay_lam_viec` mở là 2026-10-04 (Night Audit chưa chạy), Clock là 2026-10-05 01:00 → dòng Folio có `business_date = 2026-10-04`.
**Current Status:** ⏸ Chờ M5

---

### TC-UC14-10 — Thanh toán trực tiếp F&B không ghi Folio

**Severity:** `MEDIUM` · **Oracle Source:** Screen_Flow #25, `PaymentScope.FNB_DIRECT`
**TDD Phase:** 🔴 A (G13)
**Test Steps:** `POST /api/don-mon/{id}/thanh-toan` phương thức `CASH` → có dòng `thanh_toan` `FNB_DIRECT`, `SUCCEEDED`; không có dòng `giao_dich_so_khach`. Gửi lại cùng `Idempotency-Key` → không tạo dòng thứ hai.
**Current Status:** 🔴 Not written

---

## 5. Red-Green-Refactor Tracker

| TC ID | Test File | Case | 🔴 RED | 🟢 GREEN | 🔵 REFACTOR |
|---|---|---|---|---|---|
| TC-UC11-01…07 | `service/impl/DonMonServiceImplTest`, `MonAnServiceImplTest` | B (trừ 08) | `[ ]` | | Đổi thông báo sang tiếng Việt có dấu |
| TC-UC11-08 | `service/impl/DonMonServiceImplTest` | A | `[ ]` | | |
| TC-UC12-01, 02 | `service/impl/DatBanServiceImplTest` | B | `[ ]` | | |
| TC-UC12-03, 05 | `service/impl/DatBanServiceImplTest` | A | `[ ]` | | |
| TC-UC12-04 | `integration/DatBanConcurrencyIT` | A | `[ ]` | | |
| TC-UC12-06 | `controller/DatBanControllerSecurityTest` | A | `[ ]` | | |
| TC-UC13-01…04 | `service/impl/DonMonServiceImplTest` | B | `[ ]` | | |
| TC-UC13-05, 06 | `service/impl/DonMonServiceImplTest` | A | `[ ]` | | |
| TC-UC14-01, 04 | `service/impl/DonMonServiceImplTest` | B | `[ ]` | | |
| TC-UC14-02, 03 | `integration/FolioIntegrityIT` | B | `[ ]` | | |
| TC-UC14-05 | `integration/ChargeToRoomFlowIT` | A | `[ ]` | | |
| TC-UC14-06…08, 10 | `service/impl/DonMonServiceImplTest` | A | `[ ]` | | |
| TC-UC14-09 | `service/impl/DonMonServiceImplTest` | A | ⏸ | | |

### 5.1. Red Gate Protocol (GATE-2)

M3 có 16 TC trường hợp B. **Bắt buộc mutation check từng cái** theo CORE-TDD §0.4:

| TC ID | Mutation | Expected | Actual |
|---|---|---|---|
| TC-UC11-01 | Bỏ lọc `CHECKED_IN` | 🔴 | ☐ |
| TC-UC11-03 | Xóa kiểm danh sách rỗng | 🔴 | ☐ |
| TC-UC11-04, 06 | Bỏ lọc `isAvailable` | 🔴 | ☐ |
| TC-UC11-05 | Xóa `publishOrderCreated` | 🔴 | ☐ |
| TC-UC11-07 | Bỏ lọc `nguoiDungId` | 🔴 | ☐ |
| TC-UC12-01 | Bỏ `isTableAvailable` | 🔴 | ☐ |
| TC-UC13-01 | Thêm `PENDING` vào cho phép từ `PREPARING` | 🔴 | ☐ |
| TC-UC13-03 | Xóa ghi lịch sử | 🔴 | ☐ |
| TC-UC13-04 | Xóa `publishOrderUpdated` | 🔴 | ☐ |
| TC-UC14-01 | Bỏ kiểm `CHECKED_IN` | 🔴 | ☐ |
| TC-UC14-04 | Bỏ kiểm đã ghi nợ | 🔴 | ☐ |
| Nhóm A | Code hiện tại | 🔴 | ☐ |

**Red Gate Evidence:** Log `07_Reports/red-gate/EIS-G2-POS-TDD-001.log`

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [ ] `EIS-G2-POS-IMP-001` đã review; BA xác nhận L4, L5, L6 của TDS
- [ ] CORE Chặng 0 đã merge
- [ ] Với TC-UC14-05: M2 Chặng M2-5 đã merge

### Exit Criteria (DoD)

- [ ] `.\mvnw.cmd -Dtest="DonMon*Test,DatBan*Test,MonAn*Test" test` xanh
- [ ] `ChargeToRoomFlowIT`, `DatBanConcurrencyIT` xanh
- [ ] Coverage ≥ 80% dòng `DonMonServiceImpl`, `DatBanServiceImpl`
- [ ] Toàn bộ 16 mutation check có bằng chứng

**Exit Criteria bổ sung — CASE 2.0:** Red Gate · `test-compile` sạch · không có `static` không `final` · Oracle comment.

---

## 7. Rollback Plan

```powershell
git revert <commit-hash>
```

> Không cần khôi phục DB vì M3 không đổi schema.

---

## 8. CASE 2.0 Anti-Pattern Detection

| AP-ID | Anti-Pattern | Check | Gate |
|---|---|---|---|
| AP-AI-001 | Unconstrained Generation | ☑ Mọi TC có Oracle | G-0 |
| AP-AI-002 | Green-from-Birth | ☐ 16 TC nhóm B chờ mutation | G-2 ★ |
| AP-AI-003 | Implicit Decision | ☑ ADR-008 cho khóa bàn | G-1 |
| AP-AI-004 | Layer Violation | ☑ | G-4 |
| AP-AI-005 | Hallucinated Contract | ☑ Builder, projection, `resolveDatPhongId` đã đối chiếu code | G-3 |

| AP detected | TC ID | Mô tả | Fix action | Fixed? |
|---|---|---|---|---|
| AP-AI-005 (đã xử lý) | TC-UC14-01 | Bản nháp stub thừa `entityManager.getReference` | Đã xóa sau khi đọc `resolveDatPhongId()` | ☑ |

---

## 9. Đề xuất bổ sung RTM

| Mã mới | UC | BR / Nguồn | Mô tả |
|---|---|---|---|
| TC-UC11-06 | UC11 | BR-BIZ-30 | Từ chối món hết |
| TC-UC11-07 | UC11 | BR-LEGAL-06 | IDOR booking |
| TC-UC11-08 | UC11 | UC11 bước 8 | Thời gian dự kiến |
| TC-UC12-03 | UC12 | BR12-1 | Không quá khứ |
| TC-UC12-04 | UC12 | BR-BIZ-26, ADR-008 | Đồng thời, giờ chồng |
| TC-UC12-05 | UC12 | BR-LEGAL-06 | Quyền hủy |
| TC-UC12-06 | UC12 | UC12 Actor | Khách vãng lai |
| TC-UC13-05 | UC13 | UC13 Flow | Khách hủy |
| TC-UC13-06 | UC13 | BR-BIZ-25 | Void |
| TC-UC14-04…10 | UC14 | TDS §2.4 | Như mô tả ở mục 4.4 |

---

*TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol.*
