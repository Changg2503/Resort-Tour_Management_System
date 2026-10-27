package com.dev.backend.controller;

import com.dev.backend.constant.enums.DataRequestStatus;
import com.dev.backend.dto.request.YeuCauDuLieuCreateRequest;
import com.dev.backend.dto.request.YeuCauDuLieuRejectRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.YeuCauDuLieuResponse;
import com.dev.backend.service.YeuCauDuLieuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * UC05 — Quyền xóa dữ liệu (NĐ 356/2025). BR-LEGAL-06: duyệt/từ chối chỉ ADMIN; xem danh sách ADMIN, MANAGER.
 */
@RestController
@RequestMapping("/api/yeu-cau-du-lieu")
@RequiredArgsConstructor
@Tag(name = "Yêu cầu dữ liệu", description = "UC05 — quyền xóa dữ liệu cá nhân")
public class YeuCauDuLieuController {

    private final YeuCauDuLieuService yeuCauDuLieuService;

    @PostMapping("/gui-yeu-cau-xoa")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Khách gửi yêu cầu xóa dữ liệu (xác nhận mật khẩu)")
    public ResponseEntity<BaseResponse<YeuCauDuLieuResponse>> guiYeuCauXoa(
            @Valid @RequestBody YeuCauDuLieuCreateRequest request) {
        YeuCauDuLieuResponse data = yeuCauDuLieuService.guiYeuCauXoa(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.<YeuCauDuLieuResponse>builder()
                .code(201).msg("Đã gửi yêu cầu xóa dữ liệu, quản trị viên sẽ xử lý trong vòng 72 giờ")
                .data(data).build());
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "Lịch sử yêu cầu của tôi")
    public ResponseEntity<BaseResponse<List<YeuCauDuLieuResponse>>> cuaToi() {
        return ResponseEntity.ok(BaseResponse.success(yeuCauDuLieuService.cuaToi()));
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasAnyRole('MANAGER', 'ADMIN')")
    @Operation(summary = "Danh sách yêu cầu (lọc theo trạng thái, phân trang)")
    public ResponseEntity<BaseResponse<BaseResponsePaging<YeuCauDuLieuResponse>>> layTatCaYeuCauAdmin(
            @RequestParam(required = false) DataRequestStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BaseResponse.success(yeuCauDuLieuService.layTatCaYeuCauAdmin(status, page, size)));
    }

    @PostMapping("/admin/{id}/duyet")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Duyệt và thực thi ẩn danh hóa")
    public ResponseEntity<BaseResponse<YeuCauDuLieuResponse>> duyetYeuCau(@PathVariable String id) {
        YeuCauDuLieuResponse data = yeuCauDuLieuService.duyetYeuCau(id);
        String msg = data.getStatus() == DataRequestStatus.COMPLETED
                ? "Đã duyệt và ẩn danh hóa dữ liệu"
                : "Đã duyệt; việc thực thi sẽ được hệ thống thử lại (hạn 72 giờ)";
        return ResponseEntity.ok(BaseResponse.<YeuCauDuLieuResponse>builder().code(200).msg(msg).data(data).build());
    }

    @PostMapping("/admin/{id}/tu-choi")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Từ chối yêu cầu")
    public ResponseEntity<BaseResponse<YeuCauDuLieuResponse>> tuChoiYeuCau(
            @PathVariable String id, @Valid @RequestBody YeuCauDuLieuRejectRequest request) {
        return ResponseEntity.ok(BaseResponse.<YeuCauDuLieuResponse>builder()
                .code(200).msg("Đã từ chối yêu cầu").data(yeuCauDuLieuService.tuChoiYeuCau(id, request)).build());
    }
}
