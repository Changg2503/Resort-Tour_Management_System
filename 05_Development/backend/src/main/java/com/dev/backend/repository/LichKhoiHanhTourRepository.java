package com.dev.backend.repository;

import com.dev.backend.constant.enums.DepartureStatus;
import com.dev.backend.entity.LichKhoiHanhTour;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface LichKhoiHanhTourRepository extends JpaRepository<LichKhoiHanhTour, String> {

    /**
     * Lấy danh sách lịch khởi hành còn chỗ của một tour, từ hôm nay trở đi.
     */
    @Query("""
            SELECT l FROM LichKhoiHanhTour l
            LEFT JOIN FETCH l.guide
            WHERE l.tour.id = :tourId
              AND l.departureDate >= :fromDate
              AND l.status = :status
              AND l.bookedSeats < l.capacity
            ORDER BY l.departureDate ASC, l.departureTime ASC
            """)
    List<LichKhoiHanhTour> findAvailableByTour(
            @Param("tourId") String tourId,
            @Param("fromDate") LocalDate fromDate,
            @Param("status") DepartureStatus status
    );

    /** Admin — toàn bộ lịch của tour (mọi trạng thái), mới nhất trước. */
    @Query("""
            SELECT l FROM LichKhoiHanhTour l
            LEFT JOIN FETCH l.guide
            WHERE l.tour.id = :tourId
            ORDER BY l.departureDate DESC, l.departureTime DESC
            """)
    List<LichKhoiHanhTour> findAllByTourForAdmin(@Param("tourId") String tourId);

    /**
     * Khóa dòng khi Admin sửa lịch: chặn UPDATE reserveSeats chạy xen giữa làm mất số chỗ đã bán.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM LichKhoiHanhTour l WHERE l.id = :id")
    Optional<LichKhoiHanhTour> findByIdForUpdate(@Param("id") String id);

    boolean existsByTour_IdAndDepartureDateAndDepartureTime(String tourId, LocalDate date, java.time.LocalTime time);

    /**
     * BR-BIZ-31: trừ chỗ nguyên tử — UPDATE ... WHERE còn đủ chỗ.
     * Lưu ý: MySQL gán SET từ trái sang phải nên status phải tính trước booked_seats.
     * Trả về 0 nếu lịch không còn SCHEDULED hoặc không đủ chỗ (2 khách tranh slot cuối).
     */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE lich_khoi_hanh_tour
               SET status = IF(booked_seats + :n >= capacity, 'FULL', status),
                   booked_seats = booked_seats + :n
             WHERE id = :id
               AND status = 'SCHEDULED'
               AND capacity - booked_seats >= :n
            """, nativeQuery = true)
    int reserveSeats(@Param("id") String id, @Param("n") int n);

    /** Hoàn chỗ khi hủy booking; lịch đang FULL được mở bán lại. */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE lich_khoi_hanh_tour
               SET status = IF(status = 'FULL', 'SCHEDULED', status),
                   booked_seats = GREATEST(booked_seats - :n, 0)
             WHERE id = :id
            """, nativeQuery = true)
    int releaseSeats(@Param("id") String id, @Param("n") int n);

    /**
     * Lịch của hướng dẫn viên theo ngày (dùng cho UC17).
     */
    @Query("""
            SELECT l FROM LichKhoiHanhTour l
            WHERE l.guide.id = :guideId
              AND l.departureDate = :date
            ORDER BY l.departureTime ASC
            """)
    List<LichKhoiHanhTour> findByGuideAndDate(
            @Param("guideId") String guideId,
            @Param("date") LocalDate date
    );

    /**
     * UC17 — lịch được phân công cho HDV trong khoảng ngày (dùng cho mục "Sắp tới").
     */
    @Query("""
            SELECT l FROM LichKhoiHanhTour l
            JOIN FETCH l.tour
            WHERE l.guide.id = :guideId
              AND l.departureDate BETWEEN :fromDate AND :toDate
            ORDER BY l.departureDate ASC, l.departureTime ASC
            """)
    List<LichKhoiHanhTour> findByGuideBetween(
            @Param("guideId") String guideId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate
    );

    /**
     * UC17 (BR17-12): các chuyến có danh sách điểm danh còn mở (SCHEDULED / FULL, hoặc DEPARTED cũ chưa có
     * actual_departure_at) và ngày khởi hành không sau {@code toDate}. Lọc hạn chót điểm danh ở tầng service.
     */
    @Query("""
            SELECT l FROM LichKhoiHanhTour l
            WHERE l.departureDate <= :toDate
              AND (l.status IN (com.dev.backend.constant.enums.DepartureStatus.SCHEDULED,
                                com.dev.backend.constant.enums.DepartureStatus.FULL)
                   OR (l.status = com.dev.backend.constant.enums.DepartureStatus.DEPARTED
                       AND l.actualDepartureAt IS NULL))
            """)
    List<LichKhoiHanhTour> findAttendanceOpenUpTo(@Param("toDate") LocalDate toDate);

    /**
     * Auto-transition SCHEDULED/FULL → DEPARTED cho các lịch đã qua thời điểm khởi hành.
     * departure_time NULL coi là 00:00:00 (đầu ngày).
     * Dùng native query vì cần so sánh kết hợp date + time.
     *
     * @param nowDate ngày hiện tại (VN timezone)
     * @param nowTime giờ hiện tại (VN timezone)
     * @return số dòng đã cập nhật
     */
    @Modifying(flushAutomatically = true)
    @Query(value = """
            UPDATE lich_khoi_hanh_tour
               SET status = 'DEPARTED'
             WHERE status IN ('SCHEDULED', 'FULL')
               AND (
                     departure_date < :nowDate
                  OR (departure_date = :nowDate
                      AND COALESCE(departure_time, '00:00:00') <= :nowTime)
               )
            """, nativeQuery = true)
    int markDepartedBeforeNow(
            @Param("nowDate") LocalDate nowDate,
            @Param("nowTime") java.time.LocalTime nowTime
    );
}

