package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.RefreshTokenRepository;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.util.RequestUtils;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * BR-BIZ-03: refresh token 7 ngày, xoay vòng (rotation) mỗi lần dùng, phát hiện dùng lại (reuse detection).
 * - Token gốc: 32 byte ngẫu nhiên (SecureRandom) mã hóa base64url — chỉ nằm trong cookie HttpOnly.
 * - DB chỉ lưu SHA-256 (lộ DB không dùng lại được token).
 */
@Service
@Slf4j
public class RefreshTokenServiceImpl implements RefreshTokenService {

    static final String MSG_INVALID = "Phiên đăng nhập không hợp lệ, vui lòng đăng nhập lại";
    static final String MSG_EXPIRED = "Phiên đăng nhập đã hết hạn, vui lòng đăng nhập lại";

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogService auditLogService;
    private final EntityManager entityManager;
    private final long refreshTtlMs;
    private Clock clock = Clock.systemDefaultZone();
    /** Số giây sau khi thu hồi mà dùng lại token chưa bị coi là reuse (refresh song song nhiều tab). */
    @Value("${app.security.refresh-reuse-grace-seconds:10}")
    private long reuseGraceSeconds = 10;

    public RefreshTokenServiceImpl(RefreshTokenRepository refreshTokenRepository,
                                   AuditLogService auditLogService,
                                   EntityManager entityManager,
                                   @Value("${app.jwt.refresh-expiration-ms:604800000}") long refreshTtlMs) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.entityManager = entityManager;
        this.auditLogService = auditLogService;
        this.refreshTtlMs = refreshTtlMs;
    }

    /** Chỉ dùng trong unit test để giả lập thời gian. */
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    /** Sinh chuỗi ngẫu nhiên 32 byte base64url (dùng chung cho token xác thực email). */
    public static String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Override
    @Transactional
    public String issue(NguoiDung user) {
        String raw = generateRawToken();
        LocalDateTime now = LocalDateTime.now(clock);
        refreshTokenRepository.save(RefreshToken.builder()
                .nguoiDung(user)
                .tokenHash(CryptoService.sha256Hex(raw))
                .expiresAt(now.plus(Duration.ofMillis(refreshTtlMs)))
                .createdIp(RequestUtils.currentClientIp())
                .build());
        return raw;
    }

    /**
     * noRollbackFor: khi phát hiện reuse ta thu hồi toàn bộ token RỒI mới ném 401 —
     * phải commit việc thu hồi, không được rollback.
     */
    @Override
    @Transactional(noRollbackFor = CommonException.class)
    public RotationResult rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new CommonException(HttpStatus.UNAUTHORIZED, MSG_INVALID);
        }
        RefreshToken token = refreshTokenRepository.findByTokenHash(CryptoService.sha256Hex(rawToken))
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, MSG_INVALID));
        // W1-m2: khóa dòng token (SELECT ... FOR UPDATE, đọc lại trạng thái) -> 2 request cùng token không thể
        // cùng thấy "chưa thu hồi" và cùng được cấp token mới; request thứ 2 chờ rồi thấy revokedAt
        entityManager.refresh(token, LockModeType.PESSIMISTIC_WRITE);
        LocalDateTime now = LocalDateTime.now(clock);
        NguoiDung user = token.getNguoiDung();

        if (token.getRevokedAt() != null) {
            // Grace period: token vừa bị thu hồi vài giây trước (thường do nhiều tab refresh cùng lúc) -> 401 thường,
            // KHÔNG coi là tấn công (tránh đăng xuất mọi thiết bị của người dùng hợp lệ)
            if (reuseGraceSeconds > 0 && token.getRevokedAt().plusSeconds(reuseGraceSeconds).isAfter(now)) {
                log.debug("Refresh token vừa thu hồi được dùng lại trong grace period (tokenId={})", token.getId());
                throw new CommonException(HttpStatus.UNAUTHORIZED, MSG_INVALID);
            }
            // BR-BIZ-03: token đã thu hồi mà vẫn bị dùng lại -> nghi bị đánh cắp, thu hồi mọi phiên của user
            int revoked = refreshTokenRepository.revokeAllByUserId(user.getId(), now);
            auditLogService.logAs(user.getId(), null, AuditAction.TOKEN_REFRESH_REUSE_DETECTED,
                    "NGUOI_DUNG", user.getId(), "tokenId=" + token.getId() + ", revokedSessions=" + revoked);
            log.warn("Phát hiện dùng lại refresh token đã thu hồi (tokenId={}, userId={})", token.getId(), user.getId());
            throw new CommonException(HttpStatus.UNAUTHORIZED, MSG_INVALID);
        }
        if (!token.getExpiresAt().isAfter(now)) {
            throw new CommonException(HttpStatus.UNAUTHORIZED, MSG_EXPIRED);
        }

        // Rotation: token cũ hết hiệu lực ngay, cấp token mới
        token.setRevokedAt(now);
        refreshTokenRepository.save(token);
        return new RotationResult(user, issue(user));
    }

    @Override
    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return;
        refreshTokenRepository.findByTokenHash(CryptoService.sha256Hex(rawToken)).ifPresent(t -> {
            if (t.getRevokedAt() == null) {
                t.setRevokedAt(LocalDateTime.now(clock));
                refreshTokenRepository.save(t);
            }
        });
    }

    @Override
    @Transactional
    public void revokeAllForUser(String userId) {
        if (userId == null) return;
        refreshTokenRepository.revokeAllByUserId(userId, LocalDateTime.now(clock));
    }

    /**
     * Dọn token đã hết hạn quá 1 ngày (04:00 hằng ngày). Giữ lại 1 ngày để vẫn phát hiện reuse sát hạn;
     * token đã hết hạn thì dù bị lộ cũng không dùng được.
     */
    @Scheduled(cron = "0 0 4 * * *")
    @Transactional
    public void purgeExpired() {
        int deleted = refreshTokenRepository.deleteExpired(LocalDateTime.now(clock).minusDays(1));
        if (deleted > 0) log.info("Đã xóa {} refresh token hết hạn", deleted);
    }
}
