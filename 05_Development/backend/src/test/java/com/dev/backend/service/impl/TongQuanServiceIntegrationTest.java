package com.dev.backend.service.impl;

import com.dev.backend.BackendApplication;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.response.TongQuanResponse;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.TongQuanService;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * [TRACE] UC22 Occupancy dashboard · UC23 doanh thu theo nguồn — Module 5
 * [LAYER] Service + Repository (MySQL thật, dữ liệu mẫu hotel_management.sql) | [ADR] ADR-001
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class TongQuanServiceIntegrationTest {

    @Autowired private TongQuanService tongQuanService;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) registry.add("spring.datasource.username", () -> username);
        if (password != null) registry.add("spring.datasource.password", () -> password);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void admin_moiTruyVanDashboardChayDuocTrenMySql_vaSoLieuKhopDb() {
        loginAs("ADMIN");

        TongQuanResponse res = tongQuanService.layTongQuan();

        long tongPhong = jdbc.queryForObject("SELECT COUNT(*) FROM phong", Long.class);
        long dangLuuTru = jdbc.queryForObject("SELECT COUNT(*) FROM dat_phong WHERE status = 'CHECKED_IN'", Long.class);
        long choThanhToan = jdbc.queryForObject("SELECT COUNT(*) FROM dat_phong WHERE status = 'PENDING'", Long.class);
        assertThat(res.getPhong().getTongPhong()).isEqualTo(tongPhong);
        assertThat(res.getPhong().getTyLeLapDay()).isBetween(0.0, 100.0);
        assertThat(res.getLeTan().getDangLuuTru()).hasSize((int) dangLuuTru);
        assertThat(res.getLeTan().getDonChoThanhToan()).isEqualTo(choThanhToan);
        assertThat(res.getDoanhThu().getBayNgay()).hasSize(7);
        assertThat(res.getTour()).isNotNull();
        assertThat(res.getNhaHang()).isNotNull();
    }

    @Test
    void tyLeLapDay_khopCongThucTinhTrucTiepTuBangPhong() {
        loginAs("MANAGER");

        double tyLe = tongQuanService.layTongQuan().getPhong().getTyLeLapDay();

        Long hoatDong = jdbc.queryForObject("SELECT COUNT(*) FROM phong WHERE service_status = 'IN_SERVICE'", Long.class);
        Long coKhach = jdbc.queryForObject(
                "SELECT COUNT(*) FROM phong WHERE service_status = 'IN_SERVICE' AND occupancy_status = 'OCCUPIED'", Long.class);
        double kyVong = hoatDong == 0 ? 0 : Math.round(coKhach * 1000.0 / hoatDong) / 10.0;
        assertThat(tyLe).isEqualTo(kyVong);
    }

    private static void loginAs(String role) {
        CustomUserDetails user = new CustomUserDetails("it-" + role, role.toLowerCase() + "@test.vn", "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }
}
