package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DonMonItemRequest;
import com.dev.backend.dto.request.DonMonRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DonMonResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.NhomMonAn;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DonMonRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.MonAnRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.SoKhachRepository;
import com.dev.backend.service.KotRealtimeService;
import com.dev.backend.service.HoaDonPhienBanService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.data.domain.PageImpl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DonMonServiceImplTest {

    @Mock private DonMonRepository donMonRepository;
    @Mock private MonAnRepository monAnRepository;
    @Mock private DatPhongRepository datPhongRepository;
    @Mock private DatBanRepository datBanRepository;
    @Mock private BanAnRepository banAnRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private SoKhachRepository soKhachRepository;
    @Mock private GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock private KotRealtimeService kotRealtimeService;
    @Mock private HoaDonPhienBanService hoaDonPhienBanService;
    @Mock private EntityManager entityManager;

    @InjectMocks
    private DonMonServiceImpl service;

    @BeforeEach
    void setUpPersistenceContext() {
        ReflectionTestUtils.setField(service, "entityManager", entityManager);
    }

    @Test
    void dineInWithoutDatBanId_isRejected() {
        BaseResponse<DonMonResponse> result = service.placeOrder(
                request(null, "table-id"), "staff-id", true);

        assertThat(result.getCode()).isEqualTo(400);
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void dineInWithWrongTable_isRejected() {
        DatBan reservation = seatedReservation("reservation-id", "other-table");
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DonMonResponse> result = service.placeOrder(
                request("reservation-id", "table-id"), "staff-id", true);

        assertThat(result.getCode()).isEqualTo(409);
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void dineInSeatedReservation_createsKotLinkedToSessionAndTable() {
        BanAn table = table("table-id");
        DatBan reservation = seatedReservation("reservation-id", "table-id");
        MonAn item = menuItem();
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("table-id")).thenReturn(Optional.of(table));
        when(monAnRepository.findById("menu-id")).thenReturn(Optional.of(item));
        when(donMonRepository.acquireOrderCodeLock(anyString(), anyInt())).thenReturn(1);
        when(donMonRepository.findMaxOrderCodeByPrefix(anyString())).thenReturn(null);
        when(donMonRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DonMonResponse> result = service.placeOrder(
                request("reservation-id", "table-id"), "staff-id", true);

        assertThat(result.getCode()).isEqualTo(201);
        ArgumentCaptor<com.dev.backend.entity.DonMon> captor =
                ArgumentCaptor.forClass(com.dev.backend.entity.DonMon.class);
        verify(donMonRepository).save(captor.capture());
        assertThat(captor.getValue().getDatBan()).isSameAs(reservation);
        assertThat(captor.getValue().getBanAn()).isSameAs(table);
    }

    @Test
    void dineInCompletedReservation_isRejected() {
        DatBan reservation = seatedReservation("reservation-id", "table-id");
        reservation.setStatus(TableReservationStatus.COMPLETED);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DonMonResponse> result = service.placeOrder(
                request("reservation-id", "table-id"), "staff-id", true);

        assertThat(result.getCode()).isEqualTo(409);
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void dineInPaidReservation_isRejectedBeforeCreatingKot() {
        DatBan reservation = seatedReservation("reservation-id", "table-id");
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(hoaDonPhienBanService.isSessionSettled(reservation)).thenReturn(true);

        BaseResponse<DonMonResponse> result = service.placeOrder(
                request("reservation-id", "table-id"), "staff-id", true);

        assertThat(result.getCode()).isEqualTo(409);
        assertThat(result.getMsg()).isEqualTo("Phiên bàn đã thanh toán, không thể gọi thêm món.");
        verify(donMonRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(value = TableReservationStatus.class, names = {"CANCELLED", "NO_SHOW"})
    void dineInTerminalReservation_isRejected(TableReservationStatus status) {
        DatBan reservation = seatedReservation("reservation-id", "table-id");
        reservation.setStatus(status);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DonMonResponse> result = service.placeOrder(
                request("reservation-id", "table-id"), "staff-id", true);

        assertThat(result.getCode()).isEqualTo(409);
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void dineInCanCreateMultipleKotsForSameSession() {
        BanAn table = table("table-id");
        DatBan reservation = seatedReservation("reservation-id", "table-id");
        MonAn item = menuItem();
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("table-id")).thenReturn(Optional.of(table));
        when(monAnRepository.findById("menu-id")).thenReturn(Optional.of(item));
        when(donMonRepository.acquireOrderCodeLock(anyString(), anyInt())).thenReturn(1);
        when(donMonRepository.findMaxOrderCodeByPrefix(anyString())).thenReturn(null);
        when(donMonRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.placeOrder(request("reservation-id", "table-id"), "staff-id", true);
        service.placeOrder(request("reservation-id", "table-id"), "staff-id", true);

        ArgumentCaptor<com.dev.backend.entity.DonMon> captor =
                ArgumentCaptor.forClass(com.dev.backend.entity.DonMon.class);
        verify(donMonRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).allMatch(order -> order.getDatBan() == reservation);
    }

    @Test
    void roomServiceDoesNotRequireDatBanId() {
        DonMonRequest request = DonMonRequest.builder()
                .orderType(OrderType.ROOM_SERVICE)
                .items(java.util.List.of(DonMonItemRequest.builder()
                        .monAnId("menu-id")
                        .quantity(1)
                        .build()))
                .build();

        BaseResponse<DonMonResponse> result = service.placeOrder(request, "staff-id", false);

        assertThat(result.getCode()).isEqualTo(400);
        verify(datBanRepository, never()).findByIdForUpdate(anyString());
    }

    @Test
    void staffRoomServiceUsesVerifiedStayAndStoresDeliveryRoomInNote() {
        DatPhongRepository.RoomServiceStayInfo stay = mock(DatPhongRepository.RoomServiceStayInfo.class);
        DatPhongRepository.Module3BookingInfo booking = mock(DatPhongRepository.Module3BookingInfo.class);
        DatPhong datPhong = new DatPhong();
        MonAn item = menuItem();
        when(stay.getDatPhongId()).thenReturn("booking-id");
        when(stay.getRoomNumber()).thenReturn("201");
        when(stay.getContactName()).thenReturn("Nguyễn Minh Anh");
        when(stay.getContactPhone()).thenReturn("0901234567");
        when(stay.getCheckOutDate()).thenReturn(LocalDate.of(2026, 11, 15));
        when(booking.getId()).thenReturn("booking-id");
        when(datPhongRepository.findModule3RoomServiceStayByRoomId("room-201", "CHECKED_IN"))
                .thenReturn(Optional.of(stay));
        when(datPhongRepository.findModule3BookingInfoById("booking-id")).thenReturn(Optional.of(booking));
        when(entityManager.getReference(DatPhong.class, "booking-id")).thenReturn(datPhong);
        when(monAnRepository.findById("menu-id")).thenReturn(Optional.of(item));
        when(donMonRepository.acquireOrderCodeLock(anyString(), anyInt())).thenReturn(1);
        when(donMonRepository.findMaxOrderCodeByPrefix(anyString())).thenReturn(null);
        when(donMonRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        DonMonRequest request = DonMonRequest.builder()
                .orderType(OrderType.ROOM_SERVICE)
                .roomId("room-201")
                .chargeToRoom(true)
                .note("Ít cay")
                .items(java.util.List.of(DonMonItemRequest.builder().monAnId("menu-id").quantity(1).build()))
                .build();

        BaseResponse<DonMonResponse> result = service.placeOrder(request, "staff-id", true);

        assertThat(result.getCode()).isEqualTo(201);
        ArgumentCaptor<com.dev.backend.entity.DonMon> captor = ArgumentCaptor.forClass(com.dev.backend.entity.DonMon.class);
        verify(donMonRepository).save(captor.capture());
        assertThat(captor.getValue().getDatPhong()).isSameAs(datPhong);
        assertThat(captor.getValue().getNote()).isEqualTo("Giao phòng 201 | Ít cay");
        assertThat(captor.getValue().getChargeToRoom()).isTrue();
        assertThat(result.getData().getRoomContactName()).isEqualTo("Nguyễn Minh Anh");
        assertThat(result.getData().getRoomContactPhoneMasked()).isEqualTo("******4567");
        assertThat(result.getData().getRoomCheckOutDate()).isEqualTo(LocalDate.of(2026, 11, 15));
    }

    @Test
    void staffRoomServiceRejectsRoomWithoutActiveStay() {
        DonMonRequest request = DonMonRequest.builder()
                .orderType(OrderType.ROOM_SERVICE)
                .roomId("room-vacant")
                .items(java.util.List.of(DonMonItemRequest.builder().monAnId("menu-id").quantity(1).build()))
                .build();
        when(datPhongRepository.findModule3RoomServiceStayByRoomId("room-vacant", "CHECKED_IN"))
                .thenReturn(Optional.empty());

        BaseResponse<DonMonResponse> result = service.placeOrder(request, "staff-id", true);

        assertThat(result.getCode()).isEqualTo(400);
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void cancelPendingKot_requiresReasonAndPreservesRoomServiceNote() {
        com.dev.backend.entity.DonMon order = com.dev.backend.entity.DonMon.builder()
                .orderCode("KOT-TEST-001")
                .orderType(OrderType.ROOM_SERVICE)
                .status(OrderStatus.PENDING)
                .note("Giao phòng DGV-K5 | Ít cay")
                .totalAmount(BigDecimal.TEN)
                .build();
        order.setId("order-id");
        when(donMonRepository.findById("order-id")).thenReturn(Optional.of(order));
        when(donMonRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DonMonResponse> result = service.updateStatus(
                "order-id", OrderStatus.CANCELLED, "Khách đổi ý", "staff-id");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(order.getNote()).isEqualTo("Giao phòng DGV-K5 | Ít cay | Lý do hủy: Khách đổi ý");
        verify(donMonRepository).save(order);
    }

    @Test
    void cancelPendingKot_rejectsBlankReasonWithoutChangingStatusOrNote() {
        com.dev.backend.entity.DonMon order = com.dev.backend.entity.DonMon.builder()
                .status(OrderStatus.PENDING)
                .note("Giao phòng DGV-K5")
                .build();
        when(donMonRepository.findById("order-id")).thenReturn(Optional.of(order));

        BaseResponse<DonMonResponse> result = service.updateStatus(
                "order-id", OrderStatus.CANCELLED, "   ", "staff-id");

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getNote()).isEqualTo("Giao phòng DGV-K5");
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void cancelPendingKot_rejectsReasonWhenNoteWouldExceedColumnLimit() {
        com.dev.backend.entity.DonMon order = com.dev.backend.entity.DonMon.builder()
                .status(OrderStatus.PENDING)
                .note("x".repeat(285))
                .build();
        when(donMonRepository.findById("order-id")).thenReturn(Optional.of(order));

        BaseResponse<DonMonResponse> result = service.updateStatus(
                "order-id", OrderStatus.CANCELLED, "Khách đổi ý", "staff-id");

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(order.getNote()).hasSize(285);
        verify(donMonRepository, never()).save(any());
    }

    @Test
    void isReservationServingAt_handlesTheEntireCrossMidnightServiceWindow() {
        DatBan reservation = DatBan.builder()
                .reservationDate(LocalDate.of(2026, 10, 27))
                .slotStart(LocalTime.of(23, 57))
                .slotEnd(LocalTime.of(1, 57))
                .build();

        assertThat(DonMonServiceImpl.isReservationServingAt(
                reservation, LocalDateTime.of(2026, 10, 27, 23, 55))).isTrue();
        assertThat(DonMonServiceImpl.isReservationServingAt(
                reservation, LocalDateTime.of(2026, 10, 28, 0, 30))).isTrue();
        assertThat(DonMonServiceImpl.isReservationServingAt(
                reservation, LocalDateTime.of(2026, 10, 28, 1, 56))).isTrue();
        assertThat(DonMonServiceImpl.isReservationServingAt(
                reservation, LocalDateTime.of(2026, 10, 28, 2, 0))).isFalse();
    }

    @Test
    void isReservationServingAt_keepsTheSameDayServiceWindow() {
        DatBan reservation = DatBan.builder()
                .reservationDate(LocalDate.of(2026, 10, 27))
                .slotStart(LocalTime.of(18, 0))
                .slotEnd(LocalTime.of(20, 0))
                .build();

        assertThat(DonMonServiceImpl.isReservationServingAt(
                reservation, LocalDateTime.of(2026, 10, 27, 19, 59))).isTrue();
        assertThat(DonMonServiceImpl.isReservationServingAt(
                reservation, LocalDateTime.of(2026, 10, 27, 20, 0))).isFalse();
    }

    @Test
    void roomServiceStays_returnsEachVerifiedRoomOfOneCheckedInBooking() {
        DatPhongRepository.RoomServiceStayInfo firstStay = mock(DatPhongRepository.RoomServiceStayInfo.class);
        DatPhongRepository.RoomServiceStayInfo secondStay = mock(DatPhongRepository.RoomServiceStayInfo.class);
        when(firstStay.getRoomId()).thenReturn("room-dgv-k5");
        when(firstStay.getRoomNumber()).thenReturn("DGV-K5");
        when(firstStay.getBookingCode()).thenReturn("BK-TEST-001");
        when(firstStay.getContactName()).thenReturn("Nguyễn Minh Anh");
        when(firstStay.getContactPhone()).thenReturn("0901234567");
        when(firstStay.getCheckOutDate()).thenReturn(LocalDate.of(2026, 11, 15));
        when(secondStay.getRoomId()).thenReturn("room-dov-k9");
        when(secondStay.getRoomNumber()).thenReturn("DOV-K9");
        when(datPhongRepository.findModule3RoomServiceStays("CHECKED_IN"))
                .thenReturn(List.of(firstStay, secondStay));

        BaseResponse<List<com.dev.backend.dto.response.RoomServiceStayResponse>> result = service.getRoomServiceStays();

        assertThat(result.getData()).extracting("roomNumber").containsExactly("DGV-K5", "DOV-K9");
        assertThat(result.getData().getFirst().getBookingCode()).isEqualTo("BK-TEST-001");
        assertThat(result.getData().getFirst().getContactName()).isEqualTo("Nguyễn Minh Anh");
        assertThat(result.getData().getFirst().getContactPhoneMasked()).isEqualTo("******4567");
        assertThat(result.getData().getFirst().getCheckOutDate()).isEqualTo(LocalDate.of(2026, 11, 15));
    }

    @Test
    void staffRoomServiceCreatesIndependentKotsForEachVerifiedRoom() {
        DatPhongRepository.RoomServiceStayInfo firstStay = roomStay("booking-id", "DGV-K5");
        DatPhongRepository.RoomServiceStayInfo secondStay = roomStay("booking-id", "DOV-K9");
        DatPhongRepository.Module3BookingInfo booking = mock(DatPhongRepository.Module3BookingInfo.class);
        when(booking.getId()).thenReturn("booking-id");
        when(datPhongRepository.findModule3RoomServiceStayByRoomId("room-dgv-k5", "CHECKED_IN"))
                .thenReturn(Optional.of(firstStay));
        when(datPhongRepository.findModule3RoomServiceStayByRoomId("room-dov-k9", "CHECKED_IN"))
                .thenReturn(Optional.of(secondStay));
        when(datPhongRepository.findModule3BookingInfoById("booking-id")).thenReturn(Optional.of(booking));
        when(entityManager.getReference(DatPhong.class, "booking-id")).thenReturn(new DatPhong());
        when(monAnRepository.findById("menu-id")).thenReturn(Optional.of(menuItem()));
        when(donMonRepository.acquireOrderCodeLock(anyString(), anyInt())).thenReturn(1);
        when(donMonRepository.findMaxOrderCodeByPrefix(anyString())).thenReturn(null);
        when(donMonRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        service.placeOrder(roomServiceRequest("room-dgv-k5"), "staff-id", true);
        service.placeOrder(roomServiceRequest("room-dov-k9"), "staff-id", true);

        ArgumentCaptor<com.dev.backend.entity.DonMon> captor = ArgumentCaptor.forClass(com.dev.backend.entity.DonMon.class);
        verify(donMonRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(com.dev.backend.entity.DonMon::getNote)
                .containsExactly("Giao phòng DGV-K5", "Giao phòng DOV-K9");
    }

    @Test
    void myDiningOrders_returnsOnlyCustomerSafeFieldsForVerifiedOrders() {
        MonAn item = menuItem();
        ChiTietDonMon detail = ChiTietDonMon.builder()
                .monAn(item)
                .quantity(2)
                .unitPrice(BigDecimal.TEN)
                .note("Không hành")
                .build();
        com.dev.backend.entity.DonMon order = com.dev.backend.entity.DonMon.builder()
                .orderCode("KOT-261022-001")
                .orderType(OrderType.ROOM_SERVICE)
                .status(com.dev.backend.constant.enums.OrderStatus.PREPARING)
                .totalAmount(BigDecimal.valueOf(20))
                .note("Giao phòng 201")
                .orderedAt(LocalDateTime.of(2026, 10, 22, 10, 0))
                .items(java.util.List.of(detail))
                .build();
        order.setId("internal-order-id");
        when(donMonRepository.findMyDiningOrdersPage(anyString(), any()))
                .thenReturn(new PageImpl<>(java.util.List.of(order)));
        when(donMonRepository.findMyDiningOrdersWithDetails(java.util.List.of("internal-order-id")))
                .thenReturn(java.util.List.of(order));

        BaseResponse<org.springframework.data.domain.Page<com.dev.backend.dto.response.MyDiningOrderResponse>> result =
                service.getMyDiningOrders("customer-id", 0, 10);

        assertThat(result.getData().getContent()).singleElement().satisfies(response -> {
            assertThat(response.getOrderCode()).isEqualTo("KOT-261022-001");
            assertThat(response.getRoomNumber()).isEqualTo("201");
            assertThat(response.getItems()).singleElement().satisfies(orderItem -> {
                assertThat(orderItem.getMonAnName()).isEqualTo("Mon mau");
                assertThat(orderItem.getLineTotal()).isEqualByComparingTo("20");
            });
        });
    }

    private DonMonRequest request(String datBanId, String banAnId) {
        return DonMonRequest.builder()
                .orderType(OrderType.DINE_IN)
                .datBanId(datBanId)
                .banAnId(banAnId)
                .items(java.util.List.of(DonMonItemRequest.builder()
                        .monAnId("menu-id")
                        .quantity(1)
                        .build()))
                .build();
    }

    private DonMonRequest roomServiceRequest(String roomId) {
        return DonMonRequest.builder()
                .orderType(OrderType.ROOM_SERVICE)
                .roomId(roomId)
                .items(List.of(DonMonItemRequest.builder().monAnId("menu-id").quantity(1).build()))
                .build();
    }

    private DatPhongRepository.RoomServiceStayInfo roomStay(String datPhongId, String roomNumber) {
        DatPhongRepository.RoomServiceStayInfo stay = mock(DatPhongRepository.RoomServiceStayInfo.class);
        when(stay.getDatPhongId()).thenReturn(datPhongId);
        when(stay.getRoomNumber()).thenReturn(roomNumber);
        return stay;
    }

    private DatBan seatedReservation(String id, String tableId) {
        DatBan reservation = DatBan.builder()
                .reservationDate(LocalDate.now())
                .slotStart(LocalTime.now().minusMinutes(10))
                .slotEnd(LocalTime.now().plusHours(1))
                .partySize(2)
                .contactName("Khach")
                .status(TableReservationStatus.SEATED)
                .banAn(table(tableId))
                .build();
        reservation.setId(id);
        return reservation;
    }

    private BanAn table(String id) {
        BanAn table = BanAn.builder()
                .tableNumber("T01")
                .capacity(4)
                .isActive(true)
                .build();
        table.setId(id);
        return table;
    }

    private MonAn menuItem() {
        return MonAn.builder()
                .code("M001")
                .name("Mon mau")
                .price(BigDecimal.TEN)
                .isAvailable(true)
                .nhomMonAn(NhomMonAn.builder().name("Nhom").isActive(true).build())
                .build();
    }
}
