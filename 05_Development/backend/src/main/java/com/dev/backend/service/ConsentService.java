package com.dev.backend.service;

import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.NguoiDung;

import java.util.Optional;

/**
 * BR-LEGAL-02 (NĐ 356/2025, Điều 6): quản lý đồng ý tường minh — ghi timestamp + IP thật, thu hồi.
 */
public interface ConsentService {

    /** Phiên bản chính sách hiện hành lưu vào dong_y_du_lieu.policy_version. */
    String CURRENT_POLICY_VERSION = "ND356/2025-v1";

    Optional<DongYDuLieu> findActive(String nguoiDungId, ConsentType type);

    boolean hasActive(String nguoiDungId, ConsentType type);

    /**
     * Ghi consent (IP lấy từ request hiện tại) + audit CONSENT_GRANTED.
     * Nếu đã có consent còn hiệu lực thì trả lại bản đó (không tạo trùng).
     */
    DongYDuLieu grant(NguoiDung nguoiDung, ConsentType type);

    /** Thu hồi mọi consent còn hiệu lực của loại này (revoked_at=now, granted=false) + audit CONSENT_REVOKED. Trả số bản ghi bị thu hồi. */
    int revoke(String nguoiDungId, ConsentType type);
}
