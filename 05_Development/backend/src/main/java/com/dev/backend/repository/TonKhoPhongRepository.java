package com.dev.backend.repository;

import com.dev.backend.entity.HangPhongNgayId;
import com.dev.backend.entity.TonKhoPhong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

/**
 * Tồn kho phòng theo (hạng phòng, ngày). Giữ chỗ / nhả chỗ bằng UPDATE nguyên tử — cùng nguyên lý
 * sp_giu_cho_phong trong DB: 2 khách tranh phòng cuối thì chỉ 1 UPDATE thỏa điều kiện sold + 1 <= allotment.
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
}
