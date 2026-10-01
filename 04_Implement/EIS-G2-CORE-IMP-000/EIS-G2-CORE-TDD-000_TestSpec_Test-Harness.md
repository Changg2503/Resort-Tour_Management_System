# TEST-DRIVEN DEVELOPMENT SPECIFICATION
# Đặc tả Kiểm thử — Hạ tầng dùng chung & Khung kiểm thử (Test Harness)

**Document ID:** `EIS-G2-CORE-TDD-000`
**Version:** `1.0`
**Date:** `2026-09-30`
**Status:** `Draft`
**Standard:** ISO/IEC/IEEE 29119-3:2021 — Test Documentation
**Author:** `[Tên] — Backend Developer`
**Reviewed by:** `[ ] [Tech Lead] — Pending`
**DPO Sign-off:** `[ ] Pending`
**Approved by:** `[ ] Pending`
**Classification:** `Internal`
**Template:** [PHASE-4_Test-Spec.md](../../00_Policy/PHASE-4_Test-Spec.md)

**References:**
- [EIS-G2-CORE-IMP-000](EIS-G2-CORE-IMP-000_TDS_Cross-Cutting.md) — Technical Specification gốc
- [ADR-001](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md)
- [Business_Rules.md](../../02_Requirements/Context/Business_Rules.md), [RTM](../../02_Requirements/Requirements_Traceability_Matrix.md)

> **Quy ước TDD:** Viết test trước → chạy → thấy FAIL 🔴 → viết code → PASS 🟢 → dọn code 🔵.
> Không đánh dấu ✅ nếu lệnh `mvnw test` chưa xanh.
> Dữ liệu test là dữ liệu giả (`SYNTHETIC`). Không dùng CCCD, email, số điện thoại thật.

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên] | Khởi tạo tài liệu — khung test dùng chung và TDD cho hạ tầng CORE |

---

## MỤC LỤC

0. [Đọc nhanh & Khung kiểm thử dùng chung](#0-đọc-nhanh--khung-kiểm-thử-dùng-chung)
1. [Thông tin Module](#1-thông-tin-module)
2. [Logic Issues Resolved](#2-logic-issues-resolved)
3. [Test Design Specification](#3-test-design-specification-tds)
4. [Test Case Specification](#4-test-case-specification)
5. [Red-Green-Refactor Tracker](#5-red-green-refactor-tracker)
6. [Entry / Exit Criteria](#6-entry--exit-criteria)
7. [Rollback Plan](#7-rollback-plan)
8. [CASE 2.0 Anti-Pattern Detection](#8-case-20-anti-pattern-detection-ai-assisted-tcs)
9. [Đề xuất bổ sung RTM](#9-đề-xuất-bổ-sung-rtm)

---

## 0. Đọc nhanh & Khung kiểm thử dùng chung

> **TDD là gì, nói kiểu đời thường?** Trước khi xây, ta viết sẵn "biên bản nghiệm thu": *"Nếu khách còn nợ thì không được trả phòng."* Rồi chạy thử biên bản trên hệ thống hiện tại. Nếu hệ thống **vẫn cho** trả phòng thì biên bản báo **đỏ**. Lập trình viên sửa code đến khi biên bản báo **xanh**. Biên bản đó được giữ lại mãi, để sau này ai sửa nhầm thì nó báo đỏ ngay.

Mục này áp dụng cho **cả 5 module**. Các tài liệu TDD của M1–M5 chỉ tham chiếu lại, không lặp.

### 0.1. Hiện trạng

| Hạng mục | Hiện trạng ngày 2026-09-30 |
|---|---|
| Thư mục `05_Development/backend/src/test` | ❌ Không tồn tại, chưa có test nào |
| Thư viện test backend | ✅ `spring-boot-starter-test`, `spring-security-test` đã có trong `pom.xml` |
| DB cho integration test | ❌ Chưa có. Schema dùng stored procedure, trigger, cột `GENERATED`, nên **không dùng được H2** |
| Framework test frontend | ❌ `package.json` chưa có Vitest hay Jest |

### 0.2. Ba tầng test của dự án

| Tầng | Kiểm thử cái gì | Công cụ | Cần DB? | Tỷ trọng |
|---|---|---|---|---|
| **Unit** | Quy tắc BR trong `*ServiceImpl`, dùng Mock thay Repository | JUnit 5 + Mockito + AssertJ (có sẵn trong `spring-boot-starter-test`) | Không | ~70% |
| **Security / Web** | `@PreAuthorize`, mã HTTP trả về, chống IDOR | MockMvc + `spring-security-test` | Có (khởi động context) | ~15% |
| **Integration** | Stored procedure, trigger, khóa đồng thời | Testcontainers MySQL 8 | Có, MySQL thật | ~15% |

> ⚠️ **Cần xác minh khi viết test đầu tiên:** Spring Boot 4 tách nhiều module tự cấu hình. Nếu IDE không tìm thấy import của `@WebMvcTest` hoặc `@AutoConfigureMockMvc`, cần thêm dependency test slice tương ứng của Spring Boot 4.0.6. Không đoán tên artifact, hãy tra tài liệu chính thức của phiên bản đang dùng.

### 0.3. Chặng 0 — Dựng khung test (làm một lần)

**Bước 1: Tạo thư mục**

```
05_Development/backend/src/test/java/com/dev/backend/
├── support/
│   ├── Fixtures.java              ← nhà máy tạo dữ liệu test (Props Isolation)
│   └── MySqlContainerBase.java    ← lớp cha cho integration test
├── core/                          ← test của tài liệu này
├── service/impl/                  ← unit test cho từng ServiceImpl (M1–M5)
├── controller/                    ← security test
└── integration/                   ← test cần MySQL thật
```

**Bước 2: Thêm Testcontainers vào `pom.xml`** *(chỉ cho integration test)*

```xml
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>junit-jupiter</artifactId>
    <scope>test</scope>
</dependency>
<dependency>
    <groupId>org.testcontainers</groupId>
    <artifactId>mysql</artifactId>
    <scope>test</scope>
</dependency>
```

> Nếu Maven báo thiếu `version`, thêm phiên bản Testcontainers cụ thể. Máy chạy test cần Docker Desktop.

**Bước 3: Lớp cha cho integration test**

```java
// support/MySqlContainerBase.java
// File SQL gốc có lệnh DELIMITER, chỉ trình mysql CLI hiểu được.
// Vì vậy nạp qua thư mục docker-entrypoint-initdb.d thay vì withInitScript().
@Testcontainers
public abstract class MySqlContainerBase {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
            .withDatabaseName("hotel_management")
            .withCopyFileToContainer(
                    MountableFile.forHostPath("../database/hotel_management.sql"),
                    "/docker-entrypoint-initdb.d/01_schema.sql");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "root");
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }
}
```

**Bước 4: Quy ước đặt tên test** *(theo Coding Convention §11-T6)*

```java
@Test
@DisplayName("TC-UC09-08 | BR-BIZ-19 | Chặn check-out khi Folio còn nợ")
void TC_UC09_08_checkOut_conNo_phaiBiChan() { ... }
```

| Thành phần | Quy tắc |
|---|---|
| Tên class test | `<ClassDuocTest>Test`, ví dụ `DatPhongServiceImplTest` |
| `@DisplayName` | `"<TC-ID> | <BR-ID> | <mô tả tiếng Việt>"` |
| Tên method | `TC_UCxx_yy_<hanhDong>_<dieuKien>_<ketQua>` |
| Javadoc đầu class | `@trace <UC> | <TDD doc ID>` |

**Bước 5: Lệnh chạy**

```powershell
cd 05_Development\backend
.\mvnw.cmd test                                   # chạy tất cả
.\mvnw.cmd -Dtest=DatPhongServiceImplTest test    # chạy một class
.\mvnw.cmd -Dtest="*ServiceImplTest" test         # chỉ unit test, không cần Docker
```

### 0.4. Red Gate cho code đã tồn tại (quan trọng)

Template gốc giả định viết code mới từ đầu. Dự án này **đã có code**, nên có hai trường hợp:

| Trường hợp | Ví dụ | Test chạy trên code hiện tại | Cách qua Red Gate |
|---|---|---|---|
| **A. Quy tắc chưa được code** | `BR-BIZ-19` chặn check-out | 🔴 FAIL tự nhiên | Ghi log FAIL làm bằng chứng, rồi sửa code |
| **B. Quy tắc đã có sẵn** | `BR-BIZ-31` chống over-booking tour | 🟢 PASS ngay | **Mutation check:** tạm comment dòng code hiện thực quy tắc, chạy lại phải thấy FAIL, rồi hoàn tác |

> Test ở trường hợp B mà không làm mutation check được coi là **AP-AI-002 Green-from-Birth** và bị reject. Lý do: test có thể đang không kiểm tra gì cả.

**Mẫu ghi bằng chứng Red Gate** (lưu vào `07_Reports/red-gate/<TDD-ID>.log`):

```
[2026-10-01 09:12] TC-UC09-08  case=A  result=FAIL  expected=CommonException  actual=no exception
[2026-10-01 09:20] TC-UC16-01  case=B  mutation="comment reserveSeats() check"  result=FAIL  -> reverted
```

### 0.5. Props Isolation Boilerplate (Java)

> ⭐ **CASE 2.0:** Mỗi test tạo đối tượng mới qua factory. Không dùng biến `static` có thể bị sửa giữa các test.

```java
// support/Fixtures.java — mỗi module bổ sung factory của mình vào đây
public final class Fixtures {
    private Fixtures() {}

    public static NguoiDung khach(String id, String email) {
        NguoiDung u = NguoiDung.builder()
                .email(email)
                .passwordHash("$2a$12$synthetic")
                .fullName("Khách Test")
                .status(UserStatus.ACTIVE)
                .build();
        u.setId(id);                // id thuộc BaseEntity, set qua setter
        return u;
    }

    public static CustomUserDetails principal(NguoiDung u) {
        return CustomUserDetails.build(u);   // hàm factory có sẵn trong security/CustomUserDetails
    }
}
```

> `NguoiDung.builder()` có sẵn nhờ `@Builder` của Lombok trên Entity. Trường `roles` có `@Builder.Default` nên luôn là tập rỗng mới.

### 0.6. Lưu ý Mockito

- Dùng `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks`. ServiceImpl dùng `@RequiredArgsConstructor`, nên Mockito tiêm qua constructor.
- Chế độ mặc định là *strict stubs*: stub không dùng đến sẽ làm test lỗi `UnnecessaryStubbingException`. Chỉ stub đúng cái test cần.
- Service nào đọc `SecurityContextHolder` (ví dụ `DatPhongServiceImpl.canViewFullIdNumber`) thì đặt context trong test và **xóa trong `@AfterEach`** bằng `SecurityContextHolder.clearContext()`.

---

## 1. Thông tin Module

| Field | Value |
|-------|-------|
| **Feature / Gap ID** | `CORE-GAP-01` … `CORE-GAP-07` (xem §2) |
| **Module** | `CORE — Platform / Shared Kernel` |
| **Spec gốc** | `EIS-G2-CORE-IMP-000` |
| **Priority** | 🔴 P0 — các module khác phụ thuộc |
| **Sprint** | `[S?] ([ngày bắt đầu] → [ngày kết thúc])` — điền theo `01_Planning/03_Sprint_Plan_&_Timeline.md` |
| **Data Classification** | `Sensitive-PII` |
| **Compliance Scope** | NĐ 356/2025 Điều 4 (dữ liệu nhạy cảm), Luật BVDLCN 91/2025 |
| **Upstream Dependencies** | JDK `javax.crypto`, Spring Security, MySQL 8 |
| **Downstream Consumers** | M1–M5 |

### 1.1. AI Generation Context (CASE 2.0)

| Field | Value |
|-------|-------|
| **AI Assisted?** | `Yes` |
| **Constraint Source** | `EIS-G2-CORE-IMP-000 §17`, `ADR-001 §AI Prompt Constraint` |
| **Constraints Injected** | C1 `CommonException(HttpStatus, String)`; C2 chỉ mã hóa qua `EncryptionService`; C3 audit trong cùng transaction; C5 không log PII |
| **Model** | `Claude — claude-fable-5-1` |
| **Trust Level** | `T2 → T3 (pending Red Gate)` |

---

## 2. Logic Issues Resolved

> Sai lệch giữa tài liệu yêu cầu và code/schema thật. Test encode **hành vi đã chốt**.

| # | Spec gốc | Thực tế | Fix áp dụng trong test |
|---|---|---|---|
| L1 | Coding Convention cũ ghi có `CommonException(HttpStatus, message)` | Chỉ có `(String)`, `(String, Throwable)` và `(HttpStatus, Object data)` do `@AllArgsConstructor` | Test yêu cầu `(HttpStatus, String)` giữ `getMessage()` |
| L2 | UC01 BR01-2 yêu cầu JWT RS256 | `JwtTokenProvider` dùng HS256; Business_Rules không có yêu cầu RS256 | Giữ HS256, test kiểm tra thời hạn chứ không kiểm tra thuật toán. RS256 cần ADR riêng nếu nhóm muốn |
| L3 | BR-BIZ-03 access token 15 phút | `app.jwt.expiration-ms: 86400000` (24 giờ) | Test yêu cầu `exp - iat = 900` giây |
| L4 | BR-BIZ-01 BCrypt cost ≥ 12 | `new BCryptPasswordEncoder()` mặc định cost 10 | Test yêu cầu hash bắt đầu bằng `$2a$12$` |
| L5 | BR-LEGAL-05 cần bảng audit | Schema không có bảng audit | Test dùng bảng MỚI `nhat_ky_kiem_toan` theo TDS §5.2 |
| L6 | TDS template dùng Prisma, PostgreSQL, `npm test` | Dự án dùng JPA, MySQL, Maven | Mọi lệnh và code test viết cho Java/Maven |

---

## 3. Test Design Specification (TDS)

### TDS-01 — Scope

```
CORE bao gồm:
├── exception/  CommonException, GlobalExceptionHandler         (Unit)
├── service/    EncryptionService, AuditLogService  (MỚI)        (Unit)
├── security/   JwtTokenProvider, RateLimitFilter (MỚI)          (Unit)
├── config/     SecurityConfig: BCrypt cost                     (Unit)
└── database/   trigger append-only của nhat_ky_kiem_toan        (Integration MySQL)
```

### TDS-02 — Test Basis

| Source | Items Derived |
|---|---|
| ADR-001 R3 | Lỗi nghiệp vụ phải có HTTP status và thông báo đúng |
| ADR-002 (đề xuất) | AES-256-GCM, IV 12 byte, tag 16 byte |
| ADR-004 (đề xuất) | Audit log append-only, lấy danh tính từ context |
| BR-LEGAL-01 | Mã hóa CCCD |
| BR-LEGAL-05 | Audit log |
| BR-LEGAL-06 | Che số `****1234` |
| BR-BIZ-01 | BCrypt cost ≥ 12 |
| BR-BIZ-03 | Access token 15 phút |
| BR-TECH-01 | 100 req/phút/IP |
| Coding Convention §5.2 | Thông báo lỗi không chứa SQL, stack trace |

### TDS-03 — Test Conditions and Coverage Items

| Condition ID | Test Condition | Coverage Item | Test Cases |
|---|---|---|---|
| CORE-COND-01 | Lỗi nghiệp vụ giữ thông báo và status | `CommonException`, `GlobalExceptionHandler.handleCommon` | TC-CORE-01, 02 |
| CORE-COND-02 | Vi phạm ràng buộc DB trả 409 | `GlobalExceptionHandler` | TC-CORE-03 |
| CORE-COND-03 | Mã hóa đúng và an toàn | `EncryptionService` | TC-CORE-04, 05, 06 |
| CORE-COND-04 | Che số đúng | `EncryptionService.mask` | TC-CORE-07 |
| CORE-COND-05 | Audit không thể giả mạo và không sửa được | `AuditLogServiceImpl`, trigger | TC-CORE-08, INT-01 |
| CORE-COND-06 | Chặn tần suất | `RateLimitFilter` | TC-CORE-09 |
| CORE-COND-07 | Token và mật khẩu đúng chuẩn | `JwtTokenProvider`, `SecurityConfig` | TC-CORE-10, 11 |
| CORE-COND-08 | Không lộ dữ liệu nhạy cảm | `RequestLoggingFilter`, `handleOther` | TC-CORE-12, 13 |

### TDS-04 — Test Techniques

| Technique | Applied To | Rationale |
|---|---|---|
| Equivalence Partitioning | Độ dài chuỗi đưa vào `mask()` | Chuỗi rỗng, ≤ 4 ký tự, > 4 ký tự xử lý khác nhau |
| Boundary Value Analysis | Request thứ 100 và 101 | Ranh giới đúng của rate limit |
| Error Guessing | Sửa 1 byte ciphertext | Tấn công giả mạo dữ liệu mã hóa |
| Error Guessing | Truyền userId giả vào audit | Tấn công giả mạo người thực hiện |

### TDS-05 — Test Data Requirements

| Fixture ID | Type | Value / Logic | Mục đích |
|---|---|---|---|
| `FX-CORE-01` | env | `APP_ENCRYPTION_KEY` = base64 của 32 byte `0x01` | Khóa AES cố định cho test |
| `FX-CORE-02` | env | `APP_HASH_KEY` = base64 của 32 byte `0x02` | Khóa HMAC cố định |
| `FX-CORE-03` | string | `"000000000123"` | CCCD giả |
| `FX-CORE-04` | JWT secret | Chuỗi 32 ký tự `"test-secret-test-secret-test-sec"` | Tạo `JwtTokenProvider` trong test |
| `FX-CORE-05` | SecurityContext | `Fixtures.principal(Fixtures.khach("u-001","khach01@test.local"))` | Người thực hiện cho audit |

---

## 4. Test Case Specification

> **Status:** 🔴 Not written / 🟡 Written-failing / 🟢 Passing

### TC-CORE-01 — `CommonException` giữ nguyên thông báo khi truyền HttpStatus

**Severity:** `HIGH`
**Legal:** —
**Feature Under Test:** `CommonException(HttpStatus, String)`
**Test File:** `src/test/java/com/dev/backend/core/CommonExceptionTest.java`
**TDD Phase:** 🔴 RED — trường hợp A
**Condition Ref:** `CORE-COND-01`
**Oracle Source:** `ADR-001 §Risks R3`

**Preconditions:** Không có.

**Test Steps:**
1. Arrange: không cần.
2. Act: `CommonException ex = new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng");`
3. Assert: `getMessage()` và `getHttpStatus()`.

```java
@Test
@DisplayName("TC-CORE-01 | ADR-001 R3 | Giữ message khi truyền HttpStatus")
void TC_CORE_01_constructorHttpStatusString_giuMessage() {
    CommonException ex = new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng");
    assertThat(ex.getMessage()).isEqualTo("Email đã được sử dụng");
    assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT);
}
```

**Expected Result (PASS):** message = `"Email đã được sử dụng"`, status = `409`.
**Expected Result (FAIL):** `getMessage()` trả `null` vì chuỗi rơi vào `data`.
**Current Status:** 🔴 Not written
**Implementation Note:** Thêm constructor như TDS §8.1.

---

### TC-CORE-02 — `handleCommon` trả đúng HTTP status và `msg`

**Severity:** `HIGH`
**Feature Under Test:** `GlobalExceptionHandler.handleCommon()`
**Test File:** `src/test/java/com/dev/backend/core/GlobalExceptionHandlerTest.java`
**TDD Phase:** 🔴 RED — phụ thuộc TC-CORE-01
**Oracle Source:** `ADR-001 R3`, TDS §9.3

**Test Steps:**
1. Arrange: `GlobalExceptionHandler handler = new GlobalExceptionHandler();`
2. Act: `handler.handleCommon(new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy phòng"))`
3. Assert: status 404, body `code = 404`, `msg = "Không tìm thấy phòng"`.

**Expected Result (FAIL):** body `msg = null`.
**Current Status:** 🔴 Not written

---

### TC-CORE-03 — Vi phạm ràng buộc DB trả 409 thay vì 500

**Severity:** `MEDIUM`
**Feature Under Test:** `GlobalExceptionHandler.handleDataIntegrity()` *(MỚI)*
**TDD Phase:** 🔴 RED — trường hợp A
**Oracle Source:** TDS §10 `CORE-409`

**Test Steps:**
1. Act: gọi handler với `new DataIntegrityViolationException("Duplicate entry 'X' for key 'uq_dat_ban_slot'")`.
2. Assert: status 409; `msg` **không chứa** chuỗi `uq_dat_ban_slot`.

**Expected Result (FAIL):** Rơi vào `handleOther()` → 500 và lộ tên constraint.
**Implementation Note:** Lỗi này xảy ra thật khi hai khách đặt cùng bàn cùng giờ (M3 `BR-BIZ-26`).
**Current Status:** 🔴 Not written

---

### TC-CORE-04 — AES-GCM mã hóa rồi giải mã ra đúng chuỗi gốc

**Severity:** `CRITICAL`
**Legal:** `BR-LEGAL-01` — NĐ 356/2025 Điều 4
**Feature Under Test:** `AesGcmEncryptionService.encrypt()` / `decrypt()` *(MỚI)*
**Test File:** `src/test/java/com/dev/backend/core/AesGcmEncryptionServiceTest.java`
**TDD Phase:** 🔴 RED — class chưa tồn tại
**Oracle Source:** `ADR-002 §Quyết định`

**Preconditions:** `FX-CORE-01`, `FX-CORE-02`, `FX-CORE-03`

```java
@Test
@DisplayName("TC-CORE-04 | BR-LEGAL-01 | Mã hóa rồi giải mã ra đúng CCCD")
void TC_CORE_04_encryptDecrypt_roundTrip() {
    EncryptionService enc = newService();            // factory trong test, dùng FX-CORE-01/02
    byte[] cipher = enc.encrypt("000000000123");
    assertThat(cipher).hasSize(12 + "000000000123".length() + 16);
    assertThat(new String(cipher, StandardCharsets.UTF_8)).doesNotContain("000000000123");
    assertThat(enc.decrypt(cipher)).isEqualTo("000000000123");
}
```

**Expected Result (PASS):** Giải mã ra đúng chuỗi; độ dài = 12 + n + 16.
**Expected Result (FAIL):** Không biên dịch được (class chưa có) — đây là Red hợp lệ.
**Current Status:** 🔴 Not written

---

### TC-CORE-05 — Cùng một CCCD mã hóa hai lần ra hai kết quả khác nhau

**Severity:** `HIGH`
**Legal:** `BR-LEGAL-01`
**Oracle Source:** `ADR-002` — IV ngẫu nhiên mỗi lần

**Test Steps:** Gọi `encrypt("000000000123")` hai lần, so sánh bằng `Arrays.equals`.
**Expected Result (PASS):** Hai mảng khác nhau.
**Expected Result (FAIL):** Giống nhau, nghĩa là IV cố định, kẻ tấn công so khớp được bản mã.
**Current Status:** 🔴 Not written

---

### TC-CORE-06 — Sửa 1 byte bản mã thì giải mã thất bại (SECURITY)

**Severity:** `CRITICAL`
**OWASP:** `A02:2021 — Cryptographic Failures`
**CWE:** `CWE-353 — Missing Support for Integrity Check`
**Feature Under Test:** `AesGcmEncryptionService.decrypt()`
**TDD Phase:** 🔴 RED

**Test Steps (Attack Simulation):**
1. `byte[] c = enc.encrypt("000000000123");`
2. `c[20] ^= 0x01;` — đảo 1 bit trong phần ciphertext.
3. `assertThatThrownBy(() -> enc.decrypt(c)).isInstanceOf(CommonException.class);`

**Expected Result (PASS):** Ném `CommonException` status 500, message không chứa chuỗi CCCD.
**Expected Result (FAIL):** Trả về chuỗi rác, nghĩa là không có kiểm tra toàn vẹn.
**Current Status:** 🔴 Not written

---

### TC-CORE-07 — `mask()` che đúng

**Severity:** `HIGH`
**Legal:** `BR-LEGAL-06`
**Oracle Source:** `BR-LEGAL-06` ("dạng masked: `****1234`"); logic hiện có `DatPhongServiceImpl.maskIdNumber()`

| Input | Expected |
|---|---|
| `"000000001234"` | `"********1234"` |
| `"1234"` | `"****"` |
| `""` | `null` |
| `null` | `null` |

**Technique:** Equivalence Partitioning (`@ParameterizedTest` + `@CsvSource`).
**TDD Phase:** 🔴 RED — trường hợp A với class mới; logic cũ làm oracle.
**Current Status:** 🔴 Not written

---

### TC-CORE-08 — Audit log lấy người thực hiện từ SecurityContext (SECURITY)

**Severity:** `CRITICAL`
**OWASP:** `A09:2021 — Security Logging and Monitoring Failures`
**Legal:** `BR-LEGAL-05`
**Feature Under Test:** `AuditLogServiceImpl.ghiNhan()` *(MỚI)*
**Oracle Source:** `ADR-004`, TDS §8.3

**Preconditions:** `FX-CORE-05` đặt vào `SecurityContextHolder`; mock `NhatKyKiemToanRepository`.

**Test Steps:**
1. Act: `auditLogService.ghiNhan("READ_ID_NUMBER", "khai_bao_luu_tru", "kb-001")`.
2. Assert: dùng `ArgumentCaptor<NhatKyKiemToan>` bắt đối tượng truyền vào `save()`.
3. Kiểm tra `nguoiDungId = "u-001"`, `action`, `targetTable`, `targetId` đúng.

**Expected Result (FAIL):** Class chưa tồn tại.
**Current Status:** 🔴 Not written

---

### TC-CORE-09 — Request thứ 101 trong 1 phút bị 429

**Severity:** `HIGH`
**OWASP:** `A07:2021 — Identification and Authentication Failures` (chống dò mật khẩu)
**Legal:** `BR-TECH-01`
**Feature Under Test:** `RateLimitFilter` *(MỚI)*
**Technique:** Boundary Value Analysis

**Test Steps:**
1. Tạo filter với đồng hồ giả (`java.time.Clock.fixed(...)`) để test không phụ thuộc thời gian thật.
2. Gửi 100 `MockHttpServletRequest` `POST /api/auth/login` cùng `remoteAddr = "10.0.0.1"`.
3. Gửi request thứ 101.

**Expected Result (PASS):** 100 request đầu qua filter; request 101 nhận status 429 và header `Retry-After`.
**Expected Result (FAIL):** Request 101 vẫn qua.
**Implementation Note:** `MockHttpServletRequest`, `MockHttpServletResponse`, `MockFilterChain` có trong `spring-test`.
**Current Status:** 🔴 Not written

---

### TC-CORE-10 — Access token hết hạn sau đúng 15 phút

**Severity:** `HIGH`
**Legal:** `BR-BIZ-03`
**Feature Under Test:** `JwtTokenProvider.generateAccessToken()`
**TDD Phase:** 🔴 RED — trường hợp A (cấu hình hiện tại là 24 giờ)

**Test Steps:**
1. Tạo `new JwtTokenProvider(FX-CORE-04, 900000L, 604800000L)`.
2. Sinh token cho `Fixtures.principal(...)`.
3. So sánh `getExpirationFromJWT(token)` với thời điểm hiện tại.

**Expected Result (PASS):** Chênh lệch trong khoảng 899–900 giây.
**Implementation Note:** Test này kiểm tra **giá trị cấu hình** được đọc từ `application.yml`. Thêm một test đọc file cấu hình bằng `@SpringBootTest(properties=...)` hoặc kiểm tra thủ công ở §14.3 của TDS.
**Current Status:** 🔴 Not written

---

### TC-CORE-11 — BCrypt cost ≥ 12

**Severity:** `CRITICAL`
**Legal:** `BR-BIZ-01`
**Feature Under Test:** `SecurityConfig.passwordEncoder()`
**TDD Phase:** 🔴 RED — trường hợp A

```java
@Test
@DisplayName("TC-CORE-11 | BR-BIZ-01 | BCrypt cost >= 12")
void TC_CORE_11_bcryptCost_toiThieu12() {
    PasswordEncoder encoder = new SecurityConfig(null, null).passwordEncoder();
    assertThat(encoder.encode("Abcdef12")).startsWith("$2a$12$");
}
```

> `SecurityConfig` dùng `@RequiredArgsConstructor` với 2 tham số. Truyền `null` được vì `passwordEncoder()` không dùng chúng.

**Expected Result (FAIL):** Prefix `$2a$10$`.
**Implementation Note:** `new BCryptPasswordEncoder(12)`. Hash cũ cost 10 vẫn đăng nhập được vì BCrypt đọc cost từ chính chuỗi hash.
**Current Status:** 🔴 Not written

---

### TC-CORE-12 — Log request không chứa CCCD, mật khẩu (SECURITY)

**Severity:** `HIGH`
**OWASP:** `A09:2021`
**Legal:** `BR-LEGAL-05`
**Feature Under Test:** `RequestLoggingFilter` *(MỚI)*

**Test Steps:**
1. Gắn một `ListAppender` của Logback vào logger của filter.
2. Gửi `POST /api/auth/login` body `{"email":"a@test.local","password":"Abcdef12"}`.
3. Duyệt các dòng log đã bắt.

**Expected Result (PASS):** Có đúng một dòng dạng `[ts, POST, /api/auth/login, anonymous, <status>, <ms>]`. Không dòng nào chứa `Abcdef12`.
**Current Status:** 🔴 Not written

---

### TC-CORE-13 — Lỗi 500 không trả nội dung exception ra client (SECURITY)

**Severity:** `MEDIUM`
**OWASP:** `A05:2021 — Security Misconfiguration`
**CWE:** `CWE-209 — Information Exposure Through an Error Message`
**Feature Under Test:** `GlobalExceptionHandler.handleOther()`
**TDD Phase:** 🔴 RED — trường hợp A

**Test Steps:** Gọi `handleOther(new RuntimeException("Table 'hotel_management.xyz' doesn't exist"))`.
**Expected Result (PASS):** `msg` không chứa `hotel_management`.
**Expected Result (FAIL):** `msg = "Lỗi hệ thống: Table 'hotel_management.xyz' doesn't exist"`.
**Current Status:** 🔴 Not written

---

### INTEGRATION TEST CASES

### TC-CORE-INT-01 — Trigger chặn sửa audit log

**Severity:** `HIGH`
**Feature Under Test:** Trigger `trg_nkkt_no_update`, `trg_nkkt_no_delete` *(MỚI)*
**Test File:** `src/test/java/com/dev/backend/integration/AuditLogTriggerIT.java`
**TDD Phase:** 🔴 RED — bảng chưa có
**Condition Ref:** `CORE-COND-05`

**Preconditions:** Lớp cha `MySqlContainerBase`; file SQL đã có DDL §5.2 của TDS.

**Test Steps:**
1. `jdbcTemplate.update("INSERT INTO nhat_ky_kiem_toan (id, action, target_table) VALUES ('a-1','TEST','t')")`
2. `jdbcTemplate.update("UPDATE nhat_ky_kiem_toan SET action='X' WHERE id='a-1'")`
3. `jdbcTemplate.update("DELETE FROM nhat_ky_kiem_toan WHERE id='a-1'")`

**Expected Result (PASS):** Bước 2 và 3 ném `DataAccessException` có thông điệp `append-only`. Dòng vẫn còn nguyên.
**DB Assertion:**
```java
String action = jdbcTemplate.queryForObject(
        "SELECT action FROM nhat_ky_kiem_toan WHERE id='a-1'", String.class);
assertThat(action).isEqualTo("TEST");
```
**Current Status:** 🔴 Not written

---

## 5. Red-Green-Refactor Tracker

| TC ID | Test File | Case | 🔴 RED confirmed | 🟢 GREEN (commit) | 🔵 REFACTOR note |
|---|---|---|---|---|---|
| TC-CORE-01 | `core/CommonExceptionTest.java` | A | `[ ]` | | |
| TC-CORE-02 | `core/GlobalExceptionHandlerTest.java` | A | `[ ]` | | |
| TC-CORE-03 | `core/GlobalExceptionHandlerTest.java` | A | `[ ]` | | |
| TC-CORE-04 | `core/AesGcmEncryptionServiceTest.java` | A | `[ ]` | | |
| TC-CORE-05 | `core/AesGcmEncryptionServiceTest.java` | A | `[ ]` | | |
| TC-CORE-06 | `core/AesGcmEncryptionServiceTest.java` | A | `[ ]` | | |
| TC-CORE-07 | `core/AesGcmEncryptionServiceTest.java` | A | `[ ]` | | Xóa `maskIdNumber()` private khỏi `DatPhongServiceImpl` |
| TC-CORE-08 | `core/AuditLogServiceImplTest.java` | A | `[ ]` | | |
| TC-CORE-09 | `core/RateLimitFilterTest.java` | A | `[ ]` | | |
| TC-CORE-10 | `core/JwtTokenProviderTest.java` | A | `[ ]` | | |
| TC-CORE-11 | `core/SecurityConfigTest.java` | A | `[ ]` | | |
| TC-CORE-12 | `core/RequestLoggingFilterTest.java` | A | `[ ]` | | |
| TC-CORE-13 | `core/GlobalExceptionHandlerTest.java` | A | `[ ]` | | |
| TC-CORE-INT-01 | `integration/AuditLogTriggerIT.java` | A | `[ ]` | | |

### 5.1. Red Gate Protocol (GATE-2)

Stub cho class mới:

```java
// Red Phase — stub PHẢI ném lỗi
public class AesGcmEncryptionService implements EncryptionService {
    public byte[] encrypt(String plain)       { throw new UnsupportedOperationException("Red Phase stub"); }
    public String decrypt(byte[] cipher)      { throw new UnsupportedOperationException("Red Phase stub"); }
    public String hashForLookup(String plain) { throw new UnsupportedOperationException("Red Phase stub"); }
    public String mask(String plain)          { throw new UnsupportedOperationException("Red Phase stub"); }
}
```

| TC ID | Stub Result | Expected | Actual | Root Cause nếu PASS bất thường |
|---|---|---|---|---|
| TC-CORE-01…13 | stub / code hiện tại | 🔴 FAIL | ☐ FAIL ☐ PASS | ☐ Tautology ☐ Shared state ☐ Hallucinated import |
| TC-CORE-INT-01 | bảng chưa tồn tại | 🔴 FAIL | ☐ FAIL ☐ PASS | |

**Red Gate Evidence:**
- Stub commit hash: `___`
- Tất cả FAIL? ☐ Yes → **GATE-2 PASS** (T2 → T3)
- Log file: `07_Reports/red-gate/EIS-G2-CORE-TDD-000.log`

---

## 6. Entry / Exit Criteria

### Entry Criteria

- [ ] `EIS-G2-CORE-IMP-000` đã được review
- [ ] Logic Issues §2 đã được Tech Lead xác nhận
- [ ] ADR-002, ADR-004 ở trạng thái `Accepted`
- [ ] Đã hoàn thành Chặng 0 (§0.3)

### Exit Criteria (Definition of Done)

- [ ] `.\mvnw.cmd test` xanh toàn bộ, không có `@Disabled`
- [ ] Integration test xanh trên máy có Docker
- [ ] Coverage ≥ 80% dòng cho các class MỚI của CORE
- [ ] Không có CCCD, mật khẩu, token trong log (§14.2 của TDS)

**Exit Criteria bổ sung — CASE 2.0:**

- [ ] **Red Gate (§5.1)** có bằng chứng cho mọi TC
- [ ] **Contract Existence:** mọi import trong test resolve được. Kiểm tra bằng `.\mvnw.cmd test-compile`, kỳ vọng không có lỗi `cannot find symbol`
- [ ] **Props Isolation:** không có trường `static` không `final` bị gán trong class test
  ```powershell
  Select-String -Path src\test\java -Pattern "static (?!final)\w+ \w+ =" -Recurse
  # Kỳ vọng: không có kết quả
  ```
- [ ] **Oracle Source:** mọi `assertThat` quan trọng có comment nguồn BR/ADR

### Suspension Criteria

- Docker không chạy được trên máy của đa số thành viên → tạm chỉ chạy Unit, ghi rõ trong báo cáo sprint
- Phát hiện Spring Boot 4 thiếu test slice → dừng tầng Security test, hỏi Tech Lead

---

## 7. Rollback Plan

```powershell
# Revert code test và code triển khai của một chặng
git revert <commit-hash>

# Khôi phục DB local
mysql -u root -p hotel_management < 05_Development\database\hotel_management.sql
```

---

## 8. CASE 2.0 Anti-Pattern Detection (AI-Assisted TCs)

| AP-ID | Anti-Pattern | Dấu hiệu | Check | Gate |
|---|---|---|---|---|
| AP-AI-001 | Unconstrained Generation | TC không tham chiếu ADR/BR | ☑ Mọi TC có Oracle Source | G-0 |
| AP-AI-002 | Green-from-Birth | Test PASS ngay trên code cũ mà không mutation check | ☐ Chờ chạy | G-2 ★ |
| AP-AI-003 | Implicit Decision | Test giả định kiến trúc chưa có ADR | ☑ ADR-002, 004 đã đề xuất trong TDS | G-1 |
| AP-AI-004 | Layer Violation | Test kiểm tra logic nghiệp vụ trong Controller | ☑ Không có | G-4 |
| AP-AI-005 | Hallucinated Contract | Test import class không tồn tại | ☑ Class MỚI được đánh dấu rõ, còn lại đã đối chiếu code | G-3 |

| AP detected | TC ID | Mô tả | Fix action | Fixed? |
|---|---|---|---|---|
| — | — | — | — | — |

---

## 9. Đề xuất bổ sung RTM

> Theo Coding Convention "Luật vàng 3", mã truy vết phải tồn tại trong RTM. Các mã dưới đây là **mã mới**, cần BA thêm vào RTM trước khi merge test.

| Mã mới | Nhóm | Liên kết BR/ADR | Ghi chú |
|---|---|---|---|
| TC-CORE-01 … TC-CORE-13 | Hạ tầng | ADR-001, ADR-002, ADR-004, BR-LEGAL-01/05/06, BR-BIZ-01/03, BR-TECH-01 | Đề xuất thêm mục "PHẦN 4 — Hạ tầng dùng chung" vào RTM |
| TC-CORE-INT-01 | Hạ tầng | BR-LEGAL-05 | |

---

*TDD Template v2.0 — Tích hợp CASE 2.0 Anti-Pattern Detection & Red Gate Protocol.*
