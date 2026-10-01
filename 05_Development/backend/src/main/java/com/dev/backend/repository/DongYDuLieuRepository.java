package com.dev.backend.repository;

import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.entity.DongYDuLieu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DongYDuLieuRepository extends JpaRepository<DongYDuLieu, String> {
    List<DongYDuLieu> findByNguoiDung_Id(String nguoiDungId);

    /** BR-LEGAL-02: consent còn hiệu lực = granted=true và chưa thu hồi; lấy bản mới nhất. */
    Optional<DongYDuLieu> findFirstByNguoiDung_IdAndConsentTypeAndGrantedTrueAndRevokedAtIsNullOrderByGrantedAtDesc(
            String nguoiDungId, ConsentType consentType);

    /** Tất cả consent còn hiệu lực của 1 loại (dùng khi thu hồi). */
    List<DongYDuLieu> findByNguoiDung_IdAndConsentTypeAndGrantedTrueAndRevokedAtIsNull(
            String nguoiDungId, ConsentType consentType);
}
