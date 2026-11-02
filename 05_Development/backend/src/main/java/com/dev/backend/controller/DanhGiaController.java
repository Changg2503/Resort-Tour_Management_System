package com.dev.backend.controller;

import com.dev.backend.dto.request.DanhGiaRequest;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.DanhGiaResponse;
import com.dev.backend.service.DanhGiaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Danh gia Tour", description = "UC18 Gui danh gia, UC19 Kiem duyet danh gia")
public class DanhGiaController {

    private final DanhGiaService danhGiaService;

    /** GET /api/tours/{tourId}/danh-gia — Public: review đã duyệt của tour (hiển thị ở UC15). */
    @GetMapping("/api/tours/{tourId}/danh-gia")
    @Operation(summary = "UC15/UC18 - Danh gia da duyet cua tour")
    public ResponseEntity<BaseResponsePaging<DanhGiaResponse>> getDanhGiaTour(
            @PathVariable String tourId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(danhGiaService.getDanhGiaTour(tourId, page, size));
    }

    /** POST /api/danh-gia — Khách gửi đánh giá cho booking tour đã hoàn thành (UC18). */
    @PostMapping("/api/danh-gia")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "UC18 - Gui danh gia tour (1-5 sao)")
    public ResponseEntity<DanhGiaResponse> guiDanhGia(
            @Valid @RequestBody DanhGiaRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(danhGiaService.guiDanhGia(request, authentication.getName()));
    }

    /** PUT /api/danh-gia/{id} — Khách chỉnh sửa đánh giá của mình (UC18). */
    @PutMapping("/api/danh-gia/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "UC18 - Chỉnh sửa đánh giá tour")
    public ResponseEntity<DanhGiaResponse> suaDanhGia(
            @PathVariable String id,
            @Valid @RequestBody com.dev.backend.dto.request.CapNhatDanhGiaRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(danhGiaService.suaDanhGia(id, request, authentication.getName()));
    }

    /** DELETE /api/danh-gia/{id} — Khách xóa đánh giá của mình (hoặc Admin/Manager xóa) (UC18/UC19). */
    @DeleteMapping("/api/danh-gia/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "UC18/UC19 - Xóa đánh giá")
    public ResponseEntity<Void> xoaDanhGia(
            @PathVariable String id,
            Authentication authentication) {
        danhGiaService.xoaDanhGia(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    /** GET /api/admin/danh-gia?status= — Danh sách review, ưu tiên chờ duyệt (UC19). */
    @GetMapping("/api/admin/danh-gia")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','RECEPTIONIST','TOUR_GUIDE')")
    @Operation(summary = "UC19 - Danh sach danh gia can kiem duyet")
    public ResponseEntity<BaseResponsePaging<DanhGiaResponse>> getDanhSachAdmin(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(danhGiaService.getDanhSachAdmin(status, page, size));
    }

    /** PUT /api/admin/danh-gia/{id}/duyet?approved= — Duyệt (true) hoặc Ẩn (false) review (UC19). */
    @PutMapping("/api/admin/danh-gia/{id}/duyet")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    @Operation(summary = "UC19 - Duyet / An danh gia")
    public ResponseEntity<DanhGiaResponse> duyetDanhGia(
            @PathVariable String id,
            @RequestParam boolean approved,
            Authentication authentication) {
        return ResponseEntity.ok(danhGiaService.duyetDanhGia(id, approved, authentication.getName()));
    }
}
