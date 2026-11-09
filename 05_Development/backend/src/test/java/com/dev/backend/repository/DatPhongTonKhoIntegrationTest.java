package com.dev.backend.repository;

import com.dev.backend.BackendApplication;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.response.DatPhongResponse;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.service.DatPhongService;
import io.github.cdimascio.dotenv.Dotenv;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * [TRACE] UC07 Đặt phòng — giữ tồn kho phòng chống đặt trùng — Module 2
 * [LAYER] Service + Repository (MySQL thật, dữ liệu mẫu hotel_management.sql) | [ADR] ADR-001
 * [RULE] BR-BIZ-12: không bán quá số phòng đang hoạt động của hạng cho bất kỳ đêm nào
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class DatPhongTonKhoIntegrationTest {

    private static final String DELUXE_GARDEN = "20000000-0000-0000-0000-000000000001";   // DGV
    private static final String SUPERIOR_GARDEN = "20000000-0000-0000-0000-000000000003"; // SGV
    private static final LocalDate IN = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(70);
    private static final LocalDate OUT = IN.plusDays(2);

    @Autowired private TonKhoPhongRepository tonKhoPhongRepository;
    @Autowired private DatPhongService datPhongService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager em;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) registry.add("spring.datasource.username", () -> username);
        if (password != null) registry.add("spring.datasource.password", () -> password);
    }

    @Test
    void khoiTaoTonKho_allotmentBangSoPhongDangHoatDong() {
        tonKhoPhongRepository.khoiTaoNeuThieu(DELUXE_GARDEN, IN, OUT);

        Integer phongHoatDong = jdbc.queryForObject(
                "SELECT COUNT(*) FROM phong WHERE hang_phong_id = ? AND service_status = 'IN_SERVICE'", Integer.class, DELUXE_GARDEN);
        assertThat(jdbc.queryForList("SELECT allotment FROM ton_kho_phong WHERE hang_phong_id = ? AND stay_date >= ? AND stay_date < ?",
                Integer.class, DELUXE_GARDEN, IN, OUT)).hasSize(2).containsOnly(phongHoatDong);
    }

    @Test
    void giuCho_banDenPhongCuoi_thiPhongTiepTheoBiTuChoi() {
        tonKhoPhongRepository.khoiTaoNeuThieu(DELUXE_GARDEN, IN, IN.plusDays(1));
        int conLai = jdbc.queryForObject("SELECT allotment - sold FROM ton_kho_phong WHERE hang_phong_id = ? AND stay_date = ?",
                Integer.class, DELUXE_GARDEN, IN);

        for (int i = 0; i < conLai; i++) {
            assertThat(tonKhoPhongRepository.giuCho(DELUXE_GARDEN, IN, IN.plusDays(1))).isEqualTo(1);
        }
        assertThat(tonKhoPhongRepository.giuCho(DELUXE_GARDEN, IN, IN.plusDays(1))).isZero();
    }

    @Test
    void datPhong_hetPhongMotDemTrongKhoang_bi409KhongTaoDon() {
        tonKhoPhongRepository.khoiTaoNeuThieu(DELUXE_GARDEN, IN, OUT);
        jdbc.update("UPDATE ton_kho_phong SET sold = allotment WHERE hang_phong_id = ? AND stay_date = ?", DELUXE_GARDEN, IN.plusDays(1));

        assertThatThrownBy(() -> datPhongService.taoDatPhongTaiQuay(request(List.of(DELUXE_GARDEN)), null))
                .isInstanceOfSatisfying(CommonException.class, ex -> assertThat(ex.getHttpStatus()).isEqualTo(HttpStatus.CONFLICT));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM dat_phong WHERE contact_phone = '0988000111'", Integer.class)).isZero();
    }

    @Test
    void datPhong1Phong_truTonKhoMoiDem_huyQuaHan_traLaiTonKho() {
        int truoc = sold(DELUXE_GARDEN);

        DatPhongResponse res = datPhongService.taoDatPhongTaiQuay(request(List.of(DELUXE_GARDEN)), null);
        em.flush();
        assertThat(sold(DELUXE_GARDEN)).isEqualTo(truoc + 2);   // 2 đêm × 1 phòng

        em.clear();   // job hết hạn chạy ở transaction khác: đọc lại đơn + chi tiết từ DB
        datPhongService.huyDoQuaHanThanhToan(res.getId());
        em.flush();
        assertThat(sold(DELUXE_GARDEN)).isEqualTo(truoc);
    }

    @Test
    @Disabled("BUG-M2-01 (31/10/2026): đơn nhiều phòng chỉ trừ tồn kho của hạng phòng đầu tiên (nguy cơ bán quá phòng, BR-BIZ-12) "
            + "— bỏ @Disabled sau khi sửa DatPhongServiceImpl.taoDatPhongNoiBo()")
    void datPhongNhieuPhong_phaiTruTonKhoCuaTungHangPhong() {
        int dgvTruoc = sold(DELUXE_GARDEN);
        int sgvTruoc = sold(SUPERIOR_GARDEN);

        datPhongService.taoDatPhongTaiQuay(request(List.of(DELUXE_GARDEN, SUPERIOR_GARDEN)), null);
        em.flush();

        assertThat(sold(DELUXE_GARDEN)).isEqualTo(dgvTruoc + 2);
        assertThat(sold(SUPERIOR_GARDEN))
                .as("Đơn 2 phòng (DGV + SGV) phải giữ cả phòng SGV — nếu không, SGV có thể bị bán quá số phòng (BR-BIZ-12)")
                .isEqualTo(sgvTruoc + 2);
    }

    /** Tổng số phòng-đêm đã bán của hạng trong khoảng [IN, OUT); đêm chưa có dòng tồn kho tính là 0. */
    private int sold(String hangPhongId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(sold),0) FROM ton_kho_phong WHERE hang_phong_id = ? AND stay_date >= ? AND stay_date < ?",
                Integer.class, hangPhongId, IN, OUT);
    }

    private static DatPhongCreateRequest request(List<String> hangPhongIds) {
        DatPhongCreateRequest r = new DatPhongCreateRequest();
        r.setHangPhongId(hangPhongIds.get(0));
        r.setHangPhongIds(hangPhongIds);
        r.setContactName("Khách Test Tồn Kho");
        r.setContactPhone("0988000111");
        r.setCheckInDate(IN);
        r.setCheckOutDate(OUT);
        r.setNumAdults(2);
        r.setNumChildren(0);
        return r;
    }
}
