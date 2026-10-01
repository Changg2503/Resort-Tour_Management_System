package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.repository.DongYDuLieuRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.util.RequestUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ConsentServiceImpl implements ConsentService {

    static final String TARGET_TYPE = "DONG_Y_DU_LIEU";

    private final DongYDuLieuRepository dongYDuLieuRepository;
    private final AuditLogService auditLogService;

    @Override
    @Transactional(readOnly = true)
    public Optional<DongYDuLieu> findActive(String nguoiDungId, ConsentType type) {
        if (nguoiDungId == null || type == null) return Optional.empty();
        return dongYDuLieuRepository
                .findFirstByNguoiDung_IdAndConsentTypeAndGrantedTrueAndRevokedAtIsNullOrderByGrantedAtDesc(nguoiDungId, type);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActive(String nguoiDungId, ConsentType type) {
        return findActive(nguoiDungId, type).isPresent();
    }

    @Override
    @Transactional
    public DongYDuLieu grant(NguoiDung nguoiDung, ConsentType type) {
        Optional<DongYDuLieu> existing = findActive(nguoiDung.getId(), type);
        if (existing.isPresent()) {
            return existing.get();
        }
        // BR-LEGAL-02: ghi timestamp (granted_at) + IP thật của client
        DongYDuLieu saved = dongYDuLieuRepository.save(DongYDuLieu.builder()
                .nguoiDung(nguoiDung)
                .consentType(type)
                .policyVersion(CURRENT_POLICY_VERSION)
                .granted(true)
                .grantedAt(LocalDateTime.now())
                .ipAddress(RequestUtils.currentClientIp())
                .build());
        // BR-LEGAL-05
        auditLogService.log(AuditAction.CONSENT_GRANTED, TARGET_TYPE, nguoiDung.getId(),
                "consentType=" + type + ", policyVersion=" + CURRENT_POLICY_VERSION + ", consentId=" + saved.getId());
        return saved;
    }

    @Override
    @Transactional
    public int revoke(String nguoiDungId, ConsentType type) {
        List<DongYDuLieu> active = dongYDuLieuRepository
                .findByNguoiDung_IdAndConsentTypeAndGrantedTrueAndRevokedAtIsNull(nguoiDungId, type);
        LocalDateTime now = LocalDateTime.now();
        for (DongYDuLieu d : active) {
            d.setGranted(false);
            d.setRevokedAt(now);
        }
        dongYDuLieuRepository.saveAll(active);
        // BR-LEGAL-05
        auditLogService.log(AuditAction.CONSENT_REVOKED, TARGET_TYPE, nguoiDungId,
                "consentType=" + type + ", revokedCount=" + active.size());
        return active.size();
    }
}
