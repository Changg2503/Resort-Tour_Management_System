package com.dev.backend.repository;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * JpaRepository            : có sẵn save / findById / findAll / delete...
 * JpaSpecificationExecutor : bắt buộc, vì BaseServiceImpl dùng để filter.
 * ID là String vì cột id của DB là CHAR(36) UUID.
 */
@Repository
public interface NguoiDungRepository extends JpaRepository<NguoiDung, String>,
        JpaSpecificationExecutor<NguoiDung> {

    Optional<NguoiDung> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Khóa dòng khi cập nhật bộ đếm đăng nhập sai (BR-BIZ-02) — tránh đếm thiếu khi nhiều request song song. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from NguoiDung u where u.email = :email")
    Optional<NguoiDung> findForUpdateByEmail(@Param("email") String email);

    /**
     * Khóa các ADMIN đang ACTIVE (SELECT ... FOR UPDATE) trước khi hạ vai trò / vô hiệu hóa 1 ADMIN,
     * để 2 thao tác đồng thời không làm số ADMIN ACTIVE < 2 (BR-BIZ-06).
     */
    // Native SQL: Hibernate 7 không hỗ trợ PESSIMISTIC_WRITE trên JPQL có JOIN collection + quan hệ OneToOne
    // (lỗi "Unable to determine TableReference (ho_so_khach)" — phát hiện khi test với MySQL thật).
    @Query(value = "SELECT u.* FROM nguoi_dung u "
            + "JOIN nguoi_dung_vai_tro x ON x.nguoi_dung_id = u.id "
            + "JOIN vai_tro v ON v.id = x.vai_tro_id "
            + "WHERE v.code = 'ADMIN' AND u.status = 'ACTIVE' "
            + "FOR UPDATE OF u", nativeQuery = true)
    List<NguoiDung> lockActiveAdmins();

    @Query("SELECT nd FROM NguoiDung nd JOIN nd.roles r WHERE r.code = :roleCode AND nd.status = :status")
    List<NguoiDung> findByRoleCodeAndStatus(@Param("roleCode") String roleCode,
                                             @Param("status") UserStatus status);
}
