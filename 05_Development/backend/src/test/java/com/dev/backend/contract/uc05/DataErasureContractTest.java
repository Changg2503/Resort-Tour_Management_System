package com.dev.backend.contract.uc05;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.constant.enums.DataRequestType;
import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HoSoKhach;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.entity.NhatKyKiemToan;
import com.dev.backend.entity.RefreshToken;
import com.dev.backend.entity.YeuCauDuLieu;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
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

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static com.dev.backend.support.TestUsers.as;
import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — Dev A (wave 2): UC05 Quyền xóa dữ liệu cá nhân (TEAM_CONTRACT "CẬP NHẬT WAVE 2" mục B).
 * <p>
 * Phụ thuộc (qua HTTP/JSON): YeuCauDuLieuController (/api/yeu-cau-du-lieu/gui-yeu-cau-xoa, /me, /admin/all,
 * /admin/{id}/duyet, /admin/{id}/tu-choi), YeuCauDuLieuService+impl, DataAnonymizationService, cùng các API UC02 để tạo
 * hồ sơ/ảnh giấy tờ. Job gọi qua REFLECTION (compile được trước khi Dev A merge):
 * bean com.dev.backend.scheduler.DataRetentionScheduler — method public không tham số: purgeExpiredIdDocuments /
 * escalateUnreviewedRequests / retryApprovedRequests (không có thì gọi runDaily). DataAnonymizationService.anonymize(String).
 * <p>
 * Mô phỏng CSDL: JPQL HoSoKhachRepository.findUserIdsWithExpiredIdDocument được mô phỏng trong InMemoryRepositories;
 * JdbcTemplate (kiểm tra v_so_du_folio) là mock trả null -> coi như không nợ (kiểm thử thủ công KT-UC05-FOLIO).
 * Giả định: job BR-LEGAL-08 chỉ xóa ảnh tải lên trước mốc cutoff -> test đặt idDocumentUploadedAt = 40 ngày trước.
 * Chạy: runtests.sh &lt;backend&gt; contract.uc05
 */
@Tag("contract")
class DataErasureContractTest extends AbstractApiTest {

    static final String BASE = "/api/yeu-cau-du-lieu";
    static final String CCCD = "079203001234";
    static final String KHACH_EMAIL = "Khach.Xoa@Test.Local";
    static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F', 0, 1, 2, 3, 4, 5, (byte) 0xFF, (byte) 0xD9};

    @Autowired
    CryptoService crypto;

    @Value("${app.storage.id-documents-dir}")
    String storageDir;

    NguoiDung khach;
    NguoiDung admin1;
    NguoiDung admin2;
    NguoiDung manager;

    @BeforeEach
    void seed() {
        khach = saveUser(KHACH_EMAIL.toLowerCase(), "GUEST");
        khach.setFullName("Nguyễn Văn Khách");
        khach.setPhone("0909123456");
        admin1 = saveUser("admin1@test.local", "ADMIN");
        admin2 = saveUser("admin2@test.local", "ADMIN");
        manager = saveUser("manager@test.local", "MANAGER");
    }

    // ------------------------------------------------------------------ helpers

    ResultActions requestErasure(NguoiDung u, String password, String reason) throws Exception {
        return mvc.perform(post(BASE + "/gui-yeu-cau-xoa").with(as(u)).contentType(MediaType.APPLICATION_JSON)
                .content(reason == null ? json("password", password) : json("password", password, "reason", reason)));
    }

    String createRequest(NguoiDung u) throws Exception {
        MvcResult r = requestErasure(u, TestUsers.DEFAULT_PASSWORD, "Tôi không dùng dịch vụ nữa")
                .andExpect(status().isCreated()).andReturn();
        return read(r, "$.data.id");
    }

    ResultActions approve(NguoiDung actor, String id) throws Exception {
        return mvc.perform(post(BASE + "/admin/{id}/duyet", id).with(as(actor)));
    }

    ResultActions reject(NguoiDung actor, String id, String reason) throws Exception {
        return mvc.perform(post(BASE + "/admin/{id}/tu-choi", id).with(as(actor)).contentType(MediaType.APPLICATION_JSON)
                .content(reason == null ? "{}" : json("reason", reason)));
    }

    YeuCauDuLieu req(String id) {
        return db.find(YeuCauDuLieu.class, id);
    }

    List<YeuCauDuLieu> requestsOf(NguoiDung u) {
        return db.all(YeuCauDuLieu.class).stream().filter(y -> y.getNguoiDung().getId().equals(u.getId())).toList();
    }

    DatPhong booking(NguoiDung u, BookingStatus st, LocalDate checkOut) {
        DatPhong d = DatPhong.builder()
                .bookingCode("BK" + UUID.randomUUID().toString().substring(0, 8))
                .nguoiDung(u)
                .contactName(u.getFullName()).contactEmail(u.getEmail()).contactPhone(u.getPhone())
                .idNumberEncrypted(crypto.encryptString(CCCD)).idNumberHash(crypto.idNumberHash(CCCD))
                .checkInDate(checkOut.minusDays(2)).checkOutDate(checkOut)
                .status(st)
                .depositAmount(new BigDecimal("1500000.00")).estimatedTotal(new BigDecimal("4200000.00"))
                .build();
        return db.save(d);
    }

    /** Hồ sơ định danh + ảnh giấy tờ đã mã hóa, tạo qua API UC02 (consent -> PUT CCCD -> upload). */
    HoSoKhach identityWithDocument(NguoiDung u) throws Exception {
        mvc.perform(post("/api/me/ho-so/consent").with(as(u)).contentType(MediaType.APPLICATION_JSON)
                .content(json("consentType", "IDENTITY_DOCUMENT"))).andExpect(status().isOk());
        mvc.perform(put("/api/me/ho-so").with(as(u)).contentType(MediaType.APPLICATION_JSON)
                .content(json("idType", "CCCD", "idNumber", CCCD))).andExpect(status().isOk());
        mvc.perform(multipart("/api/me/ho-so/giay-to").file(new MockMultipartFile("file", "cccd.jpg", "image/jpeg", JPEG.clone()))
                .with(as(u))).andExpect(status().isOk());
        return hoSo(u);
    }

    HoSoKhach hoSo(NguoiDung u) {
        return db.all(HoSoKhach.class).stream().filter(h -> h.getNguoiDung() != null && u.getId().equals(h.getNguoiDung().getId()))
                .findFirst().orElse(null);
    }

    Path docFile(String key) {
        return Paths.get(storageDir).resolve(key);
    }

    /** Gọi method public không tham số của DataRetentionScheduler theo tên (reflection); không có thì runDaily(). */
    void runJob(String methodName) throws Exception {
        Class<?> type = Class.forName("com.dev.backend.scheduler.DataRetentionScheduler");
        Object job = wac.getBean(type);
        Method m;
        try {
            m = type.getMethod(methodName);
        } catch (NoSuchMethodException e) {
            m = type.getMethod("runDaily");
        }
        m.invoke(job);
    }

    void anonymizeDirect(String userId) throws Exception {
        Class<?> type = Class.forName("com.dev.backend.service.DataAnonymizationService");
        type.getMethod("anonymize", String.class).invoke(wac.getBean(type), userId);
    }

    static void assertNoPii(List<NhatKyKiemToan> logs, String... pii) {
        for (NhatKyKiemToan l : logs) {
            for (String p : pii) {
                assertThat(String.valueOf(l.getDetail())).as("audit %s không chứa PII", l.getAction()).doesNotContainIgnoringCase(p);
            }
        }
    }

    // ================================================================== gửi yêu cầu

    @Test
    @DisplayName("TC-UC05-05 | BR-BIZ-10 | EF05-A | còn booking CONFIRMED hoặc CHECKED_IN -> 409, không tạo yêu cầu")
    void activeBookingBlocksRequest() throws Exception {
        booking(khach, BookingStatus.CONFIRMED, LocalDate.now().plusDays(5));
        requestErasure(khach, TestUsers.DEFAULT_PASSWORD, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.msg").value(containsString("hoàn tất các đặt chỗ")));

        db.all(DatPhong.class).forEach(d -> d.setStatus(BookingStatus.CHECKED_IN));
        requestErasure(khach, TestUsers.DEFAULT_PASSWORD, null).andExpect(status().isConflict());
        assertThat(requestsOf(khach)).isEmpty();
        assertThat(audits(AuditAction.DATA_ERASURE_REQUESTED)).isEmpty();
    }

    @Test
    @DisplayName("TC-UC05-05 | booking chỉ CHECKED_OUT / CANCELLED -> 201, yêu cầu ERASURE trạng thái RECEIVED")
    void finishedBookingsAllowRequest() throws Exception {
        booking(khach, BookingStatus.CHECKED_OUT, LocalDate.now().minusDays(3));
        booking(khach, BookingStatus.CANCELLED, LocalDate.now().plusDays(10));
        MvcResult r = requestErasure(khach, TestUsers.DEFAULT_PASSWORD, "Lý do riêng")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.status").value("RECEIVED"))
                .andReturn();
        YeuCauDuLieu y = req(read(r, "$.data.id"));
        assertThat(y.getRequestType()).isEqualTo(DataRequestType.ERASURE);
        assertThat(y.getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        assertThat(y.getNguoiDung().getId()).isEqualTo(khach.getId());
        assertThat(y.getReason()).isEqualTo("Lý do riêng");
    }

    @Test
    @DisplayName("UC05 bước 3 | sai mật khẩu xác nhận -> 400 'Mật khẩu xác nhận không đúng'; thiếu mật khẩu -> 400")
    void wrongPassword400() throws Exception {
        requestErasure(khach, "SaiMatKhau1", null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.msg").value(containsString("Mật khẩu xác nhận không đúng")));
        mvc.perform(post(BASE + "/gui-yeu-cau-xoa").with(as(khach)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post(BASE + "/gui-yeu-cau-xoa").with(as(khach)).contentType(MediaType.APPLICATION_JSON)
                .content(json("password", TestUsers.DEFAULT_PASSWORD, "reason", "x".repeat(501))))
                .andExpect(status().isBadRequest());
        assertThat(requestsOf(khach)).isEmpty();
    }

    @Test
    @DisplayName("UC05 | đã có yêu cầu xóa đang RECEIVED/PROCESSING -> 409 'đang được xử lý'")
    void duplicateRequest409() throws Exception {
        String id = createRequest(khach);
        requestErasure(khach, TestUsers.DEFAULT_PASSWORD, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.msg").value(containsString("đang được xử lý")));
        req(id).setStatus(DataRequestStatus.PROCESSING);
        requestErasure(khach, TestUsers.DEFAULT_PASSWORD, null).andExpect(status().isConflict());
        assertThat(requestsOf(khach)).hasSize(1);

        req(id).setStatus(DataRequestStatus.REJECTED);
        requestErasure(khach, TestUsers.DEFAULT_PASSWORD, null).andExpect(status().isCreated()); // yêu cầu cũ bị từ chối -> gửi lại được
    }

    @Test
    @DisplayName("UC05 | nhân viên (không phải GUEST) gửi yêu cầu xóa -> 403; chưa đăng nhập -> 401")
    void staffAndAnonymousCannotRequest() throws Exception {
        NguoiDung rec = saveUser("rec@test.local", "RECEPTIONIST");
        requestErasure(rec, TestUsers.DEFAULT_PASSWORD, null).andExpect(status().isForbidden());
        requestErasure(admin1, TestUsers.DEFAULT_PASSWORD, null).andExpect(status().isForbidden());
        mvc.perform(post(BASE + "/gui-yeu-cau-xoa").contentType(MediaType.APPLICATION_JSON)
                .content(json("password", TestUsers.DEFAULT_PASSWORD))).andExpect(status().isUnauthorized());
        assertThat(db.all(YeuCauDuLieu.class)).isEmpty();
    }

    @Test
    @DisplayName("TC-UC05-03 | BR-LEGAL-05 | tạo yêu cầu: audit DATA_ERASURE_REQUESTED (target YEU_CAU_DU_LIEU) + email các ADMIN ACTIVE không kèm PII khách")
    void requestAuditAndAdminEmail() throws Exception {
        NguoiDung disabledAdmin = saveUser("admin-off@test.local", "ADMIN", UserStatus.DISABLED);
        String id = createRequest(khach);
        assertThat(audits(AuditAction.DATA_ERASURE_REQUESTED)).singleElement().satisfies(l -> {
            assertThat(l.getActorId()).isEqualTo(khach.getId());
            assertThat(l.getTargetType()).isEqualTo("YEU_CAU_DU_LIEU");
            assertThat(l.getTargetId()).isEqualTo(id);
        });
        assertThat(emails.sentTo("admin1@test.local")).isNotEmpty();
        assertThat(emails.sentTo("admin2@test.local")).isNotEmpty();
        assertThat(emails.sentTo(disabledAdmin.getEmail())).as("ADMIN DISABLED không nhận").isEmpty();
        assertThat(emails.sentTo("admin1@test.local")).allSatisfy(m -> assertThat(m.subject() + m.body())
                .doesNotContainIgnoringCase(KHACH_EMAIL).doesNotContain("Nguyễn Văn Khách").doesNotContain("0909123456"));
        assertNoPii(audits(), KHACH_EMAIL, "Nguyễn Văn Khách", "0909123456");
    }

    @Test
    @DisplayName("UC05 | GET /me chỉ trả yêu cầu của chính mình (chống IDOR)")
    void myRequestsOnly() throws Exception {
        NguoiDung other = saveUser("other@test.local", "GUEST");
        String mine = createRequest(khach);
        String theirs = createRequest(other);
        mvc.perform(get(BASE + "/me").with(as(khach)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].id", contains(mine)))
                .andExpect(jsonPath("$.data[*].id", not(hasItem(theirs))));
    }

    // ================================================================== RBAC duyệt / từ chối

    @Test
    @DisplayName("TC-UC03-04 | BR-LEGAL-06 | chỉ ADMIN duyệt/từ chối: MANAGER duyệt -> 403, từ chối -> 403; GUEST xem admin/all -> 403")
    void onlyAdminDecides() throws Exception {
        String id = createRequest(khach);
        approve(manager, id).andExpect(status().isForbidden());
        reject(manager, id, "Không hợp lệ").andExpect(status().isForbidden());
        approve(khach, id).andExpect(status().isForbidden());
        mvc.perform(get(BASE + "/admin/all").with(as(khach))).andExpect(status().isForbidden());
        assertThat(req(id).getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        assertThat(reload(khach).getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(audits(AuditAction.DATA_ERASURE_APPROVED)).isEmpty();
    }

    @Test
    @DisplayName("UC05 | MANAGER và ADMIN xem admin/all (lọc status), có approvedAt/dueAt/escalatedAt/rejectReason/overdue")
    void adminListWithOverdueFlag() throws Exception {
        String fresh = createRequest(khach);
        NguoiDung other = saveUser("other@test.local", "GUEST");
        String old = createRequest(other);
        YeuCauDuLieu o = req(old);
        o.setRequestedAt(LocalDateTime.now().minusHours(73));
        for (NguoiDung u : new NguoiDung[]{manager, admin1}) {
            MvcResult r = mvc.perform(get(BASE + "/admin/all").param("status", "RECEIVED").with(as(u)))
                    .andExpect(status().isOk()).andReturn();
            List<String> ids = read(r, "$.data[*].id");
            assertThat(ids).containsExactlyInAnyOrder(fresh, old);
            List<Boolean> overdueOld = read(r, "$.data[?(@.id=='" + old + "')].overdue");
            List<Boolean> overdueFresh = read(r, "$.data[?(@.id=='" + fresh + "')].overdue");
            assertThat(overdueOld).containsExactly(true);
            assertThat(overdueFresh).containsExactly(false);
            assertThat(body(r)).contains("\"dueAt\"").contains("\"approvedAt\"").contains("\"rejectReason\"").contains("\"escalatedAt\"");
        }
        reject(admin1, fresh, "Thiếu thông tin").andExpect(status().isOk());
        MvcResult r = mvc.perform(get(BASE + "/admin/all").param("status", "REJECTED").with(as(admin1)))
                .andExpect(status().isOk()).andReturn();
        assertThat((List<String>) read(r, "$.data[*].id")).containsExactly(fresh);
    }

    @Test
    @DisplayName("TC-UC05-03 | từ chối: REJECTED + rejectReason + processedAt; audit DATA_ERASURE_REJECTED; email báo khách; tài khoản giữ nguyên")
    void rejectFlow() throws Exception {
        String id = createRequest(khach);
        reject(admin1, id, null).andExpect(status().isBadRequest());
        reject(admin1, id, "").andExpect(status().isBadRequest());
        reject(admin1, id, "x".repeat(501)).andExpect(status().isBadRequest());

        reject(admin1, id, "Đang có tranh chấp thanh toán")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REJECTED"))
                .andExpect(jsonPath("$.data.rejectReason").value("Đang có tranh chấp thanh toán"));
        YeuCauDuLieu y = req(id);
        assertThat(y.getStatus()).isEqualTo(DataRequestStatus.REJECTED);
        assertThat(y.getProcessedAt()).isNotNull();
        assertThat(y.getProcessedBy().getId()).isEqualTo(admin1.getId());
        assertThat(audits(AuditAction.DATA_ERASURE_REJECTED)).singleElement()
                .satisfies(l -> assertThat(l.getActorId()).isEqualTo(admin1.getId()));
        assertThat(emails.sentTo(KHACH_EMAIL)).isNotEmpty();
        assertThat(reload(khach).getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(reload(khach).getEmail()).isEqualTo(KHACH_EMAIL.toLowerCase());

        reject(admin1, id, "lần 2").andExpect(status().isConflict());
        approve(admin1, id).andExpect(status().isConflict()); // chỉ duyệt khi RECEIVED
    }

    @Test
    @DisplayName("TC-UC05-05 | BR-BIZ-10 | kiểm tra lại khi duyệt: phát sinh booking CONFIRMED sau khi gửi -> 409, giữ RECEIVED, không ẩn danh")
    void recheckBookingsOnApprove() throws Exception {
        String id = createRequest(khach);
        booking(khach, BookingStatus.CONFIRMED, LocalDate.now().plusDays(7));
        approve(admin1, id).andExpect(status().isConflict());
        assertThat(req(id).getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        assertThat(reload(khach).getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(reload(khach).getFullName()).isEqualTo("Nguyễn Văn Khách");
    }

    // ================================================================== duyệt + thực thi (TC-UC05-01/02/03/06)

    @Test
    @DisplayName("TC-UC05-01 | BR-LEGAL-03 | duyệt: approvedAt=now, dueAt=approvedAt+72h, thực thi ngay -> COMPLETED, processedAt <= dueAt, processedBy=ADMIN")
    void approveWithin72h() throws Exception {
        String id = createRequest(khach);
        LocalDateTime before = LocalDateTime.now();
        approve(admin1, id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.dueAt").isNotEmpty());
        YeuCauDuLieu y = req(id);
        assertThat(y.getStatus()).isEqualTo(DataRequestStatus.COMPLETED);
        assertThat(y.getApprovedAt()).isCloseTo(before, within(1, java.time.temporal.ChronoUnit.MINUTES));
        assertThat(Duration.between(y.getApprovedAt(), y.getDueAt())).isEqualTo(Duration.ofHours(72));
        assertThat(y.getProcessedAt()).isNotNull().isBeforeOrEqualTo(y.getDueAt());
        assertThat(y.getProcessedBy().getId()).isEqualTo(admin1.getId());
    }

    @Test
    @DisplayName("TC-UC05-02 | BR-LEGAL-04 | ẩn danh: Anonymous_<8 ký tự id>, email=sha256(email)@anonymized.local, SĐT null, mật khẩu vô hiệu, ANONYMIZED")
    void anonymizationFormat() throws Exception {
        String originalHash = khach.getPasswordHash();
        String id = createRequest(khach);
        approve(admin1, id).andExpect(status().isOk());

        NguoiDung u = reload(khach);
        assertThat(u.getFullName()).isEqualTo("Anonymous_" + khach.getId().substring(0, 8));
        assertThat(u.getEmail()).isEqualTo(CryptoService.sha256Hex(KHACH_EMAIL.toLowerCase()) + "@anonymized.local");
        assertThat(u.getPhone()).isNull();
        assertThat(u.getPasswordHash()).isNotEqualTo(originalHash).startsWith("$2");
        assertThat(passwordEncoder.matches(TestUsers.DEFAULT_PASSWORD, u.getPasswordHash())).isFalse();
        assertThat(u.getVerificationToken()).isNull();
        assertThat(u.getStatus()).isEqualTo(UserStatus.ANONYMIZED);
        assertThat(u.getAnonymizedAt()).isNotNull();
        assertThat(u.getMustChangePassword()).isFalse();
        assertThat(u.getFailedLoginCount()).isZero();
        assertThat(u.getLockedUntil()).isNull();
        assertThat(emails.sentTo(KHACH_EMAIL.toLowerCase())).as("email xác nhận hoàn tất gửi tới email GỐC").isNotEmpty();
    }

    @Test
    @DisplayName("TC-UC05-02 | BR-LEGAL-04 / BR05-2 | xóa CCCD + ảnh giấy tờ, thu hồi consent (giữ bản ghi), ẩn danh liên hệ booking nhưng GIỮ số tiền/ngày/trạng thái")
    void anonymizationSideEffects() throws Exception {
        HoSoKhach hs = identityWithDocument(khach);
        String key = hs.getIdDocumentImageUrl();
        assertThat(docFile(key)).exists();
        DatPhong bk = booking(khach, BookingStatus.CHECKED_OUT, LocalDate.now().minusDays(2));
        bk.setIdNumberRaw("079203001234");
        LocalDate in = bk.getCheckInDate();
        LocalDate out = bk.getCheckOutDate();
        RefreshToken rt = db.save(RefreshToken.builder().nguoiDung(khach).tokenHash("h-khach").expiresAt(LocalDateTime.now().plusDays(7)).build());

        approve(admin1, createRequest(khach)).andExpect(status().isOk());

        HoSoKhach after = hoSo(khach);
        assertThat(after == null || (after.getIdNumberEncrypted() == null && after.getIdNumberHash() == null
                && after.getIdDocumentImageUrl() == null)).as("hồ sơ định danh bị xóa").isTrue();
        assertThat(docFile(key)).as("file ảnh giấy tờ bị xóa").doesNotExist();

        List<DongYDuLieu> consents = db.all(DongYDuLieu.class);
        assertThat(consents).as("giữ bản ghi consent làm bằng chứng").isNotEmpty().allSatisfy(c -> {
            assertThat(c.getGranted()).isFalse();
            assertThat(c.getRevokedAt()).isNotNull();
        });

        DatPhong b = db.find(DatPhong.class, bk.getId());
        assertThat(b).as("booking không bị xóa").isNotNull();
        assertThat(b.getContactName()).startsWith("Anonymous_").doesNotContain("Nguyễn");
        assertThat(b.getContactEmail()).isNull();
        assertThat(b.getContactPhone()).isNull();
        assertThat(b.getIdNumberRaw()).isNull();
        assertThat(b.getIdNumberEncrypted()).isNull();
        assertThat(b.getIdNumberHash()).isNull();
        assertThat(b.getDepositAmount()).isEqualByComparingTo("1500000.00");
        assertThat(b.getEstimatedTotal()).isEqualByComparingTo("4200000.00");
        assertThat(b.getStatus()).isEqualTo(BookingStatus.CHECKED_OUT);
        assertThat(b.getCheckInDate()).isEqualTo(in);
        assertThat(b.getCheckOutDate()).isEqualTo(out);
        assertThat(b.getNguoiDung().getId()).as("giữ tham chiếu id cho chứng từ").isEqualTo(khach.getId());

        assertThat(rt.getRevokedAt()).as("revokeAllForUser").isNotNull();
    }

    @Test
    @DisplayName("TC-UC05-03 | BR-LEGAL-05 | vòng đời audit: REQUESTED -> APPROVED -> EXECUTED (actor ADMIN, target yêu cầu), không PII")
    void lifecycleAudit() throws Exception {
        String id = createRequest(khach);
        approve(admin1, id).andExpect(status().isOk());
        assertThat(audits(AuditAction.DATA_ERASURE_REQUESTED)).hasSize(1);
        assertThat(audits(AuditAction.DATA_ERASURE_APPROVED)).singleElement().satisfies(l -> {
            assertThat(l.getActorId()).isEqualTo(admin1.getId());
            assertThat(l.getActorRole()).isEqualTo("ADMIN");
        });
        assertThat(audits(AuditAction.DATA_ERASURE_EXECUTED)).hasSize(1);
        List<NhatKyKiemToan> lifecycle = audits().stream().filter(l -> l.getAction().name().startsWith("DATA_ERASURE")).toList();
        assertThat(lifecycle).extracting(NhatKyKiemToan::getAction).containsSubsequence(
                AuditAction.DATA_ERASURE_REQUESTED, AuditAction.DATA_ERASURE_APPROVED, AuditAction.DATA_ERASURE_EXECUTED);
        assertNoPii(audits(), KHACH_EMAIL, "Nguyễn Văn Khách", "0909123456", CCCD);
    }

    @Test
    @DisplayName("TC-UC05-06 | BR-DATA-04 | soft delete: bản ghi nguoi_dung vẫn còn (deletedAt), không đăng nhập được bằng email/mật khẩu cũ, JWT cũ bị chặn")
    void softDeleteAndNoLogin() throws Exception {
        MvcResult login = mvc.perform(post("/api/auth/login").with(ip(TestUsers.randomIp())).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", KHACH_EMAIL.toLowerCase(), "password", TestUsers.DEFAULT_PASSWORD))).andExpect(status().isOk()).andReturn();
        String jwt = read(login, "$.data.accessToken");

        approve(admin1, createRequest(khach)).andExpect(status().isOk());

        NguoiDung u = db.find(NguoiDung.class, khach.getId());
        assertThat(u).as("không xóa cứng").isNotNull();
        assertThat(u.getDeletedAt()).isNotNull();

        int s = mvc.perform(post("/api/auth/login").with(ip(TestUsers.randomIp())).contentType(MediaType.APPLICATION_JSON)
                .content(json("email", KHACH_EMAIL.toLowerCase(), "password", TestUsers.DEFAULT_PASSWORD))).andReturn().getResponse().getStatus();
        assertThat(s).isIn(401, 403);
        assertThat(mvc.perform(get("/api/user/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andReturn().getResponse().getStatus()).isIn(401, 403);
    }

    @Test
    @DisplayName("TC-UC05-02 | ẩn danh hóa idempotent: gọi lại DataAnonymizationService.anonymize không lỗi, kết quả không đổi")
    void anonymizeIdempotent() throws Exception {
        approve(admin1, createRequest(khach)).andExpect(status().isOk());
        String email1 = reload(khach).getEmail();
        String name1 = reload(khach).getFullName();
        anonymizeDirect(khach.getId());
        assertThat(reload(khach).getEmail()).isEqualTo(email1);
        assertThat(reload(khach).getFullName()).isEqualTo(name1);
        assertThat(reload(khach).getStatus()).isEqualTo(UserStatus.ANONYMIZED);
    }

    // ================================================================== job DataRetentionScheduler

    @Test
    @DisplayName("TC-UC05-04 | BR-LEGAL-08 | job: check-out > 30 ngày -> xóa ảnh giấy tờ (file + cột id_document_*), GIỮ số giấy tờ mã hóa; audit ID_DOCUMENT_RETENTION_PURGE")
    void retentionPurgeAfter30Days() throws Exception {
        HoSoKhach hs = identityWithDocument(khach);
        hs.setIdDocumentUploadedAt(LocalDateTime.now().minusDays(40));
        String key = hs.getIdDocumentImageUrl();
        byte[] encId = hs.getIdNumberEncrypted();
        booking(khach, BookingStatus.CHECKED_OUT, LocalDate.now().minusDays(31));

        runJob("purgeExpiredIdDocuments");

        HoSoKhach after = hoSo(khach);
        assertThat(after.getIdDocumentImageUrl()).isNull();
        assertThat(after.getIdDocumentMime()).isNull();
        assertThat(after.getIdDocumentUploadedAt()).isNull();
        assertThat(docFile(key)).doesNotExist();
        assertThat(after.getIdNumberEncrypted()).as("chỉ xóa ảnh, giữ số giấy tờ").isEqualTo(encId);
        assertThat(audits(AuditAction.ID_DOCUMENT_RETENTION_PURGE)).singleElement()
                .satisfies(l -> assertThat(l.getActorId()).isNull());
        assertThat(reload(khach).getStatus()).isEqualTo(UserStatus.ACTIVE);
    }

    @Test
    @DisplayName("TC-UC05-04 | BR-LEGAL-08 | job KHÔNG xóa: check-out mới 29 ngày; hoặc còn booking CONFIRMED/CHECKED_IN")
    void retentionKeepsRecentOrActive() throws Exception {
        HoSoKhach h1 = identityWithDocument(khach);
        h1.setIdDocumentUploadedAt(LocalDateTime.now().minusDays(40));
        booking(khach, BookingStatus.CHECKED_OUT, LocalDate.now().minusDays(29));

        NguoiDung k2 = saveUser("k2@test.local", "GUEST");
        HoSoKhach h2 = identityWithDocument(k2);
        h2.setIdDocumentUploadedAt(LocalDateTime.now().minusDays(40));
        booking(k2, BookingStatus.CHECKED_OUT, LocalDate.now().minusDays(60));
        booking(k2, BookingStatus.CONFIRMED, LocalDate.now().plusDays(3));

        NguoiDung k3 = saveUser("k3@test.local", "GUEST");
        HoSoKhach h3 = identityWithDocument(k3);
        h3.setIdDocumentUploadedAt(LocalDateTime.now().minusDays(40));
        booking(k3, BookingStatus.CHECKED_OUT, LocalDate.now().minusDays(60));
        booking(k3, BookingStatus.CHECKED_IN, LocalDate.now().plusDays(1));

        runJob("purgeExpiredIdDocuments");

        for (NguoiDung u : new NguoiDung[]{khach, k2, k3}) {
            assertThat(hoSo(u).getIdDocumentImageUrl()).as("giữ ảnh của %s", u.getEmail()).isNotNull();
            assertThat(docFile(hoSo(u).getIdDocumentImageUrl())).exists();
        }
        assertThat(audits(AuditAction.ID_DOCUMENT_RETENTION_PURGE)).isEmpty();
    }

    @Test
    @DisplayName("TC-UC05-03 | EF05-B | job: RECEIVED quá 72h chưa duyệt -> escalatedAt, audit DATA_ERASURE_ESCALATED, email ADMIN; 71h -> chưa; chạy lại không lặp")
    void escalateUnreviewedAfter72h() throws Exception {
        String late = createRequest(khach);
        NguoiDung other = saveUser("other@test.local", "GUEST");
        String early = createRequest(other);
        req(late).setRequestedAt(LocalDateTime.now().minusHours(73));
        req(early).setRequestedAt(LocalDateTime.now().minusHours(71));
        emails.reset();

        runJob("escalateUnreviewedRequests");

        assertThat(req(late).getEscalatedAt()).isNotNull();
        assertThat(req(late).getStatus()).isEqualTo(DataRequestStatus.RECEIVED);
        assertThat(req(early).getEscalatedAt()).isNull();
        assertThat(audits(AuditAction.DATA_ERASURE_ESCALATED)).singleElement().satisfies(l -> {
            assertThat(l.getTargetId()).isEqualTo(late);
            assertThat(l.getActorId()).isNull();
        });
        assertThat(emails.sentTo("admin1@test.local")).isNotEmpty();

        runJob("escalateUnreviewedRequests");
        assertThat(audits(AuditAction.DATA_ERASURE_ESCALATED)).as("không cảnh báo lặp").hasSize(1);
    }

    @Test
    @DisplayName("TC-UC05-01 | BR-LEGAL-03 | job: yêu cầu PROCESSING (đã duyệt, thực thi lỗi trước đó) được thực thi lại -> COMPLETED, ẩn danh")
    void retryProcessingRequests() throws Exception {
        String id = createRequest(khach);
        YeuCauDuLieu y = req(id);
        y.setStatus(DataRequestStatus.PROCESSING);
        y.setApprovedAt(LocalDateTime.now().minusHours(2));
        y.setDueAt(y.getApprovedAt().plusHours(72));
        y.setProcessedBy(admin1);

        runJob("retryApprovedRequests");

        assertThat(req(id).getStatus()).isEqualTo(DataRequestStatus.COMPLETED);
        assertThat(req(id).getProcessedAt()).isNotNull();
        assertThat(reload(khach).getStatus()).isEqualTo(UserStatus.ANONYMIZED);
        assertThat(audits(AuditAction.DATA_ERASURE_EXECUTED)).hasSize(1);
    }
}
