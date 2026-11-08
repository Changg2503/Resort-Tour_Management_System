package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Sổ Folio: mở tự động khi check-in, ghi nợ, quyết toán, tính dư nợ (BR-BIZ-19, folio append-only). */
@ExtendWith(MockitoExtension.class)
class FolioServiceImplTest {

    @Mock
    private SoKhachRepository soKhachRepository;
    @Mock
    private GiaoDichSoKhachRepository giaoDichSoKhachRepository;
    @Mock
    private DatPhongRepository datPhongRepository;
    @Mock
    private NguoiDungRepository nguoiDungRepository;

    @InjectMocks
    private FolioServiceImpl service;

    /* ============================== Mở Folio tự động ============================== */

    @Test
    @DisplayName("Không có đơn đặt phòng: trả null")
    void moFolio_datPhongNull_traNull() {
        assertThat(service.autoCreateFolioForCheckedInBooking(null)).isNull();
        verifyNoInteractions(soKhachRepository, giaoDichSoKhachRepository);
    }

    @Test
    @DisplayName("Đơn đã có Folio: trả Folio cũ, không tạo thêm, không ghi nợ trùng")
    void moFolio_daCo_khongTaoThem() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", "0");
        when(soKhachRepository.findByDatPhong_Id("room-1")).thenReturn(Optional.of(folio("folio-1", datPhong, OpenClosedStatus.OPEN)));

        assertThat(service.autoCreateFolioForCheckedInBooking(datPhong).getId()).isEqualTo("folio-1");

        verify(soKhachRepository, never()).save(any());
        verifyNoInteractions(giaoDichSoKhachRepository);
    }

    @Test
    @DisplayName("Đơn mới: số Folio đổi BK- thành FO-, ghi DEBIT tiền phòng và CREDIT tiền đã trả trước")
    void moFolio_moi_ghiTienPhongVaTienDaTra() {
        DatPhong datPhong = datPhong("room-1", "BK-20261102-ABC123", "5000000", "5000000");
        givenNewFolioSaved();

        service.autoCreateFolioForCheckedInBooking(datPhong);

        ArgumentCaptor<SoKhach> saved = ArgumentCaptor.forClass(SoKhach.class);
        verify(soKhachRepository).save(saved.capture());
        assertThat(saved.getValue().getFolioNumber()).isEqualTo("FO-20261102-ABC123");
        assertThat(saved.getValue().getStatus()).isEqualTo(OpenClosedStatus.OPEN);
        verifyInsert(TransactionType.ROOM, Direction.DEBIT, "5000000");
        verifyInsert(TransactionType.PAYMENT, Direction.CREDIT, "5000000");
    }

    @Test
    @DisplayName("Chưa trả trước: chỉ ghi DEBIT tiền phòng")
    void moFolio_chuaTraTruoc_chiGhiDebit() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", null);
        givenNewFolioSaved();

        service.autoCreateFolioForCheckedInBooking(datPhong);

        verify(giaoDichSoKhachRepository, times(1)).insertFolioTransaction(
                anyString(), anyString(), anyString(), any(), anyString(), anyString(), any(), any(), any());
        verifyInsert(TransactionType.ROOM, Direction.DEBIT, "1000");
    }

    @Test
    @DisplayName("Tổng tiền bằng 0 / null: không ghi giao dịch nào")
    void moFolio_khongCoTien_khongGhi() {
        DatPhong datPhong = datPhong("room-1", "BK-001", null, null);
        givenNewFolioSaved();

        service.autoCreateFolioForCheckedInBooking(datPhong);

        verifyNoInteractions(giaoDichSoKhachRepository);
    }

    @ParameterizedTest
    @CsvSource({
            "TOURCODE-1, FO-TOURCODE-1",
            "BK-THIS-CODE-IS-VERY-LONG-INDEED, FO-THIS-CODE-IS-VERY",
    })
    @DisplayName("Số Folio luôn có tiền tố FO- và không vượt quá 20 ký tự (VARCHAR(20))")
    void moFolio_soFolioToiDa20KyTu(String bookingCode, String expected) {
        DatPhong datPhong = datPhong("room-1", bookingCode, null, null);
        givenNewFolioSaved();

        service.autoCreateFolioForCheckedInBooking(datPhong);

        ArgumentCaptor<SoKhach> saved = ArgumentCaptor.forClass(SoKhach.class);
        verify(soKhachRepository).save(saved.capture());
        assertThat(saved.getValue().getFolioNumber()).isEqualTo(expected).hasSizeLessThanOrEqualTo(20);
    }

    @Test
    @DisplayName("Đơn chưa có mã booking: số Folio lấy 8 ký tự đầu của id")
    void moFolio_khongCoMaBooking_dungId() {
        DatPhong datPhong = datPhong("12345678-aaaa", null, null, null);
        givenNewFolioSaved();

        service.autoCreateFolioForCheckedInBooking(datPhong);

        ArgumentCaptor<SoKhach> saved = ArgumentCaptor.forClass(SoKhach.class);
        verify(soKhachRepository).save(saved.capture());
        assertThat(saved.getValue().getFolioNumber()).isEqualTo("FO-12345678");
    }

    /* ================================= Tính dư nợ ================================= */

    @Test
    @DisplayName("Dư nợ = tổng DEBIT - tổng CREDIT; hiển thị số phòng, hạng phòng từ chi tiết đơn")
    void chiTietFolio_tinhDuNo() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", "0");
        datPhong.setDetails(List.of(detail("DGV-T5", "Deluxe Ocean View", "DOV")));
        SoKhach folio = folio("folio-1", datPhong, OpenClosedStatus.OPEN);
        folio.getTransactions().add(transaction(Direction.DEBIT, "7145000"));
        folio.getTransactions().add(transaction(Direction.CREDIT, "6500000"));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio));

        FolioResponse response = service.layChiTietFolio("folio-1");

        assertThat(response.getTotalDebit()).isEqualByComparingTo("7145000");
        assertThat(response.getTotalCredit()).isEqualByComparingTo("6500000");
        assertThat(response.getBalance()).isEqualByComparingTo("645000");
        assertThat(response.getRoomNumber()).isEqualTo("DGV-T5");
        assertThat(response.getHangPhongName()).isEqualTo("Deluxe Ocean View");
        assertThat(response.getHangPhongCode()).isEqualTo("DOV");
        assertThat(response.getTransactions()).hasSize(2);
    }

    @Test
    @DisplayName("Chưa gán phòng: số phòng null, không phải chuỗi rỗng")
    void chiTietFolio_chuaGanPhong_soPhongNull() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", "0");
        datPhong.setDetails(List.of(new ChiTietDatPhong()));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio("folio-1", datPhong, OpenClosedStatus.OPEN)));

        FolioResponse response = service.layChiTietFolio("folio-1");

        assertThat(response.getRoomNumber()).isNull();
        assertThat(response.getHangPhongName()).isNull();
        assertThat(response.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    @DisplayName("Không tìm thấy Folio: báo lỗi")
    void chiTietFolio_khongTonTai_baoLoi() {
        when(soKhachRepository.findById("x")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.layChiTietFolio("x")).isInstanceOf(CommonException.class);
    }

    /* ============================ Tìm Folio theo đơn đặt phòng ============================ */

    @Test
    @DisplayName("Có Folio đang mở: trả Folio đó")
    void theoBooking_coFolioMo() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", "0");
        when(soKhachRepository.findByDatPhong_IdAndStatus("room-1", OpenClosedStatus.OPEN))
                .thenReturn(Optional.of(folio("folio-1", datPhong, OpenClosedStatus.OPEN)));

        assertThat(service.layChiTietFolioTheoBookingId("room-1").getId()).isEqualTo("folio-1");
    }

    @Test
    @DisplayName("Folio đã đóng: vẫn xem lại được")
    void theoBooking_folioDaDong_xemLaiDuoc() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", "0");
        datPhong.setStatus(BookingStatus.CHECKED_OUT);
        when(soKhachRepository.findByDatPhong_IdAndStatus("room-1", OpenClosedStatus.OPEN)).thenReturn(Optional.empty());
        when(datPhongRepository.findById("room-1")).thenReturn(Optional.of(datPhong));
        when(soKhachRepository.findByDatPhong_Id("room-1")).thenReturn(Optional.of(folio("folio-1", datPhong, OpenClosedStatus.CLOSED)));

        assertThat(service.layChiTietFolioTheoBookingId("room-1").getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
    }

    @Test
    @DisplayName("Khách chưa check-in, chưa có Folio: báo lỗi và không tự mở Folio")
    void theoBooking_chuaCheckIn_baoLoi() {
        DatPhong datPhong = datPhong("room-1", "BK-001", "1000", "0");
        datPhong.setStatus(BookingStatus.CONFIRMED);
        when(soKhachRepository.findByDatPhong_IdAndStatus("room-1", OpenClosedStatus.OPEN)).thenReturn(Optional.empty());
        when(datPhongRepository.findById("room-1")).thenReturn(Optional.of(datPhong));
        when(soKhachRepository.findByDatPhong_Id("room-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.layChiTietFolioTheoBookingId("room-1"))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("chưa check-in");
        verify(soKhachRepository, never()).save(any());
    }

    @Test
    @DisplayName("Danh sách admin: tự mở Folio chỉ cho đơn CHECKED_IN")
    void danhSachAdmin_chiMoFolioChoDonCheckedIn() {
        DatPhong checkedIn = datPhong("room-1", "BK-001", null, null);
        checkedIn.setStatus(BookingStatus.CHECKED_IN);
        DatPhong confirmed = datPhong("room-2", "BK-002", null, null);
        confirmed.setStatus(BookingStatus.CONFIRMED);
        when(datPhongRepository.findAll()).thenReturn(List.of(checkedIn, confirmed));
        givenNewFolioSaved();
        when(soKhachRepository.findAll()).thenReturn(List.of());

        service.layTatCaFolioAdmin();

        verify(soKhachRepository, times(1)).save(any());
        verify(soKhachRepository).findByDatPhong_Id("room-1");
        verify(soKhachRepository, never()).findByDatPhong_Id("room-2");
    }

    /* =================================== Ghi nợ =================================== */

    @Test
    @DisplayName("Folio đã đóng: không ghi nợ thêm được")
    void ghiNo_folioDaDong_baoLoi() {
        when(soKhachRepository.findById("folio-1"))
                .thenReturn(Optional.of(folio("folio-1", datPhong("room-1", "BK-001", null, null), OpenClosedStatus.CLOSED)));

        assertThatThrownBy(() -> service.ghiNoFolio("folio-1", charge(TransactionType.FNB, Direction.DEBIT, "1000"), "le.tan@example.com"))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("đã đóng");
        verifyNoInteractions(giaoDichSoKhachRepository);
    }

    @ParameterizedTest
    @CsvSource({"FNB, FOOD_ORDER", "TOUR, TOUR_BOOKING", "PAYMENT, PAYMENT", "ROOM, MANUAL"})
    @DisplayName("Nguồn giao dịch suy ra từ loại giao dịch; ghi nhận người thực hiện")
    void ghiNo_nguonGiaoDichTheoLoai(TransactionType type, String expectedSource) {
        NguoiDung staff = new NguoiDung();
        staff.setId("staff-1");
        when(soKhachRepository.findById("folio-1"))
                .thenReturn(Optional.of(folio("folio-1", datPhong("room-1", "BK-001", null, null), OpenClosedStatus.OPEN)));
        when(nguoiDungRepository.findByEmail("le.tan@example.com")).thenReturn(Optional.of(staff));

        service.ghiNoFolio("folio-1", charge(type, Direction.DEBIT, "250000"), "le.tan@example.com");

        verify(giaoDichSoKhachRepository).insertFolioTransaction(eq("folio-1"), eq(type.name()), eq("DEBIT"),
                eq(new BigDecimal("250000")), eq("Phí dịch vụ"), eq(expectedSource), isNull(), any(), eq("staff-1"));
    }

    @Test
    @DisplayName("Không xác định được người thực hiện: giao dịch vẫn ghi, posted_by để trống")
    void ghiNo_khongCoNguoiThucHien() {
        when(soKhachRepository.findById("folio-1"))
                .thenReturn(Optional.of(folio("folio-1", datPhong("room-1", "BK-001", null, null), OpenClosedStatus.OPEN)));

        service.ghiNoFolio("folio-1", charge(TransactionType.FNB, Direction.DEBIT, "1000"), null);

        verify(giaoDichSoKhachRepository).insertFolioTransaction(anyString(), anyString(), anyString(), any(),
                anyString(), anyString(), isNull(), any(), isNull());
    }

    /* ================================== Quyết toán ================================== */

    @Test
    @DisplayName("Quyết toán Folio đã đóng: báo lỗi, không ghi thêm")
    void quyetToan_daDong_baoLoi() {
        when(soKhachRepository.findById("folio-1"))
                .thenReturn(Optional.of(folio("folio-1", datPhong("room-1", "BK-001", null, null), OpenClosedStatus.CLOSED)));

        assertThatThrownBy(() -> service.thanhToanQuyetToanFolio("folio-1", "le.tan@example.com"))
                .isInstanceOf(CommonException.class)
                .hasMessageContaining("đã được quyết toán");
        verifyNoInteractions(giaoDichSoKhachRepository);
        verify(soKhachRepository, never()).save(any());
    }

    @Test
    @DisplayName("Còn dư nợ: ghi CREDIT đúng bằng số dư rồi đóng Folio")
    void quyetToan_conNo_ghiCreditVaDong() {
        SoKhach folio = folio("folio-1", datPhong("room-1", "BK-001", null, null), OpenClosedStatus.OPEN);
        folio.getTransactions().add(transaction(Direction.DEBIT, "645000"));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio));
        when(soKhachRepository.save(folio)).thenReturn(folio);

        service.thanhToanQuyetToanFolio("folio-1", null);

        verifyInsert(TransactionType.PAYMENT, Direction.CREDIT, "645000");
        assertThat(folio.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
        assertThat(folio.getClosedAt()).isNotNull();
    }

    @Test
    @DisplayName("Không còn nợ (hoặc trả dư): không ghi giao dịch, vẫn đóng Folio")
    void quyetToan_khongNo_chiDong() {
        SoKhach folio = folio("folio-1", datPhong("room-1", "BK-001", null, null), OpenClosedStatus.OPEN);
        folio.getTransactions().add(transaction(Direction.DEBIT, "1000"));
        folio.getTransactions().add(transaction(Direction.CREDIT, "1500"));
        when(soKhachRepository.findById("folio-1")).thenReturn(Optional.of(folio));
        when(soKhachRepository.save(folio)).thenReturn(folio);

        service.thanhToanQuyetToanFolio("folio-1", null);

        verifyNoInteractions(giaoDichSoKhachRepository);
        assertThat(folio.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
    }

    /* ================================== Helpers ================================== */

    private void givenNewFolioSaved() {
        when(soKhachRepository.save(any(SoKhach.class))).thenAnswer(invocation -> {
            SoKhach folio = invocation.getArgument(0);
            folio.setId("new-folio");
            return folio;
        });
        when(soKhachRepository.findById("new-folio")).thenAnswer(invocation -> Optional.of(
                SoKhach.builder().folioNumber("FO").status(OpenClosedStatus.OPEN).transactions(new ArrayList<>()).build()));
    }

    private void verifyInsert(TransactionType type, Direction direction, String amount) {
        verify(giaoDichSoKhachRepository).insertFolioTransaction(anyString(), eq(type.name()), eq(direction.name()),
                eq(new BigDecimal(amount)), anyString(), anyString(), any(), any(), any());
    }

    private DatPhong datPhong(String id, String bookingCode, String total, String deposit) {
        DatPhong datPhong = new DatPhong();
        datPhong.setId(id);
        datPhong.setBookingCode(bookingCode);
        datPhong.setEstimatedTotal(total != null ? new BigDecimal(total) : null);
        datPhong.setDepositAmount(deposit != null ? new BigDecimal(deposit) : null);
        return datPhong;
    }

    private SoKhach folio(String id, DatPhong datPhong, OpenClosedStatus status) {
        SoKhach folio = SoKhach.builder().folioNumber("FO-" + id).datPhong(datPhong).status(status).build();
        folio.setId(id);
        return folio;
    }

    private GiaoDichSoKhach transaction(Direction direction, String amount) {
        return GiaoDichSoKhach.builder().direction(direction).amount(new BigDecimal(amount)).build();
    }

    private ChiTietDatPhong detail(String roomNumber, String roomTypeName, String roomTypeCode) {
        ChiTietDatPhong detail = new ChiTietDatPhong();
        detail.setPhong(Phong.builder().roomNumber(roomNumber).build());
        detail.setHangPhong(HangPhong.builder().name(roomTypeName).code(roomTypeCode).build());
        return detail;
    }

    private FolioPostChargeRequest charge(TransactionType type, Direction direction, String amount) {
        FolioPostChargeRequest request = new FolioPostChargeRequest();
        request.setTransactionType(type);
        request.setDirection(direction);
        request.setAmount(new BigDecimal(amount));
        request.setDescription("Phí dịch vụ");
        return request;
    }
}
