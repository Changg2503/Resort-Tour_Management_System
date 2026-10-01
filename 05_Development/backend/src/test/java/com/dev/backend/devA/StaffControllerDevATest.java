package com.dev.backend.devA;

import com.dev.backend.constant.enums.UserStatus;
import com.dev.backend.controller.AdminStaffController;
import com.dev.backend.dto.request.StaffCreateRequest;
import com.dev.backend.dto.response.StaffResponse;
import com.dev.backend.exception.GlobalExceptionHandler;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.security.CustomUserDetails;
import com.dev.backend.security.MustChangePasswordInterceptor;
import com.dev.backend.service.StaffService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Kiểm tra nhanh tầng web (standalone MockMvc, không cần context/DB): 201 khi tạo, status lỗi thật từ CommonException,
 * validation 400 và interceptor mật khẩu tạm trả 403 PASSWORD_CHANGE_REQUIRED.
 * (@PreAuthorize cần Spring context -> Tester kiểm bằng test tích hợp.)
 */
class StaffControllerDevATest {

    private StaffService staffService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        staffService = mock(StaffService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AdminStaffController(staffService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new MustChangePasswordInterceptor())
                .build();
    }

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private static void loginAs(boolean mustChange) {
        CustomUserDetails cud = new CustomUserDetails("a1", "a1@x.vn", "h", UserStatus.ACTIVE,
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN")), mustChange);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
    }

    @Test
    void create_tra201() throws Exception {
        loginAs(false);
        when(staffService.create(any(StaffCreateRequest.class)))
                .thenReturn(StaffResponse.builder().id("n1").role("RECEPTIONIST").build());
        mvc.perform(post("/api/admin/staff").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"a@x.vn\",\"roleCode\":\"RECEPTIONIST\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(201))
                .andExpect(jsonPath("$.data.id").value("n1"))
                .andExpect(jsonPath("$.data.temporaryPassword").doesNotExist());
    }

    @Test
    void create_thieuTruong_400() throws Exception {
        loginAs(false);
        mvc.perform(post("/api/admin/staff").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"\",\"email\":\"sai\",\"roleCode\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());
    }

    @Test
    void create_emailTrung_409() throws Exception {
        loginAs(false);
        when(staffService.create(any())).thenThrow(new CommonException(HttpStatus.CONFLICT, "Email đã được sử dụng"));
        mvc.perform(post("/api/admin/staff").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"A\",\"email\":\"a@x.vn\",\"roleCode\":\"RECEPTIONIST\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409))
                .andExpect(jsonPath("$.msg").value("Email đã được sử dụng"));
    }

    @Test
    void mustChangePassword_403_PASSWORD_CHANGE_REQUIRED() throws Exception {
        loginAs(true);
        mvc.perform(get("/api/admin/roles"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.msg").value("Bạn phải đổi mật khẩu tạm trước khi tiếp tục"))
                .andExpect(jsonPath("$.data").value("PASSWORD_CHANGE_REQUIRED"));
    }
}
