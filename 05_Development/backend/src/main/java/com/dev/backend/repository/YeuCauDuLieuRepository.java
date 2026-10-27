package com.dev.backend.repository;

import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.constant.enums.DataRequestType;
import com.dev.backend.entity.YeuCauDuLieu;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface YeuCauDuLieuRepository extends JpaRepository<YeuCauDuLieu, String> {
    List<YeuCauDuLieu> findByNguoiDung_IdOrderByRequestedAtDesc(String nguoiDungId);
    List<YeuCauDuLieu> findAllByOrderByRequestedAtDesc();

    List<YeuCauDuLieu> findByStatusOrderByRequestedAtDesc(DataRequestStatus status);

    /** Màn quản trị: lọc theo trạng thái, phân trang. */
    Page<YeuCauDuLieu> findByStatus(DataRequestStatus status, Pageable pageable);

    /** UC05: chặn gửi trùng khi đã có yêu cầu đang RECEIVED/PROCESSING. */
    boolean existsByNguoiDung_IdAndRequestTypeAndStatusIn(String nguoiDungId, DataRequestType requestType,
                                                         Collection<DataRequestStatus> statuses);

    /** Khóa dòng khi duyệt/từ chối/thực thi — tránh 2 Admin xử lý cùng lúc. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select y from YeuCauDuLieu y where y.id = :id")
    Optional<YeuCauDuLieu> findForUpdateById(@Param("id") String id);

    /** EF05-B: yêu cầu chờ duyệt quá hạn chưa cảnh báo. */
    List<YeuCauDuLieu> findByStatusAndRequestedAtLessThanEqualAndEscalatedAtIsNull(DataRequestStatus status,
                                                                                  LocalDateTime requestedBefore);

    /** BR-LEGAL-03: yêu cầu đã duyệt nhưng thực thi lỗi (PROCESSING) để job thử lại. */
    List<YeuCauDuLieu> findByStatus(DataRequestStatus status);
}
