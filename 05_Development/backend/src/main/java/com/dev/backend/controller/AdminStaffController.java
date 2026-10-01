package com.dev.backend.controller;

import com.dev.backend.dto.request.StaffCreateRequest;
import com.dev.backend.dto.request.StaffRoleChangeRequest;
import com.dev.backend.dto.request.StaffStatusChangeRequest;
import com.dev.backend.dto.request.StaffUpdateRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.StaffResponse;
import com.dev.backend.dto.response.StaffRoleResponse;
import com.dev.backend.service.StaffService;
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
 * UC03 — Quản lý tài khoản & phân quyền nhân viên.
 * BR-LEGAL-06: RBAC tại backend — chỉ ADMIN, MANAGER; giới hạn thêm của MANAGER (BR03-3) nằm ở StaffService.
 */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
@Tag(name = "Quản lý nhân viên", description = "UC03 — tài khoản & phân quyền nhân viên")
public class AdminStaffController {

    private final StaffService staffService;

    @GetMapping("/staff")
    @Operation(summary = "Danh sách nhân viên (lọc keyword/role/status, phân trang)")
    public ResponseEntity<BaseResponse<BaseResponsePaging<StaffResponse>>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(BaseResponse.success(staffService.list(keyword, role, status, page, size)));
    }

    @GetMapping("/staff/{id}")
    @Operation(summary = "Chi tiết nhân viên")
    public ResponseEntity<BaseResponse<StaffResponse>> get(@PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.success(staffService.get(id)));
    }

    @PostMapping("/staff")
    @Operation(summary = "Tạo tài khoản nhân viên (mật khẩu tạm gửi qua email)")
    public ResponseEntity<BaseResponse<StaffResponse>> create(@Valid @RequestBody StaffCreateRequest request) {
        StaffResponse data = staffService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.<StaffResponse>builder()
                .code(201).msg("Tạo tài khoản nhân viên thành công").data(data).build());
    }

    @PutMapping("/staff/{id}")
    @Operation(summary = "Cập nhật họ tên / số điện thoại nhân viên")
    public ResponseEntity<BaseResponse<StaffResponse>> update(@PathVariable String id,
                                                              @Valid @RequestBody StaffUpdateRequest request) {
        return ok("Cập nhật nhân viên thành công", staffService.update(id, request));
    }

    @PatchMapping("/staff/{id}/role")
    @Operation(summary = "Đổi vai trò (thay toàn bộ bằng đúng 1 vai trò)")
    public ResponseEntity<BaseResponse<StaffResponse>> changeRole(@PathVariable String id,
                                                                  @Valid @RequestBody StaffRoleChangeRequest request) {
        return ok("Đổi vai trò thành công", staffService.changeRole(id, request));
    }

    @PatchMapping("/staff/{id}/status")
    @Operation(summary = "Kích hoạt / vô hiệu hóa tài khoản (ACTIVE | DISABLED)")
    public ResponseEntity<BaseResponse<StaffResponse>> changeStatus(@PathVariable String id,
                                                                    @Valid @RequestBody StaffStatusChangeRequest request) {
        return ok("Cập nhật trạng thái thành công", staffService.changeStatus(id, request));
    }

    @PostMapping("/staff/{id}/reset-password")
    @Operation(summary = "Đặt lại mật khẩu tạm")
    public ResponseEntity<BaseResponse<StaffResponse>> resetPassword(@PathVariable String id) {
        return ok("Đã đặt lại mật khẩu tạm và gửi email cho nhân viên", staffService.resetPassword(id));
    }

    @GetMapping("/roles")
    @Operation(summary = "Danh sách vai trò nhân viên")
    public ResponseEntity<BaseResponse<List<StaffRoleResponse>>> roles() {
        return ResponseEntity.ok(BaseResponse.success(staffService.roles()));
    }

    private static <T> ResponseEntity<BaseResponse<T>> ok(String msg, T data) {
        return ResponseEntity.ok(BaseResponse.<T>builder().code(200).msg(msg).data(data).build());
    }
}
