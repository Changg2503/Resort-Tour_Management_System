package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.HousekeepingStatus;
import com.dev.backend.constant.enums.OccupancyStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.ServiceStatus;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.response.TongQuanResponse;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.mapper.TongQuanMapperImpl;
import com.dev.backend.repository.TongQuanRepository;
import com.dev.backend.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC22 Dashboard tỷ lệ lấp đầy · UC23 Doanh thu theo nguồn — Module 5
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-LEGAL-06 (mỗi vai trò chỉ thấy khối dữ liệu của mình), BR-BIZ-34
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TongQuanServiceImplTest {

    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    @Mock private TongQuanRepository repo;
    private TongQuanServiceImpl service;
    private LocalDate homNay;

    @BeforeEach
    void setUp() {
        service = new TongQuanServiceImpl(repo, new TongQuanMapperImpl());
        homNay = LocalDate.now(VN);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void leTan_thayPhongLeTanTour_khongThayDoanhThuVaNhaHang() {
        loginAs("RECEPTIONIST");

        TongQuanResponse res = service.layTongQuan();

        assertThat(res.getPhong()).isNotNull();
        assertThat(res.getLeTan()).isNotNull();
        assertThat(res.getTour()).isNotNull();
        assertThat(res.getDoanhThu()).isNull();
        assertThat(res.getNhaHang()).isNull();
    }

    @Test
    void nhanVienBep_chiThayKhoiNhaHang() {
        loginAs("FNB_STAFF");

        TongQuanResponse res = service.layTongQuan();

        assertThat(res.getNhaHang()).isNotNull();
        assertThat(res.getPhong()).isNull();
        assertThat(res.getDoanhThu()).isNull();
        assertThat(res.getTour()).isNull();
    }

    @Test
    void chuaDangNhap_khongThayKhoiNao() {
        TongQuanResponse res = service.layTongQuan();

        assertThat(res.getPhong()).isNull();
        assertThat(res.getLeTan()).isNull();
        assertThat(res.getDoanhThu()).isNull();
        assertThat(res.getTour()).isNull();
        assertThat(res.getNhaHang()).isNull();
    }

    @Test
    void tyLeLapDay_khongTinhPhongBaoTri_vaLamTron1ChuSo() {
        loginAs("MANAGER");
        var duLieu = List.of(
                phong(OccupancyStatus.OCCUPIED, HousekeepingStatus.CLEAN, ServiceStatus.IN_SERVICE, 2),
                phong(OccupancyStatus.VACANT, HousekeepingStatus.DIRTY, ServiceStatus.IN_SERVICE, 1),
                phong(OccupancyStatus.VACANT, HousekeepingStatus.CLEAN, ServiceStatus.OUT_OF_ORDER, 4));
        when(repo.demPhongTheoTrangThai()).thenReturn(duLieu);

        TongQuanResponse.PhongTongQuan p = service.layTongQuan().getPhong();

        assertThat(p.getTongPhong()).isEqualTo(7);
        assertThat(p.getDangHoatDong()).isEqualTo(3);
        assertThat(p.getDangCoKhach()).isEqualTo(2);
        assertThat(p.getPhongTrong()).isEqualTo(1);
        assertThat(p.getNgungHoatDong()).isEqualTo(4);
        assertThat(p.getChuaDon()).isEqualTo(1);
        assertThat(p.getTyLeLapDay()).isEqualTo(66.7);
    }

    @Test
    void tyLeLapDay_khongCoPhongHoatDong_bang0KhongChiaCho0() {
        loginAs("ADMIN");
        var duLieu = List.of(
                phong(OccupancyStatus.VACANT, HousekeepingStatus.CLEAN, ServiceStatus.OUT_OF_SERVICE, 3));
        when(repo.demPhongTheoTrangThai()).thenReturn(duLieu);

        assertThat(service.layTongQuan().getPhong().getTyLeLapDay()).isZero();
    }

    @Test
    void khachDi_gomCaKhachQuaHanTraPhong_vaDanhDauQuaHan() {
        loginAs("RECEPTIONIST");
        DatPhong quaHan = stay("BK-1", homNay.minusDays(3), homNay.minusDays(1));
        DatPhong diHomNay = stay("BK-2", homNay.minusDays(2), homNay);
        DatPhong diMai = stay("BK-3", homNay.minusDays(1), homNay.plusDays(1));
        when(repo.findDatPhongTheoTrangThai(BookingStatus.CHECKED_IN)).thenReturn(List.of(quaHan, diHomNay, diMai));
        when(repo.demDatPhongTheoTrangThai(BookingStatus.PENDING)).thenReturn(5L);

        TongQuanResponse.LeTanTongQuan lt = service.layTongQuan().getLeTan();

        assertThat(lt.getDangLuuTru()).hasSize(3);
        assertThat(lt.getKhachDi()).extracting(TongQuanResponse.LuotLuuTru::getBookingCode).containsExactly("BK-1", "BK-2");
        assertThat(lt.getKhachDi().get(0).isQuaHan()).isTrue();
        assertThat(lt.getKhachDi().get(1).isQuaHan()).isFalse();
        assertThat(lt.getDonChoThanhToan()).isEqualTo(5);
        assertThat(lt.getDangLuuTru().get(0).getSoKhach()).isEqualTo(3);
    }

    @Test
    void doanhThu_du7NgayKeCaNgayKhongCoThu_vaCongDungTheoNguon() {
        loginAs("ADMIN");
        var duLieu = List.of(
                thu(PaymentScope.ROOM_PREPAID, homNay, "3000000"),
                thu(PaymentScope.FINAL_INVOICE, homNay, "645000"),
                thu(PaymentScope.TOUR_DIRECT, homNay.minusDays(2), "1290000"),
                thu(PaymentScope.FNB_DIRECT, homNay.minusDays(6), "250000"),
                thu(PaymentScope.FNB_DIRECT, homNay.minusDays(9), "999999"));
        when(repo.findThanhToanDaThu(any(), any(), any())).thenReturn(duLieu);   // ngoài 7 ngày → bỏ qua

        TongQuanResponse.DoanhThuTongQuan dt = service.layTongQuan().getDoanhThu();

        assertThat(dt.getBayNgay()).hasSize(7);
        assertThat(dt.getBayNgay().get(0).getNgay()).isEqualTo(homNay.minusDays(6));
        assertThat(dt.getBayNgay().get(6).getNgay()).isEqualTo(homNay);
        assertThat(dt.getHomNay().getDatPhong()).isEqualByComparingTo("3000000");
        assertThat(dt.getHomNay().getHoaDonTraPhong()).isEqualByComparingTo("645000");
        assertThat(dt.getHomNay().getTong()).isEqualByComparingTo("3645000");
        assertThat(dt.getBayNgay().get(4).getTour()).isEqualByComparingTo("1290000");
        assertThat(dt.getBayNgay().get(1).getTong()).isEqualByComparingTo("0");
        assertThat(dt.getTongBayNgay()).isEqualByComparingTo("5185000");
    }

    @Test
    void doanhThu_khoangThoiGianTruyVanLa7NgayDenHetHomNay() {
        loginAs("MANAGER");

        service.layTongQuan();

        verify(repo).findThanhToanDaThu(any(), eq(homNay.minusDays(6).atStartOfDay()), eq(homNay.plusDays(1).atStartOfDay()));
    }

    @Test
    void huongDanVien_chiThayChuyenCuaMinh_khongThayBookingChoThanhToan() {
        loginAs("TOUR_GUIDE");

        TongQuanResponse.TourTongQuan t = service.layTongQuan().getTour();

        verify(repo).findChuyenTourTrongNgay(homNay, "u-TOUR_GUIDE");
        verify(repo, never()).demDatTourTheoTrangThai(any());
        assertThat(t.isChiChuyenCuaToi()).isTrue();
        assertThat(t.getBookingChoThanhToan()).isNull();
    }

    @Test
    void leTan_thayMoiChuyenTrongNgay() {
        loginAs("RECEPTIONIST");
        when(repo.demDatTourTheoTrangThai(BookingStatus.PENDING)).thenReturn(2L);

        TongQuanResponse.TourTongQuan t = service.layTongQuan().getTour();

        verify(repo).findChuyenTourTrongNgay(eq(homNay), isNull());
        assertThat(t.getBookingChoThanhToan()).isEqualTo(2L);
    }

    @Test
    void nhaHang_boQuaDatBanHuyVaVangMat() {
        loginAs("FNB_STAFF");
        var duLieu = List.of(
                donMon(OrderStatus.PENDING, 3), donMon(OrderStatus.PREPARING, 2));
        when(repo.demDonMonTheoTrangThai(any())).thenReturn(duLieu);
        var datBanHomNay = List.of(
                datBan(TableReservationStatus.CONFIRMED, 4), datBan(TableReservationStatus.SEATED, 2),
                datBan(TableReservationStatus.CANCELLED, 5), datBan(TableReservationStatus.NO_SHOW, 1));
        when(repo.demDatBanTrongNgay(homNay)).thenReturn(datBanHomNay);

        TongQuanResponse.NhaHangTongQuan nh = service.layTongQuan().getNhaHang();

        assertThat(nh.getDonChoXuLy()).isEqualTo(3);
        assertThat(nh.getDonDangLam()).isEqualTo(2);
        assertThat(nh.getDatBanHomNay()).isEqualTo(6);
        assertThat(nh.getBanDangPhucVu()).isEqualTo(2);
    }

    // ───────────────────────── helpers ─────────────────────────

    private static void loginAs(String role) {
        CustomUserDetails user = new CustomUserDetails("u-" + role, role.toLowerCase() + "@test.vn", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private static TongQuanRepository.PhongTheoTrangThai phong(OccupancyStatus o, HousekeepingStatus h, ServiceStatus s, long n) {
        TongQuanRepository.PhongTheoTrangThai p = mock(TongQuanRepository.PhongTheoTrangThai.class);
        when(p.getOccupancyStatus()).thenReturn(o);
        when(p.getHousekeepingStatus()).thenReturn(h);
        when(p.getServiceStatus()).thenReturn(s);
        when(p.getSoLuong()).thenReturn(n);
        return p;
    }

    private static TongQuanRepository.ThanhToanDaThu thu(PaymentScope scope, LocalDate ngay, String amount) {
        TongQuanRepository.ThanhToanDaThu t = mock(TongQuanRepository.ThanhToanDaThu.class);
        when(t.getPaymentScope()).thenReturn(scope);
        when(t.getPaidAt()).thenReturn(ngay.atTime(10, 0));
        when(t.getAmount()).thenReturn(new BigDecimal(amount));
        return t;
    }

    private static TongQuanRepository.DonMonTheoTrangThai donMon(OrderStatus status, long n) {
        TongQuanRepository.DonMonTheoTrangThai d = mock(TongQuanRepository.DonMonTheoTrangThai.class);
        when(d.getStatus()).thenReturn(status);
        when(d.getSoLuong()).thenReturn(n);
        return d;
    }

    private static TongQuanRepository.DatBanTheoTrangThai datBan(TableReservationStatus status, long n) {
        TongQuanRepository.DatBanTheoTrangThai d = mock(TongQuanRepository.DatBanTheoTrangThai.class);
        when(d.getStatus()).thenReturn(status);
        when(d.getSoLuong()).thenReturn(n);
        return d;
    }

    private static DatPhong stay(String code, LocalDate in, LocalDate out) {
        DatPhong dp = DatPhong.builder().bookingCode(code).checkInDate(in).checkOutDate(out)
                .numAdults(2).numChildren(1).status(BookingStatus.CHECKED_IN).build();
        dp.setId("id-" + code);
        return dp;
    }
}
