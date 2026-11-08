# TEST-DRIVEN DEVELOPMENT SPECIFICATION

# Đặc tả Kiểm thử — Module 2: Đặt phòng & Lễ tân

**Document ID:** `EIS-G2-ROOM-TDD-001`
**Version:** `1.0`
**Date:** `2026-09-30`
**Status:** `Draft`
**Standard:** ISO/IEC/IEEE 29119-3:2021
**Author:** `[Tên] — Backend Developer / Tester`
**Reviewed by:** `[ ] [Tech Lead] — Pending`
**DPO Sign-off:** `[ ] Pending`
**Approved by:** `[ ] Pending`
**Classification:** `Internal`
**Template:** [PHASE-4_Test-Spec.md](../../00_Policy/PHASE-4_Test-Spec.md)

**References:**

- [EIS-G2-ROOM-IMP-001](EIS-G2-ROOM-IMP-001_TDS_Room-FrontDesk.md) — Technical Specification gốc
- [EIS-G2-CORE-TDD-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) — Khung test dùng chung
- UC06–UC10 trong [UseCase_Specifications.md](../../02_Requirements/UseCase/UseCase_Specifications.md)
- [Screen_Flow.md](../../02_Requirements/Context/Screen_Flow.md) BF-01, BF-02, BF-05 và §5
- Luật Cư trú 2020, TT 55/2021/TT-BCA

> **Quy ước TDD:** xem CORE-TDD §0. Dữ liệu `SYNTHETIC`.

---

## CHANGELOG

| Ngày      | Người thực hiện | Nội dung thay đổi             |
| ---------- | ------------------- | -------------------------------- |
| 2026-09-30 | [Tên]              | Khởi tạo — TDD cho UC06–UC10 |

---

## MỤC LỤC

0. [Đọc nhanh](#0-đọc-nhanh)
1. [Thông tin Module](#1-thông-tin-module)
2. [Logic Issues Resolved](#2-logic-issues-resolved)
3. [Test Design Specification](#3-test-design-specification-tds)
4. [Test Case Specification](#4-test-case-specification)
5. [Red-Green-Refactor Tracker](#5-red-green-refactor-tracker)
6. [Entry / Exit Criteria](#6-entry--exit-criteria)
7. [Rollback Plan](#7-rollback-plan)
8. [Anti-Pattern Detection](#8-case-20-anti-pattern-detection-ai-assisted-tcs)
9. [Đề xuất bổ sung RTM](#9-đề-xuất-bổ-sung-rtm)

---

## 0. Đọc nhanh

| Chỉ số                                        | Giá trị                                                                                                             |
| ----------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| Tổng số test case                             | 44                                                                                                                    |
| Trường hợp A (đỏ tự nhiên)               | 36                                                                                                                    |
| Trường hợp B (cần mutation check)           | 5                                                                                                                     |
| Kiểm thử thủ công hoặc thuộc module khác | 3                                                                                                                     |
| Ưu tiên chạy đầu tiên                     | TC-UC07-14 (xác nhận miễn phí), TC-UC07-12/13 (IDOR), TC-UC07-01 (đặt trùng), TC-UC09-08 (nợ khi trả phòng) |

---

## 1. Thông tin Module

| Field                           | Value                                                                                                     |
| ------------------------------- | --------------------------------------------------------------------------------------------------------- |
| **Feature / Gap ID**      | `G1` … `G26` trong TDS §2                                                                           |
| **Module**                | `M2 — Reservation, Front Office, Housekeeping`                                                         |
| **Spec gốc**             | `EIS-G2-ROOM-IMP-001`                                                                                   |
| **Priority**              | 🔴 P0 (BR-BIZ-12, BR-BIZ-19, IDOR, cọc miễn phí) · 🟠 P1 (check-in, hủy) · 🟡 P2 (UC06, UC08, UC10) |
| **Sprint**                | `[điền theo kế hoạch]`                                                                              |
| **Data Classification**   | `Sensitive-PII` + `Financial`                                                                         |
| **Compliance Scope**      | NĐ 356/2025 Điều 4; Luật Cư trú 2020; TT 55/2021/TT-BCA                                             |
| **Upstream Dependencies** | CORE (`CommonException`, `EncryptionService`, `AuditLogService`); M1 (`UserStatus.ACTIVE`)        |
| **Downstream Consumers**  | M3, M4 (Folio `OPEN`), M5 (Folio, Night Audit)                                                          |

### 1.1. AI Generation Context (CASE 2.0)

| Field                          | Value                                                                                                                                                               |
| ------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **AI Assisted?**         | `Yes`                                                                                                                                                             |
| **Constraint Source**    | `EIS-G2-ROOM-IMP-001 §17`, ADR-001, ADR-005, ADR-007                                                                                                             |
| **Constraints Injected** | C1 `giuCho()` nguyên tử; C2 chỉ webhook/lễ tân xác nhận; C3 chốt chặn Folio; C4 điều kiện check-in; C5 username từ `Authentication`; C6 enum thật |
| **Model**                | `Claude — claude-fable-5-1`                                                                                                                                      |
| **Trust Level**          | `T2 → T3 (pending Red Gate)`                                                                                                                                     |

---

## 2. Logic Issues Resolved

| #   | Spec gốc                                                | Thực tế                                           | Fix áp dụng trong test                                                                                                           |
| --- | -------------------------------------------------------- | --------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| L1  | Cọc 50% (UC09, Screen_Flow, RTM, tài liệu tích hợp) | BR-BIZ-14 và code: 30%                             | Test dùng tỷ lệ đọc từ cấu hình, giá trị mặc định **0.30**. Nếu BA chốt 50%, chỉ sửa cấu hình và fixture |
| L2  | RTM: giữ chỗ 15 phút                                  | BR-BIZ-13: 10 phút                                 | Test dùng 10 phút                                                                                                                |
| L3  | `PENDING_PAYMENT`; check-out → `COMPLETED`          | Enum: `PENDING`, `CHECKED_OUT`                  | Assert enum thật                                                                                                                  |
| L4  | `VACANT_CLEAN`, `CLEANING`                           | 3 trục trạng thái                                | Assert từng trục theo bảng TDS §6.4                                                                                            |
| L5  | UC06: check-in ≥ ngày mai                              | BR-BIZ-11: ≥ hôm nay                              | Hôm nay hợp lệ                                                                                                                  |
| L6  | SecurityConfig cho đặt không đăng nhập             | UC07, BR-BIZ-04 yêu cầu đăng nhập              | TC-UC07-15 kỳ vọng 401 khi không có token                                                                                      |
| L7  | ADMIN/MANAGER xem CCCD đầy đủ                        | BR-LEGAL-06: mọi vai trò xem dạng che            | TC-UC09-16 kỳ vọng ADMIN cũng nhận bản che                                                                                    |
| L8  | Mốc 48 giờ                                             | Business_Rules không nói mốc là 00:00 hay 14:00 | Test dùng 00:00 ngày check-in. Đánh dấu cần BA xác nhận                                                                    |
| L9  | `sp_giu_cho_phong`                                     | Tự COMMIT, phá transaction Spring                 | Không test procedure này; test `TonKhoPhongRepository.giuCho()`                                                                |
| L10 | Code `checkInLuuTru` nhận 2 tham số                  | Đích nhận thêm `receptionistUsername`         | Test viết theo chữ ký đích (TDS §8.1); đỏ do không biên dịch là Red hợp lệ                                           |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
M2 bao gồm:
├── Unit (Mockito)
│   ├── DatPhongServiceImpl     UC07, UC08, UC09
│   ├── PhongServiceImpl        UC10
│   └── HangPhongServiceImpl    UC06 timPhongTrong (MỚI)
├── Validation
│   └── CheckInRequest, GuestDeclarationDto (lan @Valid xuống danh sách)
├── Security / Web (MockMvc)
│   └── DatPhongController, SePayWebhookController (MỚI)
└── Integration (Testcontainers MySQL)
    ├── TonKhoPhongRepository.giuCho / traCho   (đồng thời)
    ├── v_so_du_folio                            (chốt chặn check-out)
    └── Luồng đầy đủ đặt → cọc → check-in → check-out
```

### TDS-02 — Test Basis

| Source                                                                        | Items Derived                          |
| ----------------------------------------------------------------------------- | -------------------------------------- |
| UC06 Main Flow, BR06-1/2/3                                                    | Tìm theo ngày, sức chứa            |
| UC07 Main Flow, AF07-A/B, EF07-A/B/C, BR07-1/2/3                              | Giữ chỗ, cọc, hủy                  |
| UC08 Main Flow                                                                | 3 danh sách                           |
| UC09 Check-in, Check-out, EF09-A/B, BR09-1/2                                  | Điều kiện check-in, chốt chặn     |
| UC10 State Machine, BR10-1/2                                                  | Vòng đời phòng                     |
| Screen_Flow §5.1, §5.2                                                      | Thông báo lỗi nguyên văn          |
| BR-BIZ-11…22, BR-LEGAL-01/06/11/13/14, BR-DATA-02/05/06/08, BR-TECH-02/03/05 | TDS §2                                |
| ADR-005, ADR-007                                                              | Giữ chỗ nguyên tử; xác nhận cọc |

### TDS-03 — Test Conditions and Coverage Items

| Condition ID | Test Condition                                      | Coverage Item                                     | Test Cases                         |
| ------------ | --------------------------------------------------- | ------------------------------------------------- | ---------------------------------- |
| ROOM-COND-01 | Ngày và số đêm hợp lệ                        | `taoDatPhong`, `timPhongTrong`                | TC-UC06-01                         |
| ROOM-COND-02 | Tìm phòng đúng tồn kho, sức chứa             | `timPhongTrong`                                 | TC-UC06-02, 04, 05                 |
| ROOM-COND-03 | Không đặt trùng                                 | `TonKhoPhongRepository.giuCho`                  | TC-UC07-01                         |
| ROOM-COND-04 | Giữ chỗ hết hạn                                 | `huyDonQuaHanGiuCho`                            | TC-UC07-02                         |
| ROOM-COND-05 | Cọc đúng, chỉ xác nhận khi có tiền          | `taoDatPhong`, `khoiTaoThanhToanCoc`, webhook | TC-UC07-03, 09, 10, 14             |
| ROOM-COND-06 | Hoàn cọc theo 48 giờ                             | `huyDatPhongWithPolicy`                         | TC-UC07-04, 05                     |
| ROOM-COND-07 | Máy trạng thái đơn                             | Toàn bộ method đổi status                     | TC-UC07-08, TC-UC09-10             |
| ROOM-COND-08 | Chủ đơn mới được thao tác                   | Controller + Service                              | TC-UC07-12, 13, 15; TC-UC09-13     |
| ROOM-COND-09 | Dashboard đúng tập đơn                         | `layBangDieuKhien`                              | TC-UC08-01, 03                     |
| ROOM-COND-10 | Check-in đủ điều kiện pháp lý và vận hành | `checkInLuuTru`                                 | TC-UC09-01, 04, 09, 11, 12, 15, 16 |
| ROOM-COND-11 | Check-out chặn nợ, đóng Folio                   | `checkOutLuuTru`                                | TC-UC09-08, 17                     |
| ROOM-COND-12 | Gán, đổi phòng chỉ vào phòng sẵn sàng      | `checkInLuuTru`, `doiPhongLuuTru`             | TC-UC10-02, TC-UC09-14             |
| ROOM-COND-13 | Vòng đời housekeeping                            | `PhongServiceImpl.updateTrangThai`              | TC-UC10-01, 03, 04                 |

### TDS-04 — Test Techniques

| Technique        | Applied To                                                                                    | Rationale                        |
| ---------------- | --------------------------------------------------------------------------------------------- | -------------------------------- |
| Boundary Value   | 30/31 đêm; hủy lúc còn 48h00m01s / 48h00m00s; `sold = allotment - 1` / `= allotment` | Ranh giới BR-BIZ-11, 15, 16, 12 |
| State Transition | `BookingStatus`, `HousekeepingStatus`                                                     | TDS §6.4                        |
| Decision Table   | Điều kiện phòng khi check-in: 3 trục × 2 giá trị                                      | BR-BIZ-21, BR10-1                |
| Concurrency      | 20 luồng đặt cùng lúc                                                                    | BR-BIZ-12                        |
| Error Guessing   | Webhook giả, gửi lại webhook, `chiTietDatPhongId` của đơn khác                       | BR-TECH-02/03, G22               |

### TDS-05 — Test Data Requirements

| Fixture ID   | Type    | Value / Logic                                                                                                               | Mục đích                                      |
| ------------ | ------- | --------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------ |
| `FX-M2-01` | Entity  | `HangPhong` `hp-dlx`, `basePrice = 2_800_000.00`, `maxAdults = 2`, `maxChildren = 1`                              | Hạng chuẩn                                     |
| `FX-M2-02` | Entity  | `Phong` `p-301` hạng `hp-dlx`, `VACANT`/`CLEAN`/`IN_SERVICE`                                                   | Phòng sẵn sàng                                |
| `FX-M2-03` | Entity  | `Phong` `p-302` hạng `hp-dlx`, `VACANT`/`DIRTY`/`IN_SERVICE`                                                   | Phòng chưa dọn                                |
| `FX-M2-04` | Entity  | `Phong` `p-303` hạng `hp-dlx`, `VACANT`/`CLEAN`/`OUT_OF_ORDER`                                                 | Phòng bảo trì                                 |
| `FX-M2-05` | Entity  | `DatPhong` `dp-001` của `u-001`, `CONFIRMED`, check-in hôm nay, 1 `ChiTietDatPhong` `ct-001` hạng `hp-dlx` | Đơn chờ check-in                              |
| `FX-M2-06` | Entity  | `DatPhong` `dp-002` của `u-001`, `CHECKED_IN`, `ct-002` gán `p-301`                                           | Đơn đang ở                                   |
| `FX-M2-07` | DTO     | `GuestDeclarationDto` đủ 6 trường, `nationality = "Việt Nam"`, `idType = CCCD`, `idNumber = "000000000123"`    | Khai báo hợp lệ                               |
| `FX-M2-08` | DTO     | Như `FX-M2-07` nhưng `nationality = "Japan"`, `idType = CCCD`                                                       | Vi phạm BR-LEGAL-14                             |
| `FX-M2-09` | Clock   | `Clock.fixed(Instant.parse("2026-10-01T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))` = 10:00 giờ VN                       | Thời gian cố định cho test 48 giờ, 10 phút |
| `FX-M2-10` | DB seed | `ton_kho_phong (hp-dlx, 2026-10-10, allotment=1, sold=0)`                                                                 | Tranh chấp phòng cuối                         |
| `FX-M2-11` | DB seed | `so_khach` OPEN cho `dp-002` + `giao_dich_so_khach` FNB DEBIT 1.200.000                                               | Còn nợ                                         |
| `FX-M2-12` | Webhook | Payload mẫu `02_Third_Party_Integrations.md` §1.2, `content = "BK12345678 COC PHONG"`, `transferAmount = 1800000`   | Webhook hợp lệ                                 |

---

## 4. Test Case Specification

### Props Isolation Boilerplate (bổ sung `support/Fixtures.java`)

```java
public static HangPhong hangDeluxe() {
    HangPhong h = HangPhong.builder().code("DLX").name("Deluxe Ocean View")
            .basePrice(new BigDecimal("2800000.00")).maxAdults(2).maxChildren(1).build();
    h.setId("hp-dlx");
    return h;
}

public static Phong phong(String id, String so, HangPhong hang,
                          OccupancyStatus o, HousekeepingStatus h, ServiceStatus s) {
    Phong p = Phong.builder().roomNumber(so).floorNo(3).hangPhong(hang)
            .occupancyStatus(o).housekeepingStatus(h).serviceStatus(s).build();
    p.setId(id);
    return p;
}

public static DatPhong donCoChiTiet(String id, NguoiDung owner, BookingStatus st, HangPhong hang, Phong phong) {
    DatPhong dp = DatPhong.builder().bookingCode("BK" + id).nguoiDung(owner).contactName("Khách Test")
            .checkInDate(LocalDate.of(2026, 10, 1)).checkOutDate(LocalDate.of(2026, 10, 3))
            .status(st).depositAmount(new BigDecimal("1680000.00"))
            .estimatedTotal(new BigDecimal("5600000.00")).build();
    dp.setId(id);
    ChiTietDatPhong ct = ChiTietDatPhong.builder().datPhong(dp).hangPhong(hang).phong(phong)
            .ratePerNight(hang.getBasePrice()).build();
    ct.setId("ct-" + id);
    dp.getDetails().add(ct);          // details có @Builder.Default = new ArrayList<>()
    return dp;
}
```

> Đã xác minh: `DatPhong.details` có `@Builder.Default`; `ChiTietDatPhong`, `Phong`, `HangPhong`, `SoKhach` đều có `@Builder`.

### Khung class test Unit

```java
/** @trace UC07, UC08, UC09 | EIS-G2-ROOM-TDD-001 */
@ExtendWith(MockitoExtension.class)
class DatPhongServiceImplTest {
    // Hiện có trong constructor
    @Mock DatPhongRepository datPhongRepository;
    @Mock HangPhongRepository hangPhongRepository;
    @Mock PhongRepository phongRepository;
    @Mock ChiTietDatPhongRepository chiTietDatPhongRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock DongYDuLieuRepository dongYDuLieuRepository;
    @Mock KhaiBaoLuuTruRepository khaiBaoLuuTruRepository;
    // MỚI theo TDS
    @Mock TonKhoPhongRepository tonKhoPhongRepository;
    @Mock SoKhachRepository soKhachRepository;
    @Mock GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock ThanhToanRepository thanhToanRepository;
    @Mock EncryptionService encryptionService;
    @Mock AuditLogService auditLogService;
    @Spy Clock clock = Clock.fixed(Instant.parse("2026-10-01T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
    @InjectMocks DatPhongServiceImpl service;

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
}
```

> `DatPhongServiceImpl` hiện gọi `LocalDate.now()` trực tiếp. Để test thời gian ổn định, Service phải nhận `Clock` qua constructor (bean `Clock.system(ZoneId.of("Asia/Ho_Chi_Minh"))` khai báo trong một lớp `@Configuration`).

---

## 4.1. UC06 — Tìm phòng trống

### TC-UC06-01 — Ngày và số đêm hợp lệ

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-11` · **Condition Ref:** `ROOM-COND-01`
**Feature Under Test:** `DatPhongServiceImpl.taoDatPhong()`, `HangPhongServiceImpl.timPhongTrong()`
**Technique:** Boundary Value (hôm nay = 2026-10-01 theo `FX-M2-09`)

| Check-in   | Check-out             | Kỳ vọng        | Hiện trạng   |
| ---------- | --------------------- | ---------------- | -------------- |
| 2026-09-30 | 2026-10-02            | 400 `ROOM-001` | 🟢 đã chặn  |
| 2026-10-01 | 2026-10-01            | 400 `ROOM-002` | 🟢 đã chặn  |
| 2026-10-01 | 2026-10-31 (30 đêm) | Hợp lệ         |                |
| 2026-10-01 | 2026-11-01 (31 đêm) | 400 `ROOM-003` | 🔴 chưa chặn |

**TDD Phase:** Hàng 1–2 trường hợp B (mutation: xóa `isBefore(today)`); hàng 4 trường hợp A.
**Current Status:** 🔴 Not written

---

### TC-UC06-02 — Phòng bảo trì không được tính vào tồn

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-21`
**Feature Under Test:** `sp_khoi_tao_ton_kho`
**Test File:** `integration/TonKhoPhongIT.java`
**TDD Phase:** 🟢 trường hợp B — mutation: sửa procedure bỏ điều kiện `service_status = 'IN_SERVICE'`

**Preconditions:** Hạng `hp-dlx` có `p-301` (`IN_SERVICE`), `p-303` (`OUT_OF_ORDER`).
**Test Steps:** `CALL sp_khoi_tao_ton_kho('2026-10-10','2026-10-10')`; đọc `allotment`.
**Expected Result (PASS):** `allotment = 1`.
**Current Status:** 🔴 Not written

---

### TC-UC06-03 — Rate limit tìm kiếm

Dùng chung **TC-CORE-09** với path `/api/hang-phong/con-trong`.

---

### TC-UC06-04 — Chỉ trả hạng còn chỗ **mọi** đêm trong khoảng

**Severity:** `HIGH` · **Oracle Source:** UC06 Main Flow bước 3–4
**Feature Under Test:** `HangPhongServiceImpl.timPhongTrong()` _(MỚI)_
**Test File:** `integration/TimPhongTrongIT.java`
**TDD Phase:** 🔴 RED

**Preconditions:** `ton_kho_phong` hạng `hp-dlx`: 10/10 `allotment 2, sold 1`; 11/10 `allotment 2, sold 2`. Hạng `hp-ste`: cả hai ngày `allotment 1, sold 0`.

**Expected Result (PASS):** Tìm 10/10 → 12/10 chỉ trả `hp-ste` với `soPhongCon = 1`. Tìm 10/10 → 11/10 trả cả hai, `hp-dlx` có `soPhongCon = 1`.
**Implementation Note:** Ngày không có dòng tồn kho coi như 0 chỗ (ADR-005).
**Current Status:** 🔴 Not written

---

### TC-UC06-05 — Số khách vượt sức chứa bị từ chối

**Severity:** `MEDIUM` · **Oracle Source:** UC06 BR06-3
**Feature Under Test:** `taoDatPhong()`, `timPhongTrong()`
**TDD Phase:** 🔴 RED — trường hợp A

| numAdults | numChildren | Hạng `FX-M2-01` (2 + 1) | Kỳ vọng        |
| --------- | ----------- | -------------------------- | ---------------- |
| 2         | 1           |                            | Hợp lệ         |
| 3         | 0           |                            | 400 `ROOM-004` |
| 2         | 2           |                            | 400 `ROOM-004` |

**Current Status:** 🔴 Not written

---

## 4.2. UC07 — Đặt phòng & cọc

### TC-UC07-01 — Hai mươi khách tranh phòng cuối cùng, chỉ một người thắng

**Severity:** `CRITICAL` · **CWE:** `CWE-362 — Race Condition`
**Feature Under Test:** `DatPhongServiceImpl.taoDatPhong()` + `TonKhoPhongRepository.giuCho()`
**Test File:** `integration/DatPhongConcurrencyIT.java` (extends `MySqlContainerBase`, `@SpringBootTest`)
**TDD Phase:** 🔴 RED — trường hợp A
**Condition Ref:** `ROOM-COND-03`
**Oracle Source:** `BR-BIZ-12`, UC07 BR07-1, ADR-005

**Preconditions:** `FX-M2-10`; 20 tài khoản `ACTIVE` `k01@test.local` … `k20@test.local`.

```java
@Test
@DisplayName("TC-UC07-01 | BR-BIZ-12 | 20 khách tranh 1 phòng, chỉ 1 thành công")
void TC_UC07_01_dongThoi_chiMotDonThanhCong() throws Exception {
    int n = 20;
    ExecutorService pool = Executors.newFixedThreadPool(n);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<Boolean>> results = new ArrayList<>();
    for (int i = 1; i <= n; i++) {
        String email = String.format("k%02d@test.local", i);
        results.add(pool.submit(() -> {
            start.await();
            try {
                datPhongService.taoDatPhong(requestDlx("2026-10-10", "2026-10-11"), email);
                return true;
            } catch (CommonException e) {
                return false;
            }
        }));
    }
    start.countDown();
    long thanhCong = 0;
    for (Future<Boolean> f : results) if (f.get(30, TimeUnit.SECONDS)) thanhCong++;
    pool.shutdown();

    assertThat(thanhCong).isEqualTo(1);                                     // Oracle: BR-BIZ-12
    Integer sold = jdbcTemplate.queryForObject(
            "SELECT sold FROM ton_kho_phong WHERE hang_phong_id='hp-dlx' AND stay_date='2026-10-10'",
            Integer.class);
    assertThat(sold).isEqualTo(1);
}
```

**Expected Result (PASS):** Đúng 1 đơn; `sold = 1`; 19 lần nhận `ROOM-005`.
**Expected Result (FAIL):** 20 đơn được tạo — overbooking.
**Implementation Note:** Chạy 3 lần liên tiếp phải xanh cả 3 (§11.4 TDS) để loại trừ may mắn.
**Current Status:** 🔴 Not written

---

### TC-UC07-02 — Đơn chưa cọc sau 10 phút bị hủy và trả tồn kho

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-13`, UC07 EF07-B, L2
**Feature Under Test:** `DatPhongServiceImpl.huyDonQuaHanGiuCho()` _(MỚI)_
**TDD Phase:** 🔴 RED

| Case | `createdAt` so với `FX-M2-09` | Status        | Kỳ vọng                               |
| ---- | ---------------------------------- | ------------- | --------------------------------------- |
| a    | −11 phút                         | `PENDING`   | `CANCELLED`, `traCho()` gọi 1 lần |
| b    | −9 phút                          | `PENDING`   | Giữ nguyên                            |
| c    | −30 phút                         | `CONFIRMED` | Giữ nguyên                            |

**Current Status:** 🔴 Not written

---

### TC-UC07-03 — Tiền cọc 30% làm tròn 2 chữ số; tạo đơn ở `PENDING`

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-14`, UC07 BR07-2, L1
**Feature Under Test:** `taoDatPhong()`
**TDD Phase:** 🔴 RED cho phần làm tròn; 🟢 trường hợp B cho `status = PENDING`

**Test Steps:**

1. Hạng giá `3333333.33`, 1 đêm.
2. Capture `DatPhong` được lưu.

**Expected Result (PASS):** `depositAmount = 1000000.00` (scale 2, HALF_UP); `status = PENDING`.
**Expected Result (FAIL):** `depositAmount = 999999.999` (scale 3) do `BigDecimal.valueOf(0.3)` không làm tròn.
**Current Status:** 🔴 Not written

---

### TC-UC07-04 — Hủy khi còn hơn 48 giờ: hoàn 100% cọc

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-15`, UC07 AF07-A, L8
**Feature Under Test:** `huyDatPhongWithPolicy()`
**TDD Phase:** 🔴 RED

**Preconditions:** `FX-M2-09` (01/10 10:00); đơn `CONFIRMED`, check-in 04/10, cọc 1.680.000.
**Expected Result (PASS):** Còn 62 giờ → `refundAmount = 1680000.00`, `status = CANCELLED`, `cancelledAt` = thời điểm Clock, `traCho()` gọi 1 lần.
**Boundary:** check-in 03/10 lúc 00:00 → còn 38 giờ → TC-UC07-05.
**Current Status:** 🔴 Not written

---

### TC-UC07-05 — Hủy trong vòng 48 giờ: không hoàn cọc

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-16`, UC07 AF07-B

| Clock          | Check-in (00:00) | Giờ còn lại | refundAmount          |
| -------------- | ---------------- | -------------- | --------------------- |
| 01/10 00:00:00 | 03/10            | 48h00m00s      | `0.00` (≤ 48)      |
| 30/09 23:59:59 | 03/10            | 48h00m01s      | `1680000.00` (> 48) |

**Current Status:** 🔴 Not written

---

### TC-UC07-06 — Tiền lưu DECIMAL(15,2)

**Severity:** `MEDIUM` · **Oracle Source:** `BR-DATA-02`
**Test File:** `integration/SchemaIT.java`
**TDD Phase:** 🟢 trường hợp B — mutation: đổi cột thành `DOUBLE` trên container

```sql
SELECT DATA_TYPE, NUMERIC_PRECISION, NUMERIC_SCALE FROM information_schema.COLUMNS
WHERE TABLE_NAME='dat_phong' AND COLUMN_NAME IN ('deposit_amount','estimated_total','refund_amount');
-- Kỳ vọng: decimal, 15, 2
```

**Current Status:** 🔴 Not written

---

### TC-UC07-07 — Mã đơn là UUID v4

Dùng cùng kiểu kiểm tra TC-UC01-05 cho `dat_phong.id`. Trường hợp B.

---

### TC-UC07-08 — Máy trạng thái đơn không cho nhảy cóc

**Severity:** `HIGH` · **Oracle Source:** `BR-DATA-08`, TDS §6.4
**Feature Under Test:** `xacNhanDatPhong()`, `huyDatPhongWithPolicy()`, `checkInLuuTru()`
**Technique:** State Transition
**TDD Phase:** 🔴 RED — trường hợp A

| Method                    | Status nguồn   | Kỳ vọng                              |
| ------------------------- | --------------- | -------------------------------------- |
| `xacNhanDatPhong`       | `PENDING`     | → `CONFIRMED`                       |
| `xacNhanDatPhong`       | `CANCELLED`   | 409 `ROOM-007` (hiện đổi được) |
| `xacNhanDatPhong`       | `CHECKED_OUT` | 409                                    |
| `huyDatPhongWithPolicy` | `CHECKED_IN`  | 409 (hiện hủy được)               |
| `huyDatPhongWithPolicy` | `CHECKED_OUT` | 409                                    |
| `checkInLuuTru`         | `PENDING`     | 409 (hiện check-in được)           |
| `checkInLuuTru`         | `CANCELLED`   | 409                                    |

**Current Status:** 🔴 Not written

---

### TC-UC07-09 — Gửi lại cùng `Idempotency-Key` không tạo giao dịch thứ hai

**Severity:** `CRITICAL` · **Oracle Source:** `BR-TECH-02`, ADR-007
**Feature Under Test:** `khoiTaoThanhToanCoc()`; `SePayWebhookController`
**TDD Phase:** 🔴 RED

**Test Steps:**

1. Gọi `khoiTaoThanhToanCoc("dp-001","khach01@test.local","key-1")` hai lần.
2. Webhook `FX-M2-12` gửi hai lần.

**Expected Result (PASS):** Bảng `thanh_toan` có đúng 1 dòng `payment_code` tương ứng; lần 2 trả cùng kết quả lần 1. Webhook lần 2 trả 200 nhưng không đổi dữ liệu.
**Current Status:** 🔴 Not written

---

### TC-UC07-10 — Webhook sai chữ ký bị từ chối (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A08:2021 — Software and Data Integrity Failures` · **CWE:** `CWE-345 — Insufficient Verification of Data Authenticity`
**Feature Under Test:** `POST /api/webhooks/sepay` _(MỚI)_
**TDD Phase:** 🔴 RED
**Oracle Source:** `BR-TECH-03`, L10

**Test Steps (Attack Simulation):** Gửi `FX-M2-12` với chữ ký sai hoặc thiếu.
**Expected Result (PASS):** 401 `ROOM-009`; đơn vẫn `PENDING`; không có dòng `thanh_toan` `SUCCEEDED`.
**Expected Result (FAIL):** Đơn chuyển `CONFIRMED` — kẻ tấn công tự xác nhận đơn không trả tiền.
**Current Status:** 🔴 Not written

---

### TC-UC07-11 — Timeout cổng thanh toán 30 giây

**Severity:** `MEDIUM` · **Oracle Source:** `BR-TECH-05`
**Ghi chú:** Luồng SePay VietQR là **khách chuyển khoản, cổng gọi webhook về**. Backend không chủ động gọi cổng khi khởi tạo, nên timeout chỉ áp dụng nếu sau này có API tra cứu trạng thái giao dịch (UC07 EF07-C). Hoãn đến khi có API đó.
**Current Status:** ⏸ Hoãn

---

### TC-UC07-12 — Không xem được đơn của người khác (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021` · **CWE:** `CWE-639`
**Feature Under Test:** `GET /api/dat-phong/{id}`, `layChiTietDatPhong(id, username, isStaff)`
**Test File:** `controller/DatPhongControllerSecurityTest.java`
**TDD Phase:** 🔴 RED — trường hợp A
**Oracle Source:** `BR-LEGAL-06`

| Người gọi      | Đơn                     | Kỳ vọng        |
| ----------------- | ------------------------- | ---------------- |
| `u-002` (GUEST) | `dp-001` của `u-001` | 403 `ROOM-008` |
| `u-001`         | `dp-001`                | 200              |
| Lễ tân          | `dp-001`                | 200              |

**Expected Result (FAIL):** `u-002` nhận 200 kèm tên, email, SĐT của `u-001`.
**Current Status:** 🔴 Not written

---

### TC-UC07-13 — Không hủy, sửa được đơn của người khác (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021`
**Feature Under Test:** `PUT /api/dat-phong/{id}/cancel`, `PUT /api/dat-phong/{id}/sua-pending`
**Oracle Source:** `BR-LEGAL-06`

**Test Steps (Attack Simulation):** `u-002` gọi hủy và sửa `dp-001`.
**Expected Result (PASS):** 403; `dp-001` giữ nguyên.
**Expected Result (FAIL):** Đơn của `u-001` bị hủy — khách mất phòng.
**Current Status:** 🔴 Not written

---

### TC-UC07-14 — Không xác nhận được đơn khi chưa trả tiền (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A04:2021 — Insecure Design` · **CWE:** `CWE-840 — Business Logic Errors`
**Feature Under Test:** `POST /api/dat-phong/{id}/thanh-toan-coc`
**TDD Phase:** 🔴 RED — trường hợp A, **ưu tiên số 1**
**Oracle Source:** `BR-BIZ-14` ("chỉ sau khi cọc thành công"), ADR-007

**Test Steps (Attack Simulation):**

1. Gọi endpoint **không có token**.
2. Gọi endpoint với token chủ đơn, **không có** webhook sau đó.

**Expected Result (PASS):** Bước 1 → 401. Bước 2 → 200 với `status = INITIATED` của thanh toán; `dat_phong.status` **vẫn `PENDING`**.
**Expected Result (FAIL):** Bước 1 trả 200 và đơn thành `CONFIRMED`.
**Current Status:** 🔴 Not written

---

### TC-UC07-15 — Đặt phòng online yêu cầu tài khoản ACTIVE

**Severity:** `HIGH` · **Oracle Source:** UC07 Precondition, `BR-BIZ-04`, L6
**Feature Under Test:** `SecurityConfig`, `taoDatPhong()`

| Người gọi                  | Kỳ vọng        |
| ----------------------------- | ---------------- |
| Không token                  | 401              |
| User `PENDING_VERIFICATION` | 403 `ROOM-006` |
| User `ACTIVE`               | 201              |

**Current Status:** 🔴 Not written — **chờ BA xác nhận L6 trước khi viết**

---

## 4.3. UC08 — Dashboard

### TC-UC08-01 — Chỉ nhân viên lễ tân trở lên xem được

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-06`
**Feature Under Test:** `GET /api/dat-phong/admin/all`, `/admin/dashboard`
**TDD Phase:** 🟢 trường hợp B cho `admin/all` — mutation: bỏ `@PreAuthorize`; 🔴 cho `dashboard`

| Vai trò                     | Kỳ vọng |
| ---------------------------- | --------- |
| GUEST, FNB_STAFF, TOUR_GUIDE | 403       |
| RECEPTIONIST, MANAGER, ADMIN | 200       |

**Current Status:** 🔴 Not written

---

### TC-UC08-02 — HTTPS

Thủ công, cùng TC-UC01-07.

---

### TC-UC08-03 — Dashboard trả đúng 3 danh sách

**Severity:** `MEDIUM` · **Oracle Source:** UC08 Main Flow bước 2
**Feature Under Test:** `layBangDieuKhien(LocalDate)` _(MỚI)_

**Preconditions (ngày 2026-10-01):**

| Đơn | Status         | Check-in | Check-out |
| ----- | -------------- | -------- | --------- |
| A     | `CONFIRMED`  | 01/10    | 03/10     |
| B     | `CHECKED_IN` | 29/09    | 01/10     |
| C     | `CHECKED_IN` | 30/09    | 05/10     |
| D     | `CONFIRMED`  | 02/10    | 04/10     |
| E     | `CANCELLED`  | 01/10    | 02/10     |

**Expected Result (PASS):** `denHomNay = [A]`, `diHomNay = [B]`, `dangO = [B, C]`. D và E không xuất hiện.
**Current Status:** 🔴 Not written

---

## 4.4. UC09 — Check-in & Check-out

### TC-UC09-01 — Không check-in khi thiếu khai báo lưu trú

**Severity:** `CRITICAL` · **Legal:** Luật Cư trú 2020, TT 55/2021 · **Condition Ref:** `ROOM-COND-10`
**Feature Under Test:** `DatPhongServiceImpl.checkInLuuTru()`
**TDD Phase:** 🔴 RED — trường hợp A
**Oracle Source:** `BR-LEGAL-11` ("Không được Check-in nếu thiếu bất kỳ trường nào")

```java
@Test
@DisplayName("TC-UC09-01 | BR-LEGAL-11 | Danh sách khai báo rỗng thì không được check-in")
void TC_UC09_01_checkIn_khongKhaiBao_biChan() {
    HangPhong hang = Fixtures.hangDeluxe();
    Phong p301 = Fixtures.phong("p-301", "301", hang, OccupancyStatus.VACANT,
            HousekeepingStatus.CLEAN, ServiceStatus.IN_SERVICE);
    DatPhong dp = Fixtures.donCoChiTiet("dp-001", Fixtures.khach("u-001", "khach01@test.local"),
            BookingStatus.CONFIRMED, hang, null);
    when(datPhongRepository.findById("dp-001")).thenReturn(Optional.of(dp));
    when(phongRepository.findById("p-301")).thenReturn(Optional.of(p301));
    when(chiTietDatPhongRepository.findById("ct-dp-001")).thenReturn(Optional.of(dp.getDetails().get(0)));

    CheckInRequest req = new CheckInRequest();          // @Data → có setter
    req.setChiTietDatPhongId("ct-dp-001");
    req.setPhongId("p-301");
    req.setContactIdNumber("000000000123");
    req.setDanhSachKhach(List.of());                    // rỗng

    assertThatThrownBy(() -> service.checkInLuuTru("dp-001", req, "letan01@test.local"))
            .isInstanceOf(CommonException.class)
            .hasMessageContaining("khai báo lưu trú");                        // Oracle: BR-LEGAL-11
    assertThat(dp.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
    verify(phongRepository, never()).save(any());
}
```

**Expected Result (FAIL):** Check-in thành công, đơn thành `CHECKED_IN`.
**Current Status:** 🔴 Not written

---

### TC-UC09-02 — Xuất danh sách tạm trú hằng ngày

Thuộc M5 UC24 → xem **EIS-G2-BILL-TDD-001 TC-UC24-01**.

---

### TC-UC09-03 — Không có đường xóa dữ liệu tạm trú trước 2 năm

**Severity:** `MEDIUM` · **Oracle Source:** `BR-LEGAL-13`
**Loại:** Review code tĩnh.
**Steps:** `git grep -n "khaiBaoLuuTruRepository.delete" -- 05_Development/backend/src/main` → không có kết quả. `ON DELETE CASCADE` từ `chi_tiet_dat_phong` chỉ kích hoạt khi xóa đơn, mà đơn không bao giờ bị xóa (BR-DATA-04).
**Current Status:** 🔴 Not written

---

### TC-UC09-04 — Khách nước ngoài phải dùng Hộ chiếu

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-14`
**Feature Under Test:** `checkInLuuTru()`
**TDD Phase:** 🔴 RED

| Khai báo                      | Kỳ vọng        |
| ------------------------------ | ---------------- |
| `FX-M2-07` (Việt Nam, CCCD) | Hợp lệ         |
| `FX-M2-08` (Japan, CCCD)     | 400 `ROOM-011` |
| Japan, PASSPORT                | Hợp lệ         |

**Implementation Note:** So `nationality` theo danh sách chuẩn hóa (`"Việt Nam"`, `"Vietnam"`, `"VN"`). Đề xuất lưu mã ISO `VN` để tránh sai chính tả.
**Current Status:** 🔴 Not written

---

### TC-UC09-05 — Đẩy dữ liệu lên cổng Bộ Công An trong 24 giờ

**Oracle Source:** `BR-LEGAL-15` (🟡 "nếu có tích hợp")
**Current Status:** ⏸ Ngoài phạm vi đồ án — không có API công khai để tích hợp

---

### TC-UC09-06, TC-UC09-07 — Giờ check-in 14:00 và check-out 12:00

**Severity:** `LOW` · **Oracle Source:** `BR-BIZ-17`, `BR-BIZ-18`, L8
**Feature Under Test:** Cấu hình `app.front-desk.check-in-time`, `check-out-time`; response `DatPhongResponse` trả giờ chuẩn
**Expected Result (PASS):** Response xác nhận đặt phòng có `gioNhanPhong = "14:00"`, `gioTraPhong = "12:00"`. Phụ thu không nằm trong phạm vi.
**Current Status:** 🔴 Not written

---

### TC-UC09-08 — Chặn check-out khi Folio còn nợ

**Severity:** `CRITICAL` · **Condition Ref:** `ROOM-COND-11`
**Feature Under Test:** `DatPhongServiceImpl.checkOutLuuTru()`
**Test File:** `service/impl/DatPhongServiceImplTest.java` + `integration/CheckOutGateIT.java`
**TDD Phase:** 🔴 RED — trường hợp A
**Oracle Source:** `BR-BIZ-19`, UC09 EX1, EF09-B, Screen_Flow §5.2

```java
@ParameterizedTest
@ValueSource(strings = {"1200000.00", "0.01", "-50000.00"})
@DisplayName("TC-UC09-08 | BR-BIZ-19 | Folio khác 0 thì không cho check-out")
void TC_UC09_08_checkOut_folioKhacKhong_biChan(String balance) {
    HangPhong hang = Fixtures.hangDeluxe();
    Phong p301 = Fixtures.phong("p-301", "301", hang, OccupancyStatus.OCCUPIED,
            HousekeepingStatus.CLEAN, ServiceStatus.IN_SERVICE);
    DatPhong dp = Fixtures.donCoChiTiet("dp-002", Fixtures.khach("u-001", "khach01@test.local"),
            BookingStatus.CHECKED_IN, hang, p301);
    when(datPhongRepository.findById("dp-002")).thenReturn(Optional.of(dp));
    when(soKhachRepository.laySoDuFolio("dp-002")).thenReturn(Optional.of(new BigDecimal(balance)));

    assertThatThrownBy(() -> service.checkOutLuuTru("dp-002", "letan01@test.local", true))
            .isInstanceOf(CommonException.class)
            .hasMessageStartingWith("Không thể đóng phòng!")                     // Oracle: Screen_Flow §5.2
            .extracting("httpStatus").isEqualTo(HttpStatus.CONFLICT);
    assertThat(dp.getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
    assertThat(p301.getOccupancyStatus()).isEqualTo(OccupancyStatus.OCCUPIED);
}
```

**Expected Result (PASS):** Cả 3 giá trị đều bị chặn, kể cả số dư âm.
**Expected Result (FAIL):** Đơn thành `CHECKED_OUT`, phòng `VACANT` — **thất thoát doanh thu**.
**Integration:** Dùng `FX-M2-11` trên MySQL thật để chứng minh view `v_so_du_folio` trả đúng 1.200.000.
**Current Status:** 🔴 Not written

---

### TC-UC09-09 — Bắt buộc gán phòng vật lý

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-22`
**Feature Under Test:** `CheckInRequest.phongId` `@NotBlank`
**TDD Phase:** 🟢 trường hợp B — mutation: bỏ `@NotBlank`
**Test Steps:** Validate `CheckInRequest` có `phongId = ""` → 1 vi phạm, message "Số phòng được gán không được để trống".
**Current Status:** 🔴 Not written

---

### TC-UC09-10 — Check-in đúng `CONFIRMED → CHECKED_IN`; check-out đúng `CHECKED_IN → CHECKED_OUT`

**Severity:** `HIGH` · **Oracle Source:** `BR-DATA-08`, L3
**TDD Phase:** Phần check-in 🔴 (xem TC-UC07-08); phần check-out 🟢 trường hợp B (mutation: bỏ `if (status != CHECKED_IN)`)
**Expected Result (PASS):** Check-out từ `CONFIRMED` → 409. Sau check-out hợp lệ: `CHECKED_OUT` (không phải `COMPLETED`).
**Current Status:** 🔴 Not written

---

### TC-UC09-11 — Chi tiết đặt phòng phải thuộc đúng đơn (SECURITY)

**Severity:** `HIGH` · **OWASP:** `A01:2021`
**Feature Under Test:** `checkInLuuTru()`
**TDD Phase:** 🔴 RED — trường hợp A (G22)

**Test Steps (Attack Simulation):** Check-in `dp-001` nhưng truyền `chiTietDatPhongId` của `dp-999`.
**Expected Result (PASS):** 400 `ROOM-014`; `ct` của `dp-999` không bị gán phòng.
**Expected Result (FAIL):** Phòng bị gán vào đơn của người khác.
**Current Status:** 🔴 Not written

---

### TC-UC09-12 — Check-in mở Folio và ghi thời điểm, người thực hiện

**Severity:** `CRITICAL` · **Oracle Source:** UC09 bước 6, 8; `BR-DATA-06`
**Feature Under Test:** `checkInLuuTru()`
**TDD Phase:** 🔴 RED — trường hợp A

**Expected Result (PASS):**

- `verify(soKhachRepository).save(argThat(sk -> sk.getDatPhong() == dp && sk.getStatus() == OpenClosedStatus.OPEN))`
- `ct.getActualCheckIn()` = thời điểm Clock; `ct.getCheckedInBy().getEmail()` = lễ tân
- `folioNumber` dài ≤ 20 ký tự
- Có đúng 1 lời gọi `insertFolioTransaction(..., "PAYMENT", "CREDIT", <tổng cọc SUCCEEDED>, ...)`; nếu chưa thu cọc (walk-in trả sau) thì không có dòng này (Oracle: `BR-BIZ-41`, Screen_Flow BF-02)

**Expected Result (FAIL):** Không có Folio → M3 `chargeToRoom()` trả "Khong tim thay hoa don luu tru dang mo".
**Current Status:** 🔴 Not written

---

### TC-UC09-13 — Khách chỉ tự check-out được đơn của mình (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021`
**Feature Under Test:** `POST /api/dat-phong/{id}/check-out-guest`
**Oracle Source:** `BR-LEGAL-06`
**Test Steps:** `u-002` gọi check-out `dp-002` của `u-001`.
**Expected Result (PASS):** 403; `dp-002` vẫn `CHECKED_IN`.
**Current Status:** 🔴 Not written

---

### TC-UC09-14 — Đổi phòng chỉ sang phòng sẵn sàng

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-21`, BR10-1
**Feature Under Test:** `doiPhongLuuTru()`

| Phòng mới                 | Kỳ vọng                                          |
| --------------------------- | -------------------------------------------------- |
| `FX-M2-02` (sẵn sàng)   | Thành công; phòng cũ → `VACANT` + `DIRTY` |
| `FX-M2-03` (DIRTY)        | 409 `ROOM-012`                                   |
| `FX-M2-04` (OUT_OF_ORDER) | 409 `ROOM-012`                                   |
| Phòng `OCCUPIED`         | 409 `ROOM-012`                                   |

**Current Status:** 🔴 Not written

---

### TC-UC09-15 — Validation lan xuống từng khách trong danh sách

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-11`
**Feature Under Test:** `CheckInRequest.danhSachKhach` (cần `@Valid`)
**TDD Phase:** 🔴 RED — trường hợp A

**Test Steps:** Validate `CheckInRequest` có 1 khách thiếu `dateOfBirth`.
**Expected Result (PASS):** Có vi phạm với path `danhSachKhach[0].dateOfBirth`.
**Expected Result (FAIL):** 0 vi phạm, vì annotation của `GuestDeclarationDto` không được kiểm khi thiếu `@Valid` trên field danh sách.
**Current Status:** 🔴 Not written

---

### TC-UC09-16 — CCCD khai báo được mã hóa và response chỉ có bản che

**Severity:** `CRITICAL` · **Legal:** NĐ 356/2025 Điều 4 · **Oracle Source:** `BR-LEGAL-01`, `BR-LEGAL-06`, L7

**Test Steps:**

1. Check-in hợp lệ với `FX-M2-07`; mock `encrypt("000000000123")` trả `{9,9,9}`.
2. Capture `KhaiBaoLuuTru`: `idNumberEncrypted = {9,9,9}`.
3. Đặt `SecurityContext` là ADMIN, gọi `layChiTietDatPhong`.

**Expected Result (PASS):** `idNumberEncrypted` không bằng `"000000000123".getBytes(UTF_8)`. Response ADMIN có `idNumberMasked` dạng `"********0123"`.
**Expected Result (FAIL):** Byte UTF-8 của số gốc; ADMIN thấy số đầy đủ.
**Current Status:** 🔴 Not written

---

### TC-UC09-17 — Check-out hợp lệ đóng Folio, phòng chuyển `VACANT` + `DIRTY`

**Severity:** `HIGH` · **Oracle Source:** UC09 Check-out bước 6
**Preconditions:** `laySoDuFolio` trả `0.00`; `findByDatPhong_IdAndStatus` trả Folio OPEN.

**Expected Result (PASS):**

| Kiểm tra                                            | Giá trị                                     |
| ---------------------------------------------------- | --------------------------------------------- |
| `dat_phong.status`                                 | `CHECKED_OUT`                               |
| `phong.occupancy_status` / `housekeeping_status` | `VACANT` / `DIRTY` (hiện giữ `CLEAN`) |
| `so_khach.status`, `closed_at`                   | `CLOSED`, thời điểm Clock                |
| `ct.actual_check_out`, `checked_out_by`          | Có giá trị                                 |
| `nhat_ky_thong_bao`                                | Có dòng mời đánh giá                    |

**Current Status:** 🔴 Not written

---

## 4.5. UC10 — Trạng thái phòng

### TC-UC10-01 — Vòng đời housekeeping không nhảy cóc

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-20`, TDS §6.4
**Feature Under Test:** `PhongServiceImpl.updateTrangThai()`
**Technique:** State Transition
**TDD Phase:** 🔴 RED — trường hợp A

| Từ       | Sang          | Kỳ vọng `response.getCode()` |
| --------- | ------------- | -------------------------------- |
| `DIRTY` | `CLEAN`     | 200                              |
| `CLEAN` | `INSPECTED` | 200                              |
| `DIRTY` | `INSPECTED` | 422 `ROOM-015`                 |
| `CLEAN` | `DIRTY`     | 200                              |

**Current Status:** 🔴 Not written

---

### TC-UC10-02 — Không gán phòng bảo trì hoặc chưa sạch khi check-in

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-21`, UC10 BR10-1, UC09 EF09-A
**Technique:** Decision Table

| Phòng       | occupancy | housekeeping | service        | Kỳ vọng        |
| ------------ | --------- | ------------ | -------------- | ---------------- |
| `FX-M2-02` | VACANT    | CLEAN        | IN_SERVICE     | Check-in được |
| —           | VACANT    | INSPECTED    | IN_SERVICE     | Check-in được |
| `FX-M2-03` | VACANT    | DIRTY        | IN_SERVICE     | 409 `ROOM-012` |
| `FX-M2-04` | VACANT    | CLEAN        | OUT_OF_ORDER   | 409              |
| —           | VACANT    | CLEAN        | OUT_OF_SERVICE | 409              |
| —           | OCCUPIED  | CLEAN        | IN_SERVICE     | 409              |

**TDD Phase:** 🔴 RED — hiện chỉ kiểm cùng hạng phòng.
**Current Status:** 🔴 Not written

---

### TC-UC10-03 — Không đưa phòng có khách vào bảo trì

**Severity:** `MEDIUM` · **Oracle Source:** TDS §2.5
**TDD Phase:** 🟢 trường hợp B — mutation: xóa khối `if (... OCCUPIED)` trong `updateTrangThai`
**Expected Result (PASS):** `response.getCode() = 400`, message chứa "đang có khách".
**Current Status:** 🔴 Not written

---

### TC-UC10-04 — Lỗi trả đúng HTTP status

**Severity:** `LOW` · **Oracle Source:** Coding Convention §3
**Feature Under Test:** `PhongController`
**Test Steps:** `PATCH /api/phong/khong-ton-tai/trang-thai` với vai trò RECEPTIONIST.
**Expected Result (PASS):** HTTP 404.
**Expected Result (FAIL):** HTTP 200, body `code = 404`.
**Current Status:** 🔴 Not written

---

## 5. Red-Green-Refactor Tracker

| TC ID                                  | Test File                                     | Case  | 🔴 RED  | 🟢 GREEN | 🔵 REFACTOR                                         |
| -------------------------------------- | --------------------------------------------- | ----- | ------- | -------- | --------------------------------------------------- |
| TC-UC06-01                             | `service/impl/DatPhongServiceImplTest`      | A + B | `[ ]` |          |                                                     |
| TC-UC06-02                             | `integration/TonKhoPhongIT`                 | B     | `[ ]` |          |                                                     |
| TC-UC06-04                             | `integration/TimPhongTrongIT`               | A     | `[ ]` |          |                                                     |
| TC-UC06-05                             | `service/impl/DatPhongServiceImplTest`      | A     | `[ ]` |          |                                                     |
| TC-UC07-01                             | `integration/DatPhongConcurrencyIT`         | A     | `[ ]` |          |                                                     |
| TC-UC07-02…05, 08                     | `service/impl/DatPhongServiceImplTest`      | A     | `[ ]` |          | Gộp `huyDatPhong` vào `huyDatPhongWithPolicy` |
| TC-UC07-06, 07                         | `integration/SchemaIT`                      | B     | `[ ]` |          |                                                     |
| TC-UC07-09, 10                         | `controller/SePayWebhookControllerTest`     | A     | `[ ]` |          |                                                     |
| TC-UC07-12…15                         | `controller/DatPhongControllerSecurityTest` | A     | `[ ]` |          |                                                     |
| TC-UC08-01                             | `controller/DatPhongControllerSecurityTest` | A + B | `[ ]` |          |                                                     |
| TC-UC08-03                             | `service/impl/DatPhongServiceImplTest`      | A     | `[ ]` |          |                                                     |
| TC-UC09-01, 04, 08, 10…12, 14, 16, 17 | `service/impl/DatPhongServiceImplTest`      | A     | `[ ]` |          | Tách `CheckInValidator` nếu method quá dài    |
| TC-UC09-08 (IT)                        | `integration/CheckOutGateIT`                | A     | `[ ]` |          |                                                     |
| TC-UC09-09, 15                         | `dto/CheckInRequestValidationTest`          | B / A | `[ ]` |          |                                                     |
| TC-UC09-13                             | `controller/DatPhongControllerSecurityTest` | A     | `[ ]` |          |                                                     |
| TC-UC10-01, 03                         | `service/impl/PhongServiceImplTest`         | A / B | `[ ]` |          |                                                     |
| TC-UC10-02                             | `service/impl/DatPhongServiceImplTest`      | A     | `[ ]` |          |                                                     |
| TC-UC10-04                             | `controller/PhongControllerTest`            | A     | `[ ]` |          |                                                     |

### 5.1. Red Gate Protocol (GATE-2)

| TC ID                   | Stub / Code                            | Expected | Actual          | Root Cause nếu PASS                                |
| ----------------------- | -------------------------------------- | -------- | --------------- | --------------------------------------------------- |
| Nhóm A                 | Code hiện tại hoặc stub             | 🔴 FAIL  | ☐ FAIL ☐ PASS | ☐ Tautology ☐ Shared state ☐ Hallucinated import |
| TC-UC06-01 (hàng 1–2) | mutation: xóa kiểm ngày             | 🔴       | ☐              |                                                     |
| TC-UC06-02              | mutation: procedure bỏ `IN_SERVICE` | 🔴       | ☐              |                                                     |
| TC-UC07-06              | mutation: cột `DOUBLE`              | 🔴       | ☐              |                                                     |
| TC-UC09-09              | mutation: bỏ `@NotBlank phongId`    | 🔴       | ☐              |                                                     |
| TC-UC10-03              | mutation: xóa khối chặn OCCUPIED    | 🔴       | ☐              |                                                     |

**Red Gate Evidence:** Log `07_Reports/red-gate/EIS-G2-ROOM-TDD-001.log` · Tất cả FAIL? ☐ Yes → GATE-2 PASS

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [ ] `EIS-G2-ROOM-IMP-001` đã review
- [ ] BA xác nhận L1 (tỷ lệ cọc), L6 (bắt đăng nhập), L8 (mốc 48 giờ)
- [ ] ADR-005, ADR-007 `Accepted`
- [ ] CORE Chặng 0, 1 đã merge; Docker chạy được cho integration test

### Exit Criteria (DoD)

- [ ] `.\mvnw.cmd -Dtest="DatPhong*Test,Phong*Test,*CheckIn*,*SePay*" test` xanh
- [ ] `DatPhongConcurrencyIT` xanh 3 lần liên tiếp
- [ ] Coverage ≥ 80% dòng cho `DatPhongServiceImpl`
- [ ] 4 truy vấn đối soát ở TDS §14.1 trả 0 dòng trên dữ liệu seed
- [ ] TC-UC07-14 và TC-UC09-08 xanh trước demo

**Exit Criteria bổ sung — CASE 2.0:** Red Gate có bằng chứng · `test-compile` sạch · không có `static` không `final` · mọi assert quan trọng có comment Oracle.

### Suspension Criteria

- Tồn kho chưa khởi tạo trên DB test → dừng TC-UC07-01, TC-UC06-04
- BA chưa trả lời L6 → hoãn TC-UC07-15

---

## 7. Rollback Plan

```powershell
git revert <commit-hash>
mysql -u root -p hotel_management < 05_Development\database\hotel_management.sql
```

---

## 8. CASE 2.0 Anti-Pattern Detection (AI-Assisted TCs)

| AP-ID     | Anti-Pattern             | Dấu hiệu                                                           | Check                                                                                                          | Gate   |
| --------- | ------------------------ | -------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------ |
| AP-AI-001 | Unconstrained Generation | TC không có Oracle                                                 | ☑                                                                                                             | G-0    |
| AP-AI-002 | Green-from-Birth         | 5 TC nhóm B chưa mutation                                          | ☐ Chờ chạy                                                                                                  | G-2 ★ |
| AP-AI-003 | Implicit Decision        | Test dựa vào 50% cọc                                              | ☑ Dùng 30% theo L1, đọc từ cấu hình                                                                     | G-1    |
| AP-AI-004 | Layer Violation          | Test kiểm BR ở Controller                                          | ☑ Controller test chỉ kiểm 401/403/HTTP status                                                              | G-4    |
| AP-AI-005 | Hallucinated Contract    | `TonKhoPhongRepository`, `laySoDuFolio`, `ThanhToanRepository` | ☑ Đánh dấu MỚI trong TDS §8. Entity `TonKhoPhong` + khóa `HangPhongNgayId` đã xác minh tồn tại | G-3    |

| AP detected | TC ID | Mô tả | Fix action | Fixed? |
| ----------- | ----- | ------- | ---------- | ------ |
| —          | —    | —      | —         | —     |

---

## 9. Đề xuất bổ sung RTM

| Mã mới   | UC   | BR / Nguồn               | Mô tả                              |
| ---------- | ---- | ------------------------- | ------------------------------------ |
| TC-UC06-04 | UC06 | UC06 Main Flow            | Tìm phòng theo tồn kho mọi đêm |
| TC-UC06-05 | UC06 | UC06 BR06-3               | Sức chứa                           |
| TC-UC07-12 | UC07 | BR-LEGAL-06               | IDOR xem đơn                       |
| TC-UC07-13 | UC07 | BR-LEGAL-06               | IDOR hủy, sửa đơn                |
| TC-UC07-14 | UC07 | BR-BIZ-14, ADR-007        | Xác nhận không cần tiền         |
| TC-UC07-15 | UC07 | BR-BIZ-04                 | Bắt đăng nhập ACTIVE             |
| TC-UC08-03 | UC08 | UC08 Main Flow            | 3 danh sách dashboard               |
| TC-UC09-11 | UC09 | —                        | Chi tiết thuộc đúng đơn        |
| TC-UC09-12 | UC09 | UC09 bước 6, BR-DATA-06 | Mở Folio                            |
| TC-UC09-13 | UC09 | BR-LEGAL-06               | IDOR check-out khách                |
| TC-UC09-14 | UC09 | BR-BIZ-21                 | Đổi phòng                         |
| TC-UC09-15 | UC09 | BR-LEGAL-11               | Validation lồng                     |
| TC-UC09-16 | UC09 | BR-LEGAL-01, 06           | Mã hóa, che CCCD khai báo         |
| TC-UC09-17 | UC09 | UC09 Check-out bước 6   | Đóng Folio, phòng DIRTY           |
| TC-UC10-03 | UC10 | —                        | Không bảo trì phòng có khách   |
| TC-UC10-04 | UC10 | Coding Convention         | HTTP status                          |

---

_TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol._
