package com.dev.backend.phase0;

import com.dev.backend.exception.GlobalExceptionHandler;
import com.dev.backend.exception.customize.CommonException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Nền chung Phase 0 — GlobalExceptionHandler: lỗi nghiệp vụ trả HTTP status thật + BaseResponse{code,msg,data}
 * (quy ước 1.2 TEAM_CONTRACT). Dùng MockMvc standalone + controller giả lập ném từng loại exception.
 */
class GlobalExceptionHandlerTest {

    record Body(@NotBlank(message = "Họ tên không được để trống") String fullName) {
    }

    @RestController
    @RequestMapping("/t")
    static class ThrowingController {
        @GetMapping("/common/{status}")
        String common(@PathVariable int status) {
            throw new CommonException(HttpStatus.valueOf(status), "Thông báo nghiệp vụ " + status);
        }

        @GetMapping("/common-with-data")
        String commonWithData() {
            CommonException e = new CommonException(HttpStatus.FORBIDDEN, "Bạn phải đổi mật khẩu tạm trước khi tiếp tục");
            e.setData("PASSWORD_CHANGE_REQUIRED");
            throw e;
        }

        @GetMapping("/common-null-status")
        String commonNullStatus() {
            throw CommonException.builder().build();
        }

        @GetMapping("/access-denied")
        String accessDenied() {
            throw new AccessDeniedException("x");
        }

        @GetMapping("/authorization-denied")
        String authorizationDenied() {
            // Spring Security 6.3+/7: @PreAuthorize từ chối ném AuthorizationDeniedException (lớp con AccessDeniedException)
            throw new AuthorizationDeniedException("Access Denied", new AuthorizationDecision(false));
        }

        @GetMapping("/unauthenticated")
        String unauthenticated() {
            throw new InsufficientAuthenticationException("x");
        }

        @PostMapping("/upload")
        String upload() {
            throw new MaxUploadSizeExceededException(5 * 1024 * 1024);
        }

        @PostMapping(value = "/json", consumes = MediaType.APPLICATION_JSON_VALUE)
        String json(@Valid @RequestBody Body body) {
            return "ok";
        }

        @GetMapping("/boom")
        String boom() {
            throw new RuntimeException("SQL: select * from nguoi_dung where email='secret@x.com'");
        }

        @GetMapping("/illegal-state")
        String illegalState() {
            throw new IllegalStateException("Giải mã AES-GCM thất bại (sai khóa hoặc dữ liệu bị thay đổi)");
        }

        @GetMapping("/param")
        String param(@RequestParam int page) {
            return "ok";
        }
    }

    MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("CommonException(HttpStatus, msg) -> HTTP status thật + BaseResponse{code=status, msg}")
    void commonExceptionStatus() throws Exception {
        for (int s : new int[]{400, 403, 404, 409, 410, 413, 415, 422, 423, 429}) {
            mvc.perform(get("/t/common/" + s))
                    .andExpect(status().is(s))
                    .andExpect(jsonPath("$.code").value(s))
                    .andExpect(jsonPath("$.msg").value("Thông báo nghiệp vụ " + s));
        }
    }

    @Test
    @DisplayName("CommonException kèm data (vd PASSWORD_CHANGE_REQUIRED) -> data được trả về")
    void commonExceptionData() throws Exception {
        mvc.perform(get("/t/common-with-data"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.data").value("PASSWORD_CHANGE_REQUIRED"));
    }

    @Test
    @DisplayName("CommonException không có status -> mặc định 400")
    void commonExceptionDefault400() throws Exception {
        mvc.perform(get("/t/common-null-status")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("TC-UC03-04 | AccessDeniedException (@PreAuthorize) -> 403 BaseResponse, không còn rơi vào 500")
    void accessDenied() throws Exception {
        mvc.perform(get("/t/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403))
                .andExpect(jsonPath("$.msg").value(containsString("không có quyền")));
        mvc.perform(get("/t/authorization-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    @DisplayName("AuthenticationException -> 401")
    void authentication() throws Exception {
        mvc.perform(get("/t/unauthenticated")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(401));
    }

    @Test
    @DisplayName("TC-UC02-06 | EF02-A | MaxUploadSizeExceededException -> 413 'File quá lớn, tối đa 5MB'")
    void maxUpload() throws Exception {
        mvc.perform(post("/t/upload"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value(413))
                .andExpect(jsonPath("$.msg").value("File quá lớn, tối đa 5MB"));
    }

    @Test
    @DisplayName("JSON hỏng -> 400 'Dữ liệu gửi lên không đúng định dạng'")
    void notReadable() throws Exception {
        mvc.perform(post("/t/json").contentType(MediaType.APPLICATION_JSON).content("{fullName:"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    @DisplayName("@Valid lỗi -> 400 {status, message, errors{field: msg}}")
    void validation() throws Exception {
        mvc.perform(post("/t/json").contentType(MediaType.APPLICATION_JSON).content("{\"fullName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.fullName").value("Họ tên không được để trống"));
    }

    @Test
    @DisplayName("Lỗi không lường trước -> 500, KHÔNG lộ message/stack trace (SQL, email...) cho client")
    void unexpected500DoesNotLeak() throws Exception {
        mvc.perform(get("/t/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(500))
                .andExpect(content().string(not(containsString("secret@x.com"))))
                .andExpect(content().string(not(containsString("select"))));
    }

    /**
     * Regression cho BUG-P0-01/02 (Tester báo ở wave 1, Lead sửa ở commit 0afd45e) — trước đây tắt bằng -Dtester.knownBugs.
     */
    @Nested
    @DisplayName("Regression BUG-P0 (đã sửa ở 0afd45e)")
    class RegressionFixedBugs {

        @Test
        @DisplayName("BUG-P0-01 | URL không tồn tại -> phải 404")
        void unknownUrl404() throws Exception {
            mvc.perform(post("/t/khong-ton-tai")).andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("BUG-P0-01 | sai HTTP method -> phải 405")
        void wrongMethod405() throws Exception {
            mvc.perform(delete("/t/boom")).andExpect(status().isMethodNotAllowed());
        }

        @Test
        @DisplayName("BUG-P0-01 | thiếu/sai kiểu request param -> phải 400")
        void badParam400() throws Exception {
            mvc.perform(get("/t/param")).andExpect(status().isBadRequest());
            mvc.perform(get("/t/param").param("page", "abc")).andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("BUG-P0-01 | sai Content-Type -> phải 415")
        void wrongContentType415() throws Exception {
            mvc.perform(post("/t/json").contentType(MediaType.TEXT_PLAIN).content("x"))
                    .andExpect(status().isUnsupportedMediaType());
        }

        @Test
        @DisplayName("BUG-P0-02 | IllegalStateException -> 500 nhưng KHÔNG được lộ message nội bộ")
        void illegalStateNoLeak() throws Exception {
            mvc.perform(get("/t/illegal-state"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(content().string(not(containsString("AES-GCM"))));
        }
    }
}
