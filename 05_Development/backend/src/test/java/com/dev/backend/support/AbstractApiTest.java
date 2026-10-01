package com.dev.backend.support;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.entity.VaiTro;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.FilterChainProxy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.DefaultMockMvcBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

/**
 * Lớp nền cho test API theo contract: toàn bộ ứng dụng (trừ CSDL) + Spring Security thật + MockMvc.
 * Mỗi test: CSDL bộ nhớ rỗng, đã seed 6 vai trò, email log rỗng (devMode = true).
 */
@SpringJUnitWebConfig(NoDbTestApplication.class)
public abstract class AbstractApiTest {

    @Autowired
    protected WebApplicationContext wac;
    @Autowired
    protected InMemoryStore db;
    @Autowired
    protected RecordingEmailService emails;
    @Autowired
    protected PasswordEncoder passwordEncoder;

    protected MockMvc mvc;
    protected final Map<String, VaiTro> roles = new HashMap<>();

    @BeforeEach
    void baseSetUp() {
        InMemoryRepositories.resetAll(wac);
        emails.reset();
        roles.clear();
        for (String code : TestUsers.ALL_ROLES) {
            roles.put(code, db.save(TestUsers.role(code)));
        }
        DefaultMockMvcBuilder b = MockMvcBuilders.webAppContextSetup(wac).apply(springSecurity());
        List<Filter> extra = servletFiltersOutsideSecurityChain();
        if (!extra.isEmpty()) b.addFilters(extra.toArray(new Filter[0]));
        mvc = b.build();
    }

    @AfterEach
    void baseTearDown() {
        TestUsers.logout();
    }

    /**
     * Spring Boot tự đăng ký mọi bean Filter vào servlet container. MockMvc thì không -> thêm các Filter bean
     * KHÔNG nằm trong SecurityFilterChain (vd RateLimitFilter nếu Dev C đăng ký dạng @Component thay vì addFilterBefore).
     */
    private List<Filter> servletFiltersOutsideSecurityChain() {
        Set<Class<?>> inChain = new HashSet<>();
        for (Filter f : wac.getBeansOfType(Filter.class).values()) {
            if (f instanceof FilterChainProxy fcp) {
                for (SecurityFilterChain c : fcp.getFilterChains()) c.getFilters().forEach(x -> inChain.add(x.getClass()));
            }
        }
        List<Filter> out = new ArrayList<>();
        wac.getBeansOfType(Filter.class).forEach((name, f) -> {
            if (f instanceof FilterChainProxy || name.equals("springSecurityFilterChain")) return;
            if (inChain.contains(f.getClass())) return;
            if (!f.getClass().getName().startsWith("com.dev.backend")) return;
            out.add(f);
        });
        return out;
    }

    // ------------------------------------------------------------------ seed dữ liệu

    protected NguoiDung saveUser(String email, String roleCode) {
        return saveUser(email, roleCode, UserStatus.ACTIVE);
    }

    protected NguoiDung saveUser(String email, String roleCode, UserStatus status) {
        NguoiDung u = TestUsers.user(email, roleCode, status);
        u.setRoles(new HashSet<>(Set.of(roles.get(roleCode))));
        if (status != UserStatus.PENDING_VERIFICATION) u.setEmailVerifiedAt(java.time.LocalDateTime.now().minusDays(1));
        return db.save(u);
    }

    protected NguoiDung reload(NguoiDung u) {
        return db.find(NguoiDung.class, u.getId());
    }

    protected Optional<NguoiDung> userByEmail(String email) {
        return db.all(NguoiDung.class).stream().filter(x -> email.equalsIgnoreCase(x.getEmail())).findFirst();
    }

    // ------------------------------------------------------------------ audit

    protected List<NhatKyKiemToan> audits(AuditAction action) {
        return db.all(NhatKyKiemToan.class).stream().filter(a -> a.getAction() == action).toList();
    }

    protected List<NhatKyKiemToan> audits() {
        return db.all(NhatKyKiemToan.class);
    }

    // ------------------------------------------------------------------ JSON

    /** json("email", "a@b.c", "consentAccepted", true) -> {"email":"a@b.c","consentAccepted":true} */
    protected static String json(Object... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < kv.length; i += 2) {
            if (i > 0) sb.append(',');
            sb.append(quote(String.valueOf(kv[i]))).append(':');
            Object v = kv[i + 1];
            if (v == null) sb.append("null");
            else if (v instanceof Number || v instanceof Boolean) sb.append(v);
            else if (v instanceof Enum<?> e) sb.append(quote(e.name()));
            else sb.append(quote(String.valueOf(v)));
        }
        return sb.append('}').toString();
    }

    private static String quote(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }

    protected static String body(MvcResult r) {
        return new String(r.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    protected static <T> T read(MvcResult r, String jsonPath) {
        return JsonPath.read(body(r), jsonPath);
    }
}
