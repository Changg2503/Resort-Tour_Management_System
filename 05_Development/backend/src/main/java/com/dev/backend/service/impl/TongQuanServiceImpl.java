package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.HousekeepingStatus;
import com.dev.backend.constant.enums.OccupancyStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.ServiceStatus;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.dto.response.TongQuanResponse;
import com.dev.backend.dto.response.TongQuanResponse.DoanhThuNgay;
import com.dev.backend.dto.response.TongQuanResponse.LuotLuuTru;
import com.dev.backend.mapper.TongQuanMapper;
import com.dev.backend.repository.TongQuanRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.TongQuanService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TongQuanServiceImpl implements TongQuanService {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final int SO_NGAY_DOANH_THU = 7;

    private static final String[] VAI_TRO_LE_TAN = {"RECEPTIONIST", "MANAGER", "ADMIN"};
    private static final String[] VAI_TRO_QUAN_LY = {"MANAGER", "ADMIN"};
    private static final String[] VAI_TRO_NHA_HANG = {"FNB_STAFF", "MANAGER", "ADMIN"};
    private static final String VAI_TRO_HUONG_DAN_VIEN = "TOUR_GUIDE";

    private final TongQuanRepository tongQuanRepository;
    private final TongQuanMapper tongQuanMapper;

    @Override
    public TongQuanResponse layTongQuan() {
        LocalDate homNay = LocalDate.now(VN_ZONE);
        boolean laLeTan = SecurityUtils.hasAnyRole(VAI_TRO_LE_TAN);
        boolean laHuongDanVien = SecurityUtils.hasAnyRole(VAI_TRO_HUONG_DAN_VIEN);

        return TongQuanResponse.builder()
                .ngay(homNay)
                .capNhatLuc(LocalDateTime.now(VN_ZONE))
                .phong(laLeTan ? tongHopPhong() : null)
                .leTan(laLeTan ? tongHopLeTan(homNay) : null)
                .doanhThu(SecurityUtils.hasAnyRole(VAI_TRO_QUAN_LY) ? tongHopDoanhThu(homNay) : null)
                .tour(laLeTan || laHuongDanVien ? tongHopTour(homNay, laLeTan) : null)
                .nhaHang(SecurityUtils.hasAnyRole(VAI_TRO_NHA_HANG) ? tongHopNhaHang(homNay) : null)
                .build();
    }

    private TongQuanResponse.PhongTongQuan tongHopPhong() {
        long tongPhong = 0, dangHoatDong = 0, dangCoKhach = 0, chuaDon = 0;
        for (TongQuanRepository.PhongTheoTrangThai dong : tongQuanRepository.demPhongTheoTrangThai()) {
            long soLuong = dong.getSoLuong();
            tongPhong += soLuong;
            if (dong.getServiceStatus() == ServiceStatus.IN_SERVICE) {
                dangHoatDong += soLuong;
                if (dong.getOccupancyStatus() == OccupancyStatus.OCCUPIED) dangCoKhach += soLuong;
            }
            if (dong.getHousekeepingStatus() == HousekeepingStatus.DIRTY) chuaDon += soLuong;
        }
        // Phòng bảo trì không bán được nên không tính vào mẫu số tỷ lệ lấp đầy
        double tyLeLapDay = dangHoatDong == 0 ? 0 : Math.round(dangCoKhach * 1000.0 / dangHoatDong) / 10.0;
        return TongQuanResponse.PhongTongQuan.builder()
                .tongPhong(tongPhong)
                .dangHoatDong(dangHoatDong)
                .dangCoKhach(dangCoKhach)
                .phongTrong(dangHoatDong - dangCoKhach)
                .chuaDon(chuaDon)
                .ngungHoatDong(tongPhong - dangHoatDong)
                .tyLeLapDay(tyLeLapDay)
                .build();
    }

    private TongQuanResponse.LeTanTongQuan tongHopLeTan(LocalDate homNay) {
        List<LuotLuuTru> khachDen = tongQuanRepository
                .findDatPhongNhanPhongTrongNgay(BookingStatus.CONFIRMED, homNay).stream()
                .map(tongQuanMapper::toLuotLuuTru)
                .toList();

        List<LuotLuuTru> dangLuuTru = tongQuanRepository
                .findDatPhongTheoTrangThai(BookingStatus.CHECKED_IN).stream()
                .map(tongQuanMapper::toLuotLuuTru)
                .toList();
        dangLuuTru.forEach(luot -> luot.setQuaHan(luot.getCheckOutDate() != null
                && luot.getCheckOutDate().isBefore(homNay)));

        // Khách đi hôm nay gồm cả khách đã quá ngày trả phòng mà chưa check-out — lễ tân cần xử lý ngay
        List<LuotLuuTru> khachDi = dangLuuTru.stream()
                .filter(luot -> luot.getCheckOutDate() != null && !luot.getCheckOutDate().isAfter(homNay))
                .toList();

        return TongQuanResponse.LeTanTongQuan.builder()
                .khachDen(khachDen)
                .khachDi(khachDi)
                .dangLuuTru(dangLuuTru)
                .donChoThanhToan(tongQuanRepository.demDatPhongTheoTrangThai(BookingStatus.PENDING))
                .build();
    }

    private TongQuanResponse.DoanhThuTongQuan tongHopDoanhThu(LocalDate homNay) {
        LocalDate tuNgay = homNay.minusDays(SO_NGAY_DOANH_THU - 1L);
        Map<LocalDate, DoanhThuNgay> theoNgay = new LinkedHashMap<>();
        for (LocalDate ngay = tuNgay; !ngay.isAfter(homNay); ngay = ngay.plusDays(1)) {
            theoNgay.put(ngay, doanhThuRong(ngay));
        }

        List<TongQuanRepository.ThanhToanDaThu> daThu = tongQuanRepository.findThanhToanDaThu(
                PaymentStatus.SUCCEEDED, tuNgay.atStartOfDay(), homNay.plusDays(1).atStartOfDay());
        for (TongQuanRepository.ThanhToanDaThu thanhToan : daThu) {
            DoanhThuNgay ngay = theoNgay.get(thanhToan.getPaidAt().toLocalDate());
            if (ngay == null || thanhToan.getAmount() == null) continue;
            congDoanhThu(ngay, thanhToan);
        }

        List<DoanhThuNgay> bayNgay = new ArrayList<>(theoNgay.values());
        BigDecimal tongBayNgay = bayNgay.stream().map(DoanhThuNgay::getTong).reduce(BigDecimal.ZERO, BigDecimal::add);
        return TongQuanResponse.DoanhThuTongQuan.builder()
                .homNay(theoNgay.get(homNay))
                .bayNgay(bayNgay)
                .tongBayNgay(tongBayNgay)
                .build();
    }

    private static DoanhThuNgay doanhThuRong(LocalDate ngay) {
        return DoanhThuNgay.builder()
                .ngay(ngay)
                .datPhong(BigDecimal.ZERO)
                .hoaDonTraPhong(BigDecimal.ZERO)
                .tour(BigDecimal.ZERO)
                .nhaHang(BigDecimal.ZERO)
                .tong(BigDecimal.ZERO)
                .build();
    }

    private static void congDoanhThu(DoanhThuNgay ngay, TongQuanRepository.ThanhToanDaThu thanhToan) {
        BigDecimal soTien = thanhToan.getAmount();
        switch (thanhToan.getPaymentScope()) {
            case ROOM_PREPAID -> ngay.setDatPhong(ngay.getDatPhong().add(soTien));
            case FINAL_INVOICE -> ngay.setHoaDonTraPhong(ngay.getHoaDonTraPhong().add(soTien));
            case TOUR_DIRECT -> ngay.setTour(ngay.getTour().add(soTien));
            case FNB_DIRECT -> ngay.setNhaHang(ngay.getNhaHang().add(soTien));
            default -> {
                return;   // REFUND đã bị loại ở truy vấn
            }
        }
        ngay.setTong(ngay.getTong().add(soTien));
    }

    private TongQuanResponse.TourTongQuan tongHopTour(LocalDate homNay, boolean xemTatCa) {
        // HDV chỉ thấy chuyến được phân công cho mình (BR-BIZ-34)
        String guideId = xemTatCa ? null : SecurityUtils.requireCurrentUser().getId();
        List<TongQuanResponse.ChuyenTour> chuyenHomNay = tongQuanRepository.findChuyenTourTrongNgay(homNay, guideId)
                .stream()
                .map(tongQuanMapper::toChuyenTour)
                .toList();
        return TongQuanResponse.TourTongQuan.builder()
                .chuyenHomNay(chuyenHomNay)
                .bookingChoThanhToan(xemTatCa ? tongQuanRepository.demDatTourTheoTrangThai(BookingStatus.PENDING) : null)
                .chiChuyenCuaToi(!xemTatCa)
                .build();
    }

    private TongQuanResponse.NhaHangTongQuan tongHopNhaHang(LocalDate homNay) {
        long donChoXuLy = 0, donDangLam = 0;
        for (TongQuanRepository.DonMonTheoTrangThai dong : tongQuanRepository.demDonMonTheoTrangThai(
                List.of(OrderStatus.PENDING, OrderStatus.PREPARING))) {
            if (dong.getStatus() == OrderStatus.PENDING) donChoXuLy = dong.getSoLuong();
            else donDangLam = dong.getSoLuong();
        }

        long datBanHomNay = 0, datBanChoXacNhan = 0, banDangPhucVu = 0;
        for (TongQuanRepository.DatBanTheoTrangThai dong : tongQuanRepository.demDatBanTrongNgay(homNay)) {
            TableReservationStatus status = dong.getStatus();
            if (status == TableReservationStatus.CANCELLED || status == TableReservationStatus.NO_SHOW) continue;
            datBanHomNay += dong.getSoLuong();
            if (status == TableReservationStatus.PENDING) datBanChoXacNhan = dong.getSoLuong();
            if (status == TableReservationStatus.SEATED) banDangPhucVu = dong.getSoLuong();
        }

        return TongQuanResponse.NhaHangTongQuan.builder()
                .donChoXuLy(donChoXuLy)
                .donDangLam(donDangLam)
                .datBanHomNay(datBanHomNay)
                .datBanChoXacNhan(datBanChoXacNhan)
                .banDangPhucVu(banDangPhucVu)
                .build();
    }
}
