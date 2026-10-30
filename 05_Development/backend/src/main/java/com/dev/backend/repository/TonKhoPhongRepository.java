package com.dev.backend.repository;

import com.dev.backend.dto.response.HangPhongAvailabilityProjection;
import com.dev.backend.entity.HangPhongNgayId;
import com.dev.backend.entity.TonKhoPhong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

/**
 * Tồn kho phòng theo (hạng phòng, ngày). Giữ chỗ / nhả chỗ bằng UPDATE nguyên tử — cùng nguyên lý
 * sp_giu_cho_phong trong DB: 2 khách tranh phòng cuối thì chỉ 1 UPDATE thỏa điều kiện sold + K <= allotment.
 */
@Repository
public interface TonKhoPhongRepository extends JpaRepository<TonKhoPhong, HangPhongNgayId> {

    /**
     * Tạo dòng tồn kho còn thiếu cho các đêm [checkIn, checkOut) (dữ liệu seed chỉ khởi tạo ~90 ngày).
     * allotment = số phòng IN_SERVICE của hạng; dòng đã có giữ nguyên (INSERT IGNORE).
     */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO ton_kho_phong (hang_phong_id, stay_date, allotment, sold)
            SELECT h.id, d.dt, COUNT(p.id), 0
            FROM hang_phong h
            JOIN phong p ON p.hang_phong_id = h.id AND p.service_status = 'IN_SERVICE'
            JOIN (
                WITH RECURSIVE seq AS (
                    SELECT CAST(:checkIn AS DATE) AS dt
                    UNION ALL
                    SELECT dt + INTERVAL 1 DAY FROM seq WHERE dt + INTERVAL 1 DAY < :checkOut
                )
                SELECT dt FROM seq
            ) d
            WHERE h.id = :hangPhongId
            GROUP BY h.id, d.dt
            """, nativeQuery = true)
    int khoiTaoNeuThieu(@Param("hangPhongId") String hangPhongId,
                        @Param("checkIn") LocalDate checkIn,
                        @Param("checkOut") LocalDate checkOut);

    /**
     * @trace UC07, UC08 | BR-BIZ-12, BR-BIZ-21
     * Đồng bộ allotment các đêm từ ngày `from` với số phòng IN_SERVICE hiện tại của hạng — gọi mỗi khi phòng
     * được thêm / xóa / đổi hạng / đổi trạng thái vận hành. Không hạ thấp hơn sold (đơn đã bán vẫn giữ, chỉ
     * chặn bán thêm) để không vi phạm CHECK sold <= allotment.
     */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong tk
            SET tk.allotment = GREATEST(tk.sold, (
                SELECT COUNT(*) FROM phong p
                WHERE p.hang_phong_id = tk.hang_phong_id AND p.service_status = 'IN_SERVICE'))
            WHERE tk.hang_phong_id = :hangPhongId
              AND tk.stay_date >= :from
            """, nativeQuery = true)
    int dongBoAllotment(@Param("hangPhongId") String hangPhongId, @Param("from") LocalDate from);

    /** Như dongBoAllotment nhưng cho mọi hạng phòng — chạy khi khởi động để sửa dữ liệu tồn kho đã lệch. */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong tk
            SET tk.allotment = GREATEST(tk.sold, (
                SELECT COUNT(*) FROM phong p
                WHERE p.hang_phong_id = tk.hang_phong_id AND p.service_status = 'IN_SERVICE'))
            WHERE tk.stay_date >= :from
            """, nativeQuery = true)
    int dongBoAllotmentTatCa(@Param("from") LocalDate from);

    /** Số đêm từ `from` mà số phòng đã bán > số phòng đang hoạt động (phải sắp xếp lại đơn). */
    @Query(value = """
            SELECT COUNT(*) FROM ton_kho_phong tk
            WHERE tk.hang_phong_id = :hangPhongId
              AND tk.stay_date >= :from
              AND tk.sold > (SELECT COUNT(*) FROM phong p
                             WHERE p.hang_phong_id = tk.hang_phong_id AND p.service_status = 'IN_SERVICE')
            """, nativeQuery = true)
    long countDemDaBanVuotSoPhong(@Param("hangPhongId") String hangPhongId, @Param("from") LocalDate from);

    /**
     * @trace UC06, UC07 | BR-BIZ-11, BR-BIZ-12
     * Lấy số phòng trống khả dụng nhỏ nhất trong khoảng [checkIn, checkOut) cho danh sách hạng phòng.
     * Triệt tiêu hoàn toàn N+1 query: chỉ 1 lần truy vấn DB duy nhất cho toàn bộ catalog.
     */
    @Query(value = """
            SELECT h.id AS hangPhongId,
                   CAST(COALESCE(
                       MIN(tk.allotment - tk.sold),
                       (SELECT COUNT(p.id) FROM phong p WHERE p.hang_phong_id = h.id AND p.service_status = 'IN_SERVICE')
                   ) AS SIGNED) AS soPhongTrong
            FROM hang_phong h
            LEFT JOIN ton_kho_phong tk ON tk.hang_phong_id = h.id 
                 AND tk.stay_date >= :checkIn AND tk.stay_date < :checkOut
            WHERE h.id IN (:hangPhongIds)
            GROUP BY h.id
            """, nativeQuery = true)
    List<HangPhongAvailabilityProjection> findAvailabilityByRange(
            @Param("hangPhongIds") List<String> hangPhongIds,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut);

    /** Giữ 1 phòng cho mỗi đêm còn trống. Trả số đêm giữ được — khác số đêm cần đặt nghĩa là có đêm đã hết phòng. */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong
            SET sold = sold + 1
            WHERE hang_phong_id = :hangPhongId
              AND stay_date >= :checkIn
              AND stay_date < :checkOut
              AND sold + 1 <= allotment
            """, nativeQuery = true)
    int giuCho(@Param("hangPhongId") String hangPhongId,
               @Param("checkIn") LocalDate checkIn,
               @Param("checkOut") LocalDate checkOut);

    /**
     * @trace UC07, UC08 | BR-BIZ-12, BR-BIZ-13
     * Giữ nguyên tử K phòng cho mỗi đêm còn trống. Trả về số đêm giữ thành công.
     */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong
            SET sold = sold + :soLuong
            WHERE hang_phong_id = :hangPhongId
              AND stay_date >= :checkIn
              AND stay_date < :checkOut
              AND (sold + :soLuong) <= allotment
            """, nativeQuery = true)
    int giuChoSoLuong(@Param("hangPhongId") String hangPhongId,
                      @Param("checkIn") LocalDate checkIn,
                      @Param("checkOut") LocalDate checkOut,
                      @Param("soLuong") int soLuong);

    /** Trả lại 1 phòng cho các đêm [from, to) — đơn hết hạn / khách bỏ đơn chưa thanh toán / đổi ngày. */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong
            SET sold = sold - 1
            WHERE hang_phong_id = :hangPhongId
              AND stay_date >= :from
              AND stay_date < :to
              AND sold > 0
            """, nativeQuery = true)
    int traCho(@Param("hangPhongId") String hangPhongId,
               @Param("from") LocalDate from,
               @Param("to") LocalDate to);

    /**
     * @trace UC07, UC08 | BR-BIZ-12
     * Hoàn trả K phòng cho các đêm [from, to) khi huỷ đơn hoặc đổi ngày.
     */
    @Modifying
    @Query(value = """
            UPDATE ton_kho_phong
            SET sold = GREATEST(0, sold - :soLuong)
            WHERE hang_phong_id = :hangPhongId
              AND stay_date >= :from
              AND stay_date < :to
            """, nativeQuery = true)
    int traChoSoLuong(@Param("hangPhongId") String hangPhongId,
                      @Param("from") LocalDate from,
                      @Param("to") LocalDate to,
                      @Param("soLuong") int soLuong);
}
