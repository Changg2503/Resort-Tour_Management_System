package com.dev.backend.service.privacy;

import com.dev.backend.BackendApplication;
import com.dev.backend.constant.enums.TableReservationStatus;
import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.repository.DatBanRepository;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DataAnonymizationService;
import io.github.cdimascio.dotenv.Dotenv;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * [TRACE] UC05 xóa tài khoản (cơ chế A) · Tự động xóa dữ liệu theo đơn (cơ chế B) — 11_Data_Erasure_Flow_Trace.md §7
 * [LAYER] Service + Repository trên MySQL thật (dữ liệu mẫu hotel_management.sql), mỗi test rollback.
 * Chạy trên DB khác bằng -DTEST_DB_NAME=... (mặc định hotel_management).
 */
@SpringBootTest(
        classes = BackendApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.task.scheduling.enabled=false")
@Transactional
class DataErasureIntegrationTest {

    /** Tài khoản demo xoa.ok@demo.phucnguyen.vn — mọi đơn đã kết thúc. */
    private static final String USER_ID = "10000000-0000-0000-0000-000000000011";
    private static final String ANOTHER_EMAIL = "nguoi.khac@test.vn";

    @Autowired private DataAnonymizationService dataAnonymizationService;
    @Autowired private PersonalDataPurgeService purgeService;
    @Autowired private DatBanRepository datBanRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    /** Audit ghi SAU khi transaction kết thúc (test luôn rollback) -> kiểm bằng spy thay vì đọc bảng. */
    @MockitoSpyBean private AuditLogService auditLogService;

    private String userEmail;
    private String tableId;

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        String username = dotenv.get("DB_USERNAME");
        String password = dotenv.get("DB_PASSWORD");
        if (username != null) registry.add("spring.datasource.username", () -> username);
        if (password != null) registry.add("spring.datasource.password", () -> password);
        String database = System.getProperty("TEST_DB_NAME");
        if (database != null) {
            registry.add("spring.datasource.url", () -> "jdbc:mysql://localhost:3306/" + database
                    + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8");
        }
    }

    @BeforeEach
    void setUp() {
        userEmail = jdbc.queryForObject("select email from nguoi_dung where id = ?", String.class, USER_ID);
        tableId = jdbc.queryForObject("select id from ban_an order by table_number limit 1", String.class);
    }

    // ───────────────────────── A — xóa tài khoản ─────────────────────────

    @Test
    void anDanh_xoaEmailDatBan_cheNhatKyThongBao_xoaNoiDungDanhGiaGiuSoSao() {
        String reservation = insertReservation(USER_ID, LocalDate.now().minusDays(3), "COMPLETED", "datban@khach.vn");
        String bookingCode = jdbc.queryForObject("select booking_code from dat_phong where nguoi_dung_id = ? limit 1",
                String.class, USER_ID);
        String logByEmail = insertNotification(userEmail, null);
        String logByReservationEmail = insertNotification("datban@khach.vn", null);
        String logByBookingCode = insertNotification("email.cu@khach.vn", bookingCode);
        String logOfOtherGuest = insertNotification(ANOTHER_EMAIL, "BK-KHONG-LIEN-QUAN");
        String review = insertReview(USER_ID, 4, "Phòng 101, gọi tôi số 0901234567");

        String detail = dataAnonymizationService.anonymize(USER_ID);
        entityManager.flush();

        Map<String, Object> account = jdbc.queryForMap("select email, full_name from nguoi_dung where id = ?", USER_ID);
        assertThat(account.get("email")).isEqualTo("anon_00000011@anonymized.local");
        assertThat(account.get("full_name")).isEqualTo("Anon_00000011");

        Map<String, Object> table = jdbc.queryForMap("select contact_name, contact_email, contact_phone, note from dat_ban where id = ?", reservation);
        assertThat(table.get("contact_name")).isEqualTo("Anon_00000011");
        assertThat(table.get("contact_email")).isNull();
        assertThat(table.get("contact_phone")).isNull();
        assertThat(table.get("note")).isNull();

        assertThat(recipient(logByEmail)).isEqualTo(PersonalDataPurgeService.PURGED_RECIPIENT);
        assertThat(recipient(logByReservationEmail)).isEqualTo(PersonalDataPurgeService.PURGED_RECIPIENT);
        assertThat(recipient(logByBookingCode)).isEqualTo(PersonalDataPurgeService.PURGED_RECIPIENT);
        assertThat(recipient(logOfOtherGuest)).as("không che nhầm của khách khác").isEqualTo(ANOTHER_EMAIL);

        Map<String, Object> reviewRow = jdbc.queryForMap("select comment, rating from danh_gia where id = ?", review);
        assertThat(reviewRow.get("comment")).isNull();
        assertThat(((Number) reviewRow.get("rating")).intValue()).isEqualTo(4);

        assertThat(detail).contains("notification_masked=").contains("review_cleared=");
    }

    @Test
    void datBanSapToi_chanXoaTaiKhoan_datBanDaQua_khongChan() {
        Set<TableReservationStatus> active = Set.of(TableReservationStatus.CONFIRMED, TableReservationStatus.SEATED);
        jdbc.update("update dat_ban set status = 'COMPLETED' where nguoi_dung_id = ? and status in ('CONFIRMED','SEATED')", USER_ID);

        insertReservation(USER_ID, LocalDate.now().minusDays(1), "CONFIRMED", null);
        assertThat(datBanRepository.existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual(
                USER_ID, active, LocalDate.now())).as("bàn hôm qua không chặn").isFalse();

        insertReservation(USER_ID, LocalDate.now().plusDays(1), "CONFIRMED", null);
        assertThat(datBanRepository.existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual(
                USER_ID, active, LocalDate.now())).as("bàn ngày mai phải chặn").isTrue();
    }

    // ───────────────────────── B — xóa theo đơn ─────────────────────────

    @Test
    void hangCho_datBanDaKetThuc_vaoHangCho_toiHanXoaLienHeVaCheNhatKy() {
        String reservation = insertReservation(null, LocalDate.now().minusDays(2), "COMPLETED", "vanglai@khach.vn");
        String log = insertNotification("vanglai@khach.vn", null);

        purgeService.enqueueEndedBookings();
        String entryId = jdbc.queryForObject("select id from hang_cho_xoa_du_lieu where target_type = 'DAT_BAN' and target_id = ?",
                String.class, reservation);
        jdbc.update("update hang_cho_xoa_du_lieu set due_at = now() - interval 1 minute where id = ?", entryId);

        assertThat(purgeService.purgeDue(entryId)).isTrue();
        entityManager.flush();

        Map<String, Object> table = jdbc.queryForMap("select contact_name, contact_email, contact_phone, note from dat_ban where id = ?", reservation);
        assertThat(table.get("contact_name")).isEqualTo(PersonalDataPurgeService.PURGED_NAME);
        assertThat(table.get("contact_email")).isNull();
        assertThat(table.get("contact_phone")).isNull();
        assertThat(table.get("note")).isNull();
        assertThat(recipient(log)).isEqualTo(PersonalDataPurgeService.PURGED_RECIPIENT);
        assertThat(jdbc.queryForObject("select status from hang_cho_xoa_du_lieu where id = ?", String.class, entryId))
                .isEqualTo("PURGED");
    }

    @Test
    void hangCho_datBanChuaKetThuc_khongXoa_ghiLyDo() {
        String reservation = insertReservation(null, LocalDate.now().plusDays(1), "CONFIRMED", "sapden@khach.vn");
        String entryId = insertQueueEntry(reservation);

        assertThat(purgeService.purgeDue(entryId)).isFalse();
        entityManager.flush();

        assertThat(jdbc.queryForObject("select contact_email from dat_ban where id = ?", String.class, reservation))
                .isEqualTo("sapden@khach.vn");
        assertThat(jdbc.queryForObject("select last_error from hang_cho_xoa_du_lieu where id = ?", String.class, entryId))
                .contains("Đặt bàn đang ở trạng thái CONFIRMED");
    }

    @Test
    void hangCho_loi5LanLienTiep_ghiAuditCanhBaoDungMotLan() {
        String reservation = insertReservation(null, LocalDate.now().minusDays(2), "COMPLETED", null);
        String entryId = insertQueueEntry(reservation);

        int attempts = 0;
        for (int i = 0; i < PersonalDataPurgeService.ALERT_ATTEMPTS + 2; i++) {
            attempts = purgeService.recordFailure(entryId, "Lỗi giả lập " + i);
        }

        assertThat(attempts).isEqualTo(PersonalDataPurgeService.ALERT_ATTEMPTS + 2);
        verify(auditLogService, times(1)).logAs(any(), any(), eq(AuditAction.PERSONAL_DATA_PURGE_STUCK),
                eq("DAT_BAN"), eq(reservation), eq("attempts=" + PersonalDataPurgeService.ALERT_ATTEMPTS));
    }

    // ───────────────────────── Dữ liệu tạm (rollback sau mỗi test) ─────────────────────────

    private String insertReservation(String userId, LocalDate date, String status, String email) {
        String id = UUID.randomUUID().toString();
        // Giờ ngẫu nhiên để không đụng UNIQUE (bàn, ngày, giờ) với dữ liệu mẫu
        int minute = (int) (Math.random() * 50);
        jdbc.update("insert into dat_ban (id, ban_an_id, nguoi_dung_id, reservation_date, slot_start, slot_end, party_size, "
                        + "contact_name, contact_phone, contact_email, note, status) "
                        + "values (?, ?, ?, ?, maketime(23, ?, 0), maketime(23, ?, 0), 2, 'Khách Test', '0909000111', ?, 'Dị ứng tôm', ?)",
                id, tableId, userId, date, minute, minute + 5, email, status);
        return id;
    }

    private String insertNotification(String recipient, String bookingCode) {
        String id = UUID.randomUUID().toString();
        jdbc.update("insert into nhat_ky_thong_bao (id, channel, template_code, recipient, payload, status) "
                        + "values (?, 'EMAIL', 'TEST', ?, ?, 'SENT')",
                id, recipient, bookingCode == null ? null : "{\"bookingCode\":\"" + bookingCode + "\"}");
        return id;
    }

    private String insertReview(String userId, int rating, String comment) {
        String id = UUID.randomUUID().toString();
        jdbc.update("insert into danh_gia (id, nguoi_dung_id, target_type, target_id, rating, comment) values (?, ?, 'RESTAURANT', ?, ?, ?)",
                id, userId, UUID.randomUUID().toString(), rating, comment);
        return id;
    }

    private String insertQueueEntry(String reservationId) {
        String id = UUID.randomUUID().toString();
        jdbc.update("insert into hang_cho_xoa_du_lieu (id, target_type, target_id, trigger_status, enqueued_at, due_at, status, attempts) "
                + "values (?, 'DAT_BAN', ?, 'COMPLETED', now(), now() - interval 1 minute, 'SCHEDULED', 0)", id, reservationId);
        return id;
    }

    private String recipient(String logId) {
        return jdbc.queryForObject("select recipient from nhat_ky_thong_bao where id = ?", String.class, logId);
    }
}
