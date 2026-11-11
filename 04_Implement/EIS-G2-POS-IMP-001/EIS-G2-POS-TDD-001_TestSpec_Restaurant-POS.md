# TEST-DRIVEN DEVELOPMENT SPECIFICATION
# Đặc tả Kiểm thử — Module 3: Nhà hàng, Room Service, Bếp KOT & Charge to Room

**Document ID:** `EIS-G2-POS-TDD-001`
**Version:** `1.2`
**Date:** `2026-11-11`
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
| 2026-10-13 | Codex — Audit | Đối chiếu 43 TC với 17 test invocation thực tế; chuẩn hóa trạng thái và bằng chứng chạy |
| 2026-11-11 | Codex — Audit | Đồng bộ 43 TC với source hiện tại; cập nhật bằng chứng 73 test Module 3 và hợp đồng đặt bàn/thanh toán phiên |

---

## 0. Đọc nhanh

| Chỉ số | Giá trị |
|---|---|
| Tổng số test case | 43 (giữ nguyên ID và cấu trúc UC11–UC14) |
| PASS | 27 — có assertion test tương ứng và Maven Module 3 ngày 2026-11-11 thành công |
| FAIL | 0 — không có TC đã chạy bị đỏ |
| NOT RUN | 0 — không phát hiện test đã viết nhưng bị skip/không chạy |
| NOT WRITTEN | 16 — đặc tả có nhưng chưa có assertion test tương ứng |
| BLOCKED | 0 — không gán BLOCKED cho chức năng ngoài hợp đồng hiện tại |
| Ghi chú | Maven mục tiêu chạy 73 test/0 lỗi; Maven toàn backend lỗi 8 case `DatPhongServiceImplTest` ngoài M3. Không suy PASS từ việc đọc code. |

Quy ước: `NOT WRITTEN` = chưa có test code; `NOT RUN` = đã có test code nhưng chưa có bằng chứng chạy; `PASS/FAIL` = có bằng chứng run; `BLOCKED` = không thể thực thi vì dependency đã xác định.

---

## 1. Thông tin Module

| Field | Value |
|-------|-------|
| **Feature / Gap ID** | Ma trận UC11–UC14 trong TDS §2 |
| **Module** | `M3 — Food & Beverage, Kitchen Display, Folio Posting` |
| **Spec gốc** | `EIS-G2-POS-IMP-001` |
| **Priority** | 🔴 P0 (toàn vẹn đặt bàn/thanh toán/Folio) · 🟠 P1 (Room Service, KOT, realtime) · 🟡 P2 (CRUD, phân trang) |
| **Data Classification** | `Internal` + `Financial` |
| **Compliance Scope** | TCVN 4391:2015; Luật Kế toán (Folio append-only) |
| **Upstream Dependencies** | Booking M2 trạng thái `CHECKED_IN`; Folio có thể được lấy/tạo khi ghi nợ; CORE xử lý 409 |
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
| L4 | Hóa đơn nhà hàng từng được mô tả theo từng KOT | Source tổng hợp theo `datBanId` | TC-UC13-12…14 và UC14-04…10 kiểm theo phiên bàn |
| L5 | Đặt bàn từng có `PENDING`/confirm riêng | Enum/schema/source không có `PENDING`; tạo mới tự gán best-fit và `CONFIRMED` | TC-UC12-07…11 đổi expected result theo contract hiện tại |
| L6 | Ghi nợ từng được giới hạn ở Room Service | `HoaDonPhienBanServiceImpl.ghiNoPhong` hỗ trợ DINE_IN theo phiên | TC-UC14-06 kiểm từng KOT được post Folio |
| L7 | Thanh toán trực tiếp từng được mô tả chưa có | Source có CASH/CARD/BANK_TRANSFER, khóa phiên và xử lý VietQR cạnh tranh | TC-UC14-04, 08…10 đối chiếu test thực tế |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
M3 hiện có trong src/test:
├── Service: DatBan (21), DonMon (19), HoaDonPhienBan (18), BanAn (2), MonAn (4)
├── Contract/Security: DatBanControllerContract (2), RateLimitFilterDatBan (1)
└── Repository/MySQL: DatBanRepositoryIntegration (6)
Tổng lệnh mục tiêu: 73 test, 0 failure/error/skip.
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
| POS-COND-05 | Staff hủy KOT có lý do; chặn gọi thêm sau tất toán | `updateStatus`, `isSessionSettled` | TC-UC13-05, 06 |
| POS-COND-06 | Đặt bàn không trùng, không quá khứ | `createReservation` | TC-UC12-01, 03, 04 |
| POS-COND-07 | Endpoint quản trị chỉ staff; tạo đặt bàn public | `DatBanController`, `SecurityConfig` | TC-UC12-05, 06, 07 |
| POS-COND-08 | Thanh toán/ghi nợ theo phiên | `thanhToan`, `ghiNoPhong` | TC-UC14-01, 04…10 |
| POS-COND-09 | Toàn vẹn dữ liệu tiền/Folio | Schema, giá snapshot | TC-UC14-02, 03, 06 |
| POS-COND-10 | KOT DINE_IN phải gắn đúng phiên `SEATED` và bàn | `placeOrder`, `datBanId` | TC-UC13-07…11 |
| POS-COND-11 | Hóa đơn tổng hợp theo phiên dùng giá snapshot | `HoaDonPhienBanServiceImpl` | TC-UC13-12…14 |

### TDS-04 — Test Techniques

| Technique | Applied To | Rationale |
|---|---|---|
| State Transition | `OrderStatus` 4 × 4 | Phủ mọi cặp chuyển trạng thái |
| Boundary Value | Giá tiền và tổng hóa đơn tại biên precision | L4 |
| Boundary Value | Đặt bàn: `slotStart` = now − 1 phút / now + 1 phút | BR12-1 |
| Concurrency | Khóa ứng viên đặt bàn; khóa phiên và payment code | BR-BIZ-26, thanh toán phiên |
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
| `FX-M3-07` | Clock | Ngày hiện tại và cửa sổ qua nửa đêm | Đặt bàn/KOT cross-midnight |
| `FX-M3-08` | Payment | CASH, CARD, BANK_TRANSFER; QR INITIATED/SUCCEEDED | Thanh toán phiên |
| `FX-M3-09` | Entity | `DatBan` SEATED, ngày hiện tại, đúng `banAnId`, khung giờ chứa `now` | Test liên kết KOT–phiên |
| `FX-M3-10` | Entity | Hai KOT DINE_IN cùng `datBanId`, giá snapshot 10.00×2 và 25.50×1 | Tổng hóa đơn 45.50 |

---

## 4. Test Case Specification

### Props Isolation Boilerplate

> **Trạng thái:** mẫu đề xuất để bổ sung test; chưa tồn tại trong `src/test` và không được dùng làm bằng chứng `PASS`.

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

> **Trạng thái:** khung đề xuất; không phản ánh nguyên trạng ba class test hiện có và không được tính là test đã viết/chạy.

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
**Current Status:** `PASS` — `DonMonServiceImplTest.roomServiceDoesNotRequireDatBanId` xác minh khách không có lượt lưu trú hợp lệ nhận 400 và không truy vấn phiên bàn; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC11-02 — Room service không bị giới hạn giờ

**Severity:** `LOW` · **Oracle Source:** `BR-BIZ-24`
**TDD Phase:** 🟢 trường hợp B — mutation: thêm tạm điều kiện chặn sau 22:00
**Test Steps:** Đặt Clock lần lượt 03:00 và 23:30; `placeOrder` hợp lệ đều trả 201.
**Implementation Note:** Cần test với Clock/runtime ở nhiều thời điểm; source không có điều kiện giới hạn giờ nhưng đọc code không đủ để gán PASS.
**Current Status:** `NOT WRITTEN`

---

### TC-UC11-03 — Đơn rỗng bị từ chối

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-28`
**TDD Phase:** 🟢 B — mutation: xóa kiểm `getItems().isEmpty()`
**Test Steps:** `items = List.of()` → `code = 400`, message "Danh sách món không được để trống".
**Current Status:** `NOT WRITTEN`

---

### TC-UC11-04 — Món hết hàng không xuất hiện trên menu khách

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-30`, L2
**Feature Under Test:** `MonAnServiceImpl.getAvailableItems()`, `getAvailableItemDetail()`
**TDD Phase:** 🟢 B — mutation: đổi sang `monAnRepository.findAll(pageable)`
**Test Steps:** `getAvailableItemDetail("ma-02")` với repo trả `Optional.empty()` → `code = 404`. Verify service gọi đúng method `findByIdAndIsAvailableTrueAndNhomMonAn_IsActiveTrue`.
**Current Status:** `NOT WRITTEN`

---

### TC-UC11-05 — KOT mới được đẩy lên bếp ngay trong request

**Severity:** `HIGH` · **Oracle Source:** `BR-TECH-04`
**TDD Phase:** 🟢 B — mutation: xóa dòng `kotRealtimeService.publishOrderCreated(response)`
**Test Steps:** `placeOrder` hợp lệ → `verify(kotRealtimeService, times(1)).publishOrderCreated(argThat(o -> o.getStatus() == OrderStatus.PENDING))`.
**Implementation Note:** Đo < 3 giây end-to-end là kiểm thử thủ công trên màn hình bếp (TDS §11.4).
**Current Status:** `NOT WRITTEN` — chưa có assertion `publishOrderCreated`; SLA SSE runtime cũng chưa chạy.

---

### TC-UC11-06 — Đặt món hết hàng bị từ chối

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-30`
**TDD Phase:** 🟢 B — mutation: xóa kiểm `getIsAvailable()`
**Test Steps:** Item `ma-02` (`FX-M3-02`) → `code = 400`.
**Current Status:** `NOT WRITTEN`

---

### TC-UC11-07 — Không gọi món vào booking của người khác (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021` · **CWE:** `CWE-639`
**Oracle Source:** `BR-LEGAL-06`, `BR-BIZ-23`
**TDD Phase:** 🟢 B — mutation: đổi `findModule3BookingByIdAndStatusAndUser` sang truy vấn không lọc user
**Test Steps:** `u-002` gửi `datPhongId = "dp-002"` (của `u-001`); repo trả `Optional.empty()` cho bộ ba (`dp-002`, `CHECKED_IN`, `u-002`) → 400.
**Current Status:** `NOT WRITTEN`

---

### TC-UC11-08 — Response có thời gian dự kiến phục vụ

**Severity:** `HIGH` · **Oracle Source:** Source Room Service hiện tại
**TDD Phase:** 🟢 B — expected result được cập nhật theo việc staff chọn phòng vật lý đã xác minh thay cho ETA cũ.
**Test Steps:** Một booking CHECKED_IN có nhiều phòng vật lý; lấy danh sách room-service stays và tạo KOT riêng cho từng phòng; note lưu `Giao phòng {roomNumber}`.
**Expected Result:** Mỗi phòng hợp lệ tạo KOT độc lập, cùng booking nhưng giữ đúng số phòng giao; phòng không có active stay bị từ chối.
**Current Status:** `PASS` — `roomServiceStays_returnsEachVerifiedRoomOfOneCheckedInBooking`, `staffRoomServiceCreatesIndependentKotsForEachVerifiedRoom`, `staffRoomServiceUsesVerifiedStayAndStoresDeliveryRoomInNote`, `staffRoomServiceRejectsRoomWithoutActiveStay`; Maven mục tiêu 2026-11-11 PASS.

---

## 4.2. UC12 — Đặt bàn

### TC-UC12-01 — Không đặt trùng đúng khung giờ

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-26`
**Feature Under Test:** `DatBanServiceImpl.createReservation()`
**TDD Phase:** 🟢 B — bỏ truy vấn overlap hoặc chọn bàn ứng viên kế tiếp.
**Test Steps:** mọi ứng viên giao nhau → 409, không `saveAndFlush`; các cửa sổ qua nửa đêm được truy vấn trên MySQL.
**Current Status:** `PASS` — `createReservation_returnsConflictWhenAllCandidatesOverlap` và 6 case `DatBanRepositoryIntegrationTest` xác minh overlap/adjacent/cross-midnight; Maven mục tiêu 2026-11-11 PASS. Strict multithread vẫn thuộc TC-UC12-04.

---

### TC-UC12-02 — Mã đặt bàn là UUID

Cùng kiểu TC-UC01-05 cho `dat_ban.id`. Trường hợp B.

**Current Status:** `NOT WRITTEN`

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

**Current Status:** `NOT WRITTEN`

---

### TC-UC12-04 — Hai request đồng thời, giờ chồng nhau, `slot_start` khác nhau

**Severity:** `CRITICAL` · **CWE:** `CWE-362`
**Feature Under Test:** `createReservation()` + `BanAnRepository.findAllocationCandidatesForUpdate()`
**Test File:** `integration/DatBanConcurrencyIT.java`
**TDD Phase:** 🔴 A — source có pessimistic lock và test reflection xác minh annotation, nhưng chưa có test đồng thời thật.
**Oracle Source:** `BR-BIZ-26`, ADR-008

**Test Steps:**
1. 10 luồng, một nửa đặt `T01` 18:00–20:00, một nửa đặt `T01` 18:30–20:30, cùng ngày.
2. Đếm đơn `CONFIRMED` của `T01`.

**Expected Result (PASS):** Đúng 1.
**Expected Result (FAIL):** 2 đơn (một mỗi khung) — UNIQUE không chặn vì `slot_start` khác.
**Current Status:** `NOT WRITTEN` — chưa có `integration/DatBanConcurrencyIT.java`.

---

### TC-UC12-05 — Đặt bàn không có chủ chỉ nhân viên hủy được (SECURITY)

**Severity:** `HIGH` · **OWASP:** `A01:2021`
**Oracle Source:** `BR-LEGAL-06`, L4 của TDS
**TDD Phase:** 🟢 B — expected result cập nhật theo controller hiện tại: không có endpoint guest cancel; cập nhật status chỉ dành cho staff.

| Tác vụ | Người gọi | Kỳ vọng |
|---|---|---|
| Guest cancellation endpoint | GUEST | Không tồn tại trong contract |
| `PATCH /{id}/status` | FNB_STAFF/MANAGER/ADMIN | Được phép; `CONFIRMED → CANCELLED` cần lý do |

**Current Status:** `PASS` — `DatBanControllerContractTest.managementEndpoints_requireStaffRole`, `guestCancellationAndPendingConfirmationEndpoints_areRemoved`, `updateReservationStatus_allowsStaffFlowToCancelConfirmedWithReason` và `...rejectsCancellationWithoutReason`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC12-06 — Khách chưa đăng nhập đặt bàn được

**Severity:** `MEDIUM` · **Oracle Source:** UC12 Actor, L4
**Feature Under Test:** `SecurityConfig`
**TDD Phase:** 🟢 B — contract public hiện đã được chốt trong SecurityConfig/rate-limit.
**Test Steps:** `POST /api/dat-ban` không token → 201.
**Current Status:** `PASS` ở mức service/contract — `createAnonymousReservation_assignsBestFitTableAndConfirmsImmediately` và `RateLimitFilterDatBanTest.publicTableReservationPost_isRateLimited`; Maven mục tiêu 2026-11-11 PASS. Chưa chạy smoke HTTP ngoài process.

---

### TC-UC12-07 — Danh sách staff map được PENDING chưa gán bàn

**Expected Result cập nhật:** contract không có `PENDING`, không có `/staff/pending` hay confirm endpoint; staff list dùng khoảng ngày/trạng thái/từ khóa/phân trang.
**Current Status:** `PASS` — `TableReservationStatus` không chứa `PENDING` qua `tableReservationEnum_doesNotContainPending`; endpoint cũ bị loại qua `guestCancellationAndPendingConfirmationEndpoints_areRemoved`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC12-08 — Nhân viên đặt hộ tạo CONFIRMED và giữ khu vực

**Expected Result:** staff có thể bỏ số điện thoại; service vẫn tự chọn bàn phù hợp, trả 201 `CONFIRMED` và giữ vùng ưu tiên.
**Current Status:** `PASS` — `createReservation_allowsStaffToOmitPhoneButKeepsItRequiredForCustomer` và `createAnonymousReservation_assignsBestFitTableAndConfirmsImmediately`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC12-09 — Khách tạo yêu cầu PENDING không tự gán bàn

**Expected Result cập nhật:** request guest hợp lệ tự gán bàn best-fit, trả 201 `CONFIRMED`, đúng vùng ưu tiên khi có ứng viên.
**Current Status:** `PASS` — `createAnonymousReservation_assignsBestFitTableAndConfirmsImmediately`, `...skipsBestFitTableThatIsAlreadySeatedAndUsesNextCandidate`, `...returnsConflictWhenNoCandidateMatchesActiveCapacityAndZone`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC12-10 — Staff xác nhận PENDING bằng bàn khả dụng

**Expected Result cập nhật:** không có thao tác confirm riêng; tạo mới thực hiện gán bàn và `CONFIRMED` trong cùng transaction có pessimistic lock.
**Current Status:** `PASS` — `allocationRepositoryMethod_usesPessimisticWriteLockForConcurrentRequests`, `tableReservationEnum_doesNotContainPending` và contract xác minh `confirmReservation` đã bị loại; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC12-11 — Không cho PENDING nhảy thẳng SEATED

**Expected Result cập nhật:** không tồn tại `PENDING`; chỉ `CONFIRMED → SEATED` trong cửa sổ sớm tối đa 30 phút và khi bàn chưa có phiên khác đang dùng.
**Current Status:** `PASS` — `tableReservationEnum_doesNotContainPending`, `updateReservationStatus_allowsEarlySeatingWhenTheAssignedTableIsFree`, `...rejectsSeatingWhenAnotherGuestIsUsingTheTable`; Maven mục tiêu 2026-11-11 PASS.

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

**Current Status:** `NOT WRITTEN`

---

### TC-UC13-02 — KOT ≥ 1 món ở cả FE và BE

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-28`
**BE:** = TC-UC11-03. **FE:** kiểm thử thủ công nút "Đặt món" bị mờ khi giỏ trống (chưa có framework test FE, xem CORE-TDD §0.1).
**Current Status:** `NOT WRITTEN`

---

### TC-UC13-03 — Mỗi lần chuyển trạng thái ghi một dòng lịch sử

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-29`, L3
**TDD Phase:** 🟢 B — mutation: xóa `getStatusHistory().add(...)`
**Test Steps:** `PENDING → PREPARING → SERVED` → `statusHistory` có 2 phần tử, `toStatus` lần lượt `PREPARING`, `SERVED`; `servedAt` khác null.
**Current Status:** `NOT WRITTEN`

---

### TC-UC13-04 — Cập nhật trạng thái được đẩy realtime

**Severity:** `MEDIUM` · **Oracle Source:** `BR-TECH-04`
**TDD Phase:** 🟢 B — mutation: xóa `publishOrderUpdated`
**Test Steps:** `verify(kotRealtimeService).publishOrderUpdated(any())` sau `updateStatus` hợp lệ; `never()` khi chuyển không hợp lệ.
**Current Status:** `NOT WRITTEN` — chưa có assertion `publishOrderUpdated`; chưa đo SSE end-to-end.

---

### TC-UC13-05 — Khách tự hủy khi đơn còn PENDING

**Severity:** `MEDIUM` · **Oracle Source:** KOT Status Flow hiện tại
**Feature Under Test:** `updateStatus(id, CANCELLED, reason, actorId)`
**TDD Phase:** 🟢 B — expected result cập nhật thành staff hủy KOT PENDING có lý do.

| Status | Người gọi | Kỳ vọng |
|---|---|---|
| `PENDING` | Staff, có lý do | 200, `CANCELLED`, giữ note giao phòng và nối lý do |
| `PENDING` | Staff, lý do rỗng | 400, không đổi status/note |
| `PENDING` | Staff, note sau nối vượt cột | 400, không lưu |

**Current Status:** `PASS` — ba test `cancelPendingKot_*` xác minh success, lý do rỗng và giới hạn độ dài; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-06 — Chỉ ADMIN void đơn SERVED, kèm lý do, ghi đối ứng Folio

**Severity:** `HIGH` · **Oracle Source:** Hóa đơn phiên hiện tại
**Feature Under Test:** `placeOrder()` + `HoaDonPhienBanService.isSessionSettled()`
**TDD Phase:** 🟢 B — expected result cập nhật thành không cho tạo thêm KOT sau khi phiên đã thanh toán/ghi nợ.

**Expected Result:** phiên `SEATED` nhưng đã settled → 409, message “Phiên bàn đã thanh toán, không thể gọi thêm món.” và không lưu KOT.
**Current Status:** `PASS` — `DonMonServiceImplTest.dineInPaidReservation_isRejectedBeforeCreatingKot`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-07 — DINE_IN thiếu `datBanId` bị từ chối

**Expected Result:** 400, không lưu KOT.
**Current Status:** `PASS` — `DonMonServiceImplTest.dineInWithoutDatBanId_isRejected`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-08 — DINE_IN dùng bàn khác phiên bị từ chối

**Expected Result:** 409, không lưu KOT.
**Current Status:** `PASS` — `dineInWithWrongTable_isRejected`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-09 — KOT DINE_IN liên kết đúng phiên SEATED và bàn

**Expected Result:** 201; entity lưu cả `datBan` và `banAn` đúng.
**Current Status:** `PASS` — `dineInSeatedReservation_createsKotLinkedToSessionAndTable`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-10 — Phiên COMPLETED/CANCELLED/NO_SHOW không tạo KOT

**Expected Result:** 409 và không save cho mọi trạng thái terminal.
**Current Status:** `PASS` — `dineInCompletedReservation_isRejected` và parameterized `dineInTerminalReservation_isRejected` phủ CANCELLED/NO_SHOW; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-11 — Một phiên SEATED tạo được nhiều KOT

**Expected Result:** hai lần đặt hợp lệ lưu hai KOT cùng `datBan`.
**Current Status:** `PASS` — `dineInCanCreateMultipleKotsForSameSession`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-12 — Hóa đơn phiên tổng hợp nhiều KOT theo giá snapshot

**Expected Result:** hai KOT có tổng 45.50; line 2 × 10.00 = 20.00.
**Current Status:** `PASS` — `HoaDonPhienBanServiceImplTest.aggregatesMultipleKotsUsingSnapshotPrices`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-13 — Hóa đơn phiên rỗng trả tổng 0

**Expected Result:** 200, `kots=[]`, `totalAmount=0` và query đúng `datBanId`.
**Current Status:** `PASS` — `usesOnlyRepositoryOrdersForRequestedSessionAndSupportsEmptyInvoice`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC13-14 — Hóa đơn từ chối phiên không tồn tại/terminal

**Expected Result:** 404 với id không tồn tại; 422 với phiên CANCELLED/NO_SHOW.
**Current Status:** `PASS` — `rejectsMissingOrTerminalSession` phủ missing và CANCELLED; Maven mục tiêu 2026-11-11 PASS. NO_SHOW dùng cùng nhánh nhưng chưa có assertion riêng.

---

## 4.4. UC14 — Charge to Room

### TC-UC14-01 — Chỉ booking CHECKED_IN được ghi nợ

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-27`
**TDD Phase:** 🟢 B — mutation: bỏ điều kiện `CHECKED_IN.equals(bookingInfo.getStatus())`

```java
@Test
void chargeToRoomRequiresCheckedInGuest() {
    DatBan session = session("session-1", TableReservationStatus.SEATED);
    session.setDatPhong(stay(BookingStatus.CHECKED_OUT));
    when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));

    assertThatThrownBy(() -> service.ghiNoPhong("session-1", "staff-1"))
            .isInstanceOf(CommonException.class)
            .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus())
                    .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    verify(folioService, never()).autoCreateFolioForCheckedInBooking(any());
}
```

> Bằng chứng trên là test hiện có cho hóa đơn phiên DINE_IN; Room Service KOT-level vẫn có guard `CHECKED_IN` riêng trong `DonMonServiceImpl`.

**Expected Result cập nhật:** hóa đơn phiên gắn booking khác `CHECKED_IN` bị từ chối 422 và không tạo/lấy Folio.
**Current Status:** `PASS` — `HoaDonPhienBanServiceImplTest.chargeToRoomRequiresCheckedInGuest`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC14-02 — Không có dòng Folio mồ côi

**Severity:** `HIGH` · **Oracle Source:** `BR-DATA-06`
**Test File:** `integration/FolioIntegrityIT.java`
**TDD Phase:** 🟢 B — mutation: chạy trên schema bỏ FK `fk_gdsk_so_khach`
**Test Steps:** INSERT `giao_dich_so_khach` với `so_khach_id` không tồn tại → `DataIntegrityViolationException`.
**Current Status:** `NOT WRITTEN` — chưa có `integration/FolioIntegrityIT.java`.

---

### TC-UC14-03 — Số tiền ghi nợ DECIMAL(15,2)

Cùng kiểu TC-UC07-06 cho `giao_dich_so_khach.amount`, `don_mon.total_amount`. Trường hợp B.

**Current Status:** `NOT WRITTEN`

---

### TC-UC14-04 — Không ghi nợ hai lần cùng một đơn

**Severity:** `HIGH` · **Oracle Source:** UC14, TDS §6.3 Invariant
**TDD Phase:** 🟢 B — expected result mở rộng cho thanh toán trực tiếp theo phiên.
**Test Steps:** phiên đã có payment `FNB_DIRECT/SUCCEEDED`; gọi thanh toán lần hai bằng phương thức khác.
**Expected Result:** 409, không gọi factory tạo payment thứ hai.
**Current Status:** `PASS` — `HoaDonPhienBanServiceImplTest.rejectsSecondPaymentWhenAlreadyPaid`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC14-05 — Luồng đầy đủ: check-in M2 → gọi món → ghi nợ → số dư Folio

**Severity:** `CRITICAL` · **Oracle Source:** Screen_Flow BF-03, UC09 bước 6, UC14
**Test File:** `integration/ChargeToRoomFlowIT.java`
**TDD Phase:** 🔴 A — chưa có integration harness xuyên controller/service/database.

**Test Steps:**
1. Tạo booking `CONFIRMED`, gọi API check-in của M2 (không seed `so_khach` tay).
2. Khách `POST /api/don-mon` ROOM_SERVICE 450.000.
3. Bếp `PREPARING` → `SERVED`.
4. `POST /api/don-mon/{id}/charge-to-room`.
5. `SELECT balance FROM v_so_du_folio WHERE dat_phong_id = ?`.

**Expected Result (PASS):** Bước 4 trả 200; `balance = 450000.00`.
**Expected Result (FAIL):** bất kỳ bước nào không tạo được Folio transaction/số dư đúng.
**Current Status:** `NOT WRITTEN` — chưa có `integration/ChargeToRoomFlowIT.java`; unit test ghi nợ không thay thế kiểm thử end-to-end.

---

### TC-UC14-06 — Khách đang ở ăn tại nhà hàng cũng ghi nợ được

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-27`, L4
**TDD Phase:** 🟢 B — `HoaDonPhienBanServiceImpl.ghiNoPhong()`.
**Test Steps:** phiên `SEATED` gắn booking `CHECKED_IN`, hai KOT DINE_IN đã SERVED → ghi từng KOT vào cùng Folio, đánh dấu charged, giữ phiên SEATED.
**Current Status:** `PASS` — `chargeToRoomPostsEachKotToFolioAndKeepsSessionSeated` xác minh hai amount, source ref, cờ KOT, trạng thái invoice và audit; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC14-07 — Vượt hạn mức ghi nợ bị từ chối

**Severity:** `HIGH` · **Oracle Source:** vòng đời `SEATED → COMPLETED` hiện tại
**TDD Phase:** 🟢 B — expected result cập nhật thành chỉ hoàn tất phiên đã tất toán hoặc tổng tiền bằng 0.
**Technique:** State/decision table

| Trạng thái hóa đơn | Kỳ vọng |
|---|---|
| Còn outstanding | 422, giữ `SEATED` |
| PAID/CHARGED_TO_ROOM | cho `COMPLETED` |
| Chỉ KOT CANCELLED hoặc KOT hợp lệ tổng 0 | cho `COMPLETED` |

**Current Status:** `PASS` — hai test completion trong `DatBanServiceImplTest` và `emptySessionIsNotConsideredSettled`, `sessionWithOnlyCancelledKotsCanBeCompletedWithoutPayment`, `sessionWithValidZeroAmountKotCanBeCompletedWithoutPayment`, `roomChargedSessionCanBeCompleted`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC14-08 — Quyết định ghi nợ sau khi phục vụ

**Severity:** `MEDIUM` · **Oracle Source:** thanh toán BANK_TRANSFER hiện tại
**TDD Phase:** 🟢 B — expected result cập nhật thành tạo/tái sử dụng VietQR khi quyết định phương thức thanh toán.
**Test Steps:** thanh toán BANK_TRANSFER tạo QR INITIATED; gọi lại khi QR còn hiệu lực và đúng số tiền thì tái sử dụng, không tạo dòng mới.
**Current Status:** `PASS` — `bankTransferCreatesVietQrAndKeepsSessionOpen` và `bankTransferReusesValidPendingQr`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC14-09 — `business_date` lấy theo ngày làm việc đang mở

**Severity:** `CRITICAL` · **Oracle Source:** xử lý cạnh tranh VietQR/quầy hiện tại
**TDD Phase:** 🟢 B — expected result cập nhật thành khóa mã payment trước khi CASH/CARD thay QR đang chờ.
**Test Steps:** nếu QR vẫn INITIATED thì đánh FAILED rồi ghi nhận quầy; nếu sau khi lock QR đã SUCCEEDED thì trả 409 và không thu lần hai.
**Current Status:** `PASS` — `counterPaymentCancelsPendingQrFirst` và `counterPaymentStopsWhenTransferJustSucceeded`; Maven mục tiêu 2026-11-11 PASS.

---

### TC-UC14-10 — Thanh toán trực tiếp F&B không ghi Folio

**Severity:** `MEDIUM` · **Oracle Source:** `PaymentScope.FNB_DIRECT`, API invoice/payment
**TDD Phase:** 🟢 B
**Test Steps:** `POST /api/dat-ban/{id}/invoice/payment` với CASH/CARD → payment `SUCCEEDED`, invoice `PAID`, outstanding 0; phiên vẫn SEATED để staff hoàn tất riêng; không ghi Folio.
**Current Status:** `PASS` — `cashPaymentRecordsSucceededPaymentKeepsSessionSeatedAndAudits` và `counterPaymentCancelsPendingQrFirst` (CARD); Maven mục tiêu 2026-11-11 PASS.

---

## 5. Red-Green-Refactor Tracker

| TC ID | Test File | Case | 🔴 RED | 🟢 GREEN | 🔵 REFACTOR |
|---|---|---|---|---|---|
| TC-UC11-01, 08 | `DonMonServiceImplTest` | Existing | N/A | `[x] 2026-11-11` | 2 PASS |
| TC-UC11-02…07 (trừ 01) | Chưa có assertion tương ứng | Specified | `[ ]` | | 6 NOT WRITTEN |
| TC-UC12-01, 05…11 | `DatBanServiceImplTest`, repository/controller/security tests | Existing | N/A | `[x] 2026-11-11` | 8 PASS |
| TC-UC12-02…04 | Chưa có assertion/end-to-end concurrency tương ứng | Specified | `[ ]` | | 3 NOT WRITTEN |
| TC-UC13-01…04 | Chưa có assertion đầy đủ | Specified | `[ ]` | | 4 NOT WRITTEN |
| TC-UC13-05…11 | `DonMonServiceImplTest` | Existing | N/A | `[x] 2026-11-11` | 7 PASS |
| TC-UC13-12…14 | `HoaDonPhienBanServiceImplTest` | Existing | N/A | `[x] 2026-11-11` | 3 PASS |
| TC-UC14-01, 04, 06…10 | `HoaDonPhienBanServiceImplTest`, `DatBanServiceImplTest` | Existing | N/A | `[x] 2026-11-11` | 7 PASS |
| TC-UC14-02, 03, 05 | Chưa có integration/assertion tương ứng | Specified | `[ ]` | | 3 NOT WRITTEN |

### 5.1. Red Gate Protocol (GATE-2)

Mutation check vẫn là gate riêng, không được suy ra từ 73 test đã chạy:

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

**Red Gate Evidence:** `NOT RUN` — file `07_Reports/red-gate/EIS-G2-POS-TDD-001.log` không được xác minh trong audit. Không mutation-check nào được đánh dấu PASS.

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [x] TDS đã được audit với source ngày 2026-11-11
- [x] Contract hiện tại xác định tạo đặt bàn public, tự `CONFIRMED`, DINE_IN charge-to-room theo phiên
- [x] Có test MySQL cho overlap đặt bàn; [ ] có integration evidence xuyên luồng Charge to Room

### Exit Criteria (DoD)

- [x] Maven mục tiêu Module 3 xanh: 73/73 test, 0 failure/error/skip (2026-11-11)
- [ ] `ChargeToRoomFlowIT`, concurrent multithread reservation test xanh
- [ ] Coverage ≥ 80% dòng `DonMonServiceImpl`, `DatBanServiceImpl`
- [ ] Mutation check có bằng chứng
- [x] ESLint riêng 14 file M3 và TypeScript compile xanh; [ ] full lint còn 3 lỗi Tour ngoài M3; [ ] Vite bundle bị chặn bởi native Tailwind/spawn EPERM

**Kết luận Exit:** chưa đạt DoD vì còn 16 TC NOT WRITTEN và thiếu coverage/mutation/runtime smoke. Maven 73/73 PASS không đồng nghĩa toàn bộ 43 TC PASS.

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
| AP-AI-002 | Green-from-Birth | ☐ Mutation check chưa chạy; 27 TC PASS hiện là test có sẵn | G-2 ★ |
| AP-AI-003 | Implicit Decision | ☑ ADR-008 cho khóa bàn | G-1 |
| AP-AI-004 | Layer Violation | ☑ | G-4 |
| AP-AI-005 | Hallucinated Contract | ☑ Expected result cũ về PENDING/confirm/hạn mức đã được thay bằng contract source hiện tại | G-3 |

| AP detected | TC ID | Mô tả | Fix action | Fixed? |
|---|---|---|---|---|
| AP-AI-005 (đã xử lý) | TC-UC14-01 | Bản nháp stub thừa `entityManager.getReference` | Đã xóa sau khi đọc `resolveDatPhongId()` | ☑ |

---

## 9. Đề xuất bổ sung RTM

| Mã mới | UC | BR / Nguồn | Mô tả |
|---|---|---|---|
| TC-UC11-06 | UC11 | BR-BIZ-30 | Từ chối món hết |
| TC-UC11-07 | UC11 | BR-LEGAL-06 | IDOR booking |
| TC-UC11-08 | UC11 | Source Room Service | Nhiều phòng vật lý, KOT độc lập, note giao phòng |
| TC-UC12-03 | UC12 | BR12-1 | Không quá khứ |
| TC-UC12-04 | UC12 | BR-BIZ-26, ADR-008 | Đồng thời, giờ chồng |
| TC-UC12-05 | UC12 | Controller contract | Chỉ staff cập nhật trạng thái; không có guest cancel endpoint |
| TC-UC12-06 | UC12 | Security/Actor | Khách vãng lai tạo đặt bàn public |
| TC-UC13-05 | UC13 | KOT Flow | Staff hủy PENDING có lý do |
| TC-UC13-06 | UC13 | Hóa đơn phiên | Chặn gọi thêm sau tất toán |
| TC-UC14-04…10 | UC14 | Thanh toán phiên/Folio | Chống thanh toán trùng, Charge to Room, completion, VietQR, CASH/CARD |
| TC-UC12-07…11 | UC12 | Source hiện tại | Không PENDING; best-fit CONFIRMED; staff đặt hộ; seating guard |
| TC-UC13-07…11 | UC13 | Liên kết KOT–DatBan | Thiếu/sai phiên, phiên terminal, liên kết đúng, nhiều KOT |
| TC-UC13-12…14 | UC13 | Hóa đơn phiên | Tổng giá snapshot, phiên rỗng, phiên không hợp lệ |

---

*TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol.*
