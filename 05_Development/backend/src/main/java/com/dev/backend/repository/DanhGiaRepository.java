package com.dev.backend.repository;

import com.dev.backend.constant.enums.ReviewTargetType;
import com.dev.backend.entity.DanhGia;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/**
 * Đánh giá tour (UC18, UC19). danh_gia không có cột status — trạng thái suy ra:
 * PENDING_MODERATION = is_visible = 0 AND moderated_at IS NULL,
 * APPROVED = is_visible = 1, HIDDEN = is_visible = 0 AND moderated_at IS NOT NULL.
 */
@Repository
public interface DanhGiaRepository extends JpaRepository<DanhGia, String> {

    /** BR-BIZ-36: mỗi booking chỉ gửi 1 review. */
    boolean existsByTargetTypeAndTargetIdAndNguoiDung_Id(
            ReviewTargetType targetType, String targetId, String nguoiDungId);

    /** Review của khách cho các booking — đánh dấu "đã đánh giá" ở trang Booking của tôi. */
    List<DanhGia> findByTargetTypeAndNguoiDung_IdAndTargetIdIn(
            ReviewTargetType targetType, String nguoiDungId, Collection<String> targetIds);

    /** Public: review đã duyệt của một tour (targetId = dat_tour.id thuộc tour). */
    @Query(value = """
            SELECT dg FROM DanhGia dg
            WHERE dg.targetType = com.dev.backend.constant.enums.ReviewTargetType.TOUR
              AND dg.isVisible = true
              AND dg.targetId IN (SELECT dt.id FROM DatTour dt WHERE dt.lichKhoiHanh.tour.id = :tourId)
            ORDER BY dg.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(dg) FROM DanhGia dg
            WHERE dg.targetType = com.dev.backend.constant.enums.ReviewTargetType.TOUR
              AND dg.isVisible = true
              AND dg.targetId IN (SELECT dt.id FROM DatTour dt WHERE dt.lichKhoiHanh.tour.id = :tourId)
            """)
    Page<DanhGia> findPublicTourReviews(@Param("tourId") String tourId, Pageable pageable);

    /** Điểm trung bình các review đã duyệt của tour (null nếu chưa có). */
    @Query("""
            SELECT AVG(dg.rating) FROM DanhGia dg
            WHERE dg.targetType = com.dev.backend.constant.enums.ReviewTargetType.TOUR
              AND dg.isVisible = true
              AND dg.targetId IN (SELECT dt.id FROM DatTour dt WHERE dt.lichKhoiHanh.tour.id = :tourId)
            """)
    Double avgTourRating(@Param("tourId") String tourId);

    @Query("""
            SELECT COUNT(dg) FROM DanhGia dg
            WHERE dg.targetType = com.dev.backend.constant.enums.ReviewTargetType.TOUR
              AND dg.isVisible = true
              AND dg.targetId IN (SELECT dt.id FROM DatTour dt WHERE dt.lichKhoiHanh.tour.id = :tourId)
            """)
    long countTourReviews(@Param("tourId") String tourId);

    /**
     * UC19 — Admin: review tour lọc theo trạng thái (null = tất cả),
     * ưu tiên PENDING_MODERATION lên đầu, sau đó mới nhất trước.
     */
    @Query(value = """
            SELECT dg FROM DanhGia dg
            WHERE dg.targetType = com.dev.backend.constant.enums.ReviewTargetType.TOUR
              AND (:status IS NULL
                   OR (:status = 'PENDING_MODERATION' AND dg.isVisible = false AND dg.moderatedAt IS NULL)
                   OR (:status = 'APPROVED' AND dg.isVisible = true)
                   OR (:status = 'HIDDEN' AND dg.isVisible = false AND dg.moderatedAt IS NOT NULL))
            ORDER BY CASE WHEN dg.isVisible = false AND dg.moderatedAt IS NULL THEN 0 ELSE 1 END,
                     dg.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(dg) FROM DanhGia dg
            WHERE dg.targetType = com.dev.backend.constant.enums.ReviewTargetType.TOUR
              AND (:status IS NULL
                   OR (:status = 'PENDING_MODERATION' AND dg.isVisible = false AND dg.moderatedAt IS NULL)
                   OR (:status = 'APPROVED' AND dg.isVisible = true)
                   OR (:status = 'HIDDEN' AND dg.isVisible = false AND dg.moderatedAt IS NOT NULL))
            """)
    Page<DanhGia> findTourReviewsForAdmin(@Param("status") String status, Pageable pageable);
}
