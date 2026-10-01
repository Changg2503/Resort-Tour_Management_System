package com.dev.backend.phase0;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.SecurityUtils;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Nền chung Phase 0 — chống IDOR: danh tính luôn lấy từ SecurityContext (quy ước 1.1 TEAM_CONTRACT). */
class SecurityUtilsTest {

    @AfterEach
    void clear() {
        TestUsers.logout();
    }

    @Test
    @DisplayName("IDOR | currentUser/currentUserId/currentRole lấy đúng principal CustomUserDetails đang đăng nhập")
    void currentUser() {
        CustomUserDetails p = TestUsers.principal("RECEPTIONIST");
        TestUsers.login(p);
        assertThat(SecurityUtils.currentUser()).containsSame(p);
        assertThat(SecurityUtils.currentUserId()).contains(p.getId());
        assertThat(SecurityUtils.currentRole()).contains("RECEPTIONIST");
        assertThat(SecurityUtils.requireCurrentUser()).isSameAs(p);
    }

    @Test
    @DisplayName("IDOR | chưa đăng nhập -> requireCurrentUser ném CommonException 401")
    void requireWhenAnonymous() {
        assertThat(SecurityUtils.currentUser()).isEmpty();
        assertThat(SecurityUtils.currentUserId()).isEmpty();
        assertThat(SecurityUtils.currentRole()).isEmpty();
        assertThat(SecurityUtils.hasAnyRole("ADMIN")).isFalse();
        assertThatThrownBy(SecurityUtils::requireCurrentUser)
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    @DisplayName("AnonymousAuthenticationToken / principal không phải CustomUserDetails -> coi như chưa đăng nhập")
    void anonymousAndForeignPrincipal() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "k", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));
        assertThat(SecurityUtils.currentUser()).isEmpty();

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "chuoi-email@x.com", null, AuthorityUtils.createAuthorityList("ROLE_ADMIN")));
        assertThat(SecurityUtils.currentUser()).isEmpty();
        assertThat(SecurityUtils.hasAnyRole("ADMIN")).isFalse();
    }

    @Test
    @DisplayName("Token chưa authenticated (setAuthenticated=false) -> không được coi là đăng nhập")
    void unauthenticatedToken() {
        CustomUserDetails p = TestUsers.principal("ADMIN");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(p, null));
        assertThat(SecurityUtils.currentUser()).isEmpty();
    }

    @Test
    @DisplayName("TC-UC03-04 | hasAnyRole so khớp chính xác ROLE_<code>, không nhận tiền tố/chuỗi con")
    void hasAnyRole() {
        TestUsers.login(TestUsers.principal("MANAGER"));
        assertThat(SecurityUtils.hasAnyRole("ADMIN", "MANAGER")).isTrue();
        assertThat(SecurityUtils.hasAnyRole("ADMIN")).isFalse();
        assertThat(SecurityUtils.hasAnyRole("MANAGE")).isFalse();
        assertThat(SecurityUtils.hasAnyRole("ROLE_MANAGER")).isFalse();
        assertThat(SecurityUtils.hasAnyRole()).isFalse();
    }

    @Test
    @DisplayName("CustomUserDetails.build: authority ROLE_<code>, cờ mustChangePassword, trạng thái -> isEnabled/isAccountNonLocked")
    void customUserDetailsBuild() {
        NguoiDung u = TestUsers.user("a@test.local", "ADMIN");
        u.setMustChangePassword(true);
        CustomUserDetails p = CustomUserDetails.build(u);
        assertThat(p.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_ADMIN");
        assertThat(p.isMustChangePassword()).isTrue();
        assertThat(p.isEnabled()).isTrue();

        u.setMustChangePassword(null);
        assertThat(CustomUserDetails.build(u).isMustChangePassword()).isFalse();

        for (UserStatus s : new UserStatus[]{UserStatus.PENDING_VERIFICATION, UserStatus.DISABLED, UserStatus.LOCKED, UserStatus.ANONYMIZED}) {
            u.setStatus(s);
            assertThat(CustomUserDetails.build(u).isEnabled()).as("status %s", s).isFalse();
        }
        u.setStatus(UserStatus.LOCKED);
        assertThat(CustomUserDetails.build(u).isAccountNonLocked()).isFalse();
    }
}
