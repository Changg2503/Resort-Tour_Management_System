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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** API Tour đi qua filter chain thật: catalog public, phân quyền quản trị / HDV (BR-LEGAL-06), validation. */
@Transactional
class TourApiIntegrationTest extends AbstractMysqlIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    @DisplayName("Catalog tour: khách chưa đăng nhập xem được; tour không tồn tại 404")
    void catalog_public() throws Exception {
        mockMvc.perform(get("/api/tours").param("page", "0").param("size", "5")).andExpect(status().isOk());
        mockMvc.perform(get("/api/tours/khong-ton-tai")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Đặt tour: public nhưng @Valid chặn body thiếu thông tin")
    void datTour_validation() throws Exception {
        mockMvc.perform(post("/api/dat-tour").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Đặt tour vào lịch không tồn tại: 404")
    void datTour_lichKhongTonTai_404() throws Exception {
        mockMvc.perform(post("/api/dat-tour").contentType(MediaType.APPLICATION_JSON).content("""
                        {"lichKhoiHanhId":"khong-ton-tai","numParticipants":1,"contactName":"Khách",
                         "contactEmail":"a@example.com","contactPhone":"0912345678",
                         "participants":[{"fullName":"Khách"}]}"""))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Booking của tôi: chưa đăng nhập 401")
    void bookingCuaToi_chuaDangNhap_401() throws Exception {
        mockMvc.perform(get("/api/dat-tour/my-bookings")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Danh sách booking toàn hệ thống: khách 403, lễ tân 403, admin 200")
    void danhSachBookingAdmin_phanQuyen() throws Exception {
        mockMvc.perform(get("/api/dat-tour/admin/all").with(user("khach").roles("GUEST"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dat-tour/admin/all").with(user("le.tan").roles("RECEPTIONIST"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dat-tour/admin/all").with(user("admin").roles("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Quản trị tour: HDV xem được danh sách; khách 403")
    void danhSachTourAdmin_phanQuyen() throws Exception {
        mockMvc.perform(get("/api/admin/tours").with(user("hdv").roles("TOUR_GUIDE"))).andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/tours").with(user("khach").roles("GUEST"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/tours")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Tạo / xóa tour: lễ tân và HDV 403 dù body hợp lệ; admin gửi body thiếu thông tin 400")
    void taoXoaTour_phanQuyen() throws Exception {
        // Body phải hợp lệ: Spring chạy @Valid trước @PreAuthorize nên body sai sẽ ra 400 trước khi kiểm tra quyền
        String validTour = """
                {"code":"KHONG-TAO","name":"Không được tạo","durationHours":4,"pricePerPerson":300000,
                 "minParticipants":1,"safetyWarning":"An toàn","insuranceInfo":"Bảo hiểm",
                 "images":["https://example.com/a.jpg"]}""";
        mockMvc.perform(post("/api/admin/tours").with(user("le.tan").roles("RECEPTIONIST"))
                        .contentType(MediaType.APPLICATION_JSON).content(validTour))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/admin/tours/x").with(user("hdv").roles("TOUR_GUIDE"))).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/tours").with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Điểm danh & đóng chuyến: chỉ vai trò HDV; admin và lễ tân 403")
    void diemDanh_chiHdv() throws Exception {
        mockMvc.perform(put("/api/guide/departures/x/close-attendance").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        mockMvc.perform(put("/api/guide/departures/x/complete").with(user("le.tan").roles("RECEPTIONIST"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/guide/departures/x/manifest").with(user("khach").roles("GUEST"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("HDV thao tác trên lịch không tồn tại: 404")
    void diemDanh_lichKhongTonTai_404() throws Exception {
        mockMvc.perform(put("/api/guide/departures/khong-ton-tai/close-attendance").with(user("hdv").roles("TOUR_GUIDE")))
                .andExpect(status().isNotFound());
    }
}
