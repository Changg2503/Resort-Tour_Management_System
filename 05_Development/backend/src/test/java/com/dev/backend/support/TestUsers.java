package com.dev.backend.support;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.security.CustomUserDetails;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tiện ích dựng người dùng test cho từng vai trò (GUEST, RECEPTIONIST, FNB_STAFF, TOUR_GUIDE, MANAGER, ADMIN).
 * - {@link #principal(String)}: CustomUserDetails dùng cho SecurityContext / MockMvc.
 * - {@link #as(NguoiDung)}: RequestPostProcessor đăng nhập MockMvc bằng đúng principal mà JwtAuthenticationFilter tạo ra.
 * - {@link #hash(String)}: BCrypt cost 4 (nhanh) cho dữ liệu seed — BCrypt.matches chấp nhận mọi cost.
 */
public final class TestUsers {

    public static final String DEFAULT_PASSWORD = "Passw0rdOK";
    public static final List<String> ALL_ROLES =
            List.of("GUEST", "RECEPTIONIST", "FNB_STAFF", "TOUR_GUIDE", "MANAGER", "ADMIN");

    private static final BCryptPasswordEncoder FAST = new BCryptPasswordEncoder(4);
    private static final Map<String, String> HASH_CACHE = new ConcurrentHashMap<>();

    private TestUsers() {
    }

    public static String hash(String raw) {
        return HASH_CACHE.computeIfAbsent(raw, FAST::encode);
    }

    public static VaiTro role(String code) {
        VaiTro v = VaiTro.builder().code(code).name(code).build();
        v.setId(UUID.nameUUIDFromBytes(("role-" + code).getBytes()).toString());
        return v;
    }

    /** NguoiDung ACTIVE (chưa lưu), id UUID ngẫu nhiên. */
    public static NguoiDung user(String email, String roleCode) {
        return user(email, roleCode, UserStatus.ACTIVE);
    }

    public static NguoiDung user(String email, String roleCode, UserStatus status) {
        NguoiDung u = NguoiDung.builder()
                .email(email)
                .fullName("Người dùng " + roleCode)
                .passwordHash(hash(DEFAULT_PASSWORD))
                .status(status)
                .roles(new HashSet<>(Set.of(role(roleCode))))
                .build();
        u.setId(UUID.randomUUID().toString());
        return u;
    }

    /** Principal như JwtAuthenticationFilter dựng (CustomUserDetails.build). */
    public static CustomUserDetails principal(NguoiDung u) {
        return CustomUserDetails.build(u);
    }

    public static CustomUserDetails principal(String roleCode) {
        return principal(user(roleCode.toLowerCase() + "@test.local", roleCode));
    }

    public static CustomUserDetails principal(String roleCode, boolean mustChangePassword) {
        NguoiDung u = user(roleCode.toLowerCase() + "@test.local", roleCode);
        u.setMustChangePassword(mustChangePassword);
        return principal(u);
    }

    /** MockMvc: gửi request với danh tính của u (không qua JWT). */
    public static RequestPostProcessor as(NguoiDung u) {
        return as(principal(u));
    }

    public static RequestPostProcessor as(CustomUserDetails p) {
        return SecurityMockMvcRequestPostProcessors.authentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    /** MockMvc: đặt IP client (RateLimitFilter / consent / audit dùng remoteAddr). */
    public static RequestPostProcessor ip(String ip) {
        return r -> {
            r.setRemoteAddr(ip);
            return r;
        };
    }

    /** IP ngẫu nhiên dải TEST-NET để mỗi test có "túi" rate-limit riêng. */
    public static String randomIp() {
        java.util.concurrent.ThreadLocalRandom r = java.util.concurrent.ThreadLocalRandom.current();
        return "198.51." + r.nextInt(0, 255) + "." + r.nextInt(1, 255);
    }

    /** Đặt SecurityContext trực tiếp (unit test service / SecurityUtils). */
    public static void login(CustomUserDetails p) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(p, null, p.getAuthorities()));
    }

    public static void logout() {
        SecurityContextHolder.clearContext();
    }

    /**
     * Giả lập email xác thực đã gửi từ {@code minutes} phút trước (vượt cooldown resend W1-m4): lùi verificationExpiresAt
     * và mọi trường LocalDateTime có tên chứa "sent" (nếu dev thêm cột kiểu verificationSentAt) bằng reflection.
     */
    public static void ageVerification(NguoiDung u, int minutes) {
        if (u.getVerificationExpiresAt() != null) u.setVerificationExpiresAt(u.getVerificationExpiresAt().minusMinutes(minutes));
        for (java.lang.reflect.Field f : NguoiDung.class.getDeclaredFields()) {
            if (f.getType() == java.time.LocalDateTime.class && f.getName().toLowerCase().contains("sent")) {
                try {
                    f.setAccessible(true);
                    java.time.LocalDateTime v = (java.time.LocalDateTime) f.get(u);
                    if (v != null) f.set(u, v.minusMinutes(minutes));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
    }
}
