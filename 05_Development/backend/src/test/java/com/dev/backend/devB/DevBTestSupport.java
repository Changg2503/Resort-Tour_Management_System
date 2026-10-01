package com.dev.backend.devB;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.crypto.CryptoService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

/** Tiện ích dùng chung cho test của Dev B (UC02). */
final class DevBTestSupport {

    private DevBTestSupport() {
    }

    static CryptoService newCrypto() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return new CryptoService(Base64.getEncoder().encodeToString(key));
    }

    static void loginAs(String userId, String role) {
        CustomUserDetails cud = new CustomUserDetails(userId, userId + "@test.local", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
    }

    static void logout() {
        SecurityContextHolder.clearContext();
    }

    static byte[] png(int size) {
        byte[] b = new byte[Math.max(size, 16)];
        byte[] magic = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        System.arraycopy(magic, 0, b, 0, magic.length);
        return b;
    }
}
