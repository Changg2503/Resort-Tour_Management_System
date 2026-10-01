package com.dev.backend.contract.uc02;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.ConsentType;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.support.AbstractApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.List;

import static com.dev.backend.support.TestUsers.as;
import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Dev B: UC02 Hồ sơ & giấy tờ định danh (TEAM_CONTRACT mục 4.3).
 * <p>
 * Phụ thuộc (qua HTTP, không tham chiếu tên lớp): controller/HoSoKhachController (/api/me/ho-so, /consent, /giay-to),
 * controller/AdminHoSoKhachController (/api/admin/khach/{id}/ho-so[/giay-to]), service/HoSoKhachService+impl,
 * service/ConsentService+impl, service/IdDocumentStorageService+impl (store/read/delete, key ^[0-9a-f-]{36}\.enc$ —
 * gọi qua reflection theo tên interface), service/FileTypeDetector (magic bytes), service/FileScanner (NoOp),
 * dto HoSoKhachUpdateRequest{idType,idNumber,...,consentAccepted}, HoSoKhachResponse{idNumberMasked,hasIdDocument,...}.
 * Lưu trữ file: app.storage.id-documents-dir = target/test-storage/id-documents (application-test.yml).
 * Giả định: AF02-A — PUT chỉ có thông tin không định danh (nationality) mà không consent vẫn 200.
 * Trạng thái: chờ merge code Dev B. Chạy: runtests.sh &lt;backend&gt; contract.uc02
 */
@Tag("contract")
class HoSoKhachContractTest extends AbstractApiTest {

    static final String CCCD = "079203001234";
    static final String CLIENT_IP = "203.0.113.50";

    // magic bytes hợp lệ
    static final byte[] JPEG = concat(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10, 'J', 'F', 'I', 'F', 0x00}, filler(2048), new byte[]{(byte) 0xFF, (byte) 0xD9});
    static final byte[] PNG = concat(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R'}, filler(1024));
    static final byte[] WEBP = concat("RIFF".getBytes(StandardCharsets.US_ASCII), new byte[]{0x24, 0x04, 0, 0}, "WEBPVP8 ".getBytes(StandardCharsets.US_ASCII), filler(1024));
    static final byte[] PDF = concat("%PDF-1.4\n%âãÏÓ\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.ISO_8859_1), filler(512), "\n%%EOF\n".getBytes(StandardCharsets.US_ASCII));
    static final byte[] EXE = concat(new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0, 0, 0}, filler(1024));

    @Autowired
    CryptoService crypto;

    @Value("${app.storage.id-documents-dir}")
    String storageDir;

    NguoiDung khach;

    @BeforeEach
    void seed() {
        khach = saveUser("khach@test.local", "GUEST");
    }

    static byte[] filler(int n) {
        byte[] b = new byte[n];
        for (int i = 0; i < n; i++) b[i] = (byte) (i * 31 + 7);
        return b;
    }

    static byte[] concat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) n += p.length;
        byte[] out = new byte[n];
        int o = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, o, p.length);
            o += p.length;
        }
        return out;
    }

    ResultActions putHoSo(NguoiDung u, Object... extra) throws Exception {
        return mvc.perform(put("/api/me/ho-so").with(as(u)).with(ip(CLIENT_IP)).contentType(MediaType.APPLICATION_JSON).content(json(extra)));
    }

    ResultActions grantConsent(NguoiDung u) throws Exception {
        return mvc.perform(post("/api/me/ho-so/consent").with(as(u)).with(ip(CLIENT_IP)).contentType(MediaType.APPLICATION_JSON)
                .content(json("consentType", "IDENTITY_DOCUMENT")));
    }

    ResultActions upload(NguoiDung u, String filename, String contentType, byte[] data) throws Exception {
        // clone: service có thể xóa trắng (wipe) mảng byte của MultipartFile sau khi mã hóa — MockMultipartFile trả đúng mảng gốc
        return mvc.perform(multipart("/api/me/ho-so/giay-to").file(new MockMultipartFile("file", filename, contentType, data.clone()))
                .with(as(u)).with(ip(CLIENT_IP)));
    }

    HoSoKhach hoSo(NguoiDung u) {
        return db.all(HoSoKhach.class).stream().filter(h -> h.getNguoiDung() != null && u.getId().equals(h.getNguoiDung().getId()))
                .findFirst().orElse(null);
    }

    static void assertNoPii(List<NhatKyKiemToan> logs, String... pii) {
        for (NhatKyKiemToan l : logs) {
            for (String p : pii) assertThat(String.valueOf(l.getDetail())).as("audit %s không chứa PII", l.getAction()).doesNotContain(p);
        }
    }

    // ================================================================== TC-UC02-02 consent

    @Test
    @DisplayName("TC-UC02-02 | BR-LEGAL-02 | PUT số CCCD khi chưa đồng ý (consentAccepted=false/thiếu) -> 422, KHÔNG lưu dữ liệu định danh")
    void identityWithoutConsent422() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", false)
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value(422))
                .andExpect(jsonPath("$.msg").value(containsString("đồng ý")));
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD)
                .andExpect(status().is(422));
        HoSoKhach h = hoSo(khach);
        assertThat(h == null || h.getIdNumberEncrypted() == null).isTrue();
        assertThat(db.all(DongYDuLieu.class)).isEmpty();
    }

    @Test
    @DisplayName("TC-UC02-02 | upload ảnh giấy tờ khi chưa có consent -> 422, không lưu file")
    void uploadWithoutConsent422() throws Exception {
        upload(khach, "cccd.jpg", "image/jpeg", JPEG).andExpect(status().is(422));
        HoSoKhach h = hoSo(khach);
        assertThat(h == null || h.getIdDocumentImageUrl() == null).isTrue();
    }

    @Test
    @DisplayName("TC-UC02-02 | AF02-A | không consent vẫn lưu được thông tin KHÔNG định danh (quốc tịch) -> 200")
    void nonIdentityDataWithoutConsent() throws Exception {
        putHoSo(khach, "nationality", "Việt Nam", "consentAccepted", false).andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-UC02-02 | BR-LEGAL-02 | consentAccepted=true -> ghi dong_y_du_lieu (IDENTITY_DOCUMENT, ND356/2025-v1, IP thật) + audit CONSENT_GRANTED")
    void consentRecordedWithIpAndTimestamp() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", true).andExpect(status().isOk());
        assertThat(db.all(DongYDuLieu.class)).singleElement().satisfies(c -> {
            assertThat(c.getNguoiDung().getId()).isEqualTo(khach.getId());
            assertThat(c.getConsentType()).isEqualTo(ConsentType.IDENTITY_DOCUMENT);
            assertThat(c.getGranted()).isTrue();
            assertThat(c.getPolicyVersion()).isEqualTo("ND356/2025-v1");
            assertThat(c.getIpAddress()).isEqualTo(CLIENT_IP);
            assertThat(c.getRevokedAt()).isNull();
        });
        assertThat(audits(AuditAction.CONSENT_GRANTED)).hasSize(1);
    }

    @Test
    @DisplayName("TC-UC02-02 | POST /api/me/ho-so/consent rồi PUT CCCD (không cần gửi lại consentAccepted) -> 200")
    void separateConsentEndpoint() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD).andExpect(status().isOk());
    }

    // ================================================================== TC-UC02-01 mã hóa

    @Test
    @DisplayName("TC-UC02-01 | BR-LEGAL-01 | số CCCD lưu dạng ciphertext AES-GCM v1 (không chứa plaintext), hash HMAC tra cứu, response che ****")
    void idNumberEncryptedAtRest() throws Exception {
        MvcResult r = putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", true,
                "dateOfBirth", "1995-05-20", "gender", "MALE", "nationality", "Việt Nam")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.idNumberMasked").value("****1234"))
                .andExpect(content().string(not(containsString(CCCD))))
                .andReturn();

        HoSoKhach h = hoSo(khach);
        assertThat(h).isNotNull();
        byte[] enc = h.getIdNumberEncrypted();
        assertThat(CryptoService.isEncrypted(enc)).as("định dạng v1 [0x01][IV][ct+tag]").isTrue();
        assertThat(new String(enc, StandardCharsets.ISO_8859_1)).doesNotContain(CCCD)
                .doesNotContain(Base64.getEncoder().encodeToString(CCCD.getBytes(StandardCharsets.UTF_8)));
        assertThat(crypto.decryptToString(enc)).isEqualTo(CCCD);
        assertThat(h.getIdNumberHash()).as("hash tra cứu = HMAC-SHA256 có khóa (review C1)").isEqualTo(crypto.idNumberHash(CCCD))
                .isNotEqualTo(CryptoService.sha256Hex(CryptoService.normalizeIdNumber(CCCD)));
        assertThat(body(r)).doesNotContain(h.getIdNumberHash());

        mvc.perform(get("/api/me/ho-so").with(as(khach)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.idNumberMasked").value("****1234"))
                .andExpect(jsonPath("$.data.identityConsentGranted").value(true))
                .andExpect(content().string(not(containsString(CCCD))));
    }

    @Test
    @DisplayName("TC-UC02-01 | chưa có hồ sơ -> GET /api/me/ho-so 200, các trường null")
    void emptyProfile() throws Exception {
        mvc.perform(get("/api/me/ho-so").with(as(khach)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.idNumberMasked").doesNotExist())
                .andExpect(jsonPath("$.data.hasIdDocument").value(anyOf(nullValue(), equalTo(false))));
    }

    @Test
    @DisplayName("UC02 | validate số giấy tờ: CCCD phải 12 chữ số; PASSPORT 6–9 chữ/số -> sai 400")
    void idNumberFormat() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", "07920300123", "consentAccepted", true).andExpect(status().isBadRequest());
        putHoSo(khach, "idType", "CCCD", "idNumber", "07920300123A", "consentAccepted", true).andExpect(status().isBadRequest());
        putHoSo(khach, "idType", "PASSPORT", "idNumber", "B12", "consentAccepted", true).andExpect(status().isBadRequest());
        putHoSo(khach, "idType", "PASSPORT", "idNumber", "B1234567", "consentAccepted", true).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.idNumberMasked").value("****4567"));
    }

    @Test
    @DisplayName("TC-UC02-01 | BR-LEGAL-01 | file ảnh giấy tờ lưu trên đĩa đã mã hóa AES-GCM (<uuid>.enc), tải về giải mã đúng byte gốc")
    void documentEncryptedOnDisk() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        upload(khach, "cccd.jpg", "image/jpeg", JPEG).andExpect(status().isOk());

        HoSoKhach h = hoSo(khach);
        String key = h.getIdDocumentImageUrl();
        assertThat(key).matches("[0-9a-f-]{36}\\.enc");
        assertThat(h.getIdDocumentMime()).isEqualTo("image/jpeg");
        assertThat(h.getIdDocumentUploadedAt()).isNotNull();
        Path file = Paths.get(storageDir).resolve(key);
        assertThat(file).exists();
        byte[] onDisk = Files.readAllBytes(file);
        assertThat(CryptoService.isEncrypted(onDisk)).isTrue();
        assertThat(onDisk).isNotEqualTo(JPEG);
        assertThat(crypto.decrypt(onDisk)).isEqualTo(JPEG);

        MvcResult r = mvc.perform(get("/api/me/ho-so/giay-to").with(as(khach)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, startsWith("image/jpeg")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, startsWith("inline")))
                .andReturn();
        assertThat(r.getResponse().getContentAsByteArray()).isEqualTo(JPEG);
    }

    @Test
    @DisplayName("UC02 | upload file mới thay thế -> file cũ bị xóa khỏi storage")
    void reuploadDeletesOldFile() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        upload(khach, "a.jpg", "image/jpeg", JPEG).andExpect(status().isOk());
        String oldKey = hoSo(khach).getIdDocumentImageUrl();
        upload(khach, "b.png", "image/png", PNG).andExpect(status().isOk());
        String newKey = hoSo(khach).getIdDocumentImageUrl();
        assertThat(newKey).isNotEqualTo(oldKey);
        assertThat(Paths.get(storageDir).resolve(oldKey)).doesNotExist();
    }

    @Test
    @DisplayName("UC02 | chưa upload giấy tờ -> GET /api/me/ho-so/giay-to 404")
    void noDocument404() throws Exception {
        mvc.perform(get("/api/me/ho-so/giay-to").with(as(khach))).andExpect(status().isNotFound());
    }

    // ================================================================== TC-UC02-06 kiểm tra file

    @Test
    @DisplayName("TC-UC02-06 | BR-TECH-07 | JPG, PNG, WEBP, PDF hợp lệ (magic bytes khớp đuôi) -> 200")
    void validFormatsAccepted() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        upload(khach, "cccd.jpg", "image/jpeg", JPEG).andExpect(status().isOk());
        upload(khach, "cccd.jpeg", "image/jpeg", JPEG).andExpect(status().isOk());
        upload(khach, "cccd.png", "image/png", PNG).andExpect(status().isOk());
        upload(khach, "cccd.webp", "image/webp", WEBP).andExpect(status().isOk());
        upload(khach, "passport.pdf", "application/pdf", PDF).andExpect(status().isOk());
        assertThat(hoSo(khach).getIdDocumentMime()).isEqualTo("application/pdf");
    }

    @Test
    @DisplayName("TC-UC02-06 | BR-TECH-07 | file đúng 5MB -> 200; 5MB + 1 byte -> 413 'File quá lớn, tối đa 5MB'")
    void sizeLimit() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        int max = 5 * 1024 * 1024;
        byte[] exact = concat(JPEG, new byte[max - JPEG.length]);
        upload(khach, "exact.jpg", "image/jpeg", exact).andExpect(status().isOk());
        byte[] over = concat(JPEG, new byte[max - JPEG.length + 1]);
        upload(khach, "big.jpg", "image/jpeg", over)
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value(413))
                .andExpect(jsonPath("$.msg").value("File quá lớn, tối đa 5MB"));
    }

    @Test
    @DisplayName("TC-UC02-06 | BR-TECH-07 | file .exe đổi đuôi .jpg (kể cả Content-Type image/jpeg) -> 415")
    void exeRenamedRejected() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        upload(khach, "cccd.jpg", "image/jpeg", EXE)
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(415))
                .andExpect(jsonPath("$.msg").value(containsString("JPG, PNG, WEBP, PDF")));
        HoSoKhach h = hoSo(khach);
        assertThat(h == null || h.getIdDocumentImageUrl() == null).isTrue();
    }

    @Test
    @DisplayName("TC-UC02-06 | magic bytes không khớp phần mở rộng (PNG đặt tên .jpg, JPEG đặt tên .pdf), .txt, .svg, file rỗng -> 415/400")
    void mismatchRejected() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        upload(khach, "anh.jpg", "image/jpeg", PNG).andExpect(status().isUnsupportedMediaType());
        upload(khach, "tai-lieu.pdf", "application/pdf", JPEG).andExpect(status().isUnsupportedMediaType());
        upload(khach, "ghi-chu.txt", "text/plain", "xin chao".getBytes(StandardCharsets.UTF_8)).andExpect(status().isUnsupportedMediaType());
        upload(khach, "x.svg", "image/svg+xml", "<svg xmlns='http://www.w3.org/2000/svg'><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8))
                .andExpect(status().isUnsupportedMediaType());
        int empty = upload(khach, "rong.jpg", "image/jpeg", new byte[0]).andReturn().getResponse().getStatus();
        assertThat(empty).isIn(400, 415);
    }

    // ================================================================== TC-UC02-04 che số / RBAC

    @Test
    @DisplayName("TC-UC02-04 | BR-LEGAL-06 | RECEPTIONIST/ADMIN xem hồ sơ khách: chỉ thấy số che ****1234, không có plaintext; audit IDENTITY_VIEW")
    void staffSeesMaskedOnly() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", true).andExpect(status().isOk());
        for (String role : new String[]{"RECEPTIONIST", "ADMIN"}) {
            NguoiDung staff = saveUser(role.toLowerCase() + "@test.local", role);
            mvc.perform(get("/api/admin/khach/{id}/ho-so", khach.getId()).with(as(staff)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.idNumberMasked").value("****1234"))
                    .andExpect(content().string(not(containsString(CCCD))));
        }
        List<NhatKyKiemToan> views = audits(AuditAction.IDENTITY_VIEW);
        assertThat(views).hasSize(2).allSatisfy(l -> assertThat(l.getTargetId()).isIn(khach.getId(), hoSo(khach).getId()));
        assertNoPii(views, CCCD, "khach@test.local");
    }

    @Test
    @DisplayName("TC-UC02-04 | BR-LEGAL-06 | GUEST (kể cả chính chủ), FNB_STAFF, TOUR_GUIDE, MANAGER gọi API admin hồ sơ -> 403")
    void nonReceptionRolesForbidden() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", true).andExpect(status().isOk());
        NguoiDung other = saveUser("other@test.local", "GUEST");
        NguoiDung fnb = saveUser("fnb@test.local", "FNB_STAFF");
        NguoiDung guide = saveUser("guide@test.local", "TOUR_GUIDE");
        NguoiDung manager = saveUser("manager@test.local", "MANAGER");   // wave 2: bỏ MANAGER (BR-LEGAL-06 đặc quyền tối thiểu)
        for (NguoiDung u : new NguoiDung[]{khach, other, fnb, guide, manager}) {
            mvc.perform(get("/api/admin/khach/{id}/ho-so", khach.getId()).with(as(u)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("1234"))));
            mvc.perform(get("/api/admin/khach/{id}/ho-so/giay-to", khach.getId()).with(as(u)))
                    .andExpect(status().isForbidden());
        }
        assertThat(audits(AuditAction.IDENTITY_VIEW)).isEmpty();
    }

    @Test
    @DisplayName("TC-UC02-04 | xem ẢNH giấy tờ khách: RECEPTIONIST/ADMIN -> 200 (audit ID_DOCUMENT_VIEW); MANAGER -> 403")
    void adminDocumentViewRoles() throws Exception {
        grantConsent(khach).andExpect(status().isOk());
        upload(khach, "cccd.jpg", "image/jpeg", JPEG).andExpect(status().isOk());
        NguoiDung rec = saveUser("rec@test.local", "RECEPTIONIST");
        NguoiDung admin = saveUser("admin@test.local", "ADMIN");
        NguoiDung manager = saveUser("manager@test.local", "MANAGER");
        for (NguoiDung u : new NguoiDung[]{rec, admin}) {
            MvcResult r = mvc.perform(get("/api/admin/khach/{id}/ho-so/giay-to", khach.getId()).with(as(u)))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                    .andReturn();
            assertThat(r.getResponse().getContentAsByteArray()).isEqualTo(JPEG);
        }
        mvc.perform(get("/api/admin/khach/{id}/ho-so/giay-to", khach.getId()).with(as(manager))).andExpect(status().isForbidden());
        assertThat(audits(AuditAction.ID_DOCUMENT_VIEW)).hasSize(2)
                .extracting(NhatKyKiemToan::getActorId).containsExactlyInAnyOrder(rec.getId(), admin.getId());
    }

    // ================================================================== TC-UC02-03 audit

    @Test
    @DisplayName("TC-UC02-03 | BR-LEGAL-05 | audit IDENTITY_UPDATE (tên trường), ID_DOCUMENT_UPLOAD, ID_DOCUMENT_VIEW; actor + IP; không PII")
    void auditTrail() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", true, "permanentAddress", "12 Lê Lợi, Huế")
                .andExpect(status().isOk());
        upload(khach, "cccd.jpg", "image/jpeg", JPEG).andExpect(status().isOk());
        mvc.perform(get("/api/me/ho-so/giay-to").with(as(khach)).with(ip(CLIENT_IP))).andExpect(status().isOk());

        for (AuditAction a : new AuditAction[]{AuditAction.IDENTITY_UPDATE, AuditAction.ID_DOCUMENT_UPLOAD, AuditAction.ID_DOCUMENT_VIEW}) {
            List<NhatKyKiemToan> logs = audits(a);
            assertThat(logs).as("audit %s", a).hasSize(1);
            assertThat(logs.get(0).getActorId()).isEqualTo(khach.getId());
            assertThat(logs.get(0).getIpAddress()).isEqualTo(CLIENT_IP);
        }
        assertThat(audits(AuditAction.IDENTITY_UPDATE).get(0).getDetail()).as("detail ghi tên trường thay đổi").contains("idNumber");
        assertNoPii(audits(), CCCD, "12 Lê Lợi", "khach@test.local");
    }

    // ================================================================== thu hồi consent

    @Test
    @DisplayName("TC-UC02-02 | thu hồi consent: revoked_at, granted=false, xóa số giấy tờ + file; audit CONSENT_REVOKED + ID_DOCUMENT_DELETE; PUT CCCD lại -> 422")
    void revokeConsentWipesIdentity() throws Exception {
        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD, "consentAccepted", true).andExpect(status().isOk());
        upload(khach, "cccd.jpg", "image/jpeg", JPEG).andExpect(status().isOk());
        String key = hoSo(khach).getIdDocumentImageUrl();

        mvc.perform(delete("/api/me/ho-so/consent/IDENTITY_DOCUMENT").with(as(khach)).with(ip(CLIENT_IP)))
                .andExpect(status().isOk());

        assertThat(db.all(DongYDuLieu.class)).allSatisfy(c -> {
            assertThat(c.getRevokedAt()).isNotNull();
            assertThat(c.getGranted()).isFalse();
        });
        HoSoKhach h = hoSo(khach);
        assertThat(h.getIdNumberEncrypted()).isNull();
        assertThat(h.getIdNumberHash()).isNull();
        assertThat(h.getIdDocumentImageUrl()).isNull();
        assertThat(Paths.get(storageDir).resolve(key)).doesNotExist();
        assertThat(audits(AuditAction.CONSENT_REVOKED)).hasSize(1);
        assertThat(audits(AuditAction.ID_DOCUMENT_DELETE)).hasSize(1);

        putHoSo(khach, "idType", "CCCD", "idNumber", CCCD).andExpect(status().is(422));
    }

    // ================================================================== path traversal

    /** Gọi method qua reflection (không phụ thuộc biên dịch vào lớp của Dev B); trả exception nếu có. */
    static Object call(java.lang.reflect.Method m, Object target, Object arg) throws Throwable {
        try {
            return m.invoke(target, arg);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Test
    @DisplayName("UC02 | IdDocumentStorageService chống path traversal: key ngoài dạng <uuid>.enc không đọc/xóa được file ngoài thư mục lưu trữ")
    void storageRejectsPathTraversal() throws Throwable {
        Class<?> api = Class.forName("com.dev.backend.service.IdDocumentStorageService");
        Object storage = wac.getBean(api);
        var read = api.getMethod("read", String.class);
        var del = api.getMethod("delete", String.class);

        // file "nhạy cảm" nằm NGOÀI thư mục id-documents (thư mục cha)
        Path docs = Paths.get(storageDir).toAbsolutePath();
        Files.createDirectories(docs);
        String sentinelName = java.util.UUID.randomUUID() + ".enc";
        Path sentinel = docs.getParent().resolve(sentinelName);
        Files.write(sentinel, "BI-MAT".getBytes(StandardCharsets.UTF_8));
        try {
            for (String bad : new String[]{"../" + sentinelName, "..\\" + sentinelName, sentinel.toString(),
                    "../../application.yml", "/etc/passwd", "abc.enc", ""}) {
                Object got;
                try {
                    got = call(read, storage, bad);
                } catch (RuntimeException expected) {
                    got = null;
                }
                assertThat(got instanceof byte[] b && new String(b, StandardCharsets.UTF_8).contains("BI-MAT"))
                        .as("read(%s) không được trả nội dung file ngoài thư mục", bad).isFalse();
                try {
                    call(del, storage, bad);
                } catch (RuntimeException expected) {
                    // từ chối bằng exception là hợp lệ
                }
                assertThat(sentinel).as("delete(%s) không được xóa file ngoài thư mục", bad).exists();
            }
        } finally {
            Files.deleteIfExists(sentinel);
        }
    }
}
