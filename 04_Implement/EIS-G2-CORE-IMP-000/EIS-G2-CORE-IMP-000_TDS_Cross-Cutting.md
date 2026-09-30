# ENGINEERING DOCUMENTATION STANDARD (EDS) v2.0
# Đặc tả Kỹ thuật — Hạ tầng dùng chung (Cross-Cutting Concerns)

| Field | Value |
|-------|-------|
| **Document ID** | `EIS-G2-CORE-IMP-000` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Draft` |
| **Document Owner** | `[Tech Lead nhóm G2]` |
| **Author** | `[Tên] — Backend Developer` |
| **Reviewed by** | `[Tech Lead]` |
| **DPO Sign-off** | `[ ] Pending` *(bắt buộc — tài liệu định nghĩa cách mã hóa và ghi log dữ liệu cá nhân)* |
| **Approved by** | `[Giảng viên hướng dẫn / Principal Architect]` |
| **Last Review** | `2026-09-30` |
| **Based on EDS** | `v2.0` — template [PHASE-3_TDS.md](../../00_Policy/PHASE-3_TDS.md) |
| **Tuân thủ** | [ADR-001 MVC](../../03_Design/ADR-001_MVC_Architecture.md), [Coding_Convention.md](../../03_Design/Coding_Convention.md) |
| **Tài liệu TDD đi kèm** | [EIS-G2-CORE-TDD-000](EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md) |

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung thay đổi |
|------|-----------------|-------------------|
| 2026-09-30 | [Tên — Backend] | Tạo tài liệu lần đầu từ hiện trạng code `05_Development/backend` |

---

## MỤC LỤC

0. [Đọc nhanh cho người không chuyên code](#0-đọc-nhanh-cho-người-không-chuyên-code)
1. [Tổng quan Module](#1-tổng-quan-module)
2. [Ma trận Truy vết](#2-ma-trận-truy-vết-traceability-matrix)
3. [Architecture Decision Records](#3-architecture-decision-records-adr)
4. [Non-Functional Requirements & SLA](#4-non-functional-requirements--sla)
5. [Static Modeling](#5-static-modeling-mô-hình-tĩnh)
6. [Dynamic Modeling](#6-dynamic-modeling-mô-hình-động)
7. [Domain Event Catalog](#7-domain-event-catalog)
8. [Interface Specification](#8-interface-specification-đặc-tả-giao-diện)
9. [API Specification](#9-api-specification)
10. [Bảng mã lỗi](#10-bảng-mã-lỗi-error-codes)
11. [Quy trình Triển khai](#11-quy-trình-triển-khai-step-by-step)
12. [Rollback & Incident Runbook](#12-rollback--incident-runbook)
13. [Kịch bản Kiểm thử](#13-kịch-bản-kiểm-thử-chi-tiết)
14. [Phương pháp Xác minh](#14-phương-pháp-xác-minh)
15. [Mẫu thử thực tế](#15-mẫu-thử-thực-tế-api-verification-samples)
16. [Bảng phân quyền](#16-bảng-tổng-hợp-phân-quyền-authorization-matrix)
17. [AI Prompt Constraints](#17-ai-prompt-constraints-case-20)

---

## 0. Đọc nhanh cho người không chuyên code

> **Tài liệu này nói về cái gì?** Về những "tiện ích chung" mà cả 5 module đều dùng. Ví von: nếu mỗi module là một phòng ban của resort, thì tài liệu này mô tả **hệ thống điện, nước, camera và két sắt** dùng chung cho cả tòa nhà.

| Tiện ích chung | Ví von | Vì sao cần | Hiện trạng |
|---|---|---|---|
| Bảo vệ cổng (Security + JWT) | Bảo vệ kiểm tra thẻ ra vào | Chỉ người có quyền mới vào đúng khu vực | ✅ Đã có, cần siết lại |
| Xử lý lỗi tập trung | Quầy tiếp nhận khiếu nại | Mọi lỗi trả về cùng một dạng, không lộ thông tin nội bộ | 🟡 Có nhưng lỗi mất thông báo |
| Mã hóa CCCD (AES-256-GCM) | Két sắt | Luật yêu cầu CCCD phải khóa lại trước khi lưu | ❌ Chưa có |
| Nhật ký kiểm toán (Audit Log) | Camera an ninh | Luật yêu cầu ghi lại ai xem, ai sửa dữ liệu nhạy cảm | ❌ Chưa có |
| Giới hạn tần suất (Rate limit) | Hàng rào chống chen lấn | Chống dò mật khẩu và bot | ❌ Chưa có |
| Khung kiểm thử (Test harness) | Quy trình nghiệm thu | Mọi quy tắc phải có bài test chứng minh | ❌ Chưa có test nào |

**Cách đọc tài liệu:** Mục 2 cho biết mỗi quy tắc nằm ở file nào. Mục 13 liệt kê bài test. Chi tiết từng bài test nằm trong tài liệu TDD đi kèm.

---

## 1. Tổng quan Module

> Module "CORE" không phải Use Case riêng. Đây là tầng hạ tầng mà ADR-001 yêu cầu phải tập trung một chỗ, để mọi Service trong M1–M5 dùng lại thay vì tự viết.

| Field | Value |
|-------|-------|
| **Module Name** | `CORE — Security, Exception, Crypto, Audit, Observability` |
| **Bounded Context** | `Platform / Shared Kernel` |
| **Data Classification** | `Sensitive-PII` *(xử lý CCCD/Passport, mật khẩu, token)* |
| **Compliance Scope** | `NĐ 356/2025/NĐ-CP` · `Luật BVDLCN 91/2025/QH15` · `Luật Cư trú 2020` |
| **Upstream Dependencies** | Spring Security 6, jjwt 0.12.6, MySQL 8, biến môi trường `.env` |
| **Downstream Consumers** | M1 AUTH, M2 ROOM, M3 POS, M4 TOUR, M5 BILL |

### 1.1. Thành phần hiện có trong code

| Thành phần | File thật | Vai trò |
|---|---|---|
| `SecurityConfig` | `config/SecurityConfig.java` | Chuỗi filter, CORS, danh sách endpoint công khai, BCrypt |
| `JwtAuthenticationFilter` | `security/JwtAuthenticationFilter.java` | Đọc Bearer token, nạp `Authentication` |
| `JwtTokenProvider` | `security/JwtTokenProvider.java` | Ký và kiểm tra JWT HS256 |
| `TokenBlacklistService` | `security/TokenBlacklistService.java` | Danh sách token đã logout, lưu trong `ConcurrentHashMap` |
| `CommonException` | `exception/customize/CommonException.java` | Exception nghiệp vụ duy nhất |
| `GlobalExceptionHandler` | `exception/GlobalExceptionHandler.java` | Chuyển exception thành JSON |
| `BaseResponse`, `BaseResponsePaging` | `dto/response/` | Vỏ bọc response `{code, msg, data}` |
| `BaseServiceImpl` | `service/impl/BaseServiceImpl.java` | CRUD, lọc động, phân trang dùng chung |

> Đường dẫn gốc backend: `05_Development/backend/src/main/java/com/dev/backend/`.

### 1.2. Phạm vi của tài liệu

**Trong phạm vi:** sửa `CommonException`, chuẩn hóa response, thiết kế `EncryptionService`, `AuditLogService`, `RateLimitFilter`, cấu hình JWT, request logging, khung kiểm thử.

**Ngoài phạm vi:** nghiệp vụ của từng Use Case (xem tài liệu M1–M5), triển khai HTTPS ở tầng hạ tầng mạng (cần reverse proxy khi deploy, ghi ở §4.3).

---

## 2. Ma trận Truy vết (Traceability Matrix)

> **Policy:** Không viết code nếu không biết code đó phục vụ Rule nào.
> Cột **Hiện trạng** được đối chiếu với code ngày 2026-09-30.

| Requirement ID | Loại | Mô tả yêu cầu | Thành phần Code (đích) | Hiện trạng | Compliance Target | ADR |
|---|---|---|---|---|---|---|
| BR-LEGAL-01 | BR | CCCD/Passport mã hóa AES-256-GCM trước khi lưu | `EncryptionService.encrypt()` *(MỚI)* | ❌ `DatPhongServiceImpl` lưu byte thô, `dat_phong.id_number_raw` lưu plaintext | NĐ 356 Điều 4 | ADR-002 |
| BR-LEGAL-05 | BR | Audit log `[UserID, Role, Action, Target, Timestamp, IP]`, lưu ≥ 5 năm | `AuditLogService.ghiNhan()` *(MỚI)* + bảng `nhat_ky_kiem_toan` *(MỚI)* | ❌ Schema chưa có bảng audit | NĐ 356, Luật BVDLCN | ADR-004 |
| BR-LEGAL-06 | BR | Kiểm quyền ở tầng API, CCCD hiển thị dạng `****1234` | `SecurityConfig`, `@PreAuthorize`, `EncryptionService.mask()` *(MỚI)* | 🟡 Có `@PreAuthorize`, còn lỗ hổng IDOR ở M1, M2 | NĐ 356 | ADR-001 |
| BR-LEGAL-07 | BR | HTTPS/TLS 1.3, không fallback HTTP | Reverse proxy khi deploy + `server.ssl` | ❌ Chạy HTTP cổng 8080 | NĐ 356 | — |
| BR-TECH-01 | BR | Rate limit 100 req/phút/IP cho search, login. 10 req/phút/user cho booking | `RateLimitFilter` *(MỚI)* | ❌ Chưa có | — | — |
| BR-TECH-08 | BR | Log mỗi request `[timestamp, method, path, user_id, status, response_time_ms]` | `RequestLoggingFilter` *(MỚI)* | ❌ Chưa có | — | — |
| BR-BIZ-03 | BR | Access token 15 phút, refresh 7 ngày trong HttpOnly cookie | `application.yml` → `app.jwt.*`, `JwtTokenProvider` | ❌ Access token 24 giờ, refresh lưu `localStorage` | — | — |
| ADR-001 §R3 | ADR | Lỗi nghiệp vụ trả đúng HTTP status kèm thông báo | `CommonException(HttpStatus, String)` *(MỚI)* | ❌ Constructor `(HttpStatus, Object)` nuốt mất thông báo | — | ADR-001 |
| ADR-001 §R4 | ADR | Chuẩn response thống nhất | `BaseResponse<T>` | 🟡 Lẫn lộn giữa các module | — | ADR-003 |
| Coding Convention §11-T6 | Policy | Có test tự động, tên test mang mã `TC-UCxx-yy` | `src/test/java/...` | ❌ Chưa có file test nào | — | — |

---

## 3. Architecture Decision Records (ADR)

### ADR-001 — Kiến trúc MVC phân tách *(đã có)*

Xem [03_Design/ADR-001_MVC_Architecture.md](../../03_Design/ADR-001_MVC_Architecture.md). Tài liệu này hiện thực hóa các rủi ro R1, R3, R4 của ADR-001.

### ADR-002 — Chiến lược mã hóa trường nhạy cảm *(đề xuất trong tài liệu này)*

| Field | Value |
|-------|-------|
| **Status** | `Proposed` |
| **Deciders** | `[Tech Lead]`, `[DPO nhóm]` |
| **Date** | `2026-09-30` |

#### Bối cảnh
`BR-LEGAL-01` bắt buộc mã hóa AES-256-GCM. Schema đã chuẩn bị cột `VARBINARY(512)` cho `ho_so_khach.id_number_encrypted` và `khai_bao_luu_tru.id_number_encrypted`, cùng cột `id_number_hash CHAR(64)` để tra cứu. Riêng `dat_phong.id_number_raw VARCHAR(50)` đang lưu plaintext.

#### Các phương án

| Phương án | Mô tả | Ưu điểm | Nhược điểm |
|---|---|---|---|
| A | Mã hóa ở tầng ứng dụng bằng `javax.crypto` (JDK), khóa lấy từ biến môi trường | Không thêm thư viện; khớp schema `VARBINARY` sẵn có | Phải tự quản lý IV và định dạng lưu |
| B | Mã hóa ở MySQL bằng `AES_ENCRYPT()` | Viết SQL ngắn | MySQL mặc định chế độ ECB, không phải GCM; khóa lộ trong câu SQL và log |
| C | JPA `AttributeConverter` tự động | Trong suốt với Service | Khó kiểm soát khi nào giải mã, dễ lộ qua Mapper |

#### Quyết định
Chọn **Phương án A**. Định dạng lưu: `IV (12 byte) || ciphertext || tag (16 byte)`. Khóa 32 byte, base64, đặt trong biến môi trường `APP_ENCRYPTION_KEY`. Hash tra cứu dùng HMAC-SHA256 với khóa riêng `APP_HASH_KEY`, tránh dò ngược từ bảng số CCCD.

#### Hệ quả
**Tích cực:** Tuân thủ `BR-LEGAL-01`; không đổi kiểu cột đã có.
**Tiêu cực:** Mất khóa là mất dữ liệu. Giảm thiểu bằng cách lưu khóa trong trình quản lý bí mật của nhóm, không commit lên git.
**Compliance Impact:** Đạt NĐ 356 Điều 4. Cột `dat_phong.id_number_raw` phải được migrate sang cột mã hóa mới (xem §11 Chặng 3).

### ADR-004 — Cơ chế Audit Log *(đề xuất trong tài liệu này)*

| Field | Value |
|-------|-------|
| **Status** | `Proposed` |
| **Date** | `2026-09-30` |

#### Bối cảnh
`BR-LEGAL-05` yêu cầu ghi log mọi thao tác C/R/U/D trên dữ liệu nhạy cảm và giữ ≥ 5 năm. Schema chưa có bảng phù hợp. Bảng `nhat_ky_thong_bao` chỉ dành cho Email/SMS.

#### Các phương án

| Phương án | Mô tả | Ưu điểm | Nhược điểm |
|---|---|---|---|
| A | Gọi tường minh `auditLogService.ghiNhan(...)` trong Service | Dễ đọc, dễ truy vết theo mã BR | Dễ quên gọi |
| B | Spring AOP + annotation `@AuditLog` | Không lặp code | Cần thêm `spring-boot-starter-aop`; khó hiểu với thành viên mới |

#### Quyết định
Chọn **Phương án A**, vì khớp nguyên tắc "đọc code thấy luôn quy tắc" của Coding Convention §3. Bảng mới `nhat_ky_kiem_toan` append-only, có trigger chặn UPDATE và DELETE giống `giao_dich_so_khach`.

---

## 4. Non-Functional Requirements & SLA

### 4.1. Performance & Availability

| Category | Requirement | Target SLA | Measurement Method | Compliance Basis |
|---|---|---|---|---|
| Latency | Filter bảo mật + log cộng thêm | `< 10ms` mỗi request | Log `response_time_ms` của `RequestLoggingFilter` | BR-TECH-08 |
| Latency | Mã hóa hoặc giải mã một số CCCD | `< 5ms` | Unit test đo thời gian | BR-LEGAL-01 |
| Throughput | Rate limit endpoint công khai | `100 req/phút/IP` | Test gửi 101 request | BR-TECH-01 |
| Throughput | Rate limit API đặt chỗ | `10 req/phút/user` | Test gửi 11 request | BR-TECH-01 |

### 4.2. Data Integrity & Retention

| Category | Requirement | Target | Verification Method | Compliance Basis |
|---|---|---|---|---|
| Retention | Audit log | ≥ 5 năm | Không có job xóa bảng `nhat_ky_kiem_toan` | BR-LEGAL-05 |
| Immutability | Audit log append-only | 100% | Trigger chặn UPDATE/DELETE, test SQL §14 | BR-LEGAL-05 |
| Retention | Log truy cập | 2 năm | Cấu hình rotate log | BR-LEGAL-08 |

### 4.3. Security

| Category | Requirement | Target | Verification Method | Compliance Basis |
|---|---|---|---|---|
| Encryption at rest | CCCD, Passport | AES-256-GCM | Truy vấn SQL §14.1 không thấy chuỗi số gốc | BR-LEGAL-01 |
| Encryption in transit | Mọi endpoint | TLS 1.3 | `openssl s_client -tls1_3` khi deploy | BR-LEGAL-07 |
| Password hashing | BCrypt | cost ≥ 12 | Unit test đọc prefix `$2a$12$` | BR-BIZ-01 |
| Token | Access token | 15 phút | Unit test đọc claim `exp` | BR-BIZ-03 |
| Secret | JWT secret, khóa AES | Không có giá trị mặc định trong `application.yml` | Review file cấu hình | Coding Convention §7 |

> ⚠️ **Phát hiện:** `application.yml` đang có giá trị mặc định cho `JWT_SECRET` và `DB_PASSWORD`. Nếu biến môi trường không được đặt, hệ thống vẫn chạy với secret công khai trên git. Cần bỏ giá trị mặc định (xem §11 Chặng 1).

### 4.4. Scalability & Capacity Planning

Đồ án chạy **một instance** backend. Vì vậy `TokenBlacklistService` và `RateLimitFilter` lưu trong bộ nhớ là chấp nhận được. Khi chạy nhiều instance, cả hai phải chuyển sang kho dùng chung như Redis. Việc này cần ADR riêng.

---

## 5. Static Modeling (Mô hình Tĩnh)

### 5.1. Class Diagram (PlantUML)

```plantuml
@startuml CORE_ClassDiagram
skinparam classAttributeIconSize 0
skinparam backgroundColor #FAFAFA
skinparam ClassBorderColor #2E75B6
skinparam ClassHeaderBackgroundColor #D5E8F0

class CommonException <<RuntimeException>> {
  - httpStatus: HttpStatus
  - data: Object
  + CommonException(message: String)            ' hiện có → 400
  + CommonException(message: String, cause)     ' hiện có → 500
  + CommonException(status: HttpStatus, message: String)  ' MỚI
}

class GlobalExceptionHandler <<@RestControllerAdvice>> {
  + handleValidation(ex: MethodArgumentNotValidException)   ' hiện có → 400
  + handleIllegalArgument(ex)                                ' hiện có → 400
  + handleAuth(ex)                                           ' hiện có → 401
  + handleIllegalState(ex)                                   ' hiện có → 500
  + handleCommon(ex: CommonException)                        ' hiện có → theo httpStatus
  + handleOther(ex: Exception)                               ' hiện có → 500
  + handleDataIntegrity(ex: DataIntegrityViolationException)  ' MỚI → 409
}

interface EncryptionService <<MỚI>> {
  + encrypt(plain: String): byte[]
  + decrypt(cipher: byte[]): String
  + hashForLookup(plain: String): String
  + mask(plain: String): String
}
class AesGcmEncryptionService <<MỚI>> implements EncryptionService

interface AuditLogService <<MỚI>> {
  + ghiNhan(action: String, targetTable: String, targetId: String): void
}
class AuditLogServiceImpl <<MỚI>> implements AuditLogService
class NhatKyKiemToan <<Entity MỚI>> {
  + id: String
  + nguoiDungId: String
  + role: String
  + action: String
  + targetTable: String
  + targetId: String
  + ipAddress: String
  + createdAt: LocalDateTime
}

class RateLimitFilter <<MỚI, OncePerRequestFilter>>
class RequestLoggingFilter <<MỚI, OncePerRequestFilter>>
class JwtAuthenticationFilter <<hiện có>>
class SecurityConfig <<hiện có>>

AuditLogServiceImpl --> NhatKyKiemToan : lưu
SecurityConfig --> JwtAuthenticationFilter
SecurityConfig --> RateLimitFilter
SecurityConfig --> RequestLoggingFilter
GlobalExceptionHandler ..> CommonException : xử lý
@enduml
```

### 5.2. Data Structure (MySQL DDL — bảng MỚI đề xuất)

> Schema gốc nằm ở `05_Development/database/hotel_management.sql`. Theo Coding Convention §8, câu lệnh dưới đây phải được thêm vào file SQL và Entity trong **cùng một Pull Request**.

```sql
-- [BR-LEGAL-05] Nhật ký kiểm toán thao tác dữ liệu nhạy cảm, lưu >= 5 năm, append-only
CREATE TABLE nhat_ky_kiem_toan (
    id             CHAR(36)     NOT NULL DEFAULT (UUID()),
    nguoi_dung_id  CHAR(36)         NULL,          -- NULL khi hệ thống tự thực hiện
    role           VARCHAR(30)      NULL,
    action         VARCHAR(40)  NOT NULL,          -- READ_ID_NUMBER, UPDATE_PROFILE, ANONYMIZE...
    target_table   VARCHAR(60)  NOT NULL,
    target_id      CHAR(36)         NULL,
    ip_address     VARCHAR(45)      NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_nhat_ky_kiem_toan PRIMARY KEY (id)
    -- Không đặt FK tới nguoi_dung: log phải sống sót kể cả khi tài khoản bị ẩn danh
) ENGINE = InnoDB;

CREATE INDEX ix_nkkt_target ON nhat_ky_kiem_toan (target_table, target_id);
CREATE INDEX ix_nkkt_user   ON nhat_ky_kiem_toan (nguoi_dung_id, created_at);

DELIMITER $$
CREATE TRIGGER trg_nkkt_no_update BEFORE UPDATE ON nhat_ky_kiem_toan
FOR EACH ROW BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Audit log la append-only.';
END$$
CREATE TRIGGER trg_nkkt_no_delete BEFORE DELETE ON nhat_ky_kiem_toan
FOR EACH ROW BEGIN
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Audit log la append-only.';
END$$
DELIMITER ;
```

---

## 6. Dynamic Modeling (Mô hình Động)

### 6.1. Sequence Diagram — Happy Path: một request có dữ liệu nhạy cảm

```plantuml
@startuml CORE_Sequence_HappyPath
actor "Lễ tân" as Client
participant "RateLimitFilter" as RL
participant "RequestLoggingFilter" as LOG
participant "JwtAuthenticationFilter" as JWT
participant "Controller" as C
participant "ServiceImpl" as S
participant "EncryptionService" as ENC
participant "AuditLogService" as AUD
database "MySQL" as DB

Client -> RL : POST /api/... (Bearer token)
RL -> LOG : trong hạn mức
LOG -> JWT : ghi thời điểm bắt đầu
JWT -> C : nạp Authentication vào SecurityContext
C -> S : gọi method (DTO đã @Valid)
S -> ENC : encrypt(soCccd)
ENC --> S : byte[] (IV||cipher||tag)
S -> DB : INSERT ... id_number_encrypted
S -> AUD : ghiNhan("CREATE_ID_NUMBER", "khai_bao_luu_tru", id)
AUD -> DB : INSERT nhat_ky_kiem_toan
S --> C : Response DTO (CCCD đã mask)
C --> LOG : 200
LOG -> LOG : log [ts, method, path, userId, 200, ms]
LOG --> Client : 200 OK
@enduml
```

### 6.2. Sequence Diagram — Error Path: lỗi nghiệp vụ

```plantuml
@startuml CORE_Sequence_ErrorPath
participant "ServiceImpl" as S
participant "GlobalExceptionHandler" as G
actor Client
S -> G : throw new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng")
G -> G : status = ex.getHttpStatus() ; msg = ex.getMessage()
G --> Client : 409 { "code": 409, "msg": "Email đã được sử dụng" }
@enduml
```

### 6.3. State Machine

Module CORE không có entity mang trạng thái. Trạng thái của từng nghiệp vụ nằm trong tài liệu M1–M5.

> **⚠️ Invariant bất biến:**
> - Bảng `nhat_ky_kiem_toan` và `giao_dich_so_khach` không bao giờ bị UPDATE hay DELETE.
> - Giá trị CCCD gốc không bao giờ xuất hiện trong log, response lỗi, hoặc cột kiểu `VARCHAR`.

---

## 7. Domain Event Catalog

> Hệ thống **không dùng message broker**. "Sự kiện" trong dự án được hiện thực đồng bộ bằng hai cơ chế có sẵn: bảng hàng đợi `nhat_ky_thong_bao` (Email/SMS) và SSE qua `KotRealtimeService` (bếp). Bảng dưới liệt kê sự kiện hạ tầng.

### 7.1. Events Published

| Event Name | Trigger | Publisher | Subscriber(s) | Payload | Async? |
|---|---|---|---|---|---|
| `SensitiveDataAccessed` | Service đọc hoặc ghi CCCD | Mọi ServiceImpl | `AuditLogService` | `{action, targetTable, targetId}` | No — ghi trong cùng transaction |
| `RateLimitExceeded` | Vượt hạn mức | `RateLimitFilter` | Log ứng dụng | `{ip, path, windowCount}` | No |

### 7.2. Events Consumed

Không có.

---

## 8. Interface Specification (Đặc tả Giao diện)

> **Policy:** Mỗi interface có `@version`. Breaking change phải tạo ADR mới.
> Code dưới đây là **hợp đồng đích**. Dòng ghi `MỚI` là chưa tồn tại trong code.

### 8.1. `CommonException` — bổ sung constructor

```java
// exception/customize/CommonException.java
// @version 1.1  @breaking-change: không — chỉ thêm constructor
/**
 * @trace ADR-001 R3
 */
public CommonException(HttpStatus httpStatus, String message) {   // MỚI
    super(message);
    this.httpStatus = httpStatus;
}
```

> ⚠️ **Lưu ý khi sửa:** Lớp đang có `@AllArgsConstructor` sinh ra constructor `(HttpStatus, Object)`. Java sẽ chọn constructor `(HttpStatus, String)` mới vì kiểu cụ thể hơn, nên lời gọi hiện có ở `AuthServiceImpl.register()` sẽ tự động đúng. Cần test `TC-CORE-01` để chứng minh.

### 8.2. `EncryptionService` — MỚI

```java
// service/EncryptionService.java
// @version 1.0
/**
 * Mã hóa và che dữ liệu định danh. Service nghiệp vụ KHÔNG tự dùng javax.crypto.
 * @trace BR-LEGAL-01, BR-LEGAL-06 | ADR-002
 */
public interface EncryptionService {
    /** @return IV(12) || ciphertext || tag(16). Không bao giờ trả null khi input khác null. */
    byte[] encrypt(String plain);

    /** @throws CommonException 500 khi tag GCM không hợp lệ (dữ liệu bị sửa hoặc sai khóa) */
    String decrypt(byte[] cipher);

    /** HMAC-SHA256 hex 64 ký tự, dùng cho cột id_number_hash. */
    String hashForLookup(String plain);

    /** "079203001234" -> "********1234". Chuỗi ≤ 4 ký tự -> "****". */
    String mask(String plain);
}
```

> Hàm `mask()` chuyển nguyên logic `maskIdNumber()` đang nằm private trong `DatPhongServiceImpl` ra dùng chung.

### 8.3. `AuditLogService` — MỚI

```java
// service/AuditLogService.java
// @version 1.0
/**
 * @trace BR-LEGAL-05 | ADR-004
 */
public interface AuditLogService {
    /**
     * Ghi một dòng audit. Người thực hiện, vai trò và IP lấy từ SecurityContext và request hiện tại,
     * KHÔNG nhận từ tham số để tránh giả mạo.
     */
    void ghiNhan(String action, String targetTable, String targetId);
}
```

### 8.4. Repository Interface — MỚI

```java
// repository/NhatKyKiemToanRepository.java
// @version 1.0 — append-only: KHÔNG gọi delete*() hay save() trên bản ghi đã tồn tại
public interface NhatKyKiemToanRepository extends JpaRepository<NhatKyKiemToan, String> {
    List<NhatKyKiemToan> findByTargetTableAndTargetIdOrderByCreatedAtAsc(String targetTable, String targetId);
}
```

---

## 9. API Specification

Module CORE không mở endpoint nghiệp vụ. Nó quy định **hình dạng chung** của mọi response.

### 9.1. Response thành công

```json
{ "code": 200, "msg": "Thành công", "data": { } }
```

### 9.2. Response lỗi validation

**Hiện trạng** trong `GlobalExceptionHandler.handleValidation()` dùng một dạng JSON **khác** `BaseResponse`:

```json
{ "timestamp": "2026-09-30T10:00:00", "status": 400, "message": "Dữ liệu không hợp lệ",
  "errors": { "email": "Email không đúng định dạng" } }
```

**Đích** theo ADR-003 (đề xuất): cùng vỏ `BaseResponse` để frontend chỉ cần một cách đọc lỗi.

```json
{ "code": 400, "msg": "Dữ liệu không hợp lệ", "data": { "email": "Email không đúng định dạng" } }
```

> ⚠️ Trước khi đổi, phải cập nhật `getFieldErrors()` trong `frontend/src/services/http.ts` cùng Pull Request, vì hàm này đang đọc dạng hiện trạng.

### 9.3. Response lỗi nghiệp vụ (sau khi sửa `CommonException`)

```json
{ "code": 409, "msg": "Email đã được sử dụng", "data": null }
```

### 9.4. Response vượt hạn mức (MỚI)

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 42
```
```json
{ "code": 429, "msg": "Bạn thao tác quá nhanh, vui lòng thử lại sau 42 giây" }
```

---

## 10. Bảng mã lỗi (Error Codes)

> Dự án hiện dùng HTTP status làm mã lỗi trong trường `code` của `BaseResponse`. Tiền tố module chỉ dùng trong tài liệu để tra cứu.

| Code | HTTP Status | Message (VI) | Trigger Condition |
|---|---|---|---|
| `CORE-400` | 400 | Dữ liệu không hợp lệ | `MethodArgumentNotValidException` |
| `CORE-401` | 401 | Phiên đăng nhập hết hạn hoặc không hợp lệ | Token sai chữ ký, hết hạn, nằm trong blacklist |
| `CORE-403` | 403 | Bạn không có quyền thực hiện thao tác này | `@PreAuthorize` từ chối |
| `CORE-409` | 409 | Dữ liệu bị trùng hoặc vừa bị người khác thay đổi | `DataIntegrityViolationException` *(MỚI, hiện rơi vào 500)* |
| `CORE-429` | 429 | Bạn thao tác quá nhanh | `RateLimitFilter` |
| `CORE-500` | 500 | Hệ thống đang bận, vui lòng thử lại | Exception không lường trước. Chỉ trả thông báo chung |

> ⚠️ **Phát hiện:** `handleOther()` hiện trả `"Lỗi hệ thống: " + ex.getMessage()` và `handleIllegalState()` trả nguyên `ex.getMessage()`. Thông điệp của exception JDBC có thể chứa tên bảng và câu SQL, vi phạm Coding Convention §5.2. Đích: log chi tiết ở server, trả thông báo chung cho client (test `TC-CORE-13`).
>
> ⚠️ **Phát hiện:** `AuthServiceImpl.register()` gọi `new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng")`. Do lớp chỉ có constructor `(HttpStatus, Object)`, chuỗi thông báo rơi vào trường `data`, còn `msg` trả về `null`.

---

## 11. Quy trình Triển khai (Step-by-Step)

### 11.1. Prerequisites

- [ ] ADR-002 và ADR-004 chuyển sang `Accepted`
- [ ] DPO nhóm đã đọc §3 và §5.2
- [ ] Đã tạo khóa `APP_ENCRYPTION_KEY` và `APP_HASH_KEY` 32 byte, lưu ngoài git
- [ ] Đã hoàn thành "Chặng 0" trong tài liệu TDD đi kèm (thêm khung test)

### 11.2. Pre-Migration Checklist

- [ ] Backup DB: `mysqldump -u root -p hotel_management > backup_20260930.sql`
- [ ] Chạy thử migration trên DB local của ít nhất 2 thành viên
- [ ] Script rollback §12 đã chạy thử

### 11.3. Implementation Steps

> Mỗi chặng là một Pull Request riêng. Tiêu đề commit theo Coding Convention §9, ví dụ `fix(ADR-001): trả đúng HTTP status cho CommonException`.

#### Chặng 1 — Sửa `CommonException` và bỏ secret mặc định

1. Viết test `TC-CORE-01`, `TC-CORE-02` trước, chạy thấy đỏ.
2. Thêm constructor `(HttpStatus, String)`.
3. Thêm `@ExceptionHandler(DataIntegrityViolationException.class)` trả 409.
4. Trong `application.yml`, đổi `${JWT_SECRET:...}` thành `${JWT_SECRET}` và `${DB_PASSWORD:123456}` thành `${DB_PASSWORD}`. Cập nhật `.env.example`.
5. Đổi `app.jwt.expiration-ms` thành `900000` (15 phút) theo `BR-BIZ-03`.

> ⚠️ **Chú ý:** Bước 5 làm người dùng bị đăng xuất sau 15 phút. Frontend phải có luồng refresh token trước khi merge (xem tài liệu M1).

#### Chặng 2 — `EncryptionService`

```java
// Hàm encrypt — chỉ dùng API chuẩn của JDK
Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
byte[] iv = new byte[12];
secureRandom.nextBytes(iv);
cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(128, iv));
byte[] cipherText = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
// kết quả = iv || cipherText   (cipherText của GCM đã chứa tag 16 byte ở cuối)
```

#### Chặng 3 — Migrate `dat_phong.id_number_raw`

```sql
-- [BR-LEGAL-01] Thay cột plaintext bằng cột mã hóa
ALTER TABLE dat_phong
    ADD COLUMN id_number_encrypted VARBINARY(512) NULL AFTER id_number_raw,
    ADD COLUMN id_number_hash      CHAR(64)       NULL AFTER id_number_encrypted;
-- Chạy job Java một lần để mã hóa dữ liệu cũ (không làm bằng SQL vì khóa không được lộ vào SQL)
-- Sau khi xác minh §14.1:
ALTER TABLE dat_phong DROP COLUMN id_number_raw;
```

#### Chặng 4 — `AuditLogService` và bảng `nhat_ky_kiem_toan`

Thêm DDL §5.2 vào file SQL, tạo Entity `NhatKyKiemToan`, Repository và Service.

#### Chặng 5 — `RateLimitFilter` và `RequestLoggingFilter`

Đăng ký trong `SecurityConfig` bằng `http.addFilterBefore(...)`. Thứ tự: `RateLimitFilter` → `RequestLoggingFilter` → `JwtAuthenticationFilter`.

#### Chặng 6 — Verification sau deploy

```bash
curl -i http://localhost:8080/api/weather/current
# Kỳ vọng: 200, log backend có dòng [timestamp, GET, /api/weather/current, anonymous, 200, ...ms]
```

### 11.4. Deployment Checklist

- [ ] Toàn bộ test `mvnw test` xanh
- [ ] Log không chứa chuỗi CCCD hay mật khẩu (§14.2)
- [ ] Bảng `nhat_ky_kiem_toan` có dòng mới sau thao tác check-in thử

---

## 12. Rollback & Incident Runbook

### 12.1. Điều kiện kích hoạt Rollback

| Điều kiện | Ngưỡng | Người quyết định |
|---|---|---|
| Không giải mã được CCCD cũ | Bất kỳ bản ghi nào | Tech Lead + DPO |
| Rate limit chặn nhầm người dùng thật | > 3 phản ánh trong 1 giờ demo | Tech Lead |
| Mọi request lỗi 500 sau khi thêm filter | > 5% | Người deploy |

### 12.2. Rollback Procedure

```bash
# Bước 1: Revert code của chặng lỗi
git revert <commit-hash-cua-chang>

# Bước 2: Khôi phục DB nếu chặng có migration
mysql -u root -p hotel_management < backup_20260930.sql

# Bước 3: Chạy lại backend và smoke test
cd 05_Development/backend && ./mvnw spring-boot:run
curl -i http://localhost:8080/api/weather/current
```

> ⚠️ Không được xóa cột `id_number_raw` ở Chặng 3 cho đến khi rollback không còn cần thiết. Nếu đã xóa, chỉ khôi phục được từ backup.

### 12.3. Notification Protocol

| Thời điểm | Người nhận | Kênh | Nội dung |
|---|---|---|---|
| Ngay khi phát hiện | Cả nhóm | Nhóm chat dự án | "🚨 [CORE] sự cố: [mô tả]" |
| Trong 72 giờ | Cơ quan có thẩm quyền | Văn bản | Bắt buộc nếu lộ dữ liệu cá nhân thật (`BR-LEGAL-09`). Với đồ án dùng dữ liệu giả, chỉ ghi biên bản |

### 12.4. Post-Incident Review

Hoàn thành trong 48 giờ, lưu vào `07_Reports/`, gồm: Timeline, Root Cause (5 Whys), Impact, Remediation, Prevention.

---

## 13. Kịch bản Kiểm thử Chi tiết

> Đặc tả chi tiết từng test case, Red Gate và tracker nằm trong [EIS-G2-CORE-TDD-000](EIS-G2-CORE-TDD-000_TestSpec_Test-Harness.md).
> **Test Data Classification:** `SYNTHETIC`. Số CCCD mẫu dùng dải `000000000001`–`000000000999`.

| TC ID | Mô tả ngắn | Loại | Oracle |
|---|---|---|---|
| TC-CORE-01 | `CommonException(CONFLICT, msg)` giữ nguyên thông báo | Unit | ADR-001 R3 |
| TC-CORE-02 | `GlobalExceptionHandler` trả đúng HTTP status từ exception | Unit | ADR-001 R3 |
| TC-CORE-03 | `DataIntegrityViolationException` → 409 | Unit | §10 |
| TC-CORE-04 | AES-GCM mã hóa rồi giải mã ra đúng chuỗi gốc | Unit | BR-LEGAL-01 |
| TC-CORE-05 | Hai lần mã hóa cùng chuỗi cho ra kết quả khác nhau (IV ngẫu nhiên) | Unit | BR-LEGAL-01, ADR-002 |
| TC-CORE-06 | Sửa 1 byte ciphertext thì giải mã thất bại | Unit | ADR-002 |
| TC-CORE-07 | `mask()` che đúng, giữ 4 số cuối | Unit | BR-LEGAL-06 |
| TC-CORE-08 | Audit log lấy user và IP từ context, không từ tham số | Unit | BR-LEGAL-05 |
| TC-CORE-09 | Request thứ 101 trong 1 phút từ cùng IP bị 429 | Unit filter | BR-TECH-01 |
| TC-CORE-10 | Access token hết hạn sau 15 phút | Unit | BR-BIZ-03 |
| TC-CORE-11 | BCrypt cost ≥ 12 | Unit | BR-BIZ-01 |
| TC-CORE-12 | Log request không chứa body có CCCD hay mật khẩu | Unit filter | BR-LEGAL-05 |
| TC-CORE-13 | Lỗi 500 không trả nội dung exception ra client | Unit | Coding Convention §5.2 |
| TC-CORE-INT-01 | UPDATE bảng audit bị trigger chặn | Integration MySQL | BR-LEGAL-05 |

---

## 14. Phương pháp Xác minh

### 14.1. Database Inspection

```sql
-- CCCD không còn plaintext: cột mã hóa phải bắt đầu bằng byte nhị phân, không đọc được
SELECT id, HEX(LEFT(id_number_encrypted, 12)) AS iv_hex, LENGTH(id_number_encrypted) AS len
FROM khai_bao_luu_tru ORDER BY declared_at DESC LIMIT 5;
-- Kỳ vọng: len = 12 + độ dài CCCD + 16

-- Không còn cột plaintext sau Chặng 3
SELECT COUNT(*) FROM information_schema.COLUMNS
WHERE TABLE_SCHEMA = 'hotel_management' AND TABLE_NAME = 'dat_phong' AND COLUMN_NAME = 'id_number_raw';
-- Kỳ vọng: 0

-- Audit log append-only
UPDATE nhat_ky_kiem_toan SET action = 'X' LIMIT 1;
-- Kỳ vọng: ERROR 1644 (45000): Audit log la append-only.
```

### 14.2. Log Verification

```powershell
# Không có CCCD mẫu hay chuỗi "password" trong log backend
Select-String -Path 05_Development\backend\run.log -Pattern "0000000000|password"
# Kỳ vọng: không có kết quả
```

### 14.3. Tool-based Verification

```bash
# Đọc claim exp của access token (không cần secret)
echo "<ACCESS_TOKEN>" | cut -d'.' -f2 | base64 -d
# Kỳ vọng: exp - iat = 900
```

---

## 15. Mẫu thử thực tế (API Verification Samples)

### 15.1. Lỗi nghiệp vụ trả đúng status (sau Chặng 1)

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"admin@phucnguyen.vn","password":"Abcdef12","fullName":"Test"}'
```

**Expected (409):**
```json
{ "code": 409, "msg": "Email đã được sử dụng" }
```

### 15.2. Rate limit (sau Chặng 5)

```bash
for i in $(seq 1 101); do
  curl -s -o /dev/null -w "%{http_code}\n" -X POST http://localhost:8080/api/auth/login \
    -H "Content-Type: application/json" -d '{"email":"x@x.vn","password":"sai"}'
done | sort | uniq -c
# Kỳ vọng: 100 dòng 4xx do sai mật khẩu, 1 dòng 429
```

---

## 16. Bảng tổng hợp phân quyền (Authorization Matrix)

> Vai trò thật trong bảng `vai_tro`: `GUEST`, `RECEPTIONIST`, `FNB_STAFF`, `TOUR_GUIDE`, `MANAGER`, `ADMIN`. "Anonymous" là người chưa đăng nhập.

| Nhóm endpoint | Anonymous | GUEST | RECEPTIONIST | FNB_STAFF | TOUR_GUIDE | MANAGER | ADMIN |
|---|---|---|---|---|---|---|---|
| `/api/auth/**` | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `/api/weather/**`, Swagger | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| `GET` catalog phòng, tour, món | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ | ✅ |
| Endpoint còn lại | ❌ 401 | Theo `@PreAuthorize` của từng module | | | | | |
| Đọc bảng `nhat_ky_kiem_toan` | ❌ | ❌ | ❌ | ❌ | ❌ | ❌ | ✅ *(MỚI, chỉ đọc)* |

**Nguyên tắc:** Endpoint mới mặc định yêu cầu đăng nhập. Chỉ thêm vào danh sách public khi có lý do ghi trong comment (Coding Convention §7).

---

## 17. AI Prompt Constraints (CASE 2.0)

### 17.1. Constraint Summary Table

| # | Constraint | Source | Last Verified |
|---|---|---|---|
| C1 | Báo lỗi nghiệp vụ bằng `throw new CommonException(HttpStatus.X, "thông báo tiếng Việt")` | ADR-001 R3 | 2026-09-30 |
| C2 | KHÔNG dùng `javax.crypto` trực tiếp trong Service nghiệp vụ, phải gọi `EncryptionService` | BR-LEGAL-01, ADR-002 | 2026-09-30 |
| C3 | Mọi thao tác đọc hoặc ghi CCCD phải gọi `auditLogService.ghiNhan(...)` trong cùng transaction | BR-LEGAL-05, ADR-004 | 2026-09-30 |
| C4 | Danh tính lấy từ `Authentication` / `SecurityContextHolder`, không từ body | ADR-001 C4 | 2026-09-30 |
| C5 | Không log CCCD, mật khẩu, token. Không đưa chúng vào message của exception | BR-LEGAL-05 | 2026-09-30 |

### 17.2. Constraint Injection Block

```
[CONSTRAINT BLOCK — Module: CORE]
Theo EIS-G2-CORE-IMP-000 và ADR-001, ADR-002, ADR-004:

1. Lỗi nghiệp vụ: throw new CommonException(HttpStatus.<STATUS>, "<thông báo tiếng Việt>").
   KHÔNG dùng new CommonException(HttpStatus, Object) để truyền thông báo.
2. Mã hóa CCCD/Passport qua EncryptionService.encrypt(); tra cứu qua hashForLookup(); hiển thị qua mask().
3. Mỗi lần đọc/ghi dữ liệu định danh: auditLogService.ghiNhan(action, targetTable, targetId).
4. Người thực hiện lấy từ SecurityContextHolder. KHÔNG nhận userId trong request body.
5. Không log hay trả về giá trị CCCD gốc, password, token.
6. Gắn mã truy vết: "@trace <UC> | <BR> | <TC>" ở Javadoc, "// [BR-xxx] lý do" ở dòng code.

[CONTEXT BLOCK]
- Bounded Context: Platform / Shared Kernel
- Data Classification: Sensitive-PII
- Compliance: NĐ 356/2025, Luật BVDLCN 91/2025
- Interfaces: §8 của EIS-G2-CORE-IMP-000
- Error codes: §10
- Auth matrix: §16

[TASK BLOCK]
Implement {thành phần} thỏa mãn constraints trên. Tests phải cover §13 và pass Red Gate trong EIS-G2-CORE-TDD-000.
```

### 17.3. Constraint Quality Checklist

- [x] Mỗi constraint traceable về ADR hoặc BR
- [x] Không có constraint generic
- [x] `Last Verified` = 2026-09-30
- [x] Có ≥ 3 constraint cụ thể
- [x] Tham chiếu §8 Interface
- [x] Tham chiếu §16 Auth Matrix

### 17.4. Anti-Pattern Detection

| AP-ID | Anti-Pattern | Dấu hiệu | Hành động |
|---|---|---|---|
| AP-AI-001 | Unconstrained Gen | Code không khớp C1–C5 | Reject, inject lại constraint |
| AP-AI-003 | Implicit Decision | Tự chọn thư viện mã hóa khác ADR-002 | Reject, viết ADR trước |
| AP-AI-005 | Hallucinated Contract | Import class không có trong §8 hay trong code | Reject, xác minh class tồn tại |

---

## PHỤ LỤC

### A. Glossary

| Thuật ngữ | Định nghĩa |
|---|---|
| AES-256-GCM | Thuật toán mã hóa đối xứng khóa 256 bit, chế độ GCM có kèm mã xác thực chống sửa dữ liệu |
| IV | Initialization Vector, chuỗi ngẫu nhiên 12 byte giúp cùng một CCCD mã hóa ra kết quả khác nhau |
| HMAC | Hàm băm có khóa, dùng để tra cứu mà không lộ giá trị gốc |
| Append-only | Chỉ cho thêm dòng, cấm sửa và xóa |
| IDOR | Lỗi cho phép xem hoặc sửa dữ liệu của người khác bằng cách đổi ID trong request |
| Red Gate | Bước bắt buộc: test phải FAIL trước khi viết code |

### B. Tài liệu tham chiếu

| Document | Path |
|---|---|
| Business Rules | [02_Requirements/Context/Business_Rules.md](../../02_Requirements/Context/Business_Rules.md) |
| RTM | [02_Requirements/Requirements_Traceability_Matrix.md](../../02_Requirements/Requirements_Traceability_Matrix.md) |
| Schema | `05_Development/database/hotel_management.sql` |
| Nghị định BVDLCN | [00_Policy/Nghi_dinh_Bao_ve_du_lieu_ca_nhan.md](../../00_Policy/Nghi_dinh_Bao_ve_du_lieu_ca_nhan.md) |

---

*EDS v2.1 — Tích hợp CASE 2.0 AI Prompt Constraints (§17).*
