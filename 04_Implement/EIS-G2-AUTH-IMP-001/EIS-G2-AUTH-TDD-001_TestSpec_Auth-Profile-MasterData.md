# TEST-DRIVEN DEVELOPMENT SPECIFICATION
# Đặc tả Kiểm thử — Module 1: Xác thực, Hồ sơ, Master Data & Quyền xóa dữ liệu

**Document ID:** `EIS-G2-AUTH-TDD-001`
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
- [EIS-G2-AUTH-IMP-001](EIS-G2-AUTH-IMP-001_TDS_Auth-Profile-MasterData.md) — Technical Specification gốc
- [EIS-G2-CORE-TDD-000](../EIS-G2-CORE-IMP-000/EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) — Khung test dùng chung, quy ước tên, Red Gate cho code cũ
- [UseCase_Specifications.md](../../02_Requirements/UseCase/UseCase_Specifications.md) UC01–UC05
- [Business_Rules.md](../../02_Requirements/Context/Business_Rules.md), [RTM](../../02_Requirements/Requirements_Traceability_Matrix.md) §Module 1
- NĐ 356/2025/NĐ-CP Điều 4, 5, 6

> **Quy ước TDD:** Viết test → chạy thấy 🔴 → code → 🟢 → dọn code 🔵. Chi tiết cách chạy và cách qua Red Gate với code đã có: xem CORE-TDD §0.
> Dữ liệu `SYNTHETIC`: email đuôi `@test.local`, CCCD dải `000000000001`–`000000000999`.

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên] | Khởi tạo — TDD cho UC01–UC05 |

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

| Chỉ số | Giá trị |
|---|---|
| Tổng số test case | 40 |
| Test chắc chắn đỏ trên code hiện tại (trường hợp A) | 31 |
| Test có thể xanh ngay, cần mutation check (trường hợp B) | 9 |
| Test ưu tiên chạy đầu tiên | TC-UC02-07, TC-UC02-08 (lỗ hổng IDOR) |

**Người không chuyên code đọc thế nào?** Mỗi khối `TC-...` bên dưới là một "biên bản nghiệm thu". Đọc dòng **Expected Result (PASS)** để biết hệ thống phải cư xử ra sao. Cột 🔴/🟢 ở mục 5 cho biết biên bản đó đã đạt hay chưa.

---

## 1. Thông tin Module

| Field | Value |
|-------|-------|
| **Feature / Gap ID** | `G1` … `G24` trong TDS §2 |
| **Module** | `M1 — Identity & Access, Customer Profile, Catalog, Data Subject Rights` |
| **Spec gốc** | `EIS-G2-AUTH-IMP-001` |
| **Priority** | 🔴 P0 (IDOR, UC05) · 🟠 P1 (UC01 khóa tài khoản, UC03) · 🟡 P2 (UC04) |
| **Sprint** | `[điền theo 01_Planning/03_Sprint_Plan_&_Timeline.md]` |
| **Data Classification** | `Sensitive-PII` |
| **Compliance Scope** | NĐ 356/2025 Điều 4 (mã hóa), Điều 5 (quyền xóa), Điều 6 (đồng ý) |
| **Upstream Dependencies** | CORE: `CommonException(HttpStatus, String)`, `EncryptionService`, `AuditLogService` |
| **Downstream Consumers** | M2, M4 dùng `UserStatus.ACTIVE`; M5 dùng dữ liệu hóa đơn của user đã ẩn danh |

### 1.1. AI Generation Context (CASE 2.0)

| Field | Value |
|-------|-------|
| **AI Assisted?** | `Yes` |
| **Constraint Source** | `EIS-G2-AUTH-IMP-001 §17`, `ADR-001 §AI Prompt Constraint`, `EIS-G2-CORE-IMP-000 §17` |
| **Constraints Injected** | C1 danh tính từ `Authentication`; C2 CCCD qua `EncryptionService`; C3 consent trước khi lưu; C4 ẩn danh qua stored procedure; C5 enum thật |
| **Model** | `Claude — claude-fable-5-1` |
| **Trust Level** | `T2 → T3 (pending Red Gate)` |

---

## 2. Logic Issues Resolved

| # | Spec gốc (sai / thiếu) | Thực tế (schema / code) | Fix áp dụng trong test |
|---|---|---|---|
| L1 | UC01: `UNVERIFIED` → `VERIFIED` | Enum `UserStatus`: `PENDING_VERIFICATION`, `ACTIVE` | Assert theo enum thật |
| L2 | UC01 BR01-2: RS256 | HS256 | Không test thuật toán ký |
| L3 | UC03: `FB_STAFF` | Bảng `vai_tro`: `FNB_STAFF` | Fixture dùng `FNB_STAFF` |
| L4 | BR-BIZ-05 ngoại lệ MANAGER+ADMIN | Không có ràng buộc trong DB | TC-UC03-01 có một case được phép (`MANAGER`+`ADMIN`) |
| L5 | BR-LEGAL-04 email → SHA-256 | `sp_an_danh_hoa_khach` dùng email giả | TC-UC05-02 assert theo BR-LEGAL-04, chạy trên SP đã sửa |
| L6 | UC05 precondition chỉ nêu `CHECKED_OUT/CANCELLED` | BR-BIZ-10 chặn `CONFIRMED/CHECKED_IN` | Chặn cả `PENDING`, `CONFIRMED`, `CHECKED_IN` |
| L7 | RTM TC-UC05-06: cột `deleted_at` | Schema không có | Assert `status = ANONYMIZED` + `anonymized_at` khác NULL |
| L8 | RTM TC-UC01-03: refresh token HttpOnly | Hiện trả trong body | Assert header `Set-Cookie` chứa `HttpOnly` và body **không** có `refreshToken` |
| L9 | `AuthServiceImpl.login()` trả `BaseResponse` với `code` lỗi | Controller bọc `ResponseEntity.ok(...)` → HTTP 200 | TC-UC01-11 assert HTTP status thật, không chỉ `code` trong body |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
M1 bao gồm các layer được test:
├── Unit (Mockito, không DB)
│   ├── AuthServiceImpl              UC01
│   ├── HoSoKhachServiceImpl (MỚI)   UC02
│   ├── QuanLyTaiKhoanServiceImpl (MỚI) UC03
│   ├── HangPhongServiceImpl         UC04
│   └── YeuCauDuLieuServiceImpl      UC05
├── Validation (jakarta.validation Validator, không DB)
│   └── RegisterRequest, HangPhongRequest
├── Security / Web (MockMvc + spring-security-test, cần context)
│   └── NguoiDungController (gỡ), HoSoKhachController, AdminNguoiDungController
└── Integration (Testcontainers MySQL)
    └── sp_an_danh_hoa_khach (đã sửa)
```

### TDS-02 — Test Basis

| Source | Items Derived |
|---|---|
| UC01 Main Flow, AF01-A, EF01-A, EF01-B | Đăng ký, xác thực email, khóa tài khoản |
| UC02 Main Flow, AF02-A, EF02-A/B | Consent, mã hóa, upload |
| UC03 Main Flow, BR03-1/2/3 | Tạo staff, một vai trò, không tự khóa |
| UC04 BR04-1/2/3 | Giá, ảnh, không ẩn khi đang dùng |
| UC05 Main Flow, EF05-A/B, BR05-1/2 | Điều kiện gửi, ẩn danh, 72 giờ |
| BR-BIZ-01…10, BR-LEGAL-01…08, BR-DATA-05/07, BR-TECH-01/07 | Xem TDS §2 |
| ADR-001 C4 | Danh tính từ `Authentication` |
| TDS M1 §5.2 | Cột mới `failed_login_count`, `locked_until`, `due_at` |

### TDS-03 — Test Conditions and Coverage Items

| Condition ID | Test Condition | Coverage Item | Test Cases |
|---|---|---|---|
| AUTH-COND-01 | Mật khẩu đạt độ mạnh và băm đúng | `RegisterRequest`, `PasswordEncoder` | TC-UC01-01, TC-UC03-06 |
| AUTH-COND-02 | Khóa tài khoản theo số lần sai | `AuthServiceImpl.login` | TC-UC01-02 |
| AUTH-COND-03 | Vòng đời token | `JwtTokenProvider`, `AuthController` | TC-UC01-03 |
| AUTH-COND-04 | Chỉ user ACTIVE được giao dịch; đăng ký cần xác thực | `register`, `verifyEmail`, `login` | TC-UC01-04, TC-UC01-10 |
| AUTH-COND-05 | Email duy nhất, thông báo rõ | `register` | TC-UC01-06, TC-UC01-09 |
| AUTH-COND-06 | HTTP status đúng | `AuthController.login` | TC-UC01-11 |
| PROF-COND-01 | CCCD luôn mã hóa, che khi trả | `HoSoKhachServiceImpl` | TC-UC02-01, TC-UC02-04 |
| PROF-COND-02 | Có consent mới lưu CCCD | `HoSoKhachServiceImpl` | TC-UC02-02 |
| PROF-COND-03 | Không truy cập hồ sơ người khác | Controller + Service | TC-UC02-07, TC-UC02-08 |
| PROF-COND-04 | File giấy tờ hợp lệ | `taiAnhGiayTo` | TC-UC02-06 |
| STAFF-COND-01 | Một vai trò, không tự khóa, ≥ 2 Admin | `QuanLyTaiKhoanServiceImpl` | TC-UC03-01, 02 |
| STAFF-COND-02 | Chỉ ADMIN gọi được | `AdminNguoiDungController` | TC-UC03-04 |
| MD-COND-01 | Giá > 0, có ảnh, không ẩn khi đang dùng | `HangPhongRequest`, `HangPhongServiceImpl.setActive` | TC-UC04-01, 02, 03 |
| MD-COND-02 | Tour đủ 3 thông tin pháp lý | `TourRequest` | TC-UC04-04 |
| DSR-COND-01 | Điều kiện gửi yêu cầu xóa | `guiYeuCauXoa` | TC-UC05-05, 07, 08 |
| DSR-COND-02 | Ẩn danh đúng và giữ hóa đơn | `duyetYeuCau`, SP | TC-UC05-02, 06 |
| DSR-COND-03 | SLA 72 giờ, từ chối | `guiYeuCauXoa`, `tuChoiYeuCau`, job | TC-UC05-01, 09 |

### TDS-04 — Test Techniques

| Technique | Applied To | Rationale |
|---|---|---|
| Equivalence Partitioning | Mật khẩu: thiếu hoa / thiếu số / thiếu thường / hợp lệ | Mỗi lớp là một lý do từ chối riêng |
| Boundary Value Analysis | Mật khẩu 7 và 8 ký tự; lần sai thứ 4, 5, 9, 10; giá 0 và 0.01 | Ranh giới BR-BIZ-01, 02, 07 |
| State Transition | `UserStatus`, `DataRequestStatus` | TDS §6.4 |
| Decision Table | BR-BIZ-06: (tự khóa?) × (số Admin active) | 4 tổ hợp |
| Error Guessing | IDOR, sửa email trong body, MIME giả | OWASP A01 |

### TDS-05 — Test Data Requirements

| Fixture ID | Type | Value / Logic | Mục đích |
|---|---|---|---|
| `FX-M1-01` | Entity | `Fixtures.khach("u-001","khach01@test.local")` status `ACTIVE` | Khách chuẩn |
| `FX-M1-02` | Entity | `Fixtures.khach("u-002","khach02@test.local")` | Nạn nhân IDOR |
| `FX-M1-03` | Entity | Admin `"a-001"`, `"admin01@test.local"`, vai trò `ADMIN` | Người thực hiện UC03, UC05 |
| `FX-M1-04` | Entity | Admin thứ hai `"a-002"` | Test ≥ 2 Admin |
| `FX-M1-05` | DTO | `RegisterRequest("khach99@test.local","Abcdef12","Khách 99","0900000099")` | Đăng ký hợp lệ |
| `FX-M1-06` | Entity | `DatPhong` của `u-001`, status `CONFIRMED` | Chặn UC05 |
| `FX-M1-07` | Entity | `DongYDuLieu` `IDENTITY_DOCUMENT`, `granted = true`, `revokedAt = null` | Consent hợp lệ |
| `FX-M1-08` | File | 1KB byte đầu `FF D8 FF` (JPEG), 6MB PNG, file `.jpg` có nội dung là `%PDF`… đổi tên thành `.exe` | Kiểm MIME thật |
| `FX-M1-09` | Entity | `HangPhong` `"hp-001"`, `images` rỗng, `isActive = false` | Chặn mở bán |

---

## 4. Test Case Specification

### Props Isolation Boilerplate (bổ sung vào `support/Fixtures.java`)

```java
// Chỉ dùng builder và setter có thật trên Entity (Lombok @Builder, @Setter)
public static RegisterRequest dangKyHopLe() {
    return RegisterRequest.builder()
            .email("khach99@test.local").password("Abcdef12")
            .fullName("Khách 99").phone("0900000099").build();
}

public static NguoiDung admin(String id, String email) {
    NguoiDung u = khach(id, email);
    u.getRoles().add(VaiTro.builder().code("ADMIN").build());  // VaiTro có @Builder (đã xác minh)
    return u;
}

public static DatPhong datPhongCua(NguoiDung owner, BookingStatus status) {
    DatPhong dp = DatPhong.builder().bookingCode("BKTEST0001").nguoiDung(owner)
            .contactName("Khách Test").checkInDate(LocalDate.now().plusDays(3))
            .checkOutDate(LocalDate.now().plusDays(5)).status(status).build();
    dp.setId("dp-" + owner.getId());
    return dp;
}
```

> Đã xác minh ngày 2026-09-30: `NguoiDung`, `VaiTro`, `DatPhong` đều có `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder`. `RegisterRequest` có `@Builder`. Đây là bước chống AP-AI-005.

### Khung class test Unit

```java
/** @trace UC01 | EIS-G2-AUTH-TDD-001 */
@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock VaiTroRepository vaiTroRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock NguoiDungMapper nguoiDungMapper;
    @Mock JwtTokenProvider jwtTokenProvider;
    @Mock TokenBlacklistService tokenBlacklistService;
    @InjectMocks AuthServiceImpl authService;
}
```

---

## 4.1. UC01 — Đăng ký & Đăng nhập

### TC-UC01-01 — Mật khẩu yếu bị từ chối

**Severity:** `CRITICAL` · **Legal:** — · **Condition Ref:** `AUTH-COND-01`
**Feature Under Test:** `RegisterRequest.password` (validation)
**Test File:** `src/test/java/com/dev/backend/dto/RegisterRequestValidationTest.java`
**TDD Phase:** 🔴 RED — trường hợp A (hiện chỉ `@Size(min = 6)`)
**Oracle Source:** `BR-BIZ-01` ("≥ 8 ký tự, ≥ 1 hoa, ≥ 1 thường, ≥ 1 số")

**Technique:** Equivalence Partitioning + Boundary Value

| Input password | Kỳ vọng |
|---|---|
| `"Abcde12"` (7 ký tự) | Vi phạm |
| `"abcdef12"` (thiếu hoa) | Vi phạm |
| `"ABCDEF12"` (thiếu thường) | Vi phạm |
| `"Abcdefgh"` (thiếu số) | Vi phạm |
| `"Abcdef12"` (8 ký tự đủ loại) | Hợp lệ |

**Test Steps:**
1. Arrange: `Validator v = Validation.buildDefaultValidatorFactory().getValidator();`
2. Act: `v.validate(requestVoiPassword)`
3. Assert: số vi phạm trên trường `password` đúng bảng trên.

**Expected Result (FAIL):** `"abcdef12"` hiện được coi là hợp lệ.
**Current Status:** 🔴 Not written

---

### TC-UC01-02 — Khóa tạm 15 phút sau 5 lần sai, khóa hẳn sau 10 lần

**Severity:** `HIGH` · **OWASP:** `A07:2021` · **CWE:** `CWE-307 — Improper Restriction of Excessive Authentication Attempts`
**Feature Under Test:** `AuthServiceImpl.login()`
**TDD Phase:** 🔴 RED — trường hợp A
**Condition Ref:** `AUTH-COND-02`
**Oracle Source:** `BR-BIZ-02`, UC01 EF01-B

**Preconditions:** `FX-M1-01`; entity có thêm field `failedLoginCount`, `lockedUntil` (TDS §5.2).

**Test Steps:**
1. Arrange: `findByEmail` trả `FX-M1-01`; `passwordEncoder.matches` trả `false`.
2. Act: gọi `login()` 5 lần.
3. Assert: sau lần 5, `failedLoginCount == 5` và `lockedUntil` nằm trong khoảng `now + 15 phút ± 5 giây`.
4. Act: đặt `matches` trả `true`, gọi lần 6.
5. Assert: trả code 423, không sinh token (`verify(jwtTokenProvider, never()).generateAccessToken(any())`).
6. Case riêng: `failedLoginCount = 9`, sai thêm 1 lần → `status == LOCKED`.

**Expected Result (PASS):** Như trên. Đăng nhập đúng sau khi hết hạn khóa → `failedLoginCount` về 0.
**Expected Result (FAIL):** Lần 6 đăng nhập thành công.
**Current Status:** 🔴 Not written

---

### TC-UC01-03 — Access token 15 phút; refresh token trong cookie HttpOnly

**Severity:** `CRITICAL` · **OWASP:** `A07:2021`
**Feature Under Test:** `AuthController.login()`, `AuthController.refresh()` *(MỚI)*
**Test File:** `src/test/java/com/dev/backend/controller/AuthControllerSecurityTest.java`
**TDD Phase:** 🔴 RED — trường hợp A
**Oracle Source:** `BR-BIZ-03`, ADR-006

**Test Steps:**
1. MockMvc `POST /api/auth/login` với tài khoản hợp lệ.
2. Assert header `Set-Cookie` chứa `refreshToken=`, `HttpOnly`, `Path=/api/auth`.
3. Assert JSON body không có trường `data.refreshToken`.
4. Giải mã access token, assert `exp - iat = 900`.
5. `POST /api/auth/logout` rồi `POST /api/auth/refresh` với cookie cũ → 401.

**Expected Result (FAIL):** Body có `refreshToken`, không có cookie.
**Current Status:** 🔴 Not written

---

### TC-UC01-04 — Đăng ký tạo tài khoản `PENDING_VERIFICATION`, không cấp token

**Severity:** `HIGH` · **Condition Ref:** `AUTH-COND-04`
**Feature Under Test:** `AuthServiceImpl.register()`
**TDD Phase:** 🔴 RED — trường hợp A (hiện đặt `ACTIVE` và trả token)
**Oracle Source:** `BR-BIZ-04`, UC01 Main Flow bước 5–6

```java
@Test
@DisplayName("TC-UC01-04 | BR-BIZ-04 | Đăng ký xong phải chờ xác thực email")
void TC_UC01_04_register_trangThaiChoXacThuc() {
    RegisterRequest req = Fixtures.dangKyHopLe();
    when(nguoiDungRepository.existsByEmail("khach99@test.local")).thenReturn(false);
    when(vaiTroRepository.findByCode("GUEST")).thenReturn(Optional.of(new VaiTro()));
    when(nguoiDungMapper.toEntity(req)).thenReturn(NguoiDung.builder().build());

    authService.register(req);

    ArgumentCaptor<NguoiDung> saved = ArgumentCaptor.forClass(NguoiDung.class);
    verify(nguoiDungRepository).save(saved.capture());
    // Oracle: BR-BIZ-04 — tài khoản chưa xác thực
    assertThat(saved.getValue().getStatus()).isEqualTo(UserStatus.PENDING_VERIFICATION);
    assertThat(saved.getValue().getVerificationToken()).isNotBlank();
    verify(jwtTokenProvider, never()).generateAccessToken(any());
}
```

**Expected Result (FAIL):** `status = ACTIVE`, token được sinh.
**Current Status:** 🔴 Not written

---

### TC-UC01-05 — Khóa chính người dùng là UUID v4

**Severity:** `LOW` · **Oracle Source:** `BR-DATA-05`
**Feature Under Test:** `BaseEntity` `@UuidGenerator`
**Test File:** `integration/NguoiDungRepositoryIT.java`
**TDD Phase:** 🟢 trường hợp B — cần mutation check (tạm bỏ `@UuidGenerator`, test phải đỏ)

**Test Steps:** Lưu một `NguoiDung` qua repository thật; assert `id` khớp regex `^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$`.
**Current Status:** 🔴 Not written

---

### TC-UC01-06 — Email trùng bị chặn ở tầng DB

**Severity:** `MEDIUM` · **Oracle Source:** `BR-DATA-07`
**Feature Under Test:** Ràng buộc `uq_nguoi_dung_email`
**Test File:** `integration/NguoiDungRepositoryIT.java`
**TDD Phase:** 🟢 trường hợp B — mutation check: chạy trên schema tạm bỏ `UNIQUE`

**Test Steps:** Lưu 2 user cùng email bằng `saveAndFlush`; lần 2 phải ném `DataIntegrityViolationException`.
**Current Status:** 🔴 Not written

---

### TC-UC01-07 — HTTPS/TLS 1.3

**Severity:** `CRITICAL` · **Oracle Source:** `BR-LEGAL-07`
**Loại:** Kiểm thử thủ công khi deploy, không tự động hóa trong đồ án.
**Steps:** `openssl s_client -connect <host>:443 -tls1_3` → dòng `Protocol : TLSv1.3`. `curl -I http://<host>` → 301 sang HTTPS.
**Current Status:** 🔴 Chưa có môi trường deploy

---

### TC-UC01-08 — Rate limit đăng nhập

Dùng chung **TC-CORE-09**. Không viết lại.

---

### TC-UC01-09 — Email trùng trả 409 kèm thông báo đọc được

**Severity:** `HIGH` · **Condition Ref:** `AUTH-COND-05`
**Feature Under Test:** `AuthServiceImpl.register()`
**TDD Phase:** 🔴 RED — trường hợp A (CORE L1: thông báo rơi vào `data`)
**Oracle Source:** UC01 EF01-A ("Email đã được sử dụng"), ADR-001 R3

```java
@Test
@DisplayName("TC-UC01-09 | BR-DATA-07 | Email trùng trả 409 kèm thông báo")
void TC_UC01_09_register_emailTrung_409CoThongBao() {
    when(nguoiDungRepository.existsByEmail("khach99@test.local")).thenReturn(true);

    assertThatThrownBy(() -> authService.register(Fixtures.dangKyHopLe()))
            .isInstanceOf(CommonException.class)
            .hasMessage("Email đã được sử dụng")                          // Oracle: UC01 EF01-A
            .extracting("httpStatus").isEqualTo(HttpStatus.CONFLICT);
    verify(nguoiDungRepository, never()).save(any());
}
```

**Expected Result (FAIL):** `hasMessage` thất bại vì `getMessage()` trả `null`.
**Current Status:** 🔴 Not written

---

### TC-UC01-10 — Xác thực email chuyển `PENDING_VERIFICATION` → `ACTIVE`

**Severity:** `HIGH` · **Feature Under Test:** `AuthServiceImpl.verifyEmail()` *(MỚI)*
**TDD Phase:** 🔴 RED — method chưa có
**Oracle Source:** UC01 bước 7–8, `BR-BIZ-04`

| Case | Điều kiện | Kỳ vọng |
|---|---|---|
| a | Token đúng, trong 24 giờ | `status = ACTIVE`, `emailVerifiedAt` khác null, `verificationToken = null` |
| b | Token không tồn tại | `CommonException` 400 `AUTH-006` |
| c | Token đúng nhưng `createdAt` quá 24 giờ | `CommonException` 400 `AUTH-006` |
| d | User `PENDING_VERIFICATION` đăng nhập đúng mật khẩu | 403 `AUTH-005`, không sinh token |

**Current Status:** 🔴 Not written

---

### TC-UC01-11 — Sai mật khẩu trả HTTP 401, không phải 200

**Severity:** `MEDIUM` · **Condition Ref:** `AUTH-COND-06`
**Feature Under Test:** `AuthController.login()`
**Test File:** `controller/AuthControllerSecurityTest.java`
**TDD Phase:** 🔴 RED — trường hợp A (L9)
**Oracle Source:** Coding Convention §3 cũ ("HTTP status đặt qua ResponseEntity"), TDS M1 §10 `AUTH-003`

**Test Steps:**
1. `POST /api/auth/login` với email không tồn tại → ghi status và body.
2. `POST /api/auth/login` với email đúng, mật khẩu sai → ghi status và body.

**Expected Result (PASS):** Cả hai trả HTTP **401**, cùng `msg = "Sai tên đăng nhập hoặc mật khẩu"` (không lộ email nào tồn tại).
**Expected Result (FAIL):** HTTP 200, `code = 400` trong body.
**Current Status:** 🔴 Not written

---

## 4.2. UC02 — Hồ sơ & CCCD

### TC-UC02-01 — Số CCCD được mã hóa trước khi lưu

**Severity:** `CRITICAL` · **Legal:** NĐ 356/2025 Điều 4 · **Condition Ref:** `PROF-COND-01`
**Feature Under Test:** `HoSoKhachServiceImpl.capNhatHoSo()` *(MỚI)*
**Test File:** `service/impl/HoSoKhachServiceImplTest.java`
**TDD Phase:** 🔴 RED
**Oracle Source:** `BR-LEGAL-01`

**Preconditions:** `FX-M1-01`, `FX-M1-07`; mock `EncryptionService` trả `new byte[]{1,2,3}` cho `encrypt("000000000123")` và `"h".repeat(64)` cho `hashForLookup`.

**Test Steps:**
1. Act: `capNhatHoSo("khach01@test.local", request(idNumber="000000000123", consentAccepted=true), "10.0.0.5")`.
2. Assert qua `ArgumentCaptor<HoSoKhach>`: `idNumberEncrypted` = `{1,2,3}`, `idNumberHash` 64 ký tự.
3. Assert `verify(encryptionService).encrypt("000000000123")` đúng 1 lần.

**Expected Result (FAIL):** Service chưa tồn tại.
**Implementation Note:** Không có field `String` nào của `HoSoKhach` được chứa `"000000000123"`.
**Current Status:** 🔴 Not written

---

### TC-UC02-02 — Không có consent thì không lưu CCCD (AF02-A)

**Severity:** `CRITICAL` · **Legal:** NĐ 356/2025 Điều 6
**Feature Under Test:** `HoSoKhachServiceImpl.capNhatHoSo()`
**TDD Phase:** 🔴 RED
**Oracle Source:** `BR-LEGAL-02`, UC02 AF02-A

| Case | Consent trong DB | `consentAccepted` trong request | Kỳ vọng |
|---|---|---|---|
| a | Không có | `false` | 400 `PROF-001`; `encrypt` không được gọi; tên, SĐT vẫn được lưu |
| b | Không có | `true` | Tạo dòng `dong_y_du_lieu` với `ipAddress = "10.0.0.5"` rồi lưu CCCD |
| c | Có nhưng `revokedAt` khác null | `false` | 400 `PROF-001` |
| d | Có, còn hiệu lực | bỏ trống | Lưu CCCD |

**Implementation Note:** IP phải là IP thật của request, không phải `"127.0.0.1"` cứng như `DatPhongServiceImpl` đang làm.
**Current Status:** 🔴 Not written

---

### TC-UC02-03 — Ghi audit khi cập nhật CCCD

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-05`
**Feature Under Test:** `HoSoKhachServiceImpl.capNhatHoSo()`
**Test Steps:** Sau case d của TC-UC02-02, `verify(auditLogService).ghiNhan("UPDATE_ID_NUMBER", "ho_so_khach", <id>)`.
**Current Status:** 🔴 Not written

---

### TC-UC02-04 — Response chỉ chứa CCCD đã che

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-06`
**Feature Under Test:** `HoSoKhachServiceImpl.layHoSoCuaToi()`
**Test Steps:** Mock `decrypt` trả `"000000000123"`, `mask` trả `"********0123"`. Assert response `idNumberMasked = "********0123"`; response không có getter nào trả `"000000000123"` (kiểm bằng `assertThat(response.toString()).doesNotContain("000000000123")`).
**Current Status:** 🔴 Not written

---

### TC-UC02-05 — Truyền ảnh giấy tờ qua HTTPS

Kiểm thử thủ công cùng TC-UC01-07.

---

### TC-UC02-06 — Kiểm tra MIME thật và dung lượng file (SECURITY)

**Severity:** `HIGH` · **OWASP:** `A04:2021 — Insecure Design` · **CWE:** `CWE-434 — Unrestricted Upload of File with Dangerous Type`
**Feature Under Test:** `HoSoKhachServiceImpl.taiAnhGiayTo()` *(MỚI)*
**TDD Phase:** 🔴 RED
**Oracle Source:** `BR-TECH-07`, UC02 EF02-A, EF02-B

| Case | File (`MockMultipartFile`) | Kỳ vọng |
|---|---|---|
| a | `cccd.jpg`, content-type `image/jpeg`, byte đầu `FF D8 FF`, 1KB | Chấp nhận |
| b | `cccd.png`, 6MB | 400 `PROF-002` |
| c | `cccd.jpg`, content-type `image/jpeg`, byte đầu `4D 5A` (file .exe) | 400 `PROF-003` — không tin header client |
| d | `cccd.pdf`, byte đầu `25 50 44 46` (`%PDF`) | Chấp nhận |

**Current Status:** 🔴 Not written

---

### TC-UC02-07 — Không xem được thông tin tài khoản người khác (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021 — Broken Access Control` · **CWE:** `CWE-639 — Authorization Bypass Through User-Controlled Key`
**Legal:** `BR-LEGAL-06`
**Feature Under Test:** `NguoiDungController` (gỡ), `HoSoKhachController.layHoSoCuaToi()` *(MỚI)*
**Test File:** `controller/HoSoKhachControllerSecurityTest.java`
**TDD Phase:** 🔴 RED — trường hợp A, **ưu tiên số 1**

**Preconditions:** `FX-M1-01` đăng nhập (`@WithMockUser(username = "khach01@test.local")` hoặc token thật); `FX-M1-02` tồn tại.

**Test Steps (Attack Simulation):**
1. `GET /api/user/user/u-002` với token của `u-001`.
2. `GET /api/ho-so` với token của `u-001`.

**Expected Result (PASS):** Bước 1 trả 404 (endpoint đã gỡ). Bước 2 trả hồ sơ của **u-001**, email `khach01@test.local`.
**Expected Result (FAIL):** Bước 1 trả 200 kèm email, tên, SĐT của `u-002`.
**Current Status:** 🔴 Not written

---

### TC-UC02-08 — Không đổi được mật khẩu người khác (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021` · **CWE:** `CWE-639`
**Legal:** `BR-LEGAL-06`
**Feature Under Test:** `POST /api/user/update` (gỡ), `PUT /api/ho-so/mat-khau` *(MỚI)*
**TDD Phase:** 🔴 RED — **ưu tiên số 1**

**Test Steps (Attack Simulation):**
1. Đăng nhập bằng `u-001`.
2. `POST /api/user/update` body `{"email":"admin01@test.local","fullName":"x","phone":"0900000000","password":"Hacked123"}`.
3. Đọc lại `password_hash` của admin trong DB.
4. `PUT /api/ho-so/mat-khau` body `{"matKhauCu":"sai","matKhauMoi":"Newpass12"}` → 400 `PROF-004`.

**Expected Result (PASS):** Bước 2 trả 404. `password_hash` của admin không đổi.
**Expected Result (FAIL):** Bước 2 trả 200 và admin bị đổi mật khẩu — **chiếm quyền quản trị**.
**Current Status:** 🔴 Not written

---

## 4.3. UC03 — Tài khoản nhân viên

### TC-UC03-01 — Mỗi tài khoản một vai trò (trừ cặp MANAGER+ADMIN)

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-05`, L4
**Feature Under Test:** `QuanLyTaiKhoanServiceImpl.doiVaiTro()` *(MỚI)*
**TDD Phase:** 🔴 RED

| Case | Vai trò hiện có | Vai trò mới | Kỳ vọng |
|---|---|---|---|
| a | `RECEPTIONIST` | `FNB_STAFF` | Thay thế: chỉ còn `FNB_STAFF` |
| b | `MANAGER` | thêm `ADMIN` | Cho phép giữ cả hai |
| c | Mã `FB_STAFF` (không tồn tại) | — | 400 |

**Current Status:** 🔴 Not written

---

### TC-UC03-02 — Admin không tự khóa mình; luôn còn ≥ 2 Admin

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-06`, UC03 BR03-2
**Technique:** Decision Table

| Case | Người thực hiện | Tài khoản bị khóa | Số Admin ACTIVE trước | Kỳ vọng |
|---|---|---|---|---|
| a | `a-001` | `a-001` | 3 | 400 `STAFF-002` |
| b | `a-001` | `a-002` | 2 | 400 `STAFF-003` |
| c | `a-001` | `a-002` | 3 | Thành công, `a-002` → `LOCKED` |
| d | `a-001` | nhân viên lễ tân | 2 | Thành công |

**Implementation Note:** Đếm Admin bằng `nguoiDungRepository.findByRoleCodeAndStatus("ADMIN", UserStatus.ACTIVE).size()` — method đã có sẵn.
**Current Status:** 🔴 Not written

---

### TC-UC03-03 — Ghi audit khi tạo, đổi vai trò, khóa tài khoản

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-05`
**Test Steps:** Sau case c của TC-UC03-02, `verify(auditLogService).ghiNhan("LOCK_ACCOUNT", "nguoi_dung", "a-002")`. Tương tự `"CREATE_STAFF"`, `"CHANGE_ROLE"`.
**Current Status:** 🔴 Not written

---

### TC-UC03-04 — Chỉ ADMIN gọi được API quản lý tài khoản (SECURITY)

**Severity:** `CRITICAL` · **OWASP:** `A01:2021`
**Feature Under Test:** `AdminNguoiDungController` *(MỚI)*
**Test File:** `controller/AdminNguoiDungControllerSecurityTest.java`

| Vai trò gọi `POST /api/admin/nguoi-dung` | Kỳ vọng |
|---|---|
| Không đăng nhập | 401 |
| `GUEST`, `RECEPTIONIST`, `MANAGER` | 403 |
| `ADMIN` | 201 |

> UC03 BR03-3: `MANAGER` không được tạo Admin khác, nên toàn bộ API này chỉ dành cho `ADMIN`.

**Current Status:** 🔴 Not written

---

### TC-UC03-05 — Email nhân viên không trùng

**Severity:** `MEDIUM` · **Oracle Source:** `BR-DATA-07`
**Test Steps:** `existsByEmail` trả `true` → `taoNhanVien()` ném `CommonException` 409 "Email đã được sử dụng".
**TDD Phase:** 🔴 RED (service chưa có)
**Current Status:** 🔴 Not written

---

### TC-UC03-06 — Mật khẩu tạm được băm, gửi qua email, bắt đổi lần đầu

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-01`, UC03 bước 3–5
**Test Steps:**
1. `taoNhanVien(...)`, capture `NguoiDung` được lưu.
2. Assert `passwordHash` là kết quả của `passwordEncoder.encode(x)` với `x` dài 12 ký tự.
3. Assert có dòng `nhat_ky_thong_bao` template `STAFF_WELCOME`.
4. Assert response **không** chứa mật khẩu tạm.

**Current Status:** 🔴 Not written

---

## 4.4. UC04 — Master Data

### TC-UC04-01 — Giá bằng 0 bị từ chối

**Severity:** `HIGH` · **Oracle Source:** `BR-BIZ-07`, UC04 BR04-3
**Feature Under Test:** `HangPhongRequest.basePrice`, `TourRequest.pricePerPerson`
**Technique:** Boundary Value

| DTO | Giá | Kỳ vọng | Hiện trạng |
|---|---|---|---|
| `HangPhongRequest` | `0` | Vi phạm | 🔴 Đang hợp lệ |
| `HangPhongRequest` | `0.01` | Hợp lệ | |
| `TourRequest` | `0` | Vi phạm | 🟢 Đã đúng (trường hợp B, mutation: đổi `inclusive = true`) |

**Current Status:** 🔴 Not written

---

### TC-UC04-02 — Không mở bán hạng phòng khi chưa có ảnh

**Severity:** `MEDIUM` · **Oracle Source:** `BR-BIZ-08`
**Feature Under Test:** `HangPhongServiceImpl.setActive(id, true)`
**TDD Phase:** 🔴 RED — trường hợp A
**Preconditions:** `FX-M1-09`
**Expected Result (PASS):** Response `code = 400`, `msg` chứa "ít nhất 1 ảnh"; `isActive` vẫn `false`.
**Implementation Note:** `HangPhongServiceImpl` trả lỗi qua `BaseResponse` thay vì ném exception. Test assert `response.getCode()` cho phù hợp code hiện tại.
**Current Status:** 🔴 Not written

---

### TC-UC04-03 — Không ngừng bán hạng phòng đang có khách đặt

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-09`, UC04 BR04-1
**Feature Under Test:** `HangPhongServiceImpl.setActive(id, false)`
**TDD Phase:** 🔴 RED — trường hợp A

| Case | Booking của hạng phòng | Kỳ vọng |
|---|---|---|
| a | 1 đơn `CONFIRMED` | `code = 409`, `isActive` vẫn `true` |
| b | 1 đơn `CHECKED_IN` | `code = 409` |
| c | Chỉ đơn `CHECKED_OUT`, `CANCELLED` | Thành công |

**Current Status:** 🔴 Not written

---

### TC-UC04-04 — Tour thiếu thông tin pháp lý bị từ chối

**Severity:** `CRITICAL` · **Legal:** Luật Du lịch 2017 Ch.VI · **Oracle Source:** `BR-LEGAL-16`
**Feature Under Test:** `TourRequest` (`@NotBlank` × 3)
**TDD Phase:** 🟢 trường hợp B — mutation: bỏ `@NotBlank` khỏi `insuranceInfo`, test phải đỏ

**Test Steps:** Validate 3 request, mỗi request để trống một trong `safetyWarning`, `insuranceInfo`, `refundPolicy`.
**Expected Result (PASS):** Mỗi request có đúng 1 vi phạm, message chứa "Luật Du lịch 2017" (hai trường đầu) hoặc "Chính sách hoàn tiền" (trường thứ ba).
**Current Status:** 🔴 Not written

---

### TC-UC04-05 — Kiểm MIME và resize ảnh danh mục

**Severity:** `LOW` · **Oracle Source:** `BR-TECH-07`
**Ghi chú:** Hệ thống hiện nhận **URL ảnh**, không nhận file (G16). Test này chỉ viết khi nhóm quyết định chuyển sang upload file. Tái sử dụng logic kiểm MIME của TC-UC02-06.
**Current Status:** ⏸ Hoãn — chờ quyết định phạm vi

---

### TC-UC04-06 — CRUD món ăn và bật/tắt trạng thái còn món

**Severity:** `MEDIUM` · **Oracle Source:** UC04 Sub-flow Menu, `BR-BIZ-07`, `BR-BIZ-09`
**Feature Under Test:** `AdminMonAnService` *(MỚI)*

| Case | Kỳ vọng |
|---|---|
| Tạo món giá 0 | 400 `MD-001` |
| Đặt `isAvailable = false` | Món biến mất khỏi `GET /api/mon-an` (M3 `BR-BIZ-30`) |
| Ẩn món đang có KOT `PENDING`/`PREPARING` | 409 `MD-003` (BR-BIZ-09) |

**Current Status:** 🔴 Not written

---

## 4.5. UC05 — Right to Deletion

### Khung class test

```java
/** @trace UC05 | EIS-G2-AUTH-TDD-001 */
@ExtendWith(MockitoExtension.class)
class YeuCauDuLieuServiceImplTest {
    @Mock YeuCauDuLieuRepository yeuCauDuLieuRepository;
    @Mock NguoiDungRepository nguoiDungRepository;
    @Mock DatPhongRepository datPhongRepository;
    // Thêm khi service được mở rộng: PasswordEncoder, AuditLogService, EntityManager (gọi SP)
    @InjectMocks YeuCauDuLieuServiceImpl service;
}
```

### TC-UC05-01 — Yêu cầu có hạn chót 72 giờ; quá hạn thì cảnh báo

**Severity:** `CRITICAL` · **Legal:** NĐ 356/2025 Điều 5 · **Oracle Source:** `BR-LEGAL-03`, UC05 EF05-B, L8
**Feature Under Test:** `guiYeuCauXoa()`, job cảnh báo *(MỚI)*
**TDD Phase:** 🔴 RED

**Test Steps:**
1. Gửi yêu cầu hợp lệ lúc `T`. Assert `dueAt = T + 72 giờ` (dùng `Clock` giả).
2. Job chạy lúc `T + 61 giờ` với yêu cầu còn `RECEIVED` → có dòng `nhat_ky_thong_bao` template `DSR_SLA_WARNING` gửi Admin.
3. Job chạy lúc `T + 50 giờ` → chưa cảnh báo.

**Current Status:** 🔴 Not written

---

### TC-UC05-02 — Ẩn danh đúng quy tắc, hóa đơn giữ nguyên

**Severity:** `CRITICAL` · **Legal:** NĐ 356/2025 Điều 5, Luật Kế toán · **Oracle Source:** `BR-LEGAL-04`, L5
**Feature Under Test:** `duyetYeuCau()` → `sp_an_danh_hoa_khach` (đã sửa)
**Test File:** `integration/AnDanhHoaKhachIT.java` (extends `MySqlContainerBase`)
**TDD Phase:** 🔴 RED — trường hợp A

**Preconditions:** Seed user `u-001` có `ho_so_khach`, 1 `dat_phong` `CHECKED_OUT`, folio `CLOSED` số dư 0, 1 `hoa_don` `PAID`.

**Test Steps:**
1. Tạo yêu cầu `RECEIVED` cho `u-001`, gọi `duyetYeuCau(id, "admin01@test.local")`.
2. Truy vấn DB.

**Expected Result (PASS):**

| Kiểm tra | Giá trị |
|---|---|
| `nguoi_dung.full_name` | `CONCAT('Anonymous_', 'u-001')` |
| `nguoi_dung.email` | chuỗi hex 64 ký tự = `SHA2('khach01@test.local', 256)` |
| `nguoi_dung.phone` | `NULL` |
| `nguoi_dung.status` | `ANONYMIZED` |
| `ho_so_khach` của `u-001` | 0 dòng |
| `dat_phong.contact_phone` | `NULL` (hiện code đặt `"0000000000"`) |
| Số dòng `hoa_don`, `giao_dich_so_khach` | Không đổi |
| `yeu_cau_du_lieu.status` | `COMPLETED` |

**Expected Result (FAIL):** `full_name` giữ nguyên, `ho_so_khach` còn, SĐT `"0000000000"`.
**Current Status:** 🔴 Not written

---

### TC-UC05-03 — Audit toàn vòng đời yêu cầu

**Severity:** `HIGH` · **Oracle Source:** `BR-LEGAL-05`
**Test Steps:** Sau TC-UC05-02, bảng `nhat_ky_kiem_toan` có đủ các action theo thứ tự: `CREATE_ERASURE_REQUEST`, `APPROVE_ERASURE_REQUEST`, `ANONYMIZE`.
**Current Status:** 🔴 Not written

---

### TC-UC05-04 — Ảnh giấy tờ tự xóa sau 30 ngày kể từ check-out

**Severity:** `MEDIUM` · **Oracle Source:** `BR-LEGAL-08`
**Feature Under Test:** Job dọn ảnh *(MỚI)*

| Case | Ngày check-out gần nhất | Kỳ vọng sau khi job chạy |
|---|---|---|
| a | 31 ngày trước | `id_document_image_url = NULL`, file bị xóa khỏi kho |
| b | 29 ngày trước | Giữ nguyên |
| c | Đang `CHECKED_IN` | Giữ nguyên |

**Current Status:** 🔴 Not written

---

### TC-UC05-05 — Chặn yêu cầu xóa khi còn booking hoạt động

**Severity:** `CRITICAL` · **Oracle Source:** `BR-BIZ-10`, UC05 EF05-A, L6
**Feature Under Test:** `YeuCauDuLieuServiceImpl.guiYeuCauXoa()`
**TDD Phase:** 🔴 RED — trường hợp A

```java
@ParameterizedTest
@EnumSource(value = BookingStatus.class, names = {"PENDING", "CONFIRMED", "CHECKED_IN"})
@DisplayName("TC-UC05-05 | BR-BIZ-10 | Còn booking hoạt động thì không được yêu cầu xóa")
void TC_UC05_05_guiYeuCauXoa_conBooking_biChan(BookingStatus status) {
    NguoiDung u = Fixtures.khach("u-001", "khach01@test.local");
    when(nguoiDungRepository.findByEmail("khach01@test.local")).thenReturn(Optional.of(u));
    when(datPhongRepository.existsByNguoiDung_IdAndStatusIn(eq("u-001"), anyCollection()))
            .thenReturn(true);

    assertThatThrownBy(() -> service.guiYeuCauXoa("khach01@test.local", "Abcdef12", null))
            .isInstanceOf(CommonException.class)
            .hasMessage("Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu")   // Oracle: UC05 EF05-A
            .extracting("httpStatus").isEqualTo(HttpStatus.CONFLICT);
    verify(yeuCauDuLieuRepository, never()).save(any());
}
```

> Tham số `status` dùng để sinh 3 lần chạy tương ứng 3 trạng thái. Test thứ hai kiểm tra Service thật sự truyền đúng tập trạng thái bằng `ArgumentCaptor<Collection<BookingStatus>>`.

**Expected Result (FAIL):** Không biên dịch (chữ ký cũ chỉ có 2 tham số) — Red hợp lệ. Sau khi đổi chữ ký, vẫn đỏ vì chưa kiểm tra booking.
**Current Status:** 🔴 Not written

---

### TC-UC05-06 — Soft delete: tài khoản ẩn danh không bị xóa vật lý

**Severity:** `MEDIUM` · **Oracle Source:** `BR-DATA-04`, L7
**Test Steps:** Sau TC-UC05-02, `SELECT COUNT(*) FROM nguoi_dung WHERE id='u-001'` = 1; `anonymized_at` khác NULL. Đăng nhập bằng email cũ → 401.
**Current Status:** 🔴 Not written

---

### TC-UC05-07 — Phải nhập đúng mật khẩu để gửi yêu cầu

**Severity:** `HIGH` · **Oracle Source:** UC05 Main Flow bước 3
**Test Steps:** `passwordEncoder.matches` trả `false` → `CommonException` 400 `DSR-003`; không lưu yêu cầu.
**Current Status:** 🔴 Not written

---

### TC-UC05-08 — Không gửi trùng khi đang có yêu cầu xử lý

**Severity:** `MEDIUM` · **Oracle Source:** TDS M1 §6.4 Invariant
**Test Steps:** `existsByNguoiDung_IdAndRequestTypeAndStatusIn(u-001, ERASURE, [RECEIVED, PROCESSING])` trả `true` → 409 `DSR-002`.
**Current Status:** 🔴 Not written

---

### TC-UC05-09 — Admin từ chối yêu cầu kèm lý do

**Severity:** `MEDIUM` · **Oracle Source:** TDS M1 §6.4, enum `DataRequestStatus.REJECTED`
**Feature Under Test:** `tuChoiYeuCau()` *(MỚI)*

| Case | Trạng thái hiện tại | Lý do | Kỳ vọng |
|---|---|---|---|
| a | `RECEIVED` | "Khách còn tranh chấp hóa đơn" | `REJECTED`, `processedAt`, `processedBy` được ghi |
| b | `RECEIVED` | rỗng | 400 |
| c | `COMPLETED` | bất kỳ | 400 — trạng thái cuối |

**Current Status:** 🔴 Not written

---

## 5. Red-Green-Refactor Tracker

| TC ID | Test File | Case | 🔴 RED | 🟢 GREEN (commit) | 🔵 REFACTOR |
|---|---|---|---|---|---|
| TC-UC01-01 | `dto/RegisterRequestValidationTest` | A | `[ ]` | | |
| TC-UC01-02 | `service/impl/AuthServiceImplTest` | A | `[ ]` | | |
| TC-UC01-03 | `controller/AuthControllerSecurityTest` | A | `[ ]` | | |
| TC-UC01-04 | `service/impl/AuthServiceImplTest` | A | `[ ]` | | |
| TC-UC01-05 | `integration/NguoiDungRepositoryIT` | B | `[ ]` | | |
| TC-UC01-06 | `integration/NguoiDungRepositoryIT` | B | `[ ]` | | |
| TC-UC01-07 | Thủ công | — | — | | |
| TC-UC01-08 | = TC-CORE-09 | — | — | | |
| TC-UC01-09 | `service/impl/AuthServiceImplTest` | A | `[ ]` | | |
| TC-UC01-10 | `service/impl/AuthServiceImplTest` | A | `[ ]` | | |
| TC-UC01-11 | `controller/AuthControllerSecurityTest` | A | `[ ]` | | |
| TC-UC02-01…04 | `service/impl/HoSoKhachServiceImplTest` | A | `[ ]` | | |
| TC-UC02-06 | `service/impl/HoSoKhachServiceImplTest` | A | `[ ]` | | |
| TC-UC02-07, 08 | `controller/HoSoKhachControllerSecurityTest` | A | `[ ]` | | Xóa `NguoiDungController`, `NguoiDungService.update` |
| TC-UC03-01…03, 05, 06 | `service/impl/QuanLyTaiKhoanServiceImplTest` | A | `[ ]` | | |
| TC-UC03-04 | `controller/AdminNguoiDungControllerSecurityTest` | A | `[ ]` | | |
| TC-UC04-01 | `dto/MasterDataValidationTest` | A + B | `[ ]` | | |
| TC-UC04-02, 03 | `service/impl/HangPhongServiceImplTest` | A | `[ ]` | | |
| TC-UC04-04 | `dto/MasterDataValidationTest` | B | `[ ]` | | |
| TC-UC04-06 | `service/impl/AdminMonAnServiceImplTest` | A | `[ ]` | | |
| TC-UC05-01, 05, 07, 08, 09 | `service/impl/YeuCauDuLieuServiceImplTest` | A | `[ ]` | | |
| TC-UC05-02, 03, 06 | `integration/AnDanhHoaKhachIT` | A | `[ ]` | | |
| TC-UC05-04 | `service/impl/DonDepAnhGiayToJobTest` | A | `[ ]` | | |

### 5.1. Red Gate Protocol (GATE-2)

Stub cho service mới:

```java
@Service
public class HoSoKhachServiceImpl implements HoSoKhachService {
    public HoSoKhachResponse layHoSoCuaToi(String u) { throw new UnsupportedOperationException("Red Phase stub"); }
    public HoSoKhachResponse capNhatHoSo(String u, HoSoKhachRequest r, String ip) { throw new UnsupportedOperationException("Red Phase stub"); }
    public HoSoKhachResponse taiAnhGiayTo(String u, MultipartFile f) { throw new UnsupportedOperationException("Red Phase stub"); }
    public void doiMatKhau(String u, DoiMatKhauRequest r) { throw new UnsupportedOperationException("Red Phase stub"); }
}
```

| TC ID | Stub / Code | Expected | Actual | Root Cause nếu PASS |
|---|---|---|---|---|
| Nhóm A (31 TC) | stub hoặc code hiện tại | 🔴 FAIL | ☐ FAIL ☐ PASS | ☐ Tautology ☐ Shared state ☐ Hallucinated import |
| TC-UC01-05 | mutation: bỏ `@UuidGenerator` | 🔴 FAIL | ☐ | |
| TC-UC01-06 | mutation: schema bỏ `UNIQUE` email | 🔴 FAIL | ☐ | |
| TC-UC04-01 (Tour) | mutation: `inclusive = true` | 🔴 FAIL | ☐ | |
| TC-UC04-04 | mutation: bỏ `@NotBlank insuranceInfo` | 🔴 FAIL | ☐ | |

**Red Gate Evidence:**
- Stub commit hash: `___`
- Tất cả FAIL? ☐ Yes → **GATE-2 PASS**
- Log: `07_Reports/red-gate/EIS-G2-AUTH-TDD-001.log`

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [ ] `EIS-G2-AUTH-IMP-001` đã review
- [ ] Logic Issues §2 được BA và Tech Lead xác nhận, đặc biệt L4, L5, L6
- [ ] CORE Chặng 0, Chặng 1 đã merge
- [ ] Migration §5.2 của TDS M1 đã có trong file SQL

### Exit Criteria (DoD)

- [ ] `.\mvnw.cmd -Dtest="*AuthServiceImplTest,*HoSoKhach*,*QuanLyTaiKhoan*,*HangPhong*,*YeuCauDuLieu*,*RegisterRequest*,*MasterData*" test` xanh
- [ ] Integration M1 xanh
- [ ] Coverage ≥ 80% dòng cho `AuthServiceImpl`, `YeuCauDuLieuServiceImpl` và các service MỚI
- [ ] TC-UC02-07, TC-UC02-08 xanh **trước** mọi merge khác của M1
- [ ] Không có CCCD thật hay mật khẩu trong code test

**Exit Criteria bổ sung — CASE 2.0:**

- [ ] Red Gate §5.1 có bằng chứng
- [ ] `.\mvnw.cmd test-compile` không lỗi `cannot find symbol`
- [ ] Không có biến `static` không `final` trong class test
- [ ] Mọi `hasMessage(...)` có comment nguồn (UC/BR)

### Suspension Criteria

- ADR-006 chưa được chấp nhận → hoãn TC-UC01-03
- Nhóm chưa quyết định upload file ảnh danh mục → hoãn TC-UC04-05

---

## 7. Rollback Plan

```powershell
git revert <commit-hash>
mysql -u root -p hotel_management < 05_Development\database\hotel_management.sql
```

> Gap M1 vẫn mở → giữ nguyên trạng thái ❌ trong TDS §2.

---

## 8. CASE 2.0 Anti-Pattern Detection (AI-Assisted TCs)

| AP-ID | Anti-Pattern | Dấu hiệu | Check | Gate |
|---|---|---|---|---|
| AP-AI-001 | Unconstrained Generation | TC không tham chiếu BR/UC | ☑ Mọi TC có Oracle Source | G-0 |
| AP-AI-002 | Green-from-Birth | TC nhóm B chưa mutation check | ☐ Chờ chạy | G-2 ★ |
| AP-AI-003 | Implicit Decision | Test giả định RS256, cookie mà chưa có ADR | ☑ RS256 không test; cookie có ADR-006 | G-1 |
| AP-AI-004 | Layer Violation | Test kiểm BR trong Controller | ☑ BR test ở Service; Controller chỉ test phân quyền, HTTP status | G-4 |
| AP-AI-005 | Hallucinated Contract | Import class không có | ☑ Entity, DTO, Repository method hiện có đã đối chiếu code. Class/method MỚI được đánh dấu rõ | G-3 |

| AP detected | TC ID | Mô tả | Fix action | Fixed? |
|---|---|---|---|---|
| AP-AI-005 (đã xử lý) | TC-UC01-04, Fixtures | Nghi ngờ `VaiTro` thiếu builder | Đã mở `entity/VaiTro.java`: có `@Builder`, `@NoArgsConstructor` | ☑ |

---

## 9. Đề xuất bổ sung RTM

| Mã mới | UC | BR / Nguồn | Mô tả |
|---|---|---|---|
| TC-UC01-09 | UC01 | BR-DATA-07, EF01-A | Email trùng trả 409 kèm thông báo |
| TC-UC01-10 | UC01 | BR-BIZ-04 | Xác thực email |
| TC-UC01-11 | UC01 | Coding Convention | HTTP 401 khi sai mật khẩu |
| TC-UC02-07 | UC02 | BR-LEGAL-06 | Chống IDOR xem hồ sơ |
| TC-UC02-08 | UC02 | BR-LEGAL-06 | Chống IDOR đổi mật khẩu |
| TC-UC04-06 | UC04 | UC04 Sub-flow Menu | CRUD món ăn |
| TC-UC05-07 | UC05 | UC05 bước 3 | Xác nhận mật khẩu |
| TC-UC05-08 | UC05 | Invariant TDS §6.4 | Không gửi trùng |
| TC-UC05-09 | UC05 | `REJECTED` | Từ chối yêu cầu |

---

*TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol.*
