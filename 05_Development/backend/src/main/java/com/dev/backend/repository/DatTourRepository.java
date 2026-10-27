package com.dev.backend.repository;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.entity.DatTour;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DatTourRepository extends JpaRepository<DatTour, String> {

    Optional<DatTour> findByBookingCode(String bookingCode);

    List<DatTour> findByNguoiDungEmailOrderByCreatedAtDesc(String email);

    Page<DatTour> findAllByOrderByCreatedAtDesc(Pageable pageable);

    /** PAY-12: giới hạn số booking chờ thanh toán cùng email / SĐT. */
    long countByContactEmailIgnoreCaseAndStatus(String contactEmail, BookingStatus status);

    long countByContactPhoneAndStatus(String contactPhone, BookingStatus status);

    @Query("""
            SELECT dt FROM DatTour dt
            WHERE dt.lichKhoiHanh.id = :lichId
              AND dt.status NOT IN :excludedStatuses
            """)
    List<DatTour> findByLichKhoiHanhExcludingStatuses(
            @Param("lichId") String lichId,
            @Param("excludedStatuses") List<BookingStatus> excludedStatuses
    );

    /**
     * UC17: đếm số đơn trong danh sách điểm danh của 1 lịch khởi hành, nhóm theo trạng thái.
     * Trả về từng dòng {status, soDon} — dùng để xác định lý do chuyến quá hạn điểm danh
     * (không có khách / chưa điểm danh hết / tất cả vắng mặt).
     */
    @Query("""
            SELECT dt.status, COUNT(dt)
            FROM DatTour dt
            WHERE dt.lichKhoiHanh.id = :lichId
              AND dt.status NOT IN :excludedStatuses
            GROUP BY dt.status
            """)
    List<Object[]> countByStatusForLich(
            @Param("lichId") String lichId,
            @Param("excludedStatuses") List<BookingStatus> excludedStatuses
    );

    boolean existsByLichKhoiHanh_Tour_Id(String tourId);

    boolean existsByLichKhoiHanh_Tour_IdAndStatusIn(String tourId, List<BookingStatus> statuses);

    boolean existsByLichKhoiHanh_Id(String lichKhoiHanhId);

    boolean existsByLichKhoiHanh_IdAndStatusIn(String lichKhoiHanhId, List<BookingStatus> statuses);

    long countByLichKhoiHanh_Tour_IdAndStatusIn(String tourId, List<BookingStatus> statuses);

    /**
     * Admin — danh sách khách đặt tour, lọc theo tour / lịch / trạng thái / từ khóa
     * (mã booking, tên liên hệ, SĐT, email, tên tài khoản).
     */
    @Query(value = """
            SELECT dt FROM DatTour dt
            JOIN dt.lichKhoiHanh l
            JOIN l.tour t
            LEFT JOIN dt.nguoiDung nd
            WHERE (:tourId IS NULL OR t.id = :tourId)
              AND (:lichId IS NULL OR l.id = :lichId)
              AND (:status IS NULL OR dt.status = :status)
              AND (:fromDate IS NULL OR l.departureDate >= :fromDate)
              AND (:toDate IS NULL OR l.departureDate <= :toDate)
              AND (:keyword IS NULL
                   OR LOWER(dt.bookingCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(dt.contactName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR dt.contactPhone LIKE CONCAT('%', :keyword, '%')
                   OR LOWER(nd.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(nd.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY l.departureDate DESC, dt.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(dt) FROM DatTour dt
            JOIN dt.lichKhoiHanh l
            JOIN l.tour t
            LEFT JOIN dt.nguoiDung nd
            WHERE (:tourId IS NULL OR t.id = :tourId)
              AND (:lichId IS NULL OR l.id = :lichId)
              AND (:status IS NULL OR dt.status = :status)
              AND (:fromDate IS NULL OR l.departureDate >= :fromDate)
              AND (:toDate IS NULL OR l.departureDate <= :toDate)
              AND (:keyword IS NULL
                   OR LOWER(dt.bookingCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(dt.contactName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR dt.contactPhone LIKE CONCAT('%', :keyword, '%')
                   OR LOWER(nd.email) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(nd.fullName) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<DatTour> adminSearch(
            @Param("tourId") String tourId,
            @Param("lichId") String lichId,
            @Param("status") BookingStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("keyword") String keyword,
            Pageable pageable
    );

    boolean existsByNguoiDungEmailAndLichKhoiHanhIdAndStatusNotIn(
            String email,
            String lichKhoiHanhId,
            List<BookingStatus> excludedStatuses
    );

    /**
     * Kiểm tra người dùng đã có booking PENDING/CONFIRMED cho cùng lịch khởi hành chưa.
     * Dùng để ngăn đặt trùng tour cùng lịch (BR-BIZ-31 mở rộng).
     */
    boolean existsByNguoiDung_IdAndLichKhoiHanh_IdAndStatusIn(
            String nguoiDungId,
            String lichKhoiHanhId,
            List<BookingStatus> statuses
    );

    boolean existsByNguoiDung_EmailAndLichKhoiHanh_IdAndStatusIn(
            String email,
            String lichKhoiHanhId,
            List<BookingStatus> statuses
    );

    /** UC05: còn booking tour đang hoạt động thì chưa cho xóa tài khoản. */
    boolean existsByNguoiDung_IdAndStatusIn(String nguoiDungId, Collection<BookingStatus> statuses);
}
