package com.dev.backend.service.impl;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.StaffCreateRequest;
import com.dev.backend.dto.request.StaffRoleChangeRequest;
import com.dev.backend.dto.request.StaffStatusChangeRequest;
import com.dev.backend.dto.request.StaffUpdateRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.StaffResponse;
import com.dev.backend.dto.response.StaffRoleResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.VaiTroRepository;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.util.QueryUtils;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.service.StaffService;
import com.dev.backend.validation.StrongPasswordValidator;
import jakarta.persistence.criteria.Join;
import lombok.extern.slf4j.Slf4j;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

/**
 * UC03 — Quản lý tài khoản & phân quyền nhân viên.
 * RBAC chính ở @PreAuthorize của AdminStaffController (BR-LEGAL-06); service kiểm tra thêm giới hạn của MANAGER (BR03-3).
 */
@Slf4j
@Service
public class StaffServiceImpl implements StaffService {

    static final String TARGET_TYPE = "NGUOI_DUNG";

    /** Vai trò nhân viên theo thứ tự quyền tăng dần (GUEST không phải staff). */
    public static final List<String> STAFF_ROLES = List.of("RECEPTIONIST", "FNB_STAFF", "TOUR_GUIDE", "MANAGER", "ADMIN");
    /** Vai trò khách hàng — chỉ dùng để lọc / hiển thị, không bao giờ được gán qua màn quản lý tài khoản. */
    public static final String GUEST_ROLE = "GUEST";
    /** Bộ lọc "Tất cả nhân viên" ở danh sách tài khoản. */
    static final String ALL_STAFF_FILTER = "STAFF";
    /** BR03-3: MANAGER không tạo/gán/sửa các vai trò này. */
    static final Set<String> PRIVILEGED_ROLES = Set.of("MANAGER", "ADMIN");
    /** BR-BIZ-06: luôn duy trì tối thiểu số ADMIN ACTIVE này. */
    static final int MIN_ACTIVE_ADMINS = 2;

    static final int TEMP_PASSWORD_LENGTH = 12;
    // Bỏ ký tự dễ nhầm (I, l, O, 0, 1)
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String ALL = UPPER + LOWER + DIGITS;

    private final NguoiDungRepository nguoiDungRepository;
    private final VaiTroRepository vaiTroRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditLogService auditLogService;
    private final EmailService emailService;
    private final RefreshTokenService refreshTokenService;
    private final String frontendUrl;
    private final SecureRandom secureRandom = new SecureRandom();

    public StaffServiceImpl(NguoiDungRepository nguoiDungRepository,
                            VaiTroRepository vaiTroRepository,
                            PasswordEncoder passwordEncoder,
                            AuditLogService auditLogService,
                            EmailService emailService,
                            RefreshTokenService refreshTokenService,
                            @Value("${app.frontend-url:http://localhost:5173}") String frontendUrl) {
        this.nguoiDungRepository = nguoiDungRepository;
        this.vaiTroRepository = vaiTroRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditLogService = auditLogService;
        this.emailService = emailService;
        this.refreshTokenService = refreshTokenService;
        this.frontendUrl = frontendUrl;
    }

    // ============================ ĐỌC ============================

    @Override
    @Transactional(readOnly = true)
    /**
     * Danh sách MỌI tài khoản (nhân viên + khách hàng).
     * role: rỗng = tất cả · STAFF = mọi vai trò nhân viên · GUEST = khách hàng · hoặc 1 mã vai trò nhân viên.
     * Tài khoản đã ẩn danh hóa (UC05, có deletedAt) chỉ hiện khi lọc status = ANONYMIZED.
     */
    public BaseResponsePaging<StaffResponse> list(String keyword, String role, String status, int page, int size) {
        String roleFilter = isBlank(role) ? null : role.trim().toUpperCase(Locale.ROOT);
        if (roleFilter != null && !STAFF_ROLES.contains(roleFilter)
                && !GUEST_ROLE.equals(roleFilter) && !ALL_STAFF_FILTER.equals(roleFilter)) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Vai trò không hợp lệ");
        }
        UserStatus statusFilter = isBlank(status) ? null : parseStatus(status);
        String keywordPattern = isBlank(keyword) ? null
                : "%" + QueryUtils.escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";

        Specification<NguoiDung> spec = (root, query, builder) -> {
            Join<NguoiDung, VaiTro> roleJoin = root.join("roles");
            query.distinct(true);
            List<Predicate> predicates = new ArrayList<>();
            if (statusFilter != UserStatus.ANONYMIZED) predicates.add(builder.isNull(root.get("deletedAt")));
            if (ALL_STAFF_FILTER.equals(roleFilter)) predicates.add(roleJoin.get("code").in(STAFF_ROLES));
            else if (roleFilter != null) predicates.add(builder.equal(roleJoin.get("code"), roleFilter));
            if (statusFilter != null) predicates.add(builder.equal(root.get("status"), statusFilter));
            if (keywordPattern != null) {
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("email")), keywordPattern, '\\'),
                        builder.like(builder.lower(root.get("fullName")), keywordPattern, '\\')));
            }
            return builder.and(predicates.toArray(new Predicate[0]));
        };

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<NguoiDung> result = nguoiDungRepository.findAll(spec,
                PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt")));

        return BaseResponsePaging.<StaffResponse>builder()
                .data(result.getContent().stream().map(u -> toResponse(u, null)).toList())
                .page(result.getNumber())
                .size(result.getSize())
                .total(result.getTotalElements())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public StaffResponse get(String id) {
        return toResponse(loadStaff(id), null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StaffRoleResponse> roles() {
        return vaiTroRepository.findAll().stream()
                .filter(v -> STAFF_ROLES.contains(v.getCode()))
                .sorted(Comparator.comparingInt(v -> STAFF_ROLES.indexOf(v.getCode())))
                .map(v -> StaffRoleResponse.builder().code(v.getCode()).name(v.getName()).build())
                .toList();
    }

    // ============================ GHI ============================

    @Override
    @Transactional
    public StaffResponse create(StaffCreateRequest request) {
        String roleCode = normalizeRole(request.getRoleCode());
        assertCanAssign(roleCode);                                   // BR03-3

        String email = request.getEmail().trim().toLowerCase(Locale.ROOT); // BR-DATA-07: chuẩn hóa
        if (nguoiDungRepository.existsByEmail(email)) {
            throw new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng");
        }
        VaiTro role = findRole(roleCode);

        String tempPassword = generateTemporaryPassword(secureRandom);
        NguoiDung user = NguoiDung.builder()
                .email(email)
                .fullName(request.getFullName().trim())
                .phone(blankToNull(request.getPhone()))
                .passwordHash(passwordEncoder.encode(tempPassword))  // BR-BIZ-01
                .status(UserStatus.ACTIVE)
                .emailVerifiedAt(LocalDateTime.now())
                .mustChangePassword(true)
                .failedLoginCount(0)
                .roles(new HashSet<>(Set.of(role)))                  // BR-BIZ-05: đúng 1 vai trò
                .build();
        try {
            user = nguoiDungRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // BR-DATA-07: UNIQUE(email) ở DB — trường hợp tạo trùng đồng thời
            throw new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng");
        }

        auditLogService.log(AuditAction.STAFF_CREATE, TARGET_TYPE, user.getId(), "role=" + roleCode); // BR-LEGAL-05
        StaffResponse response = toResponse(user, tempPassword);
        sendAfterCommit(email, "[PhucNguyen Resort] Tài khoản nhân viên của bạn",
                "Xin chào " + user.getFullName() + ",\n\n"
                        + "Tài khoản nhân viên của bạn đã được tạo.\n"
                        + "Email đăng nhập: " + email + "\n"
                        + "Mật khẩu tạm: " + tempPassword + "\n\n"
                        + "Vui lòng đăng nhập tại " + frontendUrl + "/login và đổi mật khẩu ngay lần đầu.",
                response::setEmailDelivered);
        return response;
    }

    @Override
    @Transactional
    public StaffResponse update(String id, StaffUpdateRequest request) {
        NguoiDung user = loadStaff(id);
        assertCanManage(user, true);

        String fullName = request.getFullName().trim();
        String phone = blankToNull(request.getPhone());
        List<String> changed = new ArrayList<>();
        if (!Objects.equals(user.getFullName(), fullName)) changed.add("fullName");
        if (!Objects.equals(user.getPhone(), phone)) changed.add("phone");
        user.setFullName(fullName);
        user.setPhone(phone);
        user = nguoiDungRepository.save(user);

        auditLogService.log(AuditAction.STAFF_UPDATE, TARGET_TYPE, user.getId(), "fields=" + String.join(",", changed));
        return toResponse(user, null);
    }

    @Override
    @Transactional
    public StaffResponse changeRole(String id, StaffRoleChangeRequest request) {
        NguoiDung user = loadStaff(id);
        if (isSelf(user)) {                                           // BR-BIZ-06
            throw new CommonException(HttpStatus.BAD_REQUEST, "Bạn không thể tự thay đổi vai trò của chính mình");
        }
        String newRoleCode = normalizeRole(request.getRoleCode());
        assertCanManage(user, false);                                 // BR03-3
        assertCanAssign(newRoleCode);                                 // BR03-3

        String oldRoleCode = primaryRole(user);
        if (newRoleCode.equals(oldRoleCode) && user.getRoles().size() == 1) {
            return toResponse(user, null);
        }
        // BR-BIZ-06: hạ vai trò 1 ADMIN đang ACTIVE không được làm số ADMIN ACTIVE < 2
        if ("ADMIN".equals(oldRoleCode) && user.getStatus() == UserStatus.ACTIVE
                && countActiveAdmins() - 1 < MIN_ACTIVE_ADMINS) {
            throw new CommonException(HttpStatus.CONFLICT,
                    "Hệ thống phải luôn có ít nhất " + MIN_ACTIVE_ADMINS + " quản trị viên đang hoạt động");
        }
        VaiTro newRole = findRole(newRoleCode);

        // BR-BIZ-05: thay TOÀN BỘ vai trò bằng đúng 1 vai trò
        user.getRoles().clear();
        user.getRoles().add(newRole);
        user = nguoiDungRepository.save(user);

        auditLogService.log(AuditAction.STAFF_ROLE_CHANGE, TARGET_TYPE, user.getId(),
                "from=" + oldRoleCode + ",to=" + newRoleCode);
        return toResponse(user, null);
    }

    @Override
    @Transactional
    public StaffResponse changeStatus(String id, StaffStatusChangeRequest request) {
        // Khóa / mở được cả tài khoản khách (vd tài khoản spam); các thao tác khác vẫn chỉ dành cho nhân viên
        NguoiDung user = loadAccount(id);
        UserStatus target = request.getStatus();
        if (target != UserStatus.ACTIVE && target != UserStatus.DISABLED) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Trạng thái chỉ được là ACTIVE hoặc DISABLED");
        }
        if (isSelf(user)) {                                           // BR-BIZ-06 / BR03-2
            throw new CommonException(HttpStatus.BAD_REQUEST, "Bạn không thể tự thay đổi trạng thái tài khoản của chính mình");
        }
        assertCanManage(user, false);                                 // BR03-3
        if (user.getStatus() == UserStatus.ANONYMIZED) {
            throw new CommonException(HttpStatus.CONFLICT, "Tài khoản đã bị ẩn danh hóa, không thể thay đổi trạng thái");
        }

        UserStatus old = user.getStatus();
        if (target == UserStatus.DISABLED) {
            // BR-BIZ-06: vô hiệu hóa 1 ADMIN đang ACTIVE không được làm số ADMIN ACTIVE < 2
            if ("ADMIN".equals(primaryRole(user)) && old == UserStatus.ACTIVE
                    && countActiveAdmins() - 1 < MIN_ACTIVE_ADMINS) {
                throw new CommonException(HttpStatus.CONFLICT,
                        "Hệ thống phải luôn có ít nhất " + MIN_ACTIVE_ADMINS + " quản trị viên đang hoạt động");
            }
            user.setStatus(UserStatus.DISABLED);
        } else {
            // BR-BIZ-02: Admin mở khóa (LOCKED/DISABLED -> ACTIVE) thì xóa bộ đếm đăng nhập sai
            user.setStatus(UserStatus.ACTIVE);
            user.setFailedLoginCount(0);
            user.setLockedUntil(null);
        }
        user = nguoiDungRepository.save(user);
        if (target == UserStatus.DISABLED) {
            refreshTokenService.revokeAllForUser(user.getId());      // cắt phiên ngay (BR-BIZ-03)
        }

        auditLogService.log(AuditAction.STAFF_STATUS_CHANGE, TARGET_TYPE, user.getId(), "from=" + old + ",to=" + target);
        return toResponse(user, null);
    }

    @Override
    @Transactional
    public StaffResponse resetPassword(String id) {
        NguoiDung user = loadStaff(id);
        if (isSelf(user)) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Hãy dùng chức năng đổi mật khẩu cho tài khoản của chính bạn");
        }
        assertCanManage(user, false);                                 // BR03-3
        if (user.getStatus() == UserStatus.ANONYMIZED) {
            throw new CommonException(HttpStatus.CONFLICT, "Tài khoản đã bị ẩn danh hóa");
        }

        String tempPassword = generateTemporaryPassword(secureRandom);
        user.setPasswordHash(passwordEncoder.encode(tempPassword));  // BR-BIZ-01
        user.setMustChangePassword(true);
        user = nguoiDungRepository.save(user);
        refreshTokenService.revokeAllForUser(user.getId());

        auditLogService.log(AuditAction.STAFF_PASSWORD_RESET, TARGET_TYPE, user.getId(), null);
        StaffResponse response = toResponse(user, tempPassword);
        sendAfterCommit(user.getEmail(), "[PhucNguyen Resort] Mật khẩu tạm mới",
                "Xin chào " + user.getFullName() + ",\n\n"
                        + "Mật khẩu tài khoản của bạn đã được quản trị viên đặt lại.\n"
                        + "Mật khẩu tạm: " + tempPassword + "\n\n"
                        + "Vui lòng đăng nhập tại " + frontendUrl + "/login và đổi mật khẩu ngay.",
                response::setEmailDelivered);
        return response;
    }

    // ============================ HỖ TRỢ ============================

    /** Mật khẩu tạm 12 ký tự, SecureRandom, luôn có hoa + thường + số (thỏa @StrongPassword). */
    static String generateTemporaryPassword(SecureRandom rnd) {
        String pwd;
        do {
            char[] buf = new char[TEMP_PASSWORD_LENGTH];
            buf[0] = UPPER.charAt(rnd.nextInt(UPPER.length()));
            buf[1] = LOWER.charAt(rnd.nextInt(LOWER.length()));
            buf[2] = DIGITS.charAt(rnd.nextInt(DIGITS.length()));
            for (int i = 3; i < buf.length; i++) buf[i] = ALL.charAt(rnd.nextInt(ALL.length()));
            for (int i = buf.length - 1; i > 0; i--) {                // Fisher–Yates
                int j = rnd.nextInt(i + 1);
                char t = buf[i];
                buf[i] = buf[j];
                buf[j] = t;
            }
            pwd = new String(buf);
        } while (!StrongPasswordValidator.isStrong(pwd));
        return pwd;
    }

    /** Staff chưa bị xóa mềm và có vai trò khác GUEST; ngược lại 404. */
    private NguoiDung loadStaff(String id) {
        NguoiDung user = loadAccount(id);
        if (primaryRole(user) == null) {                              // GUEST / không có vai trò staff
            throw new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy nhân viên");
        }
        return user;
    }

    /** Tài khoản bất kỳ (nhân viên hoặc khách) chưa bị xóa mềm; ngược lại 404. */
    private NguoiDung loadAccount(String id) {
        return nguoiDungRepository.findById(id)
                .filter(account -> account.getDeletedAt() == null)
                .orElseThrow(() -> new CommonException(HttpStatus.NOT_FOUND, "Không tìm thấy tài khoản"));
    }

    /** Vai trò hiển thị: vai trò nhân viên cao nhất, nếu không có thì GUEST (khách hàng). */
    private static String displayRole(NguoiDung user) {
        String staffRole = primaryRole(user);
        if (staffRole != null) return staffRole;
        boolean isGuest = user.getRoles() != null
                && user.getRoles().stream().anyMatch(role -> GUEST_ROLE.equals(role.getCode()));
        return isGuest ? GUEST_ROLE : null;
    }

    /** Vai trò cao nhất của user (dữ liệu cũ có thể còn nhiều vai trò); null nếu không có vai trò staff. */
    static String primaryRole(NguoiDung user) {
        if (user.getRoles() == null) return null;
        return user.getRoles().stream()
                .map(VaiTro::getCode)
                .filter(STAFF_ROLES::contains)
                .max(Comparator.comparingInt(STAFF_ROLES::indexOf))
                .orElse(null);
    }

    private String normalizeRole(String roleCode) {
        String code = roleCode == null ? "" : roleCode.trim().toUpperCase(Locale.ROOT);
        if (!STAFF_ROLES.contains(code)) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Vai trò không hợp lệ");
        }
        return code;
    }

    private VaiTro findRole(String code) {
        return vaiTroRepository.findByCode(code)
                .orElseThrow(() -> new CommonException(HttpStatus.BAD_REQUEST, "Vai trò không tồn tại"));
    }

    /** BR03-3: MANAGER chỉ tạo/gán RECEPTIONIST, FNB_STAFF, TOUR_GUIDE. */
    private void assertCanAssign(String roleCode) {
        if (!actorIsAdmin() && PRIVILEGED_ROLES.contains(roleCode)) {
            throw new CommonException(HttpStatus.FORBIDDEN, "Quản lý không được tạo hoặc gán vai trò MANAGER/ADMIN");
        }
    }

    /** BR03-3: MANAGER không thao tác trên tài khoản ADMIN/MANAGER khác (allowSelf: cho sửa thông tin của chính mình). */
    private void assertCanManage(NguoiDung target, boolean allowSelf) {
        if (actorIsAdmin() || (allowSelf && isSelf(target))) return;
        String targetRole = primaryRole(target);
        if (targetRole != null && PRIVILEGED_ROLES.contains(targetRole)) {
            throw new CommonException(HttpStatus.FORBIDDEN, "Quản lý không được thao tác trên tài khoản MANAGER/ADMIN");
        }
    }

    private static boolean actorIsAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    private static boolean isSelf(NguoiDung target) {
        return SecurityUtils.currentUserId().map(id -> id.equals(target.getId())).orElse(false);
    }

    /**
     * BR-BIZ-06: đếm ADMIN ACTIVE bằng SELECT ... FOR UPDATE (PESSIMISTIC_WRITE) để 2 thao tác hạ quyền/vô hiệu hóa
     * đồng thời phải chờ nhau — tránh cùng đọc "còn 3" rồi cùng hạ, làm số ADMIN ACTIVE < 2.
     * Khóa giữ tới hết transaction của thao tác (@Transactional ở method gọi).
     */
    private long countActiveAdmins() {
        return nguoiDungRepository.lockActiveAdmins().stream()
                .filter(u -> u.getDeletedAt() == null)
                .count();
    }

    /**
     * Gửi email sau khi transaction commit (không gửi nếu nghiệp vụ rollback, không giữ transaction lâu).
     * W1-m7: lỗi gửi mail KHÔNG được lan ra (tài khoản đã tạo / mật khẩu đã reset) -> log + báo kết quả qua callback
     * để response có emailDelivered=false (Admin dùng "Reset mật khẩu" để cấp lại).
     */
    private void sendAfterCommit(String to, String subject, String body, java.util.function.Consumer<Boolean> onResult) {
        Runnable send = () -> {
            boolean ok;
            try {
                emailService.send(to, subject, body);
                ok = true;
            } catch (RuntimeException ex) {
                log.error("Không gửi được email tài khoản nhân viên: {}", ex.getClass().getSimpleName());
                ok = false;
            }
            onResult.accept(ok);
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }

    private StaffResponse toResponse(NguoiDung u, String tempPassword) {
        return StaffResponse.builder()
                .id(u.getId())
                .email(u.getEmail())
                .fullName(u.getFullName())
                .phone(u.getPhone())
                .status(u.getStatus())
                .role(displayRole(u))
                .lastLoginAt(u.getLastLoginAt())
                .lockedUntil(u.getLockedUntil())
                .mustChangePassword(Boolean.TRUE.equals(u.getMustChangePassword()))
                .createdAt(u.getCreatedAt())
                // Mật khẩu tạm chỉ trả trong response ở dev mode (quy ước 6)
                .temporaryPassword(tempPassword != null && emailService.isDevMode() ? tempPassword : null)
                .build();
    }

    private static UserStatus parseStatus(String status) {
        try {
            return UserStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new CommonException(HttpStatus.BAD_REQUEST, "Trạng thái không hợp lệ");
        }
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    private static String blankToNull(String s) {
        return isBlank(s) ? null : s.trim();
    }
}
