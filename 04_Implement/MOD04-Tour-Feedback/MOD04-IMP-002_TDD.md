# TEST DRIVEN DEVELOPMENT (TDD) — MODULE 4
# Tour Booking & Feedback System

| Field | Value |
|-------|-------|
| **Document ID** | `ISP392-MOD04-IMP-002` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Draft` |
| **Loai tai lieu** | `Test Driven Development — TDD` |
| **TDS Reference** | `MOD04-IMP-001_TDS.md` |
| **ADR Reference** | `03_Design/ADR/ADR-001_MVC-Architecture.md` |

> **Nguyen tac TDD cho Module nay:**
> Viet Test TRUOC khi viet code Implementation.
> Moi test phai FAIL truoc (Red) -> Viet code -> PASS (Green) -> Refactor.
> Test Data Classification: **SYNTHETIC** (tuyet doi khong dung Production data).

---

## MUC LUC

- [TC-UNIT — Unit Tests (ServiceImpl Layer)](#unit-tests)
- [TC-INT — Integration Tests (Controller + Service + DB)](#integration-tests)
- [TC-E2E — End-to-End Tests (API qua HTTP)](#e2e--security-tests)
- [TC-CONC — Concurrency Tests (Over-booking)](#concurrency-tests)
- [TC-SEC — Security Tests (Role Isolation)](#security-tests)

---

## UNIT TESTS

> Layer: `ServiceImpl`
> Test Data: `SYNTHETIC`
> Framework: JUnit 5 + Mockito

---

### TC-UNIT-001 — taoDatTour: Happy Path — Dat tour thanh cong

```gherkin
Feature: DatTourServiceImpl.taoDatTour()

  Background:
    Given test data classification: SYNTHETIC
    And tour "Cu Lao Cham" co available_slots = 10
    And customer "user1" da dang nhap va co token hop le

  Scenario: Dat tour thanh cong voi du lieu hop le
    Given request:
      tourId = "tour-001"
      participantCount = 2
      contactName = "Nguyen Van A"
      contactPhone = "0901234567"
      refundPolicyAccepted = true
    When DatTourServiceImpl.taoDatTour(request, "user1") duoc goi
    Then DatTour duoc luu voi status = "CONFIRMED"
    And tour.available_slots giam xuong con 8
    And DatTourResponse.bookingCode khong null
    And DatTourResponse.status = "CONFIRMED"
    And Email Service duoc goi 1 lan voi QR Code dinh kem
```

**Hàm được test:** `DatTourServiceImpl.taoDatTour()`
**Mock:** `TourRepository`, `DatTourRepository`, `NguoiDungRepository`, `EmailService`
**Invariant:** `available_slots` giam dung bang `participantCount`

```java
// File: DatTourServiceImplTest.java — TC-UNIT-001
@Test
@DisplayName("TC-UNIT-001: Dat tour happy path")
void taoDatTour_HappyPath_ShouldReturnConfirmedBooking() {
    // ARRANGE — SYNTHETIC DATA
    Tour tourMock = Tour.builder()
        .id("tour-001")
        .tenTour("Cu Lao Cham")
        .availableSlots(10)
        .giaPerPerson(new BigDecimal("700000"))
        .status(TourStatus.ACTIVE)
        .safetyWarning("Mac ao phao khi di thuyen")  // BR-LEGAL-16: khong null
        .refundPolicy("Hoan 100% neu huy truoc 48h") // BR-LEGAL-18
        .build();

    DatTourCreateRequest request = DatTourCreateRequest.builder()
        .tourId("tour-001")
        .participantCount(2)
        .contactName("Nguyen Van A")
        .contactPhone("0901234567")
        .refundPolicyAccepted(true)   // BR-LEGAL-18 satisfied
        .build();

    when(tourRepository.findById("tour-001")).thenReturn(Optional.of(tourMock));
    when(nguoiDungRepository.findByEmail("user1")).thenReturn(Optional.of(mockUser));
    when(datTourRepository.save(any())).thenAnswer(i -> i.getArgument(0));

    // ACT
    DatTourResponse result = datTourService.taoDatTour(request, "user1");

    // ASSERT
    assertNotNull(result);
    assertEquals("CONFIRMED", result.getStatus());
    assertNotNull(result.getBookingCode());
    verify(datTourRepository, times(1)).save(any(DatTour.class));
    verify(emailService, times(1)).guiEmailXacNhanTour(any());
}
```

---

### TC-UNIT-002 — taoDatTour: Loi khi chua chap thuan chinh sach hoan tien

```gherkin
Scenario: Dat tour that bai khi refundPolicyAccepted = false
  Given request co refundPolicyAccepted = false
  When DatTourServiceImpl.taoDatTour(request, "user1") duoc goi
  Then throw CommonException voi message chua "dong y chinh sach hoan tien"
  And khong co DatTour nao duoc luu vao DB
  And tour.available_slots khong thay doi
```

**Business Rule:** `BR-LEGAL-18`

```java
// TC-UNIT-002
@Test
@DisplayName("TC-UNIT-002: Dat tour that bai vi chua dong y chinh sach hoan tien")
void taoDatTour_RefundPolicyNotAccepted_ShouldThrowException() {
    // ARRANGE
    DatTourCreateRequest request = DatTourCreateRequest.builder()
        .tourId("tour-001")
        .participantCount(2)
        .refundPolicyAccepted(false)   // VI PHAM BR-LEGAL-18
        .build();

    // ACT + ASSERT
    CommonException ex = assertThrows(CommonException.class,
        () -> datTourService.taoDatTour(request, "user1"));

    assertTrue(ex.getMessage().contains("dong y chinh sach hoan tien"));
    verify(datTourRepository, never()).save(any());
    verify(tourRepository, never()).findById(any());  // khong can query DB
}
```

---

### TC-UNIT-003 — taoDatTour: Loi khi het slot

```gherkin
Scenario: Dat tour that bai khi het cho
  Given tour "tour-001" co available_slots = 1
  And request.participantCount = 3
  When DatTourServiceImpl.taoDatTour(request, "user1") duoc goi
  Then throw CommonException chua "chi con 1 cho trong"
  And DatTour khong duoc luu
  And available_slots khong thay doi (van la 1)
```

**Business Rule:** `BR-BIZ-31`

```java
// TC-UNIT-003
@Test
@DisplayName("TC-UNIT-003: Dat tour that bai vi het slot")
void taoDatTour_NotEnoughSlots_ShouldThrowException() {
    // ARRANGE
    Tour tourWithOneSlot = Tour.builder()
        .id("tour-001")
        .availableSlots(1)
        .status(TourStatus.ACTIVE)
        .safetyWarning("Khong boi gioi han")
        .build();

    DatTourCreateRequest request = DatTourCreateRequest.builder()
        .tourId("tour-001")
        .participantCount(3)  // Yeu cau 3, chi con 1
        .refundPolicyAccepted(true)
        .build();

    when(tourRepository.findById("tour-001")).thenReturn(Optional.of(tourWithOneSlot));

    // ACT + ASSERT
    CommonException ex = assertThrows(CommonException.class,
        () -> datTourService.taoDatTour(request, "user1"));

    assertTrue(ex.getMessage().contains("chi con 1 cho trong"));
    verify(datTourRepository, never()).save(any());
}
```

---

### TC-UNIT-004 — taoDatTour: Loi khi dat tour ngay qua khu

```gherkin
Scenario: Dat tour that bai khi ngay tour da qua
  Given tour co tour_date = yesterday
  When taoDatTour() duoc goi
  Then throw CommonException chua "khong the dat tour cho ngay da qua"
```

**Business Rule:** `BR-BIZ-32`

```java
// TC-UNIT-004
@Test
@DisplayName("TC-UNIT-004: Dat tour that bai vi ngay da qua")
void taoDatTour_PastDate_ShouldThrowException() {
    Tour pastTour = Tour.builder()
        .id("tour-past")
        .tourDate(LocalDate.now().minusDays(1))  // Ngay hom qua
        .availableSlots(10)
        .status(TourStatus.ACTIVE)
        .safetyWarning("X")
        .build();

    DatTourCreateRequest req = DatTourCreateRequest.builder()
        .tourId("tour-past")
        .participantCount(1)
        .refundPolicyAccepted(true)
        .build();

    when(tourRepository.findById("tour-past")).thenReturn(Optional.of(pastTour));

    CommonException ex = assertThrows(CommonException.class,
        () -> datTourService.taoDatTour(req, "user1"));

    assertTrue(ex.getMessage().contains("khong the dat tour cho ngay da qua"));
}
```

---

### TC-UNIT-005 — guiDanhGia: Happy Path — Gui review sau khi tour COMPLETED

```gherkin
Feature: DanhGiaServiceImpl.guiDanhGia()

  Scenario: Gui danh gia thanh cong sau khi tour hoan thanh
    Given DatTour co status = "COMPLETED"
    And chua co DanhGia nao cho dat_tour nay
    And hom nay cach ngay ket thuc tour 5 ngay (< 30 ngay)
    When guiDanhGia() duoc goi voi rating=5, noi_dung="Tuyet voi"
    Then DanhGia duoc luu voi status = "PENDING_MODERATION"
    And Admin nhan thong bao co review moi can kiem duyet
```

**Business Rules:** `BR-BIZ-35`, `BR-BIZ-36`, `BR-BIZ-37`

```java
// TC-UNIT-005
@Test
@DisplayName("TC-UNIT-005: Gui danh gia happy path")
void guiDanhGia_HappyPath_ShouldSaveWithPendingStatus() {
    // ARRANGE
    DatTour completedTour = DatTour.builder()
        .id("dat-tour-001")
        .status(TourBookingStatus.COMPLETED)
        .createdAt(LocalDateTime.now().minusDays(5))  // 5 ngay, < 30
        .build();

    DanhGiaCreateRequest request = DanhGiaCreateRequest.builder()
        .datTourId("dat-tour-001")
        .rating(5)
        .noiDung("Tour rat tuyet!")
        .reviewType("TOUR")
        .build();

    when(datTourRepository.findById("dat-tour-001"))
        .thenReturn(Optional.of(completedTour));
    when(danhGiaRepository.existsByDatTour_IdAndNguoiDung_Id(any(), any()))
        .thenReturn(false);  // Chua co review
    when(danhGiaRepository.save(any())).thenAnswer(i -> i.getArgument(0));

    // ACT
    DanhGiaResponse result = danhGiaService.guiDanhGia(request, "user1");

    // ASSERT
    assertEquals("PENDING_MODERATION", result.getStatus());  // BR-BIZ-37
    assertNotEquals("APPROVED", result.getStatus());
    verify(danhGiaRepository, times(1)).save(any(DanhGia.class));
}
```

---

### TC-UNIT-006 — guiDanhGia: Loi khi tour chua hoan thanh

```gherkin
Scenario: Gui danh gia that bai khi tour chua ket thuc
  Given DatTour co status = "CONFIRMED" (chua hoan thanh)
  When guiDanhGia() duoc goi
  Then throw CommonException chua "chua hoan thanh tour"
  And khong co DanhGia nao duoc luu
```

**Business Rule:** `BR-BIZ-35`

---

### TC-UNIT-007 — guiDanhGia: Loi khi gui review trung lap

```gherkin
Scenario: Gui danh gia that bai khi da gui review truoc do
  Given DatTour co status = "COMPLETED"
  And da co 1 DanhGia trong DB voi (dat_tour_id=X, nguoi_dung_id=Y)
  When guiDanhGia() duoc goi lan 2
  Then throw CommonException chua "da gui danh gia cho tour nay"
  And DanhGia thu 2 khong duoc luu
```

**Business Rule:** `BR-BIZ-36`

```java
// TC-UNIT-007
@Test
@DisplayName("TC-UNIT-007: Gui danh gia trung lap bi chan")
void guiDanhGia_DuplicateReview_ShouldThrowConflict() {
    DatTour completedTour = DatTour.builder()
        .id("dat-tour-001")
        .status(TourBookingStatus.COMPLETED)
        .createdAt(LocalDateTime.now().minusDays(1))
        .build();

    when(datTourRepository.findById("dat-tour-001"))
        .thenReturn(Optional.of(completedTour));
    when(danhGiaRepository.existsByDatTour_IdAndNguoiDung_Id("dat-tour-001", "user1"))
        .thenReturn(true);  // DA CO REVIEW

    DanhGiaCreateRequest request = DanhGiaCreateRequest.builder()
        .datTourId("dat-tour-001").rating(4)
        .reviewType("TOUR").build();

    CommonException ex = assertThrows(CommonException.class,
        () -> danhGiaService.guiDanhGia(request, "user1"));

    assertTrue(ex.getMessage().contains("da gui danh gia cho tour nay"));
    verify(danhGiaRepository, never()).save(any());
}
```

---

### TC-UNIT-008 — guiDanhGia: Loi khi qua 30 ngay

```gherkin
Scenario: Gui danh gia that bai vi qua han 30 ngay
  Given DatTour da COMPLETED 35 ngay truoc
  When guiDanhGia() duoc goi
  Then throw CommonException chua "link danh gia da het han"
```

**Business Rule:** `BR-BIZ-38`

---

### TC-UNIT-009 — layManifest: Guide chi xem tour cua minh

```gherkin
Feature: DatTourServiceImpl.layManifest()

  Scenario: Tour Guide xem manifest tour duoc phan cong
    Given tour "tour-001" co guide_id = "guide-001"
    And Guide dang nhap voi userId = "guide-001"
    When layManifest("guide-001", "tour-001") duoc goi
    Then tra ve ManifestResponse chua danh sach hanh khach
    And danh sach gom ca nguoi attended va chua attended

  Scenario: Tour Guide co gang xem manifest cua Guide khac bi chan
    Given tour "tour-002" co guide_id = "guide-002"
    And Guide dang nhap voi userId = "guide-001"  (khac guide_id)
    When layManifest("guide-001", "tour-002") duoc goi
    Then throw CommonException chua "khong co quyen xem manifest nay"
```

**Business Rule:** `BR-BIZ-34`

---

### TC-UNIT-010 — huyDatTour: Hoan tra slots khi huy

```gherkin
Feature: DatTourServiceImpl.huyDatTour()

  Scenario: Huy dat tour thanh cong -> slots duoc hoan tra
    Given DatTour co status = "CONFIRMED", participantCount = 2
    And tour.available_slots hien tai = 5
    When huyDatTour("dat-tour-001") duoc goi
    Then DatTour.status = "CANCELLED"
    And tour.available_slots = 7 (5 + 2 duoc hoan)

  Scenario: Huy dat tour da COMPLETED bi chan
    Given DatTour co status = "COMPLETED"
    When huyDatTour() duoc goi
    Then throw CommonException chua "khong the huy tour da hoan thanh"
```

---

## INTEGRATION TESTS

> Layer: Service + Repository + DB (H2 in-memory hoac MySQL test container)
> Test Data: `SYNTHETIC` — seed data trong `@BeforeEach`
> Framework: Spring Boot Test + @DataJpaTest

---

### TC-INT-001 — Dat tour: Service + Repository dong bo chinh xac

```gherkin
Feature: DatTourService + DatTourRepository Integration

  Background:
    Given test data classification: SYNTHETIC
    And DB co tour "Cu Lao Cham" voi available_slots = 10

  Scenario: Dat tour thuc su giam slots trong DB
    When DatTourService.taoDatTour() duoc goi voi participantCount = 3
    Then DatTour record moi trong DB co status = "CONFIRMED"
    And tour.available_slots trong DB = 7 (10 - 3)
    And DatTour.refund_policy_accepted = 1 trong DB
```

```java
// TC-INT-001
@SpringBootTest
@Transactional
class DatTourServiceIntegrationTest {

    @Autowired DatTourService datTourService;
    @Autowired TourRepository tourRepository;
    @Autowired DatTourRepository datTourRepository;

    private Tour tour;

    @BeforeEach
    void setUp() {
        // SYNTHETIC SEED
        tour = tourRepository.save(Tour.builder()
            .id(UUID.randomUUID().toString())
            .tenTour("Cu Lao Cham TEST")
            .availableSlots(10)
            .giaPerPerson(new BigDecimal("700000"))
            .tourDate(LocalDate.now().plusDays(7))
            .status(TourStatus.ACTIVE)
            .safetyWarning("Mac ao phao")
            .refundPolicy("Hoan 100% neu huy truoc 48h")
            .build());
    }

    @Test
    @DisplayName("TC-INT-001: Dat tour giam dung slots trong DB")
    void taoDatTour_ShouldDecreaseSlots_InDatabase() {
        DatTourCreateRequest req = DatTourCreateRequest.builder()
            .tourId(tour.getId())
            .participantCount(3)
            .contactName("Khach Test")
            .contactPhone("0901111111")
            .refundPolicyAccepted(true)
            .build();

        DatTourResponse result = datTourService.taoDatTour(req, "customer1@test.com");

        // Verify trong DB
        Tour updatedTour = tourRepository.findById(tour.getId()).orElseThrow();
        assertEquals(7, updatedTour.getAvailableSlots());  // 10 - 3

        DatTour savedBooking = datTourRepository.findById(result.getId()).orElseThrow();
        assertEquals("CONFIRMED", savedBooking.getStatus().name());
        assertEquals(1, savedBooking.getRefundPolicyAccepted());
        assertNotNull(savedBooking.getBookingCode());
    }
}
```

---

### TC-INT-002 — Danh gia: Service + Repository kiem tra unique constraint

```gherkin
Scenario: GUI review trung lap bi chan boi DB unique constraint
  Given DatTour "dat-tour-001" da COMPLETED
  And Da co DanhGia (dat_tour_id=dat-tour-001, nguoi_dung_id=user1) trong DB
  When DanhGiaService.guiDanhGia() duoc goi lan 2
  Then Bi throw CommonException truoc khi den DB (kiem tra trong Service)
  And DB chi chua 1 record DanhGia cho dat_tour nay
```

**Verify:** Cot `UNIQUE KEY uk_review_dat_tour (dat_tour_id, nguoi_dung_id)` hoat dong

```java
// TC-INT-002
@Test
@DisplayName("TC-INT-002: Danh gia trung lap bi chan truoc khi den DB")
void guiDanhGia_Duplicate_ShouldNotCreateSecondRecord() {
    // Tao review thu nhat
    danhGiaService.guiDanhGia(reviewRequest, "user1@test.com");

    // Thu review thu hai
    assertThrows(CommonException.class,
        () -> danhGiaService.guiDanhGia(reviewRequest, "user1@test.com"));

    // Verify DB chi co 1 record
    long count = danhGiaRepository
        .countByDatTour_IdAndNguoiDung_Email("dat-tour-001", "user1@test.com");
    assertEquals(1L, count);
}
```

---

### TC-INT-003 — Manifest: Guide chi lay duoc tour cua minh

```gherkin
Scenario: Guide chi lay duoc manifest tour duoc phan cong
  Given tour "A" voi guide_id = "guide-001"
  And tour "B" voi guide_id = "guide-002"
  And Guide "guide-001" dang trien khai manifest
  When layManifest("guide-001", "tour-B") duoc goi
  Then throw CommonException "khong co quyen xem manifest nay"
  And Manifest cua tour "A" tra ve day du
```

---

### TC-INT-004 — Tong: Hoan tat tour trigger check condition review

```gherkin
Scenario: Hoan tat tour -> Guest co the gui review
  Given DatTour co status = "CONFIRMED"
  When hoanTatTour() duoc goi boi Tour Guide
  Then DatTour.status = "COMPLETED" trong DB
  And Email Service duoc goi voi noi dung moi gui review
  And guiDanhGia() goi voi dat_tour nay tra ve 201 (khong throw exception)
```

---

## E2E / SECURITY TESTS

> Layer: Controller -> Service -> DB -> Response
> Test Data: `SYNTHETIC`
> Framework: Spring Boot Test + TestRestTemplate / MockMvc

---

### TC-E2E-001 — Dat tour day du luong tu HTTP

```gherkin
Feature: POST /api/dat-tour — E2E

  Background:
    Given test data classification: SYNTHETIC
    And DB co tour "Cu Lao Cham" co slots = 5
    And user "customer1@test.com" da dang nhap, co JWT Bearer token

  Scenario: Dat tour happy path qua HTTP
    When POST /api/dat-tour duoc goi voi:
      | Header        | Value                    |
      | Authorization | Bearer [customer_token]  |
      | Content-Type  | application/json         |
    And body:
      {
        "tourId": "[valid-tour-id]",
        "participantCount": 2,
        "contactName": "Nguyen Van A",
        "contactPhone": "0901234567",
        "refundPolicyAccepted": true
      }
    Then response status = 201
    And response body chua "status": "CONFIRMED"
    And response body chua "bookingCode"
    And DB: tour.available_slots giam 2

  Scenario: Dat tour khong co JWT bi chan
    When POST /api/dat-tour khong co Authorization header
    Then response status = 401

  Scenario: Dat tour voi refundPolicyAccepted=false
    When POST /api/dat-tour voi refundPolicyAccepted: false
    Then response status = 400
    And response body chua "code": "TOUR-001"
```

```java
// TC-E2E-001
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DatTourE2ETest {

    @Test
    @DisplayName("TC-E2E-001a: Dat tour happy path qua HTTP")
    void datTour_HappyPath_HTTP201() throws Exception {
        String token = loginAndGetToken("customer1@test.com", "Password1");

        mockMvc.perform(post("/api/dat-tour")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "tourId": "valid-tour-id",
                  "participantCount": 2,
                  "contactName": "Nguyen Van A",
                  "contactPhone": "0901234567",
                  "refundPolicyAccepted": true
                }
                """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("CONFIRMED"))
            .andExpect(jsonPath("$.bookingCode").isNotEmpty());
    }

    @Test
    @DisplayName("TC-E2E-001b: Dat tour khong co token -> 401")
    void datTour_NoToken_HTTP401() throws Exception {
        mockMvc.perform(post("/api/dat-tour")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"tourId\": \"any\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("TC-E2E-001c: refundPolicyAccepted=false -> 400 TOUR-001")
    void datTour_RefundPolicyFalse_HTTP400() throws Exception {
        String token = loginAndGetToken("customer1@test.com", "Password1");

        mockMvc.perform(post("/api/dat-tour")
            .header("Authorization", "Bearer " + token)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "tourId": "valid-tour-id",
                  "participantCount": 1,
                  "refundPolicyAccepted": false
                }
                """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error.code").value("TOUR-001"));
    }
}
```

---

### TC-E2E-002 — Manifest: Guide chi xem duoc tour cua minh

```gherkin
Feature: GET /api/dat-tour/guide/manifest — Role Isolation

  Scenario: Tour Guide xem manifest tour duoc phan cong -> 200
    Given Guide "guide-001" dang nhap, co tour-X duoc phan cong
    When GET /api/dat-tour/guide/manifest?tourId=tour-X
    Then response status = 200
    And response body chua danh sach "bookings"

  Scenario: Tour Guide co gang xem manifest tour cua Guide khac -> 403
    Given Guide "guide-001" dang nhap
    And tour-Y duoc phan cong cho "guide-002"
    When GET /api/dat-tour/guide/manifest?tourId=tour-Y
    Then response status = 403
    And response body chua "code": "TOUR-005"

  Scenario: Customer co gang xem manifest -> 403
    Given Customer "customer1" dang nhap
    When GET /api/dat-tour/guide/manifest?tourId=tour-X
    Then response status = 403
```

```java
// TC-E2E-002
@Test
@DisplayName("TC-E2E-002b: Guide xem manifest tour cua Guide khac -> 403")
void guideManifest_OtherGuideTour_HTTP403() throws Exception {
    String guide1Token = loginAndGetToken("guide1@test.com", "Password1");
    // tourY duoc phan cong cho guide2

    mockMvc.perform(get("/api/dat-tour/guide/manifest")
        .param("tourId", tourYId)
        .header("Authorization", "Bearer " + guide1Token))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error.code").value("TOUR-005"));
}
```

---

### TC-E2E-003 — Review: Full flow UC18 + UC19

```gherkin
Feature: POST /api/danh-gia + PUT /api/danh-gia/{id}/duyet

  Scenario: Gui review day du luong
    Given Customer da dat tour, tour da COMPLETED
    When POST /api/danh-gia voi du lieu hop le
    Then response status = 201
    And response body "status" = "PENDING_MODERATION"
    And GET /api/danh-gia/tour/{id} khong tra ve review nay (vi chua duyet)

    When Admin PUT /api/danh-gia/{id}/duyet
    Then response status = 200
    And GET /api/danh-gia/tour/{id} (public) tra ve review (voi status APPROVED)

  Scenario: Customer gui review khi tour chua COMPLETED -> 403
    Given Customer co dat_tour voi status = "CONFIRMED"
    When POST /api/danh-gia
    Then response status = 403
    And "code": "REVIEW-001"

  Scenario: Non-Admin co gang duyet review -> 403
    Given Customer "customer1" dang nhap
    When PUT /api/danh-gia/{id}/duyet
    Then response status = 403
```

---

### TC-E2E-004 — Tour catalog public, khong can auth

```gherkin
Scenario: Xem danh sach tour khong can dang nhap
  When GET /api/tours (khong co Authorization header)
  Then response status = 200
  And response body la mang chua danh sach tour

Scenario: Xem chi tiet tour khong can dang nhap
  When GET /api/tours/{valid-id}
  Then response status = 200
  And response body chua "safetyWarning" khong null (BR-LEGAL-16)
  And response body chua "refundPolicy" khong null (BR-LEGAL-18)
```

```java
// TC-E2E-004
@Test
@DisplayName("TC-E2E-004: Tour detail bat buoc co safetyWarning (BR-LEGAL-16)")
void getTourDetail_ShouldHaveSafetyWarning() throws Exception {
    mockMvc.perform(get("/api/tours/" + validTourId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.safetyWarning").isNotEmpty())   // BR-LEGAL-16 MUST NOT NULL
        .andExpect(jsonPath("$.refundPolicy").isNotEmpty());   // BR-LEGAL-18
}
```

---

## CONCURRENCY TESTS

> Muc tieu: Chung minh chong over-booking hoat dong dung khi nhieu request dong thoi

---

### TC-CONC-001 — Chong Over-booking: 10 request dong thoi cho 5 slots

```gherkin
Feature: Concurrency — Over-booking Prevention (BR-BIZ-31)

  Scenario: 10 Customer dong thoi dat tour co 5 slots
    Given Tour co available_slots = 5
    And 10 Customer gui dong thoi POST /api/dat-tour voi participantCount = 1
    When Tat ca 10 request duoc xu ly song song
    Then Chinh xac 5 request thanh cong (HTTP 201)
    And Chinh xac 5 request that bai voi HTTP 400 / TOUR-003
    And tour.available_slots trong DB = 0 (khong am)
    And Tong participantCount cua 5 dat_tour CONFIRMED = 5 (bang slots ban dau)
```

```java
// TC-CONC-001
@Test
@DisplayName("TC-CONC-001: Chong over-booking 10 thread dong thoi")
void overbookingPrevention_10ConcurrentRequests_NoOverbooking() throws Exception {
    // ARRANGE
    int slots = 5;
    int threads = 10;
    Tour tour = createTourWithSlots(slots);

    ExecutorService executor = Executors.newFixedThreadPool(threads);
    CountDownLatch latch = new CountDownLatch(1);
    List<Future<Integer>> futures = new ArrayList<>();

    // ACT — Bat tat ca thread cung xuat phat
    for (int i = 0; i < threads; i++) {
        final int idx = i;
        futures.add(executor.submit(() -> {
            latch.await();  // cho tat ca san sang
            return callDatTourApi("customer" + idx + "@test.com", tour.getId(), 1);
        }));
    }
    latch.countDown();  // Mo cong — bat dau dong thoi

    // ASSERT
    long successCount = futures.stream()
        .map(f -> { try { return f.get(); } catch (Exception e) { return 500; } })
        .filter(code -> code == 201)
        .count();

    assertEquals(slots, successCount, "Chinh xac " + slots + " request phai thanh cong");

    // Kiem tra DB khong bi am slots
    Tour updatedTour = tourRepository.findById(tour.getId()).orElseThrow();
    assertTrue(updatedTour.getAvailableSlots() >= 0, "Slots khong duoc am");
    assertEquals(0, updatedTour.getAvailableSlots(), "Tat ca slots da duoc dat");
}
```

---

### TC-CONC-002 — Concurrency review: 2 Customer gui review cho 1 DatTour dong thoi

```gherkin
Scenario: 2 Thread gui review cho cung 1 dat_tour dong thoi
  Given Dat tour "dat-tour-001" da COMPLETED, chua co review nao
  When 2 request POST /api/danh-gia dong thoi cho cung dat_tour_id
  Then Chinh xac 1 request thanh cong (HTTP 201)
  And 1 request that bai voi HTTP 409 / REVIEW-002
  And DB chi co 1 DanhGia cho dat_tour nay
```

---

## SECURITY TESTS

---

### TC-SEC-001 — SQL Injection trong tour search

```gherkin
Feature: Security — SQL Injection Prevention

  Scenario: SQL Injection trong parameter tourId
    Given payload doc hai: tourId = "'; DROP TABLE tour; --"
    When GET /api/tours/';DROP TABLE tour;--
    Then response status = 404 hoac 400
    And Khong co SQL execution nao anh huong den DB
    And Kiem tra bang tour van ton tai
```

---

### TC-SEC-002 — Tour Guide khong the diem danh hanh khach o tour khac

```gherkin
Scenario: Guide co gang diem danh hanh khach tour khac
  Given Guide "guide-001" duoc phan cong tour A
  And "dat-tour-B" thuoc tour B duoc phan cong cho guide-002
  When Guide "guide-001" goi POST /api/dat-tour/{dat-tour-B-id}/diem-danh
  Then response status = 403
  And DatTour B "attended" van la false
```

---

### TC-SEC-003 — Customer khong the xem all reviews (PENDING_MODERATION)

```gherkin
Scenario: Customer co gang truy cap admin review list
  Given Customer "customer1" dang nhap
  When GET /api/admin/danh-gia
  Then response status = 403
  And PENDING_MODERATION reviews khong bi lo

Scenario: Public GET /api/danh-gia/tour/{id} chi tra APPROVED
  When GET /api/danh-gia/tour/{id} ma khong co auth
  Then Tat ca reviews tra ve deu co status = "APPROVED"
  And Khong co review nao voi status = "PENDING_MODERATION" hoac "HIDDEN"
```

```java
// TC-SEC-003
@Test
@DisplayName("TC-SEC-003: Public review API chi tra APPROVED reviews")
void getPublicReviews_ShouldOnlyReturnApproved() throws Exception {
    // Seed: 1 APPROVED + 1 PENDING + 1 HIDDEN
    seedReviewsWithAllStatuses(tourId);

    mockMvc.perform(get("/api/danh-gia/tour/" + tourId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].status", everyItem(equalTo("APPROVED"))))
        .andExpect(jsonPath("$", hasSize(1)));  // Chi 1 cai APPROVED
}
```

---

## TONG HOP TEST COVERAGE

| Test ID | Loai | Business Rule | Muc tieu | Status |
|---------|------|---------------|---------|--------|
| TC-UNIT-001 | Unit | UC16 Happy Path | Dat tour thanh cong | [ ] Viet |
| TC-UNIT-002 | Unit | BR-LEGAL-18 | Consent chinh sach hoan tien | [ ] Viet |
| TC-UNIT-003 | Unit | BR-BIZ-31 | Chong over-booking | [ ] Viet |
| TC-UNIT-004 | Unit | BR-BIZ-32 | Khong dat ngay qua khu | [ ] Viet |
| TC-UNIT-005 | Unit | BR-BIZ-35,37 | Review sau COMPLETED, status PENDING | [ ] Viet |
| TC-UNIT-006 | Unit | BR-BIZ-35 | Chặn review khi tour chua COMPLETED | [ ] Viet |
| TC-UNIT-007 | Unit | BR-BIZ-36 | Chong duplicate review | [ ] Viet |
| TC-UNIT-008 | Unit | BR-BIZ-38 | Het han 30 ngay | [ ] Viet |
| TC-UNIT-009 | Unit | BR-BIZ-34 | Guide isolation manifest | [ ] Viet |
| TC-UNIT-010 | Unit | — | Huy tour hoan slots | [ ] Viet |
| TC-INT-001 | Integration | BR-BIZ-31 | Giam slots trong DB | [ ] Viet |
| TC-INT-002 | Integration | BR-BIZ-36 | Unique constraint DB | [ ] Viet |
| TC-INT-003 | Integration | BR-BIZ-34 | Guide filter DB | [ ] Viet |
| TC-INT-004 | Integration | BR-BIZ-35 | Hoan tat tour -> review eligible | [ ] Viet |
| TC-E2E-001 | E2E | UC16 | Dat tour qua HTTP | [ ] Viet |
| TC-E2E-002 | E2E | BR-BIZ-34 | Guide manifest isolation HTTP | [ ] Viet |
| TC-E2E-003 | E2E | UC18, UC19 | Review full flow HTTP | [ ] Viet |
| TC-E2E-004 | E2E | BR-LEGAL-16 | Tour detail co safety warning | [ ] Viet |
| TC-CONC-001 | Concurrency | BR-BIZ-31 | 10 thread, 5 slots — no over-booking | [ ] Viet |
| TC-CONC-002 | Concurrency | BR-BIZ-36 | 2 thread 1 review slot | [ ] Viet |
| TC-SEC-001 | Security | — | SQL Injection prevention | [ ] Viet |
| TC-SEC-002 | Security | BR-BIZ-34 | Guide diem danh sai tour | [ ] Viet |
| TC-SEC-003 | Security | BR-BIZ-37 | Public chi xem APPROVED review | [ ] Viet |

**Tong: 23 test cases**

---

## QUY TRINH TDD — HUONG DAN THUC HANH

```
Buoc 1: Doc TC -> Hieu Business Rule
Buoc 2: Tao test method, Run -> FAIL (Red)
Buoc 3: Viet code toi thieu trong ServiceImpl de test PASS (Green)
Buoc 4: Refactor code giu nguyen test xanh
Buoc 5: Commit: "test: TC-UNIT-001 red" -> "feat: taoDatTour happy path"

Thu tu khuyen nghi de chay:
1. TC-UNIT-002 (de nhat - chi check 1 field)
2. TC-UNIT-003 (check slots logic)
3. TC-UNIT-005,006,007 (review chain logic)
4. TC-INT-001 (xac nhan DB thuc)
5. TC-CONC-001 (quan trong nhat - chung minh concurrency)
```

---

## COMPLIANCE TEST CHECKLIST

| Requirement | Test Case | Ket qua mong doi |
|-------------|-----------|-----------------|
| BR-LEGAL-16: safetyWarning NOT NULL | TC-E2E-004 | response.safetyWarning != null |
| BR-LEGAL-18: refundPolicy consent | TC-UNIT-002, TC-E2E-001c | 400 TOUR-001 |
| BR-BIZ-31: No over-booking | TC-UNIT-003, TC-CONC-001 | Slots khong am |
| BR-BIZ-34: Guide isolation | TC-UNIT-009, TC-E2E-002 | 403 TOUR-005 |
| BR-BIZ-35: Review sau completed | TC-UNIT-006, TC-E2E-003 | 403 REVIEW-001 |
| BR-BIZ-36: 1 review per booking | TC-UNIT-007, TC-CONC-002 | 409 REVIEW-002 |
| BR-BIZ-37: Review -> PENDING | TC-UNIT-005, TC-E2E-003 | status=PENDING_MODERATION |
| BR-BIZ-38: 30 ngay het han | TC-UNIT-008 | 400 REVIEW-003 |

---
*TDD v1.0 — ISP392-SU26 G2 — Module 4: Tour Booking & Feedback*
*Tham chieu TDS: MOD04-IMP-001_TDS.md*
*ADR: 03_Design/ADR/ADR-001_MVC-Architecture.md*
*Tao ngay: 2026-09-30 | Test data: SYNTHETIC only*
