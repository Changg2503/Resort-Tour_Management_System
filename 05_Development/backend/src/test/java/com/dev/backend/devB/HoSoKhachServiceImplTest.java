package com.dev.backend.devB;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.constant.enums.IdType;
import com.dev.backend.dto.request.HoSoKhachUpdateRequest;
import com.dev.backend.dto.response.HoSoGiayToFile;
import com.dev.backend.dto.response.HoSoKhachResponse;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.VaiTro;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.repository.HoSoKhachRepository;
import com.dev.backend.repository.NguoiDungRepository;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.service.AuditLogService;
import com.dev.backend.service.ConsentService;
import com.dev.backend.service.FileScanner;
import com.dev.backend.service.FileTypeDetector;
import com.dev.backend.service.IdDocumentStorageService;
import com.dev.backend.service.impl.HoSoKhachServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/** UC02 — TC-UC02-01..06 ở mức service (Mockito, không cần DB). */
class HoSoKhachServiceImplTest {

    private static final String USER_ID = "11111111-1111-1111-1111-111111111111";
    private static final String CCCD = "079123456789";
    private static final long MAX = 5L * 1024 * 1024;

    private HoSoKhachRepository hoSoRepo;
    private NguoiDungRepository userRepo;
    private ConsentService consentService;
    private IdDocumentStorageService storage;
    private FileScanner scanner;
    private AuditLogService audit;
    private CryptoService crypto;
    private HoSoKhachServiceImpl service;
    private NguoiDung user;

    @BeforeEach
    void setUp() {
        hoSoRepo = mock(HoSoKhachRepository.class);
        userRepo = mock(NguoiDungRepository.class);
        consentService = mock(ConsentService.class);
        storage = mock(IdDocumentStorageService.class);
        scanner = mock(FileScanner.class);
        audit = mock(AuditLogService.class);
        crypto = DevBTestSupport.newCrypto();
        service = new HoSoKhachServiceImpl(hoSoRepo, userRepo, consentService, crypto, storage,
                new FileTypeDetector(), scanner, audit, MAX);

        user = new NguoiDung();
        user.setId(USER_ID);
        VaiTro guestRole = new VaiTro();
        guestRole.setCode("GUEST");
        user.getRoles().add(guestRole);
        when(userRepo.findById(USER_ID)).thenReturn(Optional.of(user));
        when(userRepo.existsById(USER_ID)).thenReturn(true);
        when(hoSoRepo.findByNguoiDung_Id(USER_ID)).thenReturn(Optional.empty());
        when(hoSoRepo.save(any(HoSoKhach.class))).thenAnswer(inv -> {
            HoSoKhach h = inv.getArgument(0);
            if (h.getId() == null) h.setId("hs-1");
            return h;
        });
        when(consentService.findActive(anyString(), any())).thenReturn(Optional.empty());
        when(scanner.scan(any(), anyString())).thenReturn(FileScanner.ScanResult.ok());
        when(storage.store(any())).thenReturn("123e4567-e89b-12d3-a456-426614174000.enc");
        DevBTestSupport.loginAs(USER_ID, "GUEST");
    }

    @AfterEach
    void tearDown() {
        DevBTestSupport.logout();
    }

    private void withConsent() {
        DongYDuLieu c = DongYDuLieu.builder().consentType(ConsentType.IDENTITY_DOCUMENT)
                .granted(true).grantedAt(LocalDateTime.now()).policyVersion("ND356/2025-v1").build();
        when(consentService.hasActive(USER_ID, ConsentType.IDENTITY_DOCUMENT)).thenReturn(true);
        when(consentService.findActive(USER_ID, ConsentType.IDENTITY_DOCUMENT)).thenReturn(Optional.of(c));
    }

    /* ---------------- TC-UC02-02: consent ---------------- */

    @Test
    void updateWithIdNumberWithoutConsent_returns422_andSavesNothing() {
        HoSoKhachUpdateRequest req = HoSoKhachUpdateRequest.builder()
                .idType(IdType.CCCD).idNumber(CCCD).consentAccepted(false).build();

        assertThatThrownBy(() -> service.updateMine(req))
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(hoSoRepo, never()).save(any());
        verify(consentService, never()).grant(any(), any());
    }

    @Test
    void updateNonSensitiveFieldsWithoutConsent_isAllowed_AF02A() {
        HoSoKhachUpdateRequest req = HoSoKhachUpdateRequest.builder()
                .nationality("Việt Nam").permanentAddress("Hà Nội").build();

        HoSoKhachResponse res = service.updateMine(req);

        assertThat(res.getNationality()).isEqualTo("Việt Nam");
        assertThat(res.getIdNumberMasked()).isNull();
        verify(consentService, never()).grant(any(), any());
    }

    @Test
    void updateWithConsentAccepted_grantsConsentBeforeSaving_andEncrypts() {
        HoSoKhachUpdateRequest req = HoSoKhachUpdateRequest.builder()
                .idType(IdType.CCCD).idNumber("0791 2345 6789").consentAccepted(true).build();

        HoSoKhachResponse res = service.updateMine(req);

        var order = inOrder(consentService, hoSoRepo);
        order.verify(consentService).grant(user, ConsentType.IDENTITY_DOCUMENT);
        order.verify(hoSoRepo).save(any());

        ArgumentCaptor<HoSoKhach> cap = ArgumentCaptor.forClass(HoSoKhach.class);
        verify(hoSoRepo).save(cap.capture());
        HoSoKhach saved = cap.getValue();
        // TC-UC02-01: ciphertext v1, không chứa plaintext; hash đúng
        assertThat(CryptoService.isEncrypted(saved.getIdNumberEncrypted())).isTrue();
        assertThat(new String(saved.getIdNumberEncrypted(), StandardCharsets.ISO_8859_1)).doesNotContain(CCCD);
        assertThat(crypto.decryptToString(saved.getIdNumberEncrypted())).isEqualTo(CCCD);
        assertThat(saved.getIdNumberHash()).isEqualTo(crypto.idNumberHash(CCCD));
        // TC-UC02-04: response chỉ có bản che
        assertThat(res.getIdNumberMasked()).isEqualTo("****6789");
        // TC-UC02-03: audit chỉ ghi tên trường
        verify(audit).log(eq(AuditAction.IDENTITY_UPDATE), eq("HO_SO_KHACH"), eq(USER_ID),
                argThat(d -> d.contains("idNumber") && !d.contains(CCCD)));
    }

    /* ---------------- W1-m8: ngày cấp / nơi cấp / đổi loại giấy tờ cũng cần consent ---------------- */

    @Test
    void issuedDateOrPlaceWithoutConsent_returns422() {
        assertStatus(() -> service.updateMine(HoSoKhachUpdateRequest.builder()
                .idIssuedDate(java.time.LocalDate.of(2020, 1, 1)).build()), HttpStatus.UNPROCESSABLE_ENTITY);
        assertStatus(() -> service.updateMine(HoSoKhachUpdateRequest.builder()
                .idIssuedPlace("Cục CS QLHC về TTXH").build()), HttpStatus.UNPROCESSABLE_ENTITY);
        verify(hoSoRepo, never()).save(any());
    }

    @Test
    void changeIdTypeWithoutConsent_returns422_butSameTypeIsAllowed() {
        assertStatus(() -> service.updateMine(HoSoKhachUpdateRequest.builder()
                .idType(IdType.PASSPORT).build()), HttpStatus.UNPROCESSABLE_ENTITY);
        // idType trùng giá trị hiện tại (mặc định CCCD) không phải dữ liệu mới -> vẫn lưu được thông tin khác
        HoSoKhachResponse res = service.updateMine(HoSoKhachUpdateRequest.builder()
                .idType(IdType.CCCD).gender(com.dev.backend.constant.enums.Gender.FEMALE).idIssuedPlace("   ").build());
        assertThat(res.getGender()).isEqualTo(com.dev.backend.constant.enums.Gender.FEMALE);
        assertThat(res.getIdIssuedPlace()).isNull();
    }

    @Test
    void issuedDataWithConsentAccepted_isSaved() {
        HoSoKhachResponse res = service.updateMine(HoSoKhachUpdateRequest.builder()
                .idIssuedDate(java.time.LocalDate.of(2020, 1, 1)).idIssuedPlace("Hà Nội").consentAccepted(true).build());
        verify(consentService).grant(user, ConsentType.IDENTITY_DOCUMENT);
        assertThat(res.getIdIssuedPlace()).isEqualTo("Hà Nội");
    }

    @Test
    void invalidCccdFormat_returns400() {
        withConsent();
        HoSoKhachUpdateRequest req = HoSoKhachUpdateRequest.builder().idType(IdType.CCCD).idNumber("12345").build();
        assertThatThrownBy(() -> service.updateMine(req))
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void passportFormatAccepted() {
        withConsent();
        HoSoKhachResponse res = service.updateMine(HoSoKhachUpdateRequest.builder()
                .idType(IdType.PASSPORT).idNumber("c1234567").build());
        assertThat(res.getIdNumberMasked()).isEqualTo("****4567");
        assertThat(res.getIdentityConsentGranted()).isTrue();
    }

    /* ---------------- TC-UC02-06: upload ---------------- */

    @Test
    void uploadWithoutConsent_returns422() {
        MockMultipartFile f = new MockMultipartFile("file", "cccd.png", "image/png", DevBTestSupport.png(100));
        assertStatus(() -> service.uploadMyDocument(f), HttpStatus.UNPROCESSABLE_ENTITY);
        verify(storage, never()).store(any());
    }

    @Test
    void uploadTooLarge_returns413() {
        withConsent();
        MockMultipartFile f = new MockMultipartFile("file", "cccd.png", "image/png", DevBTestSupport.png((int) MAX + 1));
        assertStatus(() -> service.uploadMyDocument(f), HttpStatus.PAYLOAD_TOO_LARGE);
        verify(storage, never()).store(any());
    }

    @Test
    void uploadFakeImage_returns415() {
        withConsent();
        // Content-Type khai là image/jpeg nhưng nội dung là file thực thi
        MockMultipartFile f = new MockMultipartFile("file", "cccd.jpg", "image/jpeg",
                new byte[]{'M', 'Z', (byte) 0x90, 0, 3, 0, 0, 0});
        assertStatus(() -> service.uploadMyDocument(f), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void uploadExtensionMismatch_returns415() {
        withConsent();
        MockMultipartFile f = new MockMultipartFile("file", "cccd.pdf", "application/pdf", DevBTestSupport.png(100));
        assertStatus(() -> service.uploadMyDocument(f), HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void uploadRejectedByScanner_returns422() {
        withConsent();
        when(scanner.scan(any(), anyString())).thenReturn(FileScanner.ScanResult.infected("EICAR"));
        MockMultipartFile f = new MockMultipartFile("file", "cccd.png", "image/png", DevBTestSupport.png(100));
        assertStatus(() -> service.uploadMyDocument(f), HttpStatus.UNPROCESSABLE_ENTITY);
        verify(storage, never()).store(any());
    }

    @Test
    void uploadValid_storesEncryptedBytes_replacesOld_andAudits() {
        withConsent();
        HoSoKhach existing = HoSoKhach.builder().nguoiDung(user)
                .idDocumentImageUrl("00000000-0000-0000-0000-000000000000.enc").build();
        existing.setId("hs-1");
        when(hoSoRepo.findByNguoiDung_Id(USER_ID)).thenReturn(Optional.of(existing));
        byte[] png = DevBTestSupport.png(2048);
        png[100] = 42;
        MockMultipartFile f = new MockMultipartFile("file", "cccd.PNG", "application/octet-stream", png.clone());

        HoSoKhachResponse res = service.uploadMyDocument(f);

        ArgumentCaptor<byte[]> stored = ArgumentCaptor.forClass(byte[].class);
        verify(storage).store(stored.capture());
        assertThat(CryptoService.isEncrypted(stored.getValue())).isTrue();
        assertThat(crypto.decrypt(stored.getValue())).isEqualTo(png);
        assertThat(res.getHasIdDocument()).isTrue();
        assertThat(res.getIdDocumentMime()).isEqualTo("image/png");
        verify(storage).delete("00000000-0000-0000-0000-000000000000.enc");
        verify(audit).log(eq(AuditAction.ID_DOCUMENT_UPLOAD), eq("HO_SO_KHACH"), eq(USER_ID), contains("image/png"));
    }

    @Test
    void downloadMine_decrypts_andAuditsView() {
        byte[] png = DevBTestSupport.png(64);
        HoSoKhach h = HoSoKhach.builder().nguoiDung(user).idDocumentImageUrl("k.enc").idDocumentMime("image/png").build();
        when(hoSoRepo.findByNguoiDung_Id(USER_ID)).thenReturn(Optional.of(h));
        when(storage.read("k.enc")).thenReturn(crypto.encrypt(png));

        HoSoGiayToFile file = service.downloadMyDocument();

        assertThat(file.content()).isEqualTo(png);
        assertThat(file.mimeType()).isEqualTo("image/png");
        verify(audit).log(eq(AuditAction.ID_DOCUMENT_VIEW), eq("HO_SO_KHACH"), eq(USER_ID), anyString());
    }

    @Test
    void downloadMineWithoutDocument_returns404() {
        assertStatus(() -> service.downloadMyDocument(), HttpStatus.NOT_FOUND);
    }

    /* ---------------- TC-UC02-04: nhân viên chỉ thấy bản che ---------------- */

    @Test
    void staffViewIsMasked_andAudited() {
        DevBTestSupport.loginAs("staff-1", "ADMIN");
        HoSoKhach h = HoSoKhach.builder().nguoiDung(user).idType(IdType.CCCD)
                .idNumberEncrypted(crypto.encryptString(CCCD)).idNumberHash(crypto.idNumberHash(CCCD)).build();
        when(hoSoRepo.findByNguoiDung_Id(USER_ID)).thenReturn(Optional.of(h));

        HoSoKhachResponse res = service.getForStaff(USER_ID);

        assertThat(res.getIdNumberMasked()).isEqualTo("****6789");
        verify(audit).log(eq(AuditAction.IDENTITY_VIEW), eq("HO_SO_KHACH"), eq(USER_ID), anyString());
    }

    @Test
    void staffViewUnknownUser_returns404() {
        assertStatus(() -> service.getForStaff("nope"), HttpStatus.NOT_FOUND);
    }

    @Test
    void staffViewOfNonGuestAccount_returns404_s4() {
        NguoiDung admin = new NguoiDung();
        admin.setId("admin-2");
        VaiTro r = new VaiTro();
        r.setCode("ADMIN");
        admin.getRoles().add(r);
        when(userRepo.findById("admin-2")).thenReturn(Optional.of(admin));
        DevBTestSupport.loginAs("staff-1", "RECEPTIONIST");
        assertStatus(() -> service.getForStaff("admin-2"), HttpStatus.NOT_FOUND);
        assertStatus(() -> service.downloadForStaff("admin-2"), HttpStatus.NOT_FOUND);
        verify(audit, never()).log(any(), any(), any(), any());
    }

    /* ---------------- Thu hồi consent ---------------- */

    @Test
    void revokeIdentityConsent_deletesIdentityData_andFile() {
        HoSoKhach h = HoSoKhach.builder().nguoiDung(user).idType(IdType.CCCD)
                .idNumberEncrypted(crypto.encryptString(CCCD)).idNumberHash("h")
                .idDocumentImageUrl("k.enc").idDocumentMime("image/png").build();
        h.setId("hs-1");
        when(hoSoRepo.findByNguoiDung_Id(USER_ID)).thenReturn(Optional.of(h));

        HoSoKhachResponse res = service.revokeConsent("IDENTITY_DOCUMENT");

        verify(consentService).revoke(USER_ID, ConsentType.IDENTITY_DOCUMENT);
        assertThat(h.getIdNumberEncrypted()).isNull();
        assertThat(h.getIdNumberHash()).isNull();
        assertThat(h.getIdDocumentImageUrl()).isNull();
        verify(storage).delete("k.enc");
        assertThat(res.getIdNumberMasked()).isNull();
        assertThat(res.getHasIdDocument()).isFalse();
        verify(audit).log(eq(AuditAction.ID_DOCUMENT_DELETE), eq("HO_SO_KHACH"), eq(USER_ID), anyString());
    }

    @Test
    void revokeUnknownConsentType_returns400() {
        assertStatus(() -> service.revokeConsent("KHONG_CO"), HttpStatus.BAD_REQUEST);
    }

    private static void assertStatus(Runnable r, HttpStatus expected) {
        assertThatThrownBy(r::run)
                .isInstanceOf(CommonException.class)
                .satisfies(e -> assertThat(((CommonException) e).getHttpStatus()).isEqualTo(expected));
    }
}
