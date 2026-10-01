package com.dev.backend.contract.review;

import com.dev.backend.constant.enums.AuditAction;
import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.DongYDuLieu;
import com.dev.backend.entity.HangPhong;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.support.AbstractApiTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static com.dev.backend.support.TestUsers.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — phát hiện Reviewer wave 1 (REVIEW_Module1.md mục "Wave 1 — code review") trên đơn đặt phòng.
 * <ul>
 *   <li>W1-C1 (Dev A, devA@9911f63): khách B hủy / sửa / check-out-guest / xác nhận cọc đơn của khách A -> 403;
 *       nhân viên RECEPTIONIST/MANAGER/ADMIN được phép; đơn khách vãng lai (nguoiDung null) chỉ nhân viên xác nhận cọc.
 *       Bỏ permitAll của POST /{id}/thanh-toan-coc (Dev C, đang làm) -> chưa đăng nhập 401/403.</li>
 *   <li>W1-M4 (Dev A): GET /api/dat-phong/{id} của người khác -> 403; FNB_STAFF/TOUR_GUIDE -> 403; nhân viên xem đơn có
 *       số giấy tờ -> audit IDENTITY_VIEW (target DAT_PHONG).</li>
 *   <li>W1-M6 (Dev B, devB@6bae42a): đặt phòng chưa đăng nhập hoặc nhân viên đặt hộ kèm idNumber -> 400; GUEST chưa đồng ý
 *       -> 422; không lưu CCCD, không có bản ghi consent.</li>
 * </ul>
 * Với ca "được phép", nghiệp vụ phía sau (tồn kho, phòng…) có thể cần dữ liệu mà harness không dựng -> test chỉ khẳng định
 * KHÔNG bị chặn quyền (khác 401/403). Trạng thái: chờ merge devA + devB (+ devC cho thanh-toan-coc).
 */
@Tag("contract")
class BookingOwnershipReviewTest extends AbstractApiTest {

    static final String CCCD = "079203001234";

    @Autowired
    CryptoService crypto;

    NguoiDung khachA;
    NguoiDung khachB;
    DatPhong donA;

    @BeforeEach
    void seed() {
        khachA = saveUser("khach.a@test.local", "GUEST");
        khachB = saveUser("khach.b@test.local", "GUEST");
        donA = booking(khachA, BookingStatus.PENDING);
    }

    DatPhong booking(NguoiDung owner, BookingStatus st) {
        return db.save(DatPhong.builder()
                .bookingCode("BK" + UUID.randomUUID().toString().substring(0, 8))
                .nguoiDung(owner)
                .contactName("Khách A").contactEmail("khach.a@test.local").contactPhone("0901111222")
                .idNumberEncrypted(crypto.encryptString(CCCD)).idNumberHash(crypto.idNumberHash(CCCD))
                .checkInDate(LocalDate.now().plusDays(3)).checkOutDate(LocalDate.now().plusDays(5))
                .status(st)
                .depositAmount(new BigDecimal("500000")).estimatedTotal(new BigDecimal("2000000"))
                .build());
    }

    String suaPendingBody() {
        return json("hangPhongId", "hp-1", "contactName", "Kẻ Tấn Công", "contactEmail", "attacker@x.com",
                "contactPhone", "0999999999", "checkInDate", LocalDate.now().plusDays(10).toString(),
                "checkOutDate", LocalDate.now().plusDays(12).toString(), "numAdults", 1, "numChildren", 0,
                "consentAccepted", true);
    }

    /** 4 thao tác ghi của W1-C1 trên đơn id. */
    MockHttpServletRequestBuilder[] writes(String id) {
        return new MockHttpServletRequestBuilder[]{
                put("/api/dat-phong/{id}/cancel", id),
                put("/api/dat-phong/{id}/sua-pending", id).contentType(MediaType.APPLICATION_JSON).content(suaPendingBody()),
                post("/api/dat-phong/{id}/check-out-guest", id),
                post("/api/dat-phong/{id}/thanh-toan-coc", id)};
    }

    void assertUnchanged(DatPhong d, BookingStatus expected) {
        DatPhong now = db.find(DatPhong.class, d.getId());
        assertThat(now.getStatus()).isEqualTo(expected);
        assertThat(now.getContactName()).isEqualTo("Khách A");
        assertThat(now.getContactEmail()).isEqualTo("khach.a@test.local");
    }

    // ================================================================== W1-C1

    @Test
    @DisplayName("W1-C1 | BR-LEGAL-06 | khách B hủy / sửa / check-out-guest / xác nhận cọc đơn của khách A -> 403, đơn không đổi")
    void otherGuestCannotModify() throws Exception {
        for (MockHttpServletRequestBuilder rb : writes(donA.getId())) {
            mvc.perform(rb.with(as(khachB)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("0901111222"))));
            assertUnchanged(donA, BookingStatus.PENDING);
        }
        DatPhong checkedIn = booking(khachA, BookingStatus.CHECKED_IN);
        mvc.perform(post("/api/dat-phong/{id}/check-out-guest", checkedIn.getId()).with(as(khachB)))
                .andExpect(status().isForbidden());
        assertThat(db.find(DatPhong.class, checkedIn.getId()).getStatus()).isEqualTo(BookingStatus.CHECKED_IN);
    }

    @Test
    @DisplayName("W1-C1 | FNB_STAFF / TOUR_GUIDE (không phải nhân viên đặt phòng) thao tác đơn khách -> 403")
    void nonBookingStaffCannotModify() throws Exception {
        for (String role : new String[]{"FNB_STAFF", "TOUR_GUIDE"}) {
            NguoiDung u = saveUser(role.toLowerCase() + "@test.local", role);
            for (MockHttpServletRequestBuilder rb : writes(donA.getId())) {
                mvc.perform(rb.with(as(u))).andExpect(status().isForbidden());
            }
        }
        assertUnchanged(donA, BookingStatus.PENDING);
    }

    @Test
    @DisplayName("W1-C1 | chủ đơn hủy đơn của mình; RECEPTIONIST/MANAGER/ADMIN thao tác được (không bị chặn quyền)")
    void ownerAndStaffAllowed() throws Exception {
        for (String role : new String[]{"RECEPTIONIST", "MANAGER", "ADMIN"}) {
            NguoiDung staff = saveUser(role.toLowerCase() + "@test.local", role);
            DatPhong d = booking(khachA, BookingStatus.PENDING);
            int s = mvc.perform(post("/api/dat-phong/{id}/thanh-toan-coc", d.getId()).with(as(staff))).andReturn().getResponse().getStatus();
            assertThat(s).as("%s xác nhận cọc", role).isNotIn(401, 403);
            s = mvc.perform(put("/api/dat-phong/{id}/cancel", booking(khachA, BookingStatus.PENDING).getId()).with(as(staff)))
                    .andReturn().getResponse().getStatus();
            assertThat(s).as("%s hủy đơn", role).isNotIn(401, 403);
        }
        int s = mvc.perform(put("/api/dat-phong/{id}/cancel", donA.getId()).with(as(khachA))).andReturn().getResponse().getStatus();
        assertThat(s).as("chủ đơn hủy").isNotIn(401, 403);
    }

    @Test
    @DisplayName("W1-C1 | đơn khách vãng lai (không gắn tài khoản): khách đăng nhập bất kỳ xác nhận cọc / hủy -> 403; lễ tân -> được")
    void walkInBookingOnlyStaff() throws Exception {
        DatPhong walkIn = booking(null, BookingStatus.PENDING);
        mvc.perform(post("/api/dat-phong/{id}/thanh-toan-coc", walkIn.getId()).with(as(khachB))).andExpect(status().isForbidden());
        mvc.perform(put("/api/dat-phong/{id}/cancel", walkIn.getId()).with(as(khachB))).andExpect(status().isForbidden());
        assertThat(db.find(DatPhong.class, walkIn.getId()).getStatus()).isEqualTo(BookingStatus.PENDING);

        NguoiDung rec = saveUser("rec@test.local", "RECEPTIONIST");
        int s = mvc.perform(post("/api/dat-phong/{id}/thanh-toan-coc", walkIn.getId()).with(as(rec))).andReturn().getResponse().getStatus();
        assertThat(s).isNotIn(401, 403);
    }

    @Test
    @DisplayName("W1-C1 (Dev C) | POST /{id}/thanh-toan-coc khi CHƯA đăng nhập -> 401/403 (bỏ permitAll), đơn vẫn PENDING")
    void anonymousCannotConfirmDeposit() throws Exception {
        int s = mvc.perform(post("/api/dat-phong/{id}/thanh-toan-coc", donA.getId())).andReturn().getResponse().getStatus();
        assertThat(s).isIn(401, 403);
        assertUnchanged(donA, BookingStatus.PENDING);
        DatPhong walkIn = booking(null, BookingStatus.PENDING);
        s = mvc.perform(post("/api/dat-phong/{id}/thanh-toan-coc", walkIn.getId())).andReturn().getResponse().getStatus();
        assertThat(s).isIn(401, 403);
        assertThat(db.find(DatPhong.class, walkIn.getId()).getStatus()).isEqualTo(BookingStatus.PENDING);
    }

    // ================================================================== W1-M4

    @Test
    @DisplayName("W1-M4 | BR-LEGAL-06 | GET /api/dat-phong/{id} của khách khác -> 403; FNB_STAFF/TOUR_GUIDE -> 403; không lộ liên hệ/CCCD")
    void readOtherBookingForbidden() throws Exception {
        NguoiDung fnb = saveUser("fnb@test.local", "FNB_STAFF");
        NguoiDung guide = saveUser("guide@test.local", "TOUR_GUIDE");
        for (NguoiDung u : new NguoiDung[]{khachB, fnb, guide}) {
            mvc.perform(get("/api/dat-phong/{id}", donA.getId()).with(as(u)))
                    .andExpect(status().isForbidden())
                    .andExpect(content().string(not(containsString("0901111222"))))
                    .andExpect(content().string(not(containsString("1234"))));
        }
        assertThat(mvc.perform(get("/api/dat-phong/{id}", donA.getId())).andReturn().getResponse().getStatus()).isIn(401, 403);
    }

    @Test
    @DisplayName("W1-M4 | chủ đơn xem đơn mình (200); RECEPTIONIST/ADMIN xem được (200, CCCD che) + audit IDENTITY_VIEW target DAT_PHONG")
    void ownerAndStaffCanRead() throws Exception {
        mvc.perform(get("/api/dat-phong/{id}", donA.getId()).with(as(khachA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(donA.getId()));
        assertThat(audits(AuditAction.IDENTITY_VIEW)).as("chủ đơn xem không cần audit").isEmpty();

        for (String role : new String[]{"RECEPTIONIST", "ADMIN"}) {
            NguoiDung staff = saveUser(role.toLowerCase() + "@test.local", role);
            mvc.perform(get("/api/dat-phong/{id}", donA.getId()).with(as(staff)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.idNumberMasked").value("****1234"))
                    .andExpect(content().string(not(containsString(CCCD))));
        }
        assertThat(audits(AuditAction.IDENTITY_VIEW)).hasSize(2).allSatisfy(l -> {
            assertThat(l.getTargetType()).isEqualTo("DAT_PHONG");
            assertThat(l.getTargetId()).isEqualTo(donA.getId());
        });
    }

    // ================================================================== W1-M6

    String createBody(boolean withId, Boolean consent) {
        Object[] kv = {"hangPhongId", seedHangPhong(), "contactName", "Khách Đặt", "contactEmail", "dat@test.local",
                "contactPhone", "0901234567", "checkInDate", LocalDate.now().plusDays(5).toString(),
                "checkOutDate", LocalDate.now().plusDays(7).toString(), "numAdults", 2, "numChildren", 0,
                "consentAccepted", consent, "idType", "CCCD", "idNumber", withId ? CCCD : null};
        return json(kv);
    }

    String seedHangPhong() {
        HangPhong hp = db.all(HangPhong.class).stream().findFirst().orElseGet(() ->
                db.save(HangPhong.builder().code("DLX").name("Deluxe").basePrice(new BigDecimal("1000000")).build()));
        return hp.getId();
    }

    void assertNoIdentityStored() {
        assertThat(db.all(DatPhong.class)).filteredOn(d -> !d.getId().equals(donA.getId()))
                .allSatisfy(d -> assertThat(d.getIdNumberEncrypted()).isNull());
        assertThat(db.all(DongYDuLieu.class)).isEmpty();
    }

    @Test
    @DisplayName("W1-M6 | BR-LEGAL-02 | đặt phòng CHƯA đăng nhập kèm idNumber (dù consentAccepted=true) -> 400, không lưu CCCD")
    void anonymousBookingWithIdNumber400() throws Exception {
        MvcResult r = mvc.perform(post("/api/dat-phong").contentType(MediaType.APPLICATION_JSON).content(createBody(true, true)))
                .andExpect(status().isBadRequest()).andReturn();
        assertThat(body(r)).contains("quầy");
        assertNoIdentityStored();
    }

    @Test
    @DisplayName("W1-M6 | nhân viên (RECEPTIONIST) đặt hộ kèm idNumber -> 400 (nhập khi check-in), không lưu CCCD / consent")
    void staffBookingWithIdNumber400() throws Exception {
        NguoiDung rec = saveUser("rec@test.local", "RECEPTIONIST");
        mvc.perform(post("/api/dat-phong").with(as(rec)).contentType(MediaType.APPLICATION_JSON).content(createBody(true, true)))
                .andExpect(status().isBadRequest());
        assertNoIdentityStored();
    }

    @Test
    @DisplayName("W1-M6 | GUEST đăng nhập gửi idNumber nhưng consentAccepted=false -> 422, không lưu CCCD")
    void guestWithoutConsent422() throws Exception {
        mvc.perform(post("/api/dat-phong").with(as(khachB)).contentType(MediaType.APPLICATION_JSON).content(createBody(true, false)))
                .andExpect(status().is(422));
        assertNoIdentityStored();
    }
}
