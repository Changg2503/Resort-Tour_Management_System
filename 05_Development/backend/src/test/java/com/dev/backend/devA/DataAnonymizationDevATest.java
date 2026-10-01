package com.dev.backend.devA;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.repository.DatPhongRepository;
import com.dev.backend.repository.DongYDuLieuRepository;
import com.dev.backend.repository.HoSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.scheduler.DataRetentionScheduler;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Unit test nhanh của Dev A: DataAnonymizationService (BR-LEGAL-04, BR-DATA-04) + DataRetentionScheduler (BR-LEGAL-08). */
class DataAnonymizationDevATest {

    private static final String UID = "abcdef12-3456-7890-abcd-ef1234567890";

    private NguoiDungRepository userRepo;
    private HoSoKhachRepository hoSoRepo;
    private DatPhongRepository datPhongRepo;
    private DongYDuLieuRepository consentRepo;
    private IdDocumentStorageService storage;
    private ConsentService consentService;
    private RefreshTokenService refresh;
    private EmailService email;
    private AuditLogService audit;
    private EntityManager em;
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private DataAnonymizationService service;

    private NguoiDung user;
    private HoSoKhach hoSo;
    private DatPhong booking;

    @BeforeEach
    void setUp() {
        userRepo = mock(NguoiDungRepository.class);
        hoSoRepo = mock(HoSoKhachRepository.class);
        datPhongRepo = mock(DatPhongRepository.class);
        consentRepo = mock(DongYDuLieuRepository.class);
        storage = mock(IdDocumentStorageService.class);
        consentService = mock(ConsentService.class);
        refresh = mock(RefreshTokenService.class);
        email = mock(EmailService.class);
        audit = mock(AuditLogService.class);
        em = mock(EntityManager.class, RETURNS_DEEP_STUBS);
        Query residenceDelete = mock(Query.class, RETURNS_SELF);
        when(residenceDelete.executeUpdate()).thenReturn(2);
        when(em.createQuery(startsWith("delete from KhaiBaoLuuTru"))).thenReturn(residenceDelete);
        @SuppressWarnings("unchecked")
        TypedQuery<Long> countQuery = mock(TypedQuery.class, RETURNS_SELF);
        when(countQuery.getSingleResult()).thenReturn(1L);
        when(em.createQuery(anyString(), eq(Long.class))).thenReturn(countQuery);
        service = new DataAnonymizationService(userRepo, hoSoRepo, datPhongRepo, consentRepo, storage, consentService,
                refresh, encoder, email, audit, em);

        user = NguoiDung.builder().email("Khach@Mail.VN").fullName("Nguyễn Văn Khách").phone("0912345678")
                .passwordHash(encoder.encode("Abcdef12")).status(UserStatus.ACTIVE).verificationToken("tok").build();
        user.setId(UID);
        when(userRepo.findById(UID)).thenReturn(Optional.of(user));

        hoSo = HoSoKhach.builder().nguoiDung(user).idNumberEncrypted(new byte[]{1}).idNumberHash("h")
                .idDocumentImageUrl("11111111-2222-3333-4444-555555555555.enc").build();
        when(hoSoRepo.findByNguoiDung_Id(UID)).thenReturn(Optional.of(hoSo));

        booking = DatPhong.builder().bookingCode("BK1").nguoiDung(user).contactName("Nguyễn Văn Khách")
                .contactEmail("khach@mail.vn").contactPhone("0912345678").idNumberEncrypted(new byte[]{2})
                .idNumberHash("hh").status(BookingStatus.CHECKED_OUT).estimatedTotal(new BigDecimal("2800000"))
                .checkInDate(LocalDate.of(2026, 1, 1)).checkOutDate(LocalDate.of(2026, 1, 3)).build();
        when(datPhongRepo.findByNguoiDung_IdOrderByCreatedAtDesc(UID)).thenReturn(List.of(booking));

        DongYDuLieu active = DongYDuLieu.builder().nguoiDung(user).consentType(ConsentType.IDENTITY_DOCUMENT)
                .granted(true).build();
        DongYDuLieu revoked = DongYDuLieu.builder().nguoiDung(user).consentType(ConsentType.MARKETING)
                .granted(false).revokedAt(LocalDateTime.now()).build();
        when(consentRepo.findByNguoiDung_Id(UID)).thenReturn(List.of(active, revoked));
    }

    @Test
    void anonymize_anDanhToanBo_giuChungTuKeToan() {
        booking.setSpecialRequest("Gọi anh A 0912..., dị ứng hải sản");
        String detail = service.anonymize(UID);

        // nguoi_dung
        assertThat(user.getFullName()).isEqualTo("Anonymous_abcdef12");
        assertThat(user.getEmail()).isEqualTo(CryptoService.sha256Hex("khach@mail.vn") + "@anonymized.local");
        assertThat(user.getPhone()).isNull();
        assertThat(user.getVerificationToken()).isNull();
        assertThat(user.getStatus()).isEqualTo(UserStatus.ANONYMIZED);
        assertThat(user.getAnonymizedAt()).isNotNull();
        assertThat(user.getDeletedAt()).isNotNull();                        // BR-DATA-04 soft delete
        assertThat(encoder.matches("Abcdef12", user.getPasswordHash())).isFalse();
        // ho_so_khach + file ảnh
        verify(storage).delete("11111111-2222-3333-4444-555555555555.enc");
        verify(hoSoRepo).delete(hoSo);
        // consent: chỉ thu hồi loại còn hiệu lực
        verify(consentService).revoke(UID, ConsentType.IDENTITY_DOCUMENT);
        verify(consentService, never()).revoke(UID, ConsentType.MARKETING);
        // dat_phong: xóa liên hệ + số giấy tờ, giữ số tiền/ngày/trạng thái (BR-LEGAL-04)
        assertThat(booking.getContactName()).isEqualTo("Anonymous_abcdef12");
        assertThat(booking.getContactEmail()).isNull();
        assertThat(booking.getContactPhone()).isNull();
        assertThat(booking.getIdNumberEncrypted()).isNull();
        assertThat(booking.getIdNumberHash()).isNull();
        assertThat(booking.getEstimatedTotal()).isEqualByComparingTo("2800000");
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CHECKED_OUT);
        // thanh_toan.gateway_response (có thể chứa thông tin thẻ) bị xóa, giữ số tiền
        verify(em).createQuery(startsWith("update ThanhToan t set t.gatewayResponse = null"));
        // W2-M1: dat_tour + dat_ban (kèm ghi chú); W2-m7: ghi chú tự do
        verify(em).createQuery(startsWith("update DatTour t set t.contactName = :name, t.contactPhone = null"));
        verify(em).createQuery(startsWith("update DatBan d set d.contactName = :name, d.contactPhone = null, d.note = null"));
        verify(em).createQuery(startsWith("update DonMon m set m.note = null"));
        assertThat(booking.getSpecialRequest()).isNull();
        // W2-M2: xóa khai báo lưu trú đã export của booking CHECKED_OUT; phần còn lại giữ, ghi trong detail
        verify(em).createQuery(startsWith("delete from KhaiBaoLuuTru k where k.exportedAt is not null"));
        assertThat(detail).isEqualTo("pending_cancelled=0, residence_deleted=2, residence_kept=1");
        // phiên đăng nhập + email xác nhận tới email GỐC
        verify(refresh).revokeAllForUser(UID);
        verify(email).send(eq("Khach@Mail.VN"), anyString(), anyString());
    }

    @Test
    void anonymize_chayLai_khongLoi_khongGuiLaiEmail_emailGiuNguyen() {
        service.anonymize(UID);
        String hashedEmail = user.getEmail();
        LocalDateTime deletedAt = user.getDeletedAt();
        when(hoSoRepo.findByNguoiDung_Id(UID)).thenReturn(Optional.empty());

        service.anonymize(UID);

        assertThat(user.getEmail()).isEqualTo(hashedEmail);
        assertThat(user.getDeletedAt()).isEqualTo(deletedAt);
        verify(email, times(1)).send(anyString(), anyString(), anyString());
    }

    @Test
    void anonymize_W2m5_emailDuoiAnonymizedLocalNhungChuaAnDanh_vanBamVaGuiXacNhan() {
        user.setEmail("abc@anonymized.local");                            // người dùng đăng ký thật bằng domain này
        service.anonymize(UID);
        assertThat(user.getEmail()).isEqualTo(CryptoService.sha256Hex("abc@anonymized.local") + "@anonymized.local");
        verify(email).send(eq("abc@anonymized.local"), anyString(), anyString());
    }

    @Test
    void anonymize_W2m1_huyBookingPending_giuChungTu() {
        booking.setStatus(BookingStatus.PENDING);
        String detail = service.anonymize(UID);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getCancelledAt()).isNotNull();
        assertThat(booking.getEstimatedTotal()).isEqualByComparingTo("2800000");
        assertThat(detail).startsWith("pending_cancelled=1");
    }

    @Test
    void purgeResidenceDeclarations_W2M2_xoaDaExport_giuChuaExport_auditPendingExport() {
        String detailCapture = "deleted=2, pending_export=1, daysAfterCheckout=30";
        assertThat(service.purgeResidenceDeclarations(CUTOFF, 30)).isEqualTo(2);
        verify(em).createQuery(contains("k.exportedAt is not null"));
        verify(em).createQuery(contains("k.exportedAt is null"), eq(Long.class));
        verify(audit).logAs(isNull(), eq("SYSTEM"), eq(AuditAction.ID_DOCUMENT_RETENTION_PURGE), eq("KHAI_BAO_LUU_TRU"),
                isNull(), eq(detailCapture));
    }

    @Test
    void anonymize_loiGuiEmail_khongNemLoi() {
        doThrow(new RuntimeException("smtp")).when(email).send(anyString(), anyString(), anyString());
        service.anonymize(UID);                                           // W1-m7
        assertThat(user.getStatus()).isEqualTo(UserStatus.ANONYMIZED);
    }

    private static final LocalDate CUTOFF = LocalDate.of(2026, 8, 25);

    @Test
    void purgeIdDocument_xoaAnhGiuSoGiayTo_auditActorNull() {
        when(hoSoRepo.findForUpdateByNguoiDungId(UID)).thenReturn(Optional.of(hoSo));
        hoSo.setIdDocumentUploadedAt(CUTOFF.minusDays(5).atStartOfDay());
        assertThat(service.purgeIdDocument(UID, CUTOFF, 30)).isTrue();
        verify(storage).delete("11111111-2222-3333-4444-555555555555.enc");
        assertThat(hoSo.getIdDocumentImageUrl()).isNull();
        assertThat(hoSo.getIdNumberEncrypted()).isNotNull();                // BR-LEGAL-08: chỉ xóa ảnh
        verify(audit).logAs(isNull(), eq("SYSTEM"), eq(AuditAction.ID_DOCUMENT_RETENTION_PURGE), eq("NGUOI_DUNG"), eq(UID), anyString());
        // lần 2: không còn ảnh
        assertThat(service.purgeIdDocument(UID, CUTOFF, 30)).isFalse();
    }

    @Test
    void purgeIdDocument_W2m2_kiemTraLaiTruocKhiXoa_anhMoi_bookingMoi_khongXoa() {
        when(hoSoRepo.findForUpdateByNguoiDungId(UID)).thenReturn(Optional.of(hoSo));
        // ảnh vừa tải lên SAU mốc cutoff (giữa lúc job truy vấn và lúc xóa)
        hoSo.setIdDocumentUploadedAt(LocalDateTime.now());
        assertThat(service.purgeIdDocument(UID, CUTOFF, 30)).isFalse();
        // ảnh cũ nhưng khách vừa có booking đang hoạt động
        hoSo.setIdDocumentUploadedAt(CUTOFF.minusDays(5).atStartOfDay());
        when(datPhongRepo.existsByNguoiDung_IdAndStatusIn(eq(UID), anyCollection())).thenReturn(true);
        assertThat(service.purgeIdDocument(UID, CUTOFF, 30)).isFalse();
        // không có booking active nhưng có lần check-out sau cutoff
        when(datPhongRepo.existsByNguoiDung_IdAndStatusIn(eq(UID), anyCollection())).thenReturn(false);
        when(datPhongRepo.existsByNguoiDung_IdAndStatusAndCheckOutDateAfter(UID, BookingStatus.CHECKED_OUT, CUTOFF)).thenReturn(true);
        assertThat(service.purgeIdDocument(UID, CUTOFF, 30)).isFalse();

        verify(storage, never()).delete(anyString());
        assertThat(hoSo.getIdDocumentImageUrl()).isNotNull();
    }

    @Test
    void scheduler_cutoffTheoClock_loi1UserKhongChanUserKhac() {
        DataAnonymizationService anon = mock(DataAnonymizationService.class);
        YeuCauDuLieuService yc = mock(YeuCauDuLieuService.class);
        DataRetentionScheduler job = new DataRetentionScheduler(hoSoRepo, anon, yc, 30);
        job.setClock(Clock.fixed(Instant.parse("2026-09-24T03:00:00Z"), ZoneId.of("UTC")));
        when(hoSoRepo.findUserIdsWithExpiredIdDocument(eq(LocalDate.of(2026, 8, 25)), any(), eq(BookingStatus.CHECKED_OUT), anyCollection()))
                .thenReturn(List.of("u1", "u2", "u3"));
        LocalDate cutoff = LocalDate.of(2026, 8, 25);
        when(anon.purgeIdDocument("u1", cutoff, 30)).thenReturn(true);
        when(anon.purgeIdDocument("u2", cutoff, 30)).thenThrow(new RuntimeException("io"));
        when(anon.purgeIdDocument("u3", cutoff, 30)).thenReturn(true);

        assertThat(job.purgeExpiredIdDocuments()).isEqualTo(2);
    }

    @Test
    void scheduler_runDaily_moiPhanTryCatchRieng() {
        DataAnonymizationService anon = mock(DataAnonymizationService.class);
        YeuCauDuLieuService yc = mock(YeuCauDuLieuService.class);
        DataRetentionScheduler job = new DataRetentionScheduler(hoSoRepo, anon, yc, 30);
        LocalDateTime fixed = LocalDateTime.of(2026, 9, 24, 2, 0);
        job.setClock(Clock.fixed(fixed.atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault()));
        when(hoSoRepo.findUserIdsWithExpiredIdDocument(any(), any(), any(), anyCollection())).thenThrow(new RuntimeException("db"));
        when(yc.escalateUnreviewed(any())).thenThrow(new RuntimeException("x"));

        job.runDaily();

        verify(anon).purgeResidenceDeclarations(LocalDate.of(2026, 8, 25), 30);   // W2-M2
        verify(yc).escalateUnreviewed(fixed);
        verify(yc).retryProcessing(fixed);
    }
}
