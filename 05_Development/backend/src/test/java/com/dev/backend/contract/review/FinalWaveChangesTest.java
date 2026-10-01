package com.dev.backend.contract.review;

import com.dev.backend.constant.enums.BookingStatus;
import com.dev.backend.entity.DatPhong;
import com.dev.backend.entity.NguoiDung;
import com.dev.backend.security.crypto.CryptoService;
import com.dev.backend.support.AbstractApiTest;
import com.dev.backend.support.TestUsers;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.dev.backend.support.TestUsers.as;
import static com.dev.backend.support.TestUsers.ip;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * CONTRACT TEST — thay đổi vòng cuối (master 44aed3f):
 * <ul>
 *   <li>Lead: chặn email đuôi @anonymized.local khi đăng ký / tạo nhân viên (tránh chiếm email của tài khoản đã ẩn danh hóa,
 *       BR-LEGAL-04 / BR-DATA-07) -> 400.</li>
 *   <li>Dev B wave 4 (BR-LEGAL-06, review wave 2 m4): ngoài chủ đơn chỉ RECEPTIONIST/ADMIN thấy số giấy tờ che trên đơn đặt
 *       phòng; MANAGER nhận idNumberMasked = null (cả chi tiết lẫn danh sách admin).</li>
 * </ul>
 */
@Tag("contract")
class FinalWaveChangesTest extends AbstractApiTest {

    static final String CCCD = "079203001234";

    @Autowired
    CryptoService crypto;

    // ================================================================== email @anonymized.local

    @Test
    @DisplayName("BR-LEGAL-04 | đăng ký bằng email đuôi @anonymized.local (mọi kiểu chữ) -> 400, không tạo tài khoản")
    void registerAnonymizedDomainRejected() throws Exception {
        String hashed = CryptoService.sha256Hex("old@test.local") + "@anonymized.local";
        for (String email : new String[]{hashed, "a@ANONYMIZED.LOCAL", "x@Anonymized.Local"}) {
            mvc.perform(post("/api/auth/register").with(ip(TestUsers.randomIp())).contentType(MediaType.APPLICATION_JSON)
                            .content(json("email", email, "password", "Passw0rdOK", "fullName", "Giả Mạo")))
                    .andExpect(status().isBadRequest());
        }
        assertThat(db.all(NguoiDung.class)).noneMatch(u -> u.getEmail().toLowerCase().endsWith("@anonymized.local"));
        mvc.perform(post("/api/auth/register").with(ip(TestUsers.randomIp())).contentType(MediaType.APPLICATION_JSON)
                        .content(json("email", "anonymized.local@test.local", "password", "Passw0rdOK", "fullName", "Hợp Lệ")))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("BR-LEGAL-04 | Admin tạo nhân viên với email @anonymized.local -> 400")
    void staffAnonymizedDomainRejected() throws Exception {
        NguoiDung admin = saveUser("admin@test.local", "ADMIN");
        mvc.perform(post("/api/admin/staff").with(as(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content(json("fullName", "NV", "email", "nv@anonymized.local", "roleCode", "RECEPTIONIST")))
                .andExpect(status().isBadRequest());
        assertThat(userByEmail("nv@anonymized.local")).isEmpty();
    }

    // ================================================================== MANAGER không thấy số giấy tờ trên đơn

    DatPhong booking(NguoiDung owner) {
        return db.save(DatPhong.builder()
                .bookingCode("BK" + UUID.randomUUID().toString().substring(0, 8))
                .nguoiDung(owner).contactName("Khách").contactPhone("0901111222")
                .idNumberEncrypted(crypto.encryptString(CCCD)).idNumberHash(crypto.idNumberHash(CCCD))
                .checkInDate(LocalDate.now().plusDays(3)).checkOutDate(LocalDate.now().plusDays(5))
                .status(BookingStatus.CONFIRMED)
                .depositAmount(BigDecimal.ZERO).estimatedTotal(new BigDecimal("1000000"))
                .build());
    }

    @Test
    @DisplayName("TC-UC02-04 | BR-LEGAL-06 | MANAGER xem chi tiết đơn: 200 nhưng idNumberMasked = null; RECEPTIONIST/ADMIN thấy ****1234")
    void managerGetsNoIdNumberOnBookingDetail() throws Exception {
        NguoiDung khach = saveUser("khach@test.local", "GUEST");
        DatPhong d = booking(khach);
        NguoiDung manager = saveUser("manager@test.local", "MANAGER");
        mvc.perform(get("/api/dat-phong/{id}", d.getId()).with(as(manager)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.idNumberMasked").doesNotExist())
                .andExpect(content().string(not(containsString("1234"))));
        for (String role : new String[]{"RECEPTIONIST", "ADMIN"}) {
            NguoiDung staff = saveUser(role.toLowerCase() + "@test.local", role);
            mvc.perform(get("/api/dat-phong/{id}", d.getId()).with(as(staff)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.idNumberMasked").value("****1234"));
        }
    }

    @Test
    @DisplayName("TC-UC02-04 | BR-LEGAL-06 | MANAGER xem danh sách đơn (admin/all): mọi idNumberMasked = null")
    void managerGetsNoIdNumberOnAdminList() throws Exception {
        booking(saveUser("k1@test.local", "GUEST"));
        booking(saveUser("k2@test.local", "GUEST"));
        NguoiDung manager = saveUser("manager@test.local", "MANAGER");
        MvcResult r = mvc.perform(get("/api/dat-phong/admin/all").with(as(manager))).andExpect(status().isOk()).andReturn();
        List<Object> masked = read(r, "$[*].idNumberMasked");
        assertThat(masked).hasSize(2).containsOnlyNulls();
        assertThat(body(r)).doesNotContain("1234");
    }
}
