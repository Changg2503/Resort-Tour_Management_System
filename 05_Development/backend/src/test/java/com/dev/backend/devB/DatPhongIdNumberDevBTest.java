package com.dev.backend.devB;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.dto.request.CheckInRequest;
import com.dev.backend.dto.request.DatPhongCreateRequest;
import com.dev.backend.dto.request.GuestDeclarationDto;
import com.dev.backend.entity.*;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.*;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.service.impl.DatPhongServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** UC02 phần DatPhong: mã hóa CCCD, che với mọi nhân viên, consent, khai báo lưu trú. */
class DatPhongIdNumberDevBTest {

    private static final String OWNER_ID = "owner-1";
    private static final String CCCD = "079123456789";

    private DatPhongRepository datPhongRepo;
    private HangPhongRepository hangPhongRepo;
    private PhongRepository phongRepo;
    private ChiTietDatPhongRepository ctRepo;
    private NguoiDungRepository userRepo;
    private KhaiBaoLuuTruRepository kbRepo;
    private ConsentService consentService;
    private AuditLogService audit;
    private CryptoService crypto;
    private DatPhongServiceImpl service;
    private NguoiDung owner;

    @BeforeEach
    void setUp() {
        datPhongRepo = mock(DatPhongRepository.class);
        hangPhongRepo = mock(HangPhongRepository.class);
        phongRepo = mock(PhongRepository.class);
        ctRepo = mock(ChiTietDatPhongRepository.class);
        userRepo = mock(NguoiDungRepository.class);
        kbRepo = mock(KhaiBaoLuuTruRepository.class);
        consentService = mock(ConsentService.class);
        audit = mock(AuditLogService.class);
        crypto = DevBTestSupport.newCrypto();
        service = new DatPhongServiceImpl(datPhongRepo, hangPhongRepo, phongRepo, ctRepo, userRepo, kbRepo,
                crypto, consentService, audit);
        owner = new NguoiDung();
        owner.setId(OWNER_ID);
        owner.setEmail("owner@test.local");
        when(datPhongRepo.save(any(DatPhong.class))).thenAnswer(inv -> {
            DatPhong d = inv.getArgument(0);
            if (d.getId() == null) d.setId("dp-1");
            return d;
        });
    }

    @AfterEach
    void tearDown() {
        DevBTestSupport.logout();
    }

    private DatPhong bookingWithEncryptedId() {
        DatPhong dp = DatPhong.builder().bookingCode("BK1").nguoiDung(owner).contactName("A")
                .checkInDate(LocalDate.now()).checkOutDate(LocalDate.now().plusDays(1))
                .idNumberEncrypted(crypto.encryptString(CCCD)).idNumberHash(crypto.idNumberHash(CCCD)).build();
        dp.setId("dp-1");
        when(datPhongRepo.findById("dp-1")).thenReturn(Optional.of(dp));
        return dp;
    }

    @Test
    void receptionistAndAdminSeeMaskedOnly() {
        bookingWithEncryptedId();
        for (String role : List.of("ADMIN", "RECEPTIONIST")) {
            DevBTestSupport.loginAs("staff-" + role, role);
            assertThat(service.layChiTietDatPhong("dp-1").getIdNumberMasked()).isEqualTo("****6789");
        }
    }

    @Test
    void managerGetsNoIdNumber_BR_LEGAL_06() {
        // Review wave 2 m4: MANAGER vẫn xem được đơn nhưng KHÔNG thấy số giấy tờ (kể cả bản che)
        bookingWithEncryptedId();
        DevBTestSupport.loginAs("staff-MANAGER", "MANAGER");
        var res = service.layChiTietDatPhong("dp-1");
        assertThat(res.getBookingCode()).isEqualTo("BK1");
        assertThat(res.getIdNumberMasked()).isNull();
    }

    @Test
    void ownerGuestSeesFull() {
        bookingWithEncryptedId();
        DevBTestSupport.loginAs(OWNER_ID, "GUEST");
        assertThat(service.layChiTietDatPhong("dp-1").getIdNumberMasked()).isEqualTo(CCCD);
    }

    @Test
    void otherGuestCannotViewBooking_403() {
        // Sau khi chặn IDOR (W1-M4): khách khác xem đơn người khác -> 403, không lộ cả bản che
        bookingWithEncryptedId();
        DevBTestSupport.loginAs("guest-2", "GUEST");
        assertThatThrownBy(() -> service.layChiTietDatPhong("dp-1"))
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void legacyRawStillDisplayedMasked() {
        DatPhong dp = DatPhong.builder().bookingCode("BK2").contactName("A")
                .checkInDate(LocalDate.now()).checkOutDate(LocalDate.now().plusDays(1)).build();
        dp.setIdNumberRaw(CCCD);
        dp.setId("dp-2");
        when(datPhongRepo.findById("dp-2")).thenReturn(Optional.of(dp));
        DevBTestSupport.loginAs("staff", "ADMIN");
        assertThat(service.layChiTietDatPhong("dp-2").getIdNumberMasked()).isEqualTo("****6789");
    }

    private DatPhongCreateRequest createRequest(boolean consent) {
        DatPhongCreateRequest r = new DatPhongCreateRequest();
        r.setHangPhongId("hp-1");
        r.setContactName("Nguyen Van A");
        r.setContactPhone("0901234567");
        r.setIdNumber(CCCD);
        r.setCheckInDate(LocalDate.now().plusDays(1));
        r.setCheckOutDate(LocalDate.now().plusDays(3));
        r.setConsentAccepted(consent);
        return r;
    }

    @Test
    void createBookingEncryptsIdNumber_andRecordsConsentViaService() {
        DevBTestSupport.loginAs(OWNER_ID, "GUEST");
        HangPhong hp = new HangPhong();
        hp.setId("hp-1");
        hp.setBasePrice(BigDecimal.valueOf(1000));
        when(hangPhongRepo.findById("hp-1")).thenReturn(Optional.of(hp));
        when(userRepo.findByEmail("owner@test.local")).thenReturn(Optional.of(owner));
        DongYDuLieu consent = DongYDuLieu.builder().consentType(ConsentType.IDENTITY_DOCUMENT).build();
        consent.setId("c-1");
        when(consentService.grant(owner, ConsentType.IDENTITY_DOCUMENT)).thenReturn(consent);

        var res = service.taoDatPhong(createRequest(true), "owner@test.local");

        ArgumentCaptor<DatPhong> cap = ArgumentCaptor.forClass(DatPhong.class);
        verify(datPhongRepo).save(cap.capture());
        DatPhong saved = cap.getValue();
        assertThat(saved.getIdNumberRaw()).isNull();
        assertThat(CryptoService.isEncrypted(saved.getIdNumberEncrypted())).isTrue();
        assertThat(saved.getIdNumberHash()).isEqualTo(crypto.idNumberHash(CCCD));
        // consent (timestamp + IP) được ghi TRƯỚC khi lưu CCCD
        var order = inOrder(consentService, datPhongRepo);
        order.verify(consentService).grant(owner, ConsentType.IDENTITY_DOCUMENT);
        order.verify(datPhongRepo).save(any());
        verify(audit).log(eq(AuditAction.IDENTITY_UPDATE), eq("DAT_PHONG"), anyString(),
                argThat(d -> d.contains("legalBasis=CONSENT") && d.contains("consentId=c-1") && !d.contains(CCCD)));
        assertThat(res.getIdNumberMasked()).isEqualTo(CCCD); // chính chủ
    }

    /* ---------------- W1-M6: không có bản ghi consent thì không lưu CCCD khi đặt phòng ---------------- */

    @Test
    void anonymousBookingWithIdNumber_returns400_andNothingSaved() {
        DevBTestSupport.logout();
        assertThatThrownBy(() -> service.taoDatPhong(createRequest(true), null))
                .isInstanceOf(CommonException.class)
                .satisfies(e -> {
                    assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(e.getMessage()).contains("đăng nhập");
                });
        verify(datPhongRepo, never()).save(any());
        verify(consentService, never()).grant(any(), any());
    }

    @Test
    void staffBookingOnBehalfWithIdNumber_returns400() {
        DevBTestSupport.loginAs("staff-1", "RECEPTIONIST");
        assertThatThrownBy(() -> service.taoDatPhong(createRequest(true), "staff-1@test.local"))
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(datPhongRepo, never()).save(any());
    }

    @Test
    void anonymousBookingWithoutIdNumber_stillWorks() {
        DevBTestSupport.logout();
        HangPhong hp = new HangPhong();
        hp.setId("hp-1");
        hp.setBasePrice(BigDecimal.valueOf(1000));
        when(hangPhongRepo.findById("hp-1")).thenReturn(Optional.of(hp));
        DatPhongCreateRequest r = createRequest(true);
        r.setIdNumber(null);

        var res = service.taoDatPhong(r, null);

        assertThat(res.getIdNumberMasked()).isNull();
        verify(consentService, never()).grant(any(), any());
    }

    @Test
    void createBookingWithIdNumberWithoutConsent_returns422() {
        DevBTestSupport.loginAs(OWNER_ID, "GUEST");
        assertThatThrownBy(() -> service.taoDatPhong(createRequest(false), "owner@test.local"))
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(datPhongRepo, never()).save(any());
    }

    @Test
    void checkInEncryptsGuestDeclarations_andContactId() {
        DevBTestSupport.loginAs("staff", "RECEPTIONIST");
        DatPhong dp = DatPhong.builder().bookingCode("BK3").contactName("A")
                .checkInDate(LocalDate.now()).checkOutDate(LocalDate.now().plusDays(1)).build();
        dp.setId("dp-3");
        when(datPhongRepo.findById("dp-3")).thenReturn(Optional.of(dp));
        HangPhong hp = new HangPhong();
        hp.setId("hp-1");
        Phong phong = new Phong();
        phong.setId("p-1");
        phong.setHangPhong(hp);
        when(phongRepo.findById("p-1")).thenReturn(Optional.of(phong));
        ChiTietDatPhong ct = ChiTietDatPhong.builder().datPhong(dp).hangPhong(hp).build();
        ct.setId("ct-1");
        when(ctRepo.findById("ct-1")).thenReturn(Optional.of(ct));

        GuestDeclarationDto g = new GuestDeclarationDto();
        g.setFullName("B");
        g.setDateOfBirth(LocalDate.of(1990, 1, 1));
        g.setIdNumber("001199000001");
        CheckInRequest req = new CheckInRequest();
        req.setChiTietDatPhongId("ct-1");
        req.setPhongId("p-1");
        req.setContactIdNumber(CCCD);
        req.setDanhSachKhach(List.of(g));

        var res = service.checkInLuuTru("dp-3", req);

        assertThat(dp.getIdNumberRaw()).isNull();
        assertThat(crypto.decryptToString(dp.getIdNumberEncrypted())).isEqualTo(CCCD);
        assertThat(res.getIdNumberMasked()).isEqualTo("****6789");
        ArgumentCaptor<KhaiBaoLuuTru> kb = ArgumentCaptor.forClass(KhaiBaoLuuTru.class);
        verify(kbRepo).save(kb.capture());
        byte[] enc = kb.getValue().getIdNumberEncrypted();
        assertThat(CryptoService.isEncrypted(enc)).isTrue();
        assertThat(new String(enc, StandardCharsets.ISO_8859_1)).doesNotContain("001199000001");
        assertThat(crypto.decryptToString(enc)).isEqualTo("001199000001");
        // Nhập tại quầy: căn cứ Luật Cư trú (không dựa vào consent)
        verify(audit, times(2)).log(eq(AuditAction.IDENTITY_UPDATE), eq("DAT_PHONG"), eq("dp-3"),
                argThat(d -> d.contains("legalBasis=LUAT_CU_TRU")));
    }
}
