package com.dev.backend.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API Folio / Thanh toán đi qua filter chain thật: phân quyền thực tế (BR-LEGAL-06), validation, xác thực webhook. */
@Transactional
class FolioPaymentApiIntegrationTest extends AbstractMysqlIntegrationTest {

    private static final String VALID_CHARGE = """
            {"transactionType":"FNB","direction":"DEBIT","amount":1000,"description":"Phí"}""";

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @DisplayName("Danh sách Folio: chưa đăng nhập 401, khách 403, lễ tân 200")
    void danhSachFolio_phanQuyen() throws Exception {
        mockMvc.perform(get("/api/folio/admin/all")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/folio/admin/all").with(user("khach").roles("GUEST"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/folio/admin/all").with(user("le.tan").roles("RECEPTIONIST"))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Hướng dẫn viên không xem được Folio của khách: 403")
    void chiTietFolio_hdv_403() throws Exception {
        mockMvc.perform(get("/api/folio/khong-ton-tai").with(user("hdv").roles("TOUR_GUIDE"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/folio/booking/khong-ton-tai").with(user("hdv").roles("TOUR_GUIDE"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Quyết toán Folio: nhân viên nhà hàng và khách đều 403; lễ tân được vào nghiệp vụ")
    void quyetToan_phanQuyen() throws Exception {
        mockMvc.perform(post("/api/folio/admin/x/settle").with(user("fnb").roles("FNB_STAFF"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/folio/admin/x/settle").with(user("khach").roles("GUEST"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/folio/admin/khong-ton-tai/settle").with(user("le.tan").roles("RECEPTIONIST"))).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Ghi nợ Folio: khách 403; chưa đăng nhập 401")
    void ghiNo_phanQuyen() throws Exception {
        mockMvc.perform(post("/api/folio/admin/x/post-charge").contentType(MediaType.APPLICATION_JSON).content(VALID_CHARGE))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/folio/admin/x/post-charge").with(user("khach").roles("GUEST"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_CHARGE))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Ghi nợ Folio: @Valid chặn số tiền 0 / âm, thiếu mô tả, thiếu loại giao dịch")
    void ghiNo_validation() throws Exception {
        String[] invalidBodies = {
                "{\"transactionType\":\"FNB\",\"direction\":\"DEBIT\",\"amount\":0,\"description\":\"Phí\"}",
                "{\"transactionType\":\"FNB\",\"direction\":\"DEBIT\",\"amount\":-5,\"description\":\"Phí\"}",
                "{\"transactionType\":\"FNB\",\"direction\":\"DEBIT\",\"amount\":1000,\"description\":\" \"}",
                "{\"direction\":\"DEBIT\",\"amount\":1000,\"description\":\"Phí\"}",
        };
        for (String body : invalidBodies) {
            mockMvc.perform(post("/api/folio/admin/x/post-charge").with(user("le.tan").roles("RECEPTIONIST"))
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("Webhook SePay: thiếu hoặc sai API key: 401")
    void webhook_saiKhoa_401() throws Exception {
        String body = "{\"id\":1,\"transferType\":\"in\",\"transferAmount\":1000,\"content\":\"PNABCD2345\"}";

        mockMvc.perform(post("/api/webhooks/sepay").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey sai-khoa")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Webhook SePay: đúng khóa nhưng body không phải JSON: 400")
    void webhook_bodyLoi_400() throws Exception {
        mockMvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey " + WEBHOOK_KEY)
                        .contentType(MediaType.APPLICATION_JSON).content("khong-phai-json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Webhook SePay: đúng khóa, giao dịch không khớp đơn nào: vẫn 200 để SePay không gọi lại mãi")
    void webhook_khongKhopDon_200() throws Exception {
        mockMvc.perform(post("/api/webhooks/sepay").header("Authorization", "Apikey " + WEBHOOK_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":987654,\"transferType\":\"in\",\"transferAmount\":1000,\"content\":\"tien an trua\"}"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("\"success\":true")));
    }

    @Test
    @DisplayName("Xem trạng thái thanh toán: public nhưng mã không tồn tại trả 404")
    void trangThaiThanhToan_khongTonTai_404() throws Exception {
        mockMvc.perform(get("/api/thanh-toan/PNKHONGCO1")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Lấy QR theo id đơn: chưa đăng nhập không gọi được")
    void layQr_chuaDangNhap() throws Exception {
        mockMvc.perform(post("/api/thanh-toan/sepay").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loai\":\"DAT_PHONG\",\"doiTuongId\":\"x\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Tra cứu đơn: public; email sai định dạng 400; không khớp 404")
    void traCuuDon_validation() throws Exception {
        mockMvc.perform(post("/api/tra-cuu-don").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingCode\":\"BK-1\",\"email\":\"khong-phai-email\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/tra-cuu-don").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookingCode\":\"BK-KHONG-CO\",\"email\":\"a@example.com\"}"))
                .andExpect(status().isNotFound());
    }
}
