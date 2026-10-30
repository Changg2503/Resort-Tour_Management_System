package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.InvoiceStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.OrderType;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.SessionPaymentStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.HoaDonPhienBanResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.BanAn;
import com.dev.backend.entity.ChiTietDonMon;
import com.dev.backend.entity.DatBan;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DonMon;
import com.dev.backend.entity.MonAn;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.repository.DonMonRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.ThanhToanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.payment.ThanhToanFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HoaDonPhienBanServiceImplTest {

    @Mock
    private DatBanRepository datBanRepository;

    @Mock
    private DonMonRepository donMonRepository;

    @Mock
    private ThanhToanRepository thanhToanRepository;

    @Mock
    private GiaoDichSoKhachRepository giaoDichSoKhachRepository;

    @Mock
    private ThanhToanFactory thanhToanFactory;

    @Mock
    private FolioService folioService;

    @Mock
    private AuditLogService auditLogService;

    @Mock
    private com.dev.backend.repository.DatPhongRepository datPhongRepository;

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
        assertThat(result.getData().getPaymentStatus()).isEqualTo(SessionPaymentStatus.UNPAID);
        assertThat(result.getData().getOutstandingAmount()).isEqualByComparingTo("45.50");
        assertThat(result.getData().getStatus()).isEqualTo(InvoiceStatus.ISSUED);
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
        assertThat(result.getData().getStatus()).isEqualTo(InvoiceStatus.DRAFT);
        verify(donMonRepository).findInvoiceOrdersByDatBanId("session-1");
    }

    @Test
    void emptySessionIsNotConsideredSettled() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of());

        assertThat(service.isSessionSettled(session)).isFalse();
        assertThat(service.canCompleteSession(session)).isTrue();
    }

    @Test
    void sessionWithOnlyCancelledKotsCanBeCompletedWithoutPayment() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1"))
                .thenReturn(List.of(order("kot-1", "KOT-001", OrderStatus.CANCELLED,
                        item("item-1", "menu-1", "Món đã hủy", 1, "100000"))));

        assertThat(service.canCompleteSession(session)).isTrue();
    }

    @Test
    void sessionWithValidZeroAmountKotCanBeCompletedWithoutPayment() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1"))
                .thenReturn(List.of(order("kot-1", "KOT-001", OrderStatus.SERVED,
                        item("item-1", "menu-1", "Món 0 đồng", 1, "0"))));

        assertThat(service.canCompleteSession(session)).isTrue();
    }

    @Test
    void roomChargedSessionCanBeCompleted() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        DonMon kot = defaultOrder();
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(kot));
        when(giaoDichSoKhachRepository.findSourceRefIds(SourceRefType.FOOD_ORDER, List.of("kot-1")))
                .thenReturn(List.of("kot-1"));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1")).thenReturn(List.of());

        assertThat(service.canCompleteSession(session)).isTrue();
    }

    @Test
    void rejectsMissingOrTerminalSession() {
        when(datBanRepository.findById("missing")).thenReturn(Optional.empty());
        assertThat(service.getInvoice("missing").getCode()).isEqualTo(404);

        when(datBanRepository.findById("cancelled"))
                .thenReturn(Optional.of(session("cancelled", TableReservationStatus.CANCELLED)));
        assertThat(service.getInvoice("cancelled").getCode()).isEqualTo(422);
    }

    @Test
    void invoiceShowsPaidStateFromSucceededPayment() {
        DatBan session = session("session-1", TableReservationStatus.COMPLETED);
        when(datBanRepository.findById("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(defaultOrder()));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(payment("PNPAID001", PaymentMethod.CARD, PaymentStatus.SUCCEEDED, "535000")));

        HoaDonPhienBanResponse invoice = service.getInvoice("session-1").getData();

        assertThat(invoice.getPaymentStatus()).isEqualTo(SessionPaymentStatus.PAID);
        assertThat(invoice.getStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(invoice.getPaidMethod()).isEqualTo(PaymentMethod.CARD);
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("535000");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(invoice.isChargeToRoomAvailable()).isFalse();
    }

    @Test
    void cashPaymentRecordsSucceededPaymentKeepsSessionSeatedAndAudits() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        DonMon kot = defaultOrder();
        ThanhToan paid = payment("PNCASH001", PaymentMethod.CASH, PaymentStatus.SUCCEEDED, "535000");
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(kot));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(), List.of(paid));
        when(thanhToanFactory.ghiNhanThuPhienBan(kot, PaymentMethod.CASH, new BigDecimal("535000.00")))
                .thenReturn(paid);

        HoaDonPhienBanResponse invoice = service.thanhToan("session-1", PaymentMethod.CASH, "staff-1").getData();

        assertThat(session.getStatus()).isEqualTo(TableReservationStatus.SEATED);
        verify(datBanRepository, never()).save(session);
        verify(auditLogService).log(eq(AuditAction.PAYMENT_COUNTER_CONFIRMED), eq("DAT_BAN"), eq("session-1"),
                contains("method=CASH"));
        assertThat(invoice.getPaymentStatus()).isEqualTo(SessionPaymentStatus.PAID);
        assertThat(invoice.getPaidMethod()).isEqualTo(PaymentMethod.CASH);
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void rejectsSecondPaymentWhenAlreadyPaid() {
        DatBan session = session("session-1", TableReservationStatus.COMPLETED);
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(defaultOrder()));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(payment("PNPAID001", PaymentMethod.CASH, PaymentStatus.SUCCEEDED, "535000")));

        assertThatThrownBy(() -> service.thanhToan("session-1", PaymentMethod.CARD, "staff-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(thanhToanFactory, never()).ghiNhanThuPhienBan(any(), any(), any());
    }

    @Test
    void rejectsEmptySessionUnsupportedMethodAndUnpayableStatus() {
        assertThatThrownBy(() -> service.thanhToan("session-1", PaymentMethod.VNPAY, "staff-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        when(datBanRepository.findByIdForUpdate("confirmed"))
                .thenReturn(Optional.of(session("confirmed", TableReservationStatus.CONFIRMED)));
        assertThatThrownBy(() -> service.thanhToan("confirmed", PaymentMethod.CASH, "staff-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));

        when(datBanRepository.findByIdForUpdate("empty"))
                .thenReturn(Optional.of(session("empty", TableReservationStatus.SEATED)));
        when(donMonRepository.findInvoiceOrdersByDatBanId("empty")).thenReturn(List.of());
        assertThatThrownBy(() -> service.thanhToan("empty", PaymentMethod.CASH, "staff-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
    }

    @Test
    void bankTransferCreatesVietQrAndKeepsSessionOpen() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        DonMon kot = defaultOrder();
        ThanhToan pending = payment("PNQR0001", PaymentMethod.BANK_TRANSFER, PaymentStatus.INITIATED, "535000");
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(kot));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(), List.of(pending));
        when(thanhToanFactory.toResponse(pending)).thenReturn(qr(pending, LocalDateTime.now().plusMinutes(10)));

        HoaDonPhienBanResponse invoice = service.thanhToan("session-1", PaymentMethod.BANK_TRANSFER, "staff-1").getData();

        verify(thanhToanFactory).taoChoPhienBan(kot, new BigDecimal("535000.00"));
        assertThat(session.getStatus()).isEqualTo(TableReservationStatus.SEATED);
        assertThat(invoice.getPaymentStatus()).isEqualTo(SessionPaymentStatus.PENDING_TRANSFER);
        assertThat(invoice.getPendingPayment().getPaymentCode()).isEqualTo("PNQR0001");
    }

    @Test
    void bankTransferReusesValidPendingQr() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        ThanhToan pending = payment("PNQR0001", PaymentMethod.BANK_TRANSFER, PaymentStatus.INITIATED, "535000");
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(defaultOrder()));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(pending));
        when(thanhToanFactory.toResponse(pending)).thenReturn(qr(pending, LocalDateTime.now().plusMinutes(10)));
        when(thanhToanFactory.soTienCanThu(any())).thenReturn(new BigDecimal("535000"));

        service.thanhToan("session-1", PaymentMethod.BANK_TRANSFER, "staff-1");

        verify(thanhToanFactory, never()).taoChoPhienBan(any(), any());
        assertThat(pending.getStatus()).isEqualTo(PaymentStatus.INITIATED);
    }

    @Test
    void counterPaymentCancelsPendingQrFirst() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        DonMon kot = defaultOrder();
        ThanhToan pending = payment("PNQR0001", PaymentMethod.BANK_TRANSFER, PaymentStatus.INITIATED, "535000");
        ThanhToan paid = payment("PNCARD01", PaymentMethod.CARD, PaymentStatus.SUCCEEDED, "535000");
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(kot));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(pending), List.of(paid, pending));
        when(thanhToanRepository.lockByPaymentCode("PNQR0001")).thenReturn(Optional.of(pending));
        when(thanhToanFactory.ghiNhanThuPhienBan(kot, PaymentMethod.CARD, new BigDecimal("535000.00")))
                .thenReturn(paid);

        HoaDonPhienBanResponse invoice = service.thanhToan("session-1", PaymentMethod.CARD, "staff-1").getData();

        assertThat(pending.getStatus()).isEqualTo(PaymentStatus.FAILED);
        verify(thanhToanRepository).save(pending);
        assertThat(invoice.getPaymentStatus()).isEqualTo(SessionPaymentStatus.PAID);
        assertThat(invoice.getPendingPayment()).isNull();
    }

    @Test
    void counterPaymentStopsWhenTransferJustSucceeded() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        ThanhToan pending = payment("PNQR0001", PaymentMethod.BANK_TRANSFER, PaymentStatus.INITIATED, "535000");
        ThanhToan lockedLatest = payment("PNQR0001", PaymentMethod.BANK_TRANSFER, PaymentStatus.SUCCEEDED, "535000");
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(defaultOrder()));
        when(thanhToanRepository.findByPaymentScopeAndDonMon_DatBan_IdOrderByCreatedAtDesc(
                PaymentScope.FNB_DIRECT, "session-1"))
                .thenReturn(List.of(pending));
        when(thanhToanRepository.lockByPaymentCode("PNQR0001")).thenReturn(Optional.of(lockedLatest));

        assertThatThrownBy(() -> service.thanhToan("session-1", PaymentMethod.CASH, "staff-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        verify(thanhToanFactory, never()).ghiNhanThuPhienBan(any(), any(), any());
    }

    @Test
    void chargeToRoomPostsEachKotToFolioAndKeepsSessionSeated() {
        DatPhong stay = stay(BookingStatus.CHECKED_IN);
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        session.setDatPhong(stay);
        DonMon first = order("kot-1", "KOT-001", OrderStatus.SERVED, item("item-1", "menu-1", "Món 1", 2, "100000"));
        DonMon second = order("kot-2", "KOT-002", OrderStatus.SERVED, item("item-2", "menu-2", "Món 2", 1, "50000"));
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(first, second));
        when(giaoDichSoKhachRepository.findSourceRefIds(SourceRefType.FOOD_ORDER, List.of("kot-1", "kot-2")))
                .thenReturn(List.of(), List.of("kot-1", "kot-2"));
        when(folioService.autoCreateFolioForCheckedInBooking(stay))
                .thenReturn(FolioResponse.builder().id("folio-1").folioNumber("FOL-BK001").build());

        HoaDonPhienBanResponse invoice = service.ghiNoPhong("session-1", "staff-1").getData();

        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq("FNB"), eq("DEBIT"),
                eq(new BigDecimal("200000")), anyString(), eq("FOOD_ORDER"), eq("kot-1"), any(), eq("staff-1"));
        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq("FNB"), eq("DEBIT"),
                eq(new BigDecimal("50000")), anyString(), eq("FOOD_ORDER"), eq("kot-2"), any(), eq("staff-1"));
        assertThat(first.getChargeToRoom()).isTrue();
        assertThat(second.getDatPhong()).isSameAs(stay);
        assertThat(session.getStatus()).isEqualTo(TableReservationStatus.SEATED);
        verify(datBanRepository, never()).save(session);
        verify(auditLogService).log(eq(AuditAction.FNB_SESSION_CHARGED_TO_ROOM), eq("DAT_BAN"), eq("session-1"),
                contains("amount=250000"));
        assertThat(invoice.getPaymentStatus()).isEqualTo(SessionPaymentStatus.CHARGED_TO_ROOM);
        assertThat(invoice.getRoomChargedAmount()).isEqualByComparingTo("250000");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void chargeToRoomRequiresCheckedInGuest() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        session.setDatPhong(stay(BookingStatus.CHECKED_OUT));
        when(datBanRepository.findByIdForUpdate("session-1")).thenReturn(Optional.of(session));
        when(donMonRepository.findInvoiceOrdersByDatBanId("session-1")).thenReturn(List.of(defaultOrder()));

        assertThatThrownBy(() -> service.ghiNoPhong("session-1", "staff-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(ex -> assertThat(((CommonException) ex).getHttpStatus())
                        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(folioService, never()).autoCreateFolioForCheckedInBooking(any());
    }

    @Test
    void confirmedTransferKeepsSessionSeated() {
        DatBan session = session("session-1", TableReservationStatus.SEATED);
        DonMon kot = defaultOrder();
        kot.setDatBan(session);
        ThanhToan transfer = payment("PNQR0001", PaymentMethod.BANK_TRANSFER, PaymentStatus.SUCCEEDED, "535000");
        transfer.setDonMon(kot);

        service.xacNhanDaThanhToan(transfer);

        assertThat(session.getStatus()).isEqualTo(TableReservationStatus.SEATED);
        verify(datBanRepository, never()).save(session);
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

    private DatPhong stay(BookingStatus status) {
        DatPhong stay = DatPhong.builder().bookingCode("BK001").status(status).build();
        stay.setId("stay-1");
        return stay;
    }

    private DonMon defaultOrder() {
        return order("kot-1", "KOT-001", OrderStatus.PENDING,
                item("item-1", "menu-1", "Bò tái chanh", 1, "535000.00"));
    }

    private DonMon order(String id, String code, OrderStatus status, ChiTietDonMon item) {
        DonMon order = DonMon.builder()
                .orderCode(code)
                .orderType(OrderType.DINE_IN)
                .status(status)
                .items(new ArrayList<>(List.of(item)))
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

    private ThanhToan payment(String code, PaymentMethod method, PaymentStatus status, String amount) {
        ThanhToan payment = ThanhToan.builder()
                .paymentCode(code)
                .paymentScope(PaymentScope.FNB_DIRECT)
                .method(method)
                .status(status)
                .amount(new BigDecimal(amount))
                .paidAt(status == PaymentStatus.SUCCEEDED ? LocalDateTime.now() : null)
                .createdAt(LocalDateTime.now())
                .build();
        payment.setId("tt-" + code);
        return payment;
    }

    private ThanhToanResponse qr(ThanhToan payment, LocalDateTime expiresAt) {
        return ThanhToanResponse.builder()
                .paymentCode(payment.getPaymentCode())
                .scope(PaymentScope.FNB_DIRECT)
                .status(payment.getStatus())
                .amount(payment.getAmount())
                .expiresAt(expiresAt)
                .build();
    }
}
