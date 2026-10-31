package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.LoginRequest;
import com.dev.backend.dto.request.RegisterRequest;
import com.dev.backend.dto.response.ForgotPasswordResponse;
import com.dev.backend.dto.response.LoginResponse;
import com.dev.backend.dto.response.RegisterResponse;
import com.dev.backend.dto.response.ResendVerificationResponse;
import com.dev.backend.dto.response.VerifyEmailResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.mapper.NguoiDungMapper;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.VaiTroRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.JwtTokenProvider;
import com.dev.backend.security.TokenBlacklistService;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.AuthService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * UC01 — Đăng ký & Đăng nhập bảo mật.
 * BR-BIZ-01 (BCrypt 12 + @StrongPassword), BR-BIZ-02 (khóa 5/10 lần sai), BR-BIZ-03 (access 15', refresh 7 ngày cookie),
 * BR-BIZ-04 (phải xác thực email), BR-DATA-07 (email chuẩn hóa + unique), BR-LEGAL-05 (audit).
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    static final String MSG_BAD_CREDENTIALS = "Email hoặc mật khẩu không đúng";
    static final String MSG_LOCKED = "Tài khoản đã bị khóa, vui lòng liên hệ quản trị viên";
    static final String MSG_TEMP_LOCKED = "Tài khoản tạm khóa do đăng nhập sai nhiều lần. Thử lại sau ";
    static final String MSG_NOT_VERIFIED = "Tài khoản chưa xác thực email";
    static final String MSG_DISABLED = "Tài khoản đã bị vô hiệu hóa, vui lòng liên hệ quản trị viên";
    static final String MSG_EMAIL_EXISTS = "Email đã được sử dụng";
    static final String MSG_VERIFY_INVALID = "Link xác thực không hợp lệ hoặc đã được sử dụng";
    static final String MSG_VERIFY_EXPIRED = "Link xác thực đã hết hạn, vui lòng yêu cầu gửi lại";
    static final String MSG_REFRESH_INVALID = "Phiên đăng nhập không hợp lệ, vui lòng đăng nhập lại";
    static final String MSG_REGISTER_OK =
            "Đăng ký thành công. Vui lòng kiểm tra email để kích hoạt tài khoản (link có hiệu lực 24 giờ). "
                    + "Nếu chưa nhận được, bạn có thể yêu cầu gửi lại.";
    static final String MSG_RESEND =
            "Nếu email đã đăng ký và chưa được xác thực, chúng tôi đã gửi lại link kích hoạt. Vui lòng kiểm tra hộp thư.";
    static final String MSG_FORGOT =
            "Nếu email đã đăng ký, chúng tôi đã gửi mật khẩu tạm mới tới hộp thư của bạn. Vui lòng kiểm tra email (kể cả mục Spam).";

    /** Mã lỗi trong BaseResponse.data để FE hiển thị đúng thông báo / nút hành động. */
    public static final String CODE_EMAIL_NOT_VERIFIED = "EMAIL_NOT_VERIFIED";
    public static final String CODE_ACCOUNT_TEMP_LOCKED = "ACCOUNT_TEMP_LOCKED";
    public static final String CODE_ACCOUNT_LOCKED = "ACCOUNT_LOCKED";
    public static final String CODE_ACCOUNT_DISABLED = "ACCOUNT_DISABLED";

    private static final String TARGET_USER = "NGUOI_DUNG";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final NguoiDungRepository nguoiDungRepository;
    private final VaiTroRepository vaiTroRepository;
    private final PasswordEncoder passwordEncoder;   // BCrypt(12), bean trong SecurityConfig
    private final NguoiDungMapper nguoiDungMapper;
    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;
    private final RefreshTokenService refreshTokenService;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final PlatformTransactionManager transactionManager;   // transaction ngắn cho khóa dòng (BR-BIZ-02)

    // Cấu hình (field injection để giữ constructor chỉ gồm bean — dễ mock trong unit test)
    @Value("${app.security.lockout.max-attempts:5}")
    private int maxAttempts = 5;
    @Value("${app.security.lockout.lock-minutes:15}")
    private int lockMinutes = 15;
    @Value("${app.security.lockout.permanent-lock-attempts:10}")
    private int permanentLockAttempts = 10;
    @Value("${app.security.email-verification-ttl-hours:24}")
    private int verificationTtlHours = 24;
    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl = "http://localhost:5173";

    @Value("${app.security.resend-verification.cooldown-seconds:60}")
    private long resendCooldownSeconds = 60;
    @Value("${app.security.resend-verification.max-per-hour:5}")
    private int resendMaxPerHour = 5;
    @Value("${app.security.password-reset.temp-password-ttl-minutes:30}")
    private int tempPasswordTtlMinutes = 30;
    @Value("${app.security.password-reset.cooldown-seconds:60}")
    private long resetCooldownSeconds = 60;
    @Value("${app.security.password-reset.max-per-hour:5}")
    private int resetMaxPerHour = 5;

    private static final int RESEND_TRACK_MAX = 100_000;
    /** userId -> các thời điểm (ms) đã gửi lại trong 1 giờ qua (W1-m4). */
    private final Map<String, Deque<Long>> resendHistory = new ConcurrentHashMap<>();
    /** userId -> các thời điểm (ms) đã gửi email quên mật khẩu trong 1 giờ qua. */
    private final Map<String, Deque<Long>> resetHistory = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();

    private Clock clock = Clock.systemDefaultZone();
    /** Hash giả để so sánh khi email không tồn tại -> thời gian phản hồi tương đương (chống dò email). */
    private volatile String dummyHash;

    /** Chỉ dùng trong unit test để giả lập thời gian (khóa 15 phút, hạn link 24h). */
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    // ===================================================================== ĐĂNG KÝ

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.getEmail());   // BR-DATA-07

        if (nguoiDungRepository.existsByEmail(email)) {
            throw new CommonException(HttpStatus.CONFLICT, MSG_EMAIL_EXISTS);   // EF01-A
        }
        VaiTro guestRole = vaiTroRepository.findByCode("GUEST")
                .orElseThrow(() -> new CommonException(HttpStatus.INTERNAL_SERVER_ERROR, "Chưa có vai trò GUEST trong hệ thống"));

        String rawToken = RefreshTokenServiceImpl.generateRawToken();
        NguoiDung user = NguoiDung.builder()
                .email(email)
                .fullName(request.getFullName().trim())
                .phone(StringUtils.trimToNull(request.getPhone()))
                .passwordHash(passwordEncoder.encode(request.getPassword()))   // BR-BIZ-01: BCrypt cost 12
                .status(UserStatus.PENDING_VERIFICATION)                        // BR-BIZ-04
                .verificationToken(CryptoService.sha256Hex(rawToken))          // chỉ lưu SHA-256
                .verificationExpiresAt(now().plusHours(verificationTtlHours))
                .failedLoginCount(0)
                .mustChangePassword(false)
                .roles(new HashSet<>(Set.of(guestRole)))
                .build();
        try {
            nguoiDungRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // 2 request đăng ký cùng email chạy song song -> UNIQUE INDEX chặn (BR-DATA-07)
            throw new CommonException(HttpStatus.CONFLICT, MSG_EMAIL_EXISTS);
        }

        String link = verificationLink(rawToken);
        sendVerificationEmail(user, link);   // EF01-C: gửi sau commit, lỗi email không làm hỏng đăng ký
        auditLogService.logAs(user.getId(), "GUEST", AuditAction.REGISTER, TARGET_USER, user.getId(), null);

        return RegisterResponse.builder()
                .user(nguoiDungMapper.toResponse(user))
                .message(MSG_REGISTER_OK)
                .devVerificationLink(emailService.isDevMode() ? link : null)
                .build();
    }

    @Override
    @Transactional
    public VerifyEmailResponse verifyEmail(String rawToken) {
        if (StringUtils.isBlank(rawToken)) {
            throw new CommonException(HttpStatus.BAD_REQUEST, MSG_VERIFY_INVALID);
        }
        String hash = CryptoService.sha256Hex(rawToken.trim());
        Specification<NguoiDung> byToken = (root, query, cb) -> cb.equal(root.get("verificationToken"), hash);
        NguoiDung user = nguoiDungRepository.findOne(byToken)
                .orElseThrow(() -> new CommonException(HttpStatus.BAD_REQUEST, MSG_VERIFY_INVALID));

        if (user.getStatus() != UserStatus.PENDING_VERIFICATION || user.getDeletedAt() != null) {
            throw new CommonException(HttpStatus.BAD_REQUEST, MSG_VERIFY_INVALID);
        }
        LocalDateTime now = now();
        if (user.getVerificationExpiresAt() == null || !user.getVerificationExpiresAt().isAfter(now)) {
            throw new CommonException(HttpStatus.GONE, MSG_VERIFY_EXPIRED);   // link 24h
        }

        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerifiedAt(now);
        user.setVerificationToken(null);          // link chỉ dùng 1 lần
        user.setVerificationExpiresAt(null);
        nguoiDungRepository.save(user);
        auditLogService.logAs(user.getId(), primaryRole(user), AuditAction.EMAIL_VERIFIED, TARGET_USER, user.getId(), null);

        return VerifyEmailResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .status(user.getStatus())
                .emailVerifiedAt(user.getEmailVerifiedAt())
                .build();
    }

    @Override
    @Transactional
    public ResendVerificationResponse resendVerification(String email) {
        String devLink = null;
        NguoiDung user = StringUtils.isBlank(email) ? null
                : nguoiDungRepository.findByEmail(normalizeEmail(email)).orElse(null);
        if (user != null && user.getStatus() == UserStatus.PENDING_VERIFICATION && user.getDeletedAt() == null
                && allowResend(user)) {
            String rawToken = RefreshTokenServiceImpl.generateRawToken();   // token cũ mất hiệu lực
            user.setVerificationToken(CryptoService.sha256Hex(rawToken));
            user.setVerificationExpiresAt(now().plusHours(verificationTtlHours));
            nguoiDungRepository.save(user);
            String link = verificationLink(rawToken);
            sendVerificationEmail(user, link);
            if (emailService.isDevMode()) devLink = link;
        }
        // Luôn cùng 1 thông báo, không tiết lộ email có tồn tại hay không
        return ResendVerificationResponse.builder().message(MSG_RESEND).devVerificationLink(devLink).build();
    }

    /**
     * W1-m4: chống spam hộp thư — mỗi tài khoản tối đa 1 email / {@code resendCooldownSeconds} (tính từ lần phát link gần nhất,
     * lưu trong DB qua verificationExpiresAt - TTL) và tối đa {@code resendMaxPerHour} lần gửi lại / giờ (bộ nhớ).
     * Bị chặn thì vẫn trả cùng thông báo 200 (không lộ email tồn tại).
     */
    private boolean allowResend(NguoiDung user) {
        LocalDateTime now = now();
        if (user.getVerificationExpiresAt() != null) {
            LocalDateTime issuedAt = user.getVerificationExpiresAt().minusHours(verificationTtlHours);
            if (issuedAt.plusSeconds(resendCooldownSeconds).isAfter(now)) return false;
        }
        long nowMs = clock.millis();
        if (resendHistory.size() >= RESEND_TRACK_MAX && !resendHistory.containsKey(user.getId())) {
            return false;   // bảng theo dõi đầy (bị tấn công diện rộng) -> an toàn: không gửi thêm
        }
        boolean[] allowed = {false};
        resendHistory.compute(user.getId(), (k, times) -> {
            Deque<Long> q = times == null ? new ArrayDeque<>() : times;
            while (!q.isEmpty() && q.peekFirst() <= nowMs - 3_600_000L) q.pollFirst();
            if (q.size() < resendMaxPerHour) {
                q.addLast(nowMs);
                allowed[0] = true;
            }
            return q;
        });
        return allowed[0];
    }

    /** Dọn lịch sử gửi lại quá 1 giờ (10 phút/lần). */
    @Scheduled(fixedDelay = 600_000)
    public void purgeResendHistory() {
        long cutoff = clock.millis() - 3_600_000L;
        resendHistory.entrySet().removeIf(e -> {
            Long last = e.getValue().peekLast();
            return last == null || last <= cutoff;
        });
        resetHistory.entrySet().removeIf(e -> {
            Long last = e.getValue().peekLast();
            return last == null || last <= cutoff;
        });
    }

    // ===================================================================== QUÊN MẬT KHẨU

    /**
     * UC01 — quên mật khẩu: hệ thống sinh MẬT KHẨU TẠM ngẫu nhiên (đạt BR-BIZ-01) và gửi qua email.
     * <ul>
     *   <li>Luôn trả cùng 1 thông báo 200 và luôn băm BCrypt 1 lần (kể cả email không tồn tại) để thời gian phản hồi
     *       như nhau — không dò được email nào có tài khoản.</li>
     *   <li>Chỉ tài khoản khách (GUEST) ACTIVE / chưa xác thực email nhận mật khẩu tạm; nhân viên nhận email hướng dẫn
     *       liên hệ quản trị viên (UC03); LOCKED / DISABLED / ANONYMIZED: không gửi gì.</li>
     *   <li>Mật khẩu tạm lưu BCrypt ở {@code temp_password_hash}, hạn {@code tempPasswordTtlMinutes} phút.
     *       Mật khẩu CŨ vẫn dùng được -> người khác nhập email của bạn không khóa được tài khoản của bạn.
     *       Đăng nhập bằng mật khẩu tạm lần đầu: mật khẩu tạm thay mật khẩu cũ + bắt buộc đổi mật khẩu.</li>
     *   <li>Chống spam: 1 email / {@code resetCooldownSeconds} giây, tối đa {@code resetMaxPerHour} email / giờ / tài khoản.</li>
     * </ul>
     */
    @Override
    @Transactional
    public ForgotPasswordResponse forgotPassword(String email) {
        String tempPassword = StaffServiceImpl.generateTemporaryPassword(secureRandom);
        String tempHash = passwordEncoder.encode(tempPassword);   // luôn băm -> thời gian phản hồi như nhau
        NguoiDung user = StringUtils.isBlank(email) ? null
                : nguoiDungRepository.findByEmail(normalizeEmail(email)).orElse(null);
        boolean coTheGui = user != null && user.getDeletedAt() == null
                && (user.getStatus() == UserStatus.ACTIVE || user.getStatus() == UserStatus.PENDING_VERIFICATION);
        if (coTheGui && allowResetRequest(user)) {
            String role = primaryRole(user);
            if (!isGuestOnly(user)) {
                auditLogService.logAs(user.getId(), role, AuditAction.PASSWORD_RESET_REQUESTED, TARGET_USER, user.getId(),
                        "result=STAFF_REFERRED_TO_ADMIN");
                sendAfterCommitAsync(user.getEmail(), "[PhucNguyen Resort] Yêu cầu cấp lại mật khẩu",
                        "Xin chào " + user.getFullName() + ",\n\n"
                                + "Chúng tôi nhận được yêu cầu cấp lại mật khẩu cho tài khoản nhân viên của bạn.\n"
                                + "Tài khoản nhân viên không tự cấp lại mật khẩu qua email. "
                                + "Vui lòng liên hệ quản trị viên để được cấp mật khẩu tạm.\n\n"
                                + "Nếu không phải bạn yêu cầu, hãy bỏ qua email này.");
            } else {
                LocalDateTime hetHan = now().plusMinutes(tempPasswordTtlMinutes);
                user.setTempPasswordHash(tempHash);
                user.setTempPasswordExpiresAt(hetHan);
                nguoiDungRepository.save(user);
                auditLogService.logAs(user.getId(), role, AuditAction.PASSWORD_RESET_REQUESTED, TARGET_USER, user.getId(),
                        "ttlMinutes=" + tempPasswordTtlMinutes);
                boolean dangKhoaTam = user.getLockedUntil() != null && user.getLockedUntil().isAfter(now());
                sendAfterCommitAsync(user.getEmail(), "[PhucNguyen Resort] Mật khẩu tạm mới",
                        "Xin chào " + user.getFullName() + ",\n\n"
                                + "Chúng tôi nhận được yêu cầu cấp lại mật khẩu cho tài khoản của bạn.\n\n"
                                + "Mật khẩu tạm: " + tempPassword + "\n"
                                + "Hiệu lực tới " + hetHan.format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")) + ".\n\n"
                                + "Đăng nhập tại " + StringUtils.removeEnd(frontendUrl, "/") + "/login bằng mật khẩu tạm, "
                                + "hệ thống sẽ yêu cầu bạn đặt mật khẩu mới ngay.\n"
                                + (dangKhoaTam ? "Tài khoản đang tạm khóa do nhập sai nhiều lần — vui lòng đăng nhập sau "
                                        + user.getLockedUntil().format(HH_MM) + ".\n" : "")
                                + "\nNếu không phải bạn yêu cầu, hãy bỏ qua email này — mật khẩu hiện tại của bạn vẫn dùng được "
                                + "và mật khẩu tạm sẽ tự hết hạn.");
            }
        }
        return ForgotPasswordResponse.builder().message(MSG_FORGOT).build();
    }

    /** Chống spam hộp thư: cooldown theo thời điểm phát mật khẩu tạm gần nhất (DB) + tối đa N email / giờ (bộ nhớ). */
    private boolean allowResetRequest(NguoiDung user) {
        LocalDateTime now = now();
        if (user.getTempPasswordExpiresAt() != null) {
            LocalDateTime issuedAt = user.getTempPasswordExpiresAt().minusMinutes(tempPasswordTtlMinutes);
            if (issuedAt.plusSeconds(resetCooldownSeconds).isAfter(now)) return false;
        }
        long nowMs = clock.millis();
        if (resetHistory.size() >= RESEND_TRACK_MAX && !resetHistory.containsKey(user.getId())) {
            return false;
        }
        boolean[] allowed = {false};
        resetHistory.compute(user.getId(), (k, times) -> {
            Deque<Long> q = times == null ? new ArrayDeque<>() : times;
            while (!q.isEmpty() && q.peekFirst() <= nowMs - 3_600_000L) q.pollFirst();
            if (q.size() < resetMaxPerHour) {
                q.addLast(nowMs);
                allowed[0] = true;
            }
            return q;
        });
        return allowed[0];
    }

    /** Chỉ tài khoản có duy nhất vai trò GUEST được tự cấp lại mật khẩu. */
    private static boolean isGuestOnly(NguoiDung user) {
        return user.getRoles() != null && !user.getRoles().isEmpty()
                && user.getRoles().stream().allMatch(r -> "GUEST".equals(r.getCode()));
    }

    /** Mật khẩu tạm còn hạn và chưa bị thay bởi yêu cầu mới hơn (so với hash đọc ở bước 1 của login). */
    private static boolean matKhauTamConHieuLuc(NguoiDung user, String tempHashDaSo, LocalDateTime now) {
        return user.getTempPasswordHash() != null && user.getTempPasswordHash().equals(tempHashDaSo)
                && user.getTempPasswordExpiresAt() != null && user.getTempPasswordExpiresAt().isAfter(now);
    }

    // ===================================================================== ĐĂNG NHẬP

    /**
     * BR-BIZ-02 — không giữ khóa dòng trong lúc chạy BCrypt (~0,25s với cost 12):
     * <ol>
     *   <li>transaction chỉ đọc (không khóa): tra user, chặn ngay nếu LOCKED / đang khóa tạm (423, không so mật khẩu);</li>
     *   <li>so mật khẩu BCrypt NGOÀI transaction;</li>
     *   <li>transaction ngắn: {@code findForUpdateByEmail} (SELECT ... FOR UPDATE) -> kiểm tra lại trạng thái khóa
     *       rồi tăng bộ đếm sai / hoàn tất đăng nhập;</li>
     *   <li>lỗi 401/403/423 được ném SAU khi commit -> bộ đếm, lockedUntil, LOCKED không bị rollback.</li>
     * </ol>
     */
    @Override
    public LoginResult login(LoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        LocalDateTime now = now();

        // (1) Đọc không khóa
        LoginSnapshot snap = readOnlyTx().execute(s -> nguoiDungRepository.findByEmail(email)
                .map(u -> new LoginSnapshot(u.getId(), u.getPasswordHash(), u.getStatus(), u.getLockedUntil(), primaryRole(u),
                        u.getTempPasswordHash(), u.getTempPasswordExpiresAt()))
                .orElse(null));
        if (snap == null) {
            passwordEncoder.matches(request.getPassword(), dummyHash());   // cân bằng thời gian phản hồi (chống dò email)
            auditLogService.logAs(null, null, AuditAction.LOGIN_FAILED, TARGET_USER, null, "reason=BAD_CREDENTIALS");
            throw new CommonException(HttpStatus.UNAUTHORIZED, MSG_BAD_CREDENTIALS);
        }
        CommonException locked = lockedError(snap.id(), snap.role(), snap.status(), snap.lockedUntil(), now);
        if (locked != null) throw locked;

        // (2) BCrypt ngoài transaction / ngoài khóa
        boolean mainOk = passwordEncoder.matches(request.getPassword(), snap.passwordHash());
        // Quên mật khẩu: thử mật khẩu tạm còn hạn (mật khẩu cũ vẫn được chấp nhận song song)
        boolean tempOk = !mainOk && snap.tempHash() != null && snap.tempExpiresAt() != null
                && snap.tempExpiresAt().isAfter(now)
                && passwordEncoder.matches(request.getPassword(), snap.tempHash());
        boolean passwordOk = mainOk || tempOk;
        // BR-BIZ-01: hash cũ cost thấp (10) -> băm lại cost 12 (cũng tính trước, ngoài khóa)
        String upgradedHash = mainOk && passwordEncoder.upgradeEncoding(snap.passwordHash())
                ? passwordEncoder.encode(request.getPassword()) : null;
        String tempHashDaSo = tempOk ? snap.tempHash() : null;

        // (3) Transaction ngắn có khóa dòng
        LoginOutcome outcome = writeTx().execute(s -> passwordOk
                ? completeLogin(email, upgradedHash, tempHashDaSo, now)
                : recordWrongPassword(email, now));

        // (4) Ném lỗi sau commit
        if (outcome == null || outcome.error() != null) {
            throw outcome == null ? new CommonException(HttpStatus.UNAUTHORIZED, MSG_BAD_CREDENTIALS) : outcome.error();
        }
        return outcome.result();
    }

    /** Mật khẩu sai: khóa dòng, tăng bộ đếm (trừ khi request song song khác vừa khóa tài khoản). */
    private LoginOutcome recordWrongPassword(String email, LocalDateTime now) {
        NguoiDung user = nguoiDungRepository.findForUpdateByEmail(email).orElse(null);
        if (user == null) {
            return LoginOutcome.fail(new CommonException(HttpStatus.UNAUTHORIZED, MSG_BAD_CREDENTIALS));
        }
        String role = primaryRole(user);
        CommonException locked = lockedError(user.getId(), role, user.getStatus(), user.getLockedUntil(), now);
        if (locked != null) return LoginOutcome.fail(locked);
        return LoginOutcome.fail(handleWrongPassword(user, role, now));
    }

    /**
     * Mật khẩu đúng: khóa dòng, kiểm tra lại khóa + trạng thái, reset bộ đếm, cấp token.
     * {@code tempHashDaSo != null}: đăng nhập bằng mật khẩu tạm (quên mật khẩu) -> mật khẩu tạm thay mật khẩu cũ,
     * bắt đổi mật khẩu, đăng xuất phiên cũ; tài khoản chưa xác thực được kích hoạt (đã chứng minh sở hữu email).
     */
    private LoginOutcome completeLogin(String email, String upgradedHash, String tempHashDaSo, LocalDateTime now) {
        NguoiDung user = nguoiDungRepository.findForUpdateByEmail(email).orElse(null);
        if (user == null) {
            return LoginOutcome.fail(new CommonException(HttpStatus.UNAUTHORIZED, MSG_BAD_CREDENTIALS));
        }
        String role = primaryRole(user);
        // Request song song khác có thể vừa khóa tài khoản trong lúc so mật khẩu -> vẫn tôn trọng khóa
        CommonException locked = lockedError(user.getId(), role, user.getStatus(), user.getLockedUntil(), now);
        if (locked != null) return LoginOutcome.fail(locked);

        if (tempHashDaSo != null && (!matKhauTamConHieuLuc(user, tempHashDaSo, now) || user.getDeletedAt() != null
                || (user.getStatus() != UserStatus.ACTIVE && user.getStatus() != UserStatus.PENDING_VERIFICATION))) {
            // Mật khẩu tạm vừa bị thay / hết hạn trong lúc so (request song song) -> coi như sai
            return LoginOutcome.fail(handleWrongPassword(user, role, now));
        }
        // Mật khẩu đúng: xóa bộ đếm sai (lockedUntil đã quá hạn nếu còn)
        user.setFailedLoginCount(0);
        user.setLockedUntil(null);
        if (tempHashDaSo != null) {
            user.setPasswordHash(user.getTempPasswordHash());   // mật khẩu tạm thành mật khẩu chính
            user.setMustChangePassword(true);                   // UC03: bắt đổi ngay
            if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
                user.setStatus(UserStatus.ACTIVE);
                user.setEmailVerifiedAt(now);
                user.setVerificationToken(null);
                user.setVerificationExpiresAt(null);
                auditLogService.logAs(user.getId(), role, AuditAction.EMAIL_VERIFIED, TARGET_USER, user.getId(),
                        "source=temp-password");
            }
            refreshTokenService.revokeAllForUser(user.getId());   // đăng xuất các phiên cũ
            auditLogService.logAs(user.getId(), role, AuditAction.PASSWORD_RESET_COMPLETED, TARGET_USER, user.getId(),
                    "via=temp-password");
        }
        if (user.getTempPasswordHash() != null) {
            // Đã dùng mật khẩu tạm, hoặc nhớ lại mật khẩu cũ -> mật khẩu tạm hết hiệu lực
            user.setTempPasswordHash(null);
            user.setTempPasswordExpiresAt(null);
        }

        if (user.getStatus() == UserStatus.PENDING_VERIFICATION) {
            nguoiDungRepository.save(user);
            auditLogService.logAs(user.getId(), role, AuditAction.LOGIN_FAILED, TARGET_USER, user.getId(), "reason=EMAIL_NOT_VERIFIED");
            return LoginOutcome.fail(error(HttpStatus.FORBIDDEN, MSG_NOT_VERIFIED, CODE_EMAIL_NOT_VERIFIED));   // BR-BIZ-04
        }
        if (user.getStatus() != UserStatus.ACTIVE || user.getDeletedAt() != null) {
            nguoiDungRepository.save(user);
            auditLogService.logAs(user.getId(), role, AuditAction.LOGIN_FAILED, TARGET_USER, user.getId(), "reason=" + user.getStatus());
            return LoginOutcome.fail(error(HttpStatus.FORBIDDEN, MSG_DISABLED, CODE_ACCOUNT_DISABLED));   // DISABLED / ANONYMIZED
        }

        user.setLastLoginAt(now);
        if (upgradedHash != null) user.setPasswordHash(upgradedHash);   // BR-BIZ-01
        nguoiDungRepository.save(user);
        String refreshToken = refreshTokenService.issue(user);   // BR-BIZ-03: 7 ngày, cookie HttpOnly
        // UC01 bước 6: ghi log đăng nhập — IP + User-Agent + thời điểm do AuditLogService tự lấy
        auditLogService.logAs(user.getId(), role, AuditAction.LOGIN_SUCCESS, TARGET_USER, user.getId(), null);
        return new LoginOutcome(new LoginResult(buildLoginResponse(user), refreshToken), null);
    }

    /** BR-BIZ-02: LOCKED (10 lần sai, Admin mở) hoặc đang khóa tạm 15 phút -> 423; null nếu không khóa. */
    private CommonException lockedError(String userId, String role, UserStatus status, LocalDateTime lockedUntil,
                                        LocalDateTime now) {
        if (status == UserStatus.LOCKED) {
            auditLogService.logAs(userId, role, AuditAction.LOGIN_FAILED, TARGET_USER, userId, "reason=ACCOUNT_LOCKED");
            return error(HttpStatus.LOCKED, MSG_LOCKED, CODE_ACCOUNT_LOCKED);
        }
        if (lockedUntil != null && lockedUntil.isAfter(now)) {
            auditLogService.logAs(userId, role, AuditAction.LOGIN_FAILED, TARGET_USER, userId, "reason=ACCOUNT_TEMP_LOCKED");
            return error(HttpStatus.LOCKED, MSG_TEMP_LOCKED + lockedUntil.format(HH_MM), CODE_ACCOUNT_TEMP_LOCKED);
        }
        return null;
    }

    /** Dữ liệu đọc ở bước 1 (không giữ entity ngoài transaction để tránh LazyInitialization). */
    private record LoginSnapshot(String id, String passwordHash, UserStatus status, LocalDateTime lockedUntil, String role,
                                 String tempHash, LocalDateTime tempExpiresAt) {
    }

    /** Kết quả transaction ghi: thành công hoặc lỗi để ném sau commit. */
    private record LoginOutcome(LoginResult result, CommonException error) {
        static LoginOutcome fail(CommonException error) {
            return new LoginOutcome(null, error);
        }
    }

    private TransactionTemplate readOnlyTx() {
        TransactionTemplate t = new TransactionTemplate(transactionManager);
        t.setReadOnly(true);
        return t;
    }

    private TransactionTemplate writeTx() {
        return new TransactionTemplate(transactionManager);
    }

    /**
     * AF01-A / EF01-B / BR-BIZ-02: tăng bộ đếm; lần thứ 5 -> khóa 15 phút + email cảnh báo;
     * lần thứ 10 -> LOCKED (Admin mở). Bộ đếm KHÔNG reset khi hết khóa tạm, chỉ reset khi đăng nhập đúng.
     */
    private CommonException handleWrongPassword(NguoiDung user, String role, LocalDateTime now) {
        int count = (user.getFailedLoginCount() == null ? 0 : user.getFailedLoginCount()) + 1;
        user.setFailedLoginCount(count);
        boolean canLock = user.getStatus() == UserStatus.ACTIVE || user.getStatus() == UserStatus.PENDING_VERIFICATION;
        String code = null;

        if (canLock && count >= permanentLockAttempts) {
            user.setStatus(UserStatus.LOCKED);
            user.setLockedUntil(null);
            code = CODE_ACCOUNT_LOCKED;
        } else if (canLock && count >= maxAttempts && count % maxAttempts == 0) {
            user.setLockedUntil(now.plusMinutes(lockMinutes));
            code = CODE_ACCOUNT_TEMP_LOCKED;
        }
        nguoiDungRepository.save(user);

        auditLogService.logAs(user.getId(), role, AuditAction.LOGIN_FAILED, TARGET_USER, user.getId(),
                "reason=BAD_PASSWORD, failedCount=" + count);
        if (CODE_ACCOUNT_LOCKED.equals(code)) {
            refreshTokenService.revokeAllForUser(user.getId());
            auditLogService.logAs(user.getId(), role, AuditAction.ACCOUNT_LOCKED, TARGET_USER, user.getId(),
                    "failedCount=" + count);
            sendAfterCommit(user.getEmail(), "[PhucNguyen Resort] Cảnh báo bảo mật: tài khoản đã bị khóa",
                    "Xin chào " + user.getFullName() + ",\n\n"
                            + "Tài khoản của bạn đã bị khóa do nhập sai mật khẩu " + count + " lần liên tiếp "
                            + "(lần gần nhất lúc " + now.format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")) + ").\n"
                            + "Vui lòng liên hệ quản trị viên để mở khóa. Nếu không phải bạn, hãy đổi mật khẩu ngay sau khi mở khóa.");
        } else if (CODE_ACCOUNT_TEMP_LOCKED.equals(code)) {
            auditLogService.logAs(user.getId(), role, AuditAction.ACCOUNT_TEMP_LOCKED, TARGET_USER, user.getId(),
                    "failedCount=" + count + ", lockMinutes=" + lockMinutes);
            sendAfterCommit(user.getEmail(), "[PhucNguyen Resort] Cảnh báo bảo mật: tài khoản tạm khóa",
                    "Xin chào " + user.getFullName() + ",\n\n"
                            + "Có " + count + " lần đăng nhập sai mật khẩu vào tài khoản của bạn. "
                            + "Tài khoản tạm khóa tới " + user.getLockedUntil().format(DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")) + ".\n"
                            + "Nếu không phải bạn, hãy đổi mật khẩu ngay sau khi đăng nhập lại.");
        }
        // Luôn 401 thông báo chung; data cho FE biết vừa bị khóa (lần gọi sau sẽ nhận 423)
        return error(HttpStatus.UNAUTHORIZED, MSG_BAD_CREDENTIALS, code);
    }

    // ===================================================================== REFRESH / LOGOUT

    /** noRollbackFor: việc thu hồi token (reuse detection / user bị khóa) phải được commit dù trả 401. */
    @Override
    @Transactional(noRollbackFor = CommonException.class)
    public LoginResult refresh(String rawRefreshToken) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotate(rawRefreshToken);
        NguoiDung user = rotation.user();
        // Tài khoản bị khóa / vô hiệu hóa / ẩn danh sau khi đăng nhập -> không gia hạn phiên
        if (user.getStatus() != UserStatus.ACTIVE || user.getDeletedAt() != null) {
            refreshTokenService.revokeAllForUser(user.getId());
            throw new CommonException(HttpStatus.UNAUTHORIZED, MSG_REFRESH_INVALID);
        }
        return new LoginResult(buildLoginResponse(user), rotation.newRawToken());
    }

    @Override
    public void logout(String accessToken, String rawRefreshToken) {
        if (StringUtils.isNotBlank(accessToken) && jwtTokenProvider.validateAccessToken(accessToken)) {
            tokenBlacklistService.add(accessToken, jwtTokenProvider.getExpirationFromJWT(accessToken));
            String userId = jwtTokenProvider.getUserIdFromJWT(accessToken);
            auditLogService.logAs(userId, null, AuditAction.LOGOUT, TARGET_USER, userId, null);
        }
        if (StringUtils.isNotBlank(rawRefreshToken)) {
            try {
                refreshTokenService.revoke(rawRefreshToken);   // BR-BIZ-03: thu hồi khi logout
            } catch (RuntimeException ex) {
                log.warn("Không thu hồi được refresh token khi logout: {}", ex.getMessage());
            }
        }
        SecurityContextHolder.clearContext();
    }

    // ===================================================================== HỖ TRỢ

    private LoginResponse buildLoginResponse(NguoiDung user) {
        CustomUserDetails details = CustomUserDetails.build(user);
        return LoginResponse.builder()
                .accessToken(jwtTokenProvider.generateAccessToken(details))
                .tokenType("Bearer")
                .expiresIn(jwtTokenProvider.getAccessTokenValiditySeconds())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .lastLoginAt(user.getLastLoginAt())
                .vaiTro(user.getRoles() == null ? List.of()
                        : user.getRoles().stream().map(VaiTro::getCode).toList())
                .mustChangePassword(Boolean.TRUE.equals(user.getMustChangePassword()))
                .build();
    }

    /** BR-DATA-07: chuẩn hóa email (bỏ khoảng trắng, chữ thường) trước khi lưu / tra cứu. */
    static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private String verificationLink(String rawToken) {
        String base = StringUtils.removeEnd(frontendUrl, "/");
        return base + "/verify-email?token=" + URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
    }

    private void sendVerificationEmail(NguoiDung user, String link) {
        sendAfterCommit(user.getEmail(), "[PhucNguyen Resort] Xác thực địa chỉ email",
                "Xin chào " + user.getFullName() + ",\n\n"
                        + "Cảm ơn bạn đã đăng ký tài khoản. Nhấn vào link sau để kích hoạt (hiệu lực "
                        + verificationTtlHours + " giờ):\n" + link + "\n\n"
                        + "Nếu bạn không đăng ký, hãy bỏ qua email này.");
    }

    /**
     * Gửi email SAU KHI transaction commit (không giữ transaction trong lúc gọi dịch vụ ngoài)
     * và nuốt lỗi (EF01-C: lỗi email không làm hỏng đăng ký / đăng nhập; người dùng có thể yêu cầu gửi lại).
     */
    private void sendAfterCommit(String to, String subject, String body) {
        Runnable task = () -> {
            try {
                emailService.send(to, subject, body);
            } catch (RuntimeException ex) {
                log.error("Gửi email thất bại (subject={}): {}", subject, ex.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    /**
     * Như {@link #sendAfterCommit} nhưng gửi ở luồng nền: API quên mật khẩu trả về ngay, thời gian phản hồi
     * không phụ thuộc việc có gửi email hay không (khó dò email tồn tại qua thời gian).
     */
    private void sendAfterCommitAsync(String to, String subject, String body) {
        Runnable task = () -> CompletableFuture.runAsync(() -> {
            try {
                emailService.send(to, subject, body);
            } catch (RuntimeException ex) {
                log.error("Gửi email thất bại (subject={}): {}", subject, ex.getMessage());
            }
        });
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    private static CommonException error(HttpStatus status, String message, String code) {
        CommonException ex = new CommonException(status, message);
        ex.setData(code);
        return ex;
    }

    private static String primaryRole(NguoiDung user) {
        if (user.getRoles() == null) return null;
        return user.getRoles().stream().map(VaiTro::getCode).sorted().findFirst().orElse(null);
    }

    private String dummyHash() {
        String h = dummyHash;
        if (h == null) {
            h = passwordEncoder.encode("dummy-password-for-timing");
            dummyHash = h;
        }
        return h;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
