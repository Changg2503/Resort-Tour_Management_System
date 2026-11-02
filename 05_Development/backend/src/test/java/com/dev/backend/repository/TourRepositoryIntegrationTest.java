package com.dev.backend.repository;

import com.dev.backend.BackendApplication;
import com.dev.backend.constant.enums.ReviewTargetType;
import com.dev.backend.entity.DanhGia;
import com.dev.backend.entity.NguoiDung;
import io.github.cdimascio.dotenv.Dotenv;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * [TRACE] UC16 giữ chỗ tour · UC18/UC19 đánh giá công khai — Module 4
 * [LAYER] Repository (MySQL thật, dữ liệu mẫu hotel_management.sql) | [ADR] ADR-001
 * [RULE] BR-BIZ-31 (trừ chỗ nguyên tử), BR-LEGAL-19, BR-BIZ-37 (chỉ hiện review đã duyệt)
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class TourRepositoryIntegrationTest {

    /** Lịch mẫu: sức chứa 12, đã bán 2 chỗ, SCHEDULED. */
    private static final String LICH = "51000000-0000-0000-0000-000000000003";
    /** Booking mẫu CONFIRMED thuộc lịch 51…001. */
    private static final String DAT_TOUR = "52000000-0000-0000-0000-000000000001";
    private static final String LICH_CUA_DAT_TOUR = "51000000-0000-0000-0000-000000000001";

    @Autowired private LichKhoiHanhTourRepository lichKhoiHanhRepository;
    @Autowired private DanhGiaRepository danhGiaRepository;
    @Autowired private NguoiDungRepository nguoiDungRepository;
    @Autowired private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) registry.add("spring.datasource.username", () -> username);
        if (password != null) registry.add("spring.datasource.password", () -> password);
    }

    @Test
    void giuCho_vuotSoChoConLai_khongCapNhatDong() {
        assertThat(lichKhoiHanhRepository.reserveSeats(LICH, 11)).isZero();
        assertThat(lich().get("booked_seats")).isEqualTo(2);
    }

    @Test
    void giuCho_vuaDuChoCuoi_tangSoChoVaTuChuyenFull_roiKhongNhanThem() {
        assertThat(lichKhoiHanhRepository.reserveSeats(LICH, 10)).isEqualTo(1);
        assertThat(lich()).containsEntry("booked_seats", 10 + 2).containsEntry("status", "FULL");

        assertThat(lichKhoiHanhRepository.reserveSeats(LICH, 1)).isZero();
    }

    @Test
    void hoanCho_lichFull_moBanLaiVaKhongAmSoCho() {
        lichKhoiHanhRepository.reserveSeats(LICH, 10);

        lichKhoiHanhRepository.releaseSeats(LICH, 3);
        assertThat(lich()).containsEntry("booked_seats", 9).containsEntry("status", "SCHEDULED");

        lichKhoiHanhRepository.releaseSeats(LICH, 50);
        assertThat(lich().get("booked_seats")).isEqualTo(0);
    }

    @Test
    void danhGiaCongKhai_chiDemVaTinhDiemReviewDaDuyet() {
        String tourId = jdbc.queryForObject("SELECT tour_id FROM lich_khoi_hanh_tour WHERE id = ?", String.class,
                LICH_CUA_DAT_TOUR);
        // DB ràng buộc 1 người chỉ 1 review / booking (uq_danh_gia_target) → dùng 2 tài khoản mẫu khác nhau
        NguoiDung nguoiViet = nguoiDungRepository.findByEmail("admin@phucnguyenresort.vn").orElseThrow();
        NguoiDung nguoiViet2 = nguoiDungRepository.findByEmail("admin2@phucnguyenresort.vn").orElseThrow();
        long truoc = danhGiaRepository.countTourReviews(tourId);

        danhGiaRepository.saveAndFlush(DanhGia.builder().nguoiDung(nguoiViet).targetType(ReviewTargetType.TOUR)
                .targetId(DAT_TOUR).rating(5).isVisible(true).build());
        danhGiaRepository.saveAndFlush(DanhGia.builder().nguoiDung(nguoiViet2).targetType(ReviewTargetType.TOUR)
                .targetId(DAT_TOUR).rating(1).isVisible(false).build());

        assertThat(danhGiaRepository.countTourReviews(tourId)).isEqualTo(truoc + 1);
        assertThat(danhGiaRepository.findPublicTourReviews(tourId, PageRequest.of(0, 10)).getContent())
                .allMatch(DanhGia::getIsVisible);
        if (truoc == 0) {
            assertThat(danhGiaRepository.avgTourRating(tourId)).isEqualTo(5.0);
        }
    }

    private Map<String, Object> lich() {
        return jdbc.queryForMap("SELECT booked_seats, status FROM lich_khoi_hanh_tour WHERE id = ?", LICH);
    }
}
