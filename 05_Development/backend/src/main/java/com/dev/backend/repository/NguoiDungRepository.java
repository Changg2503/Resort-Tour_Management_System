package com.dev.backend.repository;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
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

    @Query("SELECT nd FROM NguoiDung nd JOIN nd.roles r WHERE r.code = :roleCode AND nd.status = :status")
    List<NguoiDung> findByRoleCodeAndStatus(@Param("roleCode") String roleCode,
                                             @Param("status") UserStatus status);
}
