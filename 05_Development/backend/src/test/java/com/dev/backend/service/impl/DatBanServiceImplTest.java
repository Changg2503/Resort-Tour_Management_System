package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.DatBan;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.HoaDonPhienBanService;
import jakarta.persistence.LockModeType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.jpa.repository.Lock;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatBanServiceImplTest {

    @Test
    void isSeatingAllowedAt_appliesThirtyMinuteWindowIncludingCrossMidnight() {
        DatBan reservation = DatBan.builder().reservationDate(LocalDate.of(2026, 10, 27))
                .slotStart(LocalTime.of(23, 57)).slotEnd(LocalTime.of(1, 57)).build();
        assertThat(DatBanServiceImpl.isSeatingAllowedAt(reservation, LocalDateTime.of(2026, 10, 27, 23, 26))).isFalse();
        assertThat(DatBanServiceImpl.isSeatingAllowedAt(reservation, LocalDateTime.of(2026, 10, 27, 23, 27))).isTrue();
        assertThat(DatBanServiceImpl.isSeatingAllowedAt(reservation, LocalDateTime.of(2026, 10, 28, 0, 30))).isTrue();
        assertThat(DatBanServiceImpl.isSeatingAllowedAt(reservation, LocalDateTime.of(2026, 10, 28, 1, 57))).isFalse();
    }

    @Mock
    private DatBanRepository datBanRepository;
    @Mock
    private BanAnRepository banAnRepository;
    @Mock
    private NguoiDungRepository nguoiDungRepository;
    @Mock
    private BookingEmailService bookingEmailService;
    @Mock
    private HoaDonPhienBanService hoaDonPhienBanService;

    @InjectMocks
    private DatBanServiceImpl service;

    @Test
    void createAnonymousReservation_assignsBestFitTableAndConfirmsImmediately() {
        BanAn bestFit = table("table-4", "T04", 4, true);
        BanAn larger = table("table-6", "T06", 6, true);
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of(bestFit, larger));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of());
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DatBanResponse> result = service.createReservation(
                validRequest(LocalTime.of(18, 0)), null, false);

        assertThat(result.getCode()).isEqualTo(201);
        assertThat(result.getData().getStatus()).isEqualTo(TableReservationStatus.CONFIRMED);
        assertThat(result.getData().getBanAnId()).isEqualTo("table-4");
        assertThat(result.getData().getContactEmail()).isEqualTo("guest@example.com");

        ArgumentCaptor<DatBan> saved = ArgumentCaptor.forClass(DatBan.class);
        verify(datBanRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getNguoiDung()).isNull();
        assertThat(saved.getValue().getBanAn()).isSameAs(bestFit);
        verify(bookingEmailService).guiEmailDatBanThanhCong(saved.getValue());
    }

    @Test
    void createReservation_skipsBestFitTableThatIsAlreadySeatedAndUsesNextCandidate() {
        BanAn seated = table("table-4", "T04", 4, true);
        BanAn available = table("table-6", "T06", 6, true);
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of(seated, available));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of("table-4"));
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DatBanResponse> result = service.createReservation(
                validRequest(LocalTime.of(18, 0)), null, false);

        assertThat(result.getData().getBanAnId()).isEqualTo("table-6");
        InOrder allocationOrder = inOrder(banAnRepository, datBanRepository);
        allocationOrder.verify(banAnRepository).findAllocationCandidatesForUpdate(3, "Sân vườn");
        allocationOrder.verify(datBanRepository).findOccupiedTableIds(any(), any(), any(), anyList());
    }

    @Test
    void createReservation_returnsConflictWhenNoCandidateMatchesActiveCapacityAndZone() {
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of());

        BaseResponse<DatBanResponse> result = service.createReservation(
                validRequest(LocalTime.of(18, 0)), null, false);

        assertThat(result.getCode()).isEqualTo(409);
        assertThat(result.getMsg()).contains("Không còn bàn đang hoạt động");
        verify(datBanRepository, never()).saveAndFlush(any());
    }

    @Test
    void createReservation_returnsConflictWhenAllCandidatesOverlap() {
        BanAn table = table("table-4", "T04", 4, true);
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of(table));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of("table-4"));

        BaseResponse<DatBanResponse> result = service.createReservation(
                validRequest(LocalTime.of(18, 0)), null, false);

        assertThat(result.getCode()).isEqualTo(409);
        verify(datBanRepository, never()).saveAndFlush(any());
    }

    @Test
    void createReservation_calculatesTwoHourSlotAcrossMidnight() {
        BanAn table = table("table-4", "T04", 4, true);
        DatBanRequest request = validRequest(LocalTime.of(23, 30));
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of(table));
        when(datBanRepository.findOccupiedTableIds(
                eq(request.getReservationDate()),
                eq(LocalTime.of(23, 30)),
                eq(LocalTime.of(1, 30)),
                anyList())).thenReturn(List.of());
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DatBanResponse> result = service.createReservation(request, null, false);

        assertThat(result.getData().getSlotEnd()).isEqualTo(LocalTime.of(1, 30));
    }

    @Test
    void createReservation_acceptsBlankOptionalEmailAndStoresNull() {
        BanAn table = table("table-4", "T04", 4, true);
        DatBanRequest request = validRequest(LocalTime.of(18, 0));
        request.setContactEmail("   ");
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of(table));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of());
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DatBanResponse> result = service.createReservation(request, null, false);

        assertThat(result.getCode()).isEqualTo(201);
        assertThat(result.getData().getContactEmail()).isNull();
    }

    @Test
    void datBanRequest_rejectsInvalidEmailButAcceptsBlankEmail() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        DatBanRequest request = validRequest(LocalTime.of(18, 0));
        request.setContactEmail("email-khong-hop-le");
        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getMessage().equals("Email liên hệ không hợp lệ"));

        request.setContactEmail("");
        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void datBanRequest_acceptsOnlyTenOrElevenDigitPhoneNumbers() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        DatBanRequest request = validRequest(LocalTime.of(18, 0));

        request.setContactPhone("0123456789");
        assertThat(validator.validate(request)).isEmpty();

        request.setContactPhone("01234567890");
        assertThat(validator.validate(request)).isEmpty();

        request.setContactPhone("012345678");
        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getMessage().equals("Số điện thoại phải gồm 10 hoặc 11 chữ số"));

        request.setContactPhone("012345678901");
        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getMessage().equals("Số điện thoại phải gồm 10 hoặc 11 chữ số"));

        request.setContactPhone("0123-456-789");
        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getMessage().equals("Số điện thoại phải gồm 10 hoặc 11 chữ số"));
    }

    @Test
    void createReservation_allowsStaffToOmitPhoneButKeepsItRequiredForCustomer() {
        BanAn table = table("table-4", "T04", 4, true);
        DatBanRequest request = validRequest(LocalTime.of(18, 0));
        request.setContactPhone("   ");
        request.setContactEmail("   ");
        when(banAnRepository.findAllocationCandidatesForUpdate(3, "Sân vườn"))
                .thenReturn(List.of(table));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of());
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DatBanResponse> staffResult = service.createReservation(request, "staff-id", true);
        BaseResponse<DatBanResponse> customerResult = service.createReservation(request, null, false);

        assertThat(staffResult.getCode()).isEqualTo(201);
        assertThat(staffResult.getData().getContactPhone()).isNull();
        ArgumentCaptor<DatBan> saved = ArgumentCaptor.forClass(DatBan.class);
        verify(datBanRepository).saveAndFlush(saved.capture());
        verifyNoInteractions(nguoiDungRepository);
        assertThat(saved.getValue().getNguoiDung()).isNull();
        assertThat(saved.getValue().getContactEmail()).isNull();
        assertThat(customerResult.getCode()).isEqualTo(400);
    }

    @Test
    void updateReservationStatus_allowsStaffFlowToCancelConfirmedWithReason() {
        DatBan reservation = reservation(TableReservationStatus.CONFIRMED, table("old", "T01", 4, true));
        reservation.setNote("Khách cần ghế trẻ em");
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(datBanRepository.save(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", TableReservationStatus.CANCELLED, "Khách đổi lịch");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus()).isEqualTo(TableReservationStatus.CANCELLED);
        assertThat(result.getData().getNote()).contains("Lý do hủy: Khách đổi lịch");
    }

    @Test
    void updateReservationStatus_rejectsCancellationWithoutReason() {
        DatBan reservation = reservation(TableReservationStatus.CONFIRMED, table("old", "T01", 4, true));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", TableReservationStatus.CANCELLED, "  ");

        assertThat(result.getCode()).isEqualTo(400);
        verify(datBanRepository, never()).save(any());
    }

    @Test
    void updateReservationStatus_allowsEarlySeatingWhenTheAssignedTableIsFree() {
        BanAn table = table("table-id", "T01", 4, true);
        DatBan reservation = reservationReadyForImmediateSeating(table);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("table-id")).thenReturn(Optional.of(table));
        when(datBanRepository.existsByBanAn_IdAndStatusAndIdNot(
                "table-id", TableReservationStatus.SEATED, "reservation-id")).thenReturn(false);
        when(datBanRepository.save(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", TableReservationStatus.SEATED, null);

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus()).isEqualTo(TableReservationStatus.SEATED);
    }

    @Test
    void updateReservationStatus_rejectsSeatingWhenAnotherGuestIsUsingTheTable() {
        BanAn table = table("table-id", "T01", 4, true);
        DatBan reservation = reservationReadyForImmediateSeating(table);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("table-id")).thenReturn(Optional.of(table));
        when(datBanRepository.existsByBanAn_IdAndStatusAndIdNot(
                "table-id", TableReservationStatus.SEATED, "reservation-id")).thenReturn(true);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", TableReservationStatus.SEATED, null);

        assertThat(result.getCode()).isEqualTo(409);
        verify(datBanRepository, never()).save(any());
    }

    @Test
    void updateReservationStatus_rejectsCompletionWhenSessionHasNotBeenSettled() {
        DatBan reservation = reservation(TableReservationStatus.SEATED, table("table-id", "T01", 4, true));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(hoaDonPhienBanService.canCompleteSession(reservation)).thenReturn(false);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", TableReservationStatus.COMPLETED, null);

        assertThat(result.getCode()).isEqualTo(422);
        assertThat(result.getMsg()).contains("thanh toán");
        assertThat(reservation.getStatus()).isEqualTo(TableReservationStatus.SEATED);
        verify(datBanRepository, never()).save(any());
    }

    @Test
    void updateReservationStatus_allowsCompletionWhenSessionHasBeenSettled() {
        DatBan reservation = reservation(TableReservationStatus.SEATED, table("table-id", "T01", 4, true));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(hoaDonPhienBanService.canCompleteSession(reservation)).thenReturn(true);
        when(datBanRepository.save(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", TableReservationStatus.COMPLETED, null);

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus()).isEqualTo(TableReservationStatus.COMPLETED);
        verify(datBanRepository).save(reservation);
    }

    @Test
    void changeTable_rejectsInactiveTable() {
        DatBan reservation = reservation(TableReservationStatus.CONFIRMED, table("old", "T01", 4, true));
        BanAn inactive = table("inactive", "T02", 6, false);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("inactive")).thenReturn(Optional.of(inactive));

        BaseResponse<DatBanResponse> inactiveResult = service.changeTable("reservation-id", "inactive");

        assertThat(inactiveResult.getCode()).isEqualTo(404);
        verify(datBanRepository, never()).saveAndFlush(any());
    }

    @Test
    void changeTable_rejectsTableWithInsufficientCapacity() {
        DatBan reservation = reservation(TableReservationStatus.CONFIRMED, table("old", "T01", 4, true));
        reservation.setPartySize(4);
        BanAn tooSmall = table("small", "T02", 2, true);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("small")).thenReturn(Optional.of(tooSmall));

        BaseResponse<DatBanResponse> result = service.changeTable("reservation-id", "small");

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(result.getMsg()).contains("Sức chứa");
        verify(datBanRepository, never()).saveAndFlush(any());
    }

    @Test
    void changeTable_rejectsOverlappingTable() {
        DatBan reservation = reservation(TableReservationStatus.CONFIRMED, table("old", "T01", 4, true));
        BanAn occupied = table("occupied", "T02", 4, true);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("occupied")).thenReturn(Optional.of(occupied));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of("occupied"));

        BaseResponse<DatBanResponse> result = service.changeTable("reservation-id", "occupied");

        assertThat(result.getCode()).isEqualTo(409);
        verify(datBanRepository, never()).saveAndFlush(any());
    }

    @Test
    void changeTable_assignsLockedAvailableTable() {
        DatBan reservation = reservation(TableReservationStatus.CONFIRMED, table("old", "T01", 4, true));
        BanAn newTable = table("new", "T02", 4, true);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("new")).thenReturn(Optional.of(newTable));
        when(datBanRepository.findOccupiedTableIds(any(), any(), any(), anyList()))
                .thenReturn(List.of());
        when(datBanRepository.saveAndFlush(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.changeTable("reservation-id", "new");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getBanAnId()).isEqualTo("new");
    }

    @Test
    void allocationRepositoryMethod_usesPessimisticWriteLockForConcurrentRequests() throws Exception {
        Method method = BanAnRepository.class.getMethod(
                "findAllocationCandidatesForUpdate", Integer.class, String.class);

        assertThat(method.getAnnotation(Lock.class).value()).isEqualTo(LockModeType.PESSIMISTIC_WRITE);
    }

    @Test
    void tableReservationEnum_doesNotContainPending() {
        assertThat(List.of(TableReservationStatus.values()))
                .containsExactly(
                        TableReservationStatus.CONFIRMED,
                        TableReservationStatus.SEATED,
                        TableReservationStatus.COMPLETED,
                        TableReservationStatus.CANCELLED,
                        TableReservationStatus.NO_SHOW);
    }

    private DatBanRequest validRequest(LocalTime start) {
        return DatBanRequest.builder()
                .preferredZone("Sân vườn")
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(start)
                .partySize(3)
                .contactName("Nguyễn Minh Anh")
                .contactPhone("0901234567")
                .contactEmail("Guest@Example.com")
                .note("Bàn yên tĩnh")
                .build();
    }

    private BanAn table(String id, String number, int capacity, boolean active) {
        BanAn table = BanAn.builder()
                .tableNumber(number)
                .capacity(capacity)
                .zone("Sân vườn")
                .isActive(active)
                .build();
        table.setId(id);
        return table;
    }

    private DatBan reservation(TableReservationStatus status, BanAn table) {
        DatBan reservation = DatBan.builder()
                .banAn(table)
                .preferredZone(table.getZone())
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(LocalTime.of(18, 0))
                .slotEnd(LocalTime.of(20, 0))
                .partySize(2)
                .contactName("Khách thử nghiệm")
                .contactPhone("0900000012")
                .status(status)
                .build();
        reservation.setId("reservation-id");
        return reservation;
    }

    private DatBan reservationReadyForImmediateSeating(BanAn table) {
        LocalDateTime now = LocalDateTime.now();
        DatBan reservation = DatBan.builder()
                .banAn(table)
                .preferredZone(table.getZone())
                .reservationDate(now.toLocalDate())
                .slotStart(now.toLocalTime().minusMinutes(1))
                .slotEnd(now.toLocalTime().plusHours(2))
                .partySize(2)
                .contactName("Khách thử nghiệm")
                .contactPhone("0900000012")
                .status(TableReservationStatus.CONFIRMED)
                .build();
        reservation.setId("reservation-id");
        return reservation;
    }
}
