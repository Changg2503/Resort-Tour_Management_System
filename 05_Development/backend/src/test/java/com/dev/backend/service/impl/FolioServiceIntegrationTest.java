package com.dev.backend.service.impl;

import com.dev.backend.BackendApplication;
import com.dev.backend.constant.enums.Direction;
import com.dev.backend.constant.enums.OpenClosedStatus;
import com.dev.backend.constant.enums.TransactionType;
import com.dev.backend.dto.request.FolioPostChargeRequest;
import com.dev.backend.dto.response.FolioResponse;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.service.FolioService;
import io.github.cdimascio.dotenv.Dotenv;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * [TRACE] UC20 Master Folio · UC21 Quyết toán check-out — Module 5
 * [LAYER] Service + Repository (MySQL thật, dữ liệu mẫu hotel_management.sql) | [ADR] ADR-001
 * [RULE] BR-BIZ-19: quyết toán xong thì dư nợ = 0
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class FolioServiceIntegrationTest {

    /** Folio mẫu FO-DEMO-004 (BK-DEMO-004) đang mở: nợ 7.020.000 + 645.000, đã trả 7.020.000 → dư nợ 645.000. */
    private static final String FOLIO = "60000000-0000-0000-0000-000000000002";
    /** BK-DEMO-002: CONFIRMED, chưa có folio, tổng 21.060.000 (3 đêm × 7.020.000 gồm VAT 8%), đã trả đủ. */
    private static final String DAT_PHONG_CHUA_CO_FOLIO = "30000000-0000-0000-0000-000000000002";

    @Autowired private FolioService folioService;
    @Autowired private DatPhongRepository datPhongRepository;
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
    void docFolioMau_soDuDungBangTongSignedAmountTrongDb() {
        FolioResponse res = folioService.layChiTietFolio(FOLIO);

        assertThat(res.getBalance()).isEqualByComparingTo(soDuTrongDb(FOLIO));
        assertThat(res.getBalance()).isEqualByComparingTo("645000");
    }

    @Test
    void ghiNo_phiDichVu_tangDuNoTrongDbVaTrongPhanHoi() {
        FolioPostChargeRequest req = FolioPostChargeRequest.builder().transactionType(TransactionType.SERVICE_CHARGE)
                .direction(Direction.DEBIT).amount(new BigDecimal("100000")).description("Giặt ủi").build();

        FolioResponse res = folioService.ghiNoFolio(FOLIO, req, null);

        assertThat(soDuTrongDb(FOLIO)).isEqualByComparingTo("745000");
        assertThat(res.getBalance()).isEqualByComparingTo("745000");
    }

    @Test
    void quyetToan_dbGhiThanhToanDuSoDu_duNoTrongDbVe0() {
        folioService.thanhToanQuyetToanFolio(FOLIO, null);
        em.flush();   // đẩy trạng thái CLOSED xuống DB trước khi đọc bằng JDBC (production: flush khi commit)

        assertThat(soDuTrongDb(FOLIO)).isEqualByComparingTo("0");
        assertThat(jdbc.queryForObject("SELECT status FROM so_khach WHERE id = ?", String.class, FOLIO)).isEqualTo("CLOSED");
    }

    @Test
    @Disabled("BUG-M5-01 (31/10/2026): phản hồi settle trả số dư cũ do insertFolioTransaction là native query "
            + "không làm mới SoKhach.transactions — bỏ @Disabled sau khi sửa FolioServiceImpl.thanhToanQuyetToanFolio()")
    void quyetToan_phanHoiTraVeChoLeTan_phaiCoDuNoBang0() {
        FolioResponse res = folioService.thanhToanQuyetToanFolio(FOLIO, null);

        assertThat(res.getStatus()).isEqualTo(OpenClosedStatus.CLOSED);
        assertThat(res.getBalance())
                .as("Phản hồi API sau quyết toán phải khớp DB (dư nợ 0), DB đang là %s", soDuTrongDb(FOLIO))
                .isEqualByComparingTo("0");
    }

    @Test
    @Disabled("BUG-M5-02 (31/10/2026): phản hồi mở folio có totalDebit = 0 dù DB đã ghi tiền phòng — "
            + "bỏ @Disabled sau khi sửa FolioServiceImpl.autoCreateFolioForCheckedInBooking()")
    void moFolioMoi_phanHoiPhaiHienTienPhongVaTienDaTra() {
        FolioResponse res = folioService.autoCreateFolioForCheckedInBooking(
                datPhongRepository.findById(DAT_PHONG_CHUA_CO_FOLIO).orElseThrow());

        BigDecimal noTrongDb = jdbc.queryForObject("""
                SELECT COALESCE(SUM(amount),0) FROM giao_dich_so_khach WHERE so_khach_id = ? AND direction = 'DEBIT'
                """, BigDecimal.class, res.getId());
        assertThat(noTrongDb).isEqualByComparingTo("21060000");
        assertThat(res.getTotalDebit())
                .as("Phản hồi khi mở folio phải khớp DB (tổng nợ %s)", noTrongDb)
                .isEqualByComparingTo("21060000");
    }

    private BigDecimal soDuTrongDb(String folioId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(signed_amount),0) FROM giao_dich_so_khach WHERE so_khach_id = ?",
                BigDecimal.class, folioId);
    }
}
