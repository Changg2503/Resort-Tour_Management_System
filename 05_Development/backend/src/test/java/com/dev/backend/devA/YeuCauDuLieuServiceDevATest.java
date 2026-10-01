package com.dev.backend.devA;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.constant.enums.DataRequestType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.dto.request.YeuCauDuLieuCreateRequest;
import com.dev.backend.dto.request.YeuCauDuLieuRejectRequest;
import com.dev.backend.dto.response.YeuCauDuLieuResponse;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.entity.YeuCauDuLieu;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.YeuCauDuLieuRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DataAnonymizationService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.impl.YeuCauDuLieuServiceImpl;
import com.dev.backend.service.entities.NguoiDungService;
import com.dev.backend.service.RefreshTokenService;
import com.dev.backend.mapper.NguoiDungMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Unit test nhanh của Dev A cho UC05 (YeuCauDuLieuServiceImpl) — Mockito, transaction manager giả. */
class YeuCauDuLieuServiceDevATest {

    private YeuCauDuLieuRepository ycRepo;
    private NguoiDungRepository userRepo;
    private DatPhongRepository datPhongRepo;
    private DataAnonymizationService anonymizer;
    private AuditLogService audit;
    private EmailService email;
    private JdbcTemplate jdbc;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private YeuCauDuLieuServiceImpl service;

    @BeforeEach
    void setUp() {
        ycRepo = mock(YeuCauDuLieuRepository.class);
        userRepo = mock(NguoiDungRepository.class);
        datPhongRepo = mock(DatPhongRepository.class);
        anonymizer = mock(DataAnonymizationService.class);
        audit = mock(AuditLogService.class);
        email = mock(EmailService.class);
        jdbc = mock(JdbcTemplate.class);
        NguoiDungService nguoiDungService = new NguoiDungService(userRepo, mock(NguoiDungMapper.class), encoder, audit,
                mock(RefreshTokenService.class));
        service = new YeuCauDuLieuServiceImpl(ycRepo, userRepo, datPhongRepo, anonymizer, audit, email,
                jdbc, nguoiDungService, mock(PlatformTransactionManager.class), 72);
        when(ycRepo.save(any(YeuCauDuLieu.class))).thenAnswer(i -> {
            YeuCauDuLieu y = i.getArgument(0);
            if (y.getId() == null) y.setId("yc-new");
            return y;
        });
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class))).thenReturn(BigDecimal.ZERO);
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    // ---------------------------------------------------------------- helpers

    private static NguoiDung user(String id, String role, String rawPassword, PasswordEncoder enc) {
        VaiTro v = VaiTro.builder().code(role).name(role).build();
        NguoiDung u = NguoiDung.builder().email(id + "@x.vn").fullName("U " + id)
                .passwordHash(enc.encode(rawPassword)).status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(v))).build();
        u.setId(id);
        return u;
    }

    private static void loginAs(String id, String role) {
        CustomUserDetails cud = new CustomUserDetails(id, id + "@x.vn", "h", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
    }

    private NguoiDung guestLoggedIn() {
        NguoiDung g = user("guest-1", "GUEST", "Abcdef12", encoder);
        when(userRepo.findById("guest-1")).thenReturn(Optional.of(g));
        when(userRepo.findForUpdateByEmail("guest-1@x.vn")).thenReturn(Optional.of(g));
        loginAs("guest-1", "GUEST");
        return g;
    }

    private YeuCauDuLieu request(String id, NguoiDung owner, DataRequestStatus status, LocalDateTime requestedAt) {
        YeuCauDuLieu y = YeuCauDuLieu.builder().nguoiDung(owner).requestType(DataRequestType.ERASURE)
                .status(status).requestedAt(requestedAt).build();
        y.setId(id);
        when(ycRepo.findForUpdateById(id)).thenReturn(Optional.of(y));
        when(ycRepo.findById(id)).thenReturn(Optional.of(y));
        return y;
    }

    private NguoiDung adminLoggedIn() {
        NguoiDung a = user("admin-1", "ADMIN", "Abcdef12", encoder);
        when(userRepo.findById("admin-1")).thenReturn(Optional.of(a));
        loginAs("admin-1", "ADMIN");
        return a;
    }

    private static HttpStatus statusOf(Throwable t) {
        return ((CommonException) t).getHttpStatus();
    }

    // ------------------------------------------------------------- gửi yêu cầu

    @Test
    @SuppressWarnings("unchecked")
    void gui_thanhCong_201Received_audit_emailAdminKhongPII() {
        guestLoggedIn();
        NguoiDung admin = user("admin-9", "ADMIN", "x", encoder);
        when(userRepo.findAll(any(Specification.class))).thenReturn(List.of(admin));

        YeuCauDuLieuResponse res = service.guiYeuCauXoa(new YeuCauDuLieuCreateRequest("Abcdef12", " không dùng nữa "));

        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        assertThat(res.getReason()).isEqualTo("không dùng nữa");
        verify(audit).log(AuditAction.DATA_ERASURE_REQUESTED, "YEU_CAU_DU_LIEU", "yc-new", "type=ERASURE");
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(email).send(eq("admin-9@x.vn"), anyString(), body.capture());
        assertThat(body.getValue()).contains("yc-new").doesNotContain("guest-1@x.vn").doesNotContain("U guest-1");
    }

    @Test
    void gui_saiMatKhau_400_tinhVaoBoDemKhoa_lan5_423() {
        NguoiDung g = guestLoggedIn();
        for (int i = 1; i <= 4; i++) {
            assertThatThrownBy(() -> service.guiYeuCauXoa(new YeuCauDuLieuCreateRequest("Sai12345", null)))
                    .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.BAD_REQUEST));
        }
        assertThat(g.getFailedLoginCount()).isEqualTo(4);
        assertThatThrownBy(() -> service.guiYeuCauXoa(new YeuCauDuLieuCreateRequest("Sai12345", null)))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.LOCKED));   // W1-m6 / BR-BIZ-02
        verify(ycRepo, never()).save(any());
    }

    @Test
    void gui_conBookingConfirmedCheckedIn_409_EF05A() {
        guestLoggedIn();
        when(datPhongRepo.existsByNguoiDung_IdAndStatusIn(eq("guest-1"), anyCollection())).thenReturn(true);
        assertThatThrownBy(() -> service.guiYeuCauXoa(new YeuCauDuLieuCreateRequest("Abcdef12", null)))
                .satisfies(t -> {
                    assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(t.getMessage()).isEqualTo("Vui lòng hoàn tất các đặt chỗ trước khi xóa dữ liệu");
                });
    }

    @Test
    void gui_daCoYeuCauDangXuLy_409() {
        guestLoggedIn();
        when(ycRepo.existsByNguoiDung_IdAndRequestTypeAndStatusIn(eq("guest-1"), eq(DataRequestType.ERASURE), anyCollection()))
                .thenReturn(true);
        assertThatThrownBy(() -> service.guiYeuCauXoa(new YeuCauDuLieuCreateRequest("Abcdef12", null)))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void gui_nhanVien_403() {
        NguoiDung staff = user("rec-1", "RECEPTIONIST", "Abcdef12", encoder);
        when(userRepo.findForUpdateByEmail("rec-1@x.vn")).thenReturn(Optional.of(staff));
        loginAs("rec-1", "RECEPTIONIST");
        assertThatThrownBy(() -> service.guiYeuCauXoa(new YeuCauDuLieuCreateRequest("Abcdef12", null)))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void cuaToi_layTheoSecurityContext() {
        NguoiDung g = guestLoggedIn();
        YeuCauDuLieu y = request("yc-1", g, DataRequestStatus.RECEIVED, LocalDateTime.now());
        when(ycRepo.findByNguoiDung_IdOrderByRequestedAtDesc("guest-1")).thenReturn(List.of(y));
        assertThat(service.cuaToi()).extracting(YeuCauDuLieuResponse::getId).containsExactly("yc-1");
    }

    // ------------------------------------------------------------------ duyệt

    @Test
    void duyet_thanhCong_processingRoiCompleted_hanDue72h_auditDayDu() {
        adminLoggedIn();
        NguoiDung g = user("guest-1", "GUEST", "x", encoder);
        YeuCauDuLieu y = request("yc-1", g, DataRequestStatus.RECEIVED, LocalDateTime.now().minusHours(1));

        YeuCauDuLieuResponse res = service.duyetYeuCau("yc-1");

        verify(anonymizer).anonymize("guest-1");
        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.COMPLETED);
        assertThat(y.getApprovedAt()).isNotNull();
        assertThat(y.getDueAt()).isEqualTo(y.getApprovedAt().plusHours(72));   // BR-LEGAL-03
        assertThat(y.getProcessedAt()).isNotNull();
        assertThat(y.getProcessedBy().getId()).isEqualTo("admin-1");
        verify(audit).log(eq(AuditAction.DATA_ERASURE_APPROVED), eq("YEU_CAU_DU_LIEU"), eq("yc-1"), anyString());
        verify(audit).log(eq(AuditAction.DATA_ERASURE_EXECUTED), eq("YEU_CAU_DU_LIEU"), eq("yc-1"), any());
    }

    @Test
    void duyet_khongPhaiReceived_409() {
        adminLoggedIn();
        request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.COMPLETED, LocalDateTime.now());
        assertThatThrownBy(() -> service.duyetYeuCau("yc-1"))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
        verify(anonymizer, never()).anonymize(any());
    }

    @Test
    void duyet_conBookingActive_409_giuReceived() {
        adminLoggedIn();
        YeuCauDuLieu y = request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, LocalDateTime.now());
        when(datPhongRepo.existsByNguoiDung_IdAndStatusIn(eq("guest-1"), anyCollection())).thenReturn(true);
        assertThatThrownBy(() -> service.duyetYeuCau("yc-1"))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
        assertThat(y.getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        verify(anonymizer, never()).anonymize(any());
    }

    @Test
    void duyet_conFolioNo_409() {
        adminLoggedIn();
        request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, LocalDateTime.now());
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class))).thenReturn(new BigDecimal("150000"));
        assertThatThrownBy(() -> service.duyetYeuCau("yc-1"))
                .satisfies(t -> {
                    assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(t.getMessage()).isEqualTo("Khách còn hóa đơn chưa thanh toán");
                });
    }

    @Test
    void duyet_viewFolioKhongTonTai_boQuaKiemTra() {
        adminLoggedIn();
        request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, LocalDateTime.now());
        when(jdbc.queryForObject(anyString(), eq(BigDecimal.class), any(Object[].class)))
                .thenThrow(new BadSqlGrammarException("q", "sql", new SQLException("no view")));
        assertThat(service.duyetYeuCau("yc-1").getStatus()).isEqualTo(DataRequestStatus.COMPLETED);
    }

    @Test
    void duyet_thucThiLoi_giuProcessing_auditFailed_khongNemLoi() {
        adminLoggedIn();
        YeuCauDuLieu y = request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, LocalDateTime.now());
        doThrow(new RuntimeException("disk")).when(anonymizer).anonymize("guest-1");

        YeuCauDuLieuResponse res = service.duyetYeuCau("yc-1");

        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.PROCESSING);
        assertThat(y.getDueAt()).isNotNull();
        verify(audit).log(eq(AuditAction.DATA_ERASURE_EXECUTION_FAILED), eq("YEU_CAU_DU_LIEU"), eq("yc-1"), anyString());
    }

    @Test
    void retry_W2m1_conBookingActive_khongAnDanh_giuProcessing_auditActiveBooking() {
        LocalDateTime now = LocalDateTime.now();
        YeuCauDuLieu y = request("yc-1", user("g1", "GUEST", "x", encoder), DataRequestStatus.PROCESSING, now.minusDays(1));
        y.setDueAt(now.plusHours(20));
        when(ycRepo.findByStatus(DataRequestStatus.PROCESSING)).thenReturn(List.of(y));
        when(datPhongRepo.existsByNguoiDung_IdAndStatusIn(eq("g1"), anyCollection())).thenReturn(true);

        assertThat(service.retryProcessing(now)).isZero();
        assertThat(y.getStatus()).isEqualTo(DataRequestStatus.PROCESSING);
        verify(anonymizer, never()).anonymize(any());
        verify(audit).logAs(isNull(), eq("SYSTEM"), eq(AuditAction.DATA_ERASURE_EXECUTION_FAILED), eq("YEU_CAU_DU_LIEU"),
                eq("yc-1"), eq("active_booking"));
    }

    @Test
    void duyet_executedAuditGhiTomTatTuAnonymize() {
        adminLoggedIn();
        request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, LocalDateTime.now());
        when(anonymizer.anonymize("guest-1")).thenReturn("pending_cancelled=0, residence_deleted=1, residence_kept=0");
        service.duyetYeuCau("yc-1");
        verify(audit).log(AuditAction.DATA_ERASURE_EXECUTED, "YEU_CAU_DU_LIEU", "yc-1",
                "pending_cancelled=0, residence_deleted=1, residence_kept=0");
    }

    // ---------------------------------------------------------------- từ chối

    @Test
    void tuChoi_rejected_lyDo_emailKhach_audit() {
        adminLoggedIn();
        YeuCauDuLieu y = request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, LocalDateTime.now());

        YeuCauDuLieuResponse res = service.tuChoiYeuCau("yc-1", new YeuCauDuLieuRejectRequest(" Đang tranh chấp "));

        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.REJECTED);
        assertThat(y.getRejectReason()).isEqualTo("Đang tranh chấp");
        assertThat(y.getProcessedAt()).isNotNull();
        verify(audit).log(AuditAction.DATA_ERASURE_REJECTED, "YEU_CAU_DU_LIEU", "yc-1", null);
        verify(email).send(eq("guest-1@x.vn"), anyString(), contains("Đang tranh chấp"));
    }

    @Test
    void tuChoi_khongPhaiReceived_409() {
        adminLoggedIn();
        request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.PROCESSING, LocalDateTime.now());
        assertThatThrownBy(() -> service.tuChoiYeuCau("yc-1", new YeuCauDuLieuRejectRequest("x")))
                .satisfies(t -> assertThat(statusOf(t)).isEqualTo(HttpStatus.CONFLICT));
    }

    // --------------------------------------------------------------- job/overdue

    @Test
    void danhSachAdmin_coCoOverdue() {
        NguoiDung g = user("guest-1", "GUEST", "x", encoder);
        YeuCauDuLieu old = request("yc-old", g, DataRequestStatus.RECEIVED, LocalDateTime.now().minusHours(73));
        YeuCauDuLieu fresh = request("yc-new", g, DataRequestStatus.RECEIVED, LocalDateTime.now().minusHours(1));
        when(ycRepo.findAllByOrderByRequestedAtDesc()).thenReturn(List.of(old, fresh));
        assertThat(service.layTatCaYeuCauAdmin(null))
                .extracting(YeuCauDuLieuResponse::isOverdue).containsExactly(true, false);
    }

    @Test
    @SuppressWarnings("unchecked")
    void escalate_EF05B_setEscalatedAt_audit_emailAdmin() {
        LocalDateTime now = LocalDateTime.now();
        YeuCauDuLieu y = request("yc-1", user("guest-1", "GUEST", "x", encoder), DataRequestStatus.RECEIVED, now.minusHours(80));
        when(ycRepo.findByStatusAndRequestedAtLessThanEqualAndEscalatedAtIsNull(DataRequestStatus.RECEIVED, now.minusHours(72)))
                .thenReturn(List.of(y));
        when(userRepo.findAll(any(Specification.class))).thenReturn(List.of(user("admin-9", "ADMIN", "x", encoder)));

        assertThat(service.escalateUnreviewed(now)).isEqualTo(1);
        assertThat(y.getEscalatedAt()).isEqualTo(now);
        verify(audit).logAs(isNull(), eq("SYSTEM"), eq(AuditAction.DATA_ERASURE_ESCALATED), eq("YEU_CAU_DU_LIEU"), eq("yc-1"), anyString());
        verify(email).send(eq("admin-9@x.vn"), anyString(), contains("yc-1"));
    }

    @Test
    void retry_thanhCong_completed_vaQuaHanThatBai_auditEscalated() {
        LocalDateTime now = LocalDateTime.now();
        YeuCauDuLieu ok = request("yc-ok", user("g1", "GUEST", "x", encoder), DataRequestStatus.PROCESSING, now.minusDays(2));
        ok.setDueAt(now.plusHours(10));
        YeuCauDuLieu bad = request("yc-bad", user("g2", "GUEST", "x", encoder), DataRequestStatus.PROCESSING, now.minusDays(5));
        bad.setDueAt(now.minusHours(1));
        when(ycRepo.findByStatus(DataRequestStatus.PROCESSING)).thenReturn(List.of(ok, bad));
        doThrow(new RuntimeException("x")).when(anonymizer).anonymize("g2");

        assertThat(service.retryProcessing(now)).isEqualTo(1);
        assertThat(ok.getStatus()).isEqualTo(DataRequestStatus.COMPLETED);
        assertThat(bad.getStatus()).isEqualTo(DataRequestStatus.PROCESSING);
        verify(audit).logAs(isNull(), eq("SYSTEM"), eq(AuditAction.DATA_ERASURE_ESCALATED), eq("YEU_CAU_DU_LIEU"),
                eq("yc-bad"), contains("quá hạn thực thi"));
    }
}
