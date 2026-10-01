package com.dev.backend.controller;

import com.dev.backend.dto.request.ConsentRequest;
import com.dev.backend.dto.request.HoSoKhachUpdateRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.ConsentResponse;
import com.dev.backend.dto.response.HoSoGiayToFile;
import com.dev.backend.dto.response.HoSoKhachResponse;
import com.dev.backend.service.HoSoKhachService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * UC02 — hồ sơ định danh của CHÍNH người đang đăng nhập (danh tính lấy từ SecurityContext, chống IDOR).
 * BR-LEGAL-07: triển khai production bắt buộc HTTPS/TLS 1.3 (cấu hình ở SecurityConfig/application-prod — Dev C).
 */
@RestController
@RequestMapping("/api/me/ho-so")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class HoSoKhachController {

    private final HoSoKhachService hoSoKhachService;

    @GetMapping
    public ResponseEntity<BaseResponse<HoSoKhachResponse>> getMine() {
        return ResponseEntity.ok(BaseResponse.success(hoSoKhachService.getMine()));
    }

    @PutMapping
    public ResponseEntity<BaseResponse<HoSoKhachResponse>> updateMine(@Valid @RequestBody HoSoKhachUpdateRequest request) {
        HoSoKhachResponse data = hoSoKhachService.updateMine(request);
        return ResponseEntity.ok(BaseResponse.<HoSoKhachResponse>builder()
                .code(200).msg("Cập nhật hồ sơ thành công").data(data).build());
    }

    @PostMapping("/consent")
    public ResponseEntity<BaseResponse<ConsentResponse>> grantConsent(@Valid @RequestBody ConsentRequest request) {
        ConsentResponse data = hoSoKhachService.grantConsent(request.getConsentType().name());
        return ResponseEntity.ok(BaseResponse.<ConsentResponse>builder()
                .code(200).msg("Đã ghi nhận đồng ý xử lý dữ liệu").data(data).build());
    }

    @DeleteMapping("/consent/{consentType}")
    public ResponseEntity<BaseResponse<HoSoKhachResponse>> revokeConsent(@PathVariable String consentType) {
        HoSoKhachResponse data = hoSoKhachService.revokeConsent(consentType);
        return ResponseEntity.ok(BaseResponse.<HoSoKhachResponse>builder()
                .code(200).msg("Đã thu hồi đồng ý và xóa dữ liệu định danh liên quan").data(data).build());
    }

    @PostMapping("/giay-to")
    public ResponseEntity<BaseResponse<HoSoKhachResponse>> upload(@RequestParam(value = "file", required = false) MultipartFile file) {
        HoSoKhachResponse data = hoSoKhachService.uploadMyDocument(file);
        return ResponseEntity.ok(BaseResponse.<HoSoKhachResponse>builder()
                .code(200).msg("Tải lên giấy tờ thành công").data(data).build());
    }

    @GetMapping("/giay-to")
    public ResponseEntity<byte[]> download() {
        return fileResponse(hoSoKhachService.downloadMyDocument());
    }

    /** Trả file đã giải mã: inline, không cache (dữ liệu nhạy cảm). Dùng chung với AdminHoSoKhachController. */
    static ResponseEntity<byte[]> fileResponse(HoSoGiayToFile file) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mimeType()))
                .contentLength(file.content().length)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("giay-to." + file.fileExtension()).build().toString())
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header("X-Content-Type-Options", "nosniff")
                .body(file.content());
    }
}
