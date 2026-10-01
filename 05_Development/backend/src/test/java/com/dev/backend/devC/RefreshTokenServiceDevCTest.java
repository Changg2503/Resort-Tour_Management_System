package com.dev.backend.devC;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.RefreshTokenRepository;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.service.impl.RefreshTokenServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.InOrder;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Dev C — BR-BIZ-03: refresh token 7 ngày, lưu SHA-256, rotation, phát hiện reuse. */
class RefreshTokenServiceDevCTest {

    private final Map<String, RefreshToken> store = new ConcurrentHashMap<>();
    private RefreshTokenRepository repo;
    private AuditLogService audit;
    private RefreshTokenServiceImpl service;
    private MutableClock clock;
    private NguoiDung user;
    private EntityManager em;

    @BeforeEach
    void setUp() {
        repo = mock(RefreshTokenRepository.class);
        audit = mock(AuditLogService.class);
        when(repo.save(any(RefreshToken.class))).thenAnswer(i -> {
            RefreshToken t = i.getArgument(0);
            if (t.getId() == null) t.setId("rt-" + store.size());
            store.put(t.getTokenHash(), t);
            return t;
        });
        when(repo.findByTokenHash(anyString())).thenAnswer(i -> Optional.ofNullable(store.get(i.<String>getArgument(0))));
        when(repo.revokeAllByUserId(anyString(), any())).thenAnswer(i -> {
            int n = 0;
            for (RefreshToken t : store.values()) {
                if (t.getNguoiDung().getId().equals(i.getArgument(0)) && t.getRevokedAt() == null) {
                    t.setRevokedAt(i.getArgument(1));
                    n++;
                }
            }
            return n;
        });
        em = mock(EntityManager.class);
        service = new RefreshTokenServiceImpl(repo, audit, em, 604_800_000L);
        clock = new MutableClock(Instant.parse("2026-09-24T03:00:00Z"));
        service.setClock(clock);
        user = NguoiDung.builder().email("a@example.com").build();
        user.setId("user-1");
    }

    @Test
    void issue_storesOnlySha256_andExpiresIn7Days() {
        String raw = service.issue(user);
        assertThat(raw).matches("[A-Za-z0-9_-]{43}");
        assertThat(store).doesNotContainKey(raw).containsKey(CryptoService.sha256Hex(raw));
        RefreshToken t = store.get(CryptoService.sha256Hex(raw));
        assertThat(t.getExpiresAt()).isEqualTo(LocalDateTime.now(clock).plusDays(7));
        assertThat(service.issue(user)).isNotEqualTo(raw);
    }

    @Test
    void rotate_locksTokenRowBeforeCheckingRevocation() {
        // W1-m2: SELECT ... FOR UPDATE + đọc lại trước khi kiểm tra/thu hồi -> 2 request cùng token không cùng được cấp mới
        String raw = service.issue(user);
        RefreshToken t = store.get(CryptoService.sha256Hex(raw));
        service.rotate(raw);
        InOrder order = inOrder(em, repo);
        order.verify(em).refresh(t, LockModeType.PESSIMISTIC_WRITE);
        order.verify(repo).save(t);
    }

    @Test
    void rotate_revokesOldAndIssuesNew() {
        String raw = service.issue(user);
        RefreshTokenService.RotationResult r = service.rotate(raw);
        assertThat(r.user()).isSameAs(user);
        assertThat(r.newRawToken()).isNotEqualTo(raw);
        assertThat(store.get(CryptoService.sha256Hex(raw)).getRevokedAt()).isNotNull();
        assertThat(store.get(CryptoService.sha256Hex(r.newRawToken())).getRevokedAt()).isNull();
        // token mới dùng tiếp được
        assertThat(service.rotate(r.newRawToken()).user()).isSameAs(user);
    }

    @Test
    void reuseOfRotatedToken_revokesAllSessions_andAudits() {
        String raw = service.issue(user);
        String otherSession = service.issue(user);
        String rotated = service.rotate(raw).newRawToken();

        clock.advance(Duration.ofSeconds(11));   // quá grace period 10 giây
        CommonException ex = catchThrowableOfType(CommonException.class, () -> service.rotate(raw));
        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(repo).revokeAllByUserId(eq("user-1"), any());
        verify(audit).logAs(eq("user-1"), any(), eq(AuditAction.TOKEN_REFRESH_REUSE_DETECTED), eq("NGUOI_DUNG"), eq("user-1"), anyString());
        // mọi phiên (kể cả token vừa xoay và phiên khác) đều bị thu hồi
        assertThat(catchThrowableOfType(CommonException.class, () -> service.rotate(rotated))).isNotNull();
        assertThat(catchThrowableOfType(CommonException.class, () -> service.rotate(otherSession))).isNotNull();
    }

    @Test
    void reuseWithinGracePeriod_plain401_noRevokeAll() {
        // 2 tab refresh gần như cùng lúc: tab thứ 2 dùng token vừa xoay -> 401 thường, không đăng xuất mọi phiên
        String raw = service.issue(user);
        String rotated = service.rotate(raw).newRawToken();
        clock.advance(Duration.ofSeconds(3));
        CommonException ex = catchThrowableOfType(CommonException.class, () -> service.rotate(raw));
        assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(repo, never()).revokeAllByUserId(anyString(), any());
        verify(audit, never()).logAs(any(), any(), eq(AuditAction.TOKEN_REFRESH_REUSE_DETECTED), any(), any(), any());
        assertThat(service.rotate(rotated).user()).isSameAs(user);   // phiên hợp lệ vẫn dùng tiếp được
    }

    @Test
    void expiredUnknownBlankToken_401() {
        String raw = service.issue(user);
        clock.advance(Duration.ofDays(7).plusSeconds(1));
        assertThat(catchThrowableOfType(CommonException.class, () -> service.rotate(raw)).getHttpStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(catchThrowableOfType(CommonException.class, () -> service.rotate("khong-ton-tai")).getHttpStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(catchThrowableOfType(CommonException.class, () -> service.rotate(" ")).getHttpStatus())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(repo, never()).revokeAllByUserId(anyString(), any());
    }

    @Test
    void revoke_logout_thenRotateFails() {
        String raw = service.issue(user);
        service.revoke(raw);
        service.revoke("khong-ton-tai");   // không lỗi
        service.revoke(null);
        assertThat(catchThrowableOfType(CommonException.class, () -> service.rotate(raw))).isNotNull();
    }

    @Test
    void revokeAllForUser_delegatesToRepository() {
        service.issue(user);
        service.revokeAllForUser("user-1");
        assertThat(store.values()).allMatch(t -> t.getRevokedAt() != null);
    }

    @Test
    void rotate_doesNotRollbackRevocationOnCommonException() throws Exception {
        Transactional tx = RefreshTokenServiceImpl.class.getMethod("rotate", String.class).getAnnotation(Transactional.class);
        assertThat(tx.noRollbackFor()).contains(CommonException.class);
    }
}
