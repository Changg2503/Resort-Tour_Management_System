# TEST SPECIFICATION (TDD) — MOD3 RESTAURANT POS & ROOM SERVICE

| Field | Value |
|-------|-------|
| **Document ID** | `HOS-MOD3-TEST-001` |
| **Version** | `1.0` |
| **Date** | `2026-09-30` |
| **Status** | `Approved` |
| **TDS Reference** | `HOS-MOD3-IMP-001` (TDS-MOD3.md) |
| **Phương pháp** | Test-Driven Development (TDD) — Red → Green → Refactor |
| **Framework** | JUnit 5 + Mockito (Unit) · Spring Boot Test (Integration) · MockMvc (E2E) |

> **⚠️ TDD Policy:**
> Tests PHẢI được viết TRƯỚC khi implement code.
> Mỗi test phải **FAIL** (Red) trước khi viết production code.
> Mọi test data phải là **SYNTHETIC** — TUYỆT ĐỐI KHÔNG dùng Production data.

---

## CHANGELOG

| Ngày | Người thực hiện | Nội dung |
|------|-----------------|---------|
| 2026-09-30 | IS2005-G2 Backend Team | Tạo Test Spec lần đầu |

---

## MỤC LỤC

1. [Tổng quan Test Strategy](#1-tổng-quan-test-strategy)
2. [Unit Tests — KotService](#2-unit-tests--kotservice)
3. [Unit Tests — FolioService](#3-unit-tests--folioservice)
4. [Unit Tests — TableReservationService](#4-unit-tests--tablereservationservice)
5. [Integration Tests — Repository Layer](#5-integration-tests--repository-layer)
6. [E2E / API Tests — Controller Layer](#6-ee--api-tests--controller-layer)
7. [Security Tests](#7-security-tests)
8. [Concurrency Tests](#8-concurrency-tests)
9. [Checklist Test Coverage](#9-checklist-test-coverage)

---

## 1. Tổng quan Test Strategy

### 1.1. Pyramid Testing

```
         /\
        /E2E\        ← 20%: Controller/API tests (MockMvc)
       /------\
      /  INTEG  \    ← 30%: Repository + Service + DB (Spring Boot Test)
     /----------\
    /  UNIT       \  ← 50%: Service logic (JUnit 5 + Mockito)
   /--------------\
```

### 1.2. Business Rules phải có test

| BR ID | Test bắt buộc | Priority |
|-------|--------------|---------|
| BR-BIZ-23 | Room Service reject nếu không CHECKED_IN | 🔴 Must Have |
| BR-BIZ-25 | KOT state machine — reject illegal transitions | 🔴 Must Have |
| BR-BIZ-26 | Double-booking bàn → 409 Conflict | 🔴 Must Have |
| BR-BIZ-27 | Charge to Room reject nếu không CHECKED_IN | 🔴 Must Have |
| BR-BIZ-28 | KOT rỗng → 400 Bad Request | 🟠 Should Have |
| BR-BIZ-29 | Timestamps ghi đúng theo KOT transition | 🟠 Should Have |
| BR-DATA-05A | Unique table slot DB constraint | 🔴 Must Have |
| BR-BIZ-26B | Table state machine | 🔴 Must Have |
| BR-TECH-04 | SSE delivery < 3 giây | 🟠 Should Have |

### 1.3. Test Data Convention

```java
// Tất cả test data phải là SYNTHETIC (dữ liệu giả)
// Đặt trong class riêng: TestDataFactory.java

public class TestDataFactory {

    public static final String FAKE_BOOKING_ID     = "00000000-0000-0000-0000-000000000001";
    public static final String FAKE_GUEST_ID       = "00000000-0000-0000-0000-000000000002";
    public static final String FAKE_MENU_ITEM_ID   = "00000000-0000-0000-0000-000000000003";
    public static final String FAKE_KOT_ID         = "00000000-0000-0000-0000-000000000004";
    public static final String FAKE_BAN_AN_ID      = "00000000-0000-0000-0000-000000000005";
    public static final String FAKE_ROOM_NUMBER    = "T-302"; // T- prefix = Test room

    public static Booking checkedInBooking() {
        return Booking.builder()
            .id(FAKE_BOOKING_ID)
            .status(BookingStatus.CHECKED_IN)
            .roomNumber(FAKE_ROOM_NUMBER)
            .guestId(FAKE_GUEST_ID)
            .build();
    }

    public static Booking confirmedBooking() {
        return Booking.builder()
            .id(FAKE_BOOKING_ID)
            .status(BookingStatus.CONFIRMED)    // Chưa CHECKED_IN
            .guestId(FAKE_GUEST_ID)
            .build();
    }

    public static MenuItem availableMenuItem() {
        return MenuItem.builder()
            .id(FAKE_MENU_ITEM_ID)
            .name("Cơm chiên dương châu (TEST)")
            .price(new BigDecimal("85000"))
            .status(MenuItemStatus.AVAILABLE)
            .build();
    }

    public static KotRequest validKotRequest() {
        KotRequest req = new KotRequest();
        req.setBookingId(FAKE_BOOKING_ID);
        req.setRoomNumber(FAKE_ROOM_NUMBER);
        req.setItems(List.of(new KotItemRequest(FAKE_MENU_ITEM_ID, 2)));
        req.setSpecialNotes("Test order — no peanuts");
        return req;
    }

    public static Kot pendingKot() {
        return Kot.builder()
            .id(FAKE_KOT_ID)
            .bookingId(FAKE_BOOKING_ID)
            .roomNumber(FAKE_ROOM_NUMBER)
            .guestId(FAKE_GUEST_ID)
            .status(KotStatus.PENDING)
            .folioCharged(false)
            .createdAt(LocalDateTime.now())
            .build();
    }

    public static Kot deliveredKot() {
        return Kot.builder()
            .id(FAKE_KOT_ID)
            .bookingId(FAKE_BOOKING_ID)
            .roomNumber(FAKE_ROOM_NUMBER)
            .guestId(FAKE_GUEST_ID)
            .status(KotStatus.DELIVERED)
            .folioCharged(false)
            .createdAt(LocalDateTime.now().minusHours(1))
            .cookingStartedAt(LocalDateTime.now().minusMinutes(45))
            .deliveredAt(LocalDateTime.now().minusMinutes(15))
            .build();
    }
}
```

---

## 2. Unit Tests — KotService

> **File:** `src/test/java/com/dev/backend/service/KotServiceTest.java`
> **Framework:** JUnit 5 + Mockito
> **Mock:** `BookingRepository`, `KotRepository`, `MenuItemRepository`, `KotMapper`, `KitchenSseService`

### TC-UNIT-KOT-001 — Happy Path: Tạo KOT thành công

```java
@Test
@DisplayName("TC-UNIT-KOT-001: Tạo KOT Room Service thành công khi Guest CHECKED_IN")
void createRoomServiceOrder_WhenGuestCheckedIn_ShouldReturnKotResponse() {
    // ARRANGE (Given)
    // Test data: SYNTHETIC
    KotRequest request = TestDataFactory.validKotRequest();
    Booking checkedInBooking = TestDataFactory.checkedInBooking();
    Kot savedKot = TestDataFactory.pendingKot();
    KotResponse expectedResponse = new KotResponse(
        savedKot.getId(), savedKot.getBookingId(), savedKot.getRoomNumber(),
        KotStatus.PENDING, List.of(), BigDecimal.ZERO, null, false,
        LocalDateTime.now(), null, null
    );

    when(bookingRepository.findByIdAndStatus(
            TestDataFactory.FAKE_BOOKING_ID, BookingStatus.CHECKED_IN))
        .thenReturn(Optional.of(checkedInBooking));
    when(menuItemRepository.findById(TestDataFactory.FAKE_MENU_ITEM_ID))
        .thenReturn(Optional.of(TestDataFactory.availableMenuItem()));
    when(kotRepository.save(any(Kot.class))).thenReturn(savedKot);
    when(kotMapper.toResponse(savedKot)).thenReturn(expectedResponse);

    // ACT (When)
    KotResponse result = kotService.createRoomServiceOrder(
        request, TestDataFactory.FAKE_GUEST_ID);

    // ASSERT (Then)
    assertThat(result).isNotNull();
    assertThat(result.status()).isEqualTo(KotStatus.PENDING);
    assertThat(result.bookingId()).isEqualTo(TestDataFactory.FAKE_BOOKING_ID);

    // Verify SSE push được gọi
    verify(kitchenSseService, times(1)).pushNewKot(any(KotResponse.class));
    // Verify Repository được gọi đúng
    verify(kotRepository, times(1)).save(any(Kot.class));
}
```

### TC-UNIT-KOT-002 — BR-BIZ-23: Reject Room Service nếu Guest không CHECKED_IN

```java
@Test
@DisplayName("TC-UNIT-KOT-002: Tạo KOT thất bại khi Booking không CHECKED_IN [BR-BIZ-23]")
void createRoomServiceOrder_WhenBookingNotCheckedIn_ShouldThrowException() {
    // ARRANGE
    KotRequest request = TestDataFactory.validKotRequest();

    // Booking tồn tại nhưng status = CONFIRMED, không phải CHECKED_IN
    when(bookingRepository.findByIdAndStatus(
            TestDataFactory.FAKE_BOOKING_ID, BookingStatus.CHECKED_IN))
        .thenReturn(Optional.empty());    // empty = không tìm thấy CHECKED_IN booking

    // ACT & ASSERT
    KotException ex = assertThrows(KotException.class, () ->
        kotService.createRoomServiceOrder(request, TestDataFactory.FAKE_GUEST_ID)
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-003");
    assertThat(ex.getMessage()).contains("đang lưu trú");

    // Verify KHÔNG save KOT khi Guest không CHECKED_IN
    verify(kotRepository, never()).save(any(Kot.class));
    // Verify KHÔNG push SSE
    verify(kitchenSseService, never()).pushNewKot(any());
}
```

### TC-UNIT-KOT-003 — BR-BIZ-28: Reject KOT rỗng (không có items)

```java
@Test
@DisplayName("TC-UNIT-KOT-003: Tạo KOT thất bại khi không có items [BR-BIZ-28]")
void createRoomServiceOrder_WhenItemsEmpty_ShouldThrowException() {
    // ARRANGE
    KotRequest requestWithNoItems = new KotRequest();
    requestWithNoItems.setBookingId(TestDataFactory.FAKE_BOOKING_ID);
    requestWithNoItems.setRoomNumber(TestDataFactory.FAKE_ROOM_NUMBER);
    requestWithNoItems.setItems(Collections.emptyList()); // items rỗng

    when(bookingRepository.findByIdAndStatus(any(), any()))
        .thenReturn(Optional.of(TestDataFactory.checkedInBooking()));

    // ACT & ASSERT
    KotException ex = assertThrows(KotException.class, () ->
        kotService.createRoomServiceOrder(requestWithNoItems, TestDataFactory.FAKE_GUEST_ID)
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-001");
}
```

### TC-UNIT-KOT-004 — BR-BIZ-25: KOT State Machine — Happy Path Transitions

```java
@ParameterizedTest
@DisplayName("TC-UNIT-KOT-004: Các transition hợp lệ của KOT [BR-BIZ-25]")
@MethodSource("validKotTransitions")
void updateKotStatus_ValidTransition_ShouldSucceed(KotStatus from, KotStatus to) {
    // ARRANGE
    Kot kot = TestDataFactory.pendingKot();
    kot.setStatus(from);

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(kot));
    when(kotRepository.save(any(Kot.class))).thenAnswer(inv -> inv.getArgument(0));
    when(kotMapper.toResponse(any())).thenReturn(mock(KotResponse.class));

    KotStatusUpdateRequest req = new KotStatusUpdateRequest();
    req.setStatus(to);

    // ACT
    assertDoesNotThrow(() ->
        kotService.updateStatus(TestDataFactory.FAKE_KOT_ID, req)
    );
}

static Stream<Arguments> validKotTransitions() {
    return Stream.of(
        Arguments.of(KotStatus.PENDING,  KotStatus.COOKING),    // Bắt đầu nấu
        Arguments.of(KotStatus.COOKING,  KotStatus.DELIVERED),  // Giao món
        Arguments.of(KotStatus.PENDING,  KotStatus.CANCELLED)   // Hủy trước khi nấu
    );
}
```

### TC-UNIT-KOT-005 — BR-BIZ-25: KOT State Machine — Reject Illegal Transitions

```java
@ParameterizedTest
@DisplayName("TC-UNIT-KOT-005: Các transition KHÔNG hợp lệ của KOT bị reject [BR-BIZ-25]")
@MethodSource("invalidKotTransitions")
void updateKotStatus_InvalidTransition_ShouldThrowException(KotStatus from, KotStatus to) {
    // ARRANGE
    Kot kot = TestDataFactory.pendingKot();
    kot.setStatus(from);

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(kot));

    KotStatusUpdateRequest req = new KotStatusUpdateRequest();
    req.setStatus(to);

    // ACT & ASSERT
    IllegalStateTransitionException ex = assertThrows(
        IllegalStateTransitionException.class, () ->
            kotService.updateStatus(TestDataFactory.FAKE_KOT_ID, req)
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-006");

    // Verify KHÔNG save khi transition illegal
    verify(kotRepository, never()).save(any(Kot.class));
}

static Stream<Arguments> invalidKotTransitions() {
    return Stream.of(
        Arguments.of(KotStatus.COOKING,   KotStatus.PENDING),   // ❌ Rollback không được
        Arguments.of(KotStatus.DELIVERED, KotStatus.COOKING),   // ❌ Đã xong không nấu lại
        Arguments.of(KotStatus.DELIVERED, KotStatus.PENDING),   // ❌
        Arguments.of(KotStatus.DELIVERED, KotStatus.CANCELLED), // ❌
        Arguments.of(KotStatus.CANCELLED, KotStatus.COOKING)    // ❌ Đã hủy
    );
}
```

### TC-UNIT-KOT-006 — BR-BIZ-29: Timestamps ghi đúng khi chuyển trạng thái

```java
@Test
@DisplayName("TC-UNIT-KOT-006: cookingStartedAt được ghi khi chuyển sang COOKING [BR-BIZ-29]")
void updateKotStatus_ToCooking_ShouldSetCookingStartedAt() {
    // ARRANGE
    Kot pendingKot = TestDataFactory.pendingKot();
    assertNull(pendingKot.getCookingStartedAt()); // Chưa có timestamp

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(pendingKot));
    when(kotRepository.save(any(Kot.class))).thenAnswer(inv -> inv.getArgument(0));
    when(kotMapper.toResponse(any())).thenReturn(mock(KotResponse.class));

    KotStatusUpdateRequest req = new KotStatusUpdateRequest();
    req.setStatus(KotStatus.COOKING);

    // ACT
    kotService.updateStatus(TestDataFactory.FAKE_KOT_ID, req);

    // ASSERT — Capture saved KOT và kiểm tra timestamp
    ArgumentCaptor<Kot> kotCaptor = ArgumentCaptor.forClass(Kot.class);
    verify(kotRepository).save(kotCaptor.capture());
    Kot savedKot = kotCaptor.getValue();

    assertNotNull(savedKot.getCookingStartedAt());
    assertThat(savedKot.getCookingStartedAt())
        .isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.SECONDS));
}

@Test
@DisplayName("TC-UNIT-KOT-006b: deliveredAt được ghi khi chuyển sang DELIVERED [BR-BIZ-29]")
void updateKotStatus_ToDelivered_ShouldSetDeliveredAt() {
    // ARRANGE
    Kot cookingKot = TestDataFactory.pendingKot();
    cookingKot.setStatus(KotStatus.COOKING);
    cookingKot.setCookingStartedAt(LocalDateTime.now().minusMinutes(20));

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(cookingKot));
    when(kotRepository.save(any(Kot.class))).thenAnswer(inv -> inv.getArgument(0));
    when(kotMapper.toResponse(any())).thenReturn(mock(KotResponse.class));

    KotStatusUpdateRequest req = new KotStatusUpdateRequest();
    req.setStatus(KotStatus.DELIVERED);

    // ACT
    kotService.updateStatus(TestDataFactory.FAKE_KOT_ID, req);

    // ASSERT
    ArgumentCaptor<Kot> kotCaptor = ArgumentCaptor.forClass(Kot.class);
    verify(kotRepository).save(kotCaptor.capture());

    assertNotNull(kotCaptor.getValue().getDeliveredAt());
    assertThat(kotCaptor.getValue().getDeliveredAt())
        .isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.SECONDS));
}
```

---

## 3. Unit Tests — FolioService

> **File:** `src/test/java/com/dev/backend/service/FolioServiceTest.java`

### TC-UNIT-FOLIO-001 — Happy Path: Charge to Room thành công

```java
@Test
@DisplayName("TC-UNIT-FOLIO-001: Charge to Room thành công — atomically insert Folio + update KOT")
void addFnbCharge_WhenKotDeliveredAndBookingCheckedIn_ShouldSucceed() {
    // ARRANGE
    Kot deliveredKot = TestDataFactory.deliveredKot();
    Booking checkedInBooking = TestDataFactory.checkedInBooking();
    GuestFolio savedFolio = GuestFolio.builder()
        .id("folio-uuid-001")
        .bookingId(TestDataFactory.FAKE_BOOKING_ID)
        .itemType("F&B")
        .referenceId(TestDataFactory.FAKE_KOT_ID)
        .amount(new BigDecimal("255000"))
        .status("UNPAID")
        .chargedAt(LocalDateTime.now())
        .build();

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(deliveredKot));
    when(bookingRepository.findByIdAndStatus(
            TestDataFactory.FAKE_BOOKING_ID, BookingStatus.CHECKED_IN))
        .thenReturn(Optional.of(checkedInBooking));
    when(guestFolioRepository.save(any(GuestFolio.class))).thenReturn(savedFolio);
    when(kotRepository.save(any(Kot.class))).thenAnswer(inv -> inv.getArgument(0));
    when(folioMapper.toResponse(savedFolio)).thenReturn(mock(FolioItemResponse.class));

    // ACT
    FolioItemResponse result = folioService.addFnbCharge(
        TestDataFactory.FAKE_KOT_ID, "staff-uuid-001");

    // ASSERT
    assertNotNull(result);

    // Verify Folio được insert
    verify(guestFolioRepository, times(1)).save(any(GuestFolio.class));

    // Verify KOT.folioCharged được set true — atomicity (UC14)
    ArgumentCaptor<Kot> kotCaptor = ArgumentCaptor.forClass(Kot.class);
    verify(kotRepository).save(kotCaptor.capture());
    assertTrue(kotCaptor.getValue().getFolioCharged());
}
```

### TC-UNIT-FOLIO-002 — BR-BIZ-27: Reject Charge to Room nếu Guest không CHECKED_IN

```java
@Test
@DisplayName("TC-UNIT-FOLIO-002: Charge to Room fail nếu Guest không CHECKED_IN [BR-BIZ-27]")
void addFnbCharge_WhenGuestNotCheckedIn_ShouldThrowException() {
    // ARRANGE
    Kot deliveredKot = TestDataFactory.deliveredKot(); // KOT DELIVERED ✅

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(deliveredKot));
    when(bookingRepository.findByIdAndStatus(
            TestDataFactory.FAKE_BOOKING_ID, BookingStatus.CHECKED_IN))
        .thenReturn(Optional.empty()); // Guest đã check-out ❌

    // ACT & ASSERT
    KotException ex = assertThrows(KotException.class, () ->
        folioService.addFnbCharge(TestDataFactory.FAKE_KOT_ID, "staff-uuid-001")
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-008");

    // Verify KHÔNG insert Folio
    verify(guestFolioRepository, never()).save(any(GuestFolio.class));
    // Verify KHÔNG update KOT
    verify(kotRepository, never()).save(any(Kot.class));
}
```

### TC-UNIT-FOLIO-003 — Reject Charge to Room nếu KOT chưa DELIVERED

```java
@Test
@DisplayName("TC-UNIT-FOLIO-003: Charge to Room fail nếu KOT chưa DELIVERED")
void addFnbCharge_WhenKotNotDelivered_ShouldThrowException() {
    // ARRANGE
    Kot cookingKot = TestDataFactory.pendingKot();
    cookingKot.setStatus(KotStatus.COOKING); // Đang nấu, chưa DELIVERED

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(cookingKot));

    // ACT & ASSERT
    KotException ex = assertThrows(KotException.class, () ->
        folioService.addFnbCharge(TestDataFactory.FAKE_KOT_ID, "staff-uuid-001")
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-007");
    verify(guestFolioRepository, never()).save(any(GuestFolio.class));
}
```

### TC-UNIT-FOLIO-004 — Reject Charge to Room nếu đã charge rồi (idempotency)

```java
@Test
@DisplayName("TC-UNIT-FOLIO-004: Charge to Room fail nếu đã charge trước đó (idempotency)")
void addFnbCharge_WhenAlreadyCharged_ShouldThrowException() {
    // ARRANGE
    Kot alreadyChargedKot = TestDataFactory.deliveredKot();
    alreadyChargedKot.setFolioCharged(true); // Đã charge rồi ❌

    when(kotRepository.findById(TestDataFactory.FAKE_KOT_ID))
        .thenReturn(Optional.of(alreadyChargedKot));

    // ACT & ASSERT
    KotException ex = assertThrows(KotException.class, () ->
        folioService.addFnbCharge(TestDataFactory.FAKE_KOT_ID, "staff-uuid-001")
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-009");
    verify(guestFolioRepository, never()).save(any(GuestFolio.class));
}
```

---

## 4. Unit Tests — TableReservationService

> **File:** `src/test/java/com/dev/backend/service/TableReservationServiceTest.java`

### TC-UNIT-TABLE-001 — Happy Path: Đặt bàn thành công

```java
@Test
@DisplayName("TC-UNIT-TABLE-001: Đặt bàn thành công khi slot còn trống")
void createReservation_WhenSlotAvailable_ShouldReturnConfirmed() {
    // ARRANGE
    TableReservationRequest request = new TableReservationRequest();
    request.setBanAnId(TestDataFactory.FAKE_BAN_AN_ID);
    request.setCustomerName("Nguyễn Văn Test"); // SYNTHETIC name
    request.setReservationDate(LocalDate.now().plusDays(1));
    request.setSlotStart(LocalTime.of(19, 0));
    request.setSlotEnd(LocalTime.of(21, 0));
    request.setPartySize(4);

    TableReservation savedRes = TableReservation.builder()
        .id("res-uuid-001")
        .banAnId(TestDataFactory.FAKE_BAN_AN_ID)
        .customerName("Nguyễn Văn Test")
        .status(TableReservationStatus.CONFIRMED)
        .activeSlot("Y")
        .build();

    when(tableReservationRepository.save(any(TableReservation.class)))
        .thenReturn(savedRes);
    when(tableReservationMapper.toResponse(any()))
        .thenReturn(mock(TableReservationResponse.class));

    // ACT
    TableReservationResponse result = tableReservationService.create(request);

    // ASSERT
    assertNotNull(result);
    verify(tableReservationRepository, times(1)).save(any(TableReservation.class));

    // Verify active_slot = 'Y' được set (BR-DATA-05A)
    ArgumentCaptor<TableReservation> captor = ArgumentCaptor.forClass(TableReservation.class);
    verify(tableReservationRepository).save(captor.capture());
    assertThat(captor.getValue().getActiveSlot()).isEqualTo("Y");
}
```

### TC-UNIT-TABLE-002 — BR-BIZ-26B: Table State Machine — Valid Transitions

```java
@ParameterizedTest
@DisplayName("TC-UNIT-TABLE-002: Table state machine — transitions hợp lệ [BR-BIZ-26B]")
@MethodSource("validTableTransitions")
void updateTableStatus_ValidTransition_ShouldSucceed(
        TableReservationStatus from, TableReservationStatus to, String expectedActiveSlot) {
    // ARRANGE
    TableReservation reservation = TableReservation.builder()
        .id("res-uuid-001")
        .status(from)
        .activeSlot(from == TableReservationStatus.CONFIRMED || from == TableReservationStatus.SEATED
            ? "Y" : null)
        .build();

    when(tableReservationRepository.findById("res-uuid-001"))
        .thenReturn(Optional.of(reservation));
    when(tableReservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    when(tableReservationMapper.toResponse(any())).thenReturn(mock(TableReservationResponse.class));

    // ACT
    assertDoesNotThrow(() ->
        tableReservationService.updateStatus("res-uuid-001", to)
    );

    // ASSERT active_slot được quản lý đúng (BR-DATA-05A)
    ArgumentCaptor<TableReservation> captor = ArgumentCaptor.forClass(TableReservation.class);
    verify(tableReservationRepository).save(captor.capture());
    assertThat(captor.getValue().getActiveSlot()).isEqualTo(expectedActiveSlot);
}

static Stream<Arguments> validTableTransitions() {
    return Stream.of(
        // from, to, expectedActiveSlot
        Arguments.of(CONFIRMED, SEATED,    "Y"),    // Khách ngồi vào
        Arguments.of(SEATED,    COMPLETED, null),   // Hoàn tất → giải phóng slot
        Arguments.of(CONFIRMED, CANCELLED, null),   // Hủy → giải phóng slot
        Arguments.of(CONFIRMED, NO_SHOW,   null)    // No-show → giải phóng slot
    );
}
```

### TC-UNIT-TABLE-003 — BR-BIZ-26B: Table State Machine — Reject Illegal Transitions

```java
@ParameterizedTest
@DisplayName("TC-UNIT-TABLE-003: Table state machine — transitions KHÔNG hợp lệ [BR-BIZ-26B]")
@MethodSource("invalidTableTransitions")
void updateTableStatus_InvalidTransition_ShouldThrowException(
        TableReservationStatus from, TableReservationStatus to) {
    // ARRANGE
    TableReservation reservation = TableReservation.builder()
        .id("res-uuid-001")
        .status(from)
        .build();

    when(tableReservationRepository.findById("res-uuid-001"))
        .thenReturn(Optional.of(reservation));

    // ACT & ASSERT
    TableReservationException ex = assertThrows(TableReservationException.class, () ->
        tableReservationService.updateStatus("res-uuid-001", to)
    );

    assertThat(ex.getErrorCode()).isEqualTo("MOD3-012");
    verify(tableReservationRepository, never()).save(any());
}

static Stream<Arguments> invalidTableTransitions() {
    return Stream.of(
        Arguments.of(COMPLETED, SEATED),     // ❌ Hoàn tất rồi không ngồi lại
        Arguments.of(CANCELLED, SEATED),     // ❌ Đã hủy
        Arguments.of(NO_SHOW,   CONFIRMED),  // ❌ No-show không về CONFIRMED
        Arguments.of(SEATED,    CONFIRMED),  // ❌ Rollback
        Arguments.of(COMPLETED, CONFIRMED)   // ❌
    );
}
```

---

## 5. Integration Tests — Repository Layer

> **File:** `src/test/java/com/dev/backend/repository/TableReservationRepositoryTest.java`
> **Framework:** `@DataJpaTest` + H2 in-memory database
> **Purpose:** Kiểm tra DB constraint `uq_dat_ban_slot` (BR-DATA-05A)

### TC-INT-TABLE-001 — BR-DATA-05A: Double-Booking Bàn bị chặn bởi DB Constraint

```java
@DataJpaTest
@DisplayName("TC-INT-TABLE-001: DB UNIQUE constraint ngăn double-booking bàn [BR-DATA-05A]")
class TableReservationRepositoryTest {

    @Autowired
    private TableReservationRepository tableReservationRepository;

    @Test
    void saveReservation_DuplicateActiveSlot_ShouldThrowConstraintViolation() {
        // ARRANGE — Test data: SYNTHETIC
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalTime slot19 = LocalTime.of(19, 0);
        LocalTime slot21 = LocalTime.of(21, 0);

        TableReservation first = TableReservation.builder()
            .id(UUID.randomUUID().toString())
            .banAnId("ban-001")
            .customerName("Khách Test 1")
            .reservationDate(tomorrow)
            .slotStart(slot19)
            .slotEnd(slot21)
            .partySize(2)
            .status(TableReservationStatus.CONFIRMED)
            .activeSlot("Y")     // active_slot = 'Y'
            .build();

        TableReservation second = TableReservation.builder()
            .id(UUID.randomUUID().toString())
            .banAnId("ban-001")               // Cùng bàn
            .customerName("Khách Test 2")
            .reservationDate(tomorrow)          // Cùng ngày
            .slotStart(slot19)                  // Cùng time slot
            .slotEnd(slot21)
            .partySize(3)
            .status(TableReservationStatus.CONFIRMED)
            .activeSlot("Y")    // Cùng active_slot = 'Y' → ĐÂY LÀ CONFLICT
            .build();

        // ACT
        tableReservationRepository.save(first); // Lần 1 thành công

        // ASSERT — Lần 2 phải throw ConstraintViolationException
        assertThrows(DataIntegrityViolationException.class, () ->
            tableReservationRepository.saveAndFlush(second)
        );
    }

    @Test
    void saveReservation_SameSlotDifferentBan_ShouldSucceed() {
        // ARRANGE — Cùng slot nhưng bàn khác nhau → KHÔNG conflict
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        TableReservation banA = TableReservation.builder()
            .id(UUID.randomUUID().toString())
            .banAnId("ban-A")           // Bàn A
            .customerName("Khách Test A")
            .reservationDate(tomorrow)
            .slotStart(LocalTime.of(19, 0))
            .slotEnd(LocalTime.of(21, 0))
            .partySize(2)
            .status(TableReservationStatus.CONFIRMED)
            .activeSlot("Y")
            .build();

        TableReservation banB = TableReservation.builder()
            .id(UUID.randomUUID().toString())
            .banAnId("ban-B")           // Bàn B khác
            .customerName("Khách Test B")
            .reservationDate(tomorrow)
            .slotStart(LocalTime.of(19, 0))
            .slotEnd(LocalTime.of(21, 0))
            .partySize(4)
            .status(TableReservationStatus.CONFIRMED)
            .activeSlot("Y")            // Cùng slot, khác bàn → OK
            .build();

        // ACT & ASSERT — Cả 2 đều thành công
        assertDoesNotThrow(() -> {
            tableReservationRepository.save(banA);
            tableReservationRepository.saveAndFlush(banB);
        });
    }

    @Test
    void saveReservation_AfterCancelledSameSlot_ShouldSucceed() {
        // ARRANGE — Slot đã bị cancel → active_slot = NULL → có thể đặt lại
        LocalDate tomorrow = LocalDate.now().plusDays(1);

        TableReservation cancelled = TableReservation.builder()
            .id(UUID.randomUUID().toString())
            .banAnId("ban-001")
            .customerName("Khách Đã Hủy")
            .reservationDate(tomorrow)
            .slotStart(LocalTime.of(19, 0))
            .slotEnd(LocalTime.of(21, 0))
            .partySize(2)
            .status(TableReservationStatus.CANCELLED)
            .activeSlot(null)   // NULL khi CANCELLED → không chiếm slot
            .build();

        TableReservation newBooking = TableReservation.builder()
            .id(UUID.randomUUID().toString())
            .banAnId("ban-001")         // Cùng bàn
            .customerName("Khách Mới")
            .reservationDate(tomorrow)  // Cùng ngày
            .slotStart(LocalTime.of(19, 0))
            .slotEnd(LocalTime.of(21, 0))
            .partySize(3)
            .status(TableReservationStatus.CONFIRMED)
            .activeSlot("Y")            // active_slot = 'Y' — slot đã được giải phóng
            .build();

        // ACT & ASSERT — Đặt lại sau khi cancel thành công
        assertDoesNotThrow(() -> {
            tableReservationRepository.save(cancelled);
            tableReservationRepository.saveAndFlush(newBooking);
        });
    }
}
```

### TC-INT-KOT-001 — KOT Repository: Tìm Active KOTs

```java
@DataJpaTest
@DisplayName("TC-INT-KOT-001: Repository lấy đúng KOT đang active (PENDING + COOKING)")
class KotRepositoryTest {

    @Autowired
    private KotRepository kotRepository;

    @Test
    void findActiveKots_ShouldReturnOnlyPendingAndCooking() {
        // ARRANGE — Insert 4 KOT với các trạng thái khác nhau
        kotRepository.save(buildKot("k1", KotStatus.PENDING));
        kotRepository.save(buildKot("k2", KotStatus.COOKING));
        kotRepository.save(buildKot("k3", KotStatus.DELIVERED));   // Không active
        kotRepository.save(buildKot("k4", KotStatus.CANCELLED));   // Không active

        // ACT
        List<Kot> activeKots = kotRepository.findByStatusIn(
            List.of(KotStatus.PENDING, KotStatus.COOKING));

        // ASSERT
        assertThat(activeKots).hasSize(2);
        assertThat(activeKots).extracting(Kot::getStatus)
            .containsExactlyInAnyOrder(KotStatus.PENDING, KotStatus.COOKING);
    }

    private Kot buildKot(String id, KotStatus status) {
        return Kot.builder()
            .id(id)
            .bookingId(TestDataFactory.FAKE_BOOKING_ID)
            .roomNumber("T-" + id)
            .guestId(TestDataFactory.FAKE_GUEST_ID)
            .status(status)
            .folioCharged(false)
            .createdAt(LocalDateTime.now())
            .build();
    }
}
```

---

## 6. E2E / API Tests — Controller Layer

> **File:** `src/test/java/com/dev/backend/controller/KotControllerTest.java`
> **Framework:** `@WebMvcTest` + MockMvc + `@MockBean`

### TC-E2E-KOT-001 — POST /api/fnb/room-service — Happy Path

```java
@WebMvcTest(KotController.class)
@DisplayName("TC-E2E-KOT-001: POST room-service — 201 Created khi hợp lệ")
class KotControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private KotService kotService;

    @Test
    void createRoomService_ValidRequest_ShouldReturn201() throws Exception {
        // ARRANGE — SYNTHETIC data
        String requestBody = """
            {
              "bookingId": "00000000-0000-0000-0000-000000000001",
              "roomNumber": "T-302",
              "items": [
                { "menuItemId": "00000000-0000-0000-0000-000000000003", "quantity": 2 }
              ],
              "specialNotes": "No peanuts — TEST"
            }
            """;

        KotResponse mockResponse = new KotResponse(
            "test-kot-id", "00000000-0000-0000-0000-000000000001",
            "T-302", KotStatus.PENDING, List.of(),
            new BigDecimal("170000"), "No peanuts — TEST", false,
            LocalDateTime.now(), null, null
        );

        when(kotService.createRoomServiceOrder(any(KotRequest.class), anyString()))
            .thenReturn(mockResponse);

        // ACT & ASSERT
        mockMvc.perform(post("/api/fnb/room-service")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer mock-jwt-customer")
                .content(requestBody))
            .andExpect(status().isCreated())                       // 201
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.bookingId").value("00000000-0000-0000-0000-000000000001"))
            .andExpect(jsonPath("$.folioCharged").value(false));
    }

    @Test
    @DisplayName("TC-E2E-KOT-002: POST room-service — 400 khi thiếu items [BR-BIZ-28]")
    void createRoomService_MissingItems_ShouldReturn400() throws Exception {
        // ARRANGE — Request thiếu items
        String requestBody = """
            {
              "bookingId": "00000000-0000-0000-0000-000000000001",
              "roomNumber": "T-302",
              "items": []
            }
            """;

        // ACT & ASSERT — Bean Validation phải bắt trước khi vào Service
        mockMvc.perform(post("/api/fnb/room-service")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer mock-jwt-customer")
                .content(requestBody))
            .andExpect(status().isBadRequest())                    // 400
            .andExpect(jsonPath("$.error.code").value("MOD3-002"));

        // Verify Service KHÔNG được gọi khi validation fail
        verify(kotService, never()).createRoomServiceOrder(any(), any());
    }

    @Test
    @DisplayName("TC-E2E-KOT-003: POST room-service — 422 khi Guest không CHECKED_IN [BR-BIZ-23]")
    void createRoomService_GuestNotCheckedIn_ShouldReturn422() throws Exception {
        // ARRANGE
        String requestBody = """
            {
              "bookingId": "00000000-0000-0000-0000-000000000001",
              "roomNumber": "T-302",
              "items": [{ "menuItemId": "00000000-0000-0000-0000-000000000003", "quantity": 1 }]
            }
            """;

        when(kotService.createRoomServiceOrder(any(), any()))
            .thenThrow(new KotException("MOD3-003", "Room Service chỉ dành cho khách đang lưu trú"));

        // ACT & ASSERT
        mockMvc.perform(post("/api/fnb/room-service")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer mock-jwt-customer")
                .content(requestBody))
            .andExpect(status().isUnprocessableEntity())           // 422
            .andExpect(jsonPath("$.error.code").value("MOD3-003"));
    }

    @Test
    @DisplayName("TC-E2E-KOT-004: PATCH status — 409 khi transition illegal [BR-BIZ-25]")
    void updateKotStatus_IllegalTransition_ShouldReturn409() throws Exception {
        // ARRANGE — COOKING → PENDING: illegal
        String requestBody = """
            { "status": "PENDING" }
            """;

        when(kotService.updateStatus(eq("test-kot-id"), any()))
            .thenThrow(new IllegalStateTransitionException("MOD3-006",
                "Không thể chuyển trạng thái KOT từ COOKING về PENDING"));

        // ACT & ASSERT
        mockMvc.perform(patch("/api/fnb/kots/test-kot-id/status")
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer mock-jwt-fbstaff")
                .content(requestBody))
            .andExpect(status().isConflict())                      // 409
            .andExpect(jsonPath("$.error.code").value("MOD3-006"));
    }
}
```

---

## 7. Security Tests

> **File:** `src/test/java/com/dev/backend/controller/KotControllerSecurityTest.java`

### TC-SEC-MOD3-001 — Unauthorized Access (No JWT)

```java
@Test
@DisplayName("TC-SEC-MOD3-001: Không có JWT → 401 Unauthorized")
void roomService_NoJwt_ShouldReturn401() throws Exception {
    mockMvc.perform(post("/api/fnb/room-service")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"bookingId\":\"test\",\"roomNumber\":\"302\",\"items\":[]}"))
        .andExpect(status().isUnauthorized());    // 401 — không có token
}
```

### TC-SEC-MOD3-002 — RBAC: Customer không thể update KOT status

```java
@Test
@DisplayName("TC-SEC-MOD3-002: CUSTOMER không thể update KOT status — 403 Forbidden")
void updateKotStatus_CustomerRole_ShouldReturn403() throws Exception {
    mockMvc.perform(patch("/api/fnb/kots/test-kot-id/status")
            .contentType(MediaType.APPLICATION_JSON)
            .header("Authorization", "Bearer mock-jwt-customer")   // Role = CUSTOMER
            .content("{\"status\":\"COOKING\"}"))
        .andExpect(status().isForbidden());    // 403 — CUSTOMER không có quyền
}
```

### TC-SEC-MOD3-003 — RBAC: GUEST không thể xem Kitchen stream

```java
@Test
@DisplayName("TC-SEC-MOD3-003: GUEST không thể xem Kitchen SSE stream — 401")
void kitchenStream_NoAuth_ShouldReturn401() throws Exception {
    mockMvc.perform(get("/api/fnb/kitchen/stream"))
        .andExpect(status().isUnauthorized());
}
```

---

## 8. Concurrency Tests

> **File:** `src/test/java/com/dev/backend/concurrency/TableReservationConcurrencyTest.java`
> **Framework:** Spring Boot Test + ExecutorService
> **Purpose:** Verify không có double-booking khi 2 thread cùng đặt cùng slot

### TC-CONC-TABLE-001 — Double-Booking Prevention under Concurrent Load

```java
@SpringBootTest
@DisplayName("TC-CONC-TABLE-001: Chống double-booking bàn khi 2 request đồng thời [BR-BIZ-26]")
class TableReservationConcurrencyTest {

    @Autowired
    private TableReservationService tableReservationService;

    @Autowired
    private TableReservationRepository tableReservationRepository;

    @Test
    @Transactional
    void concurrentReservation_SameSlot_OnlyOneShouldSucceed() throws InterruptedException {
        // ARRANGE
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        Runnable reserveTable = () -> {
            try {
                TableReservationRequest request = new TableReservationRequest();
                request.setBanAnId("ban-concurrent-001");
                request.setCustomerName("Test Customer " + Thread.currentThread().getName());
                request.setReservationDate(tomorrow);
                request.setSlotStart(LocalTime.of(19, 0));
                request.setSlotEnd(LocalTime.of(21, 0));
                request.setPartySize(2);

                tableReservationService.create(request);
                successCount.incrementAndGet();
            } catch (Exception e) {
                // Double-booking bị chặn
                failCount.incrementAndGet();
            } finally {
                latch.countDown();
            }
        };

        // ACT — 2 thread cùng chạy
        executor.submit(reserveTable);
        executor.submit(reserveTable);
        latch.await(10, TimeUnit.SECONDS);

        // ASSERT — Chỉ 1 thành công, 1 thất bại
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failCount.get()).isEqualTo(1);

        // Verify DB chỉ có 1 active reservation
        List<TableReservation> activeReservations = tableReservationRepository
            .findByBanAnIdAndReservationDateAndSlotStartAndActiveSlot(
                "ban-concurrent-001", tomorrow, LocalTime.of(19, 0), "Y");
        assertThat(activeReservations).hasSize(1);

        executor.shutdown();
    }
}
```

---

## 9. Checklist Test Coverage

### 9.1. Business Rule Coverage

| BR ID | Test Case | Status |
|-------|-----------|--------|
| BR-BIZ-23 | TC-UNIT-KOT-002 | ☐ Chưa viết code |
| BR-BIZ-25 (valid) | TC-UNIT-KOT-004 | ☐ Chưa viết code |
| BR-BIZ-25 (invalid) | TC-UNIT-KOT-005 | ☐ Chưa viết code |
| BR-BIZ-26 (concurrent) | TC-CONC-TABLE-001 | ☐ Chưa viết code |
| BR-BIZ-26B (valid) | TC-UNIT-TABLE-002 | ☐ Chưa viết code |
| BR-BIZ-26B (invalid) | TC-UNIT-TABLE-003 | ☐ Chưa viết code |
| BR-BIZ-27 | TC-UNIT-FOLIO-002 | ☐ Chưa viết code |
| BR-BIZ-28 | TC-UNIT-KOT-003 | ☐ Chưa viết code |
| BR-BIZ-29 | TC-UNIT-KOT-006 + 006b | ☐ Chưa viết code |
| BR-DATA-05A | TC-INT-TABLE-001 | ☐ Chưa viết code |

### 9.2. Test Running Commands

```bash
# Chạy tất cả Unit Tests
mvn test -Dtest="*ServiceTest" -pl backend

# Chạy tất cả Integration Tests
mvn test -Dtest="*RepositoryTest" -pl backend

# Chạy tất cả E2E Tests
mvn test -Dtest="*ControllerTest" -pl backend

# Chạy Concurrency Tests (cần chạy riêng — chậm hơn)
mvn test -Dtest="*ConcurrencyTest" -pl backend

# Chạy TẤT CẢ tests Module 3
mvn test -Dtest="Kot*,Folio*,TableReservation*" -pl backend

# Xem test coverage report
mvn verify jacoco:report -pl backend
# Report: backend/target/site/jacoco/index.html
```

### 9.3. Expected Coverage Targets

| Layer | Target Coverage |
|-------|----------------|
| Service layer (business logic) | ≥ 80% |
| Controller layer (HTTP) | ≥ 70% |
| Repository layer (queries) | ≥ 60% |
| Critical BRs (list §9.1) | 100% |

### 9.4. TDD Red-Green-Refactor Checklist

Trước khi submit Pull Request cho Module 3:

- [ ] **Red:** Tất cả test cases trong file này đã được viết và **FAIL** trên code chưa implement
- [ ] **Green:** Sau khi implement, tất cả tests **PASS**
- [ ] **Refactor:** Code được refactor cho sạch, tests vẫn PASS
- [ ] TC-UNIT-KOT-001 → TC-UNIT-KOT-006: PASS ✅
- [ ] TC-UNIT-FOLIO-001 → TC-UNIT-FOLIO-004: PASS ✅
- [ ] TC-UNIT-TABLE-001 → TC-UNIT-TABLE-003: PASS ✅
- [ ] TC-INT-TABLE-001 (DB constraint): PASS ✅
- [ ] TC-INT-KOT-001 (Repository query): PASS ✅
- [ ] TC-E2E-KOT-001 → TC-E2E-KOT-004: PASS ✅
- [ ] TC-SEC-MOD3-001 → TC-SEC-MOD3-003: PASS ✅
- [ ] TC-CONC-TABLE-001: PASS ✅ (Quan trọng nhất — chạy ≥ 10 lần)

---

*TEST-SPEC-MOD3 HOS-MOD3-TEST-001 — Version 1.0*
*IS2005-G2 Backend Team — 2026-09-30*
*Tham chiếu TDS: [TDS-MOD3.md](./TDS-MOD3.md)*
