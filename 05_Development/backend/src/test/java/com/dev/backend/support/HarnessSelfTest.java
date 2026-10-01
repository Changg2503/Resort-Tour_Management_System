package com.dev.backend.support;

import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.repository.DongYDuLieuRepository;
import com.dev.backend.repository.HoSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.RefreshTokenRepository;
import com.dev.backend.repository.VaiTroRepository;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Tự kiểm tra hạ tầng test: ngữ cảnh "toàn app trừ DB" khởi động được, repository bộ nhớ hoạt động đúng. */
class HarnessSelfTest extends AbstractApiTest {

    @Autowired
    NguoiDungRepository nguoiDungRepository;
    @Autowired
    VaiTroRepository vaiTroRepository;
    @Autowired
    HoSoKhachRepository hoSoKhachRepository;
    @Autowired
    DongYDuLieuRepository dongYDuLieuRepository;
    @Autowired
    RefreshTokenRepository refreshTokenRepository;
    @Autowired
    CryptoService cryptoService;
    @Autowired
    AuditLogService auditLogService;

    @Test
    @DisplayName("Harness | context khởi động; CryptoService dùng khóa test; PasswordEncoder là BCrypt")
    void contextLoads() {
        assertThat(cryptoService.decryptToString(cryptoService.encryptString("x"))).isEqualTo("x");
        assertThat(passwordEncoder.encode("Abcdefg1")).startsWith("$2");
        assertThat(roles).hasSize(6);
    }

    @Test
    @DisplayName("Harness | CRUD + derived query cơ bản trên NguoiDung / VaiTro")
    void derivedQueries() {
        NguoiDung a = saveUser("a@x.com", "ADMIN");
        saveUser("b@x.com", "ADMIN", UserStatus.DISABLED);
        saveUser("c@x.com", "GUEST");

        assertThat(nguoiDungRepository.findByEmail("a@x.com")).containsSame(a);
        assertThat(nguoiDungRepository.findByEmail("A@x.com")).isEmpty(); // so khớp chính xác -> service phải tự chuẩn hóa
        assertThat(nguoiDungRepository.existsByEmail("c@x.com")).isTrue();
        assertThat(nguoiDungRepository.findById(a.getId())).containsSame(a);
        assertThat(nguoiDungRepository.count()).isEqualTo(3);
        assertThat(nguoiDungRepository.findAll(PageRequest.of(0, 2)).getTotalElements()).isEqualTo(3);
        assertThat(vaiTroRepository.findByCode("MANAGER")).isPresent();
        verify(nguoiDungRepository).findByEmail("a@x.com");
    }

    @Test
    @DisplayName("Harness | engine hiểu đường dẫn lồng nhau, IsNull, OrderBy, First, count theo vai trò")
    void engineNestedPaths() throws Throwable {
        NguoiDung a = saveUser("a@x.com", "ADMIN");
        saveUser("b@x.com", "ADMIN");
        saveUser("c@x.com", "ADMIN", UserStatus.DISABLED);

        var ans = new InMemoryRepositoryAnswer(NguoiDungRepository.class, NguoiDung.class, db, new java.util.HashMap<>());
        // countByRoles_CodeAndStatus("ADMIN", ACTIVE)
        assertThat(invoke(ans, "countByRoles_CodeAndStatus", long.class, "ADMIN", UserStatus.ACTIVE)).isEqualTo(2L);
        assertThat(invoke(ans, "countByRolesCodeAndStatusAndDeletedAtIsNull", long.class, "ADMIN", UserStatus.ACTIVE)).isEqualTo(2L);
        assertThat(invoke(ans, "existsByEmailIgnoreCase", boolean.class, "A@X.COM")).isEqualTo(true);
        assertThat(invoke(ans, "findFirstByStatusOrderByEmailDesc", java.util.Optional.class, UserStatus.ACTIVE))
                .isEqualTo(java.util.Optional.of(userByEmail("b@x.com").orElseThrow()));
        assertThat((java.util.List<?>) invoke(ans, "findByStatusIn", java.util.List.class, java.util.List.of(UserStatus.DISABLED))).hasSize(1);
        assertThat((java.util.List<?>) invoke(ans, "findByRoles_CodeNot", java.util.List.class, "GUEST")).hasSize(3);

        HoSoKhach h = db.save(HoSoKhach.builder().nguoiDung(a).build());
        assertThat(hoSoKhachRepository.findByNguoiDung_Id(a.getId())).containsSame(h);

        DongYDuLieu c1 = db.save(DongYDuLieu.builder().nguoiDung(a).consentType(ConsentType.IDENTITY_DOCUMENT).policyVersion("v1").build());
        assertThat(dongYDuLieuRepository.findByNguoiDung_Id(a.getId())).containsExactly(c1);
        var ansC = new InMemoryRepositoryAnswer(DongYDuLieuRepository.class, DongYDuLieu.class, db, new java.util.HashMap<>());
        assertThat(invoke(ansC, "existsByNguoiDung_IdAndConsentTypeAndGrantedTrueAndRevokedAtIsNull", boolean.class,
                a.getId(), ConsentType.IDENTITY_DOCUMENT)).isEqualTo(true);
    }

    @Test
    @DisplayName("Harness | Specification (Criteria API) được thông dịch: join roles, equal, isNull, like(lower), in, or, phân trang")
    void specificationEvaluated() {
        saveUser("a1@x.com", "ADMIN");
        saveUser("a2@x.com", "ADMIN");
        saveUser("a3@x.com", "ADMIN", UserStatus.DISABLED);
        saveUser("guest@x.com", "GUEST");
        NguoiDung rec = saveUser("rec@x.com", "RECEPTIONIST");
        rec.setFullName("Lễ Tân Mai");

        org.springframework.data.jpa.domain.Specification<NguoiDung> activeAdmins = (root, query, cb) -> {
            var r = root.join("roles");
            return cb.and(cb.equal(r.get("code"), "ADMIN"), cb.equal(root.get("status"), UserStatus.ACTIVE),
                    cb.isNull(root.get("deletedAt")));
        };
        assertThat(nguoiDungRepository.count(activeAdmins)).isEqualTo(2);

        org.springframework.data.jpa.domain.Specification<NguoiDung> staff = (root, query, cb) -> {
            var r = root.join("roles");
            query.distinct(true);
            java.util.List<jakarta.persistence.criteria.Predicate> ps = new java.util.ArrayList<>();
            ps.add(r.get("code").in(java.util.List.of("RECEPTIONIST", "ADMIN")));
            ps.add(cb.or(cb.like(cb.lower(root.get("email")), "%rec%", '\\'), cb.like(cb.lower(root.get("fullName")), "%mai%", '\\')));
            return cb.and(ps.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        assertThat(nguoiDungRepository.findAll(staff)).containsExactly(rec);
        assertThat(nguoiDungRepository.findAll(staff, PageRequest.of(0, 10)).getTotalElements()).isEqualTo(1);

        org.springframework.data.jpa.domain.Specification<NguoiDung> byEmail = (root, query, cb) -> cb.equal(root.get("email"), "guest@x.com");
        assertThat(nguoiDungRepository.findOne(byEmail)).isPresent();
        org.springframework.data.jpa.domain.Specification<NguoiDung> none = (root, query, cb) -> cb.equal(root.get("email"), "khong@x.com");
        assertThat(nguoiDungRepository.findAll(none)).isEmpty();
        assertThat(nguoiDungRepository.exists(none)).isFalse();

        org.springframework.data.jpa.domain.Specification<NguoiDung> inBuilder = (root, query, cb) -> {
            var in = cb.in(root.get("status"));
            in.value(UserStatus.DISABLED);
            return in;
        };
        assertThat(nguoiDungRepository.findAll(inBuilder)).extracting(NguoiDung::getEmail).containsExactly("a3@x.com");
    }

    @Test
    @DisplayName("Harness | @Query wave 2 NguoiDungRepository.findForUpdateByEmail / lockActiveAdmins + saveAndFlush")
    void nguoiDungLockQueries() {
        NguoiDung a1 = saveUser("a1@x.com", "ADMIN");
        saveUser("a2@x.com", "ADMIN", UserStatus.DISABLED);
        saveUser("g@x.com", "GUEST");
        assertThat(nguoiDungRepository.findForUpdateByEmail("a1@x.com")).containsSame(a1);
        assertThat(nguoiDungRepository.findForUpdateByEmail("khong@x.com")).isEmpty();
        assertThat(nguoiDungRepository.lockActiveAdmins()).containsExactly(a1);
        NguoiDung n = TestUsers.user("new@x.com", "GUEST");
        n.setId(null);
        assertThat(nguoiDungRepository.saveAndFlush(n).getId()).isNotNull();
        assertThat(userByEmail("new@x.com")).isPresent();
    }

    @Test
    @DisplayName("Harness | @Query Phase 0 RefreshTokenRepository.revokeAllByUserId được mô phỏng")
    void refreshTokenQueries() {
        NguoiDung a = saveUser("a@x.com", "GUEST");
        RefreshToken t1 = db.save(RefreshToken.builder().nguoiDung(a).tokenHash("h1").expiresAt(LocalDateTime.now().plusDays(7)).build());
        RefreshToken t2 = db.save(RefreshToken.builder().nguoiDung(a).tokenHash("h2").expiresAt(LocalDateTime.now().minusDays(1)).build());
        assertThat(refreshTokenRepository.findByTokenHash("h1")).containsSame(t1);
        assertThat(refreshTokenRepository.revokeAllByUserId(a.getId(), LocalDateTime.now())).isEqualTo(2);
        assertThat(t1.getRevokedAt()).isNotNull();
        assertThat(refreshTokenRepository.deleteExpired(LocalDateTime.now())).isEqualTo(1);
        assertThat(db.all(RefreshToken.class)).containsExactly(t1);
        assertThat(t2).isNotNull();
    }

    @Test
    @DisplayName("Harness | AuditLogServiceImpl thật ghi vào bảng bộ nhớ nhat_ky_kiem_toan")
    void auditGoesToStore() {
        auditLogService.logAs("u1", "GUEST", com.dev.backend.constant.enums.AuditAction.REGISTER, "NGUOI_DUNG", "u1", null);
        assertThat(audits(com.dev.backend.constant.enums.AuditAction.REGISTER)).hasSize(1);
    }

    @Test
    @DisplayName("Harness | MockMvc + Spring Security thật: có đăng nhập thì vào được API cần xác thực")
    void securityWorks() throws Exception {
        NguoiDung a = saveUser("a@x.com", "ADMIN");
        mvc.perform(get("/api/user/user/" + a.getId()).with(TestUsers.as(a))).andExpect(status().isOk());
        int anon = mvc.perform(get("/api/user/user/" + a.getId())).andReturn().getResponse().getStatus();
        assertThat(anon).isIn(401, 403);
    }

    private static Object invoke(InMemoryRepositoryAnswer ans, String name, Class<?> rt, Object... args) throws Throwable {
        // Dựng interface động có method tên 'name' để engine đọc tên + kiểu trả về
        java.lang.reflect.Method m = FakeMethods.find(name, rt, args.length);
        var inv = org.mockito.Mockito.mock(org.mockito.invocation.InvocationOnMock.class);
        org.mockito.Mockito.when(inv.getMethod()).thenReturn(m);
        org.mockito.Mockito.when(inv.getArguments()).thenReturn(args);
        return ans.answer(inv);
    }

    /** Khai báo chữ ký giả để lấy java.lang.reflect.Method (tên + kiểu trả về) cho engine. */
    @SuppressWarnings("unused")
    interface FakeMethods {
        long countByRoles_CodeAndStatus(Object a, Object b);

        long countByRolesCodeAndStatusAndDeletedAtIsNull(Object a, Object b);

        boolean existsByEmailIgnoreCase(Object a);

        java.util.Optional<?> findFirstByStatusOrderByEmailDesc(Object a);

        java.util.List<?> findByStatusIn(Object a);

        java.util.List<?> findByRoles_CodeNot(Object a);

        boolean existsByNguoiDung_IdAndConsentTypeAndGrantedTrueAndRevokedAtIsNull(Object a, Object b);

        static java.lang.reflect.Method find(String name, Class<?> rt, int n) {
            for (java.lang.reflect.Method m : FakeMethods.class.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == n) return m;
            }
            throw new IllegalArgumentException(name);
        }
    }
}
