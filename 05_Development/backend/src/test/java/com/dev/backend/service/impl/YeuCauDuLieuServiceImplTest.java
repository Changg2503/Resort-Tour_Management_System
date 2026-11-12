package com.dev.backend.service.impl;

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
import com.dev.backend.repository.DatTourRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.repository.YeuCauDuLieuRepository;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.DataAnonymizationService;
import com.dev.backend.service.EmailService;
import com.dev.backend.service.entities.NguoiDungService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * [TRACE] UC05 Quyền được xóa dữ liệu (NĐ 356/2025) — Module 1
 * [LAYER] Service | [ADR] ADR-001
 * [RULE] BR-LEGAL-03 (xử lý trong 72h), BR-LEGAL-05 (audit), BR-BIZ-10 (không xóa khi còn đơn), BR-BIZ-02 (xác nhận mật khẩu)
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class YeuCauDuLieuServiceImplTest {

    @Mock private YeuCauDuLieuRepository yeuCauRepository;
    @Mock private NguoiDungRepository nguoiDungRepository;
    @Mock private DatPhongRepository datPhongRepository;
    @Mock private DatTourRepository datTourRepository;
    @Mock private com.dev.backend.repository.DatBanRepository datBanRepository;
    @Mock private DataAnonymizationService anonymizationService;
    @Mock private AuditLogService auditLogService;
    @Mock private EmailService emailService;
    @Mock private JdbcTemplate jdbcTemplate;
    @Mock private NguoiDungService nguoiDungService;
    @Mock private PlatformTransactionManager transactionManager;

    private YeuCauDuLieuServiceImpl service;
    private NguoiDung khach;
    private YeuCauDuLieu yc;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        service = new YeuCauDuLieuServiceImpl(yeuCauRepository, nguoiDungRepository, datPhongRepository, datTourRepository,
                datBanRepository, anonymizationService, auditLogService, emailService, jdbcTemplate, nguoiDungService, transactionManager, 72);
        khach = NguoiDung.builder().email("khach@test.vn").fullName("Khách A").status(UserStatus.ACTIVE)
                .roles(new HashSet<>(Set.of(VaiTro.builder().code("GUEST").build()))).build();
        khach.setId("u-1");
        when(nguoiDungRepository.findForUpdateByEmail("khach@test.vn")).thenReturn(Optional.of(khach));
        when(yeuCauRepository.save(any(YeuCauDuLieu.class))).thenAnswer(inv -> {
            YeuCauDuLieu y = inv.getArgument(0);
            if (y.getId() == null) y.setId("yc-1");
            return y;
        });
        NguoiDung admin = NguoiDung.builder().email("admin@resort.vn").build();
        when(nguoiDungRepository.findAll(any(Specification.class))).thenReturn(List.of(admin));

        yc = YeuCauDuLieu.builder().nguoiDung(khach).requestType(DataRequestType.ERASURE).status(DataRequestStatus.RECEIVED)
                .requestedAt(LocalDateTime.now().minusHours(1)).build();
        yc.setId("yc-1");
        when(yeuCauRepository.findForUpdateById("yc-1")).thenReturn(Optional.of(yc));
        when(yeuCauRepository.findById("yc-1")).thenReturn(Optional.of(yc));
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any())).thenReturn(BigDecimal.ZERO);
        when(anonymizationService.anonymize("u-1")).thenReturn("anonymized");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    // ───────────────────────── Khách gửi yêu cầu ─────────────────────────

    @Test
    void guiYeuCau_taiKhoanNhanVien_403() {
        loginAs("u-1", "khach@test.vn", "GUEST");
        khach.getRoles().add(VaiTro.builder().code("RECEPTIONIST").build());

        assertStatus(() -> service.guiYeuCauXoa(req("Matkhau1")), HttpStatus.FORBIDDEN);
    }

    @Test
    void guiYeuCau_saiMatKhau_khongTaoYeuCau() {
        loginAs("u-1", "khach@test.vn", "GUEST");
        doThrow(new CommonException(HttpStatus.UNAUTHORIZED, "Mật khẩu xác nhận không đúng"))
                .when(nguoiDungService).verifyPasswordWithLockout(eq(khach), eq("sai"), anyString(), anyString());

        assertStatus(() -> service.guiYeuCauXoa(req("sai")), HttpStatus.UNAUTHORIZED);
        verify(yeuCauRepository, never()).save(any());
    }

    @Test
    void guiYeuCau_daCoYeuCauDangXuLy_409() {
        loginAs("u-1", "khach@test.vn", "GUEST");
        when(yeuCauRepository.existsByNguoiDung_IdAndRequestTypeAndStatusIn(eq("u-1"), eq(DataRequestType.ERASURE), any()))
                .thenReturn(true);

        assertStatus(() -> service.guiYeuCauXoa(req("Matkhau1")), HttpStatus.CONFLICT);
    }

    @Test
    void guiYeuCau_conDonPhongChoThanhToan_409() {
        loginAs("u-1", "khach@test.vn", "GUEST");
        when(datPhongRepository.existsByNguoiDung_IdAndStatusIn("u-1", YeuCauDuLieuServiceImpl.UNPAID_BOOKING)).thenReturn(true);

        assertThatThrownBy(() -> service.guiYeuCauXoa(req("Matkhau1")))
                .isInstanceOf(CommonException.class).hasMessageContaining("chờ thanh toán");
    }

    @Test
    void guiYeuCau_conDonTourDaXacNhanChuaDi_409() {
        loginAs("u-1", "khach@test.vn", "GUEST");
        when(datTourRepository.existsByNguoiDung_IdAndStatusIn("u-1", YeuCauDuLieuServiceImpl.ACTIVE_TOUR)).thenReturn(true);

        assertThatThrownBy(() -> service.guiYeuCauXoa(req("Matkhau1")))
                .isInstanceOf(CommonException.class).hasMessageContaining("hoàn tất các đặt chỗ");
    }

    @Test
    void guiYeuCau_conDatBanSapToi_409() {
        loginAs("u-1", "khach@test.vn", "GUEST");
        when(datBanRepository.existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual(
                eq("u-1"), eq(YeuCauDuLieuServiceImpl.ACTIVE_TABLE), eq(java.time.LocalDate.now()))).thenReturn(true);

        assertThatThrownBy(() -> service.guiYeuCauXoa(req("Matkhau1")))
                .isInstanceOf(CommonException.class).hasMessageContaining("đặt bàn nhà hàng sắp tới");
        verify(yeuCauRepository, never()).save(any());
    }

    @Test
    void jobThuLai_khachVuaDatBanMoi_chuaAnDanhHoa() {
        yc.setStatus(DataRequestStatus.PROCESSING);
        when(yeuCauRepository.findByStatus(DataRequestStatus.PROCESSING)).thenReturn(List.of(yc));
        when(datBanRepository.existsByNguoiDung_IdAndStatusInAndReservationDateGreaterThanEqual(
                eq("u-1"), eq(YeuCauDuLieuServiceImpl.ACTIVE_TABLE), any())).thenReturn(true);

        assertThat(service.retryProcessing(LocalDateTime.now())).isZero();

        verify(anonymizationService, never()).anonymize(anyString());
        assertThat(yc.getStatus()).isEqualTo(DataRequestStatus.PROCESSING);
    }

    @Test
    void guiYeuCau_hopLe_receivedGhiAudit_emailAdminKhongChuaThongTinCaNhan() {
        loginAs("u-1", "khach@test.vn", "GUEST");

        YeuCauDuLieuResponse res = service.guiYeuCauXoa(req("Matkhau1"));

        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        verify(auditLogService).log(eq(AuditAction.DATA_ERASURE_REQUESTED), anyString(), eq("yc-1"), anyString());
        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(emailService).send(eq("admin@resort.vn"), anyString(), body.capture());
        assertThat(body.getValue()).contains("yc-1").contains("72 giờ").doesNotContain("khach@test.vn").doesNotContain("Khách A");
    }

    // ───────────────────────── Admin duyệt / từ chối ─────────────────────────

    @Test
    void duyet_khachConNoFolio_409GiuNguyenReceived() {
        loginAs("admin-1", "admin@resort.vn", "ADMIN");
        when(jdbcTemplate.queryForObject(anyString(), eq(BigDecimal.class), any())).thenReturn(new BigDecimal("645000"));

        assertStatus(() -> service.duyetYeuCau("yc-1"), HttpStatus.CONFLICT);
        assertThat(yc.getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        verify(anonymizationService, never()).anonymize(anyString());
    }

    @Test
    void duyet_hopLe_anDanhHoaNgayVaHoanTat_hanXuLy72Gio() {
        loginAs("admin-1", "admin@resort.vn", "ADMIN");

        YeuCauDuLieuResponse res = service.duyetYeuCau("yc-1");

        verify(anonymizationService).anonymize("u-1");
        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.COMPLETED);
        assertThat(yc.getDueAt()).isEqualToIgnoringSeconds(yc.getApprovedAt().plusHours(72));
        verify(auditLogService).log(eq(AuditAction.DATA_ERASURE_APPROVED), anyString(), eq("yc-1"), anyString());
    }

    @Test
    void duyet_anDanhHoaLoi_giuProcessingDeJobThuLai() {
        loginAs("admin-1", "admin@resort.vn", "ADMIN");
        when(anonymizationService.anonymize("u-1")).thenThrow(new IllegalStateException("lỗi DB"));

        YeuCauDuLieuResponse res = service.duyetYeuCau("yc-1");

        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.PROCESSING);
        verify(auditLogService).log(eq(AuditAction.DATA_ERASURE_EXECUTION_FAILED), anyString(), eq("yc-1"), eq("IllegalStateException"));
    }

    @Test
    void duyet_yeuCauKhongConChoDuyet_409() {
        loginAs("admin-1", "admin@resort.vn", "ADMIN");
        yc.setStatus(DataRequestStatus.COMPLETED);

        assertStatus(() -> service.duyetYeuCau("yc-1"), HttpStatus.CONFLICT);
    }

    @Test
    void tuChoi_ghiLyDoVaBaoKhach() {
        loginAs("admin-1", "admin@resort.vn", "ADMIN");

        YeuCauDuLieuResponse res = service.tuChoiYeuCau("yc-1", YeuCauDuLieuRejectRequest.builder().reason("  Còn tranh chấp  ").build());

        assertThat(res.getStatus()).isEqualTo(DataRequestStatus.REJECTED);
        assertThat(yc.getRejectReason()).isEqualTo("Còn tranh chấp");
        verify(emailService).send(eq("khach@test.vn"), anyString(), any());
    }

    // ───────────────────────── Job ─────────────────────────

    @Test
    void jobCanhBao_yeuCauQua72GioChuaDuyet_ghiNhanVaBaoAdmin() {
        LocalDateTime now = LocalDateTime.now();
        when(yeuCauRepository.findByStatusAndRequestedAtLessThanEqualAndEscalatedAtIsNull(DataRequestStatus.RECEIVED, now.minusHours(72)))
                .thenReturn(List.of(yc));

        assertThat(service.escalateUnreviewed(now)).isEqualTo(1);
        assertThat(yc.getEscalatedAt()).isEqualTo(now);
        verify(emailService).send(eq("admin@resort.vn"), org.mockito.ArgumentMatchers.contains("CẢNH BÁO"), anyString());
    }

    @Test
    void jobThuLai_khachVuaDatDonMoi_chuaAnDanhHoa() {
        yc.setStatus(DataRequestStatus.PROCESSING);
        when(yeuCauRepository.findByStatus(DataRequestStatus.PROCESSING)).thenReturn(List.of(yc));
        when(datPhongRepository.existsByNguoiDung_IdAndStatusIn("u-1", YeuCauDuLieuServiceImpl.ACTIVE_BOOKING)).thenReturn(true);

        assertThat(service.retryProcessing(LocalDateTime.now())).isZero();
        verify(anonymizationService, never()).anonymize(anyString());
        assertThat(yc.getStatus()).isEqualTo(DataRequestStatus.PROCESSING);
    }

    private static YeuCauDuLieuCreateRequest req(String password) {
        return YeuCauDuLieuCreateRequest.builder().password(password).reason("Không dùng nữa").build();
    }

    private static void loginAs(String id, String email, String role) {
        CustomUserDetails user = new CustomUserDetails(id, email, "x", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)), false);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
    }

    private static void assertStatus(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, HttpStatus status) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CommonException.class,
                ex -> assertThat(ex.getHttpStatus()).isEqualTo(status));
    }
}
