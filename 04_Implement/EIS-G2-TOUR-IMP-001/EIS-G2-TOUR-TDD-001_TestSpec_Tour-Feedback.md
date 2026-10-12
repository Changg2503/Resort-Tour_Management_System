# TEST-DRIVEN DEVELOPMENT SPECIFICATION
# Đặc tả Kiểm thử — Module 4: Tour du lịch, Manifest & Đánh giá

**Document ID:** `EIS-G2-TOUR-TDD-001`
**Version:** `1.0`
**Date:** `2026-09-30`
**Status:** `Draft`
**Standard:** ISO/IEC/IEEE 29119-3:2021
**Author:** `[Tên] — Backend Developer / Tester`
**Reviewed by:** `[ ] [Tech Lead] — Pending`
**DPO Sign-off:** `[ ] Pending` *(TC-UC17-02 về tối thiểu hóa dữ liệu manifest)*
**Approved by:** `[ ] Pending`
**Classification:** `Internal`
**Template:** [PHASE-4_Test-Spec.md](../../00_Policy/PHASE-4_Test-Spec.md)

**References:**
- [EIS-G2-TOUR-IMP-001](EIS-G2-TOUR-IMP-001_TDS_Tour-Feedback.md) — Technical Specification gốc
- [EIS-G2-CORE-TDD-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) — Khung test dùng chung
- UC15–UC19, Screen_Flow BF-04, Luật Du lịch 2017 Ch.VI

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên] | Khởi tạo — TDD cho UC15–UC19 |

---

## 0. Đọc nhanh

| Chỉ số | Giá trị |
|---|---|
| Tổng số test case | 34 |
| Trường hợp A (đỏ tự nhiên) | 15 |
| Trường hợp B (code đã đúng, cần mutation check) | 19 |
| Ưu tiên chạy đầu tiên | TC-UC17-03 (HDV xem khách mọi tour), TC-UC17-02 (manifest lộ email, QR) |

---

## 1. Thông tin Module

| Field | Value |
|-------|-------|
| **Feature / Gap ID** | `G1` … `G16` trong TDS §2 |
| **Module** | `M4 — Tour Reservation, Guide Operations, Review` |
| **Spec gốc** | `EIS-G2-TOUR-IMP-001` |
| **Priority** | 🔴 P0 (G9, G10) · 🟠 P1 (G2 timeout, G11 điểm danh) · 🟡 P2 (còn lại) |
| **Data Classification** | `PII` + `Financial` |
| **Compliance Scope** | Luật Du lịch 2017 Ch.VI; NĐ 356/2025 (tối thiểu hóa) |
| **Upstream Dependencies** | M2 Folio `OPEN` (TC-UC16-11); CORE |
| **Downstream Consumers** | M5 (dòng `TOUR` trong Folio) |

### 1.1. AI Generation Context (CASE 2.0)

| Field | Value |
|-------|-------|
| **AI Assisted?** | `Yes` |
| **Constraint Source** | `EIS-G2-TOUR-IMP-001 §17`, ADR-001, ADR-009 |
| **Constraints Injected** | C1 `reserveSeats`/`releaseSeats`; C2 HDV theo email; C3 DTO manifest tối thiểu; C4 QR qua `TourMapper`; C5 hằng số `STATUS_*`; C6 timeout |
| **Model** | `Claude — claude-fable-5-1` |
| **Trust Level** | `T2 → T3 (pending Red Gate)` |

---

## 2. Logic Issues Resolved

| # | Spec gốc | Thực tế | Fix áp dụng trong test |
|---|---|---|---|
| L1 | Review `PENDING_MODERATION` là trạng thái lưu | `is_visible` + `moderated_at`; hằng số chuỗi trong `DanhGiaServiceImpl` | Assert `isVisible`, `moderatedAt` |
| L2 | UC16 `CONFIRMED` ngay sau thanh toán | Admin xác nhận thủ công | Test luồng hiện tại; thanh toán online là TC-UC16-08 (A) |
| L3 | UC16 bắt đăng nhập | `permitAll` | TC-UC16-10 chờ BA |
| L4 | Cột `attended` | Không có | Điểm danh → `COMPLETED` |
| L5 | Tự `COMPLETED` khi kết thúc chuyến | Đề xuất `NO_SHOW` cho khách chưa điểm danh | TC-UC17-05 chờ BA |
| L6 | `TourMapper` dùng field injection `@Value`, `@Autowired` | Có constructor mặc định | Test tạo `new TourMapper()` và gán `qrSigningSecret` bằng `ReflectionTestUtils.setField` |
| L7 | Code dùng `LocalDateTime.now(VN_ZONE)` trực tiếp | Không có `Clock` | Test thời gian tương đối: tạo lịch khởi hành cách "bây giờ" 1 giờ và 3 giờ, không cố định ngày |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
M4 bao gồm:
├── Unit (Mockito)
│   ├── TourServiceImpl       UC16, UC17
│   ├── AdminTourServiceImpl  UC04 lịch khởi hành (BR-LEGAL-19)
│   ├── DanhGiaServiceImpl    UC18, UC19
│   ├── TourMapper            BR-BIZ-32, BR-BIZ-33 (dùng object thật)
│   └── WeatherService        BR-TECH-05, 06
├── Validation: DatTourRequest, TourRequest
├── Security / Web: AdminTourController, TourController (/api/guide/**), DanhGiaController
└── Integration: reserveSeats đồng thời; UNIQUE danh_gia
```

### TDS-02 — Test Basis

| Source | Items Derived |
|---|---|
| UC15 Main Flow, BR15-1/2 | Thông tin pháp lý, dự phòng thời tiết |
| UC16 Main Flow, BR16-1/2 | Trừ chỗ nguyên tử, ghi nợ phòng |
| UC17 Main Flow | Manifest, điểm danh, kết thúc |
| UC18, UC19 | Đánh giá, duyệt |
| BR-LEGAL-16…19, BR-BIZ-31…38, BR-TECH-02/05/06, BR-LEGAL-06 | TDS §2 |
| ADR-009 | Khóa QR riêng |

### TDS-03 — Test Conditions

| Condition ID | Test Condition | Coverage Item | Test Cases |
|---|---|---|---|
| TOUR-COND-01 | Thông tin pháp lý, HDV hiển thị | `TourResponse`, `LichKhoiHanhResponse` | TC-UC15-01, 02 |
| TOUR-COND-02 | Thời tiết có timeout và dự phòng | `WeatherService` | TC-UC15-03, 04, 05 |
| TOUR-COND-03 | Chỉ bán lịch còn đặt được | `isBookable`, `toTourResponse` | TC-UC15-06; TC-UC16-02 |
| TOUR-COND-04 | Không bán vượt chỗ | `reserveSeats` | TC-UC16-01, 05 |
| TOUR-COND-05 | QR hợp lệ, không giả được | `buildQrPayload` | TC-UC16-03; TC-UC17-04 |
| TOUR-COND-06 | Điều kiện đặt | `datTour` | TC-UC16-04, 09, 10, 12 |
| TOUR-COND-07 | Ghi nợ và hoàn chỗ | `adminCapNhatTrangThai`, `cancelBooking` | TC-UC16-11, 13 |
| TOUR-COND-08 | Cô lập và tối thiểu hóa manifest | `getTourManifest`, `AdminTourController` | TC-UC17-01, 02, 03, 06 |
| TOUR-COND-09 | Kết thúc chuyến | `hoanThanhChuyenDi` | TC-UC17-05 |
| TOUR-COND-10 | Điều kiện đánh giá | `guiDanhGia` | TC-UC18-01…06 |
| TOUR-COND-11 | Duyệt | `duyetDanhGia` | TC-UC19-01…03 |

### TDS-04 — Test Techniques

| Technique | Applied To | Rationale |
|---|---|---|
| Boundary Value | Khởi hành sau 1h59 / 2h01; ngày 30 / 31 sau tour; sức chứa = số đã bán | BR-BIZ-32, 38, LEGAL-19 |
| Concurrency | 20 luồng tranh 1 chỗ | BR-BIZ-31 |
| Error Guessing | Sửa 1 ký tự chữ ký QR; QR của lịch khác; HDV gọi API Admin | BR-BIZ-33, 34 |
| Decision Table | Vai trò × endpoint | TDS §16 |

### TDS-05 — Test Data Requirements

| Fixture ID | Type | Value / Logic | Mục đích |
|---|---|---|---|
| `FX-M4-01` | Entity | `Tour` `t-01`, `pricePerPerson = 800000.00`, `minParticipants = 1`, `isActive = true`, đủ 3 trường pháp lý | Tour chuẩn |
| `FX-M4-02` | Entity | `LichKhoiHanhTour` `l-01` của `t-01`, ngày = hôm nay + 3, `capacity = 10`, `bookedSeats = 9`, `guide = guideA`, `SCHEDULED` | Còn 1 chỗ |
| `FX-M4-03` | Entity | `LichKhoiHanhTour` `l-02` của tour khác, `guide = guideB` | Lịch HDV khác |
| `FX-M4-04` | Entity | `NguoiDung` `guideA` `hdv.a@test.local`, vai trò `TOUR_GUIDE` | HDV A |
| `FX-M4-05` | Entity | `DatTour` `dt-01` của `u-001`, lịch `l-01`, `CONFIRMED`, `qrTicketCode = "QRTEST01"` | Vé hợp lệ |
| `FX-M4-06` | Entity | `DatTour` `dt-02` của `u-001`, `COMPLETED`, ngày tour = hôm nay − 10 | Được đánh giá |
| `FX-M4-07` | Secret | `qrSigningSecret = "test-qr-secret-test-qr-secret-32"` | Ký QR test |
| `FX-M4-08` | HTTP stub | Server giả trả OpenWeather sau 5 giây | Timeout |

---

## 4. Test Case Specification

### Props Isolation Boilerplate

```java
public static Tour tour(String id) {
    Tour t = Tour.builder().code("T" + id).name("Tour Cù Lao Chàm").durationHours(new BigDecimal("8.00"))
            .pricePerPerson(new BigDecimal("800000.00")).minParticipants(1)
            .safetyWarning("Mặc áo phao").insuranceInfo("Bảo hiểm du lịch 100.000.000 ₫")
            .refundPolicy("Hoàn 100% nếu hủy trước 48 giờ").isActive(true).build();
    t.setId(id);
    return t;
}

public static LichKhoiHanhTour lich(String id, Tour tour, NguoiDung guide, int capacity, int booked, LocalDateTime khoiHanh) {
    LichKhoiHanhTour l = LichKhoiHanhTour.builder().tour(tour).guide(guide)
            .departureDate(khoiHanh.toLocalDate()).departureTime(khoiHanh.toLocalTime())
            .capacity(capacity).bookedSeats(booked).status(DepartureStatus.SCHEDULED).build();
    l.setId(id);
    return l;
}

public static TourMapper tourMapperThat() {
    TourMapper m = new TourMapper();                                    // L6: có constructor mặc định
    ReflectionTestUtils.setField(m, "qrSigningSecret", "test-qr-secret-test-qr-secret-32");
    return m;
}
```

> Đã xác minh ngày 2026-09-30: `Tour`, `LichKhoiHanhTour`, `DatTour` đều có `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder`. Tên field trong fixture lấy đúng từ entity (`durationHours`, `pricePerPerson`, `bookedSeats`, `guide`…).

### Khung class test

```java
/** @trace UC16, UC17 | EIS-G2-TOUR-TDD-001 */
@ExtendWith(MockitoExtension.class)
class TourServiceImplTest {
    @Mock TourRepository tourRepository;
    @Mock LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Mock DatTourRepository datTourRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock DatPhongRepository datPhongRepository;
    @Mock SoKhachRepository soKhachRepository;
    @Mock GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock NhatKyThongBaoRepository nhatKyThongBaoRepository;
    @Mock DanhGiaRepository danhGiaRepository;
    @Mock TourMapper tourMapper;
    @InjectMocks TourServiceImpl service;
}
```

---

## 4.1. UC15 — Duyệt tour

### TC-UC15-01 — Chi tiết tour trả đủ 3 thông tin pháp lý

**Severity:** `CRITICAL` · **Legal:** Luật Du lịch 2017 Ch.VI · **Oracle Source:** `BR-LEGAL-16`, UC15 BR15-1
**Feature Under Test:** `TourMapper.toTourResponse()`
**TDD Phase:** 🟢 B — mutation: bỏ `.safetyWarning(...)` khỏi builder response
**Test Steps:** `tourMapperThat().toTourResponse(Fixtures.tour("t-01"), List.of())` → `safetyWarning`, `insuranceInfo`, `refundPolicy` khác rỗng và đúng giá trị fixture.
**Current Status:** 🔴 Not written

---

### TC-UC15-02 — Hiển thị tên và số thẻ HDV

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-17`
**TDD Phase:** Tên 🟢 B (mutation: bỏ `guideName`); số thẻ 🔴 A (G1)
**Expected Result (PASS):** `LichKhoiHanhResponse.guideName = "HDV A"`, `guideLicenseNo` = số thẻ trong `ho_so_huong_dan_vien`.
**Current Status:** 🔴 Not written

---

### TC-UC15-03 — Gọi OpenWeather có timeout 3 giây

**Severity:** `HIGH` · **Oracle Source:** `BR-TECH-05`
**Feature Under Test:** `WeatherService`
**Test File:** `service/WeatherServiceTest.java`
**TDD Phase:** 🔴 A (G2)

**Test Steps:**
1. Dựng server giả bằng `com.sun.net.httpserver.HttpServer` (có sẵn trong JDK) trả sau 5 giây (`FX-M4-08`).
2. Trỏ `openweather.url` tới server giả.
3. Đo thời gian `getCurrentWeather()`.

**Expected Result (PASS):** Trả dữ liệu dự phòng trong ≤ 3,5 giây.
**Expected Result (FAIL):** Chờ đủ 5 giây vì `new RestTemplate()` không có timeout.
**Current Status:** 🔴 Not written

---

### TC-UC15-04 — Mất dịch vụ thời tiết vẫn trả dữ liệu dự phòng

**Severity:** `HIGH` · **Oracle Source:** `BR-TECH-06`, UC15 BR15-2
**TDD Phase:** 🟢 B — mutation: xóa khối `catch` gọi `getFallbackWeather`
**Test Steps:** Server giả trả 500 → `getCurrentWeather()` không ném exception, trả đối tượng khác null.
**Current Status:** 🔴 Not written

---

### TC-UC15-05 — Dự báo 7 ngày theo tọa độ tour

**Severity:** `LOW` · **Oracle Source:** UC15 bước 4
**Current Status:** ⏸ Hoãn — cần quyết định phạm vi (G3) và API dự báo tương ứng của OpenWeather

---

### TC-UC15-06 — Chỉ hiện lịch khởi hành còn đặt được

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-32`
**TDD Phase:** 🟢 B — mutation: bỏ `.filter(tourMapper::isBookable)`
**Test Steps:** Repo trả 2 lịch: khởi hành sau 1 giờ và sau 3 ngày → response chỉ chứa lịch sau 3 ngày.
**Current Status:** 🔴 Not written

---

## 4.2. UC16 — Đặt tour

### TC-UC16-01 — Hai mươi người tranh chỗ cuối cùng

**Severity:** `CRITICAL` · **CWE:** `CWE-362`
**Feature Under Test:** `TourServiceImpl.datTour()` + `reserveSeats()`
**Test File:** `integration/DatTourConcurrencyIT.java`
**TDD Phase:** 🟢 B — mutation: thay `reserveSeats` bằng đọc `bookedSeats`, cộng, `save()`
**Oracle Source:** `BR-BIZ-31`

**Test Steps:** Như TC-UC07-01 của M2, với `FX-M4-02` (còn 1 chỗ), mỗi người đặt 1.
**Expected Result (PASS):** Đúng 1 thành công; `booked_seats = 10`; `status = FULL`.
**Current Status:** 🔴 Not written

---

### TC-UC16-02 — Không đặt tour khởi hành trong vòng 2 giờ

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-32`
**Feature Under Test:** `TourMapper.isBookable()`
**TDD Phase:** 🟢 B — mutation: đổi `MIN_HOURS_BEFORE_DEPARTURE` thành 0
**Technique:** Boundary Value (L7: thời gian tương đối)

```java
@Test
@DisplayName("TC-UC16-02 | BR-BIZ-32 | Khởi hành trong < 2 giờ thì không đặt được")
void TC_UC16_02_isBookable_ranhGioi2Gio() {
    TourMapper m = Fixtures.tourMapperThat();
    LocalDateTime now = LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    Tour t = Fixtures.tour("t-01");
    assertThat(m.isBookable(Fixtures.lich("l-a", t, null, 10, 0, now.plusMinutes(119)))).isFalse();
    assertThat(m.isBookable(Fixtures.lich("l-b", t, null, 10, 0, now.plusMinutes(125)))).isTrue();
    assertThat(m.isBookable(Fixtures.lich("l-c", t, null, 10, 0, now.minusDays(1)))).isFalse();
}
```

**Current Status:** 🔴 Not written

---

### TC-UC16-03 — QR có chữ ký; sửa 1 ký tự thì không khớp

**Severity:** `HIGH` · **OWASP:** `A08:2021` · **Oracle Source:** `BR-BIZ-33`, ADR-009
**Feature Under Test:** `TourMapper.buildQrPayload()`
**TDD Phase:** Phần chữ ký 🟢 B (mutation: `sign()` trả chuỗi rỗng); phần tách khóa 🔴 A (ADR-009)

**Test Steps:**
1. `payload = m.buildQrPayload(dt-01)` → định dạng `PNTOUR|dt-01|<ngày>|<n>|<sig>`.
2. Đổi `numParticipants` từ 2 thành 5 trong chuỗi → khác `m.buildQrPayload(dt-01)`.
3. Tạo `TourMapper` thứ hai với khóa khác → chữ ký khác.
4. (ADR-009) Đổi `app.jwt.secret` không làm đổi chữ ký QR.

**Current Status:** 🔴 Not written

---

### TC-UC16-04 — Bắt buộc xác nhận chính sách hoàn tiền; chính sách song ngữ

**Severity:** `CRITICAL` · **Oracle Source:** `BR-LEGAL-18`
**TDD Phase:** Xác nhận 🟢 B (mutation: bỏ `@AssertTrue`); song ngữ 🔴 A (G5)
**Test Steps:** Validate `DatTourRequest` với `refundPolicyAcknowledged = false` và `null` → 1 vi phạm mỗi trường hợp. `TourResponse` có `refundPolicyEn` khác rỗng.
**Current Status:** 🔴 Not written

---

### TC-UC16-05 — Không vượt sức chứa; chỉ ADMIN tăng sức chứa

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-19`, L7 của TDS

| Case | Hành động | Kỳ vọng | Case |
|---|---|---|---|
| a | Đặt 2 người khi còn 1 chỗ | 409 "Không đủ chỗ" | B |
| b | MANAGER giảm `capacity` xuống dưới `bookedSeats` | 400 | B |
| c | MANAGER tăng `capacity` 10 → 15 | 403 `TOUR-009` | A |
| d | ADMIN tăng 10 → 15 | 200 | A |

**Current Status:** 🔴 Not written

---

### TC-UC16-06, TC-UC16-07 — DECIMAL và UUID

Cùng kiểu TC-UC07-06, TC-UC01-05 cho `dat_tour`. Trường hợp B.

---

### TC-UC16-08 — Idempotency thanh toán tour

**Severity:** `CRITICAL` · **Oracle Source:** `BR-TECH-02`
**Current Status:** ⏸ Chờ Chặng M4-6 (thanh toán online). Tái sử dụng thiết kế TC-UC07-09 của M2.

---

### TC-UC16-09 — Tài khoản chưa xác thực không đặt được

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-04`
**TDD Phase:** 🟢 B — mutation: xóa khối kiểm `UserStatus.ACTIVE` trong `datTour()`
**Test Steps:** User `PENDING_VERIFICATION` → `CommonException` status 403; `reserveSeats` không được gọi.
**Current Status:** 🔴 Not written

---

### TC-UC16-10 — Đặt tour yêu cầu đăng nhập

**Severity:** `MEDIUM` · **Oracle Source:** UC16 Precondition, L3
**TDD Phase:** 🔴 A — **chờ BA**
**Test Steps:** `POST /api/dat-tour` không token → 401.
**Current Status:** 🔴 Not written

---

### TC-UC16-11 — Xác nhận booking ghi nợ vào Folio

**Severity:** `CRITICAL` · **Oracle Source:** UC16 BR16-2, BF-04
**TDD Phase:** 🟢 B — mutation: xóa lời gọi `insertFolioTransaction` trong nhánh `chargeToRoom`
**Test Steps:** `dt` `PENDING`, `chargeToRoom = true`, Folio `OPEN` → `adminCapNhatTrangThai(id, CONFIRMED)` → verify `insertFolioTransaction(sk, "TOUR", "DEBIT", 1600000.00, ..., "TOUR_BOOKING", id, ...)`; `qrTicketCode` khác null; có `nhat_ky_thong_bao` `TOUR_TICKET_QR`.
**Current Status:** 🔴 Not written

---

### TC-UC16-12 — Không đặt trùng cùng lịch khởi hành

**Severity:** `MEDIUM` · **Oracle Source:** TDS §2.2
**TDD Phase:** 🟢 B
**Test Steps:** `existsByNguoiDung_EmailAndLichKhoiHanh_IdAndStatusIn` trả `true` → 409; `reserveSeats` không gọi.
**Current Status:** 🔴 Not written

---

### TC-UC16-13 — Hủy booking trả chỗ và ghi đối ứng Folio

**Severity:** `HIGH` · **Oracle Source:** TDS §2.2, Folio append-only
**TDD Phase:** 🟢 B — mutation: xóa `releaseSeats`
**Test Steps:** Booking `CONFIRMED` đã ghi nợ → `huyDatTour` → verify `releaseSeats(l-01, 2)` và `insertFolioTransaction(..., "REFUND", "CREDIT", ...)`; `status = CANCELLED`.
**Current Status:** 🔴 Not written

---

## 4.3. UC17 — Manifest & điểm danh

### TC-UC17-01 — HDV không được phân công không mở được manifest

**Severity:** `CRITICAL` · **OWASP:** `A01:2021` · **Oracle Source:** `BR-BIZ-34`
**Feature Under Test:** `TourServiceImpl.getTourManifest()`
**TDD Phase:** 🟢 B — mutation: xóa khối kiểm `guide.getEmail()`
**Test Steps:** `guideB` gọi manifest `l-01` (của `guideA`) → `CommonException` 403 message chứa "BR-BIZ-34".
**Current Status:** 🔴 Not written

---

### TC-UC17-02 — Manifest không chứa email và mã QR (SECURITY / PRIVACY)

**Severity:** `HIGH` · **OWASP:** `A01:2021` · **CWE:** `CWE-359 — Exposure of Private Personal Information`
**Legal:** NĐ 356/2025 — nguyên tắc tối thiểu hóa
**Feature Under Test:** `getTourManifest()` → `ManifestKhachResponse` *(MỚI)*
**TDD Phase:** 🔴 A (G10)
**Oracle Source:** `BR-LEGAL-06`, RTM TC-UC17-02 ("chỉ hiển thị Tên, Năm sinh, SĐT liên lạc khẩn cấp")

**Test Steps:** MockMvc `GET /api/guide/departures/l-01/manifest` bằng `guideA`; duyệt JSON.
**Expected Result (PASS):** Không có khóa `contactEmail`, `customerEmail`, `qrPayload`, `qrTicketCode`, `datPhongBookingCode`, `totalAmount`.
**Expected Result (FAIL):** Response hiện tại (`DatTourResponse`) có đủ các khóa trên.
**Current Status:** 🔴 Not written

---

### TC-UC17-03 — HDV không gọi được API danh sách booking của Admin (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021 — Broken Access Control` · **CWE:** `CWE-285 — Improper Authorization`
**Feature Under Test:** `AdminTourController.getDanhSachKhachDatTour()`, `getChiTietBooking()`
**Test File:** `controller/AdminTourControllerSecurityTest.java`
**TDD Phase:** 🔴 A (G9) — **ưu tiên số 1**
**Oracle Source:** `BR-BIZ-34` ("Không được xem tour của Guide khác. Enforce ở tầng API")

| Endpoint | Vai trò | Kỳ vọng |
|---|---|---|
| `GET /api/admin/tour-bookings` | TOUR_GUIDE | 403 |
| `GET /api/admin/tour-bookings/dt-99` (tour của `guideB`) | TOUR_GUIDE (`guideA`) | 403 |
| `GET /api/admin/tour-bookings` | RECEPTIONIST, MANAGER, ADMIN | 200 |

**Expected Result (FAIL):** `guideA` nhận 200 kèm khách của mọi tour.
**Current Status:** 🔴 Not written

---

### TC-UC17-04 — Điểm danh bằng QR

**Severity:** `HIGH` · **Oracle Source:** UC17 bước 5–6, `BR-BIZ-33`, `BR-BIZ-34`, L4
**Feature Under Test:** `diemDanhBangQr()` *(MỚI)*
**TDD Phase:** 🔴 A (G11)

| Case | QR | Người quét | Kỳ vọng |
|---|---|---|---|
| a | Đúng của `dt-01` thuộc `l-01` | `guideA` | 200; `dt-01` → `COMPLETED` |
| b | Đổi 1 ký tự chữ ký | `guideA` | 400 `TOUR-008` |
| c | QR của booking thuộc `l-02` | `guideA` quét trên `l-01` | 400 |
| d | Đúng | `guideB` | 403 |
| e | `dt` đã `CANCELLED` | `guideA` | 400 |

**Current Status:** 🔴 Not written

---

### TC-UC17-05 — Kết thúc chuyến: khách chưa điểm danh thành NO_SHOW

**Severity:** `MEDIUM` · **Oracle Source:** UC17 bước 5–7, L5 của TDS
**Feature Under Test:** `hoanThanhChuyenDi()`
**TDD Phase:** 🔴 A — **chờ BA xác nhận L5**
**Test Steps:** Lịch có `dt-a` `COMPLETED` (đã điểm danh), `dt-b` `CONFIRMED` (chưa).
**Expected Result (PASS):** `dt-a` giữ `COMPLETED` + có email mời đánh giá; `dt-b` → `NO_SHOW`, **không** có email mời.
**Expected Result (FAIL hiện tại):** `dt-b` → `COMPLETED` và được mời đánh giá.
**Current Status:** 🔴 Not written

---

### TC-UC17-06 — Manifest chỉ trong ngày

**Severity:** `LOW` · **Oracle Source:** `BR-BIZ-34` ("trong ngày")
**TDD Phase:** 🔴 A (G13)
**Test Steps:** `guideA` mở manifest lịch khởi hành cách hôm nay 5 ngày → 400 hoặc danh sách rỗng theo quyết định BA.
**Current Status:** 🔴 Not written

---

## 4.4. UC18 — Gửi đánh giá

### Khung class test

```java
@ExtendWith(MockitoExtension.class)
class DanhGiaServiceImplTest {
    @Mock DanhGiaRepository danhGiaRepository;
    @Mock DatTourRepository datTourRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock NhatKyThongBaoRepository nhatKyThongBaoRepository;
    @InjectMocks DanhGiaServiceImpl service;
}
```

### TC-UC18-01 — Chỉ đánh giá khi tour đã COMPLETED

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-35`
**TDD Phase:** 🟢 B — mutation: xóa `if (status != COMPLETED)`

| `dat_tour.status` | Kỳ vọng |
|---|---|
| `CONFIRMED` | 400 `REV-001` |
| `NO_SHOW` | 400 |
| `COMPLETED` | 200 |

**Current Status:** 🔴 Not written

---

### TC-UC18-02 — Một booking một đánh giá

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-36`
**TDD Phase:** 🟢 B
**Test Steps:** `existsByTargetTypeAndTargetIdAndNguoiDung_Id` trả `true` → 409 `REV-002`. Integration: INSERT trùng bị UNIQUE `uq_danh_gia_target` chặn.
**Current Status:** 🔴 Not written

---

### TC-UC18-03 — Đánh giá mới ở trạng thái chờ duyệt

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-37`, L1
**TDD Phase:** 🟢 B — mutation: `.isVisible(true)`
**Test Steps:** Capture `DanhGia` được lưu → `isVisible = false`, `moderatedAt = null`; có `nhat_ky_thong_bao` gửi ADMIN, MANAGER.
**Current Status:** 🔴 Not written

---

### TC-UC18-04 — Hạn 30 ngày

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-38`
**TDD Phase:** 🟢 B — mutation: đổi `REVIEW_WINDOW_DAYS` thành 3650
**Technique:** Boundary Value

| Ngày tour | Kỳ vọng |
|---|---|
| Hôm nay − 30 | 200 (ngày cuối còn hạn, vì code dùng `isAfter(deadline)`) |
| Hôm nay − 31 | 400 `REV-003` |

**Current Status:** 🔴 Not written

---

### TC-UC18-05 — Đánh giá kỳ lưu trú phòng sau check-out

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-35` (a), UC18-EX1
**Feature Under Test:** `guiDanhGiaLuuTru()` *(MỚI)*
**TDD Phase:** 🔴 A (G14)

| `dat_phong.status` | Kỳ vọng |
|---|---|
| `CHECKED_IN` | 400 |
| `CHECKED_OUT`, check-out 5 ngày trước | 200, `targetType = ROOM_STAY` |
| `CHECKED_OUT`, 31 ngày trước | 400 |

**Current Status:** 🔴 Not written

---

### TC-UC18-06 — Chỉ chủ booking đánh giá được (SECURITY)

**Severity:** `HIGH` · **OWASP:** `A01:2021`
**TDD Phase:** 🟢 B
**Test Steps:** `u-002` gửi đánh giá cho `dt-02` của `u-001` → 403.
**Current Status:** 🔴 Not written

---

## 4.5. UC19 — Duyệt đánh giá

### TC-UC19-01 — Duyệt và ẩn

**Severity:** `MEDIUM` · **Oracle Source:** UC19 bước 4, L1
**TDD Phase:** 🟢 B
**Test Steps:** `duyetDanhGia(id, true, ...)` → `isVisible = true`, `moderatedBy`, `moderatedAt` có giá trị. `false` → `isVisible = false`, `moderatedAt` có giá trị (trạng thái `HIDDEN`).
**Current Status:** 🔴 Not written

---

### TC-UC19-02 — Ẩn kèm lý do

**Severity:** `LOW` · **Oracle Source:** UC19 bước 4 ("có thể ẩn kèm lý do")
**TDD Phase:** 🔴 A (G15)
**Test Steps:** `duyetDanhGia(id, false, "Ngôn từ không phù hợp", admin)` → `moderationNote` được lưu.
**Current Status:** 🔴 Not written

---

### TC-UC19-03 — Chỉ ADMIN, MANAGER xem danh sách chờ duyệt

**Severity:** `LOW` · **Oracle Source:** `BR-LEGAL-06`, G16
**TDD Phase:** 🔴 A
**Test Steps:** `GET /api/admin/danh-gia` bằng TOUR_GUIDE, RECEPTIONIST → 403; ADMIN → 200.
**Current Status:** 🔴 Not written

---

## 5. Red-Green-Refactor Tracker

| TC ID | Test File | Case | 🔴 RED | 🟢 GREEN | 🔵 REFACTOR |
|---|---|---|---|---|---|
| TC-UC15-01, 02 | `service/impl/TourMapperTest` | B / A | `[ ]` | | Chuyển `TourMapper` sang `mapper/` (ADR-001 R5) |
| TC-UC15-03, 04 | `service/WeatherServiceTest` | A / B | `[ ]` | | Inject `RestTemplate` qua constructor |
| TC-UC15-06 | `service/impl/TourServiceImplTest` | B | `[ ]` | | |
| TC-UC16-01 | `integration/DatTourConcurrencyIT` | B | `[ ]` | | |
| TC-UC16-02, 03 | `service/impl/TourMapperTest` | B (+A cho ADR-009) | `[ ]` | | |
| TC-UC16-04 | `dto/DatTourRequestValidationTest` | B / A | `[ ]` | | |
| TC-UC16-05 | `service/impl/AdminTourServiceImplTest` | B / A | `[ ]` | | |
| TC-UC16-09, 11, 12, 13 | `service/impl/TourServiceImplTest` | B | `[ ]` | | |
| TC-UC16-10 | `controller/TourControllerSecurityTest` | A | `[ ]` | | |
| TC-UC17-01, 04, 05, 06 | `service/impl/TourServiceImplTest` | B / A | `[ ]` | | |
| TC-UC17-02 | `controller/TourControllerSecurityTest` | A | `[ ]` | | |
| TC-UC17-03 | `controller/AdminTourControllerSecurityTest` | A | `[ ]` | | |
| TC-UC18-01…06 | `service/impl/DanhGiaServiceImplTest` | B (05: A) | `[ ]` | | |
| TC-UC19-01…03 | `service/impl/DanhGiaServiceImplTest`, `controller/DanhGiaControllerSecurityTest` | B / A | `[ ]` | | |

### 5.1. Red Gate Protocol (GATE-2)

| Nhóm | Mutation | Expected |
|---|---|---|
| TC-UC16-01 | `reserveSeats` → đọc-cộng-ghi | 🔴 |
| TC-UC16-02 | `MIN_HOURS_BEFORE_DEPARTURE = 0` | 🔴 |
| TC-UC16-03 | `sign()` trả `""` | 🔴 |
| TC-UC17-01 | Xóa kiểm HDV | 🔴 |
| TC-UC18-01 | Xóa kiểm `COMPLETED` | 🔴 |
| TC-UC18-03 | `isVisible(true)` | 🔴 |
| TC-UC18-04 | `REVIEW_WINDOW_DAYS = 3650` | 🔴 |
| … 19 TC nhóm B | Ghi cụ thể trong log | 🔴 |
| Nhóm A | Code hiện tại | 🔴 |

**Red Gate Evidence:** Log `07_Reports/red-gate/EIS-G2-TOUR-TDD-001.log`

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [ ] `EIS-G2-TOUR-IMP-001` đã review; BA xác nhận L3, L5, L7 của TDS
- [ ] CORE Chặng 0; ADR-009 `Accepted`

### Exit Criteria (DoD)

- [ ] `.\mvnw.cmd -Dtest="Tour*Test,AdminTour*Test,DanhGia*Test,Weather*Test,DatTour*Test" test` xanh
- [ ] `DatTourConcurrencyIT` xanh 3 lần liên tiếp
- [ ] TC-UC17-02, TC-UC17-03 xanh trước demo
- [ ] Coverage ≥ 80% `TourServiceImpl`, `DanhGiaServiceImpl`

**Exit Criteria bổ sung — CASE 2.0:** Red Gate (19 mutation) · `test-compile` sạch · Props Isolation · Oracle comment.

---

## 7. Rollback Plan

```powershell
git revert <commit-hash>
mysql -u root -p hotel_management < 05_Development\database\hotel_management.sql   # nếu đã chạy migration §5.2 của TDS
```

---

## 8. CASE 2.0 Anti-Pattern Detection

| AP-ID | Anti-Pattern | Check | Gate |
|---|---|---|---|
| AP-AI-001 | Unconstrained Generation | ☑ | G-0 |
| AP-AI-002 | Green-from-Birth | ☐ 19 TC nhóm B chờ mutation | G-2 ★ |
| AP-AI-003 | Implicit Decision | ☑ ADR-009 cho khóa QR; L5 chờ BA | G-1 |
| AP-AI-004 | Layer Violation | ☑ | G-4 |
| AP-AI-005 | Hallucinated Contract | ☑ Dependency của 3 ServiceImpl, constructor `TourMapper`, hằng số `STATUS_*`, thông báo 30 ngày đã đối chiếu code. `ManifestKhachResponse`, `diemDanhBangQr`, `guiDanhGiaLuuTru` đánh dấu MỚI | G-3 |

---

## 9. Đề xuất bổ sung RTM

| Mã mới | UC | BR / Nguồn | Mô tả |
|---|---|---|---|
| TC-UC15-05 | UC15 | UC15 bước 4 | Dự báo 7 ngày |
| TC-UC15-06 | UC15 | BR-BIZ-32 | Chỉ hiện lịch còn đặt được |
| TC-UC16-09 | UC16 | BR-BIZ-04 | User chưa xác thực |
| TC-UC16-10 | UC16 | UC16 Precondition | Bắt đăng nhập |
| TC-UC16-11 | UC16 | BR16-2 | Ghi nợ Folio |
| TC-UC16-12 | UC16 | — | Không đặt trùng |
| TC-UC16-13 | UC16 | — | Hủy trả chỗ |
| TC-UC17-03 | UC17 | BR-BIZ-34 | Chặn HDV ở API Admin |
| TC-UC17-04 | UC17 | UC17 bước 5–6 | Điểm danh QR |
| TC-UC17-05 | UC17 | UC17 bước 7 | Kết thúc chuyến |
| TC-UC17-06 | UC17 | BR-BIZ-34 | Trong ngày |
| TC-UC18-05 | UC18 | BR-BIZ-35 (a) | Đánh giá lưu trú |
| TC-UC18-06 | UC18 | BR-LEGAL-06 | Chủ booking |
| TC-UC19-02 | UC19 | UC19 bước 4 | Lý do ẩn |
| TC-UC19-03 | UC19 | BR-LEGAL-06 | Quyền xem |

---

*TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol.*
