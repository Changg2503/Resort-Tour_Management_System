package com.dev.backend.devB;

import com.dev.backend.controller.AdminHoSoKhachController;
import com.dev.backend.controller.HoSoKhachController;
import com.dev.backend.dto.response.HoSoGiayToFile;
import com.dev.backend.exception.GlobalExceptionHandler;
import com.dev.backend.exception.customize.CommonException;
import com.dev.backend.service.HoSoKhachService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Kiểm tra header tải file, mã lỗi HTTP thật và khai báo RBAC (BR-LEGAL-06). */
class HoSoKhachControllerDevBTest {

    private final HoSoKhachService service = mock(HoSoKhachService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new HoSoKhachController(service))
            .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void downloadHasNoStoreAndInlineHeaders() throws Exception {
        when(service.downloadMyDocument()).thenReturn(new HoSoGiayToFile(new byte[]{1, 2, 3}, "image/png", "png"));
        mvc.perform(get("/api/me/ho-so/giay-to"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("inline")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void uploadErrorsKeepRealHttpStatus() throws Exception {
        when(service.uploadMyDocument(any()))
                .thenThrow(new CommonException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, HoSoKhachService.INVALID_FILE_TYPE_MESSAGE));
        mvc.perform(multipart("/api/me/ho-so/giay-to").file("file", new byte[]{1}))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value(415))
                .andExpect(jsonPath("$.msg").value(HoSoKhachService.INVALID_FILE_TYPE_MESSAGE));
    }

    @Test
    void rbacAnnotationsMatchContract() throws Exception {
        PreAuthorize view = AdminHoSoKhachController.class.getMethod("getHoSo", String.class).getAnnotation(PreAuthorize.class);
        PreAuthorize doc = AdminHoSoKhachController.class.getMethod("getGiayTo", String.class).getAnnotation(PreAuthorize.class);
        // BR-LEGAL-06 (wave 2): chỉ Lễ tân / Admin, bỏ MANAGER
        assertThat(view.value()).contains("RECEPTIONIST", "ADMIN").doesNotContain("MANAGER", "FNB_STAFF", "TOUR_GUIDE", "GUEST");
        assertThat(doc.value()).contains("RECEPTIONIST", "ADMIN").doesNotContain("MANAGER", "FNB_STAFF", "TOUR_GUIDE");
    }
}
