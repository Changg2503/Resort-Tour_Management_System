package com.dev.backend.controller;

import com.dev.backend.dto.request.ChangePasswordRequest;
import com.dev.backend.dto.request.UpdateNguoiDungRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.NguoiDungResponse;
import com.dev.backend.service.entities.NguoiDungService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * API tài khoản của người dùng đang đăng nhập.
 * Đã XÓA POST /api/user/update (IDOR: tìm user theo email trong body -> đổi được mật khẩu người khác).
 */
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(name = "Người dùng", description = "Thông tin tài khoản của chính mình")
public class NguoiDungController {

    private final NguoiDungService nguoiDungService;

    @GetMapping("/me")
    @Operation(summary = "Thông tin tài khoản của tôi")
    public ResponseEntity<BaseResponse<NguoiDungResponse>> me() {
        return ResponseEntity.ok(BaseResponse.success(nguoiDungService.getMe()));
    }

    @PutMapping("/me")
    @Operation(summary = "Cập nhật họ tên / số điện thoại của tôi")
    public ResponseEntity<BaseResponse<NguoiDungResponse>> updateMe(@Valid @RequestBody UpdateNguoiDungRequest request) {
        return ResponseEntity.ok(BaseResponse.<NguoiDungResponse>builder()
                .code(200).msg("Cập nhật thông tin thành công")
                .data(nguoiDungService.updateMe(request)).build());
    }

    @PostMapping("/me/change-password")
    @Operation(summary = "Đổi mật khẩu (kể cả mật khẩu tạm bắt buộc)")
    public ResponseEntity<BaseResponse<Void>> changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        nguoiDungService.changeMyPassword(request);
        return ResponseEntity.ok(BaseResponse.<Void>builder()
                .code(200).msg("Đổi mật khẩu thành công").build());
    }

    /** Chỉ chính chủ hoặc ADMIN/MANAGER — người khác 403 (kiểm tra trong service). */
    @GetMapping("/user/{id}")
    @Operation(summary = "Xem người dùng theo id (chính chủ hoặc ADMIN/MANAGER)")
    public ResponseEntity<BaseResponse<NguoiDungResponse>> userDetail(@PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.success(nguoiDungService.userDetail(id)));
    }
}
