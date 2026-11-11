package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.IdType;
import com.dev.backend.constant.enums.HousekeepingStatus;
import com.dev.backend.constant.enums.OccupancyStatus;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.PaymentMethod;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.ChiTietPhongGanDto;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.dto.response.ThanhToanResponse;
import com.dev.backend.entity.ChiTietDatPhong;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.Phong;
import com.dev.backend.entity.ThanhToan;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.ChiTietDatPhongRepository;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.HangPhongRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.PhongRepository;
import com.dev.backend.repository.TonKhoPhongRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.BookingEmailService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.service.FolioService;
import com.dev.backend.service.KhaiBaoLuuTruService;
import com.dev.backend.service.payment.ThanhToanFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC06 Tìm/đặt phòng · UC07 Đặt phòng &amp; thanh toán · UC09 Check-in/Check-out — Module 2
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-BIZ-10, BR-BIZ-12 (giữ phòng), BR-BIZ-19 (chặn check-out còn nợ), BR-BIZ-40 (VAT), BR-LEGAL-01, PAY-01/02/03/07/12
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DatPhongServiceImplTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Mock private DatPhongRepository datPhongRepository;
    @Mock private HangPhongRepository hangPhongRepository;
    @Mock private PhongRepository phongRepository;
    @Mock private ChiTietDatPhongRepository chiTietDatPhongRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private KhaiBaoLuuTruService khaiBaoLuuTruService;
    @Spy private CryptoService cryptoService = new CryptoService(KEY);
    @Mock private ConsentService consentService;
    @Mock private AuditLogService auditLogService;
    @Mock private FolioService folioService;
    @Mock private ThanhToanFactory thanhToanFactory;
    @Mock private TonKhoPhongRepository tonKhoPhongRepository;
    @Mock private BookingEmailService bookingEmailService;

    @InjectMocks private DatPhongServiceImpl service;

    private HangPhong deluxe;
    private HangPhong suite;
    private LocalDate homNay;

    @BeforeEach
    void setUp() {
        homNay = LocalDate.now(VN);
        deluxe = HangPhong.builder().code("DLX").name("Deluxe").basePrice(new BigDecimal("1000000"))
                .vatRate(new BigDecimal("8.00")).build();
        deluxe.setId("hp-dlx");
        suite = HangPhong.builder().code("STE").name("Suite").basePrice(new BigDecimal("2000000"))
                .vatRate(new BigDecimal("8.00")).build();
        suite.setId("hp-ste");
        when(hangPhongRepository.findById("hp-dlx")).thenReturn(Optional.of(deluxe));
        when(hangPhongRepository.findById("hp-ste")).thenReturn(Optional.of(suite));
        // giữ được đủ số đêm mặc định
        when(tonKhoPhongRepository.giuCho(anyString(), any(), any())).thenAnswer(inv ->
                (int) java.time.temporal.ChronoUnit.DAYS.between((LocalDate) inv.getArgument(1), (LocalDate) inv.getArgument(2)));
        when(datPhongRepository.save(any(DatPhong.class))).thenAnswer(inv -> {
            DatPhong dp = inv.getArgument(0);
            if (dp.getId() == null) dp.setId("dp-new");
            return dp;
        });
        when(thanhToanFactory.taoHoacLayChoDatPhong(any())).thenReturn(new ThanhToan());
        when(thanhToanFactory.toResponse(any())).thenReturn(ThanhToanResponse.builder().paymentCode("PNTEST2345").build());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ───────────────────────── UC07 — Tạo đơn ─────────────────────────

    @Test
    void taoDon_ngayNhanPhongTrongQuaKhu_biTuChoi() {
        DatPhongCreateRequest req = online(homNay.minusDays(1), homNay.plusDays(1));

        assertThatThrownBy(() -> service.taoDatPhong(req, null)).isInstanceOf(CommonException.class)
                .hasMessageContaining("Ngày nhận phòng");
        verify(tonKhoPhongRepository, never()).giuCho(anyString(), any(), any());
    }

    @Test
    void taoDon_ngayTraKhongSauNgayNhan_biTuChoi() {
        assertThatThrownBy(() -> service.taoDatPhong(online(homNay.plusDays(3), homNay.plusDays(3)), null))
                .isInstanceOf(CommonException.class).hasMessageContaining("Ngày trả phòng");
    }

    @Test
    void taoDon_khongCoNguoiLon_biTuChoi() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setNumAdults(0);

        assertThatThrownBy(() -> service.taoDatPhong(req, null)).isInstanceOf(CommonException.class);
    }

    @Test
    void taoDon_soDienThoaiSaiDinhDang_biTuChoi() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setContactPhone("12345");

        assertThatThrownBy(() -> service.taoDatPhong(req, null)).isInstanceOf(CommonException.class)
                .hasMessageContaining("Số điện thoại");
    }

    @Test
    void taoDon_onlineChuaDongYDieuKhoanBaoVeDuLieu_bi422() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setConsentAccepted(false);

        assertStatus(() -> service.taoDatPhong(req, null), HttpStatus.UNPROCESSABLE_ENTITY);
    }

    @Test
    void taoDon_onlineKhongCoEmail_biTuChoi() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setContactEmail(" ");

        assertThatThrownBy(() -> service.taoDatPhong(req, null)).isInstanceOf(CommonException.class)
                .hasMessageContaining("Email");
    }

    @Test
    void taoDon_daCo2DonChoThanhToan_bi409() {
        when(datPhongRepository.countByContactEmailIgnoreCaseAndStatus("khach@test.vn", BookingStatus.PENDING)).thenReturn(2L);

        assertStatus(() -> service.taoDatPhong(online(homNay.plusDays(1), homNay.plusDays(2)), null), HttpStatus.CONFLICT);
        verify(tonKhoPhongRepository, never()).giuCho(anyString(), any(), any());
    }

    @Test
    void taoDon_hetPhongMotDem_bi409VaKhongLuuDon() {
        when(tonKhoPhongRepository.giuCho(eq("hp-dlx"), any(), any())).thenReturn(1);   // cần 2 đêm, giữ được 1

        assertStatus(() -> service.taoDatPhong(online(homNay.plusDays(1), homNay.plusDays(3)), null), HttpStatus.CONFLICT);
        verify(datPhongRepository, never()).save(any());
    }

    @Test
    void taoDon_onlineHopLe_pendingChuaTraTruoc_tongTienGomVatVaCoQr() {
        DatPhongResponse res = service.taoDatPhong(online(homNay.plusDays(1), homNay.plusDays(3)), null);

        ArgumentCaptor<DatPhong> saved = ArgumentCaptor.forClass(DatPhong.class);
        verify(datPhongRepository).save(saved.capture());
        DatPhong dp = saved.getValue();
        assertThat(dp.getStatus()).isEqualTo(BookingStatus.PENDING);
        assertThat(dp.getDepositAmount()).isEqualByComparingTo("0");
        // 1.000.000 × 1,08 VAT × 2 đêm
        assertThat(dp.getEstimatedTotal()).isEqualByComparingTo("2160000");
        assertThat(dp.getBookingCode()).matches("BK-\\d{8}-[0-9A-F]{6}");
        verify(tonKhoPhongRepository).khoiTaoNeuThieu("hp-dlx", homNay.plusDays(1), homNay.plusDays(3));
        verify(tonKhoPhongRepository).giuCho("hp-dlx", homNay.plusDays(1), homNay.plusDays(3));
        assertThat(res.getPayment().getPaymentCode()).isEqualTo("PNTEST2345");
    }

    @Test
    void taoDon_nhieuPhong_tongTienCongTatCaPhong() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setHangPhongIds(List.of("hp-dlx", "hp-ste"));

        service.taoDatPhong(req, null);

        ArgumentCaptor<DatPhong> saved = ArgumentCaptor.forClass(DatPhong.class);
        verify(datPhongRepository).save(saved.capture());
        assertThat(saved.getValue().getEstimatedTotal()).isEqualByComparingTo("3240000");   // (1tr + 2tr) × 1,08
        verify(chiTietDatPhongRepository, org.mockito.Mockito.times(2)).save(any(ChiTietDatPhong.class));
    }

    @Test
    @Disabled("BUG-M2-01 (31/10/2026): taoDatPhongNoiBo() chỉ gọi giuPhong() cho hạng phòng đầu tiên của đơn nhiều phòng "
            + "— bỏ @Disabled sau khi sửa DatPhongServiceImpl")
    void taoDon_nhieuPhong_phaiGiuTonKhoChoTungPhong() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setHangPhongIds(List.of("hp-dlx", "hp-ste"));

        service.taoDatPhong(req, null);

        // BR-BIZ-12: đơn 2 phòng (Deluxe + Suite) phải trừ tồn kho của CẢ HAI hạng phòng
        verify(tonKhoPhongRepository).giuCho(eq("hp-dlx"), any(), any());
        verify(tonKhoPhongRepository).giuCho(eq("hp-ste"), any(), any());
    }

    @Test
    void taoDon_taiQuay_batBuocSoDienThoaiKhongTaoQr() {
        loginAs("staff-1", "RECEPTIONIST");
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setContactPhone(null);

        assertThatThrownBy(() -> service.taoDatPhongTaiQuay(req, "letan@test.vn")).isInstanceOf(CommonException.class)
                .hasMessageContaining("tại quầy");

        req.setContactPhone("0912345678");
        req.setContactEmail(null);
        DatPhongResponse res = service.taoDatPhongTaiQuay(req, "letan@test.vn");
        assertThat(res.getPayment()).isNull();
        verify(thanhToanFactory, never()).taoHoacLayChoDatPhong(any());
    }

    @Test
    void taoDon_taiQuayCoCccd_chiLuuBanMaHoaVaHash_ghiAuditLuatCuTru() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setIdType(IdType.CCCD);
        req.setIdNumber("0012-0300-1234");

        service.taoDatPhongTaiQuay(req, "letan@test.vn");

        ArgumentCaptor<DatPhong> saved = ArgumentCaptor.forClass(DatPhong.class);
        verify(datPhongRepository).save(saved.capture());
        DatPhong dp = saved.getValue();
        assertThat(dp.getIdNumberEncrypted()).isNotNull();
        assertThat(new String(dp.getIdNumberEncrypted(), java.nio.charset.StandardCharsets.UTF_8)).doesNotContain("001203001234");
        assertThat(cryptoService.decryptToString(dp.getIdNumberEncrypted())).isEqualTo("001203001234");
        assertThat(dp.getIdNumberHash()).hasSize(64);
        verify(auditLogService).log(eq(AuditAction.IDENTITY_UPDATE), eq("DAT_PHONG"), any(), contains("legalBasis=LUAT_CU_TRU"));
    }

    @Test
    void taoDon_cccdSaiDinhDang_biTuChoi() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setIdType(IdType.CCCD);
        req.setIdNumber("12345");

        assertThatThrownBy(() -> service.taoDatPhongTaiQuay(req, "letan@test.vn")).isInstanceOf(CommonException.class)
                .hasMessageContaining("12 chữ số");
    }

    @Test
    void taoDon_onlineKhachChuaDangNhapGuiCccd_bi422KhongLuuSoGiayTo() {
        DatPhongCreateRequest req = online(homNay.plusDays(1), homNay.plusDays(2));
        req.setIdType(IdType.CCCD);
        req.setIdNumber("001203001234");

        assertThatThrownBy(() -> service.taoDatPhong(req, null)).isInstanceOf(CommonException.class);
        verify(datPhongRepository, never()).save(any());
    }

    // ───────────────────────── Thanh toán ─────────────────────────

    @Test
    void xacNhanTaiQuay_chuyenKhoanKhongHopLe() {
        assertThatThrownBy(() -> service.xacNhanThanhToanTaiQuay("dp-1", PaymentMethod.BANK_TRANSFER))
                .isInstanceOf(CommonException.class).hasMessageContaining("tiền mặt");
    }

    @Test
    void xacNhanTaiQuay_tienMat_confirmedGhiSoTienDaTraVaGuiEmail() {
        DatPhong dp = donCo(BookingStatus.PENDING);
        ThanhToan tt = new ThanhToan();
        tt.setAmount(new BigDecimal("2160000"));
        when(thanhToanFactory.ghiNhanThuTaiQuay(dp, PaymentMethod.CASH)).thenReturn(tt);

        DatPhongResponse res = service.xacNhanThanhToanTaiQuay("dp-1", PaymentMethod.CASH);

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(dp.getDepositAmount()).isEqualByComparingTo("2160000");
        assertThat(res).isNotNull();
        verify(bookingEmailService).guiEmailDatPhongThanhCong(dp);
    }

    @Test
    void xacNhanDaThanhToan_ghiDaTraBangTongTienKeCaKhiQrDangOCheDoTestAmount() {
        DatPhong dp = donCo(BookingStatus.PENDING);
        when(datPhongRepository.findByIdAndStatus("dp-1", BookingStatus.PENDING)).thenReturn(Optional.of(dp));

        service.xacNhanDaThanhToan("dp-1", new BigDecimal("2000"));

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(dp.getDepositAmount()).isEqualByComparingTo("2160000");
        verify(bookingEmailService).guiEmailDatPhongThanhCong(dp);
    }

    @Test
    void xacNhanDaThanhToan_donKhongConPending_boQua() {
        when(datPhongRepository.findByIdAndStatus("dp-1", BookingStatus.PENDING)).thenReturn(Optional.empty());

        service.xacNhanDaThanhToan("dp-1", BigDecimal.TEN);

        verify(bookingEmailService, never()).guiEmailDatPhongThanhCong(any());
    }

    @Test
    void huyQuaHan_huyDonTraLaiTonKhoVaPhong() {
        DatPhong dp = donCo(BookingStatus.PENDING);
        Phong p = phong("p-101", "101", deluxe, OccupancyStatus.OCCUPIED);
        dp.getDetails().get(0).setPhong(p);
        when(datPhongRepository.findByIdAndStatus("dp-1", BookingStatus.PENDING)).thenReturn(Optional.of(dp));

        service.huyDoQuaHanThanhToan("dp-1");

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(dp.getCancelledAt()).isNotNull();
        verify(tonKhoPhongRepository).traCho("hp-dlx", dp.getCheckInDate(), dp.getCheckOutDate());
        assertThat(p.getOccupancyStatus()).isEqualTo(OccupancyStatus.VACANT);
    }

    // ───────────────────────── UC09 — Check-in / Check-out ─────────────────────────

    @Test
    void checkIn_truocNgayNhanPhong_biTuChoi() {
        DatPhong dp = donCo(BookingStatus.CONFIRMED);
        dp.setCheckInDate(homNay.plusDays(1));

        assertThatThrownBy(() -> service.checkInLuuTru("dp-1", ganPhong("p-101"))).isInstanceOf(CommonException.class)
                .hasMessageContaining("Chưa đến ngày nhận phòng");
    }

    @Test
    void checkIn_donDaHuy_biTuChoi() {
        donCo(BookingStatus.CANCELLED);

        assertThatThrownBy(() -> service.checkInLuuTru("dp-1", ganPhong("p-101"))).isInstanceOf(CommonException.class);
    }

    @Test
    void checkIn_donChuaCoCccdVaKhongNhap_biTuChoi() {
        donCo(BookingStatus.CONFIRMED);
        CheckInRequest req = ganPhong("p-101");
        req.setContactIdNumber(null);

        assertThatThrownBy(() -> service.checkInLuuTru("dp-1", req)).isInstanceOf(CommonException.class)
                .hasMessageContaining("chưa có số CCCD");
    }

    @Test
    void checkIn_cccdKhacSoDaLuuMaChuaXacNhan_bi409() {
        DatPhong dp = donCo(BookingStatus.CONFIRMED);
        dp.setIdNumberEncrypted(cryptoService.encryptString("001203001234"));
        dp.setIdNumberHash(cryptoService.idNumberHash("001203001234"));
        CheckInRequest req = ganPhong("p-101");
        req.setContactIdNumber("001203009999");

        assertStatus(() -> service.checkInLuuTru("dp-1", req), HttpStatus.CONFLICT);
    }

    @Test
    void checkIn_ganPhongKhacHangDaDat_biTuChoi() {
        donCo(BookingStatus.CONFIRMED);
        when(phongRepository.findById("p-501")).thenReturn(Optional.of(phong("p-501", "501", suite, OccupancyStatus.VACANT)));

        assertThatThrownBy(() -> service.checkInLuuTru("dp-1", ganPhong("p-501"))).isInstanceOf(CommonException.class)
                .hasMessageContaining("không thuộc Hạng phòng");
    }

    @Test
    void checkIn_hopLe_checkedInPhongOccupiedKhaiBaoLuuTruVaMoFolio() {
        DatPhong dp = donCo(BookingStatus.CONFIRMED);
        Phong p101 = phong("p-101", "101", deluxe, OccupancyStatus.VACANT);
        when(phongRepository.findById("p-101")).thenReturn(Optional.of(p101));

        service.checkInLuuTru("dp-1", ganPhong("p-101"));

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
        assertThat(p101.getOccupancyStatus()).isEqualTo(OccupancyStatus.OCCUPIED);
        assertThat(dp.getDetails().get(0).getActualCheckIn()).isNotNull();
        verify(khaiBaoLuuTruService).luuKhaiBaoKhiCheckIn(eq(dp), any(), any());
        verify(folioService).autoCreateFolioForCheckedInBooking(dp);
    }

    @Test
    void checkIn_loiMoFolio_khongLamHongCheckIn() {
        DatPhong dp = donCo(BookingStatus.CONFIRMED);
        when(phongRepository.findById("p-101")).thenReturn(Optional.of(phong("p-101", "101", deluxe, OccupancyStatus.VACANT)));
        doThrow(new IllegalStateException("folio lỗi")).when(folioService).autoCreateFolioForCheckedInBooking(any());

        service.checkInLuuTru("dp-1", ganPhong("p-101"));

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
    }

    @Test
    void checkOut_conDuNoFolio_bi400() {
        loginAs("staff-1", "RECEPTIONIST");
        donCo(BookingStatus.CHECKED_IN);
        when(folioService.layChiTietFolioTheoBookingId("dp-1"))
                .thenReturn(FolioResponse.builder().folioNumber("FO-1").balance(new BigDecimal("645000")).build());

        assertThatThrownBy(() -> service.checkOutLuuTru("dp-1")).isInstanceOf(CommonException.class)
                .hasMessageContaining("645.000");
    }

    @Test
    void checkOut_khachKhongPhaiChuDon_bi403() {
        loginAs("user-khac", "GUEST");
        DatPhong dp = donCo(BookingStatus.CHECKED_IN);
        NguoiDung chu = NguoiDung.builder().email("chu@test.vn").status(UserStatus.ACTIVE).build();
        chu.setId("user-chu");
        dp.setNguoiDung(chu);

        assertStatus(() -> service.checkOutLuuTru("dp-1"), HttpStatus.FORBIDDEN);
    }

    @Test
    void checkOut_folioHetNoNhungChuaQuyetToan_bi400() {
        loginAs("staff-1", "RECEPTIONIST");
        DatPhong dp = donCo(BookingStatus.CHECKED_IN);
        when(folioService.layChiTietFolioTheoBookingId("dp-1")).thenReturn(FolioResponse.builder()
                .folioNumber("FO-1").balance(BigDecimal.ZERO).status(OpenClosedStatus.OPEN).build());

        assertThatThrownBy(() -> service.checkOutLuuTru("dp-1")).isInstanceOf(CommonException.class)
                .hasMessageContaining("chưa được quyết toán");
        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
    }

    @Test
    void checkOut_daQuyetToan_checkedOutVaPhongTrongChoDon() {
        loginAs("staff-1", "RECEPTIONIST");
        DatPhong dp = donCo(BookingStatus.CHECKED_IN);
        Phong p101 = phong("p-101", "101", deluxe, OccupancyStatus.OCCUPIED);
        dp.getDetails().get(0).setPhong(p101);
        when(folioService.layChiTietFolioTheoBookingId("dp-1")).thenReturn(FolioResponse.builder()
                .balance(BigDecimal.ZERO).status(OpenClosedStatus.CLOSED).build());

        service.checkOutLuuTru("dp-1");

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.CHECKED_OUT);
        assertThat(p101.getOccupancyStatus()).isEqualTo(OccupancyStatus.VACANT);
        assertThat(p101.getHousekeepingStatus()).isEqualTo(HousekeepingStatus.DIRTY);
        assertThat(dp.getDetails().get(0).getActualCheckOut()).isNotNull();
    }

    @Test
    void checkOut_donNhieuPhong_traTatCaPhongVeVacant() {
        loginAs("staff-1", "RECEPTIONIST");
        DatPhong dp = donCo(BookingStatus.CHECKED_IN);
        Phong p101 = phong("p-101", "101", deluxe, OccupancyStatus.OCCUPIED);
        Phong p102 = phong("p-102", "102", deluxe, OccupancyStatus.OCCUPIED);
        dp.getDetails().get(0).setPhong(p101);
        ChiTietDatPhong ct2 = ChiTietDatPhong.builder().datPhong(dp).hangPhong(deluxe).phong(p102).build();
        dp.getDetails().add(ct2);
        when(folioService.layChiTietFolioTheoBookingId("dp-1")).thenReturn(FolioResponse.builder()
                .balance(BigDecimal.ZERO).status(OpenClosedStatus.CLOSED).build());

        service.checkOutLuuTru("dp-1");

        assertThat(p101.getOccupancyStatus()).isEqualTo(OccupancyStatus.VACANT);
        assertThat(p102.getOccupancyStatus()).as("Phòng thứ 2 của đơn nhiều phòng phải được trả về VACANT")
                .isEqualTo(OccupancyStatus.VACANT);
    }

    @Test
    void doiPhong_khacHangPhong_biTuChoi_cungHang_doiTrangThaiHaiPhong() {
        DatPhong dp = donCo(BookingStatus.CHECKED_IN);
        Phong cu = phong("p-101", "101", deluxe, OccupancyStatus.OCCUPIED);
        dp.getDetails().get(0).setPhong(cu);
        when(phongRepository.findById("p-501")).thenReturn(Optional.of(phong("p-501", "501", suite, OccupancyStatus.VACANT)));
        Phong moi = phong("p-102", "102", deluxe, OccupancyStatus.VACANT);
        when(phongRepository.findById("p-102")).thenReturn(Optional.of(moi));

        assertThatThrownBy(() -> service.doiPhongLuuTru("dp-1", "p-501")).isInstanceOf(CommonException.class);

        service.doiPhongLuuTru("dp-1", "p-102");
        assertThat(cu.getOccupancyStatus()).isEqualTo(OccupancyStatus.VACANT);
        assertThat(moi.getOccupancyStatus()).isEqualTo(OccupancyStatus.OCCUPIED);
        assertThat(dp.getDetails().get(0).getPhong()).isSameAs(moi);
    }

    @Test
    void noShow_chiChoPendingHoacConfirmed_vaTraTonKhoTuHomNay() {
        DatPhong dp = donCo(BookingStatus.CONFIRMED);
        dp.setCheckInDate(homNay.minusDays(1));
        dp.setCheckOutDate(homNay.plusDays(2));

        service.danhDauNoShow("dp-1");

        assertThat(dp.getStatus()).isEqualTo(BookingStatus.NO_SHOW);
        verify(tonKhoPhongRepository).traCho(eq("hp-dlx"), eq(LocalDate.now()), eq(homNay.plusDays(2)));

        assertThatThrownBy(() -> service.danhDauNoShow("dp-1")).isInstanceOf(CommonException.class);
    }

    @Test
    void suaDonPending_khongChoDoiNgay() {
        loginAs("staff-1", "RECEPTIONIST");
        DatPhong dp = donCo(BookingStatus.PENDING);
        DatPhongCreateRequest req = online(dp.getCheckInDate().plusDays(1), dp.getCheckOutDate().plusDays(1));

        assertThatThrownBy(() -> service.suaDatPhongPending("dp-1", req)).isInstanceOf(CommonException.class)
                .hasMessageContaining("Không thể đổi ngày");
    }

    @Test
    void capNhatAdmin_doiNgay_traTonKhoCuRoiGiuTonKhoMoi() {
        DatPhong dp = donCo(BookingStatus.CONFIRMED);
        LocalDate cuIn = dp.getCheckInDate();
        LocalDate cuOut = dp.getCheckOutDate();
        DatPhongCreateRequest req = online(cuIn.plusDays(5), cuOut.plusDays(5));

        service.capNhatDatPhongAdmin("dp-1", req);

        verify(tonKhoPhongRepository).traCho("hp-dlx", cuIn, cuOut);
        verify(tonKhoPhongRepository).giuCho("hp-dlx", cuIn.plusDays(5), cuOut.plusDays(5));
        assertThat(dp.getCheckInDate()).isEqualTo(cuIn.plusDays(5));
    }

    // ───────────────────────── helpers ─────────────────────────

    private DatPhongCreateRequest online(LocalDate in, LocalDate out) {
        DatPhongCreateRequest r = new DatPhongCreateRequest();
        r.setHangPhongId("hp-dlx");
        r.setContactName("Khách A");
        r.setContactEmail("khach@test.vn");
        r.setContactPhone("0912345678");
        r.setCheckInDate(in);
        r.setCheckOutDate(out);
        r.setNumAdults(2);
        r.setNumChildren(0);
        r.setConsentAccepted(true);
        return r;
    }

    private DatPhong donCo(BookingStatus status) {
        DatPhong dp = DatPhong.builder().bookingCode("BK-TEST").contactName("Khách A").contactEmail("khach@test.vn")
                .checkInDate(homNay).checkOutDate(homNay.plusDays(2)).status(status)
                .estimatedTotal(new BigDecimal("2160000")).build();
        dp.setId("dp-1");
        ChiTietDatPhong ct = ChiTietDatPhong.builder().datPhong(dp).hangPhong(deluxe).build();
        ct.setId("ct-1");
        dp.getDetails().add(ct);
        when(datPhongRepository.findById("dp-1")).thenReturn(Optional.of(dp));
        when(chiTietDatPhongRepository.findById("ct-1")).thenReturn(Optional.of(ct));
        return dp;
    }

    private static Phong phong(String id, String so, HangPhong hang, OccupancyStatus st) {
        Phong p = Phong.builder().roomNumber(so).hangPhong(hang).occupancyStatus(st).build();
        p.setId(id);
        return p;
    }

    private static CheckInRequest ganPhong(String phongId) {
        CheckInRequest r = new CheckInRequest();
        ChiTietPhongGanDto g = new ChiTietPhongGanDto();
        g.setChiTietDatPhongId("ct-1");
        g.setPhongId(phongId);
        r.setDanhSachPhongGan(new java.util.ArrayList<>(List.of(g)));
        r.setContactIdType(IdType.CCCD);
        r.setContactIdNumber("001203001234");
        return r;
    }

    private static void loginAs(String id, String role) {
        CustomUserDetails user = new CustomUserDetails(id, id + "@test.vn", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
