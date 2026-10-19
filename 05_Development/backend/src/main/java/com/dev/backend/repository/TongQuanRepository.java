package com.dev.backend.repository;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.HousekeepingStatus;
import com.dev.backend.constant.enums.OccupancyStatus;
import com.dev.backend.constant.enums.OrderStatus;
import com.dev.backend.constant.enums.PaymentScope;
import com.dev.backend.constant.enums.PaymentStatus;
import com.dev.backend.constant.enums.ServiceStatus;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.LichKhoiHanhTour;
import com.dev.backend.entity.Phong;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Truy vấn chỉ-đọc cho trang Tổng quan (dashboard). Gom về một chỗ để không phải sửa repository của từng module
 * và để các số liệu thống kê được tính ở DB thay vì tải toàn bộ danh sách về frontend.
 */
@Repository
public interface TongQuanRepository extends org.springframework.data.repository.Repository<Phong, String> {

    // ---------------------------- Phòng ----------------------------

    @Query("""
            SELECT p.occupancyStatus AS occupancyStatus,
                   p.housekeepingStatus AS housekeepingStatus,
                   p.serviceStatus AS serviceStatus,
                   COUNT(p) AS soLuong
            FROM Phong p
            GROUP BY p.occupancyStatus, p.housekeepingStatus, p.serviceStatus
            """)
    List<PhongTheoTrangThai> demPhongTheoTrangThai();

    // ------------------------ Lễ tân (UC08) ------------------------

    /** Khách đến trong ngày: booking đã xác nhận có ngày nhận phòng = {@code ngay}. */
    @Query("""
            SELECT DISTINCT dp FROM DatPhong dp
            LEFT JOIN FETCH dp.details ct
            LEFT JOIN FETCH ct.hangPhong
            LEFT JOIN FETCH ct.phong
            WHERE dp.status = :status
              AND dp.checkInDate = :ngay
            ORDER BY dp.bookingCode ASC
            """)
    List<DatPhong> findDatPhongNhanPhongTrongNgay(@Param("status") BookingStatus status,
                                                   @Param("ngay") LocalDate ngay);

    /** Khách đang lưu trú (CHECKED_IN) — danh sách khách đi trong ngày được lọc từ đây. */
    @Query("""
            SELECT DISTINCT dp FROM DatPhong dp
            LEFT JOIN FETCH dp.details ct
            LEFT JOIN FETCH ct.hangPhong
            LEFT JOIN FETCH ct.phong
            WHERE dp.status = :status
            ORDER BY dp.checkOutDate ASC, dp.bookingCode ASC
            """)
    List<DatPhong> findDatPhongTheoTrangThai(@Param("status") BookingStatus status);

    @Query("SELECT COUNT(dp) FROM DatPhong dp WHERE dp.status = :status")
    long demDatPhongTheoTrangThai(@Param("status") BookingStatus status);

    // -------------------------- Doanh thu --------------------------

    /** Tiền đã thu (thanh toán thành công) trong khoảng [tu, den); bỏ qua các dòng hoàn tiền. */
    @Query("""
            SELECT t.paymentScope AS paymentScope, t.paidAt AS paidAt, t.amount AS amount
            FROM ThanhToan t
            WHERE t.status = :status
              AND t.paymentScope <> com.dev.backend.constant.enums.PaymentScope.REFUND
              AND t.paidAt >= :tu
              AND t.paidAt < :den
            """)
    List<ThanhToanDaThu> findThanhToanDaThu(@Param("status") PaymentStatus status,
                                            @Param("tu") LocalDateTime tu,
                                            @Param("den") LocalDateTime den);

    // ----------------------------- Tour ----------------------------

    /** Chuyến khởi hành trong ngày; {@code guideId} = null -> mọi chuyến, ngược lại chỉ chuyến của HDV đó. */
    @Query("""
            SELECT l FROM LichKhoiHanhTour l
            JOIN FETCH l.tour
            LEFT JOIN FETCH l.guide g
            WHERE l.departureDate = :ngay
              AND (:guideId IS NULL OR g.id = :guideId)
            ORDER BY l.departureTime ASC
            """)
    List<LichKhoiHanhTour> findChuyenTourTrongNgay(@Param("ngay") LocalDate ngay,
                                                   @Param("guideId") String guideId);

    @Query("SELECT COUNT(dt) FROM DatTour dt WHERE dt.status = :status")
    long demDatTourTheoTrangThai(@Param("status") BookingStatus status);

    // --------------------------- Nhà hàng --------------------------

    @Query("""
            SELECT d.status AS status, COUNT(d) AS soLuong
            FROM DonMon d
            WHERE d.status IN :statuses
            GROUP BY d.status
            """)
    List<DonMonTheoTrangThai> demDonMonTheoTrangThai(@Param("statuses") List<OrderStatus> statuses);

    @Query("""
            SELECT db.status AS status, COUNT(db) AS soLuong
            FROM DatBan db
            WHERE db.reservationDate = :ngay
            GROUP BY db.status
            """)
    List<DatBanTheoTrangThai> demDatBanTrongNgay(@Param("ngay") LocalDate ngay);

    // -------------------------- Projections ------------------------

    interface PhongTheoTrangThai {
        OccupancyStatus getOccupancyStatus();
        HousekeepingStatus getHousekeepingStatus();
        ServiceStatus getServiceStatus();
        Long getSoLuong();
    }

    interface ThanhToanDaThu {
        PaymentScope getPaymentScope();
        LocalDateTime getPaidAt();
        BigDecimal getAmount();
    }

    interface DonMonTheoTrangThai {
        OrderStatus getStatus();
        Long getSoLuong();
    }

    interface DatBanTheoTrangThai {
        TableReservationStatus getStatus();
        Long getSoLuong();
    }
}
