package com.dev.backend.repository;

import com.dev.backend.constant.enums.PurgeQueueStatus;
import com.dev.backend.entity.HangChoXoaDuLieu;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HangChoXoaDuLieuRepository extends JpaRepository<HangChoXoaDuLieu, String> {

    /**
     * Đưa đơn phòng đã kết thúc (CHECKED_OUT / NO_SHOW / CANCELLED) chưa có trong hàng chờ vào hàng chờ.
     * Đơn CHECKED_OUT còn folio OPEN (chưa quyết toán) thì chưa đưa vào. INSERT IGNORE + UNIQUE target -> idempotent.
     */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO hang_cho_xoa_du_lieu (id, target_type, target_id, trigger_status, enqueued_at, due_at, status, attempts)
            SELECT UUID(), 'DAT_PHONG', d.id, d.status, :now, :dueAt, 'SCHEDULED', 0
            FROM dat_phong d
            WHERE d.status IN ('CHECKED_OUT', 'NO_SHOW', 'CANCELLED')
              AND NOT EXISTS (SELECT 1 FROM hang_cho_xoa_du_lieu q WHERE q.target_type = 'DAT_PHONG' AND q.target_id = d.id)
              AND NOT EXISTS (SELECT 1 FROM so_khach s WHERE s.dat_phong_id = d.id AND s.status = 'OPEN')
            """, nativeQuery = true)
    int enqueueEndedRoomBookings(@Param("now") LocalDateTime now, @Param("dueAt") LocalDateTime dueAt);

    /** Như trên cho đơn tour đã kết thúc (COMPLETED / NO_SHOW / CANCELLED). */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO hang_cho_xoa_du_lieu (id, target_type, target_id, trigger_status, enqueued_at, due_at, status, attempts)
            SELECT UUID(), 'DAT_TOUR', t.id, t.status, :now, :dueAt, 'SCHEDULED', 0
            FROM dat_tour t
            WHERE t.status IN ('COMPLETED', 'NO_SHOW', 'CANCELLED')
              AND NOT EXISTS (SELECT 1 FROM hang_cho_xoa_du_lieu q WHERE q.target_type = 'DAT_TOUR' AND q.target_id = t.id)
            """, nativeQuery = true)
    int enqueueEndedTourBookings(@Param("now") LocalDateTime now, @Param("dueAt") LocalDateTime dueAt);

    /** Như trên cho đặt bàn nhà hàng đã kết thúc (COMPLETED / NO_SHOW / CANCELLED). */
    @Modifying
    @Query(value = """
            INSERT IGNORE INTO hang_cho_xoa_du_lieu (id, target_type, target_id, trigger_status, enqueued_at, due_at, status, attempts)
            SELECT UUID(), 'DAT_BAN', b.id, b.status, :now, :dueAt, 'SCHEDULED', 0
            FROM dat_ban b
            WHERE b.status IN ('COMPLETED', 'NO_SHOW', 'CANCELLED')
              AND NOT EXISTS (SELECT 1 FROM hang_cho_xoa_du_lieu q WHERE q.target_type = 'DAT_BAN' AND q.target_id = b.id)
            """, nativeQuery = true)
    int enqueueEndedTableReservations(@Param("now") LocalDateTime now, @Param("dueAt") LocalDateTime dueAt);

    /** Các mục tới hạn để job xóa (theo thứ tự hạn, giới hạn mỗi lượt). */
    @Query("select q.id from HangChoXoaDuLieu q where q.status = :status and q.dueAt <= :now order by q.dueAt asc")
    List<String> findDueIds(@Param("status") PurgeQueueStatus status, @Param("now") LocalDateTime now, Pageable pageable);

    /** Khóa dòng khi xóa / hoãn / gỡ hoãn — tránh job và nhân viên xử lý cùng lúc. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select q from HangChoXoaDuLieu q where q.id = :id")
    Optional<HangChoXoaDuLieu> findForUpdateById(@Param("id") String id);

    /**
     * Màn quản trị: lọc trạng thái + mã đơn (phòng hoặc tour) + chỉ đơn khách yêu cầu xóa ngay.
     * code đã kèm ký tự % hoặc null; requestedOnly = false / dueBefore = null thì không lọc.
     */
    @Query(value = """
            select q from HangChoXoaDuLieu q
            where (:status is null or q.status = :status)
              and (:requestedOnly = false or q.purgeRequestedAt is not null)
              and (:dueBefore is null or q.dueAt <= :dueBefore)
              and (:code is null
                   or q.targetId in (select d.id from DatPhong d where d.bookingCode like :code)
                   or q.targetId in (select t.id from DatTour t where t.bookingCode like :code))
            """,
            countQuery = """
            select count(q) from HangChoXoaDuLieu q
            where (:status is null or q.status = :status)
              and (:requestedOnly = false or q.purgeRequestedAt is not null)
              and (:dueBefore is null or q.dueAt <= :dueBefore)
              and (:code is null
                   or q.targetId in (select d.id from DatPhong d where d.bookingCode like :code)
                   or q.targetId in (select t.id from DatTour t where t.bookingCode like :code))
            """)
    Page<HangChoXoaDuLieu> search(@Param("status") PurgeQueueStatus status, @Param("code") String code,
                                  @Param("requestedOnly") boolean requestedOnly,
                                  @Param("dueBefore") LocalDateTime dueBefore, Pageable pageable);

    long countByStatus(PurgeQueueStatus status);

    long countByStatusAndPurgeRequestedAtIsNotNull(PurgeQueueStatus status);

    long countByStatusAndDueAtBefore(PurgeQueueStatus status, LocalDateTime before);
}
