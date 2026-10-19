package com.dev.backend.service.impl;

import com.dev.backend.dto.request.DatBanRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BanAnResponse;
import com.dev.backend.dto.response.DatBanResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.DatBan;
import com.dev.backend.repository.BanAnRepository;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.service.BanAnService;
import com.dev.backend.service.BookingEmailService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DatBanServiceImplTest {

    @Mock
    private DatBanRepository datBanRepository;

    @Mock
    private BanAnRepository banAnRepository;

    @Mock
    private NguoiDungRepository nguoiDungRepository;

    @Mock
    private BanAnService banAnService;

    @Mock
    private BookingEmailService bookingEmailService;

    @InjectMocks
    private DatBanServiceImpl service;

    @Test
    void getStaffReservations_mapsPendingReservationWithoutTable() {
        DatBan reservation = DatBan.builder()
                .preferredZone("Terrace")
                .reservationDate(LocalDate.now())
                .slotStart(LocalTime.of(18, 0))
                .slotEnd(LocalTime.of(20, 0))
                .partySize(2)
                .contactName("Khach cho xac nhan")
                .build();
        reservation.setStatus(com.dev.backend.constant.enums.TableReservationStatus.PENDING);

        when(datBanRepository.findStaffReservationsPage(
                any(LocalDate.class), isNull(), isNull(), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(reservation)));

        BaseResponse<org.springframework.data.domain.Page<DatBanResponse>> result = service.getStaffReservations(
                LocalDate.now(), null, null, PageRequest.of(0, 9));

        DatBanResponse response = result.getData().getContent().get(0);
        assertThat(response.getStatus()).isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.PENDING);
        assertThat(response.getBanAnId()).isNull();
        assertThat(response.getTableNumber()).isNull();
        assertThat(response.getPreferredZone()).isEqualTo("Terrace");
    }

    @Test
    void createReservation_keepsConfirmedFlowAndPreferredZone() {
        BanAn table = BanAn.builder()
                .tableNumber("T01")
                .capacity(4)
                .zone("Terrace")
                .isActive(true)
                .build();
        table.setId("table-id");

        when(banAnRepository.findById("table-id")).thenReturn(Optional.of(table));
        when(banAnService.isTableAvailable(eq("table-id"), any())).thenReturn(true);
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DatBanRequest request = DatBanRequest.builder()
                .banAnId("table-id")
                .preferredZone("Terrace")
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(LocalTime.of(18, 0))
                .partySize(2)
                .contactName("Khach demo")
                .build();

        BaseResponse<DatBanResponse> result = service.createReservation(request, null);

        assertThat(result.getCode()).isEqualTo(201);
        assertThat(result.getData().getStatus()).isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED);
        assertThat(result.getData().getPreferredZone()).isEqualTo("Terrace");

        ArgumentCaptor<DatBan> saved = ArgumentCaptor.forClass(DatBan.class);
        verify(datBanRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getBanAn()).isSameAs(table);
        assertThat(saved.getValue().getPreferredZone()).isEqualTo("Terrace");
    }

    @Test
    void createGuestReservation_createsPendingWithoutTable() {
        when(banAnService.getAvailableTables(any()))
                .thenReturn(BaseResponse.success(List.of(BanAnResponse.builder()
                        .id("available-table")
                        .tableNumber("T01")
                        .capacity(4)
                        .zone("Terrace")
                        .isActive(true)
                        .build())));
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        DatBanRequest request = DatBanRequest.builder()
                .preferredZone("Terrace")
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(LocalTime.of(18, 0))
                .partySize(2)
                .contactName("Khach cho xac nhan")
                .contactPhone("0901234567")
                .build();

        BaseResponse<DatBanResponse> result = service.createReservation(request, "guest-id", false);

        assertThat(result.getCode()).isEqualTo(201);
        assertThat(result.getData().getStatus()).isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.PENDING);
        assertThat(result.getData().getBanAnId()).isNull();
        assertThat(result.getData().getPreferredZone()).isEqualTo("Terrace");

        ArgumentCaptor<DatBan> saved = ArgumentCaptor.forClass(DatBan.class);
        verify(datBanRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getBanAn()).isNull();
        assertThat(saved.getValue().getStatus()).isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.PENDING);
    }

    @Test
    void confirmReservation_assignsAvailableTableAndMovesPendingToConfirmed() {
        DatBan reservation = DatBan.builder()
                .preferredZone("Terrace")
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(LocalTime.of(18, 0))
                .slotEnd(LocalTime.of(20, 0))
                .partySize(2)
                .contactName("Khach cho xac nhan")
                .build();
        reservation.setId("reservation-id");
        reservation.setStatus(com.dev.backend.constant.enums.TableReservationStatus.PENDING);

        BanAn table = BanAn.builder()
                .tableNumber("T02")
                .capacity(4)
                .zone("Terrace")
                .isActive(true)
                .build();
        table.setId("table-id");

        when(datBanRepository.findById("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("table-id")).thenReturn(Optional.of(table));
        when(banAnService.isTableAvailable(eq("table-id"), any())).thenReturn(true);
        when(datBanRepository.saveAndFlush(any(DatBan.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BaseResponse<DatBanResponse> result = service.confirmReservation("reservation-id", "table-id");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus()).isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED);
        assertThat(result.getData().getBanAnId()).isEqualTo("table-id");
        verify(datBanRepository).saveAndFlush(reservation);
        assertThat(reservation.getBanAn()).isSameAs(table);
        verify(bookingEmailService).guiEmailDatBanThanhCong(reservation);
    }

    @Test
    void confirmReservation_doesNotChangePendingWhenTableIsOccupied() {
        DatBan reservation = DatBan.builder()
                .preferredZone("Terrace")
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(LocalTime.of(18, 0))
                .slotEnd(LocalTime.of(20, 0))
                .partySize(2)
                .contactName("Khach cho xac nhan")
                .build();
        reservation.setStatus(com.dev.backend.constant.enums.TableReservationStatus.PENDING);
        BanAn table = BanAn.builder().tableNumber("T02").capacity(4).isActive(true).build();
        table.setId("table-id");

        when(datBanRepository.findById("reservation-id")).thenReturn(Optional.of(reservation));
        when(banAnRepository.findByIdForUpdate("table-id")).thenReturn(Optional.of(table));
        when(banAnService.isTableAvailable(eq("table-id"), any())).thenReturn(false);

        BaseResponse<DatBanResponse> result = service.confirmReservation("reservation-id", "table-id");

        assertThat(result.getCode()).isEqualTo(409);
        assertThat(reservation.getStatus()).isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.PENDING);
        assertThat(reservation.getBanAn()).isNull();
    }

    @Test
    void updateReservationStatus_doesNotAllowPendingToJumpToSeated() {
        DatBan reservation = DatBan.builder()
                .reservationDate(LocalDate.now().plusDays(1))
                .slotStart(LocalTime.of(18, 0))
                .slotEnd(LocalTime.of(20, 0))
                .partySize(2)
                .contactName("Khach cho xac nhan")
                .build();
        reservation.setStatus(com.dev.backend.constant.enums.TableReservationStatus.PENDING);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id", com.dev.backend.constant.enums.TableReservationStatus.SEATED, null);

        assertThat(result.getCode()).isEqualTo(422);
        verify(datBanRepository, org.mockito.Mockito.never()).save(any(DatBan.class));
    }

    @Test
    void updateReservationStatus_cancelsPendingAndStoresReasonInExistingNote() {
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.PENDING,
                LocalDate.now().plusDays(1),
                LocalTime.of(18, 0));
        reservation.setNote("Khách cần ghế trẻ em");
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(datBanRepository.save(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id",
                com.dev.backend.constant.enums.TableReservationStatus.CANCELLED,
                "Hết bàn");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus())
                .isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.CANCELLED);
        assertThat(result.getData().getNote()).contains("Khách cần ghế trẻ em", "Lý do hủy: Hết bàn");
        verify(datBanRepository).save(reservation);
    }

    @Test
    void updateReservationStatus_requiresReasonWhenCancellingPending() {
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.PENDING,
                LocalDate.now().plusDays(1),
                LocalTime.of(18, 0));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id",
                com.dev.backend.constant.enums.TableReservationStatus.CANCELLED,
                "  ");

        assertThat(result.getCode()).isEqualTo(400);
        assertThat(result.getMsg()).isEqualTo("Lý do hủy đặt bàn không được để trống");
        verify(datBanRepository, org.mockito.Mockito.never()).save(any(DatBan.class));
    }

    @Test
    void updateReservationStatus_rejectsCancellingConfirmedReservation() {
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                LocalDate.now().plusDays(1),
                LocalTime.of(18, 0));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id",
                com.dev.backend.constant.enums.TableReservationStatus.CANCELLED,
                "Hết bàn");

        assertThat(result.getCode()).isEqualTo(422);
        assertThat(result.getMsg()).isEqualTo("Đặt bàn đã xác nhận không thể hủy");
        verify(datBanRepository, org.mockito.Mockito.never()).save(any(DatBan.class));
    }

    @Test
    void cancelReservation_rejectsConfirmedReservation() {
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                LocalDate.now().plusDays(1),
                LocalTime.of(18, 0));
        when(datBanRepository.findById("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DatBanResponse> result = service.cancelReservation("reservation-id", null);

        assertThat(result.getCode()).isEqualTo(422);
        verify(datBanRepository, org.mockito.Mockito.never()).save(any(DatBan.class));
    }

    @Test
    void updateReservationStatus_allowsNoShowAfterThirtyMinutes() {
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                LocalDate.now().minusDays(1),
                LocalTime.of(18, 0));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(datBanRepository.save(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id",
                com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW,
                null);

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus())
                .isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW);
        verify(datBanRepository).save(reservation);
    }

    @Test
    void updateReservationStatus_rejectsNoShowBeforeThirtyMinutes() {
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                LocalDate.now().plusDays(1),
                LocalTime.of(18, 0));
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id",
                com.dev.backend.constant.enums.TableReservationStatus.NO_SHOW,
                null);

        assertThat(result.getCode()).isEqualTo(422);
        verify(datBanRepository, org.mockito.Mockito.never()).save(any(DatBan.class));
    }

    @Test
    void updateReservationStatus_keepsConfirmedToSeatedFlow() {
        LocalTime currentTime = LocalTime.now().withSecond(0).withNano(0);
        DatBan reservation = reservationWithStatus(
                com.dev.backend.constant.enums.TableReservationStatus.CONFIRMED,
                LocalDate.now(),
                currentTime);
        when(datBanRepository.findByIdForUpdate("reservation-id")).thenReturn(Optional.of(reservation));
        when(datBanRepository.save(reservation)).thenReturn(reservation);

        BaseResponse<DatBanResponse> result = service.updateReservationStatus(
                "reservation-id",
                com.dev.backend.constant.enums.TableReservationStatus.SEATED,
                null);

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getStatus())
                .isEqualTo(com.dev.backend.constant.enums.TableReservationStatus.SEATED);
        verify(datBanRepository).save(reservation);
    }

    private DatBan reservationWithStatus(
            com.dev.backend.constant.enums.TableReservationStatus status,
            LocalDate reservationDate,
            LocalTime slotStart) {
        DatBan reservation = DatBan.builder()
                .reservationDate(reservationDate)
                .slotStart(slotStart)
                .slotEnd(slotStart.plusHours(2))
                .partySize(2)
                .contactName("Khách thử nghiệm")
                .status(status)
                .build();
        reservation.setId("reservation-id");
        return reservation;
    }
}
