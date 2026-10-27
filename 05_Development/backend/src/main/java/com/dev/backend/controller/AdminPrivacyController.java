package com.dev.backend.controller;

import com.dev.backend.constant.enums.PurgeQueueStatus;
import com.dev.backend.dto.request.TamHoanXoaRequest;
import com.dev.backend.dto.request.YeuCauXoaNgayRequest;
import com.dev.backend.dto.response.BaseResponse;
import com.dev.backend.dto.response.BaseResponsePaging;
import com.dev.backend.dto.response.HangChoXoaResponse;
import com.dev.backend.dto.response.HangChoXoaThongKeResponse;
import com.dev.backend.service.privacy.PersonalDataPurgeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Hàng chờ tự động xóa dữ liệu cá nhân theo đơn. Xem / tạm hoãn / gỡ hoãn:
 * RECEPTIONIST, MANAGER, ADMIN;
 * xóa ngay: chỉ ADMIN (04_Implement/08_Data_Erasure_Request_Design.md mục 10).
 */
@RestController
@RequestMapping("/api/admin/hang-cho-xoa")
@RequiredArgsConstructor
@Tag(name = "Hàng chờ xóa dữ liệu", description = "Tự động xóa dữ liệu cá nhân sau khi đơn kết thúc")
public class AdminPrivacyController {

    private final PersonalDataPurgeService purgeService;

    @GetMapping
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Danh sách hàng chờ (lọc trạng thái, mã đơn)")
    public ResponseEntity<BaseResponse<BaseResponsePaging<HangChoXoaResponse>>> danhSach(
            @RequestParam(required = false) PurgeQueueStatus status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "false") boolean requested,
            @RequestParam(defaultValue = "false") boolean dueSoon,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(BaseResponse.success(purgeService.search(status, q, requested, dueSoon, page, size)));
    }

    @PostMapping("/{id}/yeu-cau-xoa-ngay")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Khách yêu cầu xóa ngay — lễ tân xác minh rồi chuyển cho ADMIN (bắt buộc ghi chú xác minh)")
    public ResponseEntity<BaseResponse<HangChoXoaResponse>> yeuCauXoaNgay(
            @PathVariable String id, @Valid @RequestBody YeuCauXoaNgayRequest request) {
        return ResponseEntity.ok(BaseResponse.<HangChoXoaResponse>builder()
                .code(200).msg("Đã chuyển yêu cầu xóa ngay cho quản trị viên")
                .data(purgeService.requestPurgeNow(id, request.getNote())).build());
    }

    @GetMapping("/thong-ke")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Số mục theo trạng thái + thời hạn lưu trữ đang cấu hình")
    public ResponseEntity<BaseResponse<HangChoXoaThongKeResponse>> thongKe() {
        return ResponseEntity.ok(BaseResponse.success(purgeService.thongKe()));
    }

    @PostMapping("/{id}/hoan")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Tạm hoãn xóa (khiếu nại, tra soát) — bắt buộc lý do")
    public ResponseEntity<BaseResponse<HangChoXoaResponse>> tamHoan(
            @PathVariable String id, @Valid @RequestBody TamHoanXoaRequest request) {
        return ResponseEntity.ok(BaseResponse.<HangChoXoaResponse>builder()
                .code(200).msg("Đã tạm hoãn xóa dữ liệu").data(purgeService.hold(id, request.getReason())).build());
    }

    @PostMapping("/{id}/go-hoan")
    @PreAuthorize("hasAnyRole('RECEPTIONIST', 'MANAGER', 'ADMIN')")
    @Operation(summary = "Gỡ hoãn — đếm tiếp, còn ít nhất 24 giờ trước khi xóa")
    public ResponseEntity<BaseResponse<HangChoXoaResponse>> goHoan(@PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.<HangChoXoaResponse>builder()
                .code(200).msg("Đã gỡ hoãn").data(purgeService.release(id)).build());
    }

    @PostMapping("/{id}/xoa-ngay")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Xóa ngay dữ liệu cá nhân của đơn (khách yêu cầu)")
    public ResponseEntity<BaseResponse<HangChoXoaResponse>> xoaNgay(@PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.<HangChoXoaResponse>builder()
                .code(200).msg("Đã xóa dữ liệu cá nhân của đơn").data(purgeService.purgeNow(id)).build());
    }
}
