package com.dev.backend.service.entities;


import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.dto.request.ChangePasswordRequest;
import com.dev.backend.dto.request.UpdateNguoiDungRequest;
import com.dev.backend.dto.response.NguoiDungResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.NguoiDungMapper;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.service.impl.BaseServiceImpl;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * API "của tôi" cho người dùng đã đăng nhập.
 * Chống IDOR: chủ thể LUÔN lấy từ SecurityUtils.requireCurrentUser(), không nhận email/id từ client.
 */
@Service
public class NguoiDungService extends BaseServiceImpl<NguoiDung, String> {

    static final String TARGET_TYPE = "NGUOI_DUNG";

    private final NguoiDungRepository nguoiDungRepository;
    private final NguoiDungMapper nguoiDungMapper;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final RefreshTokenService refreshTokenService;

    @PersistenceContext
    private EntityManager entityManager;

    // W1-m6: dùng chung ngưỡng khóa với đăng nhập (BR-BIZ-02)
    @Value("${app.security.lockout.max-attempts:5}")
    private int maxAttempts = 5;
    @Value("${app.security.lockout.lock-minutes:15}")
    private int lockMinutes = 15;

    // Phải tự viết constructor để gọi super(repository) — Lombok không làm được
    public NguoiDungService(NguoiDungRepository nguoiDungRepository,
                            NguoiDungMapper nguoiDungMapper,
                            PasswordEncoder passwordEncoder,
                            AuditLogService auditLogService,
                            RefreshTokenService refreshTokenService) {
        super(nguoiDungRepository);          // BaseServiceImpl lấy repo này để làm CRUD + filter
        this.nguoiDungRepository = nguoiDungRepository;
        this.nguoiDungMapper = nguoiDungMapper;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.refreshTokenService = refreshTokenService;
    }

    @Override
    protected EntityManager getEntityManager() {
        return entityManager;
    }

    /**
     * GET /api/user/user/{id}: chỉ chính chủ hoặc ADMIN/MANAGER (BR-LEGAL-06).
     * Kiểm tra quyền TRƯỚC khi tra DB để không lộ id nào tồn tại.
     */
    @Transactional(readOnly = true)
    public NguoiDungResponse userDetail(String id) {
        String currentId = SecurityUtils.currentUserId().orElse(null);
        if (!Objects.equals(id, currentId) && !hasAuthority("ROLE_ADMIN", "ROLE_MANAGER")) {
            throw new CommonException(HttpStatus.FORBIDDEN, "Bạn không có quyền xem thông tin người dùng này");
        }
        NguoiDung nguoiDung = nguoiDungRepository.findById(id)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy người dùng"));
        return nguoiDungMapper.toResponse(nguoiDung);
    }

    /** GET /api/user/me */
    @Transactional(readOnly = true)
    public NguoiDungResponse getMe() {
        return nguoiDungMapper.toResponse(loadCurrentUser());
    }

    /** PUT /api/user/me — chỉ họ tên + SĐT; không đổi email/mật khẩu. */
    @Transactional
    public NguoiDungResponse updateMe(UpdateNguoiDungRequest request) {
        NguoiDung me = loadCurrentUser();
        String fullName = request.getFullName().trim();
        String phone = blankToNull(request.getPhone());

        List<String> changed = new ArrayList<>();
        if (!Objects.equals(me.getFullName(), fullName)) changed.add("fullName");
        if (!Objects.equals(me.getPhone(), phone)) changed.add("phone");

        me.setFullName(fullName);
        me.setPhone(phone);
        NguoiDung saved = nguoiDungRepository.save(me);

        // BR-LEGAL-05: chỉ ghi tên trường, không ghi giá trị (PII)
        auditLogService.log(AuditAction.PROFILE_UPDATE, TARGET_TYPE, me.getId(),
                "fields=" + String.join(",", changed));
        return nguoiDungMapper.toResponse(saved);
    }

    /**
     * POST /api/user/me/change-password — cũng dùng cho đổi mật khẩu tạm bắt buộc (UC03 bước 5).
     * Thành công: bỏ cờ mustChangePassword, reset bộ đếm sai, thu hồi mọi refresh token (BR-BIZ-03).
     * W1-m6: sai mật khẩu hiện tại dùng CHUNG bộ đếm failedLoginCount/lockedUntil với đăng nhập (BR-BIZ-02):
     * mỗi {maxAttempts} lần sai -> khóa tạm {lockMinutes} phút (cả đổi mật khẩu lẫn đăng nhập -> 423).
     * Khóa dòng (findForUpdateByEmail) để request song song không đếm thiếu; noRollbackFor để bộ đếm được lưu khi ném lỗi.
     */
    @Transactional(noRollbackFor = CommonException.class)
    public void changeMyPassword(ChangePasswordRequest request) {
        String email = SecurityUtils.requireCurrentUser().getEmail();
        NguoiDung me = nguoiDungRepository.findForUpdateByEmail(email)
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Bạn chưa đăng nhập"));
        verifyPasswordWithLockout(me, request.getCurrentPassword(), "Mật khẩu hiện tại không đúng", "change-password");
        if (passwordEncoder.matches(request.getNewPassword(), me.getPasswordHash())) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Mật khẩu mới phải khác mật khẩu hiện tại");
        }
        // BR-BIZ-01: BCrypt qua bean PasswordEncoder
        me.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        me.setMustChangePassword(false);
        me.setFailedLoginCount(0);
        me.setLockedUntil(null);
        nguoiDungRepository.save(me);

        refreshTokenService.revokeAllForUser(me.getId());
        auditLogService.log(AuditAction.PASSWORD_CHANGED, TARGET_TYPE, me.getId(), "self");
    }

    /**
     * W1-m6: kiểm tra mật khẩu người dùng NHẬP LẠI khi đã đăng nhập (đổi mật khẩu, xác nhận xóa dữ liệu UC05),
     * dùng chung bộ đếm failedLoginCount/lockedUntil với đăng nhập (BR-BIZ-02): đang khóa tạm -> 423 (không so mật khẩu);
     * sai -> tăng bộ đếm, mỗi {maxAttempts} lần sai -> khóa tạm {lockMinutes} phút (423), còn lại 400 {wrongMessage}.
     * Người gọi nên khóa dòng user (findForUpdateByEmail) và có transaction noRollbackFor = CommonException
     * để bộ đếm được lưu khi ném lỗi.
     */
    @Transactional(noRollbackFor = CommonException.class)
    public void verifyPasswordWithLockout(NguoiDung user, String rawPassword, String wrongMessage, String source) {
        LocalDateTime now = LocalDateTime.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            throw lockedException(user);
        }
        if (passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            return;
        }
        int count = (user.getFailedLoginCount() == null ? 0 : user.getFailedLoginCount()) + 1;
        user.setFailedLoginCount(count);
        boolean lockNow = count % maxAttempts == 0;
        if (lockNow) user.setLockedUntil(now.plusMinutes(lockMinutes));
        nguoiDungRepository.save(user);
        if (lockNow) {
            auditLogService.log(AuditAction.ACCOUNT_TEMP_LOCKED, TARGET_TYPE, user.getId(),
                    "source=" + source + ", failedCount=" + count + ", lockMinutes=" + lockMinutes);
            throw lockedException(user);
        }
        throw new CommonException(HttpStatus.BAD_REQUEST, wrongMessage);
    }

    private static CommonException lockedException(NguoiDung user) {
        return new CommonException(HttpStatus.LOCKED, "Bạn đã nhập sai mật khẩu nhiều lần. Thử lại sau "
                + user.getLockedUntil().format(DateTimeFormatter.ofPattern("HH:mm")));
    }

    private NguoiDung loadCurrentUser() {
        String id = SecurityUtils.requireCurrentUser().getId();
        return nguoiDungRepository.findById(id)
                .orElseThrow(() -> new CommonException(HttpStatus.UNAUTHORIZED, "Bạn chưa đăng nhập"));
    }

    /** Đọc authority trực tiếp từ SecurityContext (không phụ thuộc kiểu principal). */
    private static boolean hasAuthority(String... authorities) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) return false;
        return auth.getAuthorities().stream()
                .anyMatch(a -> List.of(authorities).contains(a.getAuthority()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
