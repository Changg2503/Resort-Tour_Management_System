package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.SourceRefType;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.dto.request.FolioPostChargeRequest;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.GiaoDichSoKhach;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Phong;
import com.dev.backend.entity.SoKhach;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.GiaoDichSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.SoKhachRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC20 Hóa đơn tổng hợp (Master Folio) · UC21 Quyết toán — Module 5
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-19 (quyết toán dứt điểm dư nợ), folio append-only
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FolioServiceImplTest {

    @Mock private SoKhachRepository soKhachRepository;
    @Mock private GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock private DatPhongRepository datPhongRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;

    @InjectMocks private FolioServiceImpl service;

    private DatPhong datPhong;

    @BeforeEach
    void setUp() {
        datPhong = DatPhong.builder().bookingCode("BK-DEMO-004").contactName("Khách A")
                .status(BookingStatus.CHECKED_IN)
                .estimatedTotal(new BigDecimal("6500000")).depositAmount(new BigDecimal("2000000")).build();
        datPhong.setId("dp-12345678-abcd");
        when(soKhachRepository.save(any(SoKhach.class))).thenAnswer(inv -> {
            SoKhach sk = inv.getArgument(0);
            if (sk.getId() == null) sk.setId("folio-new");
            return sk;
        });
        when(soKhachRepository.findById("folio-new")).thenReturn(Optional.empty());
    }

    // ───────────────────────── Mở folio ─────────────────────────

    @Test
    void moFolio_daCoFolio_traFolioCuKhongGhiThem() {
        SoKhach cu = folio("folio-1", OpenClosedStatus.OPEN);
        when(soKhachRepository.findByDatPhong_Id(datPhong.getId())).thenReturn(Optional.of(cu));

        FolioResponse res = service.autoCreateFolioForCheckedInBooking(datPhong);

        assertThat(res.getId()).isEqualTo("folio-1");
        verify(soKhachRepository, never()).save(any());
        verify(giaoDichSoKhachRepository, never()).insertFolioTransaction(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void moFolio_moi_soFolioDoiTienToBKThanhFO_ghiNoTienPhongVaGhiCoTienCoc() {
        FolioResponse res = service.autoCreateFolioForCheckedInBooking(datPhong);

        assertThat(res.getFolioNumber()).isEqualTo("FO-DEMO-004");
        assertThat(res.getStatus()).isEqualTo(OpenClosedStatus.OPEN);
        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-new"), eq("ROOM"), eq("DEBIT"),
                eq(new BigDecimal("6500000")), anyString(), eq("ROOM_NIGHT"), eq(datPhong.getId()), any(), any());
        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-new"), eq("PAYMENT"), eq("CREDIT"),
                eq(new BigDecimal("2000000")), anyString(), eq("PAYMENT"), eq(datPhong.getId()), any(), any());
    }

    @Test
    void moFolio_khongCoTienPhongVaTienCoc_khongGhiGiaoDichNao() {
        datPhong.setEstimatedTotal(BigDecimal.ZERO);
        datPhong.setDepositAmount(null);

        service.autoCreateFolioForCheckedInBooking(datPhong);

        verify(giaoDichSoKhachRepository, never()).insertFolioTransaction(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void moFolio_maBookingDai_soFolioCatToiDa20KyTu() {
        datPhong.setBookingCode("BK-ABCDEFGHIJKLMNOPQRSTUVWXYZ");

        FolioResponse res = service.autoCreateFolioForCheckedInBooking(datPhong);

        assertThat(res.getFolioNumber()).hasSize(20).startsWith("FO-ABCDEF");
    }

    @Test
    void moFolio_khongCoMaBooking_dungTienToIdDatPhong() {
        datPhong.setBookingCode(null);

        assertThat(service.autoCreateFolioForCheckedInBooking(datPhong).getFolioNumber()).isEqualTo("FO-dp-12345");
    }

    @Test
    void moFolio_datPhongNull_traNull() {
        assertThat(service.autoCreateFolioForCheckedInBooking(null)).isNull();
    }

    // ───────────────────────── Ghi nợ ─────────────────────────

    @Test
    void ghiNo_folioDaDong_biTuChoi() {
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio("folio-1", OpenClosedStatus.CLOSED)));

        assertThatThrownBy(() -> service.ghiNoFolio("folio-1", charge(TransactionType.FNB, "100000"), null))
                .isInstanceOf(CommonException.class).hasMessageContaining("đã đóng");
        verify(giaoDichSoKhachRepository, never()).insertFolioTransaction(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({"FNB, FOOD_ORDER", "TOUR, TOUR_BOOKING", "PAYMENT, PAYMENT", "SERVICE_CHARGE, MANUAL", "ADJUSTMENT, MANUAL"})
    void ghiNo_loaiGiaoDich_anhXaDungNguonThamChieu(TransactionType type, SourceRefType expected) {
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio("folio-1", OpenClosedStatus.OPEN)));

        service.ghiNoFolio("folio-1", charge(type, "50000"), null);

        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq(type.name()), eq("DEBIT"),
                eq(new BigDecimal("50000")), eq("Phí dịch vụ"), eq(expected.name()), eq(null), any(), eq(null));
    }

    @Test
    void ghiNo_ghiNhanNguoiThaoTacTheoEmailDangNhap() {
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio("folio-1", OpenClosedStatus.OPEN)));
        NguoiDung leTan = NguoiDung.builder().email("letan@test.vn").build();
        leTan.setId("staff-1");
        when(nguoiDungRepository.findByEmail("letan@test.vn")).thenReturn(Optional.of(leTan));

        service.ghiNoFolio("folio-1", charge(TransactionType.SERVICE_CHARGE, "20000"), "letan@test.vn");

        verify(giaoDichSoKhachRepository).insertFolioTransaction(any(), any(), any(), any(), any(), any(), any(), any(), eq("staff-1"));
    }

    // ───────────────────────── Quyết toán ─────────────────────────

    @Test
    void quyetToan_folioDaDong_biTuChoi() {
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio("folio-1", OpenClosedStatus.CLOSED)));

        assertThatThrownBy(() -> service.thanhToanQuyetToanFolio("folio-1", null)).isInstanceOf(CommonException.class);
    }

    @Test
    void quyetToan_conDuNo_ghiCoDungSoDuRoiDongFolio() {
        SoKhach sk = folio("folio-1", OpenClosedStatus.OPEN);
        sk.getTransactions().add(tx(Direction.DEBIT, "6500000"));
        sk.getTransactions().add(tx(Direction.DEBIT, "645000"));
        sk.getTransactions().add(tx(Direction.CREDIT, "6500000"));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(sk));

        FolioResponse res = service.thanhToanQuyetToanFolio("folio-1", null);

        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq("PAYMENT"), eq("CREDIT"),
                eq(new BigDecimal("645000")), anyString(), eq("PAYMENT"), eq(datPhong.getId()), any(), any());
        assertThat(res.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
        assertThat(sk.getClosedAt()).isNotNull();
    }

    @Test
    void quyetToan_soDuBang0_khongGhiThemChiDongFolio() {
        SoKhach sk = folio("folio-1", OpenClosedStatus.OPEN);
        sk.getTransactions().add(tx(Direction.DEBIT, "1000000"));
        sk.getTransactions().add(tx(Direction.CREDIT, "1000000"));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(sk));

        service.thanhToanQuyetToanFolio("folio-1", null);

        verify(giaoDichSoKhachRepository, never()).insertFolioTransaction(any(), any(), any(), any(), any(), any(), any(), any(), any());
        assertThat(sk.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
    }

    // ───────────────────────── Đọc folio ─────────────────────────

    @Test
    void chiTietFolio_tinhTongNoTongCoSoDu_vaGopSoPhongKhongTrung() {
        HangPhong deluxe = HangPhong.builder().code("DLX").name("Deluxe").build();
        Phong p101 = Phong.builder().roomNumber("101").build();
        datPhong.getDetails().add(ChiTietDatPhong.builder().hangPhong(deluxe).phong(p101).build());
        datPhong.getDetails().add(ChiTietDatPhong.builder().hangPhong(deluxe).phong(p101).build());
        SoKhach sk = folio("folio-1", OpenClosedStatus.OPEN);
        sk.getTransactions().add(tx(Direction.DEBIT, "1000000"));
        sk.getTransactions().add(tx(Direction.DEBIT, "250000"));
        sk.getTransactions().add(tx(Direction.CREDIT, "300000"));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(sk));

        FolioResponse res = service.layChiTietFolio("folio-1");

        assertThat(res.getTotalDebit()).isEqualByComparingTo("1250000");
        assertThat(res.getTotalCredit()).isEqualByComparingTo("300000");
        assertThat(res.getBalance()).isEqualByComparingTo("950000");
        assertThat(res.getRoomNumber()).isEqualTo("101");
        assertThat(res.getHangPhongName()).isEqualTo("Deluxe");
        assertThat(res.getTransactions()).hasSize(3);
    }

    @Test
    void folioTheoBooking_chuaCheckIn_baoLoi() {
        datPhong.setStatus(BookingStatus.CONFIRMED);
        when(datPhongRepository.findById(datPhong.getId())).thenReturn(Optional.of(datPhong));

        assertThatThrownBy(() -> service.layChiTietFolioTheoBookingId(datPhong.getId()))
                .isInstanceOf(CommonException.class).hasMessageContaining("chưa check-in");
    }

    @Test
    void danhSachFolioAdmin_tuMoFolioChoDonCheckedInChuaCoFolio() {
        DatPhong chuaCheckIn = DatPhong.builder().status(BookingStatus.CONFIRMED).build();
        chuaCheckIn.setId("dp-confirmed");
        when(datPhongRepository.findAll()).thenReturn(List.of(datPhong, chuaCheckIn));
        when(soKhachRepository.findAll()).thenReturn(List.of());

        service.layTatCaFolioAdmin();

        ArgumentCaptor<SoKhach> saved = ArgumentCaptor.forClass(SoKhach.class);
        verify(soKhachRepository).save(saved.capture());
        assertThat(saved.getValue().getDatPhong()).isSameAs(datPhong);
    }

    // ───────────────────────── helpers ─────────────────────────

    private SoKhach folio(String id, OpenClosedStatus status) {
        SoKhach sk = SoKhach.builder().folioNumber("FO-" + id).datPhong(datPhong).status(status).build();
        sk.setId(id);
        return sk;
    }

    private static GiaoDichSoKhach tx(Direction direction, String amount) {
        return GiaoDichSoKhach.builder().direction(direction).amount(new BigDecimal(amount))
                .transactionType(direction == Direction.DEBIT ? TransactionType.ROOM : TransactionType.PAYMENT).build();
    }

    private static FolioPostChargeRequest charge(TransactionType type, String amount) {
        return FolioPostChargeRequest.builder().transactionType(type).direction(Direction.DEBIT)
                .amount(new BigDecimal(amount)).description("Phí dịch vụ").build();
    }
}
