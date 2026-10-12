package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.MonAn;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DonMonRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoaDonPhienBanServiceImplTest {

    @Mock
    private DatBanRepository datBanRepository;

    @Mock
    private DonMonRepository donMonRepository;

    @InjectMocks
    private HoaDonPhienBanServiceImpl service;

    @Test
    void aggregatesMultipleKotsUsingSnapshotPrices() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        DonMon first = order("kot-1", "KOT-001", OrderStatus.PENDING,
                item("item-1", "menu-1", "Món 1", 2, "10.00"));
        DonMon second = order("kot-2", "KOT-002", OrderStatus.SERVED,
                item("item-2", "menu-2", "Món 2", 1, "25.50"));
        when(datBanRepository.findById("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1"))
                .thenReturn(List.of(first, second));

        BaseResponse<HoaDonPhienBanResponse> result = service.getInvoice("session-1");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getKots()).hasSize(2);
        assertThat(result.getData().getTotalAmount()).isEqualByComparingTo("45.50");
        assertThat(result.getData().getKots().get(0).getItems().get(0).getLineTotal())
                .isEqualByComparingTo("20.00");
    }

    @Test
    void usesOnlyRepositoryOrdersForRequestedSessionAndSupportsEmptyInvoice() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        when(datBanRepository.findById("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1"))
                .thenReturn(List.of());

        BaseResponse<HoaDonPhienBanResponse> result = service.getInvoice("session-1");

        assertThat(result.getCode()).isEqualTo(200);
        assertThat(result.getData().getKots()).isEmpty();
        assertThat(result.getData().getTotalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        verify(donMonRepository).findInvoiceOrdersByDatBanId("session-1");
    }

    @Test
    void rejectsMissingOrTerminalSession() {
        when(datBanRepository.findById("missing")).thenReturn(Optional.empty());
        assertThat(service.getInvoice("missing").getCode()).isEqualTo(404);

        when(datBanRepository.findById("cancelled"))
                .thenReturn(Optional.of(session("cancelled", TableReservationStatus.CANCELLED)));
        assertThat(service.getInvoice("cancelled").getCode()).isEqualTo(422);
    }

    private DatBan session(String id, TableReservationStatus status) {
        DatBan session = DatBan.builder()
                .reservationDate(LocalDate.now())
                .slotStart(LocalTime.of(12, 0))
                .slotEnd(LocalTime.of(14, 0))
                .partySize(2)
                .contactName("Khách")
                .status(status)
                .banAn(BanAn.builder().tableNumber("B01").zone("Khu A").build())
                .build();
        session.setId(id);
        return session;
    }

    private DonMon order(String id, String code, OrderStatus status, ChiTietDonMon item) {
        DonMon order = DonMon.builder()
                .orderCode(code)
                .orderType(OrderType.DINE_IN)
                .status(status)
                .items(List.of(item))
                .build();
        order.setId(id);
        item.setDonMon(order);
        return order;
    }

    private ChiTietDonMon item(String id, String menuId, String name,
                               int quantity, String unitPrice) {
        MonAn menu = MonAn.builder().name(name).build();
        menu.setId(menuId);
        ChiTietDonMon item = ChiTietDonMon.builder()
                .monAn(menu)
                .quantity(quantity)
                .unitPrice(new BigDecimal(unitPrice))
                .build();
        item.setId(id);
        return item;
    }
}
